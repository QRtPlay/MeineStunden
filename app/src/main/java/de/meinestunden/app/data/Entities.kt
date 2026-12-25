package de.meinestunden.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "jobs")
data class JobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    @ColumnInfo(name = "federal_state") val federalState: String,
    @ColumnInfo(name = "is_main_job") val isMainJob: Boolean,
    @ColumnInfo(name = "weekly_contract_hours") val weeklyContractHours: Double? = null,
    @ColumnInfo(name = "working_days_per_week") val workingDaysPerWeek: Int = 5,
    @ColumnInfo(name = "opening_balance_minutes") val openingBalanceMinutes: Int = 0,
    val archived: Boolean = false,
    @ColumnInfo(name = "mini_job_pension_opt_out") val miniJobPensionOptOut: Boolean = false,
    @ColumnInfo(name = "mini_job_employer_flat_tax") val miniJobEmployerFlatTax: Boolean = true,
    @ColumnInfo(name = "student_within_20_hours") val studentWithin20Hours: Boolean = true
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "user_name") val userName: String,
    @ColumnInfo(name = "date_of_birth") val dateOfBirth: String,
    @ColumnInfo(name = "tax_class") val taxClass: Int
)

@Entity(
    tableName = "wage_history",
    foreignKeys = [ForeignKey(
        entity = JobEntity::class,
        parentColumns = ["id"],
        childColumns = ["job_id"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("job_id")]
)
data class WageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "job_id") val jobId: Long,
    @ColumnInfo(name = "valid_from") val validFrom: Long,
    @ColumnInfo(name = "hourly_wage_cents") val hourlyWageCents: Int
)

@Entity(
    tableName = "day_entries",
    foreignKeys = [ForeignKey(
        entity = JobEntity::class,
        parentColumns = ["id"],
        childColumns = ["job_id"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("job_id")]
)
data class DayEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "job_id") val jobId: Long,
    val date: Long,
    @ColumnInfo(name = "start_minute") val startMinute: Int? = null,
    @ColumnInfo(name = "end_minute") val endMinute: Int? = null,
    @ColumnInfo(name = "break_minutes") val breakMinutes: Int = 0,
    @ColumnInfo(name = "day_type") val dayType: String = "WORK",
    @ColumnInfo(name = "credited_minutes") val creditedMinutes: Int? = null,
    val planned: Boolean = false,
    val confirmed: Boolean = true,
    val note: String? = null
)

@Entity(
    tableName = "month_paid",
    foreignKeys = [ForeignKey(
        entity = JobEntity::class,
        parentColumns = ["id"],
        childColumns = ["job_id"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["job_id", "year", "month"], unique = true)]
)
data class MonthPaidEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "job_id") val jobId: Long,
    val year: Int,
    val month: Int,
    @ColumnInfo(name = "paid_minutes") val paidMinutes: Int,
    @ColumnInfo(name = "actual_gross_cents") val actualGrossCents: Int? = null,
    @ColumnInfo(name = "actual_tax_cents") val actualTaxCents: Int? = null,
    @ColumnInfo(name = "actual_health_cents") val actualHealthCents: Int? = null,
    @ColumnInfo(name = "actual_care_cents") val actualCareCents: Int? = null,
    @ColumnInfo(name = "actual_pension_cents") val actualPensionCents: Int? = null,
    @ColumnInfo(name = "actual_unemployment_cents") val actualUnemploymentCents: Int? = null,
    @ColumnInfo(name = "actual_net_cents") val actualNetCents: Int? = null
)

@Entity(
    tableName = "month_payslip",
    foreignKeys = [ForeignKey(
        entity = JobEntity::class,
        parentColumns = ["id"],
        childColumns = ["job_id"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["job_id", "year", "month"], unique = true)]
)
data class MonthPayslipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "job_id") val jobId: Long,
    val year: Int,
    val month: Int,
    @ColumnInfo(name = "paid_minutes") val paidMinutes: Int? = null,
    @ColumnInfo(name = "gross_cents") val grossCents: Int? = null,
    @ColumnInfo(name = "wage_tax_cents") val wageTaxCents: Int? = null,
    @ColumnInfo(name = "soli_cents") val soliCents: Int? = null,
    @ColumnInfo(name = "church_tax_cents") val churchTaxCents: Int? = null,
    @ColumnInfo(name = "health_cents") val healthCents: Int? = null,
    @ColumnInfo(name = "care_cents") val careCents: Int? = null,
    @ColumnInfo(name = "pension_cents") val pensionCents: Int? = null,
    @ColumnInfo(name = "unemployment_cents") val unemploymentCents: Int? = null,
    @ColumnInfo(name = "net_cents") val netCents: Int? = null
)

@Entity(tableName = "custom_shifts")
data class CustomShiftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "start_minute") val startMinute: Int,
    @ColumnInfo(name = "end_minute") val endMinute: Int,
    @ColumnInfo(name = "break_minutes") val breakMinutes: Int = 0,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0
)
