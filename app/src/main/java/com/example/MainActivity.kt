package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.configureAppCheck
import com.example.di.AppContainer
import com.example.ui.navigation.StudioAppShell
import com.example.ui.theme.PersonallyMusicTheme
import com.example.viewmodel.AutoSongWizardViewModel
import com.example.viewmodel.CreativeStudiosViewModel
import com.example.viewmodel.GenerationViewModel
import com.example.viewmodel.LibraryViewModel
import com.example.viewmodel.SettingsViewModel

class MainActivity : ComponentActivity() {
    private lateinit var appContainer: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModel creation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        appContainer = AppContainer(applicationContext)

        val generationViewModel = ViewModelProvider(
            this,
            GenerationViewModel.provideFactory(
                context = applicationContext,
                geminiService = appContainer.geminiService,
                projectRepository = appContainer.projectRepository,
                preferences = appContainer.preferences
            )
        )[GenerationViewModel::class.java]

        val creativeViewModel = ViewModelProvider(
            this,
            CreativeStudiosViewModel.provideFactory(
                context = applicationContext,
                geminiService = appContainer.geminiService,
                projectRepository = appContainer.projectRepository,
                preferences = appContainer.preferences
            )
        )[CreativeStudiosViewModel::class.java]

        val libraryViewModel = ViewModelProvider(
            this,
            LibraryViewModel.provideFactory(
                context = applicationContext,
                projectRepository = appContainer.projectRepository
            )
        )[LibraryViewModel::class.java]

        val autoWizardViewModel = ViewModelProvider(
            this,
            AutoSongWizardViewModel.provideFactory(
                context = applicationContext,
                geminiService = appContainer.geminiService,
                projectRepository = appContainer.projectRepository,
                preferences = appContainer.preferences
            )
        )[AutoSongWizardViewModel::class.java]

        val settingsViewModel = ViewModelProvider(
            this,
            SettingsViewModel.provideFactory(
                context = applicationContext,
                preferences = appContainer.preferences
            )
        )[SettingsViewModel::class.java]

        setContent {
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            PersonallyMusicTheme(themeMode = settings.themeMode) {
                StudioAppShell(
                    autoWizardViewModel = autoWizardViewModel,
                    generationViewModel = generationViewModel,
                    creativeViewModel = creativeViewModel,
                    libraryViewModel = libraryViewModel,
                    settingsViewModel = settingsViewModel,
                    audioPlayer = appContainer.audioPlayer
                )
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            appContainer.audioPlayer.release()
        }
        super.onDestroy()
    }
}
