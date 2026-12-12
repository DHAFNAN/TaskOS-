package com.example

import android.app.Application
import com.example.core.di.AppContainer
import com.example.core.di.DefaultAppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TaskOsApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
        applicationScope.launch(container.dispatchers.io) {
            runCatching {
                container.taskRepository.ensureBuiltInMeasurementUnits()
                container.generateMissingOccurrencesUseCase()
                container.processCarryOverUseCase()
            }
        }
    }
}
