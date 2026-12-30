package com.aavarvd.halyra.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val version: String,
    val releaseUrl: String,
)

object UpdateChecker {
    private const val currentVersion = "2.3"

    private const val releaseApiUrl = "https://api.github.com/repos/aavarvdXD/Halyra/releases/latest"

    suspend fun checkForUpdate(): UpdateInfo? = withContext(Dispatchers.IO) {
        val connection = URL(releaseApiUrl)
            .openConnection() as HttpURLConnection

        connection.requestMethod = "GET"
        connection.connectTimeout = 5000
        connection.readTimeout = 5000

        connection.setRequestProperty(
            "Accept",
            "application/vnd.github+json"
        )

        connection.setRequestProperty(
            "User-Agent",
            "Halyra"
        )

        try {
            if (connection.responseCode != 200)
                throw IOException("GitHub returned HTTP ${connection.responseCode}")

            val response = connection.inputStream
                .bufferedReader()
                .use { it.readText() }

            val latestVersion = Regex(
                "\"tag_name\"\\s*:\\s*\"([^\"]+)\""
            ).find(response)?.groupValues?.get(1)
                ?: throw IOException("Could not find release version")

            val releaseUrl = Regex(
                "\"html_url\"\\s*:\\s*\"([^\"]+)\""
            ).find(response)?.groupValues?.get(1)
                ?: throw IOException("Could not find release URL")

            if (isNewerVersion(latestVersion, currentVersion)) UpdateInfo(version = latestVersion, releaseUrl = releaseUrl)
            else null
        } finally {
            connection.disconnect()
        }
    }

    private fun isNewerVersion(latest: String, current: String): Boolean {
        val lastestParts = latest.removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        val currentParts = current.removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }

        for (i in 0 until maxOf(lastestParts.size, currentParts.size)) {
            val latestPart = lastestParts.getOrElse(i) { 0 }
            val currentPart = currentParts.getOrElse(i) { 0 }
            if (latestPart != currentPart) return latestPart > currentPart
        }
        return false
    }
}