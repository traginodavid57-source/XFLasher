package com.xflasher.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xflasher.app.AppController
import com.xflasher.app.Lang
import com.xflasher.app.R
import com.xflasher.app.ToolPage

@Composable
fun HomeScreen(
    controller: AppController,
    onNavigate: (Int) -> Unit,
    onLanguage: () -> Unit
) {
    val device = controller.device
    val rootDetail = controller.rootDetail
    val recovery = controller.recoveryInfo
    var showReboot by remember { mutableStateOf(false) }

    fun openTool(page: ToolPage) {
        controller.toolPage = page
        onNavigate(3)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.string(R.string.v2_home),
                subtitle = Lang.string(R.string.v2_device_status_and_main_actions),
                actions = {
                    SecondaryAction(
                        text = Lang.getLanguage().uppercase(),
                        onClick = onLanguage
                    )
                }
            )
        }

        item {
            Panel {
                val rootOk = device.rootAvailable == true
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.foundation.layout.Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = listOf(device.manufacturer, device.model)
                                .filter { it.isNotBlank() }
                                .joinToString(" ")
                                .ifBlank { Lang.string(R.string.v2_reading_device) },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        val meta = buildList {
                            if (device.android.isNotBlank()) add("Android ${device.android}")
                            if (device.api > 0) add("API ${device.api}")
                            add(
                                if (device.rootAvailable != true) {
                                    "Slot —"
                                } else if (device.slot.isBlank()) {
                                    Lang.string(R.string.no_ab_slots)
                                } else {
                                    "Slot ${device.slot}"
                                }
                            )
                        }.joinToString("  ·  ")
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    StatusChip(
                        text = when (device.rootAvailable) {
                            null -> Lang.string(R.string.v2_check_root)
                            true -> Lang.string(R.string.v2_root_active)
                            false -> Lang.string(R.string.v2_root_not_active)
                        },
                        color = when (device.rootAvailable) {
                            null -> MaterialTheme.colorScheme.primary
                            true -> StatusOk
                            false -> StatusDanger
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                KeyValueRow(
                    label = Lang.t("Root", "Root", "Root"),
                    value = device.rootLabel,
                    valueColor = if (rootOk) StatusOk else MaterialTheme.colorScheme.onSurface
                )
                KeyValueRow(
                    label = Lang.t("Kernel", "Kernel", "Kernel"),
                    value = device.kernel.ifBlank { "-" },
                    mono = true
                )
                if (device.detection.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    MonoBlock(text = device.detection, maxHeight = 110)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PrimaryAction(
                        text = Lang.string(R.string.v2_flash_image),
                        onClick = { onNavigate(1) },
                        icon = FlashIcon,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryAction(
                        text = Lang.string(R.string.v2_refresh),
                        onClick = { controller.refreshDevice() },
                        icon = Icons.Outlined.Refresh,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Panel {
                PanelHeader(title = Lang.string(R.string.v2_quick_actions))
                Spacer(Modifier.height(2.dp))
                NavRow(
                    title = Lang.string(R.string.v2_image_anykernel),
                    subtitle = Lang.string(R.string.v2_write_img_install_anykernel_zip_run_queue_and_profiles),
                    icon = FlashIcon,
                    onClick = { onNavigate(1) }
                )
                HorizontalRule()
                NavRow(
                    title = Lang.string(R.string.v2_backup_restore),
                    subtitle = Lang.string(R.string.v2_recovery_backups_partition_backup_and_restore),
                    icon = BackupIcon,
                    onClick = { onNavigate(2) }
                )
                HorizontalRule()
                NavRow(
                    title = Lang.string(R.string.v2_patch_boot_avb),
                    subtitle = Lang.string(R.string.v2_fstab_patch_kernelsu_inject_vbmeta_avb_footer),
                    icon = ShieldIcon,
                    onClick = { openTool(ToolPage.ROOT_BOOT) }
                )
                HorizontalRule()
                NavRow(
                    title = Lang.string(R.string.v2_inspect_files_hashes),
                    subtitle = Lang.string(R.string.v2_zip_contents_boot_image_info_sha_md5_checksums),
                    icon = InspectIcon,
                    onClick = { openTool(ToolPage.INSPECT) }
                )
            }
        }

        item {
            Panel {
                PanelHeader(
                    title = Lang.string(R.string.v2_root_security),
                    trailing = {
                        StatusChip(
                            text = if (controller.watchdogActive) {
                                Lang.string(R.string.v2_watchdog_active)
                            } else {
                                Lang.string(R.string.v2_watchdog_off)
                            },
                            color = if (controller.watchdogActive) StatusWarn else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
                Spacer(Modifier.height(4.dp))
                KeyValueRow(
                    label = Lang.string(R.string.v2_root_solution),
                    value = rootDetail?.let { "${it.solution} ${it.version}".trim() }.orEmpty().ifBlank { "-" }
                )
                KeyValueRow(
                    label = Lang.string(R.string.v2_modules),
                    value = rootDetail?.modules?.takeIf { it.isNotEmpty() }?.joinToString(", ")
                        ?: Lang.string(R.string.v2_none)
                )
                if (controller.verity.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    SectionLabel(Lang.string(R.string.v2_verity_encryption))
                    Spacer(Modifier.height(2.dp))
                    for ((key, value) in controller.verity) {
                        KeyValueRow(label = key, value = value.ifBlank { "-" }, mono = true)
                    }
                } else {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = Lang.string(R.string.v2_verity_and_encryption_properties_are_not_available_yet),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Panel {
                PanelHeader(title = Lang.string(R.string.v2_device_details))
                Spacer(Modifier.height(4.dp))
                KeyValueRow(Lang.t("Build", "Build", "Compilação"), device.build.ifBlank { "-" }, mono = true)
                KeyValueRow(Lang.t("ABI", "ABI", "ABI"), device.abi.ifBlank { "-" }, mono = true)
                KeyValueRow(
                    Lang.string(R.string.v2_partition_path),
                    device.partDir.ifBlank { "-" },
                    mono = true
                )
            }
        }

        item {
            Panel {
                PanelHeader(title = Lang.string(R.string.v2_recovery_maintenance))
                Spacer(Modifier.height(4.dp))
                KeyValueRow(
                    label = Lang.t("Recovery", "Recovery", "Recovery"),
                    value = recovery?.name ?: "—"
                )
                KeyValueRow(
                    label = Lang.string(R.string.v2_detection_source),
                    value = recovery?.detectedBy ?: "-"
                )
                KeyValueRow(
                    label = Lang.string(R.string.v2_backup_folder),
                    value = recovery?.let { info ->
                        if (info.isCustomRecovery) "${info.baseDir}/${info.serial}/" else "${info.baseDir}/"
                    } ?: "-",
                    mono = true
                )
                KeyValueRow(
                    label = Lang.string(R.string.v2_backups_history),
                    value = "${controller.recoveryBackups.size} / ${controller.history.size}"
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SecondaryAction(
                        text = Lang.string(R.string.v2_export_diagnostics),
                        onClick = { controller.exportDiagnostics() },
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryAction(
                        text = Lang.string(R.string.v2_clear_cache),
                        onClick = { controller.clearTempCache() },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                DangerAction(
                    text = Lang.string(R.string.v2_reboot_device),
                    onClick = { showReboot = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Text(
                text = "XFLasher 2.0",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp, top = 2.dp)
            )
        }
    }

    if (showReboot) {
        ConfirmDialog(
            title = Lang.string(R.string.v2_reboot_device_question),
            message = Lang.string(R.string.v2_make_sure_every_flash_or_backup_operation_has_finished_),
            confirmLabel = Lang.string(R.string.v2_reboot_now),
            onConfirm = {
                showReboot = false
                controller.rebootDevice()
            },
            onDismiss = { showReboot = false },
            danger = true
        )
    }
}
