package com.xflasher.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.xflasher.app.AppController
import com.xflasher.app.FlashSection
import com.xflasher.app.Lang
import com.xflasher.app.core.HeaderSanity
import kotlinx.coroutines.launch

@Composable
fun FlashScreen(controller: AppController) {
    val scope = rememberCoroutineScope()
    var showPartitionPicker by remember { mutableStateOf(false) }
    var showConfirmImage by remember { mutableStateOf(false) }
    var showConfirmZip by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("") }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val file = controller.importUri(uri, "input_image")
                if (file != null) {
                    controller.selectImage(file)
                } else {
                    controller.message = Lang.t("Could not read selected file", "Gagal membaca file yang dipilih")
                }
            }
        }
    }

    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val file = controller.importUri(uri, "anykernel")
                if (file != null) {
                    controller.selectZip(file)
                } else {
                    controller.message = Lang.t("Could not read selected file", "Gagal membaca file yang dipilih")
                }
            }
        }
    }

    val profilePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val file = controller.importUri(uri, "profile.xfl")
                if (file != null) controller.importProfileFromFile(file)
                else controller.message = Lang.t("Could not read profile file", "Gagal membaca file profil")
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
                title = Lang.t("Flash", "Flash"),
                subtitle = Lang.t(
                    "Write partition images and install AnyKernel packages",
                    "Tulis image ke partisi dan pasang paket AnyKernel"
                )
            )
        }

        item {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MuiTab(
                        text = Lang.t("Image", "Image"),
                        selected = controller.flashSection == FlashSection.IMAGE,
                        onClick = { controller.flashSection = FlashSection.IMAGE }
                    )
                    MuiTab(
                        text = Lang.t("AnyKernel", "AnyKernel"),
                        selected = controller.flashSection == FlashSection.ZIP,
                        onClick = { controller.flashSection = FlashSection.ZIP }
                    )
                    MuiTab(
                        text = Lang.t("Queue", "Antrean"),
                        selected = controller.flashSection == FlashSection.QUEUE,
                        onClick = { controller.flashSection = FlashSection.QUEUE },
                        badge = controller.queue.size.takeIf { it > 0 }?.toString()
                    )
                    MuiTab(
                        text = Lang.t("Profiles", "Profil"),
                        selected = controller.flashSection == FlashSection.PROFILES,
                        onClick = { controller.flashSection = FlashSection.PROFILES }
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        when (controller.flashSection) {
            FlashSection.IMAGE -> {
                item {
                    Panel {
                        PanelHeader(title = Lang.t("File & target", "Berkas & partisi tujuan"))
                        Spacer(Modifier.height(8.dp))
                        val file = controller.selectedImage
                        SectionLabel(Lang.t("Source image", "Image sumber"))
                        if (file == null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = Lang.t("No .img file selected yet.", "Belum ada file .img dipilih."),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Spacer(Modifier.height(2.dp))
                            KeyValueRow(Lang.t("File", "File"), file.name, mono = true)
                            KeyValueRow(Lang.t("Size", "Ukuran"), formatBytes(file.length()))
                            KeyValueRow(
                                Lang.t("Detected header", "Header dikenali"),
                                controller.detectedImageHeader.ifBlank { "-" },
                                mono = true
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        SecondaryAction(
                            text = Lang.t("Select .img file", "Pilih file .img"),
                            onClick = { imagePicker.launch("*/*") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        HorizontalRule()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SectionLabel(Lang.t("Target partition", "Partisi tujuan"))
                            if (controller.selectedPartition.isNotBlank()) {
                                StatusChip(
                                    text = controller.selectedPartition.uppercase(),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = controller.selectedPartition.ifBlank {
                                Lang.t("No target partition selected.", "Belum ada partisi tujuan dipilih.")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(Modifier.height(8.dp))
                        SecondaryAction(
                            text = Lang.t("Choose partition", "Pilih partisi"),
                            onClick = { showPartitionPicker = true },
                            modifier = Modifier.fillMaxWidth()
                        )

                        val partition = controller.selectedPartition.trim()
                        if (file != null && partition.isNotEmpty()) {
                            val sanity = remember(file, partition) { HeaderSanity.check(file, partition) }
                            Spacer(Modifier.height(10.dp))
                            Notice(
                                text = sanity.message,
                                color = if (sanity.ok) StatusOk else StatusWarn
                            )
                            if (!sanity.ok) {
                                SwitchRow(
                                    title = Lang.t(
                                        "Force header mismatch",
                                        "Paksa tulis walau header tidak cocok"
                                    ),
                                    subtitle = Lang.t(
                                        "Only enable if you are sure this image belongs to the device",
                                        "Aktifkan hanya jika yakin image ini untuk perangkat tersebut"
                                    ),
                                    checked = controller.optForceHeader,
                                    onCheckedChange = { controller.optForceHeader = it }
                                )
                            }
                        }
                    }
                }

                item {
                    Panel {
                        PanelHeader(title = Lang.t("Flash options", "Opsi flash"))
                        Spacer(Modifier.height(2.dp))
                        SwitchRow(
                            title = Lang.t("Verify after write", "Verifikasi setelah ditulis"),
                            subtitle = Lang.t("Read back and compare SHA256", "Baca ulang dan bandingkan SHA256"),
                            checked = controller.optVerify,
                            onCheckedChange = { controller.optVerify = it }
                        )
                        SwitchRow(
                            title = Lang.t("Auto-backup before flash", "Backup otomatis sebelum menulis"),
                            subtitle = Lang.t(
                                "Save current partition contents to /sdcard/XFLasher_auto_backups",
                                "Simpan isi partisi saat ini ke /sdcard/XFLasher_auto_backups"
                            ),
                            checked = controller.optAutoBackup,
                            onCheckedChange = { controller.optAutoBackup = it }
                        )
                        SwitchRow(
                            title = Lang.t("Expand sparse image", "Uraikan sparse image"),
                            subtitle = Lang.t(
                                "Convert sparse image to its full size before writing",
                                "Ubah sparse image ke ukuran penuh sebelum ditulis"
                            ),
                            checked = controller.optSparse,
                            onCheckedChange = { controller.optSparse = it }
                        )
                        SwitchRow(
                            title = Lang.t("Decompress source", "Ekstrak file terkompresi"),
                            subtitle = Lang.t("Supports gzip, lz4, zstd, xz, bzip2", "Mendukung gzip, lz4, zstd, xz, bzip2"),
                            checked = controller.optDecompress,
                            onCheckedChange = { controller.optDecompress = it }
                        )
                        SwitchRow(
                            title = Lang.t("Target inactive slot", "Tulis ke slot nonaktif"),
                            subtitle = Lang.t("Write image to the other A/B slot", "Tulis image ke slot A/B lainnya"),
                            checked = controller.optInactiveSlot,
                            onCheckedChange = { controller.optInactiveSlot = it }
                        )
                        SwitchRow(
                            title = Lang.t("Force oversize write", "Paksa tulis walau terlalu besar"),
                            subtitle = Lang.t(
                                "Ignore partition size limit (advanced)",
                                "Abaikan batas ukuran partisi (lanjutan)"
                            ),
                            checked = controller.optForceOversize,
                            onCheckedChange = { controller.optForceOversize = it }
                        )
                    }
                }

                item {
                    Panel {
                        PanelHeader(title = Lang.t("Run", "Jalankan"))
                        Spacer(Modifier.height(8.dp))
                        val partition = controller.selectedPartition.trim()
                        val ready = controller.selectedImage != null && partition.isNotBlank()
                        PrimaryAction(
                            text = if (partition.isNotBlank()) {
                                Lang.t("Write to ${partition.uppercase()}", "Tulis ke ${partition.uppercase()}")
                            } else {
                                Lang.t("Write image", "Tulis image")
                            },
                            onClick = { showConfirmImage = true },
                            enabled = ready,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        SecondaryAction(
                            text = Lang.t("Simulate without writing", "Simulasi tanpa menulis"),
                            onClick = { controller.startFlashImage(true) },
                            enabled = ready,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        SecondaryAction(
                            text = Lang.t("Add to queue", "Tambah ke antrean"),
                            onClick = { controller.addCurrentSelectionToQueue("auto", headerCheck = true) },
                            enabled = ready,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = Lang.t(
                                "Simulation only checks the image and target partition without writing or changing anything.",
                                "Mode simulasi tanpa menulis hanya memeriksa image dan partisi tujuan tanpa mengubah apa pun."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            FlashSection.ZIP -> {
                item {
                    Panel {
                        PanelHeader(title = Lang.t("AnyKernel package", "Paket AnyKernel"))
                        Spacer(Modifier.height(8.dp))
                        val file = controller.selectedZip
                        if (file == null) {
                            Text(
                                text = Lang.t("No .zip file selected yet.", "Belum ada file .zip dipilih."),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            KeyValueRow(Lang.t("File", "File"), file.name, mono = true)
                            KeyValueRow(Lang.t("Size", "Ukuran"), formatBytes(file.length()))
                            KeyValueRow(Lang.t("Entries", "Jumlah entri"), controller.zipEntryCount.toString())
                            if (controller.zipEntryCount > 0) {
                                Spacer(Modifier.height(6.dp))
                                StatusChip(
                                    text = if (controller.zipIsAnyKernel) {
                                        Lang.t("AnyKernel3 detected", "AnyKernel3 terdeteksi")
                                    } else {
                                        Lang.t("update-binary not found", "update-binary tidak ditemukan")
                                    },
                                    color = if (controller.zipIsAnyKernel) StatusOk else StatusWarn
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        SecondaryAction(
                            text = Lang.t("Select .zip file", "Pilih file .zip"),
                            onClick = { zipPicker.launch("*/*") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item {
                    Panel {
                        Notice(
                            text = Lang.t(
                                "AnyKernel3 runs its own update-binary script as root and decides the target partition automatically.",
                                "AnyKernel3 menjalankan skrip update-binary sendiri sebagai root dan memilih partisi tujuan secara otomatis."
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(10.dp))
                        PrimaryAction(
                            text = Lang.t("Install AnyKernel", "Pasang AnyKernel"),
                            onClick = { showConfirmZip = true },
                            enabled = controller.selectedZip != null,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            FlashSection.QUEUE -> {
                item {
                    Panel {
                        PanelHeader(
                            title = Lang.t("Flash queue", "Antrean flash"),
                            trailing = {
                                StatusChip(
                                    text = "${controller.queue.size}",
                                    color = if (controller.queue.isEmpty()) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                        )
                        Spacer(Modifier.height(6.dp))
                        if (controller.queue.isEmpty()) {
                            EmptyState(
                                title = Lang.t("Queue is empty", "Antrean kosong"),
                                body = Lang.t(
                                    "Add an image and target partition from the Image tab to prepare several writes at once.",
                                    "Tambahkan image dan partisi tujuan dari tab Image untuk menyiapkan beberapa penulisan sekaligus."
                                ),
                                actionLabel = Lang.t("Open Image tab", "Buka tab Image"),
                                onAction = { controller.flashSection = FlashSection.IMAGE }
                            )
                        } else {
                            Column {
                                controller.queue.forEachIndexed { index, item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${java.io.File(item.filePath).name}  →  ${item.partition}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            val slotLabel = when (item.slotPolicy.lowercase()) {
                                                "inactive" -> Lang.t("inactive slot", "slot nonaktif")
                                                "auto" -> Lang.t("auto slot", "slot otomatis")
                                                else -> item.slotPolicy
                                            }
                                            Text(
                                                text = "${Lang.t("Slot", "Slot")}: $slotLabel  ·  ${Lang.t("Header check", "Cek header")}: ${if (item.headerCheck) Lang.t("yes", "ya") else Lang.t("no", "tidak")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        val statusColor = when (item.status) {
                                            "success" -> StatusOk
                                            "failed" -> StatusDanger
                                            "running" -> StatusWarn
                                            else -> MaterialTheme.colorScheme.primary
                                        }
                                        StatusChip(text = item.status, color = statusColor)
                                        IconButton(
                                            onClick = { controller.removeQueueItem(item.id) },
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Delete,
                                                contentDescription = Lang.t("Remove", "Hapus"),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (index != controller.queue.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                if (controller.queueValidation.isNotBlank() || controller.queueValidating) {
                    item {
                        Panel {
                            PanelHeader(title = Lang.t("Validation", "Hasil pemeriksaan"))
                            Spacer(Modifier.height(6.dp))
                            if (controller.queueValidating) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(4.dp),
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            if (controller.queueValidation.isNotBlank()) {
                                MonoBlock(text = controller.queueValidation, maxHeight = 180)
                            }
                        }
                    }
                }

                item {
                    Panel {
                        PanelHeader(title = Lang.t("Run queue", "Jalankan antrean"))
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SecondaryAction(
                                text = Lang.t("Validate", "Periksa"),
                                onClick = { controller.validateQueue() },
                                enabled = controller.queue.isNotEmpty() && !controller.queueValidating,
                                modifier = Modifier.weight(1f)
                            )
                            DangerAction(
                                text = Lang.t("Clear", "Kosongkan"),
                                onClick = { controller.clearQueue() },
                                enabled = controller.queue.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        PrimaryAction(
                            text = Lang.t("Run queue", "Jalankan antrean"),
                            onClick = { controller.runQueue() },
                            enabled = controller.queue.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item {
                    Panel {
                        PanelHeader(title = Lang.t("Save queue as profile", "Simpan antrean sebagai profil"))
                        Spacer(Modifier.height(8.dp))
                        XFTextField(
                            value = profileName,
                            onValueChange = { profileName = it },
                            label = Lang.t("Profile name", "Nama profil")
                        )
                        Spacer(Modifier.height(8.dp))
                        SecondaryAction(
                            text = Lang.t("Save profile", "Simpan profil"),
                            onClick = {
                                controller.saveQueueAsProfile(profileName)
                                profileName = ""
                            },
                            enabled = controller.queue.isNotEmpty() && profileName.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            FlashSection.PROFILES -> {
                item {
                    Panel {
                        PanelHeader(title = Lang.t("Flash profiles", "Profil flash"))
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = Lang.t(
                                "A profile stores a list of image files, target partitions, and optional checksums.",
                                "Profil menyimpan daftar file image, partisi tujuan, dan checksum opsional."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        SecondaryAction(
                            text = Lang.t("Import .xfl profile", "Impor profil .xfl"),
                            onClick = { profilePicker.launch("*/*") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (controller.profiles.isEmpty()) {
                    item {
                        Panel {
                            EmptyState(
                                title = Lang.t("No profiles yet", "Belum ada profil"),
                                body = Lang.t(
                                    "Add files to the queue, then save them as a profile from the Queue tab.",
                                    "Tambahkan file ke antrean, lalu simpan sebagai profil dari tab Antrean."
                                )
                            )
                        }
                    }
                } else {
                    items(controller.profiles, key = { it.name }) { profile ->
                        Panel {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                StatusChip(
                                    text = "${profile.entries.size} ${Lang.t("entries", "entri")}",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = formatTime(profile.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                profile.entries.take(4).forEach { entry ->
                                    KeyValueRow(
                                        label = entry.partition,
                                        value = java.io.File(entry.filePath).name,
                                        mono = true
                                    )
                                }
                                if (profile.entries.size > 4) {
                                    Text(
                                        text = Lang.t(
                                            "+${profile.entries.size - 4} more",
                                            "+${profile.entries.size - 4} lainnya"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SecondaryAction(
                                    text = Lang.t("Load", "Muat"),
                                    onClick = { controller.loadProfileToQueue(profile) },
                                    modifier = Modifier.weight(1f)
                                )
                                SecondaryAction(
                                    text = Lang.t("Export", "Ekspor"),
                                    onClick = { controller.exportProfile(profile) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            DangerAction(
                                text = Lang.t("Delete profile", "Hapus profil"),
                                onClick = { controller.deleteProfile(profile) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPartitionPicker) {
        var customPartition by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPartitionPicker = false },
            shape = RoundedCornerShape(10.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = Lang.t("Select target partition", "Pilih partisi tujuan"),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column {
                    Text(
                        text = Lang.t(
                            "Detected partitions are listed first. You can also type a custom partition name.",
                            "Partisi yang terdeteksi ditampilkan paling atas. Kamu juga bisa mengetik nama partisi sendiri."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(controller.partitionItems) { item ->
                            ChoiceRow(
                                title = item.label,
                                selected = controller.selectedPartition == item.name,
                                onClick = {
                                    controller.selectedPartition = item.name
                                    showPartitionPicker = false
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    XFTextField(
                        value = customPartition,
                        onValueChange = { customPartition = it },
                        label = Lang.t("Custom partition name", "Nama partisi kustom")
                    )
                    Spacer(Modifier.height(8.dp))
                    SecondaryAction(
                        text = Lang.t("Use custom partition", "Pakai nama ini"),
                        onClick = {
                            controller.selectedPartition = customPartition.trim()
                            showPartitionPicker = false
                        },
                        enabled = customPartition.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPartitionPicker = false }) {
                    Text(Lang.t("Close", "Tutup"))
                }
            }
        )
    }

    if (showConfirmImage) {
        val file = controller.selectedImage
        val partition = controller.selectedPartition.trim()
        ConfirmDialog(
            title = Lang.t("Flash image to $partition?", "Tulis image ke $partition?"),
            message = Lang.t(
                "File: ${file?.name ?: "-"}\nSize: ${formatBytes(file?.length() ?: 0L)}\n\nMake sure the image matches this device and partition.",
                "File: ${file?.name ?: "-"}\nUkuran: ${formatBytes(file?.length() ?: 0L)}\n\nPastikan image sesuai dengan perangkat dan partisi tujuan."
            ),
            confirmLabel = Lang.t("Flash now", "Tulis sekarang"),
            onConfirm = {
                showConfirmImage = false
                controller.startFlashImage(false)
            },
            onDismiss = { showConfirmImage = false },
            danger = true
        )
    }

    if (showConfirmZip) {
        val file = controller.selectedZip
        ConfirmDialog(
            title = Lang.t("Install AnyKernel package?", "Pasang paket AnyKernel?"),
            message = Lang.t(
                "File: ${file?.name ?: "-"}\n\nThe update-binary script inside the ZIP will run as root and patch the target partition automatically.",
                "File: ${file?.name ?: "-"}\n\nSkrip update-binary di dalam ZIP akan dijalankan sebagai root dan memilih partisi tujuan secara otomatis."
            ),
            confirmLabel = Lang.t("Install now", "Pasang sekarang"),
            onConfirm = {
                showConfirmZip = false
                controller.startFlashAnyKernel()
            },
            onDismiss = { showConfirmZip = false },
            danger = true
        )
    }
}
