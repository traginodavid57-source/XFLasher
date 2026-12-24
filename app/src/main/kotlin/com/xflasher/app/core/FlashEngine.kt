package com.xflasher.app.core

import android.content.Context
import android.os.Build
import com.xflasher.app.FlashManager
import com.xflasher.app.Lang
import com.xflasher.app.ShellHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FlashOptions(
    val autoBackup: Boolean = false,
    val verifyAfter: Boolean = true,
    val allowSparseExpand: Boolean = true,
    val allowDecompress: Boolean = true,
    val forceHeaderMismatch: Boolean = false,
    val forceOversize: Boolean = false,
    val dryRun: Boolean = false,
    val targetInactiveSlot: Boolean = false
)

data class EngineResult(
    val exitCode: Int,
    val log: String,
    val sha256: String?,
    val durationMs: Long,
    val usedNative: Boolean,
    val headerDetected: String? = null,
    val warnings: List<String> = emptyList()
)

object FlashEngine {

    fun sha256OfFile(path: String): String? {
        val (code, out) = ShellHelper.runAsRoot("sha256sum \"$path\" 2>/dev/null")
        if (code != 0) return null
        return out.trim().split(Regex("\\s+")).firstOrNull()?.takeIf { it.length == 64 }
    }

    fun sha256OfBlockPrefix(blockPath: String, sizeBytes: Long): String? {
        val bs = 4096L
        val blocks = (sizeBytes + bs - 1) / bs
        val (code, out) = ShellHelper.runAsRoot("dd if=\"$blockPath\" bs=$bs count=$blocks 2>/dev/null | sha256sum")
        if (code != 0) return null
        return out.trim().split(Regex("\\s+")).firstOrNull()?.takeIf { it.length == 64 }
    }

    private fun logAppend(sb: StringBuilder, onLine: (String) -> Unit, s: String) {
        sb.append(s).append("\n")
        onLine(s)
    }

    private fun humanSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    private fun emitDryRunReport(
        context: Context,
        srcFile: File,
        prepared: File,
        partitionBase: String,
        blockPath: String,
        blockSize: Long,
        srcSize: Long,
        srcSha: String?,
        warnings: List<String>,
        emit: (String) -> Unit
    ) {
        val t = { en: String, id: String -> Lang.t(en, id) }
        val detected = HeaderSanity.detect(prepared)
        val sanity = HeaderSanity.check(prepared, partitionBase)
        val boot = BootImageParser.parse(prepared)
        val footer = AvbPatcher.detectFooter(prepared)
        val rootMarker = if (boot != null) RootPatcher.detectRootInImage(prepared) else null

        emit("")
        emit("===== ${t("SIMULATION REPORT", "LAPORAN SIMULASI")} =====")
        emit(t("Nothing has been written to the device.", "Tidak ada data yang ditulis ke perangkat."))
        emit("")

        // 1. Target & size
        emit("[1] ${t("Target & size", "Tujuan & ukuran")}")
        emit("    ${t("Partition", "Partisi")} : $blockPath")
        emit("    ${t("Source", "Sumber")} : ${prepared.name} (${humanSize(srcSize)})")
        emit("    ${t("Partition capacity", "Kapasitas partisi")} : ${humanSize(blockSize)}")
        if (srcSize <= blockSize) {
            emit("    ${t("Remaining after write", "Sisa setelah ditulis")} : ${humanSize(blockSize - srcSize)}")
            emit("    [OK] ${t("Image fits inside the partition", "Ukuran image muat di partisi")}")
        } else {
            emit("    [WARNING] ${t("Image is larger than the partition", "Ukuran image lebih besar dari partisi")}")
        }
        val originalFormat = HeaderSanity.detect(srcFile)
        if (originalFormat != detected) {
            emit("    ${t("Original format", "Format asli")} : $originalFormat -> $detected")
        }
        emit("    ${t("Detected header", "Header terdeteksi")} : ${sanity.detected}")
        val headerVerdict = if (sanity.ok) {
            t("Header matches the selected partition.", "Header cocok dengan partisi yang dipilih.")
        } else {
            t("Header does not match the selected partition.", "Header tidak cocok dengan partisi yang dipilih.")
        }
        emit("    [${if (sanity.ok) "OK" else "WARNING"}] $headerVerdict")
        emit("")

        // 2. Header & OS
        emit("[2] ${t("Boot header & OS", "Header boot & OS")}")
        if (boot != null) {
            val kind = if (boot.isVendorBoot) "vendor_boot" else "boot / init_boot"
            emit("    ${t("Format", "Format")} : ${boot.magic} v${boot.headerVersion} ($kind)")
            emit("    ${t("Header size", "Ukuran header")} : ${boot.headerSize} B, page ${boot.pageSize} B")
            if (boot.kernelSize > 0 || boot.ramdiskSize > 0) {
                emit("    ${t("Kernel / ramdisk", "Kernel / ramdisk")} : ${humanSize(boot.kernelSize)} / ${humanSize(boot.ramdiskSize)}")
            } else if (boot.vendorRamdiskSize > 0) {
                emit("    ${t("Vendor ramdisk / DTB", "Ramdisk vendor / DTB")} : ${humanSize(boot.vendorRamdiskSize)} / ${humanSize(boot.dtbSize)}")
            }
            val v = boot.osVersion
            val major = (v ushr 25) and 0x7F
            val minor = (v ushr 18) and 0x7F
            val patch = (v ushr 11) and 0x7F
            val year = 2000 + ((v ushr 4) and 0x7F)
            val month = v and 0xF
            if (major in 1..40) {
                val osText = if (month in 1..12) {
                    "Android $major.$minor.$patch · ${year}-${String.format(Locale.US, "%02d", month)}"
                } else {
                    "Android $major.$minor.$patch"
                }
                emit("    ${t("Image OS", "OS image")} : $osText")
            } else {
                emit("    ${t("Image OS", "OS image")} : ${t("not recorded", "tidak tercatat")}")
            }
            emit("    ${t("Running OS", "OS berjalan")} : Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            val secPatch = Build.VERSION.SECURITY_PATCH
            if (!secPatch.isNullOrBlank()) {
                emit("    ${t("Running security patch", "Patch keamanan berjalan")} : $secPatch")
            }
        } else {
            emit("    ${t("Not a boot/init_boot/vendor_boot image, header details skipped.", "Bukan image boot/init_boot/vendor_boot, detail header dilewati.")}")
        }
        emit("")

        // 3. Kernel
        emit("[3] ${t("Kernel comparison", "Perbandingan kernel")}")
        val runningKernel = try { File("/proc/version").readText().trim() } catch (_: Exception) { null }
        emit("    ${t("Running kernel", "Kernel berjalan")} : ${runningKernel ?: t("unknown", "tidak diketahui")}")
        var newKernelVersion: String? = null
        var newKernelComp: String? = null
        if (boot != null && !boot.isVendorBoot && boot.kernelSize > 0) {
            val tmp = File(context.cacheDir, "sim_kernel_${System.currentTimeMillis()}.bin")
            try {
                BootImageParser.extractRange(prepared, boot.kernelOffset, boot.kernelSize, tmp)
                val kinfo = KernelInspector.inspectKernelFile(context, tmp, {}, deleteAfter = true)
                newKernelVersion = kinfo.version
                newKernelComp = kinfo.compression
            } catch (_: Exception) {
            } finally {
                tmp.delete()
            }
        }
        if (newKernelVersion != null) {
            emit("    ${t("Image kernel", "Kernel image")} : $newKernelVersion")
            emit("    ${t("Compression", "Kompresi")} : ${newKernelComp ?: "raw"}")
            val runVer = runningKernel?.removePrefix("Linux version ")?.substringBefore(" ")
            val newVer = newKernelVersion.removePrefix("Linux version ").substringBefore(" ")
            if (!runVer.isNullOrBlank() && newVer.isNotBlank()) {
                if (runVer == newVer) {
                    emit("    [OK] ${t("Same kernel release as running system", "Rilis kernel sama dengan sistem yang berjalan")}")
                } else {
                    emit("    ${t("Kernel differs from running system", "Kernel berbeda dari sistem yang berjalan")} ($runVer -> $newVer)")
                }
            }
        } else {
            emit("    ${t("Kernel version not found in image.", "Versi kernel tidak ditemukan di image.")}")
        }
        emit("")

        // 4. Root & ramdisk
        emit("[4] ${t("Root & ramdisk", "Root & ramdisk")}")
        if (rootMarker != null) {
            if (rootMarker.contains("KernelSU", true) || rootMarker.contains("Magisk", true)) {
                emit("    ${t("Root signature", "Tanda root")} : $rootMarker")
            } else {
                emit("    ${t("Root signature", "Tanda root")} : ${t("none detected", "tidak terdeteksi")}")
            }
        } else {
            emit("    ${t("Root signature", "Tanda root")} : ${t("skipped (not a boot image)", "dilewati (bukan image boot)")}")
        }
        if (boot != null && boot.ramdiskSize > 0) {
            emit("    ${t("Ramdisk size", "Ukuran ramdisk")} : ${humanSize(boot.ramdiskSize)}")
        } else if (boot != null) {
            emit("    ${t("Ramdisk", "Ramdisk")} : ${t("not present in this image", "tidak ada di image ini")}")
        }
        emit("")

        // 5. AVB & verity
        emit("[5] ${t("AVB & verity status", "Status AVB & verity")}")
        val props = VerityInspector.readAll()
        fun prop(key: String) = props[key]?.takeIf { it.isNotBlank() } ?: "-"
        emit("    verifiedbootstate : ${prop("ro.boot.verifiedbootstate")}")
        emit("    veritymode : ${prop("ro.boot.veritymode")}")
        emit("    vbmeta.device_state : ${prop("ro.boot.vbmeta.device_state")}")
        emit("    flash.locked : ${prop("ro.boot.flash.locked")}")
        when {
            footer != null -> emit("    AVB footer : ${t("present", "ada")} (vbmeta ${footer.vbmetaSize} B @ ${footer.vbmetaOffset})")
            AvbPatcher.isVbmeta(prepared) -> emit("    AVB : ${t("vbmeta image (AVB0)", "image vbmeta (AVB0)")}")
            else -> emit("    AVB footer : ${t("none", "tidak ada")}")
        }
        if (boot != null) {
            val state = prop("ro.boot.verifiedbootstate")
            if (state == "green" || state == "orange" || state == "yellow") {
                emit("    ${t("Note", "Catatan")} : ${t("modified boot images usually fail verified boot; vbmeta flags or AVB footer may need patching.", "image boot yang dimodifikasi biasanya gagal verified boot; flag vbmeta atau footer AVB mungkin perlu dipatch.")}")
            }
        }
        emit("")

        // 6. Integrity
        emit("[6] ${t("Data integrity", "Integritas data")}")
        emit("    SHA256 image : ${srcSha ?: t("unavailable", "tidak tersedia")}")
        val readSha = sha256OfBlockPrefix(blockPath, srcSize)
        if (readSha == null) {
            emit("    [WARNING] ${t("Could not read the target partition prefix", "Tidak dapat membaca prefix partisi tujuan")}")
        } else {
            emit("    SHA256 target (${humanSize(srcSize)}) : $readSha")
            if (readSha == srcSha) {
                emit("    [OK] ${t("Target partition already matches this image", "Isi partisi tujuan sudah sama dengan image ini")}")
            } else {
                emit("    ${t("Target partition differs; writing will change its contents.", "Partisi tujuan berbeda; penulisan akan mengubah isinya.")}")
            }
        }
        emit("")

        // 7. Conclusion
        emit("[7] ${t("Conclusion", "Kesimpulan")}")
        val notes = mutableListOf<String>()
        warnings.forEach { raw ->
            notes.add(
                when {
                    raw.startsWith("Image (") -> t(
                        "Image is larger than the partition (oversize override required).",
                        "Ukuran image lebih besar dari partisi (perlu paksa ukuran)."
                    )
                    raw.startsWith("Header mismatch") -> t(
                        "Header check was forced; detected format may not match the target partition.",
                        "Pemeriksaan header dipaksa; format terdeteksi mungkin tidak cocok dengan partisi tujuan."
                    )
                    else -> raw
                }
            )
        }
        if (!sanity.ok) {
            notes.add(t("Header does not match the selected partition.", "Header tidak cocok dengan partisi yang dipilih."))
        }
        if (notes.isEmpty()) {
            emit("    [OK] ${t("Safe to write", "Aman untuk ditulis")}")
        } else {
            emit("    [WARNING] ${t("Review before writing", "Periksa dulu sebelum menulis")}")
            notes.distinct().forEach { emit("    - $it") }
        }
        emit("    ${t("Simulation only: no partition was modified.", "Hanya simulasi: tidak ada partisi yang diubah.")}")
        emit("===== ${t("END OF SIMULATION", "AKHIR SIMULASI")} =====")
    }

    fun prepareSource(
        context: Context,
        srcFile: File,
        partitionBase: String,
        options: FlashOptions,
        log: StringBuilder,
        onLine: (String) -> Unit
    ): Pair<File?, List<String>> {
        val warnings = mutableListOf<String>()
        var work = srcFile
        var isTemp = false

        if (options.allowDecompress) {
            val fmt = CompressionUtils.detect(work)
            if (fmt != null && fmt != "tar") {
                logAppend(log, onLine, "Detected compression: $fmt")
                val res = CompressionUtils.decompressIfNeeded(context, work, onLine)
                if (res.error != null) {
                    logAppend(log, onLine, "ERROR: ${res.error}")
                    return Pair(null, warnings)
                }
                if (res.file != null && res.file != work) {
                    work = res.file
                    isTemp = true
                }
            } else if (fmt == "tar") {
                logAppend(log, onLine, "Detected tar archive")
                val res = CompressionUtils.decompressIfNeeded(context, work, onLine)
                if (res.error != null || res.file == null) {
                    logAppend(log, onLine, "ERROR: ${res.error ?: "tar extract failed"}")
                    return Pair(null, warnings)
                }
                work = res.file; isTemp = true
            }
        }

        if (options.allowSparseExpand && SparseImage.isSparse(work)) {
            logAppend(log, onLine, "Detected sparse image, expanding...")
            val res = SparseImage.expand(context, work) { w, t ->
                // progress not forwarded here
            }
            if (res.file == null) {
                logAppend(log, onLine, "ERROR: ${res.error}")
                return Pair(null, warnings)
            }
            work = res.file; isTemp = true
        }

        val sanity = HeaderSanity.check(work, partitionBase)
        logAppend(log, onLine, "Header check: ${sanity.message}")
        if (!sanity.ok && !options.forceHeaderMismatch) {
            logAppend(log, onLine, "ERROR: Header mismatch blocked. Enable force to override.")
            return Pair(null, warnings)
        }
        if (!sanity.ok && options.forceHeaderMismatch) {
            warnings.add("Header mismatch forced")
        }

        val (_, blockPath) = resolvePartition(partitionBase, options.targetInactiveSlot)
        val (_, blkOut) = ShellHelper.runAsRoot("if [ -b \"$blockPath\" ]; then blockdev --getsize64 \"$blockPath\" 2>/dev/null || echo 0; else echo -1; fi")
        val blockSize = blkOut.trim().toLongOrNull() ?: -1L
        if (blockSize < 0) {
            logAppend(log, onLine, "ERROR: Partition not found: $blockPath")
            return Pair(null, warnings)
        }
        if (work.length() > blockSize) {
            warnings.add("Image (${work.length()}) > partition ($blockSize)")
            if (!options.forceOversize) {
                logAppend(log, onLine, "ERROR: Image larger than partition. Enable forceOversize to override.")
                return Pair(null, warnings)
            }
        }
        return Pair(work, warnings)
    }

    private fun resolvePartition(partitionBase: String, inactive: Boolean): Pair<String, String> {
        val base = partitionBase.trim().removeSuffix("_a").removeSuffix("_b")
        if (inactive) {
            val active = ShellHelper.getSlotSuffix()
            val other = when (active) {
                "_a" -> "_b"
                "_b" -> "_a"
                else -> ""
            }
            if (other.isNotEmpty() && base != "super" && base != "userdata" && base != "metadata") {
                return FlashManager.resolveTargetPartition(base + other)
            }
        }
        return FlashManager.resolveTargetPartition(partitionBase)
    }

    private fun ddBackup(blockPath: String, outPath: String, onLine: (String) -> Unit, onProgress: (Long, Long) -> Unit): Int {
        val (_, sizeOut) = ShellHelper.runAsRoot("blockdev --getsize64 \"$blockPath\" 2>/dev/null || echo 0")
        val total = sizeOut.trim().toLongOrNull() ?: 0L
        val script = """
            mkdir -p "${'$'}(dirname "$outPath")"
            dd if="$blockPath" of="$outPath" bs=1048576 2>&1
            R=${'$'}?
            sync
            echo "BACKUP_EXIT:${'$'}R"
            exit ${'$'}R
        """.trimIndent()
        val (code, _) = ShellHelper.runAsRootStreaming(script) { line ->
            if (line.startsWith("BACKUP_EXIT:")) return@runAsRootStreaming
            onLine(line)
        }
        onProgress(total, total)
        return code
    }

    fun flashImage(
        context: Context,
        srcPath: String,
        partitionBase: String,
        options: FlashOptions,
        onLine: (String) -> Unit,
        onProgress: (Long, Long) -> Unit
    ): EngineResult {
        val started = System.currentTimeMillis()
        val log = StringBuilder()
        fun emit(s: String) = logAppend(log, onLine, s)

        val srcFile = File(srcPath)
        if (!srcFile.exists() || srcFile.length() <= 0L) {
            emit("ERROR: Source missing or 0 bytes")
            return EngineResult(1, log.toString(), null, System.currentTimeMillis() - started, false)
        }

        val (prepared, warnings) = prepareSource(context, srcFile, partitionBase, options, log, onLine)
        if (prepared == null) {
            return EngineResult(4, log.toString(), null, System.currentTimeMillis() - started, false, null, warnings)
        }

        val (_, blockPath) = resolvePartition(partitionBase, options.targetInactiveSlot)
        val srcSize = prepared.length()
        val srcSha = sha256OfFile(prepared.absolutePath)
        emit("Target : $blockPath")
        emit("Source : ${prepared.absolutePath} ($srcSize bytes)")
        if (srcSha != null) emit("SHA256 : $srcSha")

        val (_, blkOut) = ShellHelper.runAsRoot("if [ -b \"$blockPath\" ]; then blockdev --getsize64 \"$blockPath\" 2>/dev/null || echo 0; else echo -1; fi")
        val blockSize = blkOut.trim().toLongOrNull() ?: -1L
        if (blockSize < 0) {
            emit("ERROR: Partition not found: $blockPath")
            return EngineResult(2, log.toString(), srcSha, System.currentTimeMillis() - started, false, null, warnings)
        }
        emit("Partition size: $blockSize bytes")

        if (options.dryRun) {
            emitDryRunReport(
                context = context,
                srcFile = srcFile,
                prepared = prepared,
                partitionBase = partitionBase,
                blockPath = blockPath,
                blockSize = blockSize,
                srcSize = srcSize,
                srcSha = srcSha,
                warnings = warnings,
                emit = { emit(it) }
            )
            return EngineResult(0, log.toString(), srcSha, System.currentTimeMillis() - started, false, HeaderSanity.detect(prepared), warnings)
        }

        if (options.autoBackup) {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val bakDir = "/storage/emulated/0/XFLasher_auto_backups"
            val bak = "$bakDir/${partitionBase}_${stamp}.img"
            emit("Auto-backup -> $bak")
            val bc = ddBackup(blockPath, bak, { emit(it) }, { _, _ -> })
            if (bc != 0) emit("WARNING: Auto-backup failed ($bc)") else emit("Auto-backup OK")
        }

        emit("Writing...")
        var exit = 1
        var nativeUsed = false

        if (NativeBinary.isAvailable(context)) {
            nativeUsed = true
            val rc = try {
                NativeBinary.flash(prepared.absolutePath, blockPath, { line -> emit(line) }, { w, t -> onProgress(w, t) })
            } catch (t: Throwable) {
                emit("Native error: ${t.message}"); -1
            }
            if (rc == 0) { emit("Native write complete"); exit = 0 }
            else emit("Native failed ($rc), fallback to shell")
        }

        if (exit != 0) {
            nativeUsed = false
            val bs = 4096
            val chunkBlocks = 1024
            val totalBlocks = ((srcSize + bs - 1) / bs).toInt()
            val script = """
                SRC="$prepared"
                DST="$blockPath"
                BS=$bs
                CHUNK=$chunkBlocks
                TOTAL=$totalBlocks
                i=0
                while [ ${'$'}i -lt ${'$'}TOTAL ]; do
                  dd if="${'$'}SRC" of="${'$'}DST" bs=${'$'}BS skip=${'$'}i seek=${'$'}i count=${'$'}CHUNK conv=notrunc 2>/dev/null
                  R=${'$'}?
                  if [ ${'$'}R -ne 0 ]; then echo "ERROR: dd failed at block ${'$'}i (code ${'$'}R)"; exit ${'$'}R; fi
                  i=${'$'}((i + CHUNK))
                  [ ${'$'}i -gt ${'$'}TOTAL ] && i=${'$'}TOTAL
                  echo "PROGRESS:${'$'}((i * BS)):${'$'}((TOTAL * BS))"
                done
                sync
                echo "DONE"
                exit 0
            """.trimIndent()
            val (shellExit, _) = ShellHelper.runAsRootStreaming(script) { line ->
                if (line.startsWith("PROGRESS:")) {
                    val p = line.split(":")
                    val w = p.getOrNull(1)?.toLongOrNull() ?: 0L
                    val t = p.getOrNull(2)?.toLongOrNull() ?: srcSize
                    onProgress(w, t)
                } else emit(line)
            }
            exit = shellExit
        }

        if (exit == 0) {
            onProgress(srcSize, srcSize)
            emit("Write finished")
            if (options.verifyAfter && srcSha != null) {
                emit("Verifying partition data...")
                val readSha = sha256OfBlockPrefix(blockPath, srcSize)
                if (readSha == null) emit("WARNING: Could not read back partition")
                else if (readSha == srcSha) emit("VERIFY OK: SHA256 matches")
                else { emit("VERIFY FAILED: read=$readSha"); exit = 3 }
            }
        }

        return EngineResult(exit, log.toString(), srcSha, System.currentTimeMillis() - started, nativeUsed, HeaderSanity.detect(prepared), warnings)
    }

    fun flashAnyKernel(context: Context, zipPath: String, onLine: (String) -> Unit): EngineResult {
        val started = System.currentTimeMillis()
        val log = StringBuilder()
        fun emit(s: String) = logAppend(log, onLine, s)
        val sha = sha256OfFile(zipPath)
        val workDir = "/data/local/tmp/xflasher_work"
        val cmd = """
            export PATH=/data/adb/ksu/bin:/data/adb/magisk:${'$'}PATH
            rm -rf "$workDir"
            mkdir -p "$workDir"
            cd "$workDir"
            if [ ! -f "$zipPath" ]; then echo "ERROR: ZIP not found"; exit 1; fi
            if command -v unzip >/dev/null 2>&1; then
              unzip -o "$zipPath" -d "$workDir" > /dev/null 2>&1
            elif [ -x /data/adb/magisk/busybox ]; then
              /data/adb/magisk/busybox unzip -o "$zipPath" -d "$workDir" > /dev/null 2>&1
            else
              echo "ERROR: unzip/busybox not found"; exit 3
            fi
            if [ ! -f "$workDir/META-INF/com/google/android/update-binary" ]; then
              echo "ERROR: Not a valid AnyKernel ZIP"; exit 4
            fi
            mkdir -p /tmp 2>/dev/null || true
            sh "$workDir/META-INF/com/google/android/update-binary" 3 1 "$zipPath" 2>&1
            R=${'$'}?
            sync
            rm -rf "$workDir"
            echo "Exit code: ${'$'}R"
            exit ${'$'}R
        """.trimIndent()
        val (code, _) = ShellHelper.runAsRootStreaming(cmd) { emit(it) }
        return EngineResult(code, log.toString(), sha, System.currentTimeMillis() - started, false)
    }
}