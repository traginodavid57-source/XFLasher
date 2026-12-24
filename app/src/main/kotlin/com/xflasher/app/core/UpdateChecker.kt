package com.xflasher.app.core

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tag: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    val apkUrl: String?,
    val publishedAt: String
)

object UpdateChecker {
    private const val API = "https://api.github.com/repos/sennamyb/XFLasher/releases/latest"

    fun fetchLatest(): ReleaseInfo? {
        return try {
            val conn = (URL(API).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000; readTimeout = 15000; requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "XFLasher")
            }
            try {
                if (conn.responseCode != 200) return null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                var apkUrl: String? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                            apkUrl = a.optString("browser_download_url"); break
                        }
                    }
                }
                ReleaseInfo(
                    tag = json.optString("tag_name"),
                    name = json.optString("name"),
                    body = json.optString("body"),
                    htmlUrl = json.optString("html_url"),
                    apkUrl = apkUrl,
                    publishedAt = json.optString("published_at")
                )
            } finally { conn.disconnect() }
        } catch (_: Exception) { null }
    }

    fun isNewer(current: String, latest: String): Boolean {
        fun norm(s: String): List<Int> = s.trim().removePrefix("v").removePrefix("V")
            .split(Regex("[^0-9]+")).filter { it.isNotEmpty() }.map { it.toIntOrNull() ?: 0 }
        val a = norm(current); val b = norm(latest)
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (y > x) return true; if (y < x) return false
        }
        return false
    }
}