package com.glasslauncher.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

sealed class UpdateCheckResult {
    data class UpdateAvailable(
        val latestVersion: String,
        val apkDownloadUrl: String,
        val releaseNotes: String
    ) : UpdateCheckResult()

    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object UpdateChecker {
    private const val RELEASES_API_URL =
        "https://api.github.com/repos/Aleziandre/GlassLauncher/releases/latest"
    private const val RELEASES_PAGE_URL =
        "https://github.com/Aleziandre/GlassLauncher/releases/latest"

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(currentVersion: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "GlassLauncher/$currentVersion")
                }

                val code = connection.responseCode
                if (code == 404) {
                    return@runCatching UpdateCheckResult.UpToDate(currentVersion)
                }
                if (code !in 200..299) {
                    return@runCatching UpdateCheckResult.Error("Update server returned HTTP $code")
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val root = json.parseToJsonElement(body).jsonObject
                val tagName = root["tag_name"]?.jsonPrimitive?.content.orEmpty().removePrefix("v")
                val releaseNotes = root["body"]?.jsonPrimitive?.content.orEmpty()
                val assets = root["assets"]?.jsonArray.orEmpty()

                val apkUrl = assets.firstNotNullOfOrNull { element ->
                    val obj = element.jsonObject
                    val name = obj["name"]?.jsonPrimitive?.content.orEmpty()
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        obj["browser_download_url"]?.jsonPrimitive?.content
                    } else {
                        null
                    }
                } ?: root["html_url"]?.jsonPrimitive?.content ?: RELEASES_PAGE_URL

                if (tagName.isNotBlank() && isNewerVersion(tagName, currentVersion)) {
                    UpdateCheckResult.UpdateAvailable(
                        latestVersion = tagName,
                        apkDownloadUrl = apkUrl,
                        releaseNotes = releaseNotes
                    )
                } else {
                    UpdateCheckResult.UpToDate(currentVersion)
                }
            }.getOrElse { err ->
                UpdateCheckResult.Error(err.localizedMessage ?: "Could not check for updates")
            }
        }

    fun openDownloadUrl(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = latest.split(".").mapNotNull { it.toIntOrNull() }
        val currentParts = current.split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }
}
