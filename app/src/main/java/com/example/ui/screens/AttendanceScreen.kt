package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.Employee
import com.example.data.PayrollCalculator
import com.example.data.PayrollSettings
import com.example.ui.components.AttendanceStatusPill
import com.example.ui.components.EmployeeMonogramAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HeroMetricPill
import com.example.ui.components.statusAccentColor
import com.example.ui.theme.DeepTeal
import com.example.ui.theme.DeepTealDark
import com.example.ui.theme.JadeEmerald
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.WarmAmber
import com.example.viewmodel.WorkforceSnapshot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    snapshot: WorkforceSnapshot,
    isSaving: Boolean,
    onSelectDate: (String) -> Unit,
    onShiftDate: (Int) -> Unit,
    onSelectToday: () -> Unit,
    onQuickCheckIn: (Employee, AttendanceRecord?) -> Unit,
    onQuickCheckOut: (Employee, AttendanceRecord?) -> Unit,
    onMarkAllPresent: () -> Unit,
    onSaveAttendance: (
        employeeId: String,
        status: AttendanceStatus,
        checkInTime: String?,
        checkOutTime: String?,
        workUnits: Double,
        workedHours: Double,
        overtimeHours: Double,
        dailyBonus: Double,
        dailyPenalty: Double,
        note: String?,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteAttendance: (String, () -> Unit) -> Unit,
    onNavigateToEmployees: () -> Unit
) {
    val activeEmployees = snapshot.activeEmployees
    val attendanceMap = snapshot.attendanceForSelectedDate
    val todayIso = remember { PayrollCalculator.todayIsoDate() }
    val weekDates = remember(snapshot.selectedDate) {
        PayrollCalculator.weekDatesAround(snapshot.selectedDate)
    }

    var editingPair by remember { mutableStateOf<Pair<Employee, AttendanceRecord?>?>(null) }

    val checkedCount = activeEmployees.count { attendanceMap.containsKey(it.id) }
    val presentOrLateCount = activeEmployees.count { emp ->
        val st = attendanceMap[emp.id]?.statusEnum()
        st == AttendanceStatus.PRESENT || st == AttendanceStatus.LATE || st == AttendanceStatus.HALF_DAY
    }
    val totalOvertimeToday = activeEmployees.sumOf { emp ->
        attendanceMap[emp.id]?.overtimeHours ?: 0.0
    }
    val unmarkedCount = activeEmployees.size - checkedCount

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("attendance_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Daily Summary Banner
        item(key = "hero_banner") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(DeepTealDark, DeepTeal, Color(0xFF14636F))
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = snapshot.settings.companyName.ifBlank { "Chấm công hằng ngày" },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = PayrollCalculator.formatDateDisplayVi(snapshot.selectedDate),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                        if (snapshot.selectedDate != todayIso) {
                            Surface(
                                onClick = onSelectToday,
                                color = Color.White.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("jump_today_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarToday,
                                        contentDescription = "Về hôm nay",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Hôm nay",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroMetricPill(
                            label = "Đã chấm",
                            value = "$checkedCount/${activeEmployees.size}",
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricPill(
                            label = "Đi làm",
                            value = "$presentOrLateCount người",
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricPill(
                            label = "Tăng ca",
                            value = PayrollCalculator.formatHours(totalOvertimeToday),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Interactive Week Date Strip
        item(key = "week_strip") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { onShiftDate(-7) },
                            modifier = Modifier.testTag("prev_week_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Tuần trước"
                            )
                        }
                        Text(
                            text = PayrollCalculator.formatMonthDisplay(snapshot.selectedDate.substring(0, 7)),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = { onShiftDate(7) },
                            modifier = Modifier.testTag("next_week_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Tuần sau"
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        weekDates.forEach { dateIso ->
                            val isSelected = dateIso == snapshot.selectedDate
                            val isToday = dateIso == todayIso
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable { onSelectDate(dateIso) }
                                    .padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = PayrollCalculator.shortWeekdayVi(dateIso),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) Color.White.copy(alpha = 0.85f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = PayrollCalculator.dayOfMonthStr(dateIso),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isSelected) Color.White
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Batch Action Row
        if (activeEmployees.isNotEmpty()) {
            item(key = "batch_action") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Danh sách chấm công (${activeEmployees.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (unmarkedCount > 0) {
                        FilledTonalButton(
                            onClick = onMarkAllPresent,
                            enabled = !isSaving,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("mark_all_present_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Đủ công ($unmarkedCount)",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        // 4. Empty State or Employee Attendance Cards
        if (activeEmployees.isEmpty()) {
            item(key = "empty_employees") {
                EmptyStateCard(
                    icon = Icons.Rounded.PersonAdd,
                    title = "Chưa có nhân viên đang làm việc",
                    subtitle = "Hãy thêm nhân viên đầu tiên để bắt đầu chấm công hằng ngày và tự động tính lương cuối tháng.",
                    actionLabel = stringResource(R.string.action_add_employee),
                    onActionClick = onNavigateToEmployees
                )
            }
        } else {
            items(activeEmployees, key = { it.id }) { employee ->
                val record = attendanceMap[employee.id]
                EmployeeAttendanceCard(
                    employee = employee,
                    record = record,
                    isSaving = isSaving,
                    onQuickCheckIn = { onQuickCheckIn(employee, record) },
                    onQuickCheckOut = { onQuickCheckOut(employee, record) },
                    onEditClick = { editingPair = employee to record }
                )
            }
        }
    }

    // Detailed Attendance Bottom Sheet
    editingPair?.let { (employee, existingRecord) ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingPair = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            AttendanceEditorSheetContent(
                employee = employee,
                dateIso = snapshot.selectedDate,
                existingRecord = existingRecord,
                settings = snapshot.settings,
                isSaving = isSaving,
                onSave = { status, checkIn, checkOut, units, hours, ot, bonus, penalty, note ->
                    onSaveAttendance(
                        employee.id,
                        status,
                        checkIn,
                        checkOut,
                        units,
                        hours,
                        ot,
                        bonus,
                        penalty,
                        note
                    ) {
                        editingPair = null
                    }
                },
                onDelete = if (existingRecord != null) {
                    {
                        onDeleteAttendance(existingRecord.id) {
                            editingPair = null
                        }
                    }
                } else null,
                onDismiss = { editingPair = null }
            )
        }
    }
}

@Composable
private fun EmployeeAttendanceCard(
    employee: Employee,
    record: AttendanceRecord?,
    isSaving: Boolean,
    onQuickCheckIn: () -> Unit,
    onQuickCheckOut: () -> Unit,
    onEditClick: () -> Unit
) {
    val status = record?.statusEnum()
    val accent = statusAccentColor(status)

    Card(
        onClick = onEditClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (record != null) 1.2.dp else 1.dp,
            color = if (record != null) accent.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("attendance_card_${employee.employeeCode}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                EmployeeMonogramAvatar(
                    fullName = employee.fullName,
                    department = employee.department
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = employee.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${employee.employeeCode} • ${employee.position}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                AttendanceStatusPill(status = status)
            }

            if (record != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val timeRange = buildString {
                        append(record.checkInTime ?: "--:--")
                        append(" - ")
                        append(record.checkOutTime ?: "--:--")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = timeRange,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${PayrollCalculator.formatWorkUnits(record.workUnits)} công",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (record.overtimeHours > 0.0) {
                        Surface(
                            color = WarmAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "+${PayrollCalculator.formatHours(record.overtimeHours)} TC",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = WarmAmber,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (!record.note.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = record.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (record?.checkInTime.isNullOrBlank()) {
                    FilledTonalButton(
                        onClick = onQuickCheckIn,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Login,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Chấm vào", style = MaterialTheme.typography.labelMedium)
                    }
                } else if (record?.checkOutTime.isNullOrBlank()) {
                    Button(
                        onClick = onQuickCheckOut,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = JadeEmerald),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Chấm ra", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    Surface(
                        color = JadeEmerald.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = JadeEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Hoàn tất ca",
                                style = MaterialTheme.typography.labelMedium,
                                color = JadeEmerald
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onEditClick,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditCalendar,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chi tiết", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttendanceEditorSheetContent(
    employee: Employee,
    dateIso: String,
    existingRecord: AttendanceRecord?,
    settings: PayrollSettings,
    isSaving: Boolean,
    onSave: (
        status: AttendanceStatus,
        checkInTime: String?,
        checkOutTime: String?,
        workUnits: Double,
        workedHours: Double,
        overtimeHours: Double,
        dailyBonus: Double,
        dailyPenalty: Double,
        note: String?
    ) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var status by remember { mutableStateOf(existingRecord?.statusEnum() ?: AttendanceStatus.PRESENT) }
    var checkIn by remember { mutableStateOf(existingRecord?.checkInTime ?: settings.defaultShiftStart) }
    var checkOut by remember { mutableStateOf(existingRecord?.checkOutTime ?: settings.defaultShiftEnd) }
    var workUnitsText by remember {
        mutableStateOf(
            (existingRecord?.workUnits ?: status.defaultWorkUnits).toString()
        )
    }
    var workedHoursText by remember {
        mutableStateOf(
            (existingRecord?.workedHours ?: settings.standardHoursPerDay).toString()
        )
    }
    var overtimeText by remember {
        mutableStateOf(
            if ((existingRecord?.overtimeHours ?: 0.0) > 0.0) existingRecord!!.overtimeHours.toString() else "0"
        )
    }
    var bonusText by remember {
        mutableStateOf(
            if ((existingRecord?.dailyBonus ?: 0.0) > 0.0) existingRecord!!.dailyBonus.toLong().toString() else ""
        )
    }
    var penaltyText by remember {
        mutableStateOf(
            if ((existingRecord?.dailyPenalty ?: 0.0) > 0.0) existingRecord!!.dailyPenalty.toLong().toString() else ""
        )
    }
    var note by remember { mutableStateOf(existingRecord?.note ?: "") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = employee.fullName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${PayrollCalculator.formatDateDisplayVi(dateIso)} • ${employee.employeeCode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete, enabled = !isSaving) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Xóa chấm công ngày này",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        Text(
            text = "Trạng thái ngày công",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AttendanceStatus.entries.forEach { item ->
                FilterChip(
                    selected = status == item,
                    onClick = {
                        status = item
                        workUnitsText = item.defaultWorkUnits.toString()
                        workedHoursText = if (item.defaultWorkUnits > 0.0) {
                            (settings.standardHoursPerDay * item.defaultWorkUnits).toString()
                        } else {
                            "0"
                        }
                        if (item == AttendanceStatus.ABSENT || item == AttendanceStatus.UNPAID_LEAVE || item == AttendanceStatus.PAID_LEAVE) {
                            checkIn = ""
                            checkOut = ""
                            overtimeText = "0"
                        } else if (checkIn.isBlank()) {
                            checkIn = settings.defaultShiftStart
                            checkOut = settings.defaultShiftEnd
                        }
                    },
                    label = { Text(item.labelVi) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = checkIn,
                onValueChange = { checkIn = it.take(10) },
                label = { Text("Giờ vào (vd: 08:00)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = checkOut,
                onValueChange = { checkOut = it.take(10) },
                label = { Text("Giờ ra (vd: 17:00)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = workUnitsText,
                onValueChange = { workUnitsText = it },
                label = { Text("Hệ số công") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = workedHoursText,
                onValueChange = { workedHoursText = it },
                label = { Text("Giờ thường") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = overtimeText,
                onValueChange = { overtimeText = it },
                label = { Text("Giờ tăng ca") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = bonusText,
                onValueChange = { bonusText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Thưởng ngày (₫)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = penaltyText,
                onValueChange = { penaltyText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Phạt / Trừ (₫)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(250) },
            label = { Text("Ghi chú (tùy chọn)") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Text(stringResource(R.string.action_cancel))
            }
            Button(
                onClick = {
                    val units = workUnitsText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 2.0)
                        ?: status.defaultWorkUnits
                    val hours = workedHoursText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 24.0)
                        ?: (settings.standardHoursPerDay * units)
                    val ot = overtimeText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 16.0) ?: 0.0
                    val bonus = bonusText.toDoubleOrNull()?.coerceIn(0.0, 100_000_000.0) ?: 0.0
                    val penalty = penaltyText.toDoubleOrNull()?.coerceIn(0.0, 100_000_000.0) ?: 0.0
                    onSave(
                        status,
                        checkIn.ifBlank { null },
                        checkOut.ifBlank { null },
                        units,
                        hours,
                        ot,
                        bonus,
                        penalty,
                        note.ifBlank { null }
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(2f)
                    .height(50.dp)
                    .testTag("save_attendance_button")
            ) {
                Text("Lưu chấm công")
            }
        }
    }
}
