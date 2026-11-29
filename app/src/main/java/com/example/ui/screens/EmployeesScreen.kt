package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.data.Employee
import com.example.data.PayrollCalculator
import com.example.data.PayrollSettings
import com.example.data.SalaryType
import com.example.ui.components.EmployeeMonogramAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HeroMetricPill
import com.example.ui.components.MonoAmountText
import com.example.ui.theme.DeepTeal
import com.example.ui.theme.DeepTealDark
import com.example.ui.theme.JadeContainer
import com.example.ui.theme.OnJadeContainer
import com.example.viewmodel.WorkforceSnapshot

private val DEFAULT_DEPARTMENTS = listOf(
    "Kinh doanh",
    "Kỹ thuật",
    "Kế toán",
    "Vận hành",
    "Nhân sự",
    "Khác"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeesScreen(
    snapshot: WorkforceSnapshot,
    isSaving: Boolean,
    showAddSheetExternal: Boolean,
    onDismissExternalAdd: () -> Unit,
    onSaveEmployee: (Employee, () -> Unit) -> Unit,
    onToggleActive: (Employee) -> Unit,
    onDeleteEmployee: (Employee, () -> Unit) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedDept by remember { mutableStateOf("Tất cả") }
    var editingEmployee by remember { mutableStateOf<Employee?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var confirmDeleteEmployee by remember { mutableStateOf<Employee?>(null) }

    val isEditorVisible = showCreateSheet || showAddSheetExternal || editingEmployee != null

    val departments = remember(snapshot.employees) {
        val fromData = snapshot.employees.map { it.department }.filter { it.isNotBlank() }
        listOf("Tất cả") + (DEFAULT_DEPARTMENTS + fromData).distinct()
    }

    val filteredEmployees = remember(snapshot.employees, searchQuery, selectedDept) {
        snapshot.employees.filter { emp ->
            val matchesDept = selectedDept == "Tất cả" || emp.department == selectedDept
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                emp.fullName.lowercase().contains(q) ||
                emp.employeeCode.lowercase().contains(q) ||
                emp.position.lowercase().contains(q) ||
                emp.department.lowercase().contains(q)
            matchesDept && matchesSearch
        }
    }

    val nextSuggestedCode = remember(snapshot.employees) {
        val existingNumbers = snapshot.employees.mapNotNull { emp ->
            emp.employeeCode.removePrefix("NV").removePrefix("nv").toIntOrNull()
        }
        val nextNum = (existingNumbers.maxOrNull() ?: snapshot.employees.size) + 1
        "NV%03d".format(nextNum)
    }

    val activeCount = snapshot.activeEmployees.size
    val totalMonthlyBase = remember(snapshot.activeEmployees) {
        snapshot.activeEmployees.sumOf { emp ->
            when (emp.salaryTypeEnum()) {
                SalaryType.MONTHLY -> emp.baseSalary
                SalaryType.DAILY -> emp.baseSalary * emp.standardWorkDays
                SalaryType.HOURLY -> emp.baseSalary * emp.standardWorkDays * snapshot.settings.standardHoursPerDay
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("employees_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Directory Banner
        item(key = "employee_summary_hero") {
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
                                text = "DANH SÁCH NHÂN VIÊN",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White.copy(alpha = 0.82f)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${snapshot.employees.size} nhân sự trong hệ thống",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                        Surface(
                            onClick = { showCreateSheet = true },
                            color = Color.White,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("add_employee_header_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Thêm nhân viên",
                                    tint = DeepTeal,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Thêm mới",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = DeepTeal
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroMetricPill(
                            label = "Đang làm việc",
                            value = "$activeCount người",
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricPill(
                            label = "Quỹ lương cơ bản",
                            value = PayrollCalculator.formatVnd(totalMonthlyBase),
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                }
            }
        }

        // 2. Search bar
        item(key = "search_bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Tìm theo tên, chức vụ, mã NV…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("employee_search_input")
            )
        }

        // 3. Department filter chips
        item(key = "dept_filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                departments.forEach { dept ->
                    FilterChip(
                        selected = selectedDept == dept,
                        onClick = { selectedDept = dept },
                        label = { Text(dept) }
                    )
                }
            }
        }

        // 4. Employee cards or Empty state
        if (filteredEmployees.isEmpty()) {
            item(key = "empty_state") {
                EmptyStateCard(
                    icon = Icons.Rounded.Groups,
                    title = if (snapshot.employees.isEmpty()) "Chưa có nhân viên nào" else "Không tìm thấy nhân viên phù hợp",
                    subtitle = if (snapshot.employees.isEmpty()) {
                        "Thêm nhân viên với tên, chức vụ và mức lương để lưu trữ trên đám mây và bắt đầu chấm công."
                    } else {
                        "Thử xóa từ khóa tìm kiếm hoặc chọn phòng ban khác."
                    },
                    actionLabel = if (snapshot.employees.isEmpty()) stringResource(R.string.action_add_employee) else null,
                    onActionClick = if (snapshot.employees.isEmpty()) ({ showCreateSheet = true }) else null
                )
            }
        } else {
            items(filteredEmployees, key = { it.id }) { emp ->
                EmployeeCard(
                    employee = emp,
                    isSaving = isSaving,
                    onEditClick = { editingEmployee = emp },
                    onDeleteClick = { confirmDeleteEmployee = emp },
                    onToggleActive = { onToggleActive(emp) }
                )
            }
        }
    }

    // Add / Edit Employee Sheet
    if (isEditorVisible) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val initialEmp = editingEmployee
        ModalBottomSheet(
            onDismissRequest = {
                editingEmployee = null
                showCreateSheet = false
                onDismissExternalAdd()
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            EmployeeEditorSheetContent(
                initial = initialEmp,
                suggestedCode = nextSuggestedCode,
                settings = snapshot.settings,
                isSaving = isSaving,
                onSave = { updatedEmp ->
                    onSaveEmployee(updatedEmp) {
                        editingEmployee = null
                        showCreateSheet = false
                        onDismissExternalAdd()
                    }
                },
                onDismiss = {
                    editingEmployee = null
                    showCreateSheet = false
                    onDismissExternalAdd()
                }
            )
        }
    }

    // Delete Confirmation Dialog
    confirmDeleteEmployee?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteEmployee = null },
            title = { Text("Xác nhận xóa nhân viên") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Bạn có chắc muốn xóa nhân viên sau khỏi danh sách?")
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "${target.fullName} (${target.employeeCode})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Chức vụ: ${target.position}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Mức lương: ${PayrollCalculator.formatVnd(target.baseSalary)} ${target.salaryTypeEnum().unitSuffixVi}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = "Thao tác này sẽ xóa vĩnh viễn hồ sơ trên Firebase Firestore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEmployee(target) {
                            confirmDeleteEmployee = null
                            editingEmployee = null
                            showCreateSheet = false
                            onDismissExternalAdd()
                        }
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_employee_button")
                ) {
                    Text("Xóa nhân viên")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteEmployee = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun EmployeeCard(
    employee: Employee,
    isSaving: Boolean,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onToggleActive: () -> Unit
) {
    val salaryType = employee.salaryTypeEnum()

    Card(
        onClick = onEditClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("employee_card_${employee.employeeCode}")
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = employee.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = if (employee.active) JadeContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (employee.active) "Đang làm" else "Đã nghỉ",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (employee.active) OnJadeContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${employee.position} • ${employee.department} (${employee.employeeCode})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = employee.active,
                    onCheckedChange = { onToggleActive() },
                    enabled = !isSaving
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Salary highlight strip
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Mức lương (${salaryType.labelVi})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MonoAmountText(
                            text = "${PayrollCalculator.formatVnd(employee.baseSalary)} ${salaryType.unitSuffixVi}",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    if (employee.monthlyAllowance > 0.0) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Phụ cấp",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            MonoAmountText(
                                text = "+${PayrollCalculator.formatVnd(employee.monthlyAllowance)}",
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            if (!employee.phone.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Phone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = employee.phone,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.height(10.dp))

            // Direct Edit & Delete Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onEditClick,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .testTag("edit_employee_button_${employee.employeeCode}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Sửa thông tin ${employee.fullName}",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sửa thông tin", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onDeleteClick,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(0.7f)
                        .heightIn(min = 44.dp)
                        .testTag("delete_employee_button_${employee.employeeCode}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Xóa ${employee.fullName}",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Xóa", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun EmployeeEditorSheetContent(
    initial: Employee?,
    suggestedCode: String,
    settings: PayrollSettings,
    isSaving: Boolean,
    onSave: (Employee) -> Unit,
    onDismiss: () -> Unit
) {
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var position by remember { mutableStateOf(initial?.position ?: "") }
    var salaryType by remember { mutableStateOf(initial?.salaryTypeEnum() ?: SalaryType.MONTHLY) }
    var baseSalaryText by remember {
        mutableStateOf(
            if (initial != null && initial.baseSalary > 0.0) initial.baseSalary.toLong().toString() else ""
        )
    }

    // Secondary / payroll config fields (pre-filled with smart defaults)
    var showAdvanced by remember { mutableStateOf(initial != null) }
    var code by remember { mutableStateOf(initial?.employeeCode ?: suggestedCode) }
    var department by remember { mutableStateOf(initial?.department ?: "Kinh doanh") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var allowanceText by remember {
        mutableStateOf(
            if (initial != null && initial.monthlyAllowance > 0.0) initial.monthlyAllowance.toLong().toString() else "0"
        )
    }
    var overtimeRateText by remember {
        mutableStateOf((initial?.overtimeMultiplier ?: settings.defaultOvertimeRate).toString())
    }
    var stdDaysText by remember {
        mutableStateOf((initial?.standardWorkDays ?: settings.standardWorkDays).toString())
    }
    var insuranceText by remember {
        mutableStateOf((initial?.insurancePercent ?: settings.defaultInsurancePercent).toString())
    }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedSalary = baseSalaryText.toDoubleOrNull() ?: 0.0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (initial == null) "Thêm nhân viên mới" else "Sửa thông tin nhân viên",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (!validationError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Core Field 1: Tên nhân viên
        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it.take(100) },
            label = { Text("Họ và tên nhân viên *") },
            placeholder = { Text("Ví dụ: Nguyễn Văn An") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("employee_name_input")
        )

        // Core Field 2: Chức vụ
        OutlinedTextField(
            value = position,
            onValueChange = { position = it.take(60) },
            label = { Text("Chức vụ *") },
            placeholder = { Text("Ví dụ: Nhân viên kinh doanh, Kế toán…") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("employee_position_input")
        )

        // Core Field 3: Hình thức & Mức lương
        Text(
            text = "Hình thức tính lương",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SalaryType.entries.forEach { type ->
                FilterChip(
                    selected = salaryType == type,
                    onClick = { salaryType = type },
                    label = { Text(type.labelVi) }
                )
            }
        }

        OutlinedTextField(
            value = baseSalaryText,
            onValueChange = { baseSalaryText = it.filter { ch -> ch.isDigit() }.take(11) },
            label = { Text("Mức lương cơ bản (VNĐ) *") },
            placeholder = { Text("Ví dụ: 12000000") },
            supportingText = {
                Text(
                    text = if (parsedSalary > 0.0) {
                        "Hiển thị: ${PayrollCalculator.formatVnd(parsedSalary)} ${salaryType.unitSuffixVi}"
                    } else {
                        "Nhập số tiền bằng VNĐ (không cần dấu chấm)"
                    }
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("employee_salary_input")
        )

        // Quick salary presets when Monthly is selected
        if (salaryType == SalaryType.MONTHLY) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "8 triệu" to "8000000",
                    "10 triệu" to "10000000",
                    "12 triệu" to "12000000",
                    "15 triệu" to "15000000",
                    "20 triệu" to "20000000"
                ).forEach { (label, raw) ->
                    SuggestionChip(
                        onClick = { baseSalaryText = raw },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Expandable Additional Payroll & HR Fields
        Surface(
            onClick = { showAdvanced = !showAdvanced },
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Thông tin bổ sung & cấu hình lương",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Mã NV ($code), phòng ban ($department), phụ cấp, BHXH",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (showAdvanced) "Thu gọn" else "Mở rộng"
                )
            }
        }

        AnimatedVisibility(visible = showAdvanced) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.take(20) },
                        label = { Text("Mã NV") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.42f)
                            .testTag("employee_code_input")
                    )
                    OutlinedTextField(
                        value = department,
                        onValueChange = { department = it.take(60) },
                        label = { Text("Phòng ban") },
                        singleLine = true,
                        modifier = Modifier.weight(0.58f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(20) },
                        label = { Text("Số điện thoại") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = allowanceText,
                        onValueChange = { allowanceText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Phụ cấp/tháng (₫)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = stdDaysText,
                        onValueChange = { stdDaysText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Công chuẩn") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = overtimeRateText,
                        onValueChange = { overtimeRateText = it },
                        label = { Text("Hệ số TC") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = insuranceText,
                        onValueChange = { insuranceText = it },
                        label = { Text("BHXH (%)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Trạng thái đang làm việc",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 20.dp),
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
                    val trimmedName = fullName.trim()
                    val trimmedPosition = position.trim()
                    val salaryVal = baseSalaryText.toDoubleOrNull()
                    when {
                        trimmedName.isEmpty() -> {
                            validationError = "Vui lòng nhập họ và tên nhân viên."
                            return@Button
                        }
                        trimmedPosition.isEmpty() -> {
                            validationError = "Vui lòng nhập chức vụ của nhân viên."
                            return@Button
                        }
                        salaryVal == null || salaryVal <= 0.0 -> {
                            validationError = "Vui lòng nhập mức lương hợp lệ lớn hơn 0."
                            return@Button
                        }
                    }
                    validationError = null
                    val emp = Employee(
                        id = initial?.id ?: "",
                        userId = initial?.userId ?: "",
                        employeeCode = code.trim().ifBlank { suggestedCode },
                        fullName = trimmedName,
                        department = department.trim().ifBlank { "Khác" },
                        position = trimmedPosition,
                        phone = phone.trim().ifBlank { null },
                        salaryType = salaryType.name,
                        baseSalary = salaryVal.coerceIn(0.0, 10_000_000_000.0),
                        monthlyAllowance = allowanceText.toDoubleOrNull()?.coerceIn(0.0, 1_000_000_000.0) ?: 0.0,
                        overtimeMultiplier = overtimeRateText.replace(",", ".").toDoubleOrNull()?.coerceIn(1.0, 5.0) ?: 1.5,
                        standardWorkDays = stdDaysText.toIntOrNull()?.coerceIn(1, 31) ?: 26,
                        insurancePercent = insuranceText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 0.0,
                        active = active
                    )
                    onSave(emp)
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(2f)
                    .height(50.dp)
                    .testTag("save_employee_button")
            ) {
                Text(if (initial == null) "Thêm nhân viên" else stringResource(R.string.action_save))
            }
        }
    }
}
