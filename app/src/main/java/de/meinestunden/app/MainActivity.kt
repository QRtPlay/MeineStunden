package de.meinestunden.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.os.LocaleListCompat
import de.meinestunden.app.data.UserSettingsRepository
import de.meinestunden.app.ui.HomeScreen
import de.meinestunden.app.ui.HomeViewModel
import de.meinestunden.app.ui.JobScreen
import de.meinestunden.app.ui.JobViewModel
import de.meinestunden.app.ui.JobViewModelFactory
import de.meinestunden.app.ui.theme.MeineStundenTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

sealed interface Screen {
    object Home : Screen
    data class Job(val jobId: Long) : Screen
}

class MainActivity : AppCompatActivity() {
    private val homeViewModel: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settingsRepo = UserSettingsRepository(applicationContext)
        runBlocking {
            val settings = settingsRepo.settingsFlow.first()
            if (settings.language.isNotEmpty()) {
                val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                if (!current.startsWith(settings.language)) {
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(settings.language))
                }
            }
        }
        enableEdgeToEdge()
        setContent {
            MeineStundenTheme {
                var screen by remember { mutableStateOf<Screen>(Screen.Home) }
                when (val s = screen) {
                    is Screen.Home -> HomeScreen(homeViewModel) { jobId ->
                        screen = Screen.Job(jobId)
                    }
                    is Screen.Job -> {
                        val jobViewModel = remember(s.jobId) {
                            JobViewModelFactory(application, s.jobId).create(JobViewModel::class.java)
                        }
                        JobScreen(jobViewModel) {
                            screen = Screen.Home
                        }
                    }
                }
            }
        }
    }
}
