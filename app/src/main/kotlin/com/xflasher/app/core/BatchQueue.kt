package com.xflasher.app.core

import android.content.Context
import com.xflasher.app.FlashManager
import java.io.File
import java.util.UUID

data class QueueItem(
    val id: String = UUID.randomUUID().toString(),
    val filePath: String,
    val partition: String,
    val expectedSha256: String? = null,
    val slotPolicy: String = "auto",
    val headerCheck: Boolean = true,
    var status: String = "pending"
)

class BatchQueue(private val context: Context) {
    val items = mutableListOf<QueueItem>()

    fun add(item: QueueItem) { items.add(item) }
    fun remove(id: String) { items.removeAll { it.id == id } }
    fun clear() { items.clear() }

    fun validateAll(onLine: (String) -> Unit): Boolean {
        if (items.isEmpty()) { onLine("Queue empty"); return false }
        for (it in items) {
            val f = File(it.filePath)
            if (!f.exists() || f.length() <= 0) { onLine("VALIDATION FAIL: missing/empty ${it.filePath}"); return false }
            if (it.expectedSha256 != null && it.expectedSha256.isNotBlank()) {
                val actual = HashCenter.compute("sha256", it.filePath)
                if (actual == null || !actual.equals(it.expectedSha256, true)) {
                    onLine("VALIDATION FAIL: SHA256 mismatch for ${f.name}")
                    return false
                }
            }
            if (it.headerCheck) {
                val detected = HeaderSanity.detect(f)
                if (detected in listOf("sparse", "gzip", "lz4", "zstd", "xz", "bzip2", "tar")) {
                    onLine("Gate: ${f.name} is $detected (will be prepared by engine)")
                } else {
                    val sanity = HeaderSanity.check(f, it.partition)
                    if (!sanity.ok) { onLine("VALIDATION FAIL: ${sanity.message}"); return false }
                }
            }
            val (_, blockPath) = FlashManager.resolveTargetPartition(partitionFor(it))
            val (code, _) = com.xflasher.app.ShellHelper.runAsRoot("[ -b \"$blockPath\" ] && echo ok")
            if (code != 0) { onLine("VALIDATION FAIL: partition block not found: $blockPath"); return false }
        }
        onLine("Queue validation OK (${items.size} items)")
        return true
    }

    private fun partitionFor(it: QueueItem): String {
        val base = it.partition.trim().removeSuffix("_a").removeSuffix("_b")
        val hasNoSlot = base == "super" || base == "userdata" || base == "metadata"
        return when (it.slotPolicy) {
            "inactive" -> {
                val inact = SlotManager.inactiveSlotSuffix()
                if (inact.isNotEmpty() && !hasNoSlot) base + inact else it.partition
            }
            "active" -> {
                val act = SlotManager.currentSlotSuffix()
                if (act.isNotEmpty() && !hasNoSlot) base + act else it.partition
            }
            else -> it.partition
        }
    }

    fun run(
        options: FlashOptions,
        onLine: (String) -> Unit,
        onProgress: (Long, Long) -> Unit,
        onItemStatus: (QueueItem, Int) -> Unit = { _, _ -> }
    ): EngineResult {
        val started = System.currentTimeMillis()
        val log = StringBuilder()
        fun emit(s: String) { log.append(s).append("\n"); onLine(s) }
        if (!validateAll(onLine)) {
            return EngineResult(7, log.toString(), null, System.currentTimeMillis() - started, false)
        }
        for (item in items) {
            item.status = "running"
            emit("\n=== Queue: ${File(item.filePath).name} -> ${partitionFor(item)} ===")
            val opts = options.copy(targetInactiveSlot = item.slotPolicy == "inactive")
            val res = FlashEngine.flashImage(context, item.filePath, item.partition, opts, { emit(it) }, onProgress)
            item.status = if (res.exitCode == 0) "success" else "failed"
            onItemStatus(item, res.exitCode)
            if (res.exitCode != 0) {
                emit("Queue aborted at ${File(item.filePath).name} (exit=${res.exitCode})")
                return EngineResult(res.exitCode, log.toString(), res.sha256, System.currentTimeMillis() - started, res.usedNative)
            }
        }
        return EngineResult(0, log.toString(), null, System.currentTimeMillis() - started, false)
    }
}