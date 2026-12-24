package com.xflasher.app.core

import android.content.Context
import com.xflasher.app.ShellHelper
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class DecompressResult(val file: File?, val format: String?, val error: String?)

object CompressionUtils {

    fun detect(file: File): String? {
        return try {
            val b = ByteArray(512)
            val n = FileInputStream(file).use { it.read(b) }
            if (n < 4) return null
            fun u(i: Int) = b[i].toInt() and 0xFF
            if (u(0) == 0x1F && u(1) == 0x8B) return "gzip"
            if (u(0) == 0x04 && u(1) == 0x22 && u(2) == 0x4D && u(3) == 0x18) return "lz4"
            if (u(0) == 0x28 && u(1) == 0xB5 && u(2) == 0x2F && u(3) == 0xFD) return "zstd"
            if (u(0) == 0xFD && u(1) == 0x37 && u(2) == 0x7A && u(3) == 0x58 && u(4) == 0x5A && u(5) == 0x00) return "xz"
            if (u(0) == 0x42 && u(1) == 0x5A && u(2) == 0x68) return "bzip2"
            if (n > 262 && String(b, 257, 5, Charsets.ISO_8859_1) == "ustar") return "tar"
            null
        } catch (_: Exception) { null }
    }

    private fun decompressGzip(src: File, dst: File, onLine: (String) -> Unit) {
        GZIPInputStream(BufferedInputStream(FileInputStream(src))).use { ins ->
            BufferedOutputStream(FileOutputStream(dst)).use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val r = ins.read(buf)
                    if (r <= 0) break
                    out.write(buf, 0, r)
                }
            }
        }
        onLine("Gzip decompressed -> ${dst.absolutePath}")
    }

    private fun decompressShell(context: Context, src: File, dst: File, format: String, onLine: (String) -> Unit): Boolean {
        val tool = when (format) {
            "lz4" -> BinaryProvider.find("lz4") ?: BinaryProvider.find("busybox")
            "zstd" -> BinaryProvider.find("zstd") ?: BinaryProvider.find("busybox")
            "xz" -> BinaryProvider.find("xz") ?: BinaryProvider.find("busybox")
            "bzip2" -> BinaryProvider.find("bzip2") ?: BinaryProvider.find("busybox")
            else -> null
        } ?: return false
        val cmd = when (format) {
            "lz4" -> if (tool.contains("busybox")) "\"$tool\" unlz4 -c \"$src\" > \"$dst\"" else "\"$tool\" -d -c \"$src\" > \"$dst\""
            "zstd" -> if (tool.contains("busybox")) "\"$tool\" zstd -d -c \"$src\" > \"$dst\"" else "\"$tool\" -d -c \"$src\" > \"$dst\""
            "xz" -> if (tool.contains("busybox")) "\"$tool\" xz -d -c \"$src\" > \"$dst\"" else "\"$tool\" -d -c \"$src\" > \"$dst\""
            "bzip2" -> if (tool.contains("busybox")) "\"$tool\" bunzip2 -c \"$src\" > \"$dst\"" else "\"$tool\" -d -c \"$src\" > \"$dst\""
            else -> return false
        }
        val (code, out) = ShellHelper.runAsRoot(cmd + " 2>&1")
        onLine("Decompress via $format (code=$code): ${out.trim().take(200)}")
        return code == 0 && dst.exists() && dst.length() > 0
    }

    private fun decompressTar(context: Context, src: File, onLine: (String) -> Unit): DecompressResult {
        val dir = File(context.cacheDir, "tar_${System.currentTimeMillis()}")
        dir.mkdirs()
        val tar = BinaryProvider.find("tar") ?: BinaryProvider.find("busybox")
        val cmd = if (tar?.contains("busybox") == true) "\"$tar\" tar -xf \"$src\" -C \"${dir.absolutePath}\""
        else "\"${tar ?: "tar"}\" -xf \"$src\" -C \"${dir.absolutePath}\""
        val (code, out) = ShellHelper.runAsRoot(cmd + " 2>&1")
        onLine("Tar extract (code=$code): ${out.trim().take(200)}")
        val files = dir.listFiles()?.filter { it.isFile && it.extension.lowercase() in listOf("img", "bin") } ?: emptyList()
        return when {
            code != 0 -> DecompressResult(null, "tar", "tar extract failed")
            files.size == 1 -> DecompressResult(files[0], "tar", null)
            files.isEmpty() -> DecompressResult(null, "tar", "No image found in tar")
            else -> DecompressResult(null, "tar", "Tar contains multiple images (${files.size}); extract manually")
        }
    }

    fun decompressIfNeeded(context: Context, src: File, onLine: (String) -> Unit): DecompressResult {
        val fmt = detect(src) ?: return DecompressResult(src, null, null)
        if (fmt == "tar") return decompressTar(context, src, onLine)
        val out = File(context.cacheDir, "decompressed_${src.name}")
        return try {
            when (fmt) {
                "gzip" -> { decompressGzip(src, out, onLine); DecompressResult(out, fmt, null) }
                else -> {
                    if (decompressShell(context, src, out, fmt, onLine)) DecompressResult(out, fmt, null)
                    else DecompressResult(null, fmt, "No tool available to decompress $fmt")
                }
            }
        } catch (e: Exception) {
            DecompressResult(null, fmt, "Decompress failed: ${e.message}")
        }
    }

    fun gzipFile(src: File, dst: File, onLine: (String) -> Unit): Boolean {
        return try {
            GZIPOutputStream(BufferedOutputStream(FileOutputStream(dst))).use { out ->
                FileInputStream(src).use { ins ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val r = ins.read(buf)
                        if (r <= 0) break
                        out.write(buf, 0, r)
                    }
                }
            }
            onLine("Compressed -> ${dst.absolutePath}")
            true
        } catch (e: Exception) {
            onLine("Gzip failed: ${e.message}")
            false
        }
    }

    fun gzipBytes(data: ByteArray): ByteArray {
        val bos = java.io.ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(data) }
        return bos.toByteArray()
    }

    fun gunzipBytes(data: ByteArray): ByteArray? {
        return try {
            GZIPInputStream(data.inputStream()).use { it.readBytes() }
        } catch (_: Exception) { null }
    }
}