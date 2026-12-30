package com.opennfc.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

/** Checks the GitHub Releases API for a newer signed APK to self-update from. */
object UpdateChecker {

    private const val LATEST_URL = "https://api.github.com/repos/hoanglt1223/open-nfc/releases/latest"
    private val json = Json { ignoreUnknownKeys = true }

    data class UpdateInfo(val version: String, val notes: String, val apkUrl: String)

    @Serializable
    private data class Release(
        @SerialName("tag_name") val tagName: String = "",
        val name: String = "",
        val body: String = "",
        val assets: List<Asset> = emptyList(),
    )

    @Serializable
    private data class Asset(val name: String = "", @SerialName("browser_download_url") val url: String = "")

    /** Returns update info only when the latest release is newer than [currentVersion]. */
    fun latest(currentVersion: String): UpdateInfo? {
        val release = fetch() ?: return null
        val latestVer = release.tagName.removePrefix("v")
        if (!isNewer(latestVer, currentVersion.removePrefix("v"))) return null
        val apk = release.assets.firstOrNull { it.name.endsWith(".apk") } ?: return null
        return UpdateInfo(latestVer, release.body.ifBlank { release.name }, apk.url)
    }

    private fun fetch(): Release? = runCatching {
        val conn = (URL(LATEST_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "open-nfc")
            connectTimeout = 12000
            readTimeout = 12000
        }
        conn.inputStream.bufferedReader().use { json.decodeFromString<Release>(it.readText()) }
    }.getOrNull()

    /** Semantic version compare: true when [candidate] > [current]. */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = candidate.split(".").map { it.toIntOrNull() ?: 0 }
        val b = current.split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
