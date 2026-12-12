package com.example

import android.app.Application
import com.example.data.local.AppPreferences
import com.example.data.local.SubahDatabase
import com.example.data.repository.SubahRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SubahCatcherApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: SubahDatabase by lazy { SubahDatabase.getInstance(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val repository: SubahRepository by lazy { SubahRepository(database) }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            repository.ensureSupportedAppsSeeded()
        }
    }
}
