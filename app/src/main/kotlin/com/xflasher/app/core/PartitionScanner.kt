package com.xflasher.app.core

import com.xflasher.app.ShellHelper

data class PartitionInfo(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val mountPoint: String?
)

object PartitionScanner {
    fun scan(): List<PartitionInfo> {
        val dir = ShellHelper.getPartitionDir()
        val script = """
            for d in "$dir" /dev/block/mapper; do
              [ -d "${'$'}d" ] || continue
              for f in "${'$'}d"/*; do
                [ -b "${'$'}f" ] || continue
                n=${'$'}(basename "${'$'}f")
                case "${'$'}n" in
                  dm-*|loop*|ram*|zram*) continue ;;
                esac
                s=${'$'}(blockdev --getsize64 "${'$'}f" 2>/dev/null || echo 0)
                m=${'$'}(mount | grep " ${'$'}f " | head -n1 | cut -d' ' -f3)
                echo "${'$'}n|${'$'}f|${'$'}s|${'$'}m"
              done
            done
        """.trimIndent()
        val (_, out) = ShellHelper.runAsRoot(script)
        return out.lines().mapNotNull { line ->
            val parts = line.trim().split("|")
            if (parts.size < 3 || parts[0].isEmpty()) null
            else PartitionInfo(
                name = parts[0],
                path = parts[1],
                sizeBytes = parts[2].toLongOrNull() ?: 0L,
                mountPoint = parts.getOrNull(3)?.takeIf { it.isNotBlank() }
            )
        }.distinctBy { it.name }.sortedBy { it.name }
    }
}
