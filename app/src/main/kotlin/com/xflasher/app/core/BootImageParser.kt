package com.xflasher.app.core

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile

data class BootInfo(
    val magic: String,
    val isVendorBoot: Boolean,
    val headerVersion: Int,
    val headerSize: Int,
    val kernelSize: Long,
    val ramdiskSize: Long,
    val secondSize: Long,
    val recoveryDtboSize: Long,
    val dtbSize: Long,
    val pageSize: Int,
    val osVersion: Int,
    val name: String,
    val cmdline: String,
    val kernelOffset: Long,
    val ramdiskOffset: Long,
    val secondOffset: Long,
    val recoveryDtboOffset: Long,
    val dtbOffset: Long,
    val vendorRamdiskSize: Long
)

object BootImageParser {

    private fun u32(b: ByteArray, off: Int): Long =
        (b[off].toLong() and 0xFF) or ((b[off+1].toLong() and 0xFF) shl 8) or
                ((b[off+2].toLong() and 0xFF) shl 16) or ((b[off+3].toLong() and 0xFF) shl 24)

    private fun u64(b: ByteArray, off: Int): Long =
        u32(b, off) or (u32(b, off + 4) shl 32)

    private fun align(v: Long, a: Int): Long {
        if (a <= 0) return v
        val rem = v % a
        return if (rem == 0L) v else v + (a - rem)
    }

    private fun readHead(f: File): ByteArray {
        val len = minOf(f.length(), 8192L).toInt().coerceAtLeast(128)
        val b = ByteArray(len)
        RandomAccessFile(f, "r").use { it.readFully(b) }
        return b
    }

    private fun cstr(b: ByteArray, off: Int, max: Int): String {
        val end = minOf(off + max, b.size)
        var i = off
        val sb = StringBuilder()
        while (i < end) {
            val c = b[i].toInt() and 0xFF
            if (c == 0) break
            if (c in 32..126) sb.append(c.toChar())
            i++
        }
        return sb.toString().trim()
    }

    fun parse(file: File): BootInfo? {
        val h = readHead(file)
        if (h.size < 44) return null
        val magic = String(h, 0, minOf(8, h.size), Charsets.ISO_8859_1)
        if (magic == "ANDROID!") {
            val ver = u32(h, 40).toInt()
            if (ver <= 2) {
                val page = u32(h, 36).toInt().let { if (it <= 0) 2048 else it }
                val kernelSize = u32(h, 8)
                val ramdiskSize = u32(h, 16)
                val secondSize = u32(h, 24)
                val osVersion = u32(h, 44).toInt()
                val name = cstr(h, 48, 16)
                val cmdline = cstr(h, 64, 512)
                val recoveryDtboSize = if (ver >= 1 && h.size >= 1636) u32(h, 1632) else 0L
                val dtbSize = if (ver >= 2 && h.size >= 1652) u32(h, 1648) else 0L
                val headerSize = if (ver >= 1 && h.size >= 1648) u32(h, 1644).toInt().let { if (it <= 0) (if (ver == 1) 1648 else 1660) else it } else 1632
                val kernelOff = page.toLong()
                val ramdiskOff = align(kernelOff + kernelSize, page)
                val secondOff = align(ramdiskOff + ramdiskSize, page)
                val recoveryOff = if (recoveryDtboSize > 0) align(secondOff + secondSize, page) else 0L
                val dtbOff = if (dtbSize > 0) align((if (recoveryOff > 0) recoveryOff + recoveryDtboSize else secondOff + secondSize), page) else 0L
                return BootInfo(magic, false, ver, headerSize, kernelSize, ramdiskSize, secondSize, recoveryDtboSize, dtbSize, page, osVersion, name, cmdline, kernelOff, ramdiskOff, secondOff, recoveryOff, dtbOff, 0)
            } else {
                val page = 4096
                val headerSize = u32(h, 20).toInt().let { if (it <= 0) 1584 else it }
                val kernelSize = u32(h, 8)
                val ramdiskSize = u32(h, 12)
                val osVersion = u32(h, 16).toInt()
                val cmdline = cstr(h, 44, 1536)
                val kernelOff = align(headerSize.toLong(), page)
                val ramdiskOff = align(kernelOff + kernelSize, page)
                return BootInfo(magic, false, ver, headerSize, kernelSize, ramdiskSize, 0, 0, 0, page, osVersion, "", cmdline, kernelOff, ramdiskOff, 0, 0, 0, 0)
            }
        }
        if (magic == "VNDRBOOT") {
            val ver = u32(h, 8).toInt()
            val page = u32(h, 12).toInt().let { if (it <= 0) 4096 else it }
            val vendorRamdiskSize = u32(h, 24)
            val cmdline = cstr(h, 28, 2048)
            val headerSize = u32(h, 2096).toInt().let { if (it <= 0) 2128 else it }
            val dtbSize = u32(h, 2100)
            val rdOff = align(headerSize.toLong(), page)
            val dtbOff = align(rdOff + vendorRamdiskSize, page)
            return BootInfo(magic, true, ver, headerSize, 0, 0, 0, 0, dtbSize, page, 0, "", cmdline, 0, rdOff, 0, 0, dtbOff, vendorRamdiskSize)
        }
        return null
    }

    fun extractRange(file: File, offset: Long, size: Long, out: File) {
        RandomAccessFile(file, "r").use { raf ->
            raf.seek(offset)
            BufferedOutputStream(FileOutputStream(out)).use { os ->
                val buf = ByteArray(256 * 1024)
                var remain = size
                while (remain > 0) {
                    val toRead = minOf(remain, buf.size.toLong()).toInt()
                    val n = raf.read(buf, 0, toRead)
                    if (n <= 0) break
                    os.write(buf, 0, n)
                    remain -= n
                }
            }
        }
    }

    fun readRange(file: File, offset: Long, size: Long): ByteArray {
        val out = ByteArray(size.toInt())
        RandomAccessFile(file, "r").use { raf ->
            raf.seek(offset)
            raf.readFully(out)
        }
        return out
    }

    private fun writeLE32(b: ByteArray, off: Int, v: Long) {
        b[off] = (v and 0xFF).toByte()
        b[off+1] = ((v shr 8) and 0xFF).toByte()
        b[off+2] = ((v shr 16) and 0xFF).toByte()
        b[off+3] = ((v shr 24) and 0xFF).toByte()
    }

    private fun writeLE64(b: ByteArray, off: Int, v: Long) {
        writeLE32(b, off, v and 0xFFFFFFFFL)
        writeLE32(b, off+4, (v ushr 32) and 0xFFFFFFFFL)
    }

    private fun copyRange(src: File, srcOff: Long, len: Long, out: BufferedOutputStream) {
        if (len <= 0) return
        RandomAccessFile(src, "r").use { raf ->
            raf.seek(srcOff)
            val buf = ByteArray(256 * 1024)
            var remain = len
            while (remain > 0) {
                val toRead = minOf(remain, buf.size.toLong()).toInt()
                val n = raf.read(buf, 0, toRead)
                if (n <= 0) break
                out.write(buf, 0, n)
                remain -= n
            }
        }
    }

    private fun padTo(out: BufferedOutputStream, current: Long, align: Int) {
        val target = align(current, align)
        var pad = target - current
        val zeros = ByteArray(4096)
        while (pad > 0) {
            val n = minOf(pad, zeros.size.toLong()).toInt()
            out.write(zeros, 0, n)
            pad -= n
        }
    }

    fun repackWithRamdisk(src: File, info: BootInfo, newRamdisk: ByteArray, onLine: (String) -> Unit): File? {
        if (info.isVendorBoot) { onLine("Vendor boot repack not supported"); return null }
        return try {
            val outFile = File(src.parentFile ?: File("/data/local/tmp"), "repacked_${src.name}")
            BufferedOutputStream(FileOutputStream(outFile)).use { out ->
                var written = 0L
                if (info.headerVersion <= 2) {
                    val page = info.pageSize
                    val header = ByteArray(page)
                    RandomAccessFile(src, "r").use { it.readFully(header) }
                    writeLE32(header, 16, newRamdisk.size.toLong())
                    val kernelOff = page.toLong()
                    val ramdiskOff = align(kernelOff + info.kernelSize, page)
                    val secondOff = align(ramdiskOff + newRamdisk.size, page)
                    val recoveryOff = if (info.recoveryDtboSize > 0) align(secondOff + info.secondSize, page) else 0L
                    val dtbOff = if (info.dtbSize > 0) align((if (recoveryOff > 0) recoveryOff + info.recoveryDtboSize else secondOff + info.secondSize), page) else 0L
                    if (info.headerVersion >= 1 && info.recoveryDtboSize > 0) writeLE64(header, 1636, recoveryOff)
                    out.write(header); written += page
                    copyRange(src, info.kernelOffset, info.kernelSize, out); written += info.kernelSize
                    padTo(out, written, page); written = align(written, page)
                    out.write(newRamdisk); written += newRamdisk.size
                    padTo(out, written, page); written = align(written, page)
                    if (info.secondSize > 0) { copyRange(src, info.secondOffset, info.secondSize, out); written += info.secondSize; padTo(out, written, page); written = align(written, page) }
                    if (info.recoveryDtboSize > 0) { copyRange(src, info.recoveryDtboOffset, info.recoveryDtboSize, out); written += info.recoveryDtboSize; padTo(out, written, page); written = align(written, page) }
                    if (info.dtbSize > 0) { copyRange(src, info.dtbOffset, info.dtbSize, out); written += info.dtbSize; padTo(out, written, page); written = align(written, page) }
                } else {
                    val page = 4096
                    val headerSize = info.headerSize
                    val header = ByteArray(headerSize)
                    RandomAccessFile(src, "r").use { it.readFully(header) }
                    writeLE32(header, 12, newRamdisk.size.toLong())
                    if (info.headerVersion >= 4 && headerSize >= 1584) {
                        writeLE32(header, 1580, 0L)
                    }
                    out.write(header); written += headerSize
                    padTo(out, written, page); written = align(written, page)
                    copyRange(src, info.kernelOffset, info.kernelSize, out); written += info.kernelSize
                    padTo(out, written, page); written = align(written, page)
                    out.write(newRamdisk); written += newRamdisk.size
                    padTo(out, written, page); written = align(written, page)
                }
            }
            onLine("Repacked boot -> ${outFile.absolutePath}")
            outFile
        } catch (e: Exception) {
            onLine("Repack failed: ${e.message}")
            null
        }
    }
}