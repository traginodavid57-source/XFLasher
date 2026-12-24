package com.xflasher.app.core

import com.xflasher.app.ShellHelper

object BinaryProvider {
    private val cache = mutableMapOf<String, String?>()

    @Synchronized
    fun find(name: String): String? {
        if (cache.containsKey(name)) return cache[name]
        val candidates = when (name) {
            "magiskboot" -> listOf("/data/adb/magisk/magiskboot", "/data/adb/ksu/bin/magiskboot", "/data/adb/ap/bin/magiskboot")
            "ksud" -> listOf("/data/adb/ksu/bin/ksud")
            "busybox" -> listOf("/data/adb/magisk/busybox", "/data/adb/ksu/bin/busybox", "/data/adb/ap/bin/busybox")
            "lpdump" -> listOf("/system/bin/lpdump", "/system_ext/bin/lpdump", "/vendor/bin/lpdump")
            "lpunpack" -> listOf("/system/bin/lpunpack", "/system_ext/bin/lpunpack", "/vendor/bin/lpunpack")
            "lpmake" -> listOf("/system/bin/lpmake", "/system_ext/bin/lpmake", "/vendor/bin/lpmake")
            "lptools" -> listOf("/system/bin/lptools", "/system_ext/bin/lptools", "/vendor/bin/lptools")
            "simg2img" -> listOf("/system/bin/simg2img", "/system_ext/bin/simg2img", "/vendor/bin/simg2img")
            "lz4" -> listOf("/system/bin/lz4", "/system_ext/bin/lz4", "/vendor/bin/lz4")
            "zstd" -> listOf("/system/bin/zstd", "/system_ext/bin/zstd", "/vendor/bin/zstd")
            "xz" -> listOf("/system/bin/xz", "/system_ext/bin/xz", "/vendor/bin/xz")
            "bzip2" -> listOf("/system/bin/bzip2", "/system_ext/bin/bzip2", "/vendor/bin/bzip2")
            "tar" -> listOf("/system/bin/tar", "/system_ext/bin/tar", "/vendor/bin/tar")
            "unzip" -> listOf("/system/bin/unzip", "/system_ext/bin/unzip", "/vendor/bin/unzip")
            else -> emptyList()
        }
        var found: String? = null
        for (c in candidates) {
            val (code, _) = ShellHelper.runAsRoot("[ -x \"$c\" ] && echo ok")
            if (code == 0) { found = c; break }
        }
        if (found == null) {
            val (_, out) = ShellHelper.runAsRoot("command -v $name 2>/dev/null || true")
            if (out.trim().isNotEmpty()) found = out.trim().lines().first()
        }
        if (found == null) {
            val bb = find("busybox")
            if (bb != null) {
                val (code, _) = ShellHelper.runAsRoot("\"$bb\" $name --help >/dev/null 2>&1")
                if (code == 0) found = "$bb $name"
            }
        }
        cache[name] = found
        return found
    }

    fun isBusyboxWrapper(name: String): Boolean = find(name)?.startsWith("/data/adb") == true && find(name)?.contains("busybox") == true

    fun command(name: String, args: String): String {
        val p = find(name) ?: return "$name $args"
        return "$p $args"
    }

    fun clearCache() { cache.clear() }
}