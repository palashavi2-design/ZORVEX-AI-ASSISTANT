package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.configureAppCheck
import com.example.navigation.ZorvexAppGate
import com.example.ui.theme.ZorvexAiTheme

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val app = application as ZorvexApplication
        setContent {
            val settings by app.container.preferences.settingsFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.preferences.ZorvexSettingsState()
            )
            val windowSizeClass = calculateWindowSizeClass(this)

            ZorvexAiTheme(darkTheme = settings.darkThemeEnabled) {
                ZorvexAppGate(widthSizeClass = windowSizeClass.widthSizeClass)
            }
        }
    }
}
