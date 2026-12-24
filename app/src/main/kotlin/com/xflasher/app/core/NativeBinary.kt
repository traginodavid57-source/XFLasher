package com.xflasher.app.core

import android.content.Context
import com.xflasher.app.ShellHelper
import java.io.File

object NativeBinary {
    private const val ASSET_HASH = "5b8f9a81d6655a540b9c22307167b20b9bf418ce621fac3883c2ac30b87663ce"
    private const val BIN = "/data/local/tmp/xflasher_core"
    @Volatile private var checked = false
    @Volatile private var available = false

    fun isAvailable(context: Context? = null): Boolean {
        if (checked) return available
        synchronized(this) {
            if (checked) return available
            if (context != null) extract(context)
            val (code, output) = ShellHelper.runAsRoot("[ -x \"$BIN\" ] && sha256sum \"$BIN\"")
            available = code == 0 && output.substringBefore(' ') == ASSET_HASH
            checked = true
            return available
        }
    }

    fun reset() { checked = false; available = false }

    private fun extract(context: Context) {
        try {
            val out = File(context.cacheDir, "xflasher_core")
            context.assets.open("xflasher_core").use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            }
            ShellHelper.runAsRoot("cp \"${out.absolutePath}\" \"$BIN\" && chmod 755 \"$BIN\"")
        } catch (_: Exception) { }
    }

    fun flash(src: String, dst: String, onLine: (String) -> Unit, onProgress: (Long, Long) -> Unit): Int {
        val (code, _) = ShellHelper.runAsRootStreaming("$BIN flash \"$src\" \"$dst\" 2>&1") { line ->
            parse(line, onLine, onProgress)
        }
        return code
    }

    fun backup(block: String, dst: String, onLine: (String) -> Unit, onProgress: (Long, Long) -> Unit): Int {
        val (code, _) = ShellHelper.runAsRootStreaming("$BIN backup \"$block\" \"$dst\" 2>&1") { line ->
            parse(line, onLine, onProgress)
        }
        return code
    }

    fun blockSize(block: String): Long {
        val (code, out) = ShellHelper.runAsRoot("$BIN blocksize \"$block\" 2>/dev/null")
        return if (code == 0) out.trim().toLongOrNull() ?: -1L else -1L
    }

    fun scan(block: String, pattern: String): Boolean {
        val (code, out) = ShellHelper.runAsRoot("$BIN scan \"$block\" \"$pattern\" 2>/dev/null")
        return code == 0 && out.trim() == "1"
    }

    private fun parse(line: String, onLine: (String) -> Unit, onProgress: (Long, Long) -> Unit) {
        if (line.startsWith("PROGRESS ")) {
            val p = line.split(" ")
            if (p.size >= 3) {
                val w = p[1].toLongOrNull() ?: 0L
                val t = p[2].toLongOrNull() ?: 0L
                onProgress(w, t)
                return
            }
        }
        onLine(line)
    }
}