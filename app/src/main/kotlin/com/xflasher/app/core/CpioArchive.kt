package com.xflasher.app.core

import java.io.ByteArrayOutputStream

enum class FstabMode { PRESERVE, KEEP_DECRYPTED, DISABLE_VERITY, KEEP_DECRYPTED_AND_DISABLE_VERITY }

data class CpioEntry(
    val ino: Long,
    val mode: Long,
    val uid: Long,
    val gid: Long,
    val nlink: Long,
    val mtime: Long,
    val devmajor: Long,
    val devminor: Long,
    val rdevmajor: Long,
    val rdevminor: Long,
    val check: Long,
    val name: String,
    val data: ByteArray
)

object CpioArchive {

    private fun hex8(v: Long): String = v.toString(16).padStart(8, '0').takeLast(8)
    private fun align4(x: Int): Int = (x + 3) and 3.inv()

    fun parse(data: ByteArray): List<CpioEntry>? {
        val entries = mutableListOf<CpioEntry>()
        var pos = 0
        while (pos + 110 <= data.size) {
            val magic = String(data, pos, 6, Charsets.ISO_8859_1)
            if (magic != "070701" && magic != "070702") {
                if (entries.isEmpty()) return null
                break
            }
            val fields = LongArray(13)
            var p = pos + 6
            for (i in 0 until 13) {
                if (p + 8 > data.size) return null
                fields[i] = String(data, p, 8, Charsets.ISO_8859_1).toLongOrNull(16) ?: 0L
                p += 8
            }
            val ino = fields[0]; val mode = fields[1]; val uid = fields[2]; val gid = fields[3]
            val nlink = fields[4]; val mtime = fields[5]; val filesize = fields[6]
            val devmajor = fields[7]; val devminor = fields[8]; val rdevmajor = fields[9]; val rdevminor = fields[10]
            val namesize = fields[11].toInt(); val check = fields[12]
            if (namesize <= 0 || p + namesize > data.size) return null
            val name = String(data, p, namesize - 1, Charsets.UTF_8)
            p = align4(p + namesize)
            val dataLen = filesize.toInt()
            if (p + dataLen > data.size) return null
            val entryData = data.copyOfRange(p, p + dataLen)
            pos = align4(p + dataLen)
            if (name == "TRAILER!!!") break
            entries.add(CpioEntry(ino, mode, uid, gid, nlink, mtime, devmajor, devminor, rdevmajor, rdevminor, check, name, entryData))
        }
        return entries
    }

    fun write(entries: List<CpioEntry>): ByteArray {
        val out = ByteArrayOutputStream()
        fun writeAscii(s: String) { out.write(s.toByteArray(Charsets.ISO_8859_1)) }
        fun writePad(extra: Int) { repeat(extra) { out.write(0) } }
        for (e in entries) {
            val nameBytes = e.name.toByteArray(Charsets.UTF_8)
            val namesize = nameBytes.size + 1
            writeAscii("070701")
            writeAscii(hex8(e.ino))
            writeAscii(hex8(e.mode))
            writeAscii(hex8(e.uid))
            writeAscii(hex8(e.gid))
            writeAscii(hex8(e.nlink))
            writeAscii(hex8(e.mtime))
            writeAscii(hex8(e.data.size.toLong()))
            writeAscii(hex8(e.devmajor))
            writeAscii(hex8(e.devminor))
            writeAscii(hex8(e.rdevmajor))
            writeAscii(hex8(e.rdevminor))
            writeAscii(hex8(namesize.toLong()))
            writeAscii(hex8(e.check))
            out.write(nameBytes)
            out.write(0)
            val afterName = 110 + namesize
            writePad(align4(afterName) - afterName)
            out.write(e.data)
            val afterData = align4(afterName) + e.data.size
            writePad(align4(afterData) - afterData)
        }
        val trailerName = "TRAILER!!!"
        val tn = trailerName.toByteArray(Charsets.UTF_8)
        writeAscii("070701")
        repeat(10) { writeAscii(hex8(0)) }
        writeAscii(hex8(1)) // nlink? keep 0 is fine, but our fields: ino..rdevminor = 11 fields? Let's write correctly below
        // Rebuild trailer properly
        out.reset()
        // re-write entries first
        for (e in entries) {
            val nameBytes = e.name.toByteArray(Charsets.UTF_8)
            val namesize = nameBytes.size + 1
            writeAscii("070701")
            writeAscii(hex8(e.ino)); writeAscii(hex8(e.mode)); writeAscii(hex8(e.uid)); writeAscii(hex8(e.gid))
            writeAscii(hex8(e.nlink)); writeAscii(hex8(e.mtime)); writeAscii(hex8(e.data.size.toLong()))
            writeAscii(hex8(e.devmajor)); writeAscii(hex8(e.devminor)); writeAscii(hex8(e.rdevmajor)); writeAscii(hex8(e.rdevminor))
            writeAscii(hex8(namesize.toLong())); writeAscii(hex8(e.check))
            out.write(nameBytes); out.write(0)
            val afterName = 110 + namesize
            writePad(align4(afterName) - afterName)
            out.write(e.data)
            val afterData = align4(afterName) + e.data.size
            writePad(align4(afterData) - afterData)
        }
        val tnBytes = trailerName.toByteArray(Charsets.UTF_8)
        val tNamesize = tnBytes.size + 1
        writeAscii("070701")
        writeAscii(hex8(0)); writeAscii(hex8(0)); writeAscii(hex8(0)); writeAscii(hex8(0))
        writeAscii(hex8(1)); writeAscii(hex8(0)); writeAscii(hex8(0))
        writeAscii(hex8(0)); writeAscii(hex8(0)); writeAscii(hex8(0)); writeAscii(hex8(0))
        writeAscii(hex8(tNamesize.toLong())); writeAscii(hex8(0))
        out.write(tnBytes); out.write(0)
        val afterTN = 110 + tNamesize
        writePad(align4(afterTN) - afterTN)
        val afterTD = align4(afterTN)
        writePad(align4(afterTD) - afterTD)
        return out.toByteArray()
    }

    private fun applyFstabMode(text: String, mode: FstabMode): String {
        if (mode == FstabMode.PRESERVE) return text
        val lines = text.split("\n")
        val outLines = lines.map { line ->
            val t = line.trim()
            if (t.isEmpty() || t.startsWith("#")) return@map line
            val tokens = t.split(Regex("\\s+")).toMutableList()
            if (tokens.size < 4) return@map line
            val prefix = tokens.subList(0, 3).toMutableList()
            val rest = mutableListOf<String>()
            for (i in 3 until tokens.size) {
                var tok = tokens[i]
                if (mode == FstabMode.KEEP_DECRYPTED || mode == FstabMode.KEEP_DECRYPTED_AND_DISABLE_VERITY) {
                    tok = when {
                        tok.startsWith("forceencrypt=") -> "encryptable=" + tok.removePrefix("forceencrypt=")
                        tok.startsWith("forcefdeorfbe=") -> "encryptable=" + tok.removePrefix("forcefdeorfbe=")
                        tok.startsWith("fileencryption=") -> "encryptable=" + tok.removePrefix("fileencryption=")
                        else -> tok
                    }
                }
                if (mode == FstabMode.DISABLE_VERITY || mode == FstabMode.KEEP_DECRYPTED_AND_DISABLE_VERITY) {
                    if (tok == "verify" || tok == "avb" || tok.startsWith("avb=")) {
                        continue
                    }
                }
                rest.add(tok)
            }
            (prefix + rest).joinToString(" ")
        }
        return outLines.joinToString("\n")
    }

    fun modifyFstab(cpioData: ByteArray, mode: FstabMode): ByteArray? {
        val entries = parse(cpioData) ?: return null
        var changed = false
        val newEntries = entries.map { e ->
            val isFstab = e.name.contains("fstab") && !e.name.endsWith("/")
            if (isFstab) {
                val text = String(e.data, Charsets.UTF_8)
                val newText = applyFstabMode(text, mode)
                if (newText != text) {
                    changed = true
                    e.copy(data = newText.toByteArray(Charsets.UTF_8))
                } else e
            } else e
        }
        return if (changed) write(newEntries) else cpioData
    }

    fun listNames(cpioData: ByteArray): List<String> = parse(cpioData)?.map { it.name } ?: emptyList()
}