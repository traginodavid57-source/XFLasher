package com.xflasher.app

data class PartitionItem(
    val name: String,
    val label: String,
    val detected: Boolean,
    val slotAware: Boolean = true
)

data class RecoveryInfo(
    val name: String,
    val baseDir: String,
    val serial: String,
    val detectedBy: String,
    val isCustomRecovery: Boolean
)

data class BackupEntry(
    val folderName: String,
    val fullPath: String,
    val partitions: List<String>,
    val recoveryType: String,
    val isStandardBackup: Boolean = false
)

object FlashManager {

    val standardPartitions = listOf(
        "boot",
        "init_boot",
        "vendor_boot",
        "recovery",
        "vbmeta",
        "dtbo",
        "modem",
        "lk",
        "abl",
        "xbl"
    )

    val backupPartitions = listOf(
        "boot",
        "init_boot",
        "vendor_boot",
        "recovery",
        "dtbo",
        "vbmeta"
    )

    fun resolveTargetPartition(partitionName: String): Pair<String, String> {
        val partDir = ShellHelper.getPartitionDir()
        val slot = ShellHelper.getSlotSuffix()
        val cleanName = partitionName.trim()
        if (cleanName.isEmpty()) return Pair(partDir, "$partDir/")
        if (cleanName.startsWith("/")) return Pair(partDir, cleanName)

        val hasSlotSuffix = cleanName.endsWith("_a") || cleanName.endsWith("_b")
        val noSlot = cleanName == "super" || cleanName == "userdata" || cleanName == "metadata"
        val candidates = linkedSetOf<String>()
        if (slot.isNotEmpty() && !hasSlotSuffix && !noSlot) candidates.add("$cleanName$slot")
        candidates.add(cleanName)

        val dirs = linkedSetOf(
            partDir,
            "/dev/block/by-name",
            "/dev/block/bootdevice/by-name",
            "/dev/block/platform/bootdevice/by-name",
            "/dev/block/platform/soc/by-name",
            "/dev/block/mapper"
        )
        val paths = candidates.flatMap { c -> dirs.map { d -> "$d/$c" } }
        val quotedPaths = paths.joinToString(" ") { "\"$it\"" }
        val quotedNames = candidates.joinToString(" ") { "\"$it\"" }
        val script = """
            for p in $quotedPaths; do
              if [ -b "${'$'}p" ]; then echo "${'$'}p"; exit 0; fi
            done
            for n in $quotedNames; do
              p=${'$'}(find /dev/block -maxdepth 8 -name "${'$'}n" 2>/dev/null | head -n 1)
              if [ -n "${'$'}p" ] && [ -b "${'$'}p" ]; then echo "${'$'}p"; exit 0; fi
            done
            exit 1
        """.trimIndent()
        val (code, out) = ShellHelper.runAsRoot(script)
        val resolved = out.trim().lines().firstOrNull { it.isNotBlank() }
        if (code == 0 && resolved != null) return Pair(partDir, resolved)
        return Pair(partDir, "$partDir/${candidates.first()}")
    }

    fun getPartitionSize(partitionName: String): Long {
        val (_, blockPath) = resolveTargetPartition(partitionName)
        val (code, out) = ShellHelper.runAsRoot(
            "if [ -b \"$blockPath\" ]; then blockdev --getsize64 \"$blockPath\" 2>/dev/null || cat /sys/class/block/\$(basename \"$blockPath\")/size 2>/dev/null | awk '{print \$1*512}'; fi"
        )
        if (code != 0) return -1L
        return out.trim().lines().firstOrNull()?.toLongOrNull() ?: -1L
    }

    fun getDetectedPartitionItems(): List<PartitionItem> {
        val partDir = ShellHelper.getPartitionDir()
        val slot = ShellHelper.getSlotSuffix()
        val result = mutableListOf<PartitionItem>()

        for (p in standardPartitions) {
            val withSlot = if (slot.isNotEmpty() && p != "super") "$p$slot" else p
            val (code, _) = ShellHelper.runAsRoot("[ -b \"$partDir/$withSlot\" ] && echo ok")
            var detected = code == 0
            var actualName = p
            if (detected) {
                actualName = withSlot
            } else if (withSlot != p) {
                val (code2, _) = ShellHelper.runAsRoot("[ -b \"$partDir/$p\" ] && echo ok")
                if (code2 == 0) {
                    detected = true
                    actualName = p
                }
            }

            val extraTag = when (p) {
                "lk" -> " (MediaTek)"
                "abl" -> " (Qualcomm)"
                "xbl" -> " (Qualcomm)"
                else -> ""
            }
            val statusTag = if (detected) {
                Lang.t(" • Detected", " • Terdeteksi")
            } else {
                Lang.t(" • Not found", " • Tidak ditemukan")
            }

            result.add(
                PartitionItem(
                    name = actualName,
                    label = "$p$extraTag$statusTag",
                    detected = detected
                )
            )
        }
        return result
    }

    fun detectSummary(): String {
        val items = getDetectedPartitionItems()
        val found = items.filter { it.detected }.map { it.name }
        val bootloader = when {
            found.any { it.startsWith("lk") } -> "MediaTek (lk)"
            found.any { it.startsWith("abl") || it.startsWith("xbl") } -> "Qualcomm (abl/xbl)"
            else -> Lang.t("Not detected", "Tidak terdeteksi")
        }
        val prefix = Lang.t("Detected", "Terdeteksi")
        val none = Lang.t("none", "tidak ada")
        val blLabel = Lang.t("Bootloader", "Bootloader")
        return "$prefix (${found.size}): ${found.joinToString(", ").ifEmpty { none }}\n$blLabel: $bootloader"
    }

}

object BackupManager {

    fun detectRecovery(): RecoveryInfo {
        val partDir = ShellHelper.getPartitionDir()
        val slot = ShellHelper.getSlotSuffix()

        val (_, serialOut) = ShellHelper.runAsRoot(
            """
            S=${'$'}(getprop ro.serialno)
            [ -z "${'$'}S" ] && S=${'$'}(getprop ro.boot.serialno)
            [ -z "${'$'}S" ] && S=${'$'}(getprop ro.boot.serial)
            [ -z "${'$'}S" ] && S=${'$'}(getprop ro.product.model | tr ' ' '_')
            [ -z "${'$'}S" ] && S="unknown"
            echo "${'$'}S"
            """.trimIndent()
        )
        val serial = serialOut.trim().lines().firstOrNull { it.isNotBlank() } ?: "unknown"

        var detectedName = ""
        var detectedBy = ""
        var isCustom = true

        val folderCandidates = listOf(
            "Fox" to "OrangeFox",
            "OrangeFox" to "OrangeFox",
            "FOX" to "OrangeFox",
            "PBRP" to "PBRP",
            "TWRP" to "TWRP"
        )

        for ((folder, name) in folderCandidates) {
            val (code, _) = ShellHelper.runAsRoot("[ -d \"/storage/emulated/0/$folder\" ] && echo ok")
            if (code == 0) {
                detectedName = name
                detectedBy = Lang.t("Storage folder /$folder", "Folder penyimpanan /$folder")
                break
            }
        }

        if (detectedName.isEmpty()) {
            val (_, propOut) = ShellHelper.runAsRoot(
                """
                V=${'$'}(getprop ro.orangefox.version)
                [ -n "${'$'}V" ] && echo "ORANGEFOX:${'$'}V"
                P=${'$'}(getprop ro.pbrp.version)
                [ -n "${'$'}P" ] && echo "PBRP:${'$'}P"
                T=${'$'}(getprop ro.twrp.version)
                [ -n "${'$'}T" ] && echo "TWRP:${'$'}T"
                """.trimIndent()
            )
            for (line in propOut.lines()) {
                val l = line.trim()
                if (l.startsWith("ORANGEFOX:")) {
                    detectedName = "OrangeFox"
                    detectedBy = Lang.t("Property ro.orangefox.version", "Properti ro.orangefox.version")
                    break
                } else if (l.startsWith("PBRP:")) {
                    detectedName = "PBRP"
                    detectedBy = Lang.t("Property ro.pbrp.version", "Properti ro.pbrp.version")
                    break
                } else if (l.startsWith("TWRP:")) {
                    detectedName = "TWRP"
                    detectedBy = Lang.t("Property ro.twrp.version", "Properti ro.twrp.version")
                    break
                }
            }
        }

        if (detectedName.isEmpty()) {
            val candidates = listOf(
                "recovery$slot", "recovery",
                "vendor_boot$slot", "vendor_boot",
                "boot$slot", "boot"
            ).distinct()

            for (part in candidates) {
                val blockPath = "$partDir/$part"
                val (_, sigOut) = ShellHelper.runAsRoot(
                    """
                    if [ -b "$blockPath" ]; then
                        if head -c 33554432 "$blockPath" 2>/dev/null | grep -a -i -q 'OrangeFox'; then
                            echo 'OrangeFox'
                        elif head -c 33554432 "$blockPath" 2>/dev/null | grep -a -i -q -E 'PitchBlack|PBRP'; then
                            echo 'PBRP'
                        elif head -c 33554432 "$blockPath" 2>/dev/null | grep -a -i -q 'TWRP'; then
                            echo 'TWRP'
                        fi
                    fi
                    """.trimIndent()
                )
                val hit = sigOut.trim()
                if (hit.isNotEmpty()) {
                    detectedName = hit
                    detectedBy = Lang.t("Recovery signature on $part", "Ciri recovery di partisi $part")
                    break
                }
            }
        }

        if (detectedName.isEmpty()) {
            val (_, logOut) = ShellHelper.runAsRoot(
                "if [ -f /cache/recovery/last_log ]; then grep -i -m1 -E 'OrangeFox|PitchBlack|PBRP|TWRP' /cache/recovery/last_log 2>/dev/null; fi"
            )
            val l = logOut.trim()
            detectedName = when {
                l.contains("OrangeFox", true) -> "OrangeFox"
                l.contains("PitchBlack", true) || l.contains("PBRP", true) -> "PBRP"
                l.contains("TWRP", true) -> "TWRP"
                else -> ""
            }
            if (detectedName.isNotEmpty()) detectedBy = Lang.t("Recovery log", "Log recovery")
        }

        if (detectedName.isEmpty()) {
            detectedName = Lang.t("No Custom Recovery (Stock)", "Tanpa custom recovery (stock)")
            detectedBy = Lang.t("No recovery signature detected", "Ciri recovery tidak ditemukan")
            isCustom = false
        }

        val baseDir = when {
            !isCustom -> "/storage/emulated/0/XFLasher_Backups"
            detectedName == "OrangeFox" -> "/storage/emulated/0/Fox/BACKUPS"
            detectedName == "PBRP" -> "/storage/emulated/0/PBRP/BACKUPS"
            else -> "/storage/emulated/0/TWRP/BACKUPS"
        }

        return RecoveryInfo(
            name = detectedName,
            baseDir = baseDir,
            serial = serial,
            detectedBy = detectedBy.ifEmpty { Lang.t("Default", "Bawaan") },
            isCustomRecovery = isCustom
        )
    }

    fun listBackups(recoveryInfo: RecoveryInfo): List<BackupEntry> {
        val result = mutableListOf<BackupEntry>()
        val baseDir = recoveryInfo.baseDir

        if (!recoveryInfo.isCustomRecovery) {
            val (_, out) = ShellHelper.runAsRoot(
                """
                if [ -d "$baseDir" ]; then
                    find "$baseDir" -mindepth 1 -maxdepth 1 -type d 2>/dev/null
                fi
                """.trimIndent()
            )
            if (out.isBlank()) return result

            val folders = out.lines().map { it.trim() }.filter { it.isNotEmpty() }
            for (folder in folders) {
                val (_, filesOut) = ShellHelper.runAsRoot("ls -1 \"$folder\" 2>/dev/null")
                val imgFiles = filesOut.lines()
                    .map { it.trim() }
                    .filter { it.endsWith(".img") || it.endsWith(".emmc.win") || it.endsWith(".win") }
                val parts = imgFiles.map { f ->
                    f.removeSuffix(".emmc.win").removeSuffix(".win").removeSuffix(".img")
                }.distinct()

                val folderName = folder.substringAfterLast("/")
                result.add(
                    BackupEntry(
                        folderName = folderName,
                        fullPath = folder,
                        partitions = parts,
                        recoveryType = Lang.t("Standard Backup", "Backup standar"),
                        isStandardBackup = true
                    )
                )
            }
            return result.sortedByDescending { it.folderName }
        }

        val (_, out) = ShellHelper.runAsRoot(
            """
            if [ -d "$baseDir" ]; then
                find "$baseDir" -mindepth 2 -maxdepth 2 -type d 2>/dev/null
            fi
            """.trimIndent()
        )
        if (out.isBlank()) return result

        val folders = out.lines().map { it.trim() }.filter { it.isNotEmpty() }
        for (folder in folders) {
            val (_, filesOut) = ShellHelper.runAsRoot("ls -1 \"$folder\" 2>/dev/null")
            val winFiles = filesOut.lines()
                .map { it.trim() }
                .filter { it.endsWith(".emmc.win") || it.endsWith(".win") }
            val parts = winFiles.map { f ->
                f.removeSuffix(".emmc.win").removeSuffix(".win")
            }.distinct()

            val folderName = folder.substringAfterLast("/")
            result.add(
                BackupEntry(
                    folderName = folderName,
                    fullPath = folder,
                    partitions = parts,
                    recoveryType = recoveryInfo.name
                )
            )
        }
        return result.sortedByDescending { it.folderName }
    }

    fun createRecoveryBackup(
        recoveryInfo: RecoveryInfo,
        selectedPartitions: List<String>,
        onLine: (String) -> Unit
    ): Pair<Int, String> {
        if (selectedPartitions.isEmpty()) {
            return Pair(1, "ERROR: No partitions selected\n")
        }

        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd--HH-mm-ss", java.util.Locale.US).format(java.util.Date())
        val backupDir = if (recoveryInfo.isCustomRecovery) {
            "${recoveryInfo.baseDir}/${recoveryInfo.serial}/$stamp"
        } else {
            "${recoveryInfo.baseDir}/$stamp"
        }
        val partDir = ShellHelper.getPartitionDir()
        val slot = ShellHelper.getSlotSuffix()

        val script = StringBuilder()
        script.appendLine("export PATH=/data/adb/ksu/bin:/data/adb/magisk:\$PATH")
        script.appendLine("BACKUP_DIR=\"$backupDir\"")
        script.appendLine("mkdir -p \"\$BACKUP_DIR\"")
        script.appendLine("echo \"Creating backup at: \$BACKUP_DIR\"")
        script.appendLine("FAIL=0")

        for (p in selectedPartitions) {
            val base = p.removeSuffix("_a").removeSuffix("_b")
            val needsSlot = slot.isNotEmpty() && !p.endsWith("_a") && !p.endsWith("_b")
            val targetName = if (needsSlot) "$base$slot" else p
            val blockPath = "$partDir/$targetName"

            if (recoveryInfo.isCustomRecovery) {
                val outName = "$base.emmc.win"
                script.appendLine(
                    """
                    if [ -b "$blockPath" ]; then
                        echo "Backing up $base ($blockPath) -> $outName"
                        dd if="$blockPath" of="${'$'}BACKUP_DIR/$outName" bs=4096 2>&1
                        R=${'$'}?
                        if [ "${'$'}R" -eq 0 ]; then
                            cd "${'$'}BACKUP_DIR"
                            sha256sum "$outName" > "$outName.sha2" 2>/dev/null
                            SZ=${'$'}(stat -c%s "$outName" 2>/dev/null || wc -c < "$outName")
                            printf "backup_version=1\npartition=$base\nsize=${'$'}SZ\n" > "$outName.info"
                            chmod 664 "$outName" "$outName.sha2" "$outName.info" 2>/dev/null
                        else
                            echo "WARNING: dd failed for $base (code ${'$'}R)"
                            FAIL=1
                        fi
                    else
                        echo "SKIP: Partition $base not found at $blockPath"
                    fi
                    """.trimIndent()
                )
            } else {
                val outName = "$base.img"
                script.appendLine(
                    """
                    if [ -b "$blockPath" ]; then
                        echo "Backing up $base ($blockPath) -> $outName"
                        dd if="$blockPath" of="${'$'}BACKUP_DIR/$outName" bs=4096 2>&1
                        R=${'$'}?
                        if [ "${'$'}R" -eq 0 ]; then
                            cd "${'$'}BACKUP_DIR"
                            sha256sum "$outName" > "$outName.sha256" 2>/dev/null
                            SZ=${'$'}(stat -c%s "$outName" 2>/dev/null || wc -c < "$outName")
                            printf "backup_version=1\npartition=$base\nsize=${'$'}SZ\n" > "$outName.info"
                            chmod 644 "$outName" "$outName.sha256" "$outName.info" 2>/dev/null
                        else
                            echo "WARNING: dd failed for $base (code ${'$'}R)"
                            FAIL=1
                        fi
                    else
                        echo "SKIP: Partition $base not found at $blockPath"
                    fi
                    """.trimIndent()
                )
            }
        }

        script.appendLine("sync")
        if (recoveryInfo.isCustomRecovery) {
            script.appendLine(
                """
                chown -R media_rw:media_rw "${recoveryInfo.baseDir}/${recoveryInfo.serial}" 2>/dev/null
                chmod -R 775 "${recoveryInfo.baseDir}/${recoveryInfo.serial}" 2>/dev/null
                if command -v restorecon >/dev/null 2>&1; then
                    restorecon -R "${recoveryInfo.baseDir}/${recoveryInfo.serial}" 2>/dev/null
                fi
                exit ${'$'}FAIL
                """.trimIndent()
            )
        } else {
            script.appendLine(
                """
                chown -R media_rw:media_rw "${recoveryInfo.baseDir}" 2>/dev/null
                chmod -R 755 "${recoveryInfo.baseDir}" 2>/dev/null
                if command -v restorecon >/dev/null 2>&1; then
                    restorecon -R "${recoveryInfo.baseDir}" 2>/dev/null
                fi
                exit ${'$'}FAIL
                """.trimIndent()
            )
        }

        return ShellHelper.runAsRootStreaming(script.toString(), onLine)
    }

    fun restoreFromBackupFolder(backup: BackupEntry, onLine: (String) -> Unit): Pair<Int, String> {
        val partDir = ShellHelper.getPartitionDir()
        val slot = ShellHelper.getSlotSuffix()

        val script = StringBuilder()
        script.appendLine("export PATH=/data/adb/ksu/bin:/data/adb/magisk:\$PATH")
        script.appendLine("FOLDER=\"${backup.fullPath}\"")
        script.appendLine("echo \"Restoring backup from: \$FOLDER\"")
        script.appendLine("FAIL=0")

        for (base in backup.partitions) {
            val cleanBase = base.removeSuffix("_a").removeSuffix("_b")
            val needsSlot = slot.isNotEmpty() && !base.endsWith("_a") && !base.endsWith("_b")
            val targetPart = if (needsSlot) "$cleanBase$slot" else base
            val blockPath = "$partDir/$targetPart"

            script.appendLine(
                """
                WIN="${'$'}FOLDER/${base}.emmc.win"
                IMG="${'$'}FOLDER/${base}.img"
                if [ -b "$blockPath" ]; then
                    if [ -f "${'$'}WIN" ]; then
                        echo "Restoring ${base}.emmc.win -> $blockPath"
                        dd if="${'$'}WIN" of="$blockPath" bs=4096 2>&1
                        R=${'$'}?
                        [ "${'$'}R" -ne 0 ] && FAIL=1
                    elif [ -f "${'$'}IMG" ]; then
                        echo "Restoring ${base}.img -> $blockPath"
                        dd if="${'$'}IMG" of="$blockPath" bs=4096 2>&1
                        R=${'$'}?
                        [ "${'$'}R" -ne 0 ] && FAIL=1
                    else
                        echo "SKIP: Backup file for $base not found in ${'$'}FOLDER"
                    fi
                else
                    echo "SKIP: Block partition not found: $blockPath"
                fi
                """.trimIndent()
            )
        }

        script.appendLine("sync")
        script.appendLine("echo \"Restore finished with status: \$FAIL\"")
        script.appendLine("exit \$FAIL")

        return ShellHelper.runAsRootStreaming(script.toString(), onLine)
    }

    fun deleteBackupFolder(backup: BackupEntry): Pair<Int, String> {
        return ShellHelper.runAsRoot("rm -rf \"${backup.fullPath}\"")
    }
}