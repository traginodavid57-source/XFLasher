package com.xflasher.app.core

import android.content.Context
import com.xflasher.app.FlashManager
import com.xflasher.app.ShellHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupEngine {

    fun backupPartition(
        context: Context,
        partitionBase: String,
        compress: Boolean,
        onLine: (String) -> Unit,
        onProgress: (Long, Long) -> Unit
    ): EngineResult {
        val started = System.currentTimeMillis()
        val log = StringBuilder()
        fun emit(s: String) { log.append(s).append("\n"); onLine(s) }
        val (_, blockPath) = FlashManager.resolveTargetPartition(partitionBase)
        val (_, sizeOut) = ShellHelper.runAsRoot("blockdev --getsize64 \"$blockPath\" 2>/dev/null || echo 0")
        val total = sizeOut.trim().toLongOrNull() ?: 0L
        if (total <= 0) {
            emit("ERROR: Partition not found or size 0: $blockPath")
            return EngineResult(2, log.toString(), null, System.currentTimeMillis() - started, false)
        }
        val stamp = SimpleDateFormat("yyyy-MM-dd--HH-mm-ss", Locale.US).format(Date())
        val dir = File("/storage/emulated/0/XFLasher_Backups/$stamp")
        val rawOut = File(dir, "$partitionBase.img")
        val cmd = "mkdir -p \"${dir.absolutePath}\""
        ShellHelper.runAsRoot(cmd)
        emit("Backup $blockPath -> ${rawOut.absolutePath}")
        var exit = 1
        if (NativeBinary.isAvailable(context)) {
            val rc = NativeBinary.backup(blockPath, rawOut.absolutePath, { emit(it) }, { w, t -> onProgress(w, t) })
            if (rc == 0) exit = 0 else emit("Native backup failed ($rc), fallback shell")
        }
        if (exit != 0) {
            val bs = 1048576
            val totalBlocks = ((total + bs - 1) / bs).toInt()
            val chunk = 8
            val script = """
                DST="${rawOut.absolutePath}"
                SRC="$blockPath"
                BS=$bs
                CHUNK=$chunk
                TOTAL=$totalBlocks
                mkdir -p "${dir.absolutePath}"
                i=0
                : > "${'$'}DST"
                while [ ${'$'}i -lt ${'$'}TOTAL ]; do
                  dd if="${'$'}SRC" of="${'$'}DST" bs=${'$'}BS skip=${'$'}i seek=${'$'}i count=${'$'}CHUNK conv=notrunc 2>/dev/null
                  R=${'$'}?
                  if [ ${'$'}R -ne 0 ]; then echo "ERROR: dd failed at chunk ${'$'}i (code ${'$'}R)"; exit ${'$'}R; fi
                  i=${'$'}((i + CHUNK))
                  [ ${'$'}i -gt ${'$'}TOTAL ] && i=${'$'}TOTAL
                  echo "PROGRESS:${'$'}((i * BS)):${'$'}((TOTAL * BS))"
                done
                sync
                echo "DONE"
                exit 0
            """.trimIndent()
            val (code, _) = ShellHelper.runAsRootStreaming(script) { line ->
                if (line.startsWith("PROGRESS:")) {
                    val p = line.split(":")
                    val w = p.getOrNull(1)?.toLongOrNull() ?: 0L
                    val t = p.getOrNull(2)?.toLongOrNull() ?: total
                    onProgress(w, t)
                } else emit(line)
            }
            exit = code
        }
        if (exit != 0) return EngineResult(exit, log.toString(), null, System.currentTimeMillis() - started, false)

        val sha = FlashEngine.sha256OfFile(rawOut.absolutePath)
        if (sha != null) {
            File(dir, "$partitionBase.img.sha256").writeText("$sha  $partitionBase.img\n")
            emit("SHA256: $sha")
        }
        var finalFile = rawOut
        if (compress) {
            val gz = File(dir, "$partitionBase.img.gz")
            emit("Compressing to gzip...")
            if (CompressionUtils.gzipFile(rawOut, gz, { emit(it) })) {
                val gzSha = FlashEngine.sha256OfFile(gz.absolutePath)
                if (gzSha != null) File(dir, "$partitionBase.img.gz.sha256").writeText("$gzSha  ${gz.name}\n")
                rawOut.delete()
                finalFile = gz
            } else emit("WARNING: compress failed, keeping raw .img")
        }
        emit("Backup saved: ${finalFile.absolutePath}")
        return EngineResult(0, log.toString(), sha, System.currentTimeMillis() - started, false)
    }

    fun restoreBackup(
        context: Context,
        backupFile: File,
        partitionBase: String,
        expectedSha256: String?,
        force: Boolean,
        onLine: (String) -> Unit,
        onProgress: (Long, Long) -> Unit
    ): EngineResult {
        val log = StringBuilder()
        fun emit(s: String) { log.append(s).append("\n"); onLine(s) }
        if (expectedSha256 != null && expectedSha256.isNotBlank()) {
            emit("Verifying backup SHA256...")
            val actual = FlashEngine.sha256OfFile(backupFile.absolutePath)
            if (actual == null || !actual.equals(expectedSha256.trim(), ignoreCase = true)) {
                emit("ERROR: Checksum mismatch (expected=$expectedSha256 actual=$actual)")
                if (!force) return EngineResult(5, log.toString(), actual, 0, false)
                emit("WARNING: Forced restore despite checksum mismatch")
            } else emit("Checksum OK")
        }
        val options = FlashOptions(
            autoBackup = false,
            verifyAfter = false,
            allowSparseExpand = true,
            allowDecompress = true,
            forceHeaderMismatch = true,
            forceOversize = force,
            dryRun = false,
            targetInactiveSlot = false
        )
        val res = FlashEngine.flashImage(context, backupFile.absolutePath, partitionBase, options, { emit(it) }, onProgress)
        return res.copy(log = log.toString() + res.log)
    }
}