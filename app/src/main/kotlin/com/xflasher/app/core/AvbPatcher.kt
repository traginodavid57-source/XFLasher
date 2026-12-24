package com.xflasher.app.core

import android.content.Context
import java.io.File
import java.io.RandomAccessFile

data class AvbFooterInfo(
    val originalImageSize: Long,
    val vbmetaOffset: Long,
    val vbmetaSize: Long
)

object AvbPatcher {

    private fun le32(b: ByteArray, off: Int): Long =
        (b[off].toLong() and 0xFF) or ((b[off+1].toLong() and 0xFF) shl 8) or
                ((b[off+2].toLong() and 0xFF) shl 16) or ((b[off+3].toLong() and 0xFF) shl 24)

    private fun le64(b: ByteArray, off: Int): Long = le32(b, off) or (le32(b, off + 4) shl 32)

    private fun writeLE32(b: ByteArray, off: Int, v: Long) {
        b[off] = (v and 0xFF).toByte()
        b[off+1] = ((v shr 8) and 0xFF).toByte()
        b[off+2] = ((v shr 16) and 0xFF).toByte()
        b[off+3] = ((v shr 24) and 0xFF).toByte()
    }

    fun isVbmeta(file: File): Boolean {
        return try {
            val b = ByteArray(4)
            RandomAccessFile(file, "r").use { it.readFully(b) }
            String(b, Charsets.ISO_8859_1) == "AVB0"
        } catch (_: Exception) { false }
    }

    fun readFlags(file: File): Int? {
        return try {
            val b = ByteArray(124)
            RandomAccessFile(file, "r").use { it.readFully(b) }
            if (String(b, 0, 4, Charsets.ISO_8859_1) != "AVB0") return null
            (le32(b, 120).toInt())
        } catch (_: Exception) { null }
    }

    fun patchDisableVerity(context: Context, src: File): Pair<File?, String> {
        return try {
            if (!isVbmeta(src)) return Pair(null, "Not a vbmeta image (magic AVB0 not found)")
            val data = src.readBytes()
            if (data.size < 124) return Pair(null, "vbmeta too small")
            val flags = le32(data, 120).toInt()
            val newFlags = flags or 0x03
            writeLE32(data, 120, newFlags.toLong())
            val backup = File(src.parentFile ?: context.cacheDir, src.name + ".bak")
            if (!backup.exists()) backup.writeBytes(src.readBytes())
            val out = File(context.cacheDir, "vbmeta_patched_${System.currentTimeMillis()}.img")
            out.writeBytes(data)
            Pair(out, "Patched flags: 0x${flags.toString(16)} -> 0x${newFlags.toString(16)} (verity + AVB verification disabled)")
        } catch (e: Exception) {
            Pair(null, "Patch failed: ${e.message}")
        }
    }

    fun detectFooter(file: File): AvbFooterInfo? {
        return try {
            val len = file.length()
            if (len < 64) return null
            val b = ByteArray(64)
            RandomAccessFile(file, "r").use { it.seek(len - 64); it.readFully(b) }
            if (String(b, 0, 4, Charsets.ISO_8859_1) != "AVBf") return null
            val orig = le64(b, 12)
            val vbOff = le64(b, 20)
            val vbSize = le64(b, 28)
            AvbFooterInfo(orig, vbOff, vbSize)
        } catch (_: Exception) { null }
    }

    fun stripAvbFooter(context: Context, bootFile: File, zeroVbmeta: Boolean): Pair<File?, String> {
        val footer = detectFooter(bootFile) ?: return Pair(null, "No AVBf footer (magic AVBf) found in this image")
        return try {
            val original = bootFile.readBytes()
            val footerStart = original.size - 64
            if (footerStart < 0) return Pair(null, "File too small")
            val trimSize = footer.originalImageSize
                .takeIf { it in 1L..footerStart.toLong() }
                ?: footerStart.toLong()
            var vbmetaZeroed = false
            if (zeroVbmeta && footer.vbmetaSize > 0 && footer.vbmetaOffset >= 0) {
                val start = footer.vbmetaOffset
                val end = start + footer.vbmetaSize
                if (start <= Int.MAX_VALUE && end <= original.size.toLong() && end > start) {
                    for (i in start.toInt() until end.toInt()) original[i] = 0
                    vbmetaZeroed = true
                }
            }
            val data = original.copyOf(trimSize.toInt())
            val out = File(context.cacheDir, "noavb_${System.currentTimeMillis()}_${bootFile.name}")
            out.writeBytes(data)
            val removed = original.size - data.size
            Pair(
                out,
                "AVB footer stripped: removed $removed bytes (size ${original.size} -> ${data.size})" +
                    if (zeroVbmeta && vbmetaZeroed) " + embedded vbmeta zeroed" else ""
            )
        } catch (e: Exception) {
            Pair(null, "Strip failed: ${e.message}")
        }
    }
}