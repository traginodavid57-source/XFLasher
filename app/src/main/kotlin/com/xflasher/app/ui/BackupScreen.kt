package com.xflasher.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xflasher.app.AppController
import com.xflasher.app.BackupEntry
import com.xflasher.app.BackupSection
import com.xflasher.app.FlashManager
import com.xflasher.app.Lang
import com.xflasher.app.R
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun BackupScreen(controller: AppController) {
    val scope = rememberCoroutineScope()
    var restoreTarget by remember { mutableStateOf<BackupEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<BackupEntry?>(null) }
    var enginePartition by remember { mutableStateOf("boot") }
    var engineCompress by remember { mutableStateOf(false) }
    var restorePartition by remember { mutableStateOf("boot") }
    var restoreFile by remember { mutableStateOf<File?>(null) }
    var restoreSha by remember { mutableStateOf("") }
    var restoreForce by remember { mutableStateOf(false) }

    val restoreFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val file = controller.importUri(uri, "restore_backup.img")
                if (file != null) {
                    restoreFile = file
                } else {
                    controller.message = Lang.t("Could not read backup file", "Gagal membaca file backup", "Não foi possível ler o arquivo de backup")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.string(R.string.v2_backup_restore),
                subtitle = Lang.string(R.string.v2_recovery_backups_and_partition_image_backup_restore)
            )
        }

        item {
            MuiTabRow {
                MuiTab(
                    text = Lang.t("Recovery", "Recovery", "Recovery"),
                    selected = controller.backupSection == BackupSection.RECOVERY,
                    onClick = { controller.backupSection = BackupSection.RECOVERY },
                    modifier = Modifier.weight(1f)
                )
                MuiTab(
                    text = Lang.t("Partition files", "File partisi", "Arquivos de partições"),
                    selected = controller.backupSection == BackupSection.ENGINE,
                    onClick = { controller.backupSection = BackupSection.ENGINE },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (controller.backupSection == BackupSection.RECOVERY) {
            item {
                Panel {
                    val info = controller.recoveryInfo
                    PanelHeader(
                        title = Lang.string(R.string.v2_recovery_status),
                        trailing = {
                            when {
                                controller.recoveryLoading -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                }
                                info != null -> {
                                    StatusChip(
                                        text = if (info.isCustomRecovery) {
                                            Lang.string(R.string.v2_custom_recovery)
                                        } else {
                                            Lang.string(R.string.v2_stock_recovery)
                                        },
                                        color = if (info.isCustomRecovery) StatusOk else StatusWarn
                                    )
                                }
                            }
                        }
                    )
                    Spacer(Modifier.height(6.dp))
                    if (info == null) {
                        Text(
                            text = Lang.string(
                                if (controller.recoveryLoading) R.string.ui_detecting_recovery
                                else R.string.v2_root_not_active
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        KeyValueRow(Lang.t("Recovery", "Recovery", "Recovery"), info.name)
                        KeyValueRow(Lang.string(R.string.v2_detection_source), info.detectedBy)
                        KeyValueRow(Lang.t("Serial", "Serial", "Número de série"), info.serial, mono = true)
                        KeyValueRow(
                            Lang.string(R.string.v2_backup_folder),
                            if (info.isCustomRecovery) "${info.baseDir}/${info.serial}/" else "${info.baseDir}/",
                            mono = true
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    SecondaryAction(
                        text = Lang.t("Re-detect recovery & load backups", "Deteksi ulang & muat backup", "Detectar recovery novamente e carregar backups"),
                        onClick = { controller.refreshRecovery() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Panel {
                    PanelHeader(title = Lang.string(R.string.v2_create_recovery_backup))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = Lang.t("Saved as .emmc.win for custom recovery or .img for stock recovery, with SHA256 checksum and partition metadata.", "Disimpan sebagai .emmc.win untuk custom recovery atau .img untuk recovery bawaan, lengkap dengan checksum SHA256 dan metadata partisi.", "Salvo como .emmc.win para recovery personalizado ou .img para recovery original, com checksum SHA256 e metadados da partição."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (part in FlashManager.backupPartitions) {
                            CheckRow(
                                title = part,
                                checked = part in controller.selectedRecoveryParts,
                                onCheckedChange = { checked -> controller.toggleRecoveryPartition(part, checked) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    PrimaryAction(
                        text = Lang.t("Start backup", "Mulai backup", "Iniciar backup"),
                        onClick = { controller.startRecoveryBackup() },
                        enabled = controller.recoveryInfo != null && controller.selectedRecoveryParts.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionLabel(Lang.string(R.string.v2_saved_recovery_backups))
                    if (controller.recoveryBackups.isNotEmpty()) {
                        StatusChip(
                            text = "${controller.recoveryBackups.size}",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (controller.recoveryBackups.isEmpty()) {
                item {
                    Panel {
                        EmptyState(
                            title = Lang.string(R.string.v2_no_backups_yet),
                            body = Lang.t("Backups created by XFLasher or your recovery will appear here.", "Backup dari XFLasher atau recovery akan muncul di sini.", "Os backups criados pelo XFlasher ou pelo recovery aparecerão aqui.")
                        )
                    }
                }
            } else {
                items(controller.recoveryBackups, key = { it.fullPath }) { backup ->
                    Panel {
                        Text(
                            text = backup.folderName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        KeyValueRow(
                            label = Lang.string(R.string.ui_type),
                            value = backup.recoveryType
                        )
                        KeyValueRow(
                            label = Lang.string(R.string.home_partitions),
                            value = backup.partitions.joinToString(", ").ifEmpty { Lang.string(R.string.v2_none) },
                            mono = true
                        )
                        KeyValueRow(
                            label = Lang.string(R.string.ui_path_detail),
                            value = backup.fullPath,
                            mono = true
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SecondaryAction(
                                text = Lang.string(R.string.v2_restore),
                                onClick = { restoreTarget = backup },
                                enabled = backup.partitions.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            )
                            DangerAction(
                                text = Lang.string(R.string.v2_delete),
                                onClick = { deleteTarget = backup },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        } else {
            item {
                Panel {
                    PanelHeader(title = Lang.string(R.string.v2_backup_partition_to_file))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = Lang.t("Saves a partition to /sdcard/XFLasher_Backups with optional gzip compression and a SHA256 checksum file.", "Menyimpan partisi ke /sdcard/XFLasher_Backups dengan kompresi gzip opsional dan file checksum SHA256.", "Salva uma partição em /sdcard/XFLasher_Backups com compactação gzip opcional e um arquivo de checksum SHA256."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    XFTextField(
                        value = enginePartition,
                        onValueChange = { enginePartition = it },
                        label = Lang.t("Partition name", "Nama partisi", "Nome da partição"),
                        placeholder = "boot / init_boot / vendor_boot"
                    )
                    SwitchRow(
                        title = Lang.string(R.string.v2_compress_with_gzip),
                        subtitle = Lang.t("Saves space; keeps raw .img when disabled", "Menghemat ruang; simpan .img apa adanya jika dimatikan", "Economiza espaço; mantém o .img bruto quando desativado"),
                        checked = engineCompress,
                        onCheckedChange = { engineCompress = it }
                    )
                    Spacer(Modifier.height(6.dp))
                    PrimaryAction(
                        text = Lang.t("Start partition backup", "Mulai backup partisi", "Iniciar backup da partição"),
                        onClick = { controller.startEngineBackup(enginePartition, engineCompress) },
                        enabled = enginePartition.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Panel {
                    PanelHeader(title = Lang.string(R.string.v2_restore_from_backup_file))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = Lang.t("Restores an .img or .img.gz backup with header, size, and optional checksum validation.", "Memulihkan file .img atau .img.gz dengan validasi header, ukuran, dan checksum opsional.", "Restaura um backup .img ou .img.gz com validação de cabeçalho, tamanho e checksum opcional."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    val file = restoreFile
                    if (file != null) {
                        KeyValueRow(Lang.string(R.string.v2_backup_file), file.name, mono = true)
                        KeyValueRow(Lang.string(R.string.v2_size), formatBytes(file.length()))
                        Spacer(Modifier.height(4.dp))
                    }
                    SecondaryAction(
                        text = Lang.t("Select backup file", "Pilih file backup", "Selecionar arquivo de backup"),
                        onClick = { restoreFilePicker.launch("*/*") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    XFTextField(
                        value = restorePartition,
                        onValueChange = { restorePartition = it },
                        label = Lang.string(R.string.v2_target_partition),
                        placeholder = "boot / init_boot / vendor_boot"
                    )
                    Spacer(Modifier.height(6.dp))
                    XFTextField(
                        value = restoreSha,
                        onValueChange = { restoreSha = it },
                        label = Lang.t("Expected SHA256 (optional)", "SHA256 pembanding (opsional)", "SHA256 esperado (opcional)")
                    )
                    SwitchRow(
                        title = Lang.string(R.string.v2_force_restore),
                        subtitle = Lang.t("Ignore checksum mismatch and partition size limit", "Lewati cek checksum dan batas ukuran partisi", "Ignorar divergência de checksum e limite de tamanho da partição"),
                        checked = restoreForce,
                        onCheckedChange = { restoreForce = it }
                    )
                    Spacer(Modifier.height(6.dp))
                    ConfirmedAction(
                            text = Lang.string(R.string.v2_restore_backup),
                            message = Lang.string(R.string.v2_restore_warn) + "\n" + restorePartition + " · " + restoreFile?.name.orEmpty(),
                            onClick = {
                            val f = restoreFile
                            if (f != null) {
                                controller.startEngineRestore(
                                    file = f,
                                    partition = restorePartition,
                                    expectedSha = restoreSha.trim().takeIf { it.isNotEmpty() },
                                    force = restoreForce
                                )
                            }
                        },
                        enabled = restoreFile != null && restorePartition.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    val toRestore = restoreTarget
    if (toRestore != null) {
        ConfirmDialog(
            title = Lang.string(R.string.v2_restore_this_backup_question),
            message = Lang.t(
                "Backup: ${toRestore.folderName}\nPartitions: ${toRestore.partitions.joinToString(", ")}\nPath: ${toRestore.fullPath}\n\nThis writes the saved partitions back to the device.",
                "Backup: ${toRestore.folderName}\nPartisi: ${toRestore.partitions.joinToString(", ")}\nLokasi: ${toRestore.fullPath}\n\nTindakan ini menulis ulang partisi yang tersimpan ke perangkat."
            ),
            confirmLabel = Lang.t("Restore now", "Pulihkan sekarang", "Restaurar agora"),
            onConfirm = {
                restoreTarget = null
                controller.restoreRecoveryBackup(toRestore)
            },
            onDismiss = { restoreTarget = null },
            danger = true
        )
    }

    val toDelete = deleteTarget
    if (toDelete != null) {
        ConfirmDialog(
            title = Lang.string(R.string.v2_delete_backup_question),
            message = Lang.t("This removes ${toDelete.folderName} from ${toDelete.fullPath}. The action cannot be undone.", "Menghapus ${toDelete.folderName} dari ${toDelete.fullPath}. Tindakan ini tidak dapat dibatalkan.", "Isso remove ${toDelete.folderName} de ${toDelete.fullPath}. A ação não pode ser desfeita."),
            confirmLabel = Lang.string(R.string.v2_delete),
            onConfirm = {
                deleteTarget = null
                controller.deleteRecoveryBackup(toDelete)
            },
            onDismiss = { deleteTarget = null },
            danger = true
        )
    }
}
