package com.xflasher.app.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class FlashRecord(
    val timestamp: Long,
    val mode: String,
    val partition: String,
    val sourceName: String,
    val sizeBytes: Long,
    val sha256: String?,
    val exitCode: Int,
    val durationMs: Long,
    val usedNative: Boolean
)

object HistoryStore {
    private const val PREFS = "xflasher_history"
    private const val KEY = "records"
    private const val MAX = 50

    fun add(context: Context, rec: FlashRecord) {
        val arr = loadArray(context)
        val obj = JSONObject().apply {
            put("ts", rec.timestamp); put("mode", rec.mode); put("partition", rec.partition)
            put("source", rec.sourceName); put("size", rec.sizeBytes)
            put("sha", rec.sha256 ?: JSONObject.NULL); put("exit", rec.exitCode)
            put("dur", rec.durationMs); put("native", rec.usedNative)
        }
        val out = JSONArray(); out.put(obj)
        for (i in 0 until arr.length()) { if (i >= MAX - 1) break; out.put(arr.get(i)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, out.toString()).apply()
    }

    fun list(context: Context): List<FlashRecord> {
        val arr = loadArray(context); val res = mutableListOf<FlashRecord>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            res.add(
                FlashRecord(
                    timestamp = o.optLong("ts"), mode = o.optString("mode"), partition = o.optString("partition"),
                    sourceName = o.optString("source"), sizeBytes = o.optLong("size"),
                    sha256 = if (o.isNull("sha")) null else o.optString("sha"),
                    exitCode = o.optInt("exit"), durationMs = o.optLong("dur"), usedNative = o.optBoolean("native")
                )
            )
        }
        return res
    }

    private fun loadArray(context: Context): JSONArray {
        val s = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        return try { JSONArray(s) } catch (_: Exception) { JSONArray() }
    }
}