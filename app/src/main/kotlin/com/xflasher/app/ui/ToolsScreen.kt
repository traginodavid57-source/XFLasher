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
import com.xflasher.app.R
import com.xflasher.app.SettingRow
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
fun ToolsScreen(controller: AppController, onLanguage: () -> Unit) {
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
            ToolPage.SETTINGS -> SettingsPage(controller, onLanguage)
        }
    }
}

private data class ToolEntry(
    val page: ToolPage,
    val icon: ImageVector,
    val title: Int,
    val description: Int
)

private data class ToolGroup(
    val label: Int,
    val entries: List<ToolEntry>
)

private val toolGroups = listOf(
    ToolGroup(
        R.string.v2_boot_partitions,
        listOf(
            ToolEntry(
                ToolPage.ROOT_BOOT, ShieldIcon,
                R.string.v2_boot_avb_patcher,
                R.string.v2_boot_description
            ),
            ToolEntry(
                ToolPage.WATCHDOG, WatchdogIcon,
                R.string.v2_boot_watchdog,
                R.string.v2_watchdog_description
            ),
            ToolEntry(
                ToolPage.PARTITIONS, PartitionIcon,
                R.string.v2_partitions_slots,
                R.string.v2_partitions_description
            ),
            ToolEntry(
                ToolPage.SUPER, InspectIcon,
                R.string.v2_super_dynamic_partitions,
                R.string.v2_super_description
            )
        )
    ),
    ToolGroup(
        R.string.v2_analysis_scripts,
        listOf(
            ToolEntry(
                ToolPage.SCRIPTS, ScriptIcon,
                R.string.v2_javascript_automation,
                R.string.v2_scripts_description
            ),
            ToolEntry(
                ToolPage.INSPECT, InspectIcon,
                R.string.v2_inspect_files,
                R.string.v2_inspect_description
            ),
            ToolEntry(
                ToolPage.HISTORY, HistoryIcon,
                R.string.v2_flash_history,
                R.string.v2_history_description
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
                Lang.string(entry.title).contains(q, ignoreCase = true) ||
                Lang.string(entry.description).contains(q, ignoreCase = true)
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
                    text = Lang.string(R.string.v2_experimental_tools),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = Lang.string(R.string.v2_all_features_in_the_tools_menu_are_still_experimental_t),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = Lang.string(R.string.v2_before_using_them_make_sure_you_have_a_backup_of_import),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                PrimaryAction(
                    text = Lang.string(R.string.v2_understand),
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
                title = Lang.string(R.string.v2_tools),
                subtitle = Lang.string(R.string.v2_advanced_engine_utilities_grouped_by_task)
            )
        }

        item {
            XFTextField(
                value = query,
                onValueChange = { query = it },
                label = Lang.string(R.string.v2_search_tools),
                placeholder = Lang.t("e.g. partitions, hash, script", "mis. partisi, hash, skrip", "Ex.: partições, hash, script"),
                leadingIcon = Icons.Outlined.Search
            )
        }

        if (groups.isEmpty()) {
            item {
                Panel {
                    EmptyState(
                        title = Lang.string(R.string.v2_no_tools_found),
                        body = Lang.t("Try another keyword such as partition, script, or hash.", "Coba kata lain seperti partisi, skrip, atau hash.", "Tente outra palavra-chave, como partição, script ou hash.")
                    )
                }
            }
        } else {
            groups.forEach { (group, entries) ->
                item {
                    SectionLabel(
                        text = Lang.string(group.label),
                        modifier = Modifier.padding(top = 6.dp, start = 2.dp)
                    )
                }
                item {
                    Panel(padding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        entries.forEachIndexed { index, entry ->
                            NavRow(
                                title = Lang.string(entry.title),
                                subtitle = Lang.string(entry.description),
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
                    controller.message = Lang.t("Could not read boot image", "Gagal membaca boot image", "Não foi possível ler a imagem de boot")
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
                        Lang.t("Not a vbmeta AVB0 image", "Bukan image vbmeta AVB0", "Não é uma imagem vbmeta AVB0")
                    }
                } else {
                    controller.message = Lang.t("Could not read vbmeta image", "Gagal membaca image vbmeta", "Não foi possível ler a imagem vbmeta")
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
                    controller.message = Lang.t("Could not read boot image", "Gagal membaca image boot", "Não foi possível ler a imagem de boot")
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
                title = Lang.string(R.string.v2_boot_avb_patcher),
                subtitle = Lang.t("Offline boot image, vbmeta, and AVB footer tools", "Alat offline untuk image boot, vbmeta, dan footer AVB", "Ferramentas offline para imagens de boot, vbmeta e AVB footer"),
                onBack = { controller.toolPage = null }
            )
        }

        item {
            Notice(
                text = Lang.t("All tools work offline on a copy of the file. The original file is untouched. Results are saved automatically to /storage/emulated/0/XFLasher_outputs and are NOT flashed automatically; flash the saved file yourself.", "Semua alat bekerja offline pada salinan file. File asli tidak diubah. Hasil otomatis disimpan ke /storage/emulated/0/XFLasher_outputs dan TIDAK ditulis otomatis ke partisi; tulis hasilnya sendiri secara manual.", "Todas as ferramentas operam offline em uma cópia do arquivo. O original permanece intacto. Os resultados são salvos automaticamente em /storage/emulated/0/XFLasher_outputs e NÃO são gravados automaticamente; faça o flash do arquivo salvo manualmente."),
                color = MaterialTheme.colorScheme.primary
            )
        }

        item {
            Panel {
                PanelHeader(title = Lang.string(R.string.v2_patch_boot_image))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Lang.t("Select a boot or init_boot image, choose one fstab change, then run the patch. The patched image is saved to XFLasher_outputs and can be flashed to the boot/init_boot partition. KernelSU injection needs the ksud tool available on this device.", "Pilih image boot atau init_boot, pilih satu perubahan fstab, lalu jalankan patch. Image hasil patch disimpan ke XFLasher_outputs dan bisa ditulis ke partisi boot/init_boot. Penyisipan KernelSU membutuhkan tool ksud yang tersedia di perangkat ini.", "Selecione uma imagem boot ou init_boot, escolha uma alteração no fstab e execute o patch. A imagem modificada é salva em XFLasher_outputs e pode ser gravada na partição boot/init_boot. A injeção do KernelSU exige a ferramenta ksud neste dispositivo."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val bf = bootFile
                if (bf != null) {
                    KeyValueRow(Lang.string(R.string.v2_file), bf.name, mono = true)
                    KeyValueRow(Lang.string(R.string.v2_size), formatBytes(bf.length()))
                    KeyValueRow(
                        Lang.t("Root detected", "Root terdeteksi", "Root detectado"),
                        rootDetect.ifBlank { "-" }
                    )
                } else {
                    Text(
                        text = Lang.t("Select a boot / init_boot image first.", "Pilih image boot / init_boot terlebih dahulu.", "Selecione primeiro uma imagem boot / init_boot."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                SecondaryAction(
                    text = Lang.string(R.string.v2_select_boot_image),
                    onClick = { bootPicker.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                SectionLabel(Lang.t("Fstab mode (ramdisk)", "Mode fstab (ramdisk)", "Modo fstab (ramdisk)"))
                Spacer(Modifier.height(2.dp))
                Text(
                    text = Lang.t("fstab inside the ramdisk controls whether Android forces encryption and verity checks at boot.", "fstab di dalam ramdisk mengatur apakah Android memaksa enkripsi dan pemeriksaan verity saat boot.", "O fstab dentro do ramdisk controla se o Android exige criptografia e verificações de verity durante o boot."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FstabMode.values().forEach { mode ->
                    val title = when (mode) {
                        FstabMode.PRESERVE -> Lang.t("Preserve", "Tidak diubah", "Preservar")
                        FstabMode.KEEP_DECRYPTED -> Lang.t("Keep decrypted", "Tetap terdekripsi", "Manter descriptografado")
                        FstabMode.DISABLE_VERITY -> Lang.t("Disable verity", "Nonaktifkan verity", "Desativar verity")
                        FstabMode.KEEP_DECRYPTED_AND_DISABLE_VERITY -> Lang.t("Keep decrypted + disable verity", "Tetap terdekripsi + nonaktifkan verity", "Manter descriptografado + desativar verity")
                    }
                    val subtitle = when (mode) {
                        FstabMode.PRESERVE -> Lang.t("Do not modify fstab (for KernelSU-only patch)", "Tidak mengubah fstab (untuk patch KernelSU saja)", "Não modificar o fstab (patch apenas do KernelSU)")
                        FstabMode.KEEP_DECRYPTED -> Lang.t("Replace forceencrypt with encryptable so encryption is not forced", "Ganti forceencrypt menjadi encryptable agar enkripsi tidak dipaksa", "Substituir forceencrypt por encryptable para não exigir criptografia")
                        FstabMode.DISABLE_VERITY -> Lang.t("Remove verify/avb flags so dm-verity is not enforced", "Hapus flag verify/avb agar dm-verity tidak memeriksa integritas partisi", "Remover flags verify/avb para não exigir dm-verity")
                        FstabMode.KEEP_DECRYPTED_AND_DISABLE_VERITY -> Lang.t("Apply both fstab changes above", "Terapkan kedua perubahan fstab di atas", "Aplicar ambas as alterações de fstab acima")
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
                    title = Lang.t("Inject KernelSU", "Sisipkan KernelSU", "Injetar KernelSU"),
                    subtitle = Lang.t("Runs ksud boot-patch to add KernelSU (does not install Magisk)", "Menjalankan ksud boot-patch untuk menanam KernelSU (bukan Magisk)", "Executa ksud boot-patch para adicionar KernelSU (não instala Magisk)"),
                    checked = injectRoot,
                    onCheckedChange = { injectRoot = it }
                )
                Spacer(Modifier.height(8.dp))
                PrimaryAction(
                    text = Lang.string(R.string.v2_patch_boot_image),
                    onClick = { bf?.let { controller.patchBoot(it, fstabMode, injectRoot) } },
                    enabled = bf != null && (fstabMode != FstabMode.PRESERVE || injectRoot),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Panel {
                PanelHeader(
                    title = Lang.t("Patch verity on vbmeta", "Patch verity pada vbmeta", "Patch de verity no vbmeta")
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Lang.t("What is vbmeta? It is a small verification image that checks whether the boot and system partitions are still original (AVB) and enforces dm-verity hash checks. This tool sets the disable-verity and disable-verification flags inside vbmeta.img, so the device can still boot after the boot/recovery/system partitions are modified. It does NOT install root and does NOT remove the separate AVB footer on boot images.", "Apa itu vbmeta? Ini image verifikasi kecil yang memeriksa keaslian partisi boot dan sistem (AVB) serta memaksa pemeriksaan hash dm-verity. Alat ini menyalakan flag nonaktifkan-verity dan nonaktifkan-verifikasi di dalam vbmeta.img, agar perangkat tetap mau boot setelah partisi boot/recovery/sistem diubah. Ini TIDAK memasang root dan TIDAK menghapus footer AVB pada image boot.", "O que é vbmeta? É uma pequena imagem de verificação que verifica a integridade das partições boot e system (AVB) e exige verificações de hash dm-verity. Esta ferramenta define as flags disable-verity e disable-verification em vbmeta.img para permitir a inicialização após modificações nas partições boot/recovery/system. NÃO instala root nem remove o AVB footer separado das imagens de boot."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Lang.t("Use this only on a vbmeta.img with an AVB0 header. Steps: select the file, run Patch vbmeta, then flash the saved result (vbmeta_patched_*.img in XFLasher_outputs) to the vbmeta partition.", "Gunakan hanya untuk file vbmeta.img berheader AVB0. Langkah: pilih file, jalankan Patch vbmeta, lalu tulis hasil tersimpan (vbmeta_patched_*.img di XFLasher_outputs) ke partisi vbmeta.", "Use apenas em vbmeta.img com cabeçalho AVB0. Selecione o arquivo, execute o patch de vbmeta e grave o resultado salvo (vbmeta_patched_*.img em XFLasher_outputs) na partição vbmeta."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val vf = vbmetaFile
                if (vf != null) {
                    KeyValueRow(Lang.string(R.string.v2_file), vf.name, mono = true)
                    KeyValueRow(Lang.string(R.string.v2_size), formatBytes(vf.length()))
                    KeyValueRow(
                        Lang.t("Detection", "Deteksi", "Detecção"),
                        if (vbmetaValid) Lang.t("Valid vbmeta (AVB0)", "vbmeta valid (AVB0)", "vbmeta válido (AVB0)") else Lang.t("Not vbmeta AVB0", "Bukan vbmeta AVB0", "Não é vbmeta AVB0"),
                        mono = false
                    )
                    if (vbmetaValid) {
                        val flags = vbmetaFlags ?: 0
                        val disabled = (flags and 0x03) == 0x03
                        KeyValueRow(Lang.t("Info", "Info", "Informações"), vbmetaInfo.ifBlank { "-" }, mono = true)
                        KeyValueRow(
                            Lang.t("Verity state", "Status verity", "Estado do verity"),
                            if (disabled) Lang.t("Disabled", "Sudah nonaktif", "Desativado") else Lang.t("Enabled / partial", "Aktif / sebagian", "Ativado / parcial"),
                            mono = false
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                } else {
                    Text(
                        text = Lang.t("No vbmeta image selected.", "Belum ada image vbmeta dipilih.", "Nenhuma imagem vbmeta selecionada."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                }
                SecondaryAction(
                    text = Lang.t("Select vbmeta image", "Pilih image vbmeta", "Selecionar imagem vbmeta"),
                    onClick = { vbmetaPicker.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                PrimaryAction(
                    text = Lang.t("Patch vbmeta (disable verity)", "Patch vbmeta (nonaktifkan verity)", "Patch de vbmeta (desativar verity)"),
                    onClick = { vf?.let { controller.patchVbmetaDisableVerity(it) } },
                    enabled = vf != null && vbmetaValid,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Panel {
                PanelHeader(title = Lang.t("Remove AVB footer", "Hapus AVB footer", "Remover AVB footer"))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Lang.t("What is the AVB footer? It is AVB verification metadata (ending with the magic AVBf) stored at the end of a boot, recovery, or vendor_boot image. Some bootloaders reject modified images while this footer is still attached. This tool trims the footer/metadata back to the original image size; the kernel and ramdisk contents are not changed. Use it only on boot/recovery/vendor_boot images, never on vbmeta.img or a firmware ZIP.", "Apa itu footer AVB? Ini metadata verifikasi AVB (berakhiran kode AVBf) di ujung image boot, recovery, atau vendor_boot. Sebagian bootloader menolak image yang sudah dimodifikasi selama footer ini masih menempel. Alat ini memotong footer/metadata kembali ke ukuran asli image; isi kernel dan ramdisk tidak diubah. Gunakan hanya untuk image boot/recovery/vendor_boot, jangan untuk vbmeta.img atau ZIP firmware.", "O que é AVB footer? São metadados de verificação AVB (com magic AVBf) no final de uma imagem boot, recovery ou vendor_boot. Alguns bootloaders rejeitam imagens modificadas com esse footer. A ferramenta remove o footer e os metadados até o tamanho original da imagem, sem alterar kernel ou ramdisk. Use apenas em imagens boot/recovery/vendor_boot, nunca em vbmeta.img ou ZIP de firmware."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val ff = footerFile
                if (ff != null) {
                    KeyValueRow(Lang.string(R.string.v2_file), ff.name, mono = true)
                    KeyValueRow(Lang.string(R.string.v2_size), formatBytes(ff.length()))
                    val fi = footerInfo
                    if (fi != null) {
                        KeyValueRow(Lang.t("AVBf footer", "Footer AVBf", "AVBf footer"), Lang.t("Found", "Ditemukan", "Encontrado"))
                        KeyValueRow(Lang.t("Original size", "Ukuran asli", "Tamanho original"), formatBytes(fi.originalImageSize))
                        KeyValueRow(Lang.t("Embedded vbmeta", "Vbmeta tertanam", "vbmeta incorporado"), formatBytes(fi.vbmetaSize))
                    } else {
                        Spacer(Modifier.height(4.dp))
                        Notice(
                            text = Lang.t("No AVBf footer was found in this file. It may already be stripped or not an AVB-wrapped boot image.", "Footer AVBf tidak ditemukan pada file ini. Mungkin sudah dihapus atau bukan image boot berbalut AVB.", "Nenhum AVBf footer encontrado. Ele pode já ter sido removido ou a imagem pode não conter AVB."),
                            color = StatusWarn
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                } else {
                    Text(
                        text = Lang.t("No boot image selected for footer removal.", "Belum ada image boot dipilih untuk hapus footer.", "Nenhuma imagem de boot selecionada para remover o footer."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                }
                SecondaryAction(
                    text = Lang.t("Select boot / recovery image", "Pilih image boot / recovery", "Selecionar imagem boot / recovery"),
                    onClick = { footerPicker.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                SwitchRow(
                    title = Lang.t("Zero embedded vbmeta block", "Kosongkan juga blok vbmeta tertanam", "Zerar bloco vbmeta incorporado"),
                    subtitle = Lang.t("Also zero any embedded vbmeta block that remains inside the image; enable only if the bootloader still rejects the stripped image", "Kosongkan juga blok vbmeta yang masih tersisa di dalam image; aktifkan hanya bila bootloader masih menolak image yang sudah dihapus footer-nya", "Também zera qualquer bloco vbmeta incorporado restante; ative apenas se o bootloader ainda rejeitar a imagem sem footer"),
                    checked = zeroVbmeta,
                    onCheckedChange = { zeroVbmeta = it }
                )
                Spacer(Modifier.height(8.dp))
                PrimaryAction(
                    text = Lang.t("Strip AVB footer", "Hapus AVB footer", "Remover AVB footer"),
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
                    controller.message = Lang.t("Could not read backup file", "Gagal membaca file backup", "Não foi possível ler o arquivo de backup")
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
                title = Lang.string(R.string.v2_boot_watchdog),
                subtitle = Lang.t("Restore a backup automatically if Android fails to boot", "Pulihkan backup otomatis jika Android gagal boot", "Restaurar um backup automaticamente se o Android não iniciar"),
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
                        title = Lang.string(R.string.v2_watchdog_status),
                        modifier = Modifier.weight(1f)
                    )
                    StatusChip(
                        text = if (controller.watchdogActive) {
                            Lang.t("Armed", "Aktif", "Armado")
                        } else {
                            Lang.t("Inactive", "Nonaktif", "Inativo")
                        },
                        color = if (controller.watchdogActive) StatusWarn else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                Notice(
                    text = Lang.t("How it works: XFLasher saves a copy of the target partition and a boot-time service script. When Android finishes booting the watchdog disarms itself. If boot does not finish within the timeout, the backup is written back to the partition and the device reboots.", "Cara kerja: XFLasher menyimpan salinan partisi target dan skrip layanan saat boot. Saat Android selesai boot, watchdog menonaktifkan dirinya sendiri. Jika boot tidak selesai dalam batas waktu, backup ditulis kembali ke partisi lalu perangkat dinyalakan ulang.", "Como funciona: o XFlasher salva uma cópia da partição de destino e um script de serviço de boot. Quando o Android termina de iniciar, o watchdog é desarmado. Se o boot não terminar no prazo, o backup é gravado de volta na partição e o dispositivo reinicia."),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(10.dp))
                XFTextField(
                    value = watchdogPart,
                    onValueChange = { watchdogPart = it },
                    label = Lang.string(R.string.v2_target_partition)
                )
                Spacer(Modifier.height(8.dp))
                XFTextField(
                    value = watchdogTimeout,
                    onValueChange = { watchdogTimeout = it },
                    label = Lang.t("Timeout (seconds)", "Batas waktu (detik)", "Tempo limite (segundos)")
                )
                Spacer(Modifier.height(8.dp))
                val wb = watchdogBackup
                if (wb != null) {
                    KeyValueRow(Lang.string(R.string.v2_backup_file), wb.name, mono = true)
                    KeyValueRow(Lang.string(R.string.v2_size), formatBytes(wb.length()))
                    Spacer(Modifier.height(6.dp))
                } else {
                    Text(
                        text = Lang.t("Select the backup image that should be restored (for example boot.img).", "Pilih image backup yang akan dipulihkan (misalnya boot.img).", "Selecione a imagem de backup que será restaurada (por exemplo, boot.img)."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                }
                SecondaryAction(
                    text = Lang.t("Select backup image", "Pilih image backup", "Selecionar imagem de backup"),
                    onClick = { backupPicker.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                PrimaryAction(
                    text = Lang.t("Install watchdog", "Pasang watchdog", "Instalar watchdog"),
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
                        text = Lang.t("Cancel pending", "Batalkan yang tertunda", "Cancelar pendência"),
                        onClick = { controller.cancelWatchdog() },
                        modifier = Modifier.weight(1f)
                    )
                    DangerAction(
                        text = Lang.t("Remove all", "Hapus watchdog", "Remover tudo"),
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
                title = Lang.string(R.string.v2_partitions_slots),
                subtitle = Lang.t("Block partition scan and A/B slot control", "Pindai partisi blok dan kontrol slot A/B", "Detecção de partições de bloco e controle de slots A/B"),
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
                    SectionLabel(Lang.t("Block partitions", "Partisi blok", "Partições de bloco"))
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
                        text = Lang.string(R.string.v2_scan_partitions),
                        onClick = { controller.refreshPartitions() },
                        enabled = !controller.partitionsLoading,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryAction(
                        text = Lang.t("Refresh device", "Muat ulang perangkat", "Atualizar dispositivo"),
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
                        text = Lang.string(R.string.v2_no_partitions_loaded_yet),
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
                        text = "${Lang.t("Mounted", "Terpasang", "Montado")}: ${part.mountPoint}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Panel {
                SectionLabel(Lang.string(R.string.v2_slot_operations))
                Spacer(Modifier.height(6.dp))
                val slot = controller.device.slot
                KeyValueRow(
                    Lang.string(R.string.v2_current_slot),
                    slot.ifBlank { Lang.string(R.string.no_ab_slots) },
                    mono = true
                )
                Spacer(Modifier.height(6.dp))
                XFTextField(
                    value = mirrorPart,
                    onValueChange = { mirrorPart = it },
                    label = Lang.t("Partition to copy", "Partisi yang disalin", "Partição a copiar")
                )
                Spacer(Modifier.height(8.dp))
                SecondaryAction(
                    text = Lang.string(R.string.v2_copy_active_slot_to_inactive),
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
                        text = Lang.t("Set slot A", "Set slot A", "Definir slot A"),
                        onClick = { confirmSlot = "_a" },
                        enabled = slot.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryAction(
                        text = Lang.t("Set slot B", "Set slot B", "Definir slot B"),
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
            title = Lang.string(R.string.v2_switch_active_slot_question),
            message = Lang.t("The device will try to boot from slot ${pendingSlot.uppercase()} on the next reboot via bootctl.", "Perangkat akan mencoba boot dari slot ${pendingSlot.uppercase()} pada reboot berikutnya melalui bootctl.", "O dispositivo tentará iniciar pelo slot ${pendingSlot.uppercase()} na próxima reinicialização via bootctl."),
            confirmLabel = Lang.string(R.string.v2_switch_slot),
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
            title = Lang.string(R.string.v2_copy_slot_data_question),
            message = Lang.t("Copies ${mirrorPart.trim()} from the active slot to the inactive slot. Both slots must exist and the target must be at least as large.", "Menyalin ${mirrorPart.trim()} dari slot aktif ke slot nonaktif. Kedua slot harus ada dan target harus cukup besar.", "Copia ${mirrorPart.trim()} do slot ativo para o inativo. Ambos devem existir e o destino deve ter tamanho igual ou maior."),
            confirmLabel = Lang.t("Copy now", "Salin sekarang", "Copiar agora"),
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
                title = Lang.string(R.string.v2_super_dynamic_partitions),
                subtitle = Lang.t("Inspect and manage logical partitions inside super", "Periksa dan kelola partisi logis di dalam super", "Inspecionar e gerenciar partições lógicas dentro de super"),
                onBack = { controller.toolPage = null }
            )
        }

        item {
            Panel {
                SectionLabel(Lang.t("lpdump", "lpdump", "lpdump"))
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PrimaryAction(
                        text = Lang.t("Load lpdump", "Muat lpdump", "Carregar lpdump"),
                        onClick = { controller.loadSuperInfo() },
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryAction(
                        text = Lang.t("Backup metadata", "Backup metadata", "Backup de metadados"),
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
                        text = Lang.t("Logical partitions (${controller.logicalPartitions.size})", "Partisi logis (${controller.logicalPartitions.size})", "Partições lógicas (${controller.logicalPartitions.size})"),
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
                KeyValueRow(Lang.t("Group", "Grup", "Grupo"), lp.group.ifBlank { "-" }, mono = true)
                KeyValueRow(Lang.string(R.string.v2_size), formatBytes(lp.sizeBytes), mono = true)
                if (lp.attributes.isNotBlank()) {
                    KeyValueRow(Lang.t("Attributes", "Atribut", "Atributos"), lp.attributes, mono = true)
                }
            }
        }

        item {
            Panel {
                SectionLabel(Lang.t("Live resize", "Ubah ukuran langsung", "Redimensionamento em execução"))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = Lang.t("Uses lptools to attempt an online resize. This is experimental and depends on the device's dynamic partition tooling.", "Memakai lptools untuk mencoba mengubah ukuran secara online. Fitur ini eksperimental dan bergantung pada dukungan partisi dinamis perangkat.", "Usa lptools para tentar redimensionar em execução. É experimental e depende das ferramentas de partições dinâmicas do dispositivo."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                XFTextField(
                    value = resizePart,
                    onValueChange = { resizePart = it },
                    label = Lang.t("Logical partition", "Partisi logis", "Partição lógica")
                )
                Spacer(Modifier.height(8.dp))
                XFTextField(
                    value = resizeMb,
                    onValueChange = { resizeMb = it },
                    label = Lang.t("New size (MB)", "Ukuran baru (MB)", "Novo tamanho (MB)")
                )
                Spacer(Modifier.height(10.dp))
                SecondaryAction(
                    text = Lang.t("Attempt live resize", "Coba ubah ukuran langsung", "Tentar redimensionar em execução"),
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
                SectionLabel(Lang.t("Offline repack plan", "Rencana pembuatan ulang offline", "Plano de reconstrução offline"))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = Lang.t("Builds lpmake commands from the loaded lpdump. Expects extracted partition images at <workDir>/<name>.img.", "Menyusun perintah lpmake dari lpdump yang dimuat. Membutuhkan image partisi hasil ekstrak di <workDir>/<name>.img.", "Gera comandos lpmake a partir do lpdump carregado. Espera imagens extraídas em <workDir>/<name>.img."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                XFTextField(
                    value = superImg,
                    onValueChange = { superImg = it },
                    label = Lang.t("Source super image", "Image super sumber", "Imagem super de origem"),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                XFTextField(
                    value = workDir,
                    onValueChange = { workDir = it },
                    label = Lang.t("Work directory", "Direktori kerja", "Diretório de trabalho"),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                XFTextField(
                    value = outSuper,
                    onValueChange = { outSuper = it },
                    label = Lang.t("Output super image", "Image super keluaran", "Imagem super de saída"),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                SecondaryAction(
                    text = Lang.t("Build repack plan", "Susun rencana pembuatan ulang", "Gerar plano de reconstrução"),
                    onClick = { controller.buildOfflineSuperPlan(superImg, workDir, outSuper) },
                    enabled = controller.logicalPartitions.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (controller.superPlan.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    MonoBlock(text = controller.superPlan, maxHeight = 220)
                    Spacer(Modifier.height(8.dp))
                    SecondaryAction(
                        text = Lang.t("Copy plan", "Salin rencana", "Copiar plano"),
                        onClick = { controller.copyText("Super repack plan", controller.superPlan) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun templateTitle(name: String): String = when (name) {
    "Check Slot & Partitions" -> Lang.t("Check Slot & Partitions", "Cek slot & partisi", "Verificar slot e partições")
    "Backup Boot to SDCard" -> Lang.t("Backup Boot to SDCard", "Backup boot ke SD card", "Backup de boot para SDCard")
    "Check Verity & Encryption" -> Lang.t("Check Verity & Encryption", "Cek verity & enkripsi", "Verificar verity e criptografia")
    "Restorecon Userdata/Data" -> Lang.t("Restorecon Userdata/Data", "Restorecon userdata/data", "Restorecon em Userdata/Data")
    else -> name
}

private fun templateDesc(name: String): String = when (name) {
    "Check Slot & Partitions" -> Lang.t("Print active slot and available partitions with JavaScript", "Tampilkan slot aktif dan partisi yang tersedia dengan JavaScript", "Exibir slot ativo e partições disponíveis com JavaScript")
    "Backup Boot to SDCard" -> Lang.t("Copy the current boot partition to /sdcard/XFLasher_manual_boot.img", "Salin partisi boot saat ini ke /sdcard/XFLasher_manual_boot.img", "Copiar a partição boot atual para /sdcard/XFLasher_manual_boot.img")
    "Check Verity & Encryption" -> Lang.t("Show AVB/verity/encryption properties with a JavaScript loop", "Tampilkan properti AVB, verity, dan enkripsi dengan loop JavaScript", "Exibir propriedades AVB/verity/criptografia com um loop JavaScript")
    "Restorecon Userdata/Data" -> Lang.t("Run restorecon on /data and /metadata and check both exit codes", "Jalankan restorecon pada /data dan /metadata lalu periksa kode keluarnya", "Executar restorecon em /data e /metadata e verificar ambos os códigos de saída")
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
                title = Lang.string(R.string.v2_javascript_automation),
                subtitle = Lang.t("Structured ES6 scripts with the xf root API", "Skrip ES6 terstruktur dengan API root xf", "Scripts ES6 estruturados com a API root xf"),
                onBack = { controller.toolPage = null }
            )
        }

        item {
            Notice(
                text = Lang.t("Use xf.sh(command), xf.run(command), xf.prop(name), xf.partition(name), xf.slot(), xf.sha256(path), xf.exists(path), xf.read(path), xf.log(text), and xf.sleep(ms). Variables SLOT, PART_DIR, LOG_FILE, TMP_DIR, and BLOCK_* are also available.", "Gunakan xf.sh(perintah), xf.run(perintah), xf.prop(nama), xf.partition(nama), xf.slot(), xf.sha256(path), xf.exists(path), xf.read(path), xf.log(teks), dan xf.sleep(ms). Variabel SLOT, PART_DIR, LOG_FILE, TMP_DIR, dan BLOCK_* juga tersedia.", "Use xf.sh(command), xf.run(command), xf.prop(name), xf.partition(name), xf.slot(), xf.sha256(path), xf.exists(path), xf.read(path), xf.log(text) e xf.sleep(ms). As variáveis SLOT, PART_DIR, LOG_FILE, TMP_DIR e BLOCK_* também estão disponíveis."),
                color = MaterialTheme.colorScheme.primary
            )
        }

        item {
            Panel {
                SectionLabel(Lang.t("Templates", "Template", "Modelos"))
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
                    label = Lang.string(R.string.v2_javascript_script),
                    singleLine = false,
                    minLines = 10
                )
                Spacer(Modifier.height(10.dp))
                ConfirmedAction(
                            text = Lang.string(R.string.v2_run_script),
                            message = Lang.string(R.string.v2_script_warn),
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
                    controller.message = Lang.t("Could not read ZIP file", "Gagal membaca file ZIP", "Não foi possível ler o arquivo ZIP")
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
                    controller.message = Lang.t("Could not read boot image", "Gagal membaca boot image", "Não foi possível ler a imagem de boot")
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
                    controller.message = Lang.t("Could not read file", "Gagal membaca file", "Não foi possível ler o arquivo")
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
                title = Lang.string(R.string.v2_inspect_files),
                subtitle = Lang.t("ZIP contents, boot image headers, kernel, and hashes", "Isi ZIP, header image boot, kernel, dan hash", "Conteúdo ZIP, cabeçalhos de imagens de boot, kernel e hashes"),
                onBack = { controller.toolPage = null }
            )
        }

        item {
            Panel {
                SectionLabel(Lang.t("ZIP inspector", "Pemeriksa ZIP", "Inspetor de ZIP"))
                Spacer(Modifier.height(6.dp))
                val zf = zipFile
                if (zf != null) {
                    KeyValueRow(Lang.string(R.string.v2_file), zf.name, mono = true)
                    KeyValueRow(Lang.string(R.string.v2_size), formatBytes(zf.length()))
                    KeyValueRow(Lang.string(R.string.v2_entries), controller.zipEntries.size.toString())
                } else {
                    Text(
                        text = Lang.t("Select a ZIP file to list its entries.", "Pilih file ZIP untuk melihat daftar entrinya.", "Selecione um arquivo ZIP para listar suas entradas."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                SecondaryAction(
                    text = Lang.t("Select ZIP file", "Pilih file ZIP", "Selecionar arquivo ZIP"),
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
                SectionLabel(Lang.t("Boot image inspector", "Pemeriksa image boot", "Inspetor de imagens de boot"))
                Spacer(Modifier.height(6.dp))
                val bf = bootFile
                if (bf != null) {
                    KeyValueRow(Lang.string(R.string.v2_file), bf.name, mono = true)
                    KeyValueRow(Lang.string(R.string.v2_size), formatBytes(bf.length()))
                } else {
                    Text(
                        text = Lang.t("Select a boot / vendor_boot / init_boot image.", "Pilih image boot / vendor_boot / init_boot.", "Selecione uma imagem boot / vendor_boot / init_boot."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                SecondaryAction(
                    text = Lang.string(R.string.v2_select_boot_image),
                    onClick = { bootPicker.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                )
                val info = controller.bootInfo
                if (info != null) {
                    Spacer(Modifier.height(10.dp))
                    KeyValueRow(Lang.t("Magic", "Magic", "Magic"), info.magic, mono = true)
                    KeyValueRow(Lang.t("Header version", "Versi header", "Versão do cabeçalho"), "${info.headerVersion} (${if (info.isVendorBoot) "vendor_boot" else "boot"})", mono = true)
                    KeyValueRow(Lang.t("Header size", "Ukuran header", "Tamanho do cabeçalho"), formatBytes(info.headerSize.toLong()), mono = true)
                    KeyValueRow(Lang.t("Kernel", "Kernel", "Kernel"), formatBytes(info.kernelSize), mono = true)
                    KeyValueRow(Lang.t("Ramdisk", "Ramdisk", "Ramdisk"), formatBytes(info.ramdiskSize), mono = true)
                    KeyValueRow(Lang.t("Second", "Second", "Second"), formatBytes(info.secondSize), mono = true)
                    KeyValueRow(Lang.t("DTB", "DTB", "DTB"), formatBytes(info.dtbSize), mono = true)
                    KeyValueRow(Lang.t("Page size", "Ukuran page", "Tamanho da página"), info.pageSize.toString(), mono = true)
                    KeyValueRow(Lang.t("OS version", "Versi OS", "Versão do sistema"), info.osVersion.toString(), mono = true)
                    KeyValueRow(Lang.t("Product name", "Nama produk", "Nome do produto"), info.name.ifBlank { "-" }, mono = true)
                    if (info.cmdline.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = Lang.t("Cmdline", "Cmdline", "Cmdline"),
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
                    SectionLabel(Lang.t("Kernel", "Kernel", "Kernel"))
                    Spacer(Modifier.height(4.dp))
                    KeyValueRow(Lang.t("Version", "Versi", "Versão"), kernel.version ?: "-", mono = true)
                    KeyValueRow(Lang.t("KMI", "KMI", "KMI"), kernel.kmi ?: "-", mono = true)
                    KeyValueRow(Lang.t("Compression", "Kompresi", "Compactação"), kernel.compression, mono = true)
                    KeyValueRow(Lang.string(R.string.v2_size), formatBytes(kernel.sizeBytes), mono = true)
                    KeyValueRow(Lang.t("Running kernel", "Kernel berjalan", "Kernel em execução"), kernel.runningKernel ?: "-", mono = true)
                }
            }
        }

        item {
            Panel {
                SectionLabel(Lang.t("Hash center", "Pemeriksa hash", "Central de hashes"))
                Spacer(Modifier.height(8.dp))
                val hf = hashFile
                if (hf != null) {
                    KeyValueRow(Lang.string(R.string.v2_file), hf.name, mono = true)
                    KeyValueRow(Lang.string(R.string.v2_size), formatBytes(hf.length()))
                    Spacer(Modifier.height(8.dp))
                }
                SecondaryAction(
                    text = Lang.t("Select file", "Pilih file", "Selecionar arquivo"),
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
                    text = Lang.t("Compute hash", "Hitung hash", "Calcular hash"),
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
                        text = Lang.t("Copy hash", "Salin hash", "Copiar hash"),
                        onClick = { controller.copyText("Hash", controller.hashResult) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(10.dp))
                XFTextField(
                    value = expected,
                    onValueChange = { expected = it },
                    label = Lang.t("Expected hash to verify", "Hash pembanding", "Hash esperado para verificação")
                )
                Spacer(Modifier.height(8.dp))
                SecondaryAction(
                    text = Lang.t("Verify hash", "Verifikasi hash", "Verificar hash"),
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
                title = Lang.string(R.string.v2_flash_history),
                subtitle = Lang.t("Stored locally, up to 50 most recent operations", "Disimpan lokal, maksimal 50 operasi terakhir", "Armazenado localmente, até 50 operações recentes"),
                onBack = { controller.toolPage = null }
            )
        }

        if (controller.history.isEmpty()) {
            item {
                Panel {
                    EmptyState(
                        title = Lang.t("No history yet", "Belum ada riwayat", "Nenhum histórico ainda"),
                        body = Lang.t("Flash or restore operations will be recorded here.", "Operasi flash atau pemulihan akan tercatat di sini.", "Operações de flash ou restauração serão registradas aqui.")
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
                            text = if (ok) Lang.t("success", "berhasil", "sucesso") else Lang.t("failed, code ${record.exitCode}", "gagal, kode ${record.exitCode}", "falha, código ${record.exitCode}"),
                            color = if (ok) StatusOk else StatusDanger
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    KeyValueRow(Lang.t("Source", "Sumber", "Origem"), record.sourceName, mono = true)
                    KeyValueRow(Lang.string(R.string.v2_size), formatBytes(record.sizeBytes))
                    KeyValueRow(Lang.t("Duration", "Durasi", "Duração"), "${record.durationMs} ms")
                    KeyValueRow(Lang.t("Time", "Waktu", "Horário"), formatTime(record.timestamp), mono = true)
                    if (!record.sha256.isNullOrBlank()) {
                        KeyValueRow("SHA256", record.sha256, mono = true)
                    }
                    KeyValueRow(
                        Lang.t("Native engine", "Mesin native", "Mecanismo nativo"),
                        if (record.usedNative) Lang.t("yes", "ya", "sim") else Lang.t("no", "tidak", "não")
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
                    text = Lang.string(R.string.v2_refresh),
                    onClick = { controller.refreshHistory() },
                    modifier = Modifier.weight(1f)
                )
                SecondaryAction(
                    text = Lang.string(R.string.v2_export_diagnostics),
                    onClick = { controller.exportDiagnostics() },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SettingsPage(controller: AppController, onLanguage: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.string(R.string.v2_settings),
                subtitle = Lang.t("Flash behavior, appearance, and diagnostics", "Perilaku flash, tampilan, dan diagnostik", "Comportamento do flash, aparência e diagnósticos"),
                onBack = { controller.toolPage = null }
            )
        }

        item {
            Panel {
                SettingRow(Lang.string(R.string.v2_language), Lang.displayName(), onClick = onLanguage)
            }
        }

        item {
            Panel {
                SectionLabel(Lang.t("Flash preferences", "Preferensi flash", "Preferências de flash"))
                Spacer(Modifier.height(4.dp))
                SwitchRow(
                    title = Lang.string(R.string.ui_keep_screen_on_while_flashing),
                    subtitle = Lang.t("Keep display awake during operations", "Layar tetap menyala selama operasi", "Manter a tela ligada durante operações"),
                    checked = controller.keepScreenOn,
                    onCheckedChange = { controller.setBoolPref("keep_screen_on", it) }
                )
                SwitchRow(
                    title = Lang.t("Terminal progress animation", "Animasi progres terminal", "Animação de progresso do terminal"),
                    checked = controller.enableAnim,
                    onCheckedChange = { controller.setBoolPref("enable_anim", it) }
                )
                SwitchRow(
                    title = Lang.t("Auto-backup before .img flash", "Backup otomatis sebelum menulis .img", "Backup automático antes do flash de .img"),
                    checked = controller.optAutoBackup,
                    onCheckedChange = { controller.setBoolPref("auto_backup", it) }
                )
                SwitchRow(
                    title = Lang.t("Check partition vs image size", "Cek ukuran partisi vs image", "Comparar tamanho da partição e da imagem"),
                    checked = controller.checkSizePref,
                    onCheckedChange = { controller.setBoolPref("check_size", it) }
                )
                SwitchRow(
                    title = Lang.t("Auto-reboot after successful flash", "Mulai ulang otomatis setelah flash berhasil", "Reiniciar automaticamente após flash bem-sucedido"),
                    subtitle = Lang.t("Waits 1.5 seconds before rebooting", "Menunggu 1,5 detik sebelum mulai ulang", "Aguarda 1,5 segundo antes de reiniciar"),
                    checked = controller.autoRebootPref,
                    onCheckedChange = { controller.setBoolPref("auto_reboot", it) }
                )
                SwitchRow(
                    title = Lang.t("Save log to /sdcard/XFLasher_logs", "Simpan log ke /sdcard/XFLasher_logs", "Salvar log em /sdcard/XFLasher_logs"),
                    checked = controller.saveLogPref,
                    onCheckedChange = { controller.setBoolPref("save_log_file", it) }
                )
                SwitchRow(
                    title = Lang.t("Vibrate when finished", "Getar saat selesai", "Vibrar ao terminar"),
                    checked = controller.vibratePref,
                    onCheckedChange = { controller.setBoolPref("vibrate_done", it) }
                )
            }
        }

        item {
            Panel {
                com.xflasher.app.TerminalFontSlider(controller)
            }
        }

        item {
            Panel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionLabel(Lang.t("Tool availability", "Ketersediaan tool", "Ferramentas disponíveis"))
                    SecondaryAction(
                        text = if (controller.binaryProbing) Lang.string(R.string.ui_checking) else Lang.t("Check", "Periksa", "Verificar"),
                        onClick = { controller.probeAllBinaries() },
                        enabled = !controller.binaryProbing
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Lang.t("Checks which root and image tools are available on this device.", "Memeriksa tool root dan image yang tersedia di perangkat ini.", "Verifica quais ferramentas de root e manipulação de imagens estão disponíveis neste dispositivo."),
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
                            value = path ?: Lang.t("not found", "tidak ditemukan", "Não encontrado"),
                            mono = true,
                            valueColor = if (path != null) StatusOk else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Panel {
                SectionLabel(Lang.t("Maintenance", "Perawatan", "Manutenção"))
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                Text(
                    text = Lang.t("Clearing cache removes copied input files and resets the current selection.", "Membersihkan cache menghapus file input salinan dan mereset pilihan saat ini.", "Limpar o cache remove as cópias dos arquivos de entrada e redefine a seleção atual."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
