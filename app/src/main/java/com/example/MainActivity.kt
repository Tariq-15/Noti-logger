package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.SubahCatcherRoot
import com.example.ui.theme.SubahCatcherTheme
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.SubahViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val factory = remember(application) { SubahViewModelFactory(application) }
            val settingsViewModel: SettingsViewModel = viewModel(factory = factory)
            val themeMode by settingsViewModel.themeMode.collectAsStateWithLifecycle()

            SubahCatcherTheme(themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SubahCatcherRoot(settingsViewModel = settingsViewModel)
                }
            }
        }
    }
}
