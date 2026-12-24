package com.xflasher.app.core

import android.content.Context
import com.xflasher.app.ShellHelper
import java.io.File
import java.io.RandomAccessFile

data class KernelInfo(
    val version: String?,
    val kmi: String?,
    val compression: String,
    val sizeBytes: Long,
    val runningKernel: String?
)

object KernelInspector {

    fun inspectBootImage(context: Context, bootFile: File, onLine: (String) -> Unit): KernelInfo? {
        val info = BootImageParser.parse(bootFile) ?: return null
        val tmp = File(context.cacheDir, "kernel_${System.currentTimeMillis()}.bin")
        BootImageParser.extractRange(bootFile, info.kernelOffset, info.kernelSize, tmp)
        return inspectKernelFile(context, tmp, onLine, true)
    }

    fun inspectKernelFile(context: Context, file: File, onLine: (String) -> Unit, deleteAfter: Boolean = false): KernelInfo {
        var compression = "raw"
        val head = ByteArray(4)
        try { RandomAccessFile(file, "r").use { it.readFully(head) } } catch (_: Exception) {}
        val u = { i: Int -> head[i].toInt() and 0xFF }
        var scanFile = file
        var tmpFile: File? = null
        if (u(0) == 0x1F && u(1) == 0x8B) {
            compression = "gzip"
            val out = File(context.cacheDir, "kernel_unzipped_${System.currentTimeMillis()}.bin")
            try {
                java.util.zip.GZIPInputStream(file.inputStream()).use { ins ->
                    out.outputStream().use { os -> ins.copyTo(os) }
                }
                tmpFile = out; scanFile = out
            } catch (e: Exception) { onLine("Gunzip kernel failed: ${e.message}") }
        } else if (u(0) == 0x04 && u(1) == 0x22 && u(2) == 0x4D && u(3) == 0x18) {
            compression = "lz4"
            val tool = BinaryProvider.find("lz4") ?: BinaryProvider.find("busybox")
            if (tool != null) {
                val out = File(context.cacheDir, "kernel_unlz4_${System.currentTimeMillis()}.bin")
                val cmd = if (tool.contains("busybox")) "\"$tool\" unlz4 -c \"$file\" > \"$out\"" else "\"$tool\" -d -c \"$file\" > \"$out\""
                val (code, _) = ShellHelper.runAsRoot(cmd)
                if (code == 0 && out.length() > 0) { tmpFile = out; scanFile = out }
            }
        } else if (u(0) == 0x28 && u(1) == 0xB5 && u(2) == 0x2F && u(3) == 0xFD) {
            compression = "zstd"
        }

        val version = scanLinuxVersion(scanFile)
        val kmi = version?.let { Regex("android\\d+-\\d+").find(it)?.value }
        val running = try { File("/proc/version").readText().trim() } catch (_: Exception) { null }
        if (deleteAfter) { tmpFile?.delete() }
        return KernelInfo(version, kmi, compression, file.length(), running)
    }

    private fun scanLinuxVersion(file: File): String? {
        val limit = minOf(file.length(), 32L * 1024 * 1024)
        val needle = "Linux version ".toByteArray(Charsets.ISO_8859_1)
        RandomAccessFile(file, "r").use { raf ->
            val buf = ByteArray(1024 * 1024)
            var pos = 0L
            var carry = ByteArray(0)
            while (pos < limit) {
                val toRead = minOf(buf.size.toLong(), limit - pos).toInt()
                val n = raf.read(buf, 0, toRead)
                if (n <= 0) break
                val combined = carry + buf.copyOf(n)
                val idx = indexOf(combined, needle)
                if (idx >= 0) {
                    val sb = StringBuilder()
                    var i = idx
                    while (i < combined.size && sb.length < 256) {
                        val c = combined[i].toInt() and 0xFF
                        if (c == 0 || c == '\n'.code) break
                        if (c in 32..126) sb.append(c.toChar())
                        i++
                    }
                    return sb.toString().trim()
                }
                val keep = minOf(needle.size - 1, combined.size)
                carry = combined.copyOfRange(combined.size - keep, combined.size)
                pos += n
            }
        }
        return null
    }

    private fun indexOf(hay: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || hay.size < needle.size) return -1
        outer@ for (i in 0..hay.size - needle.size) {
            for (j in needle.indices) {
                if (hay[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }
}