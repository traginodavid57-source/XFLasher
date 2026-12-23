package com.xflasher.app

data class RiskInfo(
    val bootloopPercent: Int,
    val hardbrickPercent: Int,
    val safePercent: Int,
    val level: String,
    val note: String
)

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

        var targetPart = cleanName
        val needsSlot = slot.isNotEmpty() &&
                !cleanName.endsWith("_a") &&
                !cleanName.endsWith("_b") &&
                cleanName != "super" &&
                cleanName != "userdata" &&
                cleanName != "metadata"

        if (needsSlot) {
            targetPart = "$cleanName$slot"
        }
        return Pair(partDir, "$partDir/$targetPart")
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
            val slotTag = if (slot.isNotEmpty() && p != "super") " [${slot.uppercase()}]" else ""
            val statusTag = if (detected) {
                Lang.string(R.string.ui_detected)
            } else {
                Lang.string(R.string.ui_not_found)
            }

            result.add(
                PartitionItem(
                    name = actualName,
                    label = "$p$extraTag$slotTag$statusTag",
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
            else -> Lang.string(R.string.ui_not_detected)
        }
        val prefix = Lang.string(R.string.ui_detected_detail)
        val none = Lang.string(R.string.ui_none)
        val blLabel = Lang.string(R.string.ui_bootloader)
        return "$prefix (${found.size}): ${found.joinToString(", ").ifEmpty { none }}\n$blLabel: $bootloader"
    }

    fun getRiskInfo(partitionName: String): RiskInfo {
        val base = partitionName.trim().lowercase()
            .removeSuffix("_a")
            .removeSuffix("_b")

        return when (base) {
            "boot", "init_boot" -> RiskInfo(
                bootloopPercent = 25,
                hardbrickPercent = 5,
                safePercent = 70,
                level = Lang.string(R.string.ui_low_medium_risk),
                note = Lang.string(R.string.ui_wrong_image_may_cause_bootloop_usually_recoverable)
            )
            "vendor_boot", "recovery" -> RiskInfo(
                bootloopPercent = 35,
                hardbrickPercent = 8,
                safePercent = 57,
                level = Lang.string(R.string.ui_medium_risk),
                note = Lang.string(R.string.ui_incorrect_vendor_boot_recovery_image_can_cause)
            )
            "dtbo" -> RiskInfo(
                bootloopPercent = 45,
                hardbrickPercent = 10,
                safePercent = 45,
                level = Lang.string(R.string.ui_medium_high_risk),
                note = Lang.string(R.string.ui_incompatible_dtbo_may_result_in_black_screen)
            )
            "vbmeta" -> RiskInfo(
                bootloopPercent = 55,
                hardbrickPercent = 15,
                safePercent = 30,
                level = Lang.string(R.string.ui_high_risk),
                note = Lang.string(R.string.ui_wrong_vbmeta_may_trigger_verity_error_bootloop)
            )
            "modem" -> RiskInfo(
                bootloopPercent = 65,
                hardbrickPercent = 20,
                safePercent = 15,
                level = Lang.string(R.string.ui_very_high_risk),
                note = Lang.string(R.string.ui_flashing_wrong_modem_can_cause_signal_imei)
            )
            "lk", "abl", "xbl", "xbl_config" -> RiskInfo(
                bootloopPercent = 20,
                hardbrickPercent = 90,
                safePercent = 5,
                level = Lang.string(R.string.ui_critical_hard_brick_edl_risk),
                note = Lang.string(R.string.ui_bootloader_partition_lk_abl_xbl_wrong_file)
            )
            else -> RiskInfo(
                bootloopPercent = 50,
                hardbrickPercent = 25,
                safePercent = 25,
                level = Lang.string(R.string.ui_high_risk_custom_partition),
                note = Lang.string(R.string.ui_non_standard_partition_make_sure_you_know)
            )
        }
    }

    fun getAnyKernelRisk(): RiskInfo {
        return RiskInfo(
            bootloopPercent = 30,
            hardbrickPercent = 5,
            safePercent = 65,
            level = Lang.string(R.string.ui_low_medium_risk),
            note = Lang.string(R.string.ui_anykernel3_patches_kernel_boot_automatically_if_incompatible)
        )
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
                detectedBy = Lang.string(R.string.ui_storage_folder, folder)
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
                    detectedBy = Lang.string(R.string.ui_property_ro_orangefox_version)
                    break
                } else if (l.startsWith("PBRP:")) {
                    detectedName = "PBRP"
                    detectedBy = Lang.string(R.string.ui_property_ro_pbrp_version)
                    break
                } else if (l.startsWith("TWRP:")) {
                    detectedName = "TWRP"
                    detectedBy = Lang.string(R.string.ui_property_ro_twrp_version)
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
                    detectedBy = Lang.string(R.string.ui_partition_signature, part)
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
            if (detectedName.isNotEmpty()) detectedBy = Lang.string(R.string.ui_recovery_log)
        }

        if (detectedName.isEmpty()) {
            detectedName = Lang.string(R.string.ui_no_custom_recovery_stock)
            detectedBy = Lang.string(R.string.ui_no_recovery_signature_detected)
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
            detectedBy = detectedBy.ifEmpty { "Default" },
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
                        recoveryType = Lang.string(R.string.ui_standard_backup),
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