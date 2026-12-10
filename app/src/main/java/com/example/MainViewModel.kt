package com.example

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.theme.ThemeMode
import com.example.domain.repository.UserSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

class MainViewModel(
    private val userSettingsRepository: UserSettingsRepository? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        userSettingsRepository?.let { repository ->
            viewModelScope.launch {
                repository.getOrCreateDefaultSettings()
                repository.observeSettings().collect { settings ->
                    _uiState.update { it.copy(themeMode = settings.themePreference) }
                }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        userSettingsRepository?.let { repository ->
            viewModelScope.launch {
                repository.updateThemeMode(mode)
            }
        }
    }

    companion object {
        fun provideFactory(userSettingsRepository: UserSettingsRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(userSettingsRepository) as T
                }
            }
    }
}
