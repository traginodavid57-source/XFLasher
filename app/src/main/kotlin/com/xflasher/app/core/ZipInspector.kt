package com.xflasher.app.core

import java.util.zip.ZipFile

data class ZipEntryInfo(val name: String, val size: Long, val compressed: Long)

object ZipInspector {
    fun list(zipPath: String): List<ZipEntryInfo> {
        return try {
            ZipFile(zipPath).use { zf ->
                val e = zf.entries()
                generateSequence { if (e.hasMoreElements()) e.nextElement() else null }
                    .map { ZipEntryInfo(it.name, it.size, it.compressedSize) }
                    .toList()
            }
        } catch (_: Exception) { emptyList() }
    }

    fun readText(zipPath: String, entryName: String, maxBytes: Int = 128 * 1024): String? {
        return try {
            ZipFile(zipPath).use { zf ->
                val entry = zf.getEntry(entryName) ?: return null
                zf.getInputStream(entry).use { input ->
                    val buf = ByteArray(maxBytes)
                    var total = 0
                    while (total < maxBytes) {
                        val r = input.read(buf, total, maxBytes - total)
                        if (r <= 0) break
                        total += r
                    }
                    String(buf, 0, total, Charsets.UTF_8)
                }
            }
        } catch (_: Exception) { null }
    }

    fun isAnyKernel(zipPath: String): Boolean = list(zipPath).any { it.name == "META-INF/com/google/android/update-binary" }
}