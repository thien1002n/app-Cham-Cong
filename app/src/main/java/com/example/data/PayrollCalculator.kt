package com.example.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

object PayrollCalculator {

    private val vnSymbols = DecimalFormatSymbols(Locale.forLanguageTag("vi-VN")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    private val currencyFormat = DecimalFormat("#,###", vnSymbols)

    fun formatVnd(amount: Double): String {
        val rounded = amount.roundToLong()
        return "${currencyFormat.format(rounded)} ₫"
    }

    fun formatPlainNumber(amount: Double): String {
        val rounded = amount.roundToLong()
        return currencyFormat.format(rounded)
    }

    fun formatWorkUnits(units: Double): String {
        return if (units % 1.0 == 0.0) {
            units.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", units)
        }
    }

    fun formatHours(hours: Double): String {
        return if (hours % 1.0 == 0.0) {
            "${hours.toInt()}h"
        } else {
            String.format(Locale.US, "%.1fh", hours)
        }
    }

    fun computePayslip(
        employee: Employee,
        monthKey: String,
        monthAttendance: List<AttendanceRecord>,
        payrollRecord: PayrollRecord?,
        settings: PayrollSettings
    ): ComputedPayslip {
        val stdDays = max(1, if (employee.standardWorkDays in 1..31) employee.standardWorkDays else settings.standardWorkDays)
        val stdHoursPerDay = if (settings.standardHoursPerDay in 1.0..24.0) settings.standardHoursPerDay else 8.0

        var totalWorkUnits = 0.0
        var totalWorkedHours = 0.0
        var totalOvertimeHours = 0.0
        var dailyBonusTotal = 0.0
        var dailyPenaltyTotal = 0.0
        var presentDays = 0
        var halfDays = 0
        var lateDays = 0
        var paidLeaveDays = 0
        var absentOrUnpaidDays = 0

        for (rec in monthAttendance) {
            totalWorkUnits += rec.workUnits
            totalWorkedHours += rec.workedHours
            totalOvertimeHours += rec.overtimeHours
            dailyBonusTotal += rec.dailyBonus
            dailyPenaltyTotal += rec.dailyPenalty

            when (rec.statusEnum()) {
                AttendanceStatus.PRESENT -> presentDays++
                AttendanceStatus.HALF_DAY -> halfDays++
                AttendanceStatus.LATE -> lateDays++
                AttendanceStatus.PAID_LEAVE -> paidLeaveDays++
                AttendanceStatus.UNPAID_LEAVE, AttendanceStatus.ABSENT -> absentOrUnpaidDays++
            }
        }

        val hourlyRate: Double
        val baseWagePay: Double
        when (employee.salaryTypeEnum()) {
            SalaryType.MONTHLY -> {
                val dailyRate = employee.baseSalary / stdDays.toDouble()
                hourlyRate = dailyRate / stdHoursPerDay
                baseWagePay = dailyRate * totalWorkUnits
            }
            SalaryType.DAILY -> {
                hourlyRate = employee.baseSalary / stdHoursPerDay
                baseWagePay = employee.baseSalary * totalWorkUnits
            }
            SalaryType.HOURLY -> {
                hourlyRate = employee.baseSalary
                baseWagePay = employee.baseSalary * totalWorkedHours
            }
        }

        val overtimePay = hourlyRate * employee.overtimeMultiplier * totalOvertimeHours
        val allowancePay = if (totalWorkUnits > 0.0 || totalWorkedHours > 0.0) {
            employee.monthlyAllowance
        } else {
            0.0
        }

        val monthlyBonus = payrollRecord?.bonusAmount ?: 0.0
        val monthlyDeduction = payrollRecord?.deductionAmount ?: 0.0
        val advanceAmount = payrollRecord?.advanceAmount ?: 0.0

        val insuranceBase = when (employee.salaryTypeEnum()) {
            SalaryType.MONTHLY -> employee.baseSalary
            SalaryType.DAILY, SalaryType.HOURLY -> baseWagePay
        }
        val insuranceDeduction = if (totalWorkUnits > 0.0 || totalWorkedHours > 0.0) {
            insuranceBase * (employee.insurancePercent / 100.0)
        } else {
            0.0
        }

        val grossPay = baseWagePay + overtimePay + allowancePay + dailyBonusTotal + monthlyBonus
        val totalDeductions = insuranceDeduction + dailyPenaltyTotal + monthlyDeduction + advanceAmount
        val netPay = max(0.0, grossPay - totalDeductions)

        return ComputedPayslip(
            employee = employee,
            monthKey = monthKey,
            standardWorkDays = stdDays,
            standardHoursPerDay = stdHoursPerDay,
            totalWorkUnits = totalWorkUnits,
            totalWorkedHours = totalWorkedHours,
            totalOvertimeHours = totalOvertimeHours,
            presentDaysCount = presentDays,
            halfDaysCount = halfDays,
            lateDaysCount = lateDays,
            paidLeaveDaysCount = paidLeaveDays,
            unpaidOrAbsentDaysCount = absentOrUnpaidDays,
            baseWagePay = baseWagePay,
            overtimePay = overtimePay,
            allowancePay = allowancePay,
            dailyBonusTotal = dailyBonusTotal,
            dailyPenaltyTotal = dailyPenaltyTotal,
            monthlyBonus = monthlyBonus,
            monthlyDeduction = monthlyDeduction,
            advanceAmount = advanceAmount,
            insuranceDeduction = insuranceDeduction,
            grossPay = grossPay,
            totalDeductions = totalDeductions,
            netPay = netPay,
            paid = payrollRecord?.paid ?: false,
            paidDate = payrollRecord?.paidDate,
            payrollNote = payrollRecord?.note,
            hasStoredRecord = payrollRecord != null
        )
    }

    fun buildShareablePayslipText(payslip: ComputedPayslip, companyName: String): String {
        val monthDisplay = formatMonthDisplay(payslip.monthKey)
        return buildString {
            appendLine("PHIẾU LƯƠNG $monthDisplay")
            if (companyName.isNotBlank()) {
                appendLine(companyName)
            }
            appendLine("────────────────────────")
            appendLine("Nhân viên: ${payslip.employee.fullName} (${payslip.employee.employeeCode})")
            appendLine("Bộ phận: ${payslip.employee.department} - ${payslip.employee.position}")
            appendLine("Ngày công: ${formatWorkUnits(payslip.totalWorkUnits)} / ${payslip.standardWorkDays} công")
            if (payslip.totalOvertimeHours > 0.0) {
                appendLine("Tăng ca: ${formatHours(payslip.totalOvertimeHours)} (x${payslip.employee.overtimeMultiplier})")
            }
            appendLine("────────────────────────")
            appendLine("+ Lương theo công: ${formatVnd(payslip.baseWagePay)}")
            if (payslip.overtimePay > 0.0) {
                appendLine("+ Lương tăng ca: ${formatVnd(payslip.overtimePay)}")
            }
            if (payslip.allowancePay > 0.0) {
                appendLine("+ Phụ cấp cố định: ${formatVnd(payslip.allowancePay)}")
            }
            if (payslip.dailyBonusTotal + payslip.monthlyBonus > 0.0) {
                appendLine("+ Thưởng: ${formatVnd(payslip.dailyBonusTotal + payslip.monthlyBonus)}")
            }
            if (payslip.insuranceDeduction > 0.0) {
                appendLine("- Bảo hiểm (${payslip.employee.insurancePercent}%): ${formatVnd(payslip.insuranceDeduction)}")
            }
            if (payslip.dailyPenaltyTotal + payslip.monthlyDeduction > 0.0) {
                appendLine("- Phạt / Khấu trừ: ${formatVnd(payslip.dailyPenaltyTotal + payslip.monthlyDeduction)}")
            }
            if (payslip.advanceAmount > 0.0) {
                appendLine("- Tạm ứng: ${formatVnd(payslip.advanceAmount)}")
            }
            appendLine("────────────────────────")
            appendLine("THỰC LĨNH: ${formatVnd(payslip.netPay)}")
            appendLine("Trạng thái: ${if (payslip.paid) "Đã thanh toán" else "Chưa thanh toán"}")
            if (!payslip.payrollNote.isNullOrBlank()) {
                appendLine("Ghi chú: ${payslip.payrollNote}")
            }
        }
    }

    fun todayIsoDate(): String {
        val cal = Calendar.getInstance()
        return formatCalendarIso(cal)
    }

    fun currentTimeHm(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
    }

    fun currentMonthKey(): String = todayIsoDate().substring(0, 7)

    fun shiftIsoDate(isoDate: String, deltaDays: Int): String {
        val cal = parseIsoToCalendar(isoDate)
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return formatCalendarIso(cal)
    }

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        val cal = parseIsoToCalendar("$monthKey-01")
        cal.add(Calendar.MONTH, deltaMonths)
        return String.format(
            Locale.US,
            "%04d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1
        )
    }

    fun weekDatesAround(isoDate: String): List<String> {
        val center = parseIsoToCalendar(isoDate)
        // Start from Monday of the week containing isoDate
        val dayOfWeek = center.get(Calendar.DAY_OF_WEEK)
        val offsetToMonday = if (dayOfWeek == Calendar.SUNDAY) -6 else Calendar.MONDAY - dayOfWeek
        val start = (center.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, offsetToMonday)
        }
        return (0..6).map { offset ->
            val d = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
            formatCalendarIso(d)
        }
    }

    fun shortWeekdayVi(isoDate: String): String {
        val cal = parseIsoToCalendar(isoDate)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "T2"
            Calendar.TUESDAY -> "T3"
            Calendar.WEDNESDAY -> "T4"
            Calendar.THURSDAY -> "T5"
            Calendar.FRIDAY -> "T6"
            Calendar.SATURDAY -> "T7"
            Calendar.SUNDAY -> "CN"
            else -> ""
        }
    }

    fun dayOfMonthStr(isoDate: String): String {
        return isoDate.takeLast(2).trimStart('0').ifEmpty { "0" }
    }

    fun formatDateDisplayVi(isoDate: String): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        val weekday = when (parseIsoToCalendar(isoDate).get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Thứ 2"
            Calendar.TUESDAY -> "Thứ 3"
            Calendar.WEDNESDAY -> "Thứ 4"
            Calendar.THURSDAY -> "Thứ 5"
            Calendar.FRIDAY -> "Thứ 6"
            Calendar.SATURDAY -> "Thứ 7"
            Calendar.SUNDAY -> "Chủ nhật"
            else -> ""
        }
        return "$weekday, ${parts[2]}/${parts[1]}/${parts[0]}"
    }

    fun formatMonthDisplay(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val monthInt = parts[1].toIntOrNull() ?: 1
        return "Tháng $monthInt/${parts[0]}"
    }

    private fun parseIsoToCalendar(isoDate: String): Calendar {
        val cal = Calendar.getInstance()
        val parts = isoDate.split("-")
        if (parts.size == 3) {
            val year = parts[0].toIntOrNull() ?: cal.get(Calendar.YEAR)
            val month = (parts[1].toIntOrNull() ?: 1) - 1
            val day = parts[2].toIntOrNull() ?: 1
            cal.set(year, month, day, 12, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
        }
        return cal
    }

    private fun formatCalendarIso(cal: Calendar): String {
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }
}
