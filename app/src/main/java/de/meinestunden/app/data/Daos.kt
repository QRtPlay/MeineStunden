package de.meinestunden.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface JobDao {
    @Insert suspend fun insert(job: JobEntity): Long
    @Update suspend fun update(job: JobEntity)
    @Delete suspend fun delete(job: JobEntity)
    @Query("SELECT * FROM jobs ORDER BY name") fun getAll(): Flow<List<JobEntity>>
    @Query("SELECT * FROM jobs WHERE id = :id") suspend fun getById(id: Long): JobEntity?
    @Query("SELECT * FROM jobs WHERE id = :id") fun getByIdFlow(id: Long): Flow<JobEntity?>
}

@Dao
interface UserProfileDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(profile: UserProfileEntity)
    @Query("SELECT * FROM user_profile WHERE id = 1") suspend fun get(): UserProfileEntity?
    @Query("SELECT * FROM user_profile WHERE id = 1") fun getFlow(): Flow<UserProfileEntity?>
    @Query("DELETE FROM user_profile WHERE id = 1") suspend fun delete()
}

@Dao
interface WageDao {
    @Insert suspend fun insert(wage: WageEntity): Long
    @Update suspend fun update(wage: WageEntity)
    @Delete suspend fun delete(wage: WageEntity)
    @Query("SELECT * FROM wage_history WHERE job_id = :jobId ORDER BY valid_from")
    suspend fun getForJob(jobId: Long): List<WageEntity>
    @Query("SELECT * FROM wage_history WHERE job_id = :jobId ORDER BY valid_from")
    fun getForJobFlow(jobId: Long): Flow<List<WageEntity>>
}

@Dao
interface DayEntryDao {
    @Insert suspend fun insert(entry: DayEntryEntity): Long
    @Update suspend fun update(entry: DayEntryEntity)
    @Delete suspend fun delete(entry: DayEntryEntity)
    @Query("SELECT * FROM day_entries WHERE job_id = :jobId AND date BETWEEN :fromDate AND :toDate ORDER BY date, start_minute")
    fun getForJobAndRange(jobId: Long, fromDate: Long, toDate: Long): Flow<List<DayEntryEntity>>

    @Query("SELECT * FROM day_entries WHERE job_id = :jobId AND date = :date")
    suspend fun getForJobAndDate(jobId: Long, date: Long): List<DayEntryEntity>
}

@Dao
interface MonthPaidDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(row: MonthPaidEntity)
    @Query("SELECT * FROM month_paid WHERE job_id = :jobId AND year = :year AND month = :month")
    suspend fun get(jobId: Long, year: Int, month: Int): MonthPaidEntity?
    @Query("SELECT * FROM month_paid WHERE job_id = :jobId")
    suspend fun getAllForJob(jobId: Long): List<MonthPaidEntity>
}

@Dao
interface MonthPayslipDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(row: MonthPayslipEntity)
    @Query("SELECT * FROM month_payslip WHERE job_id = :jobId AND year = :year AND month = :month")
    fun getAsFlow(jobId: Long, year: Int, month: Int): Flow<MonthPayslipEntity?>
    @Query("SELECT * FROM month_payslip WHERE job_id = :jobId AND year = :year AND month = :month")
    suspend fun get(jobId: Long, year: Int, month: Int): MonthPayslipEntity?
    @Query("SELECT * FROM month_payslip WHERE job_id = :jobId")
    suspend fun getAllForJob(jobId: Long): List<MonthPayslipEntity>
    @Query("SELECT * FROM month_payslip WHERE job_id = :jobId")
    fun getAllForJobFlow(jobId: Long): Flow<List<MonthPayslipEntity>>
    @Delete suspend fun delete(row: MonthPayslipEntity)
}

@Dao
interface CustomShiftDao {
    @Query("SELECT * FROM custom_shifts ORDER BY sort_order ASC, name ASC")
    fun observeAll(): Flow<List<CustomShiftEntity>>

    @Query("SELECT * FROM custom_shifts ORDER BY sort_order ASC, name ASC")
    suspend fun getAll(): List<CustomShiftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(shift: CustomShiftEntity): Long

    @Update
    suspend fun update(shift: CustomShiftEntity)

    @Delete
    suspend fun delete(shift: CustomShiftEntity)
}
