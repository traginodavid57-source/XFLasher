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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xflasher.app.AppController
import com.xflasher.app.Lang
import com.xflasher.app.ToolPage
import com.xflasher.app.core.AvbPatcher
import com.xflasher.app.core.FstabMode
import com.xflasher.app.core.RootPatcher
import com.xflasher.app.core.ScriptRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ToolsScreen(controller: AppController) {
    val page = controller.toolPage
    if (page == null || !controller.toolsExperimentalNoticeSeen) {
        ToolsHome(controller)
    } else {
        when (page) {
            ToolPage.ROOT_BOOT -> RootBootPage(controller)
            ToolPage.WATCHDOG -> WatchdogPage(controller)
            ToolPage.PARTITIONS -> PartitionsPage(controller)
            ToolPage.SUPER -> SuperPage(controller)
            ToolPage.SCRIPTS -> ScriptsPage(controller)
            ToolPage.INSPECT -> InspectPage(controller)
            ToolPage.HISTORY -> HistoryPage(controller)
            ToolPage.SETTINGS -> SettingsPage(controller)
        }
    }
}

private data class ToolEntry(
    val page: ToolPage,
    val icon: ImageVector,
    val titleEn: String,
    val titleId: String,
    val descEn: String,
    val descId: String
)

private data class ToolGroup(
    val labelEn: String,
    val labelId: String,
    val entries: List<ToolEntry>
)

private val toolGroups = listOf(
    ToolGroup(
        "Boot & partitions", "Boot & partisi",
        listOf(
            ToolEntry(
                ToolPage.ROOT_BOOT, ShieldIcon,
                "Boot & AVB patcher", "Patch boot & AVB",
                "Patch fstab, inject KernelSU, patch vbmeta, strip AVB footer",
                "Patch fstab, sisipkan KernelSU, patch vbmeta, hapus footer AVB"
            ),
            ToolEntry(
                ToolPage.WATCHDOG, WatchdogIcon,
                "Boot watchdog", "Watchdog boot",
                "Auto-restore a boot backup when Android fails to finish booting",
                "Pulihkan backup boot otomatis saat Android gagal selesai boot"
            ),
            ToolEntry(
                ToolPage.PARTITIONS, PartitionIcon,
                "Partitions & slots", "Partisi & slot",
                "Scan block partitions, copy slot data, and switch the active slot",
                "Pindai partisi blok, salin data slot, dan ganti slot aktif"
            ),
            ToolEntry(
                ToolPage.SUPER, InspectIcon,
                "Super / dynamic partitions", "Super / partisi dinamis",
                "lpdump, logical partitions, metadata backup, live resize, repack plan",
                "lpdump, partisi logis, backup metadata, ubah ukuran langsung, rencana pembuatan ulang"
            )
        )
    ),
    ToolGroup(
        "Analysis & scripts", "Analisis & skrip",
        listOf(
            ToolEntry(
                ToolPage.SCRIPTS, ScriptIcon,
                "JavaScript automation", "Otomasi JavaScript",
                "Run structured JavaScript automation with safe root helpers (xf)",
                "Jalankan otomasi JavaScript terstruktur dengan helper root aman (xf)"
            ),
            ToolEntry(
                ToolPage.INSPECT, InspectIcon,
                "Inspect files", "Periksa file",
                "ZIP contents, boot image & kernel info, SHA256 / MD5 checksums",
                "Isi ZIP, info image boot & kernel, checksum SHA256 / MD5"
            ),
            ToolEntry(
                ToolPage.HISTORY, HistoryIcon,
                "Flash history", "Riwayat flash",
                "Recent flash attempts, exit codes, and checksums",
                "Percobaan flash terakhir, kode keluar, dan checksum"
            )
        )
    ),
    ToolGroup(
        "System & preferences", "Sistem & preferensi",
        listOf(
            ToolEntry(
                ToolPage.SETTINGS, Icons.Outlined.Settings,
                "Settings & device check", "Pengaturan & cek perangkat",
                "Preferences, terminal font, tool availability, cache cleanup",
                "Preferensi, font terminal, ketersediaan tool, bersihkan cache"
            )
        )
    )
)

@Composable
private fun ToolsHome(controller: AppController) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    val groups = toolGroups.mapNotNull { group ->
        val entries = group.entries.filter { entry ->
            q.isEmpty() ||
                entry.titleEn.lowercase().contains(q) ||
                entry.titleId.lowercase().contains(q) ||
                entry.descEn.lowercase().contains(q) ||
                entry.descId.lowercase().contains(q)
        }
        if (entries.isEmpty()) null else group to entries
    }

    if (!controller.toolsExperimentalNoticeSeen) {
        AlertDialog(
            onDismissRequest = { controller.toolsExperimentalNoticeSeen = true },
            shape = RoundedCornerShape(10.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = Lang.t("Experimental tools", "Fitur eksperimental"),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = Lang.t(
                            "All features in the Tools menu are still experimental. They are provided for testing and advanced users, so some features may not work perfectly or may cause the device to fail to boot.",
                            "Semua fitur di menu Alat ini masih eksperimental. Fitur ini disediakan untuk pengujian dan pengguna lanjutan, jadi sebagian fitur mungkin belum berjalan sempurna atau membuat perangkat gagal menyala."
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = Lang.t(
                            "Before using them, make sure you have a backup of important data and the boot image, and understand each option you choose. Continue only if you accept the risk.",
                            "Sebelum memakainya, pastikan kamu sudah punya cadangan data penting dan image boot, serta pahami setiap pilihan yang dipilih. Lanjutkan hanya jika kamu siap menanggung risikonya."
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                PrimaryAction(
                    text = Lang.t("I understand", "Saya mengerti"),
                    onClick = { controller.toolsExperimentalNoticeSeen = true }
                )
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.t("Tools", "Alat"),
                subtitle = Lang.t(
                    "Advanced engine utilities grouped by task",
                    "Semua alat lanjutan, dikelompokkan sesuai tugas"
                )
            )
        }

        item {
            XFTextField(
                value = query,
                onValueChange = { query = it },
                label = Lang.t("Search tools", "Cari alat"),
                placeholder = Lang.t(
                    "e.g. partitions, hash, script",
                    "mis. partisi, hash, skrip"
                ),
                leadingIcon = Icons.Outlined.Search
            )
        }

        if (groups.isEmpty()) {
            item {
                Panel {
                    EmptyState(
                        title = Lang.t("No tools found", "Alat tidak ditemukan"),
                        body = Lang.t(
                            "Try another keyword such as partition, script, or hash.",
                            "Coba kata lain seperti partisi, skrip, atau hash."
                        )
                    )
                }
            }
        } else {
            groups.forEach { (group, entries) ->
                item {
                    SectionLabel(
                        text = Lang.t(group.labelEn, group.labelId),
                        modifier = Modifier.padding(top = 6.dp, start = 2.dp)
                    )
                }
                item {
                    Panel(padding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        entries.forEachIndexed { index, entry ->
                            NavRow(
                                title = Lang.t(entry.titleEn, entry.titleId),
                                subtitle = Lang.t(entry.descEn, entry.descId),
                                icon = entry.icon,
                                onClick = { controller.toolPage = entry.page }
                            )
                            if (index != entries.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RootBootPage(controller: AppController) {
    val scope = rememberCoroutineScope()
    var bootFile by remember { mutableStateOf<File?>(null) }
    var vbmetaFile by remember { mutableStateOf<File?>(null) }
    var footerFile by remember { mutableStateOf<File?>(null) }
    var rootDetect by remember { mutableStateOf("") }
    var vbmetaInfo by remember { mutableStateOf("") }
    var vbmetaValid by remember { mutableStateOf(false) }
    var vbmetaFlags by remember { mutableStateOf<Int?>(null) }
    var footerInfo by remember { mutableStateOf<com.xflasher.app.core.AvbFooterInfo?>(null) }
    var fstabMode by remember { mutableStateOf(FstabMode.PRESERVE) }
    var injectRoot by remember { mutableStateOf(false) }
    var zeroVbmeta by remember { mutableStateOf(false) }

    val bootPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val file = controller.importUri(uri, "boot_image.img")
                if (file != null) {
                    bootFile = file
                    rootDetect = withContext(Dispatchers.IO) { RootPatcher.detectRootInImage(file) }
                } else {
                    controller.message = Lang.t("Could not read boot image", "Gagal membaca boot image")
                }
            }
        }
    }

    val vbmetaPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val file = controller.importUri(uri, "vbmeta.img")
                if (file != null) {
                    vbmetaFile = file
                    val (isVb, flags) = withContext(Dispatchers.IO) {
                        AvbPatcher.isVbmeta(file) to AvbPatcher.readFlags(file)
                    }
                    vbmetaValid = isVb
                    vbmetaFlags = flags
                    vbmetaInfo = if (isVb) {
                        "vbmeta AVB0 · flag: ${flags?.let { "0x${it.toString(16)}" } ?: "-"}"
                    } else {
                        Lang.t("Not a vbmeta AVB0 image", "Bukan image vbmeta AVB0")
                    }
                } else {
                    controller.message = Lang.t("Could not read vbmeta image", "Gagal membaca image vbmeta")
                }
            }
        }
    }

    val footerPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val file = controller.importUri(uri, "boot_avb.img")
                if (file != null) {
                    footerFile = file
                    footerInfo = withContext(Dispatchers.IO) { AvbPatcher.detectFooter(file) }
                } else {
                    controller.message = Lang.t("Could not read boot image", "Gagal membaca image boot")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.t("Boot & AVB patcher", "Patch boot & AVB"),
                subtitle = Lang.t(
                    "Offline boot image, vbmeta, and AVB footer tools",
                    "Alat offline untuk image boot, vbmeta, dan footer AVB"
                ),
                onBack = { controller.toolPage = null }
            )
        }

        item {
            Notice(
                text = Lang.t(
                    "All tools work offline on a copy of the file. The original file is untouched. Results are saved automatically to /storage/emulated/0/XFLasher_outputs and are NOT flashed automatically; flash the saved file yourself.",
                    "Semua alat bekerja offline pada salinan file. File asli tidak diubah. Hasil otomatis disimpan ke /storage/emulated/0/XFLasher_outputs dan TIDAK ditulis otomatis ke partisi; tulis hasilnya sendiri secara manual."
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }

        item {
            Panel {
                PanelHeader(title = Lang.t("Patch boot image", "Patch image boot"))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Lang.t(
                        "Select a boot or init_boot image, choose one fstab change, then run the patch. The patched image is saved to XFLasher_outputs and can be flashed to the boot/init_boot partition. KernelSU injection needs the ksud tool available on this device.",
                        "Pilih image boot atau init_boot, pilih satu perubahan fstab, lalu jalankan patch. Image hasil patch disimpan ke XFLasher_outputs dan bisa ditulis ke partisi boot/init_boot. Penyisipan KernelSU membutuhkan tool ksud yang tersedia di perangkat ini."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val bf = bootFile
                if (bf != null) {
                    KeyValueRow(Lang.t("File", "File"), bf.name, mono = true)
                    KeyValueRow(Lang.t("Size", "Ukuran"), formatBytes(bf.length()))
                    KeyValueRow(
                        Lang.t("Root detected", "Root terdeteksi"),
                        rootDetect.ifBlank { "-" }
                    )
                } else {
                    Text(
                        text = Lang.t("Select a boot / init_boot image first.", "Pilih image boot / init_boot terlebih dahulu."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                SecondaryAction(
                    text = Lang.t("Select boot image", "Pilih image boot"),
                    onClick = { bootPicker.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                SectionLabel(Lang.t("Fstab mode (ramdisk)", "Mode fstab (ramdisk)"))
                Spacer(Modifier.height(2.dp))
                Text(
                    text = Lang.t(
                        "fstab inside the ramdisk controls whether Android forces encryption and verity checks at boot.",
                        "fstab di dalam ramdisk mengatur apakah Android memaksa enkripsi dan pemeriksaan verity saat boot."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FstabMode.values().forEach { mode ->
                    val title = when (mode) {
                        FstabMode.PRESERVE -> Lang.t("Preserve", "Tidak diubah")
                        FstabMode.KEEP_DECRYPTED -> Lang.t("Keep decrypted", "Tetap terdekripsi")
                        FstabMode.DISABLE_VERITY -> Lang.t("Disable verity", "Nonaktifkan verity")
                        FstabMode.KEEP_DECRYPTED_AND_DISABLE_VERITY -> Lang.t(
                            "Keep decrypted + disable verity",
                            "Tetap terdekripsi + nonaktifkan verity"
                        )
                    }
                    val subtitle = when (mode) {
                        FstabMode.PRESERVE -> Lang.t(
                            "Do not modify fstab (for KernelSU-only patch)",
                            "Tidak mengubah fstab (untuk patch KernelSU saja)"
                        )
                        FstabMode.KEEP_DECRYPTED -> Lang.t(
                            "Replace forceencrypt with encryptable so encryption is not forced",
                            "Ganti forceencrypt menjadi encryptable agar enkripsi tidak dipaksa"
                        )
                        FstabMode.DISABLE_VERITY -> Lang.t(
                            "Remove verify/avb flags so dm-verity is not enforced",
                            "Hapus flag verify/avb agar dm-verity tidak memeriksa integritas partisi"
                        )
                        FstabMode.KEEP_DECRYPTED_AND_DISABLE_VERITY -> Lang.t(
                            "Apply both fstab changes above",
                            "Terapkan kedua perubahan fstab di atas"
                        )
                    }
                    ChoiceRow(
                        title = title,
                        subtitle = subtitle,
                        selected = fstabMode == mode,
                        onClick = { fstabMode = mode }
                    )
                    Spacer(Modifier.height(6.dp))
                }
                SwitchRow(
                    title = Lang.t("Inject KernelSU", "Sisipkan KernelSU"),
                    subtitle = Lang.t(
                        "Runs ksud boot-patch to add KernelSU (does not install Magisk)",
                        "Menjalankan ksud boot-patch untuk menanam KernelSU (bukan Magisk)"
                    ),
                    checked = injectRoot,
                    onCheckedChange = { injectRoot = it }
                )
                Spacer(Modifier.height(8.dp))
                PrimaryAction(
                    text = Lang.t("Patch boot image", "Patch image boot"),
                    onClick = { bf?.let { controller.patchBoot(it, fstabMode, injectRoot) } },
                    enabled = bf != null && (fstabMode != FstabMode.PRESERVE || injectRoot),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Panel {
                PanelHeader(
                    title = Lang.t("Patch verity on vbmeta", "Patch verity pada vbmeta")
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Lang.t(
                        "What is vbmeta? It is a small verification image that checks whether the boot and system partitions are still original (AVB) and enforces dm-verity hash checks. This tool sets the disable-verity and disable-verification flags inside vbmeta.img, so the device can still boot after the boot/recovery/system partitions are modified. It does NOT install root and does NOT remove the separate AVB footer on boot images.",
                        "Apa itu vbmeta? Ini image verifikasi kecil yang memeriksa keaslian partisi boot dan sistem (AVB) serta memaksa pemeriksaan hash dm-verity. Alat ini menyalakan flag nonaktifkan-verity dan nonaktifkan-verifikasi di dalam vbmeta.img, agar perangkat tetap mau boot setelah partisi boot/recovery/sistem diubah. Ini TIDAK memasang root dan TIDAK menghapus footer AVB pada image boot."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Lang.t(
                        "Use this only on a vbmeta.img with an AVB0 header. Steps: select the file, run Patch vbmeta, then flash the saved result (vbmeta_patched_*.img in XFLasher_outputs) to the vbmeta partition.",
                        "Gunakan hanya untuk file vbmeta.img berheader AVB0. Langkah: pilih file, jalankan Patch vbmeta, lalu tulis hasil tersimpan (vbmeta_patched_*.img di XFLasher_outputs) ke partisi vbmeta."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val vf = vbmetaFile
                if (vf != null) {
                    KeyValueRow(Lang.t("File", "File"), vf.name, mono = true)
                    KeyValueRow(Lang.t("Size", "Ukuran"), formatBytes(vf.length()))
                    KeyValueRow(
                        Lang.t("Detection", "Deteksi"),
                        if (vbmetaValid) Lang.t("Valid vbmeta (AVB0)", "vbmeta valid (AVB0)") else Lang.t("Not vbmeta AVB0", "Bukan vbmeta AVB0"),
                        mono = false
                    )
                    if (vbmetaValid) {
                        val flags = vbmetaFlags ?: 0
                        val disabled = (flags and 0x03) == 0x03
                        KeyValueRow(Lang.t("Info", "Info"), vbmetaInfo.ifBlank { "-" }, mono = true)
                        KeyValueRow(
                            Lang.t("Verity state", "Status verity"),
                            if (disabled) Lang.t("Disabled", "Sudah nonaktif") else Lang.t("Enabled / partial", "Aktif / sebagian"),
                            mono = false
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                } else {
                    Text(
                        text = Lang.t("No vbmeta image selected.", "Belum ada image vbmeta dipilih."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                }
                SecondaryAction(
                    text = Lang.t("Select vbmeta image", "Pilih image vbmeta"),
                    onClick = { vbmetaPicker.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                PrimaryAction(
                    text = Lang.t("Patch vbmeta (disable verity)", "Patch vbmeta (nonaktifkan verity)"),
                    onClick = { vf?.let { controller.patchVbmetaDisableVerity(it) } },
                    enabled = vf != null && vbmetaValid,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Panel {
                PanelHeader(title = Lang.t("Remove AVB footer", "Hapus AVB footer"))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Lang.t(
                        "What is the AVB footer? It is AVB verification metadata (ending with the magic AVBf) stored at the end of a boot, recovery, or vendor_boot image. Some bootloaders reject modified images while this footer is still attached. This tool trims the footer/metadata back to the original image size; the kernel and ramdisk contents are not changed. Use it only on boot/recovery/vendor_boot images, never on vbmeta.img or a firmware ZIP.",
                        "Apa itu footer AVB? Ini metadata verifikasi AVB (berakhiran kode AVBf) di ujung image boot, recovery, atau vendor_boot. Sebagian bootloader menolak image yang sudah dimodifikasi selama footer ini masih menempel. Alat ini memotong footer/metadata kembali ke ukuran asli image; isi kernel dan ramdisk tidak diubah. Gunakan hanya untuk image boot/recovery/vendor_boot, jangan untuk vbmeta.img atau ZIP firmware."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val ff = footerFile
                if (ff != null) {
                    KeyValueRow(Lang.t("File", "File"), ff.name, mono = true)
                    KeyValueRow(Lang.t("Size", "Ukuran"), formatBytes(ff.length()))
                    val fi = footerInfo
                    if (fi != null) {
                        KeyValueRow(Lang.t("AVBf footer", "Footer AVBf"), Lang.t("Found", "Ditemukan"))
                        KeyValueRow(Lang.t("Original size", "Ukuran asli"), formatBytes(fi.originalImageSize))
                        KeyValueRow(Lang.t("Embedded vbmeta", "Vbmeta tertanam"), formatBytes(fi.vbmetaSize))
                    } else {
                        Spacer(Modifier.height(4.dp))
                        Notice(
                            text = Lang.t(
                                "No AVBf footer was found in this file. It may already be stripped or not an AVB-wrapped boot image.",
                                "Footer AVBf tidak ditemukan pada file ini. Mungkin sudah dihapus atau bukan image boot berbalut AVB."
                            ),
                            color = StatusWarn
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                } else {
                    Text(
                        text = Lang.t("No boot image selected for footer removal.", "Belum ada image boot dipilih untuk hapus footer."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                }
                SecondaryAction(
                    text = Lang.t("Select boot / recovery image", "Pilih image boot / recovery"),
                    onClick = { footerPicker.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                SwitchRow(
                    title = Lang.t("Zero embedded vbmeta block", "Kosongkan juga blok vbmeta tertanam"),
                    subtitle = Lang.t(
                        "Also zero any embedded vbmeta block that remains inside the image; enable only if the bootloader still rejects the stripped image",
                        "Kosongkan juga blok vbmeta yang masih tersisa di dalam image; aktifkan hanya bila bootloader masih menolak image yang sudah dihapus footer-nya"
                    ),
                    checked = zeroVbmeta,
                    onCheckedChange = { zeroVbmeta = it }
                )
                Spacer(Modifier.height(8.dp))
                PrimaryAction(
                    text = Lang.t("Strip AVB footer", "Hapus AVB footer"),
                    onClick = { ff?.let { controller.stripAvbFooter(it, zeroVbmeta) } },
                    enabled = ff != null && footerInfo != null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun WatchdogPage(controller: AppController) {
    val scope = rememberCoroutineScope()
    var watchdogPart by remember { mutableStateOf("boot") }
    var watchdogTimeout by remember { mutableStateOf("180") }
    var watchdogBackup by remember { mutableStateOf<File?>(null) }

    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val file = controller.importUri(uri, "watchdog_backup.img")
                if (file != null) {
                    watchdogBackup = file
                } else {
                    controller.message = Lang.t("Could not read backup file", "Gagal membaca file backup")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.t("Boot watchdog", "Watchdog boot"),
                subtitle = Lang.t(
                    "Restore a backup automatically if Android fails to boot",
                    "Pulihkan backup otomatis jika Android gagal boot"
                ),
                onBack = { controller.toolPage = null }
            )
        }

        item {
            Panel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PanelHeader(
                        title = Lang.t("Watchdog status", "Status watchdog"),
                        modifier = Modifier.weight(1f)
                    )
                    StatusChip(
                        text = if (controller.watchdogActive) {
                            Lang.t("Armed", "Aktif")
                        } else {
                            Lang.t("Inactive", "Nonaktif")
                        },
                        color = if (controller.watchdogActive) StatusWarn else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                Notice(
                    text = Lang.t(
                        "How it works: XFLasher saves a copy of the target partition and a boot-time service script. When Android finishes booting the watchdog disarms itself. If boot does not finish within the timeout, the backup is written back to the partition and the device reboots.",
                        "Cara kerja: XFLasher menyimpan salinan partisi target dan skrip layanan saat boot. Saat Android selesai boot, watchdog menonaktifkan dirinya sendiri. Jika boot tidak selesai dalam batas waktu, backup ditulis kembali ke partisi lalu perangkat dinyalakan ulang."
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(10.dp))
                XFTextField(
                    value = watchdogPart,
                    onValueChange = { watchdogPart = it },
                    label = Lang.t("Target partition", "Partisi target")
                )
                Spacer(Modifier.height(8.dp))
                XFTextField(
                    value = watchdogTimeout,
                    onValueChange = { watchdogTimeout = it },
                    label = Lang.t("Timeout (seconds)", "Batas waktu (detik)")
                )
                Spacer(Modifier.height(8.dp))
                val wb = watchdogBackup
                if (wb != null) {
                    KeyValueRow(Lang.t("Backup file", "File backup"), wb.name, mono = true)
                    KeyValueRow(Lang.t("Size", "Ukuran"), formatBytes(wb.length()))
                    Spacer(Modifier.height(6.dp))
                } else {
                    Text(
                        text = Lang.t(
                            "Select the backup image that should be restored (for example boot.img).",
                            "Pilih image backup yang akan dipulihkan (misalnya boot.img)."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                }
                SecondaryAction(
                    text = Lang.t("Select backup image", "Pilih image backup"),
                    onClick = { backupPicker.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                PrimaryAction(
                    text = Lang.t("Install watchdog", "Pasang watchdog"),
                    onClick = {
                        val f = watchdogBackup
                        if (f != null) {
                            controller.installWatchdog(watchdogPart, f, watchdogTimeout.toIntOrNull() ?: 180)
                        }
                    },
                    enabled = wb != null && watchdogPart.isNotBlank() && (watchdogTimeout.toIntOrNull() ?: 0) > 0,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryAction(
                        text = Lang.t("Cancel pending", "Batalkan yang tertunda"),
                        onClick = { controller.cancelWatchdog() },
                        modifier = Modifier.weight(1f)
                    )
                    DangerAction(
                        text = Lang.t("Remove all", "Hapus watchdog"),
                        onClick = { controller.removeWatchdog() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PartitionsPage(controller: AppController) {
    var mirrorPart by remember { mutableStateOf("boot") }
    var confirmSlot by remember { mutableStateOf<String?>(null) }
    var confirmMirror by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.t("Partitions & slots", "Partisi & slot"),
                subtitle = Lang.t(
                    "Block partition scan and A/B slot control",
                    "Pindai partisi blok dan kontrol slot A/B"
                ),
                onBack = { controller.toolPage = null }
            )
        }

        item {
            Panel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionLabel(Lang.t("Block partitions", "Partisi blok"))
                    StatusChip(
                        text = "${controller.partitions.size}",
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryAction(
                        text = Lang.t("Scan partitions", "Pindai partisi"),
                        onClick = { controller.refreshPartitions() },
                        enabled = !controller.partitionsLoading,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryAction(
                        text = Lang.t("Refresh device", "Muat ulang perangkat"),
                        onClick = { controller.refreshDevice() },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (controller.partitionsLoading) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (controller.partitions.isEmpty() && !controller.partitionsLoading) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = Lang.t("No partitions loaded yet.", "Belum ada partisi dimuat."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(controller.partitions, key = { it.name }) { part ->
            Panel(padding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = part.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatBytes(part.sizeBytes),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!part.mountPoint.isNullOrBlank()) {
                    Text(
                        text = "${Lang.t("Mounted", "Terpasang")}: ${part.mountPoint}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Panel {
                SectionLabel(Lang.t("Slot operations", "Operasi slot"))
                Spacer(Modifier.height(6.dp))
                val slot = controller.device.slot
                KeyValueRow(
                    Lang.t("Current slot", "Slot aktif"),
                    slot.ifBlank { Lang.t("Non-A/B", "Non-A/B") },
                    mono = true
                )
                Spacer(Modifier.height(6.dp))
                XFTextField(
                    value = mirrorPart,
                    onValueChange = { mirrorPart = it },
                    label = Lang.t("Partition to copy", "Partisi yang disalin")
                )
                Spacer(Modifier.height(8.dp))
                SecondaryAction(
                    text = Lang.t("Copy active slot to inactive", "Salin slot aktif ke slot nonaktif"),
                    onClick = { confirmMirror = true },
                    enabled = slot.isNotBlank() && mirrorPart.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryAction(
                        text = Lang.t("Set slot A", "Set slot A"),
                        onClick = { confirmSlot = "_a" },
                        enabled = slot.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryAction(
                        text = Lang.t("Set slot B", "Set slot B"),
                        onClick = { confirmSlot = "_b" },
                        enabled = slot.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    val pendingSlot = confirmSlot
    if (pendingSlot != null) {
        ConfirmDialog(
            title = Lang.t("Switch active slot?", "Ganti slot aktif?"),
            message = Lang.t(
                "The device will try to boot from slot ${pendingSlot.uppercase()} on the next reboot via bootctl.",
                "Perangkat akan mencoba boot dari slot ${pendingSlot.uppercase()} pada reboot berikutnya melalui bootctl."
            ),
            confirmLabel = Lang.t("Switch slot", "Ganti slot"),
            onConfirm = {
                confirmSlot = null
                controller.setActiveSlot(pendingSlot)
            },
            onDismiss = { confirmSlot = null },
            danger = true
        )
    }

    if (confirmMirror) {
        ConfirmDialog(
            title = Lang.t("Copy slot data?", "Salin data slot?"),
            message = Lang.t(
                "Copies ${mirrorPart.trim()} from the active slot to the inactive slot. Both slots must exist and the target must be at least as large.",
                "Menyalin ${mirrorPart.trim()} dari slot aktif ke slot nonaktif. Kedua slot harus ada dan target harus cukup besar."
            ),
            confirmLabel = Lang.t("Copy now", "Salin sekarang"),
            onConfirm = {
                confirmMirror = false
                controller.mirrorPartition(mirrorPart)
            },
            onDismiss = { confirmMirror = false },
            danger = true
        )
    }
}

@Composable
private fun SuperPage(controller: AppController) {
    var resizePart by remember { mutableStateOf("system") }
    var resizeMb by remember { mutableStateOf("") }
    var superImg by remember { mutableStateOf("/sdcard/super.img") }
    var workDir by remember { mutableStateOf("/sdcard/xflasher_super_work") }
    var outSuper by remember { mutableStateOf("/sdcard/super_repacked.img") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.t("Super / dynamic partitions", "Super / partisi dinamis"),
                subtitle = Lang.t(
                    "Inspect and manage logical partitions inside super",
                    "Periksa dan kelola partisi logis di dalam super"
                ),
                onBack = { controller.toolPage = null }
            )
        }

        item {
            Panel {
                SectionLabel(Lang.t("lpdump", "lpdump"))
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PrimaryAction(
                        text = Lang.t("Load lpdump", "Muat lpdump"),
                        onClick = { controller.loadSuperInfo() },
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryAction(
                        text = Lang.t("Backup metadata", "Backup metadata"),
                        onClick = { controller.backupSuperMetadata() },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (controller.lpdumpText.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    MonoBlock(text = controller.lpdumpText, maxHeight = 220)
                }
                if (controller.logicalPartitions.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = Lang.t("Logical partitions (${controller.logicalPartitions.size})", "Partisi logis (${controller.logicalPartitions.size})"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        items(controller.logicalPartitions, key = { it.name }) { lp ->
            Panel(padding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = lp.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface
                )
                KeyValueRow(Lang.t("Group", "Grup"), lp.group.ifBlank { "-" }, mono = true)
                KeyValueRow(Lang.t("Size", "Ukuran"), formatBytes(lp.sizeBytes), mono = true)
                if (lp.attributes.isNotBlank()) {
                    KeyValueRow(Lang.t("Attributes", "Atribut"), lp.attributes, mono = true)
                }
            }
        }

        item {
            Panel {
                SectionLabel(Lang.t("Live resize", "Ubah ukuran langsung"))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = Lang.t(
                        "Uses lptools to attempt an online resize. This is experimental and depends on the device's dynamic partition tooling.",
                        "Memakai lptools untuk mencoba mengubah ukuran secara online. Fitur ini eksperimental dan bergantung pada dukungan partisi dinamis perangkat."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                XFTextField(
                    value = resizePart,
                    onValueChange = { resizePart = it },
                    label = Lang.t("Logical partition", "Partisi logis")
                )
                Spacer(Modifier.height(8.dp))
                XFTextField(
                    value = resizeMb,
                    onValueChange = { resizeMb = it },
                    label = Lang.t("New size (MB)", "Ukuran baru (MB)")
                )
                Spacer(Modifier.height(10.dp))
                SecondaryAction(
                    text = Lang.t("Attempt live resize", "Coba ubah ukuran langsung"),
                    onClick = {
                        val bytes = (resizeMb.trim().toLongOrNull() ?: 0L) * 1024L * 1024L
                        controller.attemptLiveResize(resizePart, bytes)
                    },
                    enabled = resizePart.isNotBlank() && (resizeMb.trim().toLongOrNull() ?: 0L) > 0L,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Panel {
                SectionLabel(Lang.t("Offline repack plan", "Rencana pembuatan ulang offline"))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = Lang.t(
                        "Builds lpmake commands from the loaded lpdump. Expects extracted partition images at <workDir>/<name>.img.",
                        "Menyusun perintah lpmake dari lpdump yang dimuat. Membutuhkan image partisi hasil ekstrak di <workDir>/<name>.img."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                XFTextField(
                    value = superImg,
                    onValueChange = { superImg = it },
                    label = Lang.t("Source super image", "Image super sumber"),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                XFTextField(
                    value = workDir,
                    onValueChange = { workDir = it },
                    label = Lang.t("Work directory", "Direktori kerja"),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                XFTextField(
                    value = outSuper,
                    onValueChange = { outSuper = it },
                    label = Lang.t("Output super image", "Image super keluaran"),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                SecondaryAction(
                    text = Lang.t("Build repack plan", "Susun rencana pembuatan ulang"),
                    onClick = { controller.buildOfflineSuperPlan(superImg, workDir, outSuper) },
                    enabled = controller.logicalPartitions.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (controller.superPlan.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    MonoBlock(text = controller.superPlan, maxHeight = 220)
                    Spacer(Modifier.height(8.dp))
                    SecondaryAction(
                        text = Lang.t("Copy plan", "Salin rencana"),
                        onClick = { controller.copyText("Super repack plan", controller.superPlan) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun templateTitle(name: String): String = when (name) {
    "Check Slot & Partitions" -> Lang.t("Check Slot & Partitions", "Cek slot & partisi")
    "Backup Boot to SDCard" -> Lang.t("Backup Boot to SDCard", "Backup boot ke SD card")
    "Check Verity & Encryption" -> Lang.t("Check Verity & Encryption", "Cek verity & enkripsi")
    "Restorecon Userdata/Data" -> Lang.t("Restorecon Userdata/Data", "Restorecon userdata/data")
    else -> name
}

private fun templateDesc(name: String): String = when (name) {
    "Check Slot & Partitions" -> Lang.t(
        "Print active slot and available partitions with JavaScript",
        "Tampilkan slot aktif dan partisi yang tersedia dengan JavaScript"
    )
    "Backup Boot to SDCard" -> Lang.t(
        "Copy the current boot partition to /sdcard/XFLasher_manual_boot.img",
        "Salin partisi boot saat ini ke /sdcard/XFLasher_manual_boot.img"
    )
    "Check Verity & Encryption" -> Lang.t(
        "Show AVB/verity/encryption properties with a JavaScript loop",
        "Tampilkan properti AVB, verity, dan enkripsi dengan loop JavaScript"
    )
    "Restorecon Userdata/Data" -> Lang.t(
        "Run restorecon on /data and /metadata and check both exit codes",
        "Jalankan restorecon pada /data dan /metadata lalu periksa kode keluarnya"
    )
    else -> ""
}

@Composable
private fun ScriptsPage(controller: AppController) {
    var script by remember { mutableStateOf(ScriptRunner.templates.firstOrNull()?.script.orEmpty()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.t("JavaScript automation", "Otomasi JavaScript"),
                subtitle = Lang.t(
                    "Structured ES6 scripts with the xf root API",
                    "Skrip ES6 terstruktur dengan API root xf"
                ),
                onBack = { controller.toolPage = null }
            )
        }

        item {
            Notice(
                text = Lang.t(
                    "Use xf.sh(command), xf.run(command), xf.prop(name), xf.partition(name), xf.slot(), xf.sha256(path), xf.exists(path), xf.read(path), xf.log(text), and xf.sleep(ms). Variables SLOT, PART_DIR, LOG_FILE, TMP_DIR, and BLOCK_* are also available.",
                    "Gunakan xf.sh(perintah), xf.run(perintah), xf.prop(nama), xf.partition(nama), xf.slot(), xf.sha256(path), xf.exists(path), xf.read(path), xf.log(teks), dan xf.sleep(ms). Variabel SLOT, PART_DIR, LOG_FILE, TMP_DIR, dan BLOCK_* juga tersedia."
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }

        item {
            Panel {
                SectionLabel(Lang.t("Templates", "Template"))
                Spacer(Modifier.height(6.dp))
                ScriptRunner.templates.forEach { template ->
                    ChoiceRow(
                        title = templateTitle(template.name),
                        subtitle = templateDesc(template.name),
                        selected = script == template.script,
                        onClick = { script = template.script }
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
        }

        item {
            Panel {
                XFTextField(
                    value = script,
                    onValueChange = { script = it },
                    label = Lang.t("JavaScript script", "Skrip JavaScript"),
                    singleLine = false,
                    minLines = 10
                )
                Spacer(Modifier.height(10.dp))
                PrimaryAction(
                    text = Lang.t("Run script", "Jalankan skrip"),
                    onClick = { controller.runScript(script) },
                    enabled = script.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun InspectPage(controller: AppController) {
    val scope = rememberCoroutineScope()
    var zipFile by remember { mutableStateOf<File?>(null) }
    var bootFile by remember { mutableStateOf<File?>(null) }
    var hashFile by remember { mutableStateOf<File?>(null) }
    var algo by remember { mutableStateOf("sha256") }
    var expected by remember { mutableStateOf("") }

    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val file = controller.importUri(uri, "inspect.zip")
                if (file != null) {
                    zipFile = file
                    controller.inspectZipFile(file)
                } else {
                    controller.message = Lang.t("Could not read ZIP file", "Gagal membaca file ZIP")
                }
            }
        }
    }

    val bootPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val file = controller.importUri(uri, "inspect_boot.img")
                if (file != null) {
                    bootFile = file
                    controller.inspectBootFile(file)
                } else {
                    controller.message = Lang.t("Could not read boot image", "Gagal membaca boot image")
                }
            }
        }
    }

    val hashPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val file = controller.importUri(uri, "hash_file")
                if (file != null) {
                    hashFile = file
                } else {
                    controller.message = Lang.t("Could not read file", "Gagal membaca file")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.t("Inspect files", "Periksa file"),
                subtitle = Lang.t(
                    "ZIP contents, boot image headers, kernel, and hashes",
                    "Isi ZIP, header image boot, kernel, dan hash"
                ),
                onBack = { controller.toolPage = null }
            )
        }

        item {
            Panel {
                SectionLabel(Lang.t("ZIP inspector", "Pemeriksa ZIP"))
                Spacer(Modifier.height(6.dp))
                val zf = zipFile
                if (zf != null) {
                    KeyValueRow(Lang.t("File", "File"), zf.name, mono = true)
                    KeyValueRow(Lang.t("Size", "Ukuran"), formatBytes(zf.length()))
                    KeyValueRow(Lang.t("Entries", "Entri"), controller.zipEntries.size.toString())
                } else {
                    Text(
                        text = Lang.t("Select a ZIP file to list its entries.", "Pilih file ZIP untuk melihat daftar entrinya."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                SecondaryAction(
                    text = Lang.t("Select ZIP file", "Pilih file ZIP"),
                    onClick = { zipPicker.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (controller.zipEntries.isNotEmpty()) {
            items(controller.zipEntries.take(150)) { entry ->
                Panel(padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatBytes(entry.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Panel {
                SectionLabel(Lang.t("Boot image inspector", "Pemeriksa image boot"))
                Spacer(Modifier.height(6.dp))
                val bf = bootFile
                if (bf != null) {
                    KeyValueRow(Lang.t("File", "File"), bf.name, mono = true)
                    KeyValueRow(Lang.t("Size", "Ukuran"), formatBytes(bf.length()))
                } else {
                    Text(
                        text = Lang.t("Select a boot / vendor_boot / init_boot image.", "Pilih image boot / vendor_boot / init_boot."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                SecondaryAction(
                    text = Lang.t("Select boot image", "Pilih image boot"),
                    onClick = { bootPicker.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                )
                val info = controller.bootInfo
                if (info != null) {
                    Spacer(Modifier.height(10.dp))
                    KeyValueRow(Lang.t("Magic", "Magic"), info.magic, mono = true)
                    KeyValueRow(Lang.t("Header version", "Versi header"), "${info.headerVersion} (${if (info.isVendorBoot) "vendor_boot" else "boot"})", mono = true)
                    KeyValueRow(Lang.t("Header size", "Ukuran header"), formatBytes(info.headerSize.toLong()), mono = true)
                    KeyValueRow(Lang.t("Kernel", "Kernel"), formatBytes(info.kernelSize), mono = true)
                    KeyValueRow(Lang.t("Ramdisk", "Ramdisk"), formatBytes(info.ramdiskSize), mono = true)
                    KeyValueRow(Lang.t("Second", "Second"), formatBytes(info.secondSize), mono = true)
                    KeyValueRow(Lang.t("DTB", "DTB"), formatBytes(info.dtbSize), mono = true)
                    KeyValueRow(Lang.t("Page size", "Ukuran page"), info.pageSize.toString(), mono = true)
                    KeyValueRow(Lang.t("OS version", "Versi OS"), info.osVersion.toString(), mono = true)
                    KeyValueRow(Lang.t("Product name", "Nama produk"), info.name.ifBlank { "-" }, mono = true)
                    if (info.cmdline.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = Lang.t("Cmdline", "Cmdline"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        MonoBlock(text = info.cmdline, maxHeight = 120)
                    }
                }
                val kernel = controller.kernelInfo
                if (kernel != null) {
                    Spacer(Modifier.height(10.dp))
                    SectionLabel(Lang.t("Kernel", "Kernel"))
                    Spacer(Modifier.height(4.dp))
                    KeyValueRow(Lang.t("Version", "Versi"), kernel.version ?: "-", mono = true)
                    KeyValueRow(Lang.t("KMI", "KMI"), kernel.kmi ?: "-", mono = true)
                    KeyValueRow(Lang.t("Compression", "Kompresi"), kernel.compression, mono = true)
                    KeyValueRow(Lang.t("Size", "Ukuran"), formatBytes(kernel.sizeBytes), mono = true)
                    KeyValueRow(Lang.t("Running kernel", "Kernel berjalan"), kernel.runningKernel ?: "-", mono = true)
                }
            }
        }

        item {
            Panel {
                SectionLabel(Lang.t("Hash center", "Pemeriksa hash"))
                Spacer(Modifier.height(8.dp))
                val hf = hashFile
                if (hf != null) {
                    KeyValueRow(Lang.t("File", "File"), hf.name, mono = true)
                    KeyValueRow(Lang.t("Size", "Ukuran"), formatBytes(hf.length()))
                    Spacer(Modifier.height(8.dp))
                }
                SecondaryAction(
                    text = Lang.t("Select file", "Pilih file"),
                    onClick = { hashPicker.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("sha256" to "SHA256", "sha1" to "SHA1", "md5" to "MD5").forEach { (value, label) ->
                        SegmentTab(
                            text = label,
                            selected = algo == value,
                            onClick = { algo = value },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                PrimaryAction(
                    text = Lang.t("Compute hash", "Hitung hash"),
                    onClick = {
                        val f = hashFile
                        if (f != null) {
                            scope.launch { controller.computeHash(f, algo) }
                        }
                    },
                    enabled = hf != null,
                    modifier = Modifier.fillMaxWidth()
                )
                if (controller.hashResult.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    MonoBlock(text = controller.hashResult, maxHeight = 100)
                    Spacer(Modifier.height(8.dp))
                    SecondaryAction(
                        text = Lang.t("Copy hash", "Salin hash"),
                        onClick = { controller.copyText("Hash", controller.hashResult) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(10.dp))
                XFTextField(
                    value = expected,
                    onValueChange = { expected = it },
                    label = Lang.t("Expected hash to verify", "Hash pembanding")
                )
                Spacer(Modifier.height(8.dp))
                SecondaryAction(
                    text = Lang.t("Verify hash", "Verifikasi hash"),
                    onClick = {
                        val f = hashFile
                        if (f != null) controller.verifyHash(f, algo, expected)
                    },
                    enabled = hf != null && expected.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun HistoryPage(controller: AppController) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.t("Flash history", "Riwayat flash"),
                subtitle = Lang.t("Stored locally, up to 50 most recent operations", "Disimpan lokal, maksimal 50 operasi terakhir"),
                onBack = { controller.toolPage = null }
            )
        }

        if (controller.history.isEmpty()) {
            item {
                Panel {
                    EmptyState(
                        title = Lang.t("No history yet", "Belum ada riwayat"),
                        body = Lang.t("Flash or restore operations will be recorded here.", "Operasi flash atau pemulihan akan tercatat di sini.")
                    )
                }
            }
        } else {
            itemsIndexed(controller.history) { _, record ->
                val ok = record.exitCode == 0
                Panel {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${record.mode}  ->  ${record.partition}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusChip(
                            text = if (ok) Lang.t("success", "berhasil") else Lang.t("failed, code ${record.exitCode}", "gagal, kode ${record.exitCode}"),
                            color = if (ok) StatusOk else StatusDanger
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    KeyValueRow(Lang.t("Source", "Sumber"), record.sourceName, mono = true)
                    KeyValueRow(Lang.t("Size", "Ukuran"), formatBytes(record.sizeBytes))
                    KeyValueRow(Lang.t("Duration", "Durasi"), "${record.durationMs} ms")
                    KeyValueRow(Lang.t("Time", "Waktu"), formatTime(record.timestamp), mono = true)
                    if (!record.sha256.isNullOrBlank()) {
                        KeyValueRow("SHA256", record.sha256, mono = true)
                    }
                    KeyValueRow(
                        Lang.t("Native engine", "Mesin native"),
                        if (record.usedNative) Lang.t("yes", "ya") else Lang.t("no", "tidak")
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryAction(
                    text = Lang.t("Refresh", "Muat ulang"),
                    onClick = { controller.refreshHistory() },
                    modifier = Modifier.weight(1f)
                )
                SecondaryAction(
                    text = Lang.t("Export diagnostics", "Ekspor diagnostik"),
                    onClick = { controller.exportDiagnostics() },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SettingsPage(controller: AppController) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.t("Settings", "Pengaturan"),
                subtitle = Lang.t("Flash behavior, appearance, and diagnostics", "Perilaku flash, tampilan, dan diagnostik"),
                onBack = { controller.toolPage = null }
            )
        }

        item {
            Panel {
                SectionLabel(Lang.t("Language", "Bahasa"))
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SegmentTab(
                        text = "English",
                        selected = controller.language == "en",
                        onClick = { controller.changeLanguage("en") },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentTab(
                        text = "Indonesia",
                        selected = controller.language == "id",
                        onClick = { controller.changeLanguage("id") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Panel {
                SectionLabel(Lang.t("Flash preferences", "Preferensi flash"))
                Spacer(Modifier.height(4.dp))
                SwitchRow(
                    title = Lang.t("Keep screen on while flashing", "Layar tetap menyala saat flash"),
                    subtitle = Lang.t("Keep display awake during operations", "Layar tetap menyala selama operasi"),
                    checked = controller.keepScreenOn,
                    onCheckedChange = { controller.setBoolPref("keep_screen_on", it) }
                )
                SwitchRow(
                    title = Lang.t("Terminal progress animation", "Animasi progres terminal"),
                    checked = controller.enableAnim,
                    onCheckedChange = { controller.setBoolPref("enable_anim", it) }
                )
                SwitchRow(
                    title = Lang.t("Auto-backup before .img flash", "Backup otomatis sebelum menulis .img"),
                    checked = controller.optAutoBackup,
                    onCheckedChange = { controller.setBoolPref("auto_backup", it) }
                )
                SwitchRow(
                    title = Lang.t("Check partition vs image size", "Cek ukuran partisi vs image"),
                    checked = controller.checkSizePref,
                    onCheckedChange = { controller.setBoolPref("check_size", it) }
                )
                SwitchRow(
                    title = Lang.t("Auto-reboot after successful flash", "Mulai ulang otomatis setelah flash berhasil"),
                    subtitle = Lang.t("Waits 1.5 seconds before rebooting", "Menunggu 1,5 detik sebelum mulai ulang"),
                    checked = controller.autoRebootPref,
                    onCheckedChange = { controller.setBoolPref("auto_reboot", it) }
                )
                SwitchRow(
                    title = Lang.t("Save log to /sdcard/XFLasher_logs", "Simpan log ke /sdcard/XFLasher_logs"),
                    checked = controller.saveLogPref,
                    onCheckedChange = { controller.setBoolPref("save_log_file", it) }
                )
                SwitchRow(
                    title = Lang.t("Vibrate when finished", "Getar saat selesai"),
                    checked = controller.vibratePref,
                    onCheckedChange = { controller.setBoolPref("vibrate_done", it) }
                )
            }
        }

        item {
            Panel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = Lang.t("Terminal font size", "Ukuran font terminal"),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${controller.terminalFontSize} sp",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SecondaryAction(
                        text = Lang.t("Change", "Ubah"),
                        onClick = { controller.cycleTerminalFont() }
                    )
                }
            }
        }

        item {
            Panel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionLabel(Lang.t("Tool availability", "Ketersediaan tool"))
                    SecondaryAction(
                        text = if (controller.binaryProbing) Lang.t("Checking...", "Memeriksa...") else Lang.t("Check", "Periksa"),
                        onClick = { controller.probeAllBinaries() },
                        enabled = !controller.binaryProbing
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Lang.t(
                        "Checks which root and image tools are available on this device.",
                        "Memeriksa tool root dan image yang tersedia di perangkat ini."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (controller.binaryProbing) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (controller.binaryProbes.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    for ((name, path) in controller.binaryProbes) {
                        KeyValueRow(
                            label = name,
                            value = path ?: Lang.t("not found", "tidak ditemukan"),
                            mono = true,
                            valueColor = if (path != null) StatusOk else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Panel {
                SectionLabel(Lang.t("Maintenance", "Perawatan"))
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryAction(
                        text = Lang.t("Export diagnostics", "Ekspor diagnostik"),
                        onClick = { controller.exportDiagnostics() },
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryAction(
                        text = Lang.t("Clear cache", "Bersihkan cache"),
                        onClick = { controller.clearTempCache() },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = Lang.t(
                        "Clearing cache removes copied input files and resets the current selection.",
                        "Membersihkan cache menghapus file input salinan dan mereset pilihan saat ini."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
