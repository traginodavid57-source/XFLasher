package com.xflasher.app.core

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class SparseResult(val file: File?, val error: String?)

object SparseImage {
    private val MAGIC = 0xED26FF3A.toInt()

    fun isSparse(file: File): Boolean {
        return try {
            FileInputStream(file).use { ins ->
                val b = ByteArray(4)
                if (ins.read(b) != 4) return false
                le32(b, 0) == MAGIC
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun le32(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
                ((b[off + 1].toInt() and 0xFF) shl 8) or
                ((b[off + 2].toInt() and 0xFF) shl 16) or
                ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun le16(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)

    private fun readFully(ins: BufferedInputStream, buf: ByteArray, off: Int, len: Int): Boolean {
        var got = 0
        while (got < len) {
            val r = ins.read(buf, off + got, len - got)
            if (r <= 0) return false
            got += r
        }
        return true
    }

    fun expand(
        context: android.content.Context,
        src: File,
        onProgress: (Long, Long) -> Unit
    ): SparseResult {
        return try {
            val outFile = File(context.cacheDir, "expanded_${src.nameWithoutExtension}.raw")
            val hdr = ByteArray(28)
            BufferedInputStream(FileInputStream(src)).use { ins ->
                if (!readFully(ins, hdr, 0, 28)) return SparseResult(null, "Sparse header too short")
                if (le32(hdr, 0) != MAGIC) return SparseResult(null, "Not sparse image")
                val blkSz = le32(hdr, 12).toLong() and 0xFFFFFFFFL
                val totalBlks = le32(hdr, 16).toLong() and 0xFFFFFFFFL
                val totalChunks = le32(hdr, 20).toLong() and 0xFFFFFFFFL
                if (blkSz <= 0L || totalBlks <= 0L || totalChunks <= 0L) {
                    return SparseResult(null, "Invalid sparse header (empty image)")
                }
                val totalBytes = blkSz * totalBlks
                var written = 0L
                BufferedOutputStream(FileOutputStream(outFile)).use { out ->
                    val chunkHdr = ByteArray(12)
                    var chunkIndex = 0L
                    while (chunkIndex < totalChunks) {
                        if (!readFully(ins, chunkHdr, 0, 12)) return SparseResult(null, "Truncated chunk header")
                        val type = le16(chunkHdr, 0)
                        val chunkSz = le32(chunkHdr, 4).toLong() and 0xFFFFFFFFL
                        val totalSz = le32(chunkHdr, 8).toLong() and 0xFFFFFFFFL
                        val dataBytes = chunkSz * blkSz
                        when (type) {
                            0xCAC1 -> {
                                val buf = ByteArray(64 * 1024)
                                var remain = dataBytes
                                while (remain > 0) {
                                    val toRead = minOf(remain, buf.size.toLong()).toInt()
                                    if (!readFully(ins, buf, 0, toRead)) return SparseResult(null, "Truncated raw chunk")
                                    out.write(buf, 0, toRead)
                                    written += toRead
                                    remain -= toRead
                                    onProgress(written, totalBytes)
                                }
                            }
                            0xCAC2 -> {
                                val pat = ByteArray(4)
                                if (!readFully(ins, pat, 0, 4)) return SparseResult(null, "Truncated fill chunk")
                                val buf = ByteArray(64 * 1024)
                                for (i in buf.indices) buf[i] = pat[i % 4]
                                var remain = dataBytes
                                while (remain > 0) {
                                    val toWrite = minOf(remain, buf.size.toLong()).toInt()
                                    out.write(buf, 0, toWrite)
                                    written += toWrite
                                    remain -= toWrite
                                    onProgress(written, totalBytes)
                                }
                                val extra = totalSz - 12 - 4
                                if (extra > 0) skipFully(ins, extra)
                            }
                            0xCAC3 -> {
                                val zero = ByteArray(64 * 1024)
                                var remain = dataBytes
                                while (remain > 0) {
                                    val toWrite = minOf(remain, zero.size.toLong()).toInt()
                                    out.write(zero, 0, toWrite)
                                    written += toWrite
                                    remain -= toWrite
                                    onProgress(written, totalBytes)
                                }
                            }
                            0xCAC4 -> {
                                val extra = totalSz - 12
                                if (extra > 0) skipFully(ins, extra)
                            }
                            else -> return SparseResult(null, "Unknown sparse chunk type $type")
                        }
                        chunkIndex++
                    }
                    if (written > totalBytes) return SparseResult(null, "Sparse chunks exceed declared image size")
                    if (written < totalBytes) {
                        val zero = ByteArray(64 * 1024)
                        var remain = totalBytes - written
                        while (remain > 0) {
                            val toWrite = minOf(remain, zero.size.toLong()).toInt()
                            out.write(zero, 0, toWrite)
                            written += toWrite
                            remain -= toWrite
                        }
                        onProgress(written, totalBytes)
                    }
                    out.flush()
                }
            }
            SparseResult(outFile, null)
        } catch (e: Exception) {
            SparseResult(null, "Sparse expand failed: ${e.message}")
        }
    }

    private fun skipFully(ins: BufferedInputStream, len: Long) {
        var remain = len
        val buf = ByteArray(8192)
        while (remain > 0) {
            val r = ins.read(buf, 0, minOf(remain, buf.size.toLong()).toInt())
            if (r <= 0) break
            remain -= r
        }
    }
}