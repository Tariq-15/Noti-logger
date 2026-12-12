package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "applications")
data class AppEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val isSupported: Boolean = true
)
