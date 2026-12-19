package de.meinestunden.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.meinestunden.app.data.AppDatabase
import de.meinestunden.app.data.JobEntity
import de.meinestunden.app.data.WageEntity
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

data class JobHomeUi(
    val job: JobEntity,
    val figures: MonthFigures?
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)

    private val _showArchived = MutableStateFlow(false)
    val showArchived: StateFlow<Boolean> = _showArchived

    val jobsWithFigures: StateFlow<List<JobHomeUi>> = combine(
        db.jobDao().getAll(),
        _showArchived
    ) { jobs, showArchived ->
        jobs.filter { if (showArchived) true else !it.archived }
    }.flatMapLatest { jobs ->
        if (jobs.isEmpty()) {
            flowOf(emptyList())
        } else {
            val currentYm = YearMonth.now()
            combine(
                jobs.map { job ->
                    combine(
                        db.dayEntryDao().getForJobAndRange(job.id, 0L, Long.MAX_VALUE),
                        flowOf(kotlinx.coroutines.runBlocking { db.wageDao().getForJob(job.id) }),
                        db.monthPayslipDao().getAsFlow(job.id, currentYm.year, currentYm.monthValue)
                    ) { allEnts, w, slip ->
                        val monthEnts = allEnts.filter { e ->
                            val d = LocalDate.ofEpochDay(e.date)
                            YearMonth.of(d.year, d.month) == currentYm
                        }
                        val figures = MonthFiguresCalculator.computeMonthFigures(monthEnts, w, slip, 0, currentYm.year, de.meinestunden.app.data.UserSettings(), job)
                        JobHomeUi(job, figures)
                    }
                }
            ) { results ->
                results.toList()
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setShowArchived(show: Boolean) {
        _showArchived.value = show
    }

    fun addJob(name: String, type: String, wageCents: Int, state: String, isMain: Boolean) {
        viewModelScope.launch {
            val id = db.jobDao().insert(
                JobEntity(
                    name = name.trim(),
                    type = type,
                    federalState = state.trim(),
                    isMainJob = isMain
                )
            )
            db.wageDao().insert(
                WageEntity(
                    jobId = id,
                    validFrom = LocalDate.of(2026, 1, 1).toEpochDay(),
                    hourlyWageCents = wageCents
                )
            )
        }
    }

    fun updateJob(
        job: JobEntity,
        name: String,
        type: String,
        federalState: String,
        isMainJob: Boolean,
        weeklyContractHours: Double?,
        workingDaysPerWeek: Int,
        openingBalanceMinutes: Int,
        miniJobPensionOptOut: Boolean,
        miniJobEmployerFlatTax: Boolean,
        studentWithin20Hours: Boolean
    ) {
        viewModelScope.launch {
            val updated = job.copy(
                name = name.trim(),
                type = type,
                federalState = federalState.trim(),
                isMainJob = isMainJob,
                weeklyContractHours = weeklyContractHours,
                workingDaysPerWeek = workingDaysPerWeek,
                openingBalanceMinutes = openingBalanceMinutes,
                miniJobPensionOptOut = miniJobPensionOptOut,
                miniJobEmployerFlatTax = miniJobEmployerFlatTax,
                studentWithin20Hours = studentWithin20Hours
            )
            db.jobDao().update(updated)
        }
    }

    fun archiveJob(job: JobEntity, archived: Boolean) {
        viewModelScope.launch {
            db.jobDao().update(job.copy(archived = archived))
        }
    }

    fun deleteJob(job: JobEntity) {
        viewModelScope.launch {
            db.jobDao().delete(job)
        }
    }

    suspend fun getWagesForJob(jobId: Long): List<WageEntity> {
        return db.wageDao().getForJob(jobId)
    }

    fun addWage(jobId: Long, validFrom: LocalDate, wageCents: Int) {
        viewModelScope.launch {
            db.wageDao().insert(
                WageEntity(
                    jobId = jobId,
                    validFrom = validFrom.toEpochDay(),
                    hourlyWageCents = wageCents
                )
            )
        }
    }

    fun deleteWage(wage: WageEntity) {
        viewModelScope.launch {
            db.wageDao().delete(wage)
        }
    }
}
