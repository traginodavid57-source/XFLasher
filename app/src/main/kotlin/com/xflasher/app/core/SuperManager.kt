package com.xflasher.app.core

import com.xflasher.app.ShellHelper
import java.io.File

data class LogicalPartition(
    val name: String,
    val group: String,
    val sizeBytes: Long,
    val attributes: String
)

data class LpSpec(
    val name: String,
    val imagePath: String,
    val sizeBytes: Long,
    val group: String = "main",
    val readonly: Boolean = true
)

object SuperManager {

    fun hasLpdump(): Boolean = BinaryProvider.find("lpdump") != null
    fun hasRepackTools(): Boolean = BinaryProvider.find("lpunpack") != null && BinaryProvider.find("lpmake") != null
    fun hasLiveTools(): Boolean = BinaryProvider.find("lptools") != null

    fun lpdumpRaw(): String {
        val cmd = BinaryProvider.command("lpdump", "") + " 2>&1"
        val (code, out) = ShellHelper.runAsRoot(cmd)
        return "exit=$code\n$out"
    }

    fun parseLpdump(text: String): List<LogicalPartition> {
        val res = mutableListOf<LogicalPartition>()
        var name: String? = null
        var group = ""
        var attrs = ""
        var size = 0L
        var inExtents = false
        fun flush() {
            name?.let { res.add(LogicalPartition(it, group, size, attrs)) }
        }
        for (raw in text.lines()) {
            val line = raw.trim()
            when {
                line.startsWith("Name:") -> { flush(); name = line.removePrefix("Name:").trim(); group = ""; attrs = ""; size = 0; inExtents = false }
                line.startsWith("Group:") -> group = line.removePrefix("Group:").trim()
                line.startsWith("Attributes:") -> attrs = line.removePrefix("Attributes:").trim()
                line.startsWith("Extents:") -> inExtents = true
                inExtents && line.contains(" linear ") -> {
                    val p = line.split(Regex("\\s+"))
                    val start = p.getOrNull(0)?.toLongOrNull()
                    val end = p.getOrNull(2)?.toLongOrNull()
                    if (start != null && end != null && end >= start) size += (end - start + 1) * 512L
                }
                line.startsWith("Partition table") || line.startsWith("Block device table") || line.startsWith("Group table") -> inExtents = false
            }
        }
        flush()
        return res
    }

    fun listLogical(): List<LogicalPartition> = parseLpdump(lpdumpRaw())

    fun buildLpmakeScript(superSizeBytes: Long, specs: List<LpSpec>, outPath: String): String {
        val groups = specs.groupBy { it.group }.mapValues { e -> e.value.sumOf { it.sizeBytes } }
        val sb = StringBuilder()
        sb.append("lpmake \\\n")
        sb.append("  --metadata-size 65536 \\\n")
        sb.append("  --super-name super \\\n")
        sb.append("  --metadata-slots 2 \\\n")
        sb.append("  --device super:$superSizeBytes \\\n")
        for ((g, sz) in groups) sb.append("  --group $g:$sz \\\n")
        for (s in specs) {
            val attr = if (s.readonly) "readonly" else "none"
            sb.append("  --partition ${s.name}:$attr:${s.sizeBytes}:${s.group} \\\n")
        }
        for (s in specs) sb.append("  --image ${s.name}=${s.imagePath} \\\n")
        sb.append("  --output \"$outPath\"")
        return sb.toString()
    }

    fun offlineRepackPlan(superImg: String, workDir: String, specs: List<LpSpec>, outSuper: String, onLine: (String) -> Unit): String {
        val sb = StringBuilder()
        sb.appendLine("mkdir -p \"$workDir\"")
        sb.appendLine("lpunpack \"$superImg\" \"$workDir\"")
        val sizeCmd = "stat -c%s \"$superImg\" 2>/dev/null || wc -c < \"$superImg\""
        val (_, szOut) = ShellHelper.runAsRoot(sizeCmd)
        val superSize = szOut.trim().toLongOrNull() ?: 0L
        sb.appendLine(buildLpmakeScript(superSize, specs, outSuper))
        val text = sb.toString()
        onLine(text)
        return text
    }

    fun guidedFastbootdResize(part: String, newSizeBytes: Long, deleteFirst: Boolean): List<String> {
        val cmds = mutableListOf<String>()
        if (deleteFirst) cmds.add("fastboot delete-logical-partition $part")
        cmds.add("fastboot resize-logical-partition $part $newSizeBytes")
        return cmds
    }

    fun attemptLiveResize(part: String, newSizeBytes: Long, onLine: (String) -> Unit): Pair<Int, String> {
        val tool = BinaryProvider.find("lptools")
        if (tool == null) return Pair(2, "lptools not available; use offline repack or fastbootd")
        val cmd = "\"$tool\" resize \"$part\" $newSizeBytes 2>&1"
        return ShellHelper.runAsRootStreaming(cmd) { onLine(it) }
    }

    fun backupSuperMetadata(onLine: (String) -> Unit): File? {
        val out = File("/storage/emulated/0/XFLasher_super_metadata_${System.currentTimeMillis()}.txt")
        val raw = lpdumpRaw()
        out.writeText(raw)
        onLine("Super metadata saved: ${out.absolutePath}")
        return out
    }
}