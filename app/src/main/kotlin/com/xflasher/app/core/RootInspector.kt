package com.xflasher.app.core

import com.xflasher.app.ShellHelper

data class RootInfo(
    val solution: String,
    val version: String,
    val modules: List<String>
)

object RootInspector {
    fun inspect(): RootInfo {
        val cmd = """
            SOL="Unknown"; VER=""
            if [ -d /data/adb/ksu ]; then
              SOL="KernelSU"
              VER=${'$'}(/data/adb/ksu/bin/ksud -V 2>/dev/null || cat /data/adb/ksu/version 2>/dev/null || echo "")
            fi
            if [ -d /data/adb/magisk ]; then
              M=${'$'}(/data/adb/magisk/magisk -v 2>/dev/null || /data/adb/magisk/magisk -V 2>/dev/null || echo "")
              if [ -n "${'$'}M" ]; then SOL="Magisk"; VER="${'$'}M"; fi
            fi
            if [ -d /data/adb/ap ]; then SOL="APatch"; VER=${'$'}(cat /data/adb/ap/version 2>/dev/null || echo ""); fi
            echo "SOL=${'$'}SOL"
            echo "VER=${'$'}VER"
            echo "MODULES_BEGIN"
            for d in /data/adb/modules/*; do [ -d "${'$'}d" ] && basename "${'$'}d"; done
        """.trimIndent()
        val (_, out) = ShellHelper.runAsRoot(cmd)
        var sol = "Unknown"; var ver = ""; val mods = mutableListOf<String>()
        var inMods = false
        for (raw in out.lines()) {
            val line = raw.trim()
            when {
                line.startsWith("SOL=") -> sol = line.removePrefix("SOL=")
                line.startsWith("VER=") -> ver = line.removePrefix("VER=")
                line == "MODULES_BEGIN" -> inMods = true
                inMods && line.isNotEmpty() -> mods.add(line)
            }
        }
        return RootInfo(sol, ver, mods)
    }
}