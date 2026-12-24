package com.xflasher.app.core

import com.xflasher.app.ShellHelper

object HashCenter {
    fun compute(algo: String, path: String): String? {
        val cmd = when (algo.lowercase()) {
            "md5" -> "md5sum"
            "sha1" -> "sha1sum"
            else -> "sha256sum"
        }
        val (code, out) = ShellHelper.runAsRoot("$cmd \"$path\" 2>/dev/null")
        if (code != 0) return null
        return out.trim().split(Regex("\\s+")).firstOrNull()
    }

    fun verify(algo: String, path: String, expected: String): Boolean {
        val actual = compute(algo, path) ?: return false
        return actual.equals(expected.trim(), ignoreCase = true)
    }
}