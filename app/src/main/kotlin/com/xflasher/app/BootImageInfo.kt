package com.xflasher.app

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Only invoked during an explicit device refresh, never during composition. */
internal data class BootImageInfo(val sha1: String?, val format: String?) {
    companion object {
        fun read(directory: String, name: String): BootImageInfo {
            require(name in setOf("boot_a", "boot_b", "init_boot_a", "init_boot_b"))
            val path = "$directory/$name"
            fun bytesAt(offset: Long): ByteArray? {
                val (code, output) = ShellHelper.runAsRoot("od -v -An -tx1 -j $offset -N 64 '$path'")
                if (code != 0) return null
                val bytes = output.trim().split(Regex("\\s+"))
                if (bytes.size != 64 || bytes.any { it.length != 2 || it.toIntOrNull(16) == null }) return null
                return ByteArray(64) { bytes[it].toInt(16).toByte() }
            }

            val format = bytesAt(0)?.let { header ->
                payloadOffset(header)?.let { offset -> bytesAt(offset)?.let(::compression) }
            }
            val sha1 = if (name.startsWith("boot_")) {
                val (code, output) = ShellHelper.runAsRoot("sha1sum '$path'")
                output.substringBefore(' ').takeIf { code == 0 && it.matches(Regex("[0-9a-fA-F]{40}")) }
            } else null
            return BootImageInfo(sha1, format)
        }

        // AOSP boot headers v0–v2 store page_size at 36. v3/v4 use 4096-byte pages.
        internal fun payloadOffset(header: ByteArray): Long? {
            if (header.size < 44 || String(header, 0, 8, Charsets.US_ASCII) != "ANDROID!") return null
            val data = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            val version = data.getInt(40)
            if (version !in 0..4) return null
            val page = if (version >= 3) 4096 else data.getInt(36)
            if (page !in 2048..65536 || page.countOneBits() != 1) return null
            val kernel = data.getInt(8)
            val ramdisk = data.getInt(if (version >= 3) 12 else 16)
            if (kernel < 0 || ramdisk < 0 || (kernel == 0 && ramdisk == 0)) return null
            // init_boot normally has no kernel, so its first page contains the ramdisk.
            return page.toLong()
        }

        internal fun compression(bytes: ByteArray): String? {
            val magic = bytes.take(6).joinToString("") { "%02x".format(it.toInt() and 255) }
            return when {
                magic.startsWith("02214c18") -> "lz4_legacy"
                magic.startsWith("04224d18") -> "lz4"
                magic.startsWith("1f8b") -> "gzip"
                magic.startsWith("fd377a585a00") -> "xz"
                magic.startsWith("28b52ffd") -> "zstd"
                magic.startsWith("425a68") -> "bzip2"
                magic.startsWith("303730373031") -> "cpio"
                bytes.size >= 60 && String(bytes, 56, 4, Charsets.US_ASCII) == "ARMd" -> "Image (ARM64)"
                else -> null
            }
        }
    }
}
