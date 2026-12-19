package de.meinestunden.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.meinestunden.app.data.AppDatabase
import de.meinestunden.app.data.DayEntryEntity
import de.meinestunden.app.data.JobEntity
import de.meinestunden.app.data.MonthPayslipEntity
import de.meinestunden.app.data.UserSettings
import de.meinestunden.app.data.WageEntity
import de.meinestunden.app.logic.HoursCalculator
import de.meinestunden.app.logic.MonthFigures
import de.meinestunden.app.logic.MonthFiguresCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

class JobViewModel(application: Application, val jobId: Long) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)

    private val _yearMonth = MutableStateFlow(YearMonth.now())
    val yearMonth: StateFlow<YearMonth> = _yearMonth

    val job: StateFlow<JobEntity?> = flowOf(jobId).flatMapLatest { id ->
        flowOf(db.jobDao().getById(id))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val wages: StateFlow<List<WageEntity>> = flowOf(jobId).flatMapLatest { id ->
        flowOf(db.wageDao().getForJob(id))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val entries: StateFlow<List<DayEntryEntity>> = _yearMonth.flatMapLatest { ym ->
        val startEpoch = ym.atDay(1).toEpochDay()
        val endEpoch = ym.atEndOfMonth().toEpochDay()
        db.dayEntryDao().getForJobAndRange(jobId, startEpoch, endEpoch)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val allEntries: StateFlow<List<DayEntryEntity>> = flowOf(jobId).flatMapLatest { id ->
        db.dayEntryDao().getForJobAndRange(id, 0L, Long.MAX_VALUE)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthPayslip: StateFlow<MonthPayslipEntity?> = _yearMonth.flatMapLatest { ym ->
        db.monthPayslipDao().getAsFlow(jobId, ym.year, ym.monthValue)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val monthFigures: StateFlow<MonthFigures?> = combine(
        job,
        allEntries,
        wages,
        monthPayslip,
        _yearMonth
    ) { j, allEnts, w, slip, ym ->
        if (j == null) return@combine null

        val minEpochDay = allEnts.minOfOrNull { it.date } ?: ym.atDay(1).toEpochDay()
        val minDate = LocalDate.ofEpochDay(minEpochDay)
        var currentYm = YearMonth.of(minDate.year, minDate.month)
        if (currentYm.isAfter(ym)) currentYm = ym

        val targetYm = ym
        val monthsList = mutableListOf<YearMonth>()
        var tempYm = currentYm
        while (!tempYm.isAfter(targetYm)) {
            monthsList.add(tempYm)
            tempYm = tempYm.plusMonths(1)
        }

        val entriesByYm = allEnts.groupBy { e ->
            val d = LocalDate.ofEpochDay(e.date)
            YearMonth.of(d.year, d.month)
        }

        val allSlips = kotlinx.coroutines.runBlocking { db.monthPayslipDao().getAllForJob(jobId) }
        val slipsMap = allSlips.associateBy { Pair(it.year, it.month) }

        var carry = j.openingBalanceMinutes
        var currentCarryIn = 0
        for (m in monthsList) {
            val monthEnts = entriesByYm[m] ?: emptyList()
            val mMinutes = HoursCalculator.totalMinutes(monthEnts)
            val total = mMinutes + carry
            if (m == targetYm) {
                currentCarryIn = carry
            }
            val slipRow = slipsMap[Pair(m.year, m.monthValue)]
            val paid = slipRow?.paidMinutes ?: total
            val unpaid = if (slipRow?.paidMinutes != null) total - paid else 0
            carry = unpaid
        }

        val profile = kotlinx.coroutines.runBlocking { db.userProfileDao().get() }
        val userSettings = if (profile != null) {
            UserSettings(
                taxClass = profile.taxClass,
                federalState = j.federalState,
                profileCompleted = true
            )
        } else {
            UserSettings(federalState = j.federalState)
        }

        val monthEntsTarget = entriesByYm[targetYm] ?: emptyList()
        MonthFiguresCalculator.computeMonthFigures(
            entries = monthEntsTarget,
            wages = w,
            payslip = slip,
            carriedInMinutes = currentCarryIn,
            year = targetYm.year,
            userSettings = userSettings,
            job = j
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun setYearMonth(ym: YearMonth) {
        _yearMonth.value = ym
    }

    fun addDayEntry(
        date: LocalDate,
        startMinute: Int?,
        endMinute: Int?,
        breakMinutes: Int,
        dayType: String,
        creditedMinutes: Int?,
        planned: Boolean,
        note: String?
    ) {
        viewModelScope.launch {
            val epochDay = date.toEpochDay()
            val existing = db.dayEntryDao().getForJobAndDate(jobId, epochDay)
            val isDuplicate = existing.any { it.startMinute == startMinute && it.endMinute == endMinute && it.breakMinutes == breakMinutes }
            if (!isDuplicate) {
                db.dayEntryDao().insert(
                    DayEntryEntity(
                        jobId = jobId,
                        date = epochDay,
                        startMinute = startMinute,
                        endMinute = endMinute,
                        breakMinutes = breakMinutes,
                        dayType = dayType,
                        creditedMinutes = creditedMinutes,
                        planned = planned,
                        confirmed = !planned,
                        note = note
                    )
                )
            }
        }
    }

    fun deleteDayEntry(entry: DayEntryEntity) {
        viewModelScope.launch {
            db.dayEntryDao().delete(entry)
        }
    }

    fun savePayslip(
        year: Int,
        month: Int,
        paidMinutes: Int?,
        gross: Int?,
        tax: Int?,
        soli: Int?,
        church: Int?,
        health: Int?,
        care: Int?,
        pension: Int?,
        unemployment: Int?,
        net: Int?
    ) {
        viewModelScope.launch {
            val existing = db.monthPayslipDao().get(jobId, year, month)
            db.monthPayslipDao().upsert(
                MonthPayslipEntity(
                    id = existing?.id ?: 0,
                    jobId = jobId,
                    year = year,
                    month = month,
                    paidMinutes = paidMinutes,
                    grossCents = gross,
                    wageTaxCents = tax,
                    soliCents = soli,
                    churchTaxCents = church,
                    healthCents = health,
                    careCents = care,
                    pensionCents = pension,
                    unemploymentCents = unemployment,
                    netCents = net
                )
            )
        }
    }

    fun removePayslip(year: Int, month: Int) {
        viewModelScope.launch {
            db.monthPayslipDao().get(jobId, year, month)?.let {
                db.monthPayslipDao().delete(it)
            }
        }
    }
}

class JobViewModelFactory(
    private val application: Application,
    private val jobId: Long
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return JobViewModel(application, jobId) as T
    }
}
