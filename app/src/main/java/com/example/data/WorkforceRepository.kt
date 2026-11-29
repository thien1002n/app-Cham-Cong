package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class WorkforceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Vui lòng đăng nhập Google trước khi thao tác dữ liệu.")
        check(uid == expectedUserId) { "Phiên đăng nhập đã thay đổi." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeSettings(userId: String): Flow<PayrollSettings> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/settings/payroll"
        emitAll(
            userDoc(userId).collection("settings").document("payroll")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PayrollSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: PayrollSettings(userId = userId)
                    } else {
                        PayrollSettings(userId = userId)
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeEmployees(userId: String): Flow<List<Employee>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/employees"
        emitAll(
            userDoc(userId).collection("employees")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Employee::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareByDescending<Employee> { it.active }.thenBy { it.employeeCode.lowercase() })
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeAttendanceForMonth(userId: String, monthKey: String): Flow<List<AttendanceRecord>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/attendance"
        emitAll(
            userDoc(userId).collection("attendance")
                .whereEqualTo("monthKey", monthKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observePayrollRecordsForMonth(userId: String, monthKey: String): Flow<List<PayrollRecord>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/payrollRecords"
        emitAll(
            userDoc(userId).collection("payrollRecords")
                .whereEqualTo("monthKey", monthKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PayrollRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveSettings(userId: String, settings: PayrollSettings): Result<Unit> {
        val path = "users/$userId/settings/payroll"
        return try {
            val uid = requireUserId(userId)
            val company = settings.companyName.trim().take(100)
            val stdDays = settings.standardWorkDays.coerceIn(1, 31)
            val stdHours = settings.standardHoursPerDay.coerceIn(1.0, 24.0)
            val shiftStart = settings.defaultShiftStart.trim().ifBlank { "08:00" }.take(10)
            val shiftEnd = settings.defaultShiftEnd.trim().ifBlank { "17:00" }.take(10)
            val otRate = settings.defaultOvertimeRate.coerceIn(1.0, 5.0)
            val insPct = settings.defaultInsurancePercent.coerceIn(0.0, 50.0)

            val docRef = userDoc(uid).collection("settings").document("payroll")
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "companyName" to company,
                        "standardWorkDays" to stdDays,
                        "standardHoursPerDay" to stdHours,
                        "defaultShiftStart" to shiftStart,
                        "defaultShiftEnd" to shiftEnd,
                        "defaultOvertimeRate" to otRate,
                        "defaultInsurancePercent" to insPct,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "companyName" to company,
                        "standardWorkDays" to stdDays,
                        "standardHoursPerDay" to stdHours,
                        "defaultShiftStart" to shiftStart,
                        "defaultShiftEnd" to shiftEnd,
                        "defaultOvertimeRate" to otRate,
                        "defaultInsurancePercent" to insPct,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveEmployee(userId: String, employee: Employee): Result<Unit> {
        val isUpdate = employee.id.isNotBlank()
        var path = "users/$userId/employees/${employee.id.ifBlank { "new" }}"
        return try {
            val uid = requireUserId(userId)
            val code = employee.employeeCode.trim().take(20)
            val name = employee.fullName.trim().take(100)
            val dept = employee.department.trim().ifBlank { "Khác" }.take(60)
            val pos = employee.position.trim().ifBlank { "Nhân viên" }.take(60)
            val phone = employee.phone?.trim()?.take(20)?.ifBlank { null }

            require(code.isNotEmpty()) { "Mã nhân viên không được để trống." }
            require(name.isNotEmpty()) { "Họ tên nhân viên không được để trống." }

            val salaryType = SalaryType.fromRaw(employee.salaryType).name
            val baseSalary = employee.baseSalary.coerceIn(0.0, 10_000_000_000.0)
            val allowance = employee.monthlyAllowance.coerceIn(0.0, 1_000_000_000.0)
            val otRate = employee.overtimeMultiplier.coerceIn(1.0, 5.0)
            val stdDays = employee.standardWorkDays.coerceIn(1, 31)
            val insPct = employee.insurancePercent.coerceIn(0.0, 50.0)

            val colRef = userDoc(uid).collection("employees")
            if (isUpdate) {
                val docRef = colRef.document(employee.id)
                path = docRef.path
                val updateMap = mutableMapOf<String, Any?>(
                    "employeeCode" to code,
                    "fullName" to name,
                    "department" to dept,
                    "position" to pos,
                    "phone" to phone,
                    "salaryType" to salaryType,
                    "baseSalary" to baseSalary,
                    "monthlyAllowance" to allowance,
                    "overtimeMultiplier" to otRate,
                    "standardWorkDays" to stdDays,
                    "insurancePercent" to insPct,
                    "active" to employee.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            } else {
                val docRef = colRef.document()
                path = docRef.path
                val createMap = mapOf<String, Any?>(
                    "userId" to uid,
                    "employeeCode" to code,
                    "fullName" to name,
                    "department" to dept,
                    "position" to pos,
                    "phone" to phone,
                    "salaryType" to salaryType,
                    "baseSalary" to baseSalary,
                    "monthlyAllowance" to allowance,
                    "overtimeMultiplier" to otRate,
                    "standardWorkDays" to stdDays,
                    "insurancePercent" to insPct,
                    "active" to employee.active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isUpdate) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleEmployeeActive(userId: String, employeeId: String, active: Boolean): Result<Unit> {
        val path = "users/$userId/employees/$employeeId"
        return try {
            val uid = requireUserId(userId)
            require(employeeId.isNotBlank()) { "Thiếu mã định danh nhân viên." }
            userDoc(uid).collection("employees").document(employeeId)
                .update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEmployee(userId: String, employeeId: String): Result<Unit> {
        val path = "users/$userId/employees/$employeeId"
        return try {
            val uid = requireUserId(userId)
            require(employeeId.isNotBlank()) { "Thiếu mã định danh nhân viên." }
            userDoc(uid).collection("employees").document(employeeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertAttendance(
        userId: String,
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
        note: String?
    ): Result<Unit> {
        val recordId = "${employeeId}_${date}"
        val path = "users/$userId/attendance/$recordId"
        return try {
            val uid = requireUserId(userId)
            require(employeeId.isNotBlank()) { "Thiếu thông tin nhân viên." }
            require(date.length == 10) { "Ngày chấm công không hợp lệ." }
            val monthKey = date.substring(0, 7)

            val cleanCheckIn = checkInTime?.trim()?.take(10)?.ifBlank { null }
            val cleanCheckOut = checkOutTime?.trim()?.take(10)?.ifBlank { null }
            val cleanNote = note?.trim()?.take(250)?.ifBlank { null }

            val docRef = userDoc(uid).collection("attendance").document(recordId)
            val exists = docRef.get().await().exists()

            if (exists) {
                val updatePayload = mutableMapOf<String, Any?>(
                    "status" to status.name,
                    "checkInTime" to cleanCheckIn,
                    "checkOutTime" to cleanCheckOut,
                    "workUnits" to workUnits.coerceIn(0.0, 2.0),
                    "workedHours" to workedHours.coerceIn(0.0, 24.0),
                    "overtimeHours" to overtimeHours.coerceIn(0.0, 16.0),
                    "dailyBonus" to dailyBonus.coerceIn(0.0, 100_000_000.0),
                    "dailyPenalty" to dailyPenalty.coerceIn(0.0, 100_000_000.0),
                    "note" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf<String, Any?>(
                    "userId" to uid,
                    "employeeId" to employeeId,
                    "date" to date,
                    "monthKey" to monthKey,
                    "status" to status.name,
                    "checkInTime" to cleanCheckIn,
                    "checkOutTime" to cleanCheckOut,
                    "workUnits" to workUnits.coerceIn(0.0, 2.0),
                    "workedHours" to workedHours.coerceIn(0.0, 24.0),
                    "overtimeHours" to overtimeHours.coerceIn(0.0, 16.0),
                    "dailyBonus" to dailyBonus.coerceIn(0.0, 100_000_000.0),
                    "dailyPenalty" to dailyPenalty.coerceIn(0.0, 100_000_000.0),
                    "note" to cleanNote,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAttendance(userId: String, recordId: String): Result<Unit> {
        val path = "users/$userId/attendance/$recordId"
        return try {
            val uid = requireUserId(userId)
            require(recordId.isNotBlank()) { "Thiếu mã chấm công." }
            userDoc(uid).collection("attendance").document(recordId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertPayrollRecord(
        userId: String,
        employeeId: String,
        monthKey: String,
        bonusAmount: Double,
        deductionAmount: Double,
        advanceAmount: Double,
        paid: Boolean,
        paidDate: String?,
        note: String?
    ): Result<Unit> {
        val payrollId = "${employeeId}_${monthKey}"
        val path = "users/$userId/payrollRecords/$payrollId"
        return try {
            val uid = requireUserId(userId)
            require(employeeId.isNotBlank()) { "Thiếu thông tin nhân viên." }
            require(monthKey.length == 7) { "Tháng lương không hợp lệ." }

            val cleanPaidDate = if (paid) (paidDate?.trim()?.take(20)?.ifBlank { null } ?: PayrollCalculator.todayIsoDate()) else null
            val cleanNote = note?.trim()?.take(300)?.ifBlank { null }

            val docRef = userDoc(uid).collection("payrollRecords").document(payrollId)
            val exists = docRef.get().await().exists()

            if (exists) {
                val updateMap = mutableMapOf<String, Any?>(
                    "bonusAmount" to bonusAmount.coerceIn(0.0, 1_000_000_000.0),
                    "deductionAmount" to deductionAmount.coerceIn(0.0, 1_000_000_000.0),
                    "advanceAmount" to advanceAmount.coerceIn(0.0, 1_000_000_000.0),
                    "paid" to paid,
                    "paidDate" to cleanPaidDate,
                    "note" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            } else {
                val createMap = mapOf<String, Any?>(
                    "userId" to uid,
                    "employeeId" to employeeId,
                    "monthKey" to monthKey,
                    "bonusAmount" to bonusAmount.coerceIn(0.0, 1_000_000_000.0),
                    "deductionAmount" to deductionAmount.coerceIn(0.0, 1_000_000_000.0),
                    "advanceAmount" to advanceAmount.coerceIn(0.0, 1_000_000_000.0),
                    "paid" to paid,
                    "paidDate" to cleanPaidDate,
                    "note" to cleanNote,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
