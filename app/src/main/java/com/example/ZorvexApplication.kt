package com.example

import android.app.Application
import com.example.core.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ZorvexApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Note: Firebase App Check is intentionally configured in MainActivity.onCreate(intent)
        // per App Check launch-intent contract, never here in Application.onCreate().
        container = AppContainer(this)
        appScope.launch {
            container.automationEngine.seedDefaultRoutinesIfNeeded()
        }
    }
}
