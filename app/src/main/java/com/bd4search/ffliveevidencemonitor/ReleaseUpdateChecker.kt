package com.bd4search.ffliveevidencemonitor

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

sealed class UpdateCheckResult {
    data class Available(val version: String, val releaseUrl: String, val notes: String) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Failed(val reason: String) : UpdateCheckResult()
}

object SemanticVersion {
    private val pattern = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)(?:[-+].*)?$")

    fun compare(first: String, second: String): Int? {
        fun parts(value: String): List<Long>? {
            val match = pattern.matchEntire(value.trim()) ?: return null
            return (1..3).map { match.groupValues[it].toLongOrNull() ?: return null }
        }
        val a = parts(first) ?: return null
        val b = parts(second) ?: return null
        for (index in 0..2) {
            val comparison = a[index].compareTo(b[index])
            if (comparison != 0) return comparison
        }
        return 0
    }
}

object ReleaseUpdateChecker {
    private const val RELEASE_API = "https://api.github.com/repos/bd4search/FFLiveEvidenceMonitor/releases/latest"
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun check(context: Context, callback: (UpdateCheckResult) -> Unit) {
        val appContext = context.applicationContext
        executor.execute {
            val result = try {
                val connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "FFLiveEvidenceMonitor-Android")
                }
                try {
                    if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                        throw IllegalStateException("GitHub returned HTTP ${connection.responseCode}")
                    }
                    val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val release = JSONObject(body)
                    val tag = release.optString("tag_name")
                    val releaseUrl = release.optString("html_url")
                    if (!releaseUrl.startsWith("https://github.com/bd4search/FFLiveEvidenceMonitor/releases/")) {
                        throw IllegalStateException("Release URL is invalid")
                    }
                    val current = appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName
                        ?: throw IllegalStateException("Installed version is unavailable")
                    val comparison = SemanticVersion.compare(tag, current)
                        ?: throw IllegalStateException("Version tag is not a supported stable version")
                    if (comparison > 0) {
                        UpdateCheckResult.Available(tag.removePrefix("v"), releaseUrl, release.optString("body"))
                    } else {
                        UpdateCheckResult.UpToDate(current)
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (error: Exception) {
                UpdateCheckResult.Failed(error.message ?: error.javaClass.simpleName)
            }
            mainHandler.post { callback(result) }
        }
    }
}
