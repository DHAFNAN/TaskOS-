package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.navigation.TaskOsAppShell
import com.example.core.theme.TaskOsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as TaskOsApplication).container

        setContent {
            val mainViewModel: MainViewModel = viewModel(
                factory = MainViewModel.provideFactory(appContainer.userSettingsRepository),
            )
            val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()

            TaskOsTheme(themeMode = uiState.themeMode) {
                TaskOsAppShell(
                    appContainer = appContainer,
                    themeMode = uiState.themeMode,
                    onThemeModeChange = mainViewModel::setThemeMode,
                )
            }
        }
    }
}
