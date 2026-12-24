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
        onNavigate(5)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.t("Home", "Beranda"),
                subtitle = Lang.t("Device status and main actions", "Status perangkat dan aksi utama"),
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
                                .ifBlank { Lang.t("Reading device...", "Membaca perangkat...") },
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
                                    Lang.t("Non-A/B", "Non-A/B")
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
                            null -> Lang.t("Check root", "Periksa root")
                            true -> Lang.t("Root active", "Root aktif")
                            false -> Lang.t("Root not active", "Root tidak aktif")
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
                    label = Lang.t("Root", "Root"),
                    value = device.rootLabel,
                    valueColor = if (rootOk) StatusOk else MaterialTheme.colorScheme.onSurface
                )
                KeyValueRow(
                    label = Lang.t("Kernel", "Kernel"),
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
                        text = Lang.t("Flash image", "Tulis image"),
                        onClick = { onNavigate(1) },
                        icon = FlashIcon,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryAction(
                        text = Lang.t("Refresh", "Muat ulang"),
                        onClick = { controller.refreshDevice() },
                        icon = Icons.Outlined.Refresh,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Panel {
                PanelHeader(title = Lang.t("Quick actions", "Aksi cepat"))
                Spacer(Modifier.height(2.dp))
                NavRow(
                    title = Lang.t("Image & AnyKernel", "Tulis image & AnyKernel"),
                    subtitle = Lang.t(
                        "Write .img, install AnyKernel ZIP, run queue and profiles",
                        "Tulis file .img, pasang ZIP AnyKernel, jalankan antrean dan profil"
                    ),
                    icon = FlashIcon,
                    onClick = { onNavigate(1) }
                )
                HorizontalRule()
                NavRow(
                    title = Lang.t("Backup & restore", "Backup & pemulihan"),
                    subtitle = Lang.t(
                        "Recovery backups, partition backup and restore",
                        "Backup recovery, backup partisi, dan pemulihan"
                    ),
                    icon = BackupIcon,
                    onClick = { onNavigate(2) }
                )
                HorizontalRule()
                NavRow(
                    title = Lang.t("Patch boot & AVB", "Patch boot & AVB"),
                    subtitle = Lang.t(
                        "Fstab patch, KernelSU inject, vbmeta, AVB footer",
                        "Patch fstab, sisipkan KernelSU, vbmeta, footer AVB"
                    ),
                    icon = ShieldIcon,
                    onClick = { openTool(ToolPage.ROOT_BOOT) }
                )
                HorizontalRule()
                NavRow(
                    title = Lang.t("Inspect files & hashes", "Periksa file & hash"),
                    subtitle = Lang.t(
                        "ZIP contents, boot image info, SHA/MD5 checksums",
                        "Isi ZIP, info image boot, checksum SHA/MD5"
                    ),
                    icon = InspectIcon,
                    onClick = { openTool(ToolPage.INSPECT) }
                )
            }
        }

        item {
            Panel {
                PanelHeader(
                    title = Lang.t("Root & security", "Root & keamanan"),
                    trailing = {
                        StatusChip(
                            text = if (controller.watchdogActive) {
                                Lang.t("Watchdog active", "Watchdog aktif")
                            } else {
                                Lang.t("Watchdog off", "Watchdog nonaktif")
                            },
                            color = if (controller.watchdogActive) StatusWarn else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
                Spacer(Modifier.height(4.dp))
                KeyValueRow(
                    label = Lang.t("Root solution", "Solusi root"),
                    value = rootDetail?.let { "${it.solution} ${it.version}".trim() }.orEmpty().ifBlank { "-" }
                )
                KeyValueRow(
                    label = Lang.t("Modules", "Modul"),
                    value = rootDetail?.modules?.takeIf { it.isNotEmpty() }?.joinToString(", ")
                        ?: Lang.t("none", "tidak ada")
                )
                if (controller.verity.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    SectionLabel(Lang.t("Verity & encryption", "Verity & enkripsi"))
                    Spacer(Modifier.height(2.dp))
                    for ((key, value) in controller.verity) {
                        KeyValueRow(label = key, value = value.ifBlank { "-" }, mono = true)
                    }
                } else {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = Lang.t(
                            "Verity and encryption properties are not available yet.",
                            "Info verity dan enkripsi belum tersedia."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Panel {
                PanelHeader(title = Lang.t("Device details", "Detail perangkat"))
                Spacer(Modifier.height(4.dp))
                KeyValueRow(Lang.t("Build", "Build"), device.build.ifBlank { "-" }, mono = true)
                KeyValueRow(Lang.t("ABI", "ABI"), device.abi.ifBlank { "-" }, mono = true)
                KeyValueRow(
                    Lang.t("Partition path", "Lokasi partisi"),
                    device.partDir.ifBlank { "-" },
                    mono = true
                )
            }
        }

        item {
            Panel {
                PanelHeader(title = Lang.t("Recovery & maintenance", "Recovery & perawatan"))
                Spacer(Modifier.height(4.dp))
                KeyValueRow(
                    label = Lang.t("Recovery", "Recovery"),
                    value = recovery?.name ?: "—"
                )
                KeyValueRow(
                    label = Lang.t("Detection source", "Sumber deteksi"),
                    value = recovery?.detectedBy ?: "-"
                )
                KeyValueRow(
                    label = Lang.t("Backup folder", "Folder backup"),
                    value = recovery?.let { info ->
                        if (info.isCustomRecovery) "${info.baseDir}/${info.serial}/" else "${info.baseDir}/"
                    } ?: "-",
                    mono = true
                )
                KeyValueRow(
                    label = Lang.t("Backups / history", "Backup / riwayat"),
                    value = "${controller.recoveryBackups.size} / ${controller.history.size}"
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SecondaryAction(
                        text = Lang.t("Export diagnostics", "Ekspor diagnostik"),
                        onClick = { controller.exportDiagnostics() },
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryAction(
                        text = Lang.t("Clear cache", "Hapus cache"),
                        onClick = { controller.clearTempCache() },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                DangerAction(
                    text = Lang.t("Reboot device", "Mulai ulang perangkat"),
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
            title = Lang.t("Reboot device?", "Mulai ulang perangkat?"),
            message = Lang.t(
                "Make sure every flash or backup operation has finished before rebooting.",
                "Pastikan semua proses flash atau backup sudah selesai sebelum memulai ulang perangkat."
            ),
            confirmLabel = Lang.t("Reboot now", "Mulai ulang sekarang"),
            onConfirm = {
                showReboot = false
                controller.rebootDevice()
            },
            onDismiss = { showReboot = false },
            danger = true
        )
    }
}
