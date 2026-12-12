package com.aavarvd.halyra.settings

import java.io.File
import java.util.Properties

class SettingsRepository {
    private val settingsFile = File(
        System.getProperty("user.home"),
        ".halyra/settings.properties"
    )

    fun loadInterpreterPath(): String {
        if (!settingsFile.exists()) return "python3"

        val properties = Properties()

        settingsFile.inputStream().use { properties.load(it) }

        return properties.getProperty(
            "pythonInterpreter",
            "python3"
        )
    }

    fun saveInterpreterPath(path: String) {
        val properties = Properties()

        if (settingsFile.exists()) settingsFile.inputStream().use { properties.load(it) }
        settingsFile.parentFile.mkdirs()

        properties.setProperty("pythonInterpreter", path)

        settingsFile.outputStream().use { properties.store(it, "Halyra Settings") }
    }
}