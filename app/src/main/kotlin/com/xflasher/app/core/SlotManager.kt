package com.xflasher.app.core

import android.content.Context
import com.xflasher.app.FlashManager
import com.xflasher.app.ShellHelper

object SlotManager {
    fun currentSlotSuffix(): String = ShellHelper.getSlotSuffix()

    fun inactiveSlotSuffix(): String = when (currentSlotSuffix()) {
        "_a" -> "_b"
        "_b" -> "_a"
        else -> ""
    }

    fun flashToInactiveSlot(
        context: Context,
        srcPath: String,
        partitionBase: String,
        options: FlashOptions,
        onLine: (String) -> Unit,
        onProgress: (Long, Long) -> Unit
    ): EngineResult {
        val inact = inactiveSlotSuffix()
        if (inact.isEmpty()) return EngineResult(6, "Device is not A/B\n", null, 0, false)
        val opts = options.copy(targetInactiveSlot = true)
        return FlashEngine.flashImage(context, srcPath, partitionBase, opts, onLine, onProgress)
    }

    fun mirrorPartition(partitionBase: String, onLine: (String) -> Unit): Pair<Int, String> {
        val active = currentSlotSuffix()
        val inactive = inactiveSlotSuffix()
        if (active.isEmpty() || inactive.isEmpty()) return Pair(1, "Not A/B device\n")
        val dir = ShellHelper.getPartitionDir()
        val from = "$dir/${partitionBase}$active"
        val to = "$dir/${partitionBase}$inactive"
        val cmd = """
            if [ ! -b "$from" ] || [ ! -b "$to" ]; then echo "ERROR: slot block missing"; exit 2; fi
            FROM_SZ=${'$'}(blockdev --getsize64 "$from" 2>/dev/null || echo 0)
            TO_SZ=${'$'}(blockdev --getsize64 "$to" 2>/dev/null || echo 0)
            echo "from=$from (${'$'}FROM_SZ) to=$to (${'$'}TO_SZ)"
            if [ "${'$'}TO_SZ" -lt "${'$'}FROM_SZ" ]; then echo "ERROR: target smaller"; exit 3; fi
            dd if="$from" of="$to" bs=1048576 2>&1
            R=${'$'}?
            sync
            exit ${'$'}R
        """.trimIndent()
        return ShellHelper.runAsRootStreaming(cmd) { onLine(it) }
    }

    fun setActiveSlot(slotSuffix: String): Pair<Int, String> {
        val s = slotSuffix.removePrefix("_")
        if (s != "a" && s != "b") return Pair(2, "Invalid slot: $slotSuffix")
        val (code, out) = ShellHelper.runAsRoot("bootctl set-active $s 2>&1 || true")
        return Pair(code, out)
    }
}