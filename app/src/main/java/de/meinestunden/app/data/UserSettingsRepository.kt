package de.meinestunden.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "user_settings")

data class UserSettings(
    val federalState: String = "North Rhine-Westphalia",
    val birthYear: Int = 1995,
    val birthMonth: Int = 1,
    val taxClass: Int = 1,
    val churchMember: Boolean = false,
    val childrenUnder25: Int = 0,
    val childAllowance: Double = 0.0,
    val healthInsuranceType: String = "STATUTORY",
    val additionalHealthRate: Double = 2.9,
    val privateMonthlyPremiumCents: Int = 0,
    val taxFreeAllowanceCents: Int = 0,
    val profileCompleted: Boolean = false,
    val backupUri: String? = null,
    val backupFrequency: BackupFrequency = BackupFrequency.DAILY,
    val userName: String? = null,
    val dateOfBirth: String? = null, // "YYYY-MM-DD"
    val language: String = "" // "", "en", "de"
)

class UserSettingsRepository(private val context: Context) {
    companion object {
        private val FEDERAL_STATE = stringPreferencesKey("federal_state")
        private val BIRTH_YEAR = intPreferencesKey("birth_year")
        private val BIRTH_MONTH = intPreferencesKey("birth_month")
        private val TAX_CLASS = intPreferencesKey("tax_class")
        private val CHURCH_MEMBER = booleanPreferencesKey("church_member")
        private val CHILDREN_UNDER_25 = intPreferencesKey("children_under_25")
        private val CHILD_ALLOWANCE = doublePreferencesKey("child_allowance")
        private val HEALTH_INSURANCE_TYPE = stringPreferencesKey("health_insurance_type")
        private val ADDITIONAL_HEALTH_RATE = doublePreferencesKey("additional_health_rate")
        private val PRIVATE_MONTHLY_PREMIUM_CENTS = intPreferencesKey("private_monthly_premium_cents")
        private val TAX_FREE_ALLOWANCE_CENTS = intPreferencesKey("tax_free_allowance_cents")
        private val PROFILE_COMPLETED = booleanPreferencesKey("profile_completed")
        private val BACKUP_URI = stringPreferencesKey("backup_uri")
        private val BACKUP_FREQUENCY = stringPreferencesKey("backup_frequency")
        private val USER_NAME = stringPreferencesKey("user_name")
        private val DATE_OF_BIRTH = stringPreferencesKey("date_of_birth")
        private val LANGUAGE = stringPreferencesKey("language")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val freqStr = prefs[BACKUP_FREQUENCY] ?: BackupFrequency.DAILY.name
        val freq = runCatching { BackupFrequency.valueOf(freqStr) }.getOrDefault(BackupFrequency.DAILY)
        UserSettings(
            federalState = prefs[FEDERAL_STATE] ?: "North Rhine-Westphalia",
            birthYear = prefs[BIRTH_YEAR] ?: 1995,
            birthMonth = prefs[BIRTH_MONTH] ?: 1,
            taxClass = prefs[TAX_CLASS] ?: 1,
            churchMember = prefs[CHURCH_MEMBER] ?: false,
            childrenUnder25 = prefs[CHILDREN_UNDER_25] ?: 0,
            childAllowance = prefs[CHILD_ALLOWANCE] ?: 0.0,
            healthInsuranceType = prefs[HEALTH_INSURANCE_TYPE] ?: "STATUTORY",
            additionalHealthRate = prefs[ADDITIONAL_HEALTH_RATE] ?: 2.9,
            privateMonthlyPremiumCents = prefs[PRIVATE_MONTHLY_PREMIUM_CENTS] ?: 0,
            taxFreeAllowanceCents = prefs[TAX_FREE_ALLOWANCE_CENTS] ?: 0,
            profileCompleted = prefs[PROFILE_COMPLETED] ?: false,
            backupUri = prefs[BACKUP_URI],
            backupFrequency = freq,
            userName = prefs[USER_NAME],
            dateOfBirth = prefs[DATE_OF_BIRTH],
            language = prefs[LANGUAGE] ?: ""
        )
    }

    suspend fun updateSettings(
        federalState: String,
        birthYear: Int,
        birthMonth: Int,
        taxClass: Int,
        churchMember: Boolean,
        childrenUnder25: Int,
        childAllowance: Double,
        healthInsuranceType: String,
        additionalHealthRate: Double,
        privateMonthlyPremiumCents: Int,
        taxFreeAllowanceCents: Int,
        profileCompleted: Boolean
    ) {
        context.dataStore.edit { prefs ->
            prefs[FEDERAL_STATE] = federalState
            prefs[BIRTH_YEAR] = birthYear
            prefs[BIRTH_MONTH] = birthMonth
            prefs[TAX_CLASS] = taxClass
            prefs[CHURCH_MEMBER] = churchMember
            prefs[CHILDREN_UNDER_25] = childrenUnder25
            prefs[CHILD_ALLOWANCE] = childAllowance
            prefs[HEALTH_INSURANCE_TYPE] = healthInsuranceType
            prefs[ADDITIONAL_HEALTH_RATE] = additionalHealthRate
            prefs[PRIVATE_MONTHLY_PREMIUM_CENTS] = privateMonthlyPremiumCents
            prefs[TAX_FREE_ALLOWANCE_CENTS] = taxFreeAllowanceCents
            prefs[PROFILE_COMPLETED] = profileCompleted
        }
    }

    suspend fun updatePersonalData(userName: String?, dateOfBirth: String?, taxClass: Int) {
        context.dataStore.edit { prefs ->
            if (userName != null) prefs[USER_NAME] else prefs.remove(USER_NAME)
            if (dateOfBirth != null) prefs[DATE_OF_BIRTH] = dateOfBirth
            prefs[TAX_CLASS] = taxClass
        }
    }

    suspend fun deletePersonalData() {
        context.dataStore.edit { prefs ->
            prefs.remove(USER_NAME)
            prefs.remove(DATE_OF_BIRTH)
            prefs[TAX_CLASS] = 1
        }
    }

    suspend fun saveBackupUri(uri: String) {
        context.dataStore.edit { prefs ->
            prefs[BACKUP_URI] = uri
        }
    }

    suspend fun saveBackupFrequency(frequency: BackupFrequency) {
        context.dataStore.edit { prefs ->
            prefs[BACKUP_FREQUENCY] = frequency.name
        }
    }

    suspend fun saveLanguage(language: String) {
        context.dataStore.edit { prefs ->
            prefs[LANGUAGE] = language
        }
    }
}
