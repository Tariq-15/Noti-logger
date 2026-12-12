package com.example.model

enum class SupportedApp(
    val packageName: String,
    val displayName: String,
    val shortName: String
) {
    WHATSAPP(
        packageName = "com.whatsapp",
        displayName = "WhatsApp",
        shortName = "WhatsApp"
    ),
    MESSENGER(
        packageName = "com.facebook.orca",
        displayName = "Facebook Messenger",
        shortName = "Messenger"
    ),
    INSTAGRAM(
        packageName = "com.instagram.android",
        displayName = "Instagram",
        shortName = "Instagram"
    );

    companion object {
        fun fromPackageName(packageName: String?): SupportedApp? {
            if (packageName.isNullOrBlank()) return null
            return entries.firstOrNull { it.packageName == packageName }
        }
    }
}

enum class MatchMode {
    EXACT,
    FLEXIBLE
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    CSV("csv", "text/csv", "CSV"),
    TXT("txt", "text/plain", "TXT")
}
