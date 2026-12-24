package com.xflasher.app.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ProfileEntry(
    val filePath: String,
    val partition: String,
    val expectedSha256: String?,
    val slotPolicy: String,
    val headerCheck: Boolean
)

data class FlashProfile(
    val name: String,
    val version: Int,
    val entries: List<ProfileEntry>,
    val createdAt: Long
)

object ProfileStore {
    private fun dir(context: Context): File = File(context.filesDir, "profiles").apply { mkdirs() }

    fun save(context: Context, profile: FlashProfile): File {
        val f = File(dir(context), "${sanitize(profile.name)}.xfl")
        f.writeText(toJson(profile))
        return f
    }

    fun list(context: Context): List<FlashProfile> {
        return dir(context).listFiles()?.filter { it.extension == "xfl" }?.mapNotNull { runCatching { fromJson(it.readText()) }.getOrNull() } ?: emptyList()
    }

    fun delete(context: Context, name: String): Boolean = File(dir(context), "${sanitize(name)}.xfl").delete()

    fun exportToSdcard(context: Context, profile: FlashProfile): File? {
        val outDir = File("/storage/emulated/0/XFLasher_profiles")
        outDir.mkdirs()
        val f = File(outDir, "${sanitize(profile.name)}.xfl")
        return try { f.writeText(toJson(profile)); f } catch (_: Exception) { null }
    }

    fun importFromFile(context: Context, file: File): FlashProfile? {
        val p = fromJson(file.readText()) ?: return null
        save(context, p)
        return p
    }

    private fun sanitize(s: String): String = s.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(60).ifEmpty { "profile" }

    fun toJson(p: FlashProfile): String {
        val root = JSONObject()
        root.put("name", p.name)
        root.put("version", p.version)
        root.put("createdAt", p.createdAt)
        val arr = JSONArray()
        for (e in p.entries) {
            arr.put(JSONObject().apply {
                put("filePath", e.filePath)
                put("partition", e.partition)
                put("expectedSha256", e.expectedSha256 ?: JSONObject.NULL)
                put("slotPolicy", e.slotPolicy)
                put("headerCheck", e.headerCheck)
            })
        }
        root.put("entries", arr)
        return root.toString(2)
    }

    fun fromJson(text: String): FlashProfile? {
        return try {
            val o = JSONObject(text)
            val arr = o.optJSONArray("entries") ?: JSONArray()
            val entries = mutableListOf<ProfileEntry>()
            for (i in 0 until arr.length()) {
                val e = arr.getJSONObject(i)
                entries.add(
                    ProfileEntry(
                        filePath = e.optString("filePath"),
                        partition = e.optString("partition"),
                        expectedSha256 = if (e.isNull("expectedSha256")) null else e.optString("expectedSha256"),
                        slotPolicy = e.optString("slotPolicy", "auto"),
                        headerCheck = e.optBoolean("headerCheck", true)
                    )
                )
            }
            FlashProfile(
                name = o.optString("name", "Unnamed"),
                version = o.optInt("version", 1),
                entries = entries,
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        } catch (_: Exception) { null }
    }
}