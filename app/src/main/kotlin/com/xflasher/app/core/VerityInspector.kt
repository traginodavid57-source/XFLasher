package com.xflasher.app.core

import com.xflasher.app.ShellHelper

object VerityInspector {
    private val keys = listOf(
        "ro.boot.veritymode",
        "ro.boot.verifiedbootstate",
        "ro.boot.flash.locked",
        "ro.boot.vbmeta.device_state",
        "ro.crypto.state",
        "ro.crypto.type",
        "sys.oem_unlock_allowed",
        "ro.debuggable",
        "ro.secure",
        "ro.boot.slot_suffix"
    )

    fun readAll(): Map<String, String> {
        val script = keys.joinToString("\n") { k -> "echo \"$k=\$(getprop $k)\"" }
        val (_, out) = ShellHelper.runAsRoot(script)
        val map = linkedMapOf<String, String>()
        for (line in out.lines()) {
            val idx = line.indexOf('=')
            if (idx > 0) map[line.substring(0, idx)] = line.substring(idx + 1)
        }
        return map
    }

    fun summary(): String = readAll().entries.joinToString("\n") { "${it.key}: ${it.value}" }
}