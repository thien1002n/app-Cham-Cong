package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ComputedPayslip
import com.example.data.PayrollCalculator
import com.example.ui.components.EmployeeMonogramAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HeroMetricPill
import com.example.ui.components.MonoAmountText
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.CoralCrimson
import com.example.ui.theme.DeepTeal
import com.example.ui.theme.DeepTealDark
import com.example.ui.theme.JadeContainer
import com.example.ui.theme.JadeEmerald
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OnAmberContainer
import com.example.ui.theme.OnJadeContainer
import com.example.viewmodel.WorkforceSnapshot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayrollScreen(
    snapshot: WorkforceSnapshot,
    isSaving: Boolean,
    onShiftMonth: (Int) -> Unit,
    onSavePayrollAdjustment: (
        employeeId: String,
        monthKey: String,
        bonusAmount: Double,
        deductionAmount: Double,
        advanceAmount: Double,
        paid: Boolean,
        paidDate: String?,
        note: String?,
        onSuccess: () -> Unit
    ) -> Unit,
    onNavigateToEmployees: () -> Unit
) {
    val context = LocalContext.current
    var selectedPayslipEmpId by remember { mutableStateOf<String?>(null) }

    val payslips = snapshot.payslips
    val totalNetPay = payslips.sumOf { it.netPay }
    val totalGrossPay = payslips.sumOf { it.grossPay }
    val totalDeductions = payslips.sumOf { it.totalDeductions }
    val paidCount = payslips.count { it.paid }

    val activeSheetPayslip = remember(payslips, selectedPayslipEmpId) {
        payslips.firstOrNull { it.employee.id == selectedPayslipEmpId }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("payroll_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Month Switcher + Hero Payroll Card
        item(key = "payroll_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(DeepTealDark, DeepTeal, Color(0xFF0E6E5D))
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
                        IconButton(
                            onClick = { onShiftMonth(-1) },
                            modifier = Modifier.testTag("prev_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Tháng trước",
                                tint = Color.White
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "BẢNG LƯƠNG ${PayrollCalculator.formatMonthDisplay(snapshot.selectedMonthKey).uppercase()}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = PayrollCalculator.formatVnd(totalNetPay),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                            Text(
                                text = "Tổng thực lĩnh (${payslips.size} nhân viên)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                        IconButton(
                            onClick = { onShiftMonth(1) },
                            modifier = Modifier.testTag("next_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Tháng sau",
                                tint = Color.White
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroMetricPill(
                            label = "Tổng thu nhập",
                            value = PayrollCalculator.formatPlainNumber(totalGrossPay),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricPill(
                            label = "Khấu trừ",
                            value = PayrollCalculator.formatPlainNumber(totalDeductions),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricPill(
                            label = "Đã trả lương",
                            value = "$paidCount/${payslips.size}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (payslips.isEmpty()) {
            item(key = "empty_payroll") {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = "Chưa có dữ liệu bảng lương",
                    subtitle = "Thêm nhân viên và chấm công trong tháng để hệ thống tự động tính phiếu lương chi tiết.",
                    actionLabel = stringResource(R.string.action_add_employee),
                    onActionClick = onNavigateToEmployees
                )
            }
        } else {
            item(key = "section_label") {
                Text(
                    text = "Phiếu lương nhân viên",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(payslips, key = { it.employee.id }) { slip ->
                PayslipSummaryCard(
                    payslip = slip,
                    onClick = { selectedPayslipEmpId = slip.employee.id }
                )
            }
        }
    }

    activeSheetPayslip?.let { slip ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedPayslipEmpId = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            PayslipDetailSheetContent(
                payslip = slip,
                isSaving = isSaving,
                onSave = { bonus, deduction, advance, paid, note ->
                    onSavePayrollAdjustment(
                        slip.employee.id,
                        slip.monthKey,
                        bonus,
                        deduction,
                        advance,
                        paid,
                        if (paid) (slip.paidDate ?: PayrollCalculator.todayIsoDate()) else null,
                        note
                    ) {
                        selectedPayslipEmpId = null
                    }
                },
                onShare = {
                    val text = PayrollCalculator.buildShareablePayslipText(
                        payslip = slip,
                        companyName = snapshot.settings.companyName
                    )
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Phiếu lương ${slip.employee.fullName} - ${slip.monthKey}")
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(intent, "Chia sẻ phiếu lương"))
                }
            )
        }
    }
}

@Composable
private fun PayslipSummaryCard(
    payslip: ComputedPayslip,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (payslip.paid) JadeEmerald.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payslip_card_${payslip.employee.employeeCode}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                EmployeeMonogramAvatar(
                    fullName = payslip.employee.fullName,
                    department = payslip.employee.department
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = payslip.employee.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${payslip.employee.employeeCode} • ${payslip.employee.department}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = if (payslip.paid) JadeContainer else AmberContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        if (payslip.paid) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = OnJadeContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = if (payslip.paid) "Đã trả" else "Chưa trả",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (payslip.paid) OnJadeContainer else OnAmberContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Công: ${PayrollCalculator.formatWorkUnits(payslip.totalWorkUnits)}/${payslip.standardWorkDays} • TC: ${PayrollCalculator.formatHours(payslip.totalOvertimeHours)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (payslip.totalDeductions > 0.0) {
                        Text(
                            text = "Khấu trừ: -${PayrollCalculator.formatVnd(payslip.totalDeductions)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CoralCrimson
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Thực lĩnh",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MonoAmountText(
                        text = PayrollCalculator.formatVnd(payslip.netPay),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun PayslipDetailSheetContent(
    payslip: ComputedPayslip,
    isSaving: Boolean,
    onSave: (bonus: Double, deduction: Double, advance: Double, paid: Boolean, note: String?) -> Unit,
    onShare: () -> Unit
) {
    var bonusText by remember(payslip.employee.id, payslip.monthKey) {
        mutableStateOf(if (payslip.monthlyBonus > 0.0) payslip.monthlyBonus.toLong().toString() else "")
    }
    var deductionText by remember(payslip.employee.id, payslip.monthKey) {
        mutableStateOf(if (payslip.monthlyDeduction > 0.0) payslip.monthlyDeduction.toLong().toString() else "")
    }
    var advanceText by remember(payslip.employee.id, payslip.monthKey) {
        mutableStateOf(if (payslip.advanceAmount > 0.0) payslip.advanceAmount.toLong().toString() else "")
    }
    var paid by remember(payslip.employee.id, payslip.monthKey) { mutableStateOf(payslip.paid) }
    var note by remember(payslip.employee.id, payslip.monthKey) { mutableStateOf(payslip.payrollNote ?: "") }

    val previewBonus = bonusText.toDoubleOrNull() ?: 0.0
    val previewDeduction = deductionText.toDoubleOrNull() ?: 0.0
    val previewAdvance = advanceText.toDoubleOrNull() ?: 0.0
    val previewNet = (payslip.baseWagePay + payslip.overtimePay + payslip.allowancePay + payslip.dailyBonusTotal + previewBonus -
        payslip.insuranceDeduction - payslip.dailyPenaltyTotal - previewDeduction - previewAdvance).coerceAtLeast(0.0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Phiếu lương ${PayrollCalculator.formatMonthDisplay(payslip.monthKey)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = payslip.employee.fullName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${payslip.employee.employeeCode} • ${payslip.employee.position}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onShare,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("share_payslip_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Chia sẻ phiếu lương",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Chia sẻ", style = MaterialTheme.typography.labelMedium)
            }
        }

        // Breakdown Ledger Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PayslipLine(
                    label = "Ngày công (${PayrollCalculator.formatWorkUnits(payslip.totalWorkUnits)}/${payslip.standardWorkDays} công)",
                    value = PayrollCalculator.formatVnd(payslip.baseWagePay)
                )
                PayslipLine(
                    label = "Tăng ca (${PayrollCalculator.formatHours(payslip.totalOvertimeHours)} × ${payslip.employee.overtimeMultiplier})",
                    value = "+${PayrollCalculator.formatVnd(payslip.overtimePay)}",
                    valueColor = JadeEmerald
                )
                PayslipLine(
                    label = "Phụ cấp cố định",
                    value = "+${PayrollCalculator.formatVnd(payslip.allowancePay)}",
                    valueColor = JadeEmerald
                )
                if (payslip.dailyBonusTotal > 0.0) {
                    PayslipLine(
                        label = "Thưởng theo ngày",
                        value = "+${PayrollCalculator.formatVnd(payslip.dailyBonusTotal)}",
                        valueColor = JadeEmerald
                    )
                }
                if (payslip.insuranceDeduction > 0.0) {
                    PayslipLine(
                        label = "Bảo hiểm (${payslip.employee.insurancePercent}%)",
                        value = "-${PayrollCalculator.formatVnd(payslip.insuranceDeduction)}",
                        valueColor = CoralCrimson
                    )
                }
                if (payslip.dailyPenaltyTotal > 0.0) {
                    PayslipLine(
                        label = "Phạt đi trễ / ngày",
                        value = "-${PayrollCalculator.formatVnd(payslip.dailyPenaltyTotal)}",
                        valueColor = CoralCrimson
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "THỰC LĨNH DỰ KIẾN",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    MonoAmountText(
                        text = PayrollCalculator.formatVnd(previewNet),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }
        }

        Text(
            text = "Điều chỉnh tháng này",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = bonusText,
                onValueChange = { bonusText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Thưởng thêm (₫)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = deductionText,
                onValueChange = { deductionText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Khấu trừ thêm (₫)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = advanceText,
            onValueChange = { advanceText = it.filter { ch -> ch.isDigit() } },
            label = { Text("Đã tạm ứng (₫)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(300) },
            label = { Text("Ghi chú phiếu lương") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Surface(
            color = if (paid) JadeContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = null,
                        tint = if (paid) OnJadeContainer else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Xác nhận đã thanh toán",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (paid) "Phiếu lương sẽ hiển thị trạng thái Đã trả" else "Chưa thanh toán cho nhân viên",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = paid,
                    onCheckedChange = { paid = it },
                    modifier = Modifier.testTag("toggle_payroll_paid")
                )
            }
        }

        Button(
            onClick = {
                onSave(
                    previewBonus.coerceIn(0.0, 1_000_000_000.0),
                    previewDeduction.coerceIn(0.0, 1_000_000_000.0),
                    previewAdvance.coerceIn(0.0, 1_000_000_000.0),
                    paid,
                    note.ifBlank { null }
                )
            },
            enabled = !isSaving,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 20.dp)
                .height(52.dp)
                .testTag("save_payslip_button")
        ) {
            Text("Lưu phiếu lương")
        }
    }
}

@Composable
private fun PayslipLine(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = valueColor
        )
    }
}
