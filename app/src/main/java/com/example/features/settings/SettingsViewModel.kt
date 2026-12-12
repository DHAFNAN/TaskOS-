package com.example.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.TimeProvider
import com.example.domain.models.CarryOverDestinationPolicy
import com.example.domain.models.UserSettings
import com.example.domain.repository.UserSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val isLoading: Boolean = true,
    val globalCarryOverEnabled: Boolean = true,
    val globalCarryOverDestinationPolicy: CarryOverDestinationPolicy = CarryOverDestinationPolicy.NEXT_DAY,
    val expirationHoursInput: String = "24",
    val expirationHoursError: String? = null,
    val statusMessage: String? = null,
)

class SettingsViewModel(
    private val userSettingsRepository: UserSettingsRepository,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private var latestSettings: UserSettings? = null

    init {
        viewModelScope.launch {
            userSettingsRepository.getOrCreateDefaultSettings()
            userSettingsRepository.observeSettings().collect { settings ->
                latestSettings = settings
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        globalCarryOverEnabled = settings.globalCarryOverEnabled,
                        globalCarryOverDestinationPolicy = settings.globalCarryOverDestinationPolicy,
                        expirationHoursInput = if (current.isLoading) {
                            settings.globalCarryOverExpirationHours.toString()
                        } else {
                            current.expirationHoursInput
                        },
                    )
                }
            }
        }
    }

    fun setGlobalCarryOverEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val base = latestSettings ?: userSettingsRepository.getOrCreateDefaultSettings()
            val updated = base.copy(
                globalCarryOverEnabled = enabled,
                updatedAt = timeProvider.currentTimeMillis(),
            )
            userSettingsRepository.saveSettings(updated)
            _uiState.update {
                it.copy(
                    globalCarryOverEnabled = enabled,
                    statusMessage = if (enabled) "Global carry-over enabled." else "Global carry-over disabled.",
                )
            }
        }
    }

    fun setGlobalCarryOverDestinationPolicy(policy: CarryOverDestinationPolicy) {
        viewModelScope.launch {
            val base = latestSettings ?: userSettingsRepository.getOrCreateDefaultSettings()
            val updated = base.copy(
                globalCarryOverDestinationPolicy = policy,
                updatedAt = timeProvider.currentTimeMillis(),
            )
            userSettingsRepository.saveSettings(updated)
            val label = when (policy) {
                CarryOverDestinationPolicy.NEXT_DAY -> "Next Day"
                CarryOverDestinationPolicy.NEXT_AVAILABLE_DAY -> "Next Available Scheduled Day"
            }
            _uiState.update {
                it.copy(
                    globalCarryOverDestinationPolicy = policy,
                    statusMessage = "Default carry-over destination set to $label.",
                )
            }
        }
    }

    fun onExpirationHoursInputChange(value: String) {
        _uiState.update {
            it.copy(
                expirationHoursInput = value,
                expirationHoursError = null,
                statusMessage = null,
            )
        }
    }

    fun saveExpirationHours() {
        val parsed = _uiState.value.expirationHoursInput.trim().toIntOrNull()
        if (parsed == null || parsed <= 0) {
            _uiState.update {
                it.copy(
                    expirationHoursError = "Enter a whole number of hours greater than 0.",
                    statusMessage = null,
                )
            }
            return
        }
        viewModelScope.launch {
            val base = latestSettings ?: userSettingsRepository.getOrCreateDefaultSettings()
            val updated = base.copy(
                globalCarryOverExpirationHours = parsed,
                updatedAt = timeProvider.currentTimeMillis(),
            )
            userSettingsRepository.saveSettings(updated)
            _uiState.update {
                it.copy(
                    expirationHoursInput = parsed.toString(),
                    expirationHoursError = null,
                    statusMessage = "Default carry-over expiration updated to ${parsed}h.",
                )
            }
        }
    }

    companion object {
        fun provideFactory(
            userSettingsRepository: UserSettingsRepository,
            timeProvider: TimeProvider,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SettingsViewModel(
                    userSettingsRepository = userSettingsRepository,
                    timeProvider = timeProvider,
                ) as T
            }
        }
    }
}
