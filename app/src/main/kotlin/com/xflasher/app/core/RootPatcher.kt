package com.xflasher.app.core

import android.content.Context
import com.xflasher.app.ShellHelper
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class RootPatchResult(
    val success: Boolean,
    val outFile: File?,
    val log: String,
    val rootInjected: Boolean,
    val fstabPatched: Boolean
)

object RootPatcher {

    private fun rootMarker(data: ByteArray): String? {
        val s = String(data, Charsets.ISO_8859_1)
        return when {
            s.contains("KernelSU", ignoreCase = true) -> "KernelSU"
            s.contains("Magisk", ignoreCase = true) -> "Magisk"
            else -> null
        }
    }

    fun detectRootInImage(file: File): String {
        return try {
            val info = BootImageParser.parse(file)
            if (info != null && info.ramdiskSize in 1L..(128L * 1024 * 1024)) {
                val ramdisk = BootImageParser.readRange(file, info.ramdiskOffset, info.ramdiskSize)
                rootMarker(ramdisk)?.let { return it }
                if (ramdisk.size >= 2 && (ramdisk[0].toInt() and 0xFF) == 0x1F && (ramdisk[1].toInt() and 0xFF) == 0x8B) {
                    CompressionUtils.gunzipBytes(ramdisk)?.let { raw ->
                        rootMarker(raw)?.let { return it }
                    }
                }
            }
            val limit = minOf(file.length(), 32L * 1024 * 1024).toInt()
            val data = ByteArray(limit)
            FileInputStream(file).use { it.read(data) }
            rootMarker(data) ?: "None/Unknown"
        } catch (_: Exception) { "Unknown" }
    }

    private fun prepareRaw(context: Context, src: File, log: StringBuilder, emit: (String) -> Unit): File? {
        var work = src
        if (CompressionUtils.detect(work) != null) {
            val r = CompressionUtils.decompressIfNeeded(context, work, emit)
            if (r.file == null) { emit("ERROR: ${r.error}"); return null }
            work = r.file
        }
        if (SparseImage.isSparse(work)) {
            val r = SparseImage.expand(context, work) { _, _ -> }
            if (r.file == null) { emit("ERROR: ${r.error}"); return null }
            work = r.file
        }
        return work
    }

    private fun patchFstabKotlin(context: Context, bootFile: File, mode: FstabMode, emit: (String) -> Unit): File? {
        val info = BootImageParser.parse(bootFile) ?: run { emit("Boot parse failed"); return null }
        if (info.ramdiskSize <= 0) { emit("No ramdisk in image"); return null }
        val ramdisk = BootImageParser.readRange(bootFile, info.ramdiskOffset, info.ramdiskSize)
        val isGzip = ramdisk.size >= 2 && (ramdisk[0].toInt() and 0xFF) == 0x1F && (ramdisk[1].toInt() and 0xFF) == 0x8B
        val cpioBytes = if (isGzip) CompressionUtils.gunzipBytes(ramdisk) ?: run { emit("Gunzip ramdisk failed"); return null } else ramdisk
        val newCpio = CpioArchive.modifyFstab(cpioBytes, mode)
        if (newCpio == null) { emit("CPIO parse failed (maybe lz4 ramdisk)"); return null }
        if (newCpio.contentEquals(cpioBytes)) { emit("Fstab unchanged"); return bootFile }
        val newRamdisk = if (isGzip) CompressionUtils.gzipBytes(newCpio) else newCpio
        val out = BootImageParser.repackWithRamdisk(bootFile, info, newRamdisk, emit) ?: return null
        return out
    }

    private fun patchFstabWithMagiskboot(context: Context, bootFile: File, mode: FstabMode, emit: (String) -> Unit): File? {
        val mb = BinaryProvider.find("magiskboot") ?: return null
        val dir = File(context.cacheDir, "mb_${System.currentTimeMillis()}").apply { mkdirs() }
        val cmdUnpack = "cd \"${dir.absolutePath}\" && \"$mb\" unpack \"$bootFile\" 2>&1"
        val (uc, uout) = ShellHelper.runAsRoot(cmdUnpack)
        emit("magiskboot unpack (code=$uc): ${uout.trim().take(300)}")
        if (uc != 0) return null
        val ram = File(dir, "ramdisk.cpio")
        if (!ram.exists()) { emit("ramdisk.cpio not found"); return null }
        val old = ram.readBytes()
        val newCpio = CpioArchive.modifyFstab(old, mode)
        if (newCpio == null) { emit("CPIO parse failed"); return null }
        if (newCpio.contentEquals(old)) { emit("Fstab unchanged"); return bootFile }
        ram.writeBytes(newCpio)
        val out = File(context.cacheDir, "mb_repacked_${System.currentTimeMillis()}.img")
        val cmdRepack = "cd \"${dir.absolutePath}\" && \"$mb\" repack \"$bootFile\" \"$out\" 2>&1"
        val (rc, rout) = ShellHelper.runAsRoot(cmdRepack)
        emit("magiskboot repack (code=$rc): ${rout.trim().take(300)}")
        val produced = if (out.exists() && out.length() > 0) out else File(dir, "new-boot.img")
        if (produced.exists() && produced.length() > 0) {
            val finalOut = File(context.cacheDir, "fstab_patched_${System.currentTimeMillis()}.img")
            produced.copyTo(finalOut, overwrite = true)
            return finalOut
        }
        return null
    }

    fun patchBoot(
        context: Context,
        srcBoot: File,
        fstabMode: FstabMode,
        injectRoot: Boolean,
        onLine: (String) -> Unit
    ): RootPatchResult {
        val log = StringBuilder()
        fun emit(s: String) { log.append(s).append("\n"); onLine(s) }
        val raw = prepareRaw(context, srcBoot, log, { emit(it) }) ?: return RootPatchResult(false, null, log.toString(), false, false)
        var work = raw
        var fstabPatched = false
        var rootInjected = false

        if (fstabMode != FstabMode.PRESERVE) {
            emit("Applying fstab mode: $fstabMode")
            var out: File? = null
            if (BinaryProvider.find("magiskboot") != null) out = patchFstabWithMagiskboot(context, work, fstabMode, { emit(it) })
            if (out == null) out = patchFstabKotlin(context, work, fstabMode, { emit(it) })
            if (out == null) {
                emit("ERROR: Fstab patch failed (need magiskboot or gzip/raw cpio ramdisk)")
                return RootPatchResult(false, null, log.toString(), false, false)
            }
            work = out; fstabPatched = true
        }

        if (injectRoot) {
            val ksud = BinaryProvider.find("ksud")
            if (ksud == null) {
                emit("ERROR: ksud not found. KernelSU injection requires the ksud binary from a KernelSU installation.")
            } else {
                val outDir = File(context.cacheDir, "ksu_out_${System.currentTimeMillis()}").apply { mkdirs() }
                val fileOut = File(outDir, "ksu_patched.img")
                val cmds = listOf(
                    "\"$ksud\" boot-patch -b \"$work\" -o \"$fileOut\" 2>&1",
                    "\"$ksud\" boot-patch -b \"$work\" --out \"$fileOut\" 2>&1",
                    "\"$ksud\" boot-patch -b \"$work\" -o \"$outDir\" 2>&1",
                    "\"$ksud\" boot-patch --boot \"$work\" --out \"$outDir\" 2>&1"
                )
                for (c in cmds) {
                    val (code, cout) = ShellHelper.runAsRoot(c)
                    emit("ksud cmd (code=$code): ${cout.trim().take(400)}")
                    val produced = outDir.listFiles()
                        ?.filter { it.isFile && it.length() > 0 && it.name.endsWith(".img") }
                        ?.maxByOrNull { it.lastModified() }
                        ?: fileOut.takeIf { it.exists() && it.length() > 0 }
                    if (produced != null) {
                        val patched = File(context.cacheDir, "ksu_patched_final_${System.currentTimeMillis()}.img")
                        produced.copyTo(patched, overwrite = true)
                        work = patched
                        rootInjected = true
                        break
                    }
                }
                if (!rootInjected) emit("ERROR: ksud boot-patch failed; KernelSU was not injected.")
            }
        }

        val fstabOk = fstabMode == FstabMode.PRESERVE || fstabPatched
        val rootOk = !injectRoot || rootInjected
        val ok = fstabOk && rootOk
        if (!ok) {
            emit("ERROR: Patch incomplete (fstabOk=$fstabOk rootInjected=$rootInjected)")
            return RootPatchResult(false, null, log.toString(), rootInjected, fstabPatched)
        }
        val finalOut = File(context.cacheDir, "boot_patched_${System.currentTimeMillis()}.img")
        work.copyTo(finalOut, overwrite = true)
        emit("Output: ${finalOut.absolutePath}")
        return RootPatchResult(true, finalOut, log.toString(), rootInjected, fstabPatched)
    }
}