package com.xflasher.app.core

import java.io.File
import java.io.RandomAccessFile

data class SanityResult(
    val ok: Boolean,
    val detected: String,
    val compatible: List<String>,
    val message: String
)

object HeaderSanity {

    private fun readHead(f: File, len: Int = 4096): ByteArray {
        val out = ByteArray(len)
        RandomAccessFile(f, "r").use { raf ->
            val n = raf.read(out)
            if (n < len) return out.copyOf(n.coerceAtLeast(0))
        }
        return out
    }

    fun detect(f: File): String {
        val h = readHead(f, 4096)
        if (h.isEmpty()) return "empty"
        fun b(i: Int): Int = if (i in h.indices) h[i].toInt() and 0xFF else -1
        if (b(0) == 0x3A && b(1) == 0xFF && b(2) == 0x26 && b(3) == 0xED) return "sparse"
        if (b(0) == 0x1F && b(1) == 0x8B) return "gzip"
        if (b(0) == 0x04 && b(1) == 0x22 && b(2) == 0x4D && b(3) == 0x18) return "lz4"
        if (b(0) == 0x28 && b(1) == 0xB5 && b(2) == 0x2F && b(3) == 0xFD) return "zstd"
        if (b(0) == 0xFD && b(1) == 0x37 && b(2) == 0x7A && b(3) == 0x58 && b(4) == 0x5A && b(5) == 0x00) return "xz"
        if (b(0) == 0x42 && b(1) == 0x5A && b(2) == 0x68) return "bzip2"
        val magic = String(h, 0, minOf(8, h.size), Charsets.ISO_8859_1)
        if (magic.startsWith("ANDROID!")) return "boot"
        if (magic.startsWith("VNDRBOOT")) return "vendor_boot"
        if (magic.startsWith("AVB0")) return "vbmeta"
        if (b(0) == 0xD7 && b(1) == 0xB7 && b(2) == 0xAB && b(3) == 0x1E) return "dtbo"
        if (b(0) == 0x7F && b(1) == 0x45 && b(2) == 0x4C && b(3) == 0x46) return "elf_raw"
        if (b(1080) == 0x53 && b(1081) == 0xEF) return "ext4"
        if (b(1024) == 0x10 && b(1025) == 0x20 && b(1026) == 0xF5 && b(1027) == 0xF2) return "f2fs"
        if (b(1024) == 0xE2 && b(1025) == 0xE1 && b(1026) == 0xF5 && b(1027) == 0xE0) return "erofs"
        if (h.size > 262 && String(h, 257, 5, Charsets.ISO_8859_1) == "ustar") return "tar"
        return "raw"
    }

    fun check(f: File, targetPartition: String): SanityResult {
        val detected = detect(f)
        val base = targetPartition.trim().lowercase().removeSuffix("_a").removeSuffix("_b")
        val compatible = when (detected) {
            "boot" -> listOf("boot", "init_boot", "vendor_boot", "recovery")
            "vendor_boot" -> listOf("vendor_boot")
            "vbmeta" -> listOf("vbmeta")
            "dtbo" -> listOf("dtbo")
            "ext4", "f2fs", "erofs" -> listOf("system", "vendor", "product", "system_ext", "odm", "userdata", "cache")
            "elf_raw" -> listOf("modem", "lk", "abl", "xbl", "xbl_config", "dtbo", "boot", "vendor_boot", "init_boot")
            "sparse", "gzip", "lz4", "zstd", "xz", "bzip2", "tar" -> listOf("sparse_or_compressed")
            else -> emptyList()
        }
        val ok = if (compatible.contains("sparse_or_compressed")) true else compatible.contains(base)
        val msg = if (ok) "Header matches ($detected -> $base)" else "Header mismatch: detected $detected, target $base"
        return SanityResult(ok, detected, compatible, msg)
    }
}