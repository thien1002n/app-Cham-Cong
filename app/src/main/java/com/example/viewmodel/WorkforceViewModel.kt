package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.ComputedPayslip
import com.example.data.Employee
import com.example.data.PayrollCalculator
import com.example.data.PayrollRecord
import com.example.data.PayrollSettings
import com.example.data.WorkforceRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class WorkforceSnapshot(
    val settings: PayrollSettings = PayrollSettings(),
    val employees: List<Employee> = emptyList(),
    val selectedDate: String = PayrollCalculator.todayIsoDate(),
    val selectedMonthKey: String = PayrollCalculator.currentMonthKey(),
    val dateMonthAttendance: List<AttendanceRecord> = emptyList(),
    val payrollMonthAttendance: List<AttendanceRecord> = emptyList(),
    val payrollMonthRecords: List<PayrollRecord> = emptyList(),
    val payslips: List<ComputedPayslip> = emptyList()
) {
    val activeEmployees: List<Employee>
        get() = employees.filter { it.active }

    val attendanceForSelectedDate: Map<String, AttendanceRecord>
        get() = dateMonthAttendance
            .filter { it.date == selectedDate }
            .associateBy { it.employeeId }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WorkforceViewModel(
    private val repository: WorkforceRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(PayrollCalculator.todayIsoDate())
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    private val _selectedPayrollMonth = MutableStateFlow(PayrollCalculator.currentMonthKey())
    val selectedPayrollMonth: StateFlow<String> = _selectedPayrollMonth.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val dateMonthKeyFlow = _selectedDate.map { it.substring(0, 7) }

    private val dateMonthAttendanceFlow = dateMonthKeyFlow.flatMapLatest { monthKey ->
        repository.observeAttendanceForMonth(currentUserId, monthKey)
    }

    private val payrollMonthAttendanceFlow = _selectedPayrollMonth.flatMapLatest { monthKey ->
        repository.observeAttendanceForMonth(currentUserId, monthKey)
    }

    private val payrollMonthRecordsFlow = _selectedPayrollMonth.flatMapLatest { monthKey ->
        repository.observePayrollRecordsForMonth(currentUserId, monthKey)
    }

    private val baseDataFlow = combine(
        repository.observeSettings(currentUserId),
        repository.observeEmployees(currentUserId),
        _selectedDate,
        _selectedPayrollMonth
    ) { settings, employees, date, payrollMonth ->
        Quadruple(settings, employees, date, payrollMonth)
    }

    val uiState: StateFlow<UiState<WorkforceSnapshot>> = combine(
        baseDataFlow,
        dateMonthAttendanceFlow,
        payrollMonthAttendanceFlow,
        payrollMonthRecordsFlow
    ) { base, dateAttendance, payrollAttendance, payrollRecords ->
        val (settings, employees, date, payrollMonth) = base
        val attendanceByEmp = payrollAttendance.groupBy { it.employeeId }
        val recordByEmp = payrollRecords.associateBy { it.employeeId }

        val payslips = employees
            .filter { emp -> emp.active || attendanceByEmp.containsKey(emp.id) || recordByEmp.containsKey(emp.id) }
            .map { emp ->
                PayrollCalculator.computePayslip(
                    employee = emp,
                    monthKey = payrollMonth,
                    monthAttendance = attendanceByEmp[emp.id].orEmpty(),
                    payrollRecord = recordByEmp[emp.id],
                    settings = settings
                )
            }

        UiState.Success(
            WorkforceSnapshot(
                settings = settings,
                employees = employees,
                selectedDate = date,
                selectedMonthKey = payrollMonth,
                dateMonthAttendance = dateAttendance,
                payrollMonthAttendance = payrollAttendance,
                payrollMonthRecords = payrollRecords,
                payslips = payslips
            )
        ) as UiState<WorkforceSnapshot>
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing workforce streams", rootError)
            emit(UiState.Error(toVietnameseError(rootError, "Không thể tải dữ liệu từ đám mây.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun selectDate(isoDate: String) {
        _selectedDate.value = isoDate
    }

    fun shiftSelectedDate(deltaDays: Int) {
        _selectedDate.value = PayrollCalculator.shiftIsoDate(_selectedDate.value, deltaDays)
    }

    fun selectToday() {
        _selectedDate.value = PayrollCalculator.todayIsoDate()
    }

    fun shiftPayrollMonth(deltaMonths: Int) {
        _selectedPayrollMonth.value = PayrollCalculator.shiftMonthKey(_selectedPayrollMonth.value, deltaMonths)
    }

    fun saveEmployee(employee: Employee, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveEmployee(currentUserId, employee)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _messages.tryEmit(
                        if (employee.id.isBlank()) "Đã thêm nhân viên ${employee.fullName}"
                        else "Đã cập nhật thông tin ${employee.fullName}"
                    )
                    onSuccess()
                },
                onFailure = { e ->
                    _messages.tryEmit(toVietnameseError(e, "Không thể lưu nhân viên."))
                }
            )
        }
    }

    fun toggleEmployeeActive(employee: Employee) {
        viewModelScope.launch {
            val nextActive = !employee.active
            val result = repository.toggleEmployeeActive(currentUserId, employee.id, nextActive)
            result.fold(
                onSuccess = {
                    _messages.tryEmit(
                        if (nextActive) "Đã kích hoạt lại ${employee.fullName}"
                        else "Đã chuyển ${employee.fullName} sang đã nghỉ"
                    )
                },
                onFailure = { e ->
                    _messages.tryEmit(toVietnameseError(e, "Không thể cập nhật trạng thái."))
                }
            )
        }
    }

    fun deleteEmployee(employee: Employee, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteEmployee(currentUserId, employee.id)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _messages.tryEmit("Đã xóa nhân viên ${employee.fullName}")
                    onSuccess()
                },
                onFailure = { e ->
                    _messages.tryEmit(toVietnameseError(e, "Không thể xóa nhân viên."))
                }
            )
        }
    }

    fun quickCheckIn(employee: Employee, existing: AttendanceRecord?, settings: PayrollSettings) {
        val nowTime = PayrollCalculator.currentTimeHm()
        val isLate = nowTime > settings.defaultShiftStart
        val status = if (isLate) AttendanceStatus.LATE else AttendanceStatus.PRESENT
        saveAttendance(
            employeeId = employee.id,
            date = _selectedDate.value,
            status = status,
            checkInTime = nowTime,
            checkOutTime = existing?.checkOutTime,
            workUnits = status.defaultWorkUnits,
            workedHours = settings.standardHoursPerDay,
            overtimeHours = existing?.overtimeHours ?: 0.0,
            dailyBonus = existing?.dailyBonus ?: 0.0,
            dailyPenalty = existing?.dailyPenalty ?: 0.0,
            note = existing?.note,
            successToast = "Đã chấm vào cho ${employee.fullName} lúc $nowTime"
        )
    }

    fun quickCheckOut(employee: Employee, existing: AttendanceRecord?, settings: PayrollSettings) {
        val nowTime = PayrollCalculator.currentTimeHm()
        val status = existing?.statusEnum() ?: AttendanceStatus.PRESENT
        saveAttendance(
            employeeId = employee.id,
            date = _selectedDate.value,
            status = status,
            checkInTime = existing?.checkInTime ?: settings.defaultShiftStart,
            checkOutTime = nowTime,
            workUnits = existing?.workUnits ?: status.defaultWorkUnits,
            workedHours = existing?.workedHours ?: settings.standardHoursPerDay,
            overtimeHours = existing?.overtimeHours ?: 0.0,
            dailyBonus = existing?.dailyBonus ?: 0.0,
            dailyPenalty = existing?.dailyPenalty ?: 0.0,
            note = existing?.note,
            successToast = "Đã chấm ra cho ${employee.fullName} lúc $nowTime"
        )
    }

    fun markAllActivePresent(snapshot: WorkforceSnapshot) {
        viewModelScope.launch {
            val attendanceMap = snapshot.attendanceForSelectedDate
            val unmarked = snapshot.activeEmployees.filter { !attendanceMap.containsKey(it.id) }
            if (unmarked.isEmpty()) {
                _messages.tryEmit("Tất cả nhân viên đang làm đã được chấm công ngày này.")
                return@launch
            }
            _isSaving.value = true
            var successCount = 0
            for (emp in unmarked) {
                val res = repository.upsertAttendance(
                    userId = currentUserId,
                    employeeId = emp.id,
                    date = snapshot.selectedDate,
                    status = AttendanceStatus.PRESENT,
                    checkInTime = snapshot.settings.defaultShiftStart,
                    checkOutTime = snapshot.settings.defaultShiftEnd,
                    workUnits = 1.0,
                    workedHours = snapshot.settings.standardHoursPerDay,
                    overtimeHours = 0.0,
                    dailyBonus = 0.0,
                    dailyPenalty = 0.0,
                    note = null
                )
                if (res.isSuccess) successCount++
            }
            _isSaving.value = false
            _messages.tryEmit("Đã chấm đủ công cho $successCount nhân viên.")
        }
    }

    fun saveAttendance(
        employeeId: String,
        date: String,
        status: AttendanceStatus,
        checkInTime: String?,
        checkOutTime: String?,
        workUnits: Double,
        workedHours: Double,
        overtimeHours: Double,
        dailyBonus: Double,
        dailyPenalty: Double,
        note: String?,
        successToast: String = "Đã lưu chấm công.",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.upsertAttendance(
                userId = currentUserId,
                employeeId = employeeId,
                date = date,
                status = status,
                checkInTime = checkInTime,
                checkOutTime = checkOutTime,
                workUnits = workUnits,
                workedHours = workedHours,
                overtimeHours = overtimeHours,
                dailyBonus = dailyBonus,
                dailyPenalty = dailyPenalty,
                note = note
            )
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _messages.tryEmit(successToast)
                    onSuccess()
                },
                onFailure = { e ->
                    _messages.tryEmit(toVietnameseError(e, "Không thể lưu chấm công."))
                }
            )
        }
    }

    fun deleteAttendance(recordId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteAttendance(currentUserId, recordId)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _messages.tryEmit("Đã xóa bản ghi chấm công.")
                    onSuccess()
                },
                onFailure = { e ->
                    _messages.tryEmit(toVietnameseError(e, "Không thể xóa chấm công."))
                }
            )
        }
    }

    fun savePayrollAdjustment(
        employeeId: String,
        monthKey: String,
        bonusAmount: Double,
        deductionAmount: Double,
        advanceAmount: Double,
        paid: Boolean,
        paidDate: String?,
        note: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.upsertPayrollRecord(
                userId = currentUserId,
                employeeId = employeeId,
                monthKey = monthKey,
                bonusAmount = bonusAmount,
                deductionAmount = deductionAmount,
                advanceAmount = advanceAmount,
                paid = paid,
                paidDate = paidDate,
                note = note
            )
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _messages.tryEmit(
                        if (paid) "Đã cập nhật phiếu lương & xác nhận thanh toán."
                        else "Đã lưu điều chỉnh phiếu lương."
                    )
                    onSuccess()
                },
                onFailure = { e ->
                    _messages.tryEmit(toVietnameseError(e, "Không thể lưu phiếu lương."))
                }
            )
        }
    }

    fun saveSettings(settings: PayrollSettings) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveSettings(currentUserId, settings)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _messages.tryEmit("Đã lưu cài đặt tính lương.")
                },
                onFailure = { e ->
                    _messages.tryEmit(toVietnameseError(e, "Không thể lưu cài đặt."))
                }
            )
        }
    }

    private fun toVietnameseError(error: Throwable, fallback: String): String {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return when (fsError?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Không có quyền thực hiện thao tác này. Vui lòng kiểm tra lại dữ liệu hoặc đăng nhập lại."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Không có kết nối mạng. Vui lòng kiểm tra kết nối và thử lại."
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                "Hệ thống tạm thời đạt giới hạn truy vấn. Vui lòng thử lại sau."
            FirebaseFirestoreException.Code.NOT_FOUND ->
                "Không tìm thấy dữ liệu yêu cầu."
            else -> {
                if (error is IllegalArgumentException && !error.message.isNullOrBlank()) {
                    error.message!!
                } else {
                    fallback
                }
            }
        }
    }

    private data class Quadruple<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    private companion object {
        const val TAG = "WorkforceVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
