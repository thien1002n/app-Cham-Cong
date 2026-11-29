package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SalaryType(val labelVi: String, val unitSuffixVi: String) {
    MONTHLY("Lương tháng", "/ tháng"),
    DAILY("Lương ngày", "/ ngày công"),
    HOURLY("Lương giờ", "/ giờ");

    companion object {
        fun fromRaw(raw: String?): SalaryType =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

enum class AttendanceStatus(
    val labelVi: String,
    val shortLabelVi: String,
    val defaultWorkUnits: Double,
    val defaultWorkedHours: Double
) {
    PRESENT("Đủ công", "Đủ công", 1.0, 8.0),
    HALF_DAY("Nửa công", "Nửa công", 0.5, 4.0),
    LATE("Đi trễ", "Đi trễ", 1.0, 8.0),
    PAID_LEAVE("Nghỉ có phép", "Có phép", 1.0, 8.0),
    UNPAID_LEAVE("Nghỉ không lương", "Không lương", 0.0, 0.0),
    ABSENT("Vắng mặt", "Vắng", 0.0, 0.0);

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: PRESENT
    }
}

@Keep
@IgnoreExtraProperties
data class PayrollSettings(
    @DocumentId val id: String = "payroll",
    val userId: String = "",
    val companyName: String = "Doanh nghiệp của tôi",
    val standardWorkDays: Int = 26,
    val standardHoursPerDay: Double = 8.0,
    val defaultShiftStart: String = "08:00",
    val defaultShiftEnd: String = "17:00",
    val defaultOvertimeRate: Double = 1.5,
    val defaultInsurancePercent: Double = 10.5,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Employee(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeCode: String = "",
    val fullName: String = "",
    val department: String = "Kinh doanh",
    val position: String = "Nhân viên",
    val phone: String? = null,
    val salaryType: String = SalaryType.MONTHLY.name,
    val baseSalary: Double = 0.0,
    val monthlyAllowance: Double = 0.0,
    val overtimeMultiplier: Double = 1.5,
    val standardWorkDays: Int = 26,
    val insurancePercent: Double = 10.5,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun salaryTypeEnum(): SalaryType = SalaryType.fromRaw(salaryType)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeId: String = "",
    val date: String = "",
    val monthKey: String = "",
    val status: String = AttendanceStatus.PRESENT.name,
    val checkInTime: String? = null,
    val checkOutTime: String? = null,
    val workUnits: Double = 1.0,
    val workedHours: Double = 8.0,
    val overtimeHours: Double = 0.0,
    val dailyBonus: Double = 0.0,
    val dailyPenalty: Double = 0.0,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): AttendanceStatus = AttendanceStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PayrollRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeId: String = "",
    val monthKey: String = "",
    val bonusAmount: Double = 0.0,
    val deductionAmount: Double = 0.0,
    val advanceAmount: Double = 0.0,
    val paid: Boolean = false,
    val paidDate: String? = null,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ComputedPayslip(
    val employee: Employee,
    val monthKey: String,
    val standardWorkDays: Int,
    val standardHoursPerDay: Double,
    val totalWorkUnits: Double,
    val totalWorkedHours: Double,
    val totalOvertimeHours: Double,
    val presentDaysCount: Int,
    val halfDaysCount: Int,
    val lateDaysCount: Int,
    val paidLeaveDaysCount: Int,
    val unpaidOrAbsentDaysCount: Int,
    val baseWagePay: Double,
    val overtimePay: Double,
    val allowancePay: Double,
    val dailyBonusTotal: Double,
    val dailyPenaltyTotal: Double,
    val monthlyBonus: Double,
    val monthlyDeduction: Double,
    val advanceAmount: Double,
    val insuranceDeduction: Double,
    val grossPay: Double,
    val totalDeductions: Double,
    val netPay: Double,
    val paid: Boolean,
    val paidDate: String?,
    val payrollNote: String?,
    val hasStoredRecord: Boolean
)
