package de.meinestunden.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `month_payslip` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `job_id` INTEGER NOT NULL,
                `year` INTEGER NOT NULL,
                `month` INTEGER NOT NULL,
                `paid_minutes` INTEGER,
                `gross_cents` INTEGER,
                `wage_tax_cents` INTEGER,
                `soli_cents` INTEGER,
                `church_tax_cents` INTEGER,
                `health_cents` INTEGER,
                `care_cents` INTEGER,
                `pension_cents` INTEGER,
                `unemployment_cents` INTEGER,
                `net_cents` INTEGER,
                FOREIGN KEY(`job_id`) REFERENCES `jobs`(`id`) ON DELETE CASCADE
            )
        """)
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_month_payslip_job_id_year_month` ON `month_payslip` (`job_id`, `year`, `month`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_month_payslip_job_id` ON `month_payslip` (`job_id`)")
        db.execSQL("""
            INSERT INTO month_payslip (job_id, year, month, paid_minutes)
            SELECT job_id, year, month, paid_minutes FROM month_paid
        """)
    }
}

val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE jobs ADD COLUMN mini_job_pension_opt_out INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE jobs ADD COLUMN mini_job_employer_flat_tax INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE jobs ADD COLUMN student_within_20_hours INTEGER NOT NULL DEFAULT 1")
    }
}

val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `user_profile` (
                `id` INTEGER PRIMARY KEY NOT NULL,
                `user_name` TEXT NOT NULL,
                `date_of_birth` TEXT NOT NULL,
                `tax_class` INTEGER NOT NULL
            )
        """)
    }
}

val MIGRATION_4_5: Migration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `custom_shifts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `start_minute` INTEGER NOT NULL,
                `end_minute` INTEGER NOT NULL,
                `break_minutes` INTEGER NOT NULL,
                `sort_order` INTEGER NOT NULL
            )
        """)
    }
}

@Database(
    entities = [JobEntity::class, UserProfileEntity::class, WageEntity::class, DayEntryEntity::class, MonthPaidEntity::class, MonthPayslipEntity::class, CustomShiftEntity::class],
    version = 5,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun jobDao(): JobDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun wageDao(): WageDao
    abstract fun dayEntryDao(): DayEntryDao
    abstract fun monthPaidDao(): MonthPaidDao
    abstract fun monthPayslipDao(): MonthPayslipDao
    abstract fun customShiftDao(): CustomShiftDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "meinestunden.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build().also { instance = it }
            }

        fun resetInstance() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }
    }
}
