package com.xflasher.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.preference.SwitchPreference
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SettingsScreen(
    wallpaper: Wallpaper,
    contentBottom: androidx.compose.ui.unit.Dp,
    onLanguage: () -> Unit,
    onClearCache: () -> Unit,
    controller: AppController,
) {
    val appearance = LocalAppearance.current
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("xflasher_prefs", Context.MODE_PRIVATE) }

    @Composable
    fun Toggle(title: String, subtitle: String, key: String, default: Boolean) {
        var checked by remember { mutableStateOf(prefs.getBoolean(key, default)) }
        ToggleRow(title, subtitle, checked) {
            checked = it
            controller.setBoolPref(key, it)
        }
    }

    Column(
        Modifier.fillMaxSize().background(if (wallpaper.image == null) colors.background else Color.Transparent)
            .verticalScroll(rememberScrollState())
            .padding(bottom = contentBottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onBackground,
            )
            Panel(Modifier.padding(top = 10.dp), stringResource(R.string.ui_appearance)) {
                ChoiceRow(stringResource(R.string.style_title), UiStyle.entries.map { it.title }, appearance.style.ordinal) {
                    appearance.selectStyle(UiStyle.entries[it])
                }
                if (appearance.style != UiStyle.GLASS) {
                    NavigationStyleRow(appearance)
                }
                ChoiceRow(stringResource(R.string.mode_title), ColorMode.entries.map { stringResource(it.title) }, appearance.mode.ordinal) {
                    appearance.selectMode(ColorMode.entries[it])
                }
                if (appearance.style == UiStyle.MIUIX) {
                    ToggleRow(
                        stringResource(R.string.optical_effects),
                        stringResource(R.string.optical_effects_summary),
                        appearance.effects,
                        appearance::enableEffects,
                    )
                }
                ChoiceRow(
                    if (Lang.getLanguage() == "pt-BR") "Nomes na barra flutuante" else Lang.t("Navigation labels", "Label navigasi"),
                    if (Lang.getLanguage() == "pt-BR") listOf("Somente ícones", "Nomes abaixo", "Nome lateral expansível")
                    else listOf(Lang.t("Icons only", "Ikon saja"), Lang.t("Labels below", "Label di bawah"), Lang.t("Expandable side label", "Label samping")),
                    appearance.navigationLabelMode, appearance::selectNavigationLabelMode,
                )
                val pt = Lang.getLanguage() == "pt-BR"
                ToggleRow(
                    if (pt) "Efeitos dos cards" else Lang.t("Card effects", "Efek kartu"),
                    if (pt) "Desfoque e transparência dos cards" else Lang.t("Card blur and transparency", "Blur dan transparansi kartu"),
                    appearance.cardEffects, appearance::enableCardEffects,
                )
                if (appearance.cardEffects) {
                    CardEffectSlider(
                        if (pt) "Desfoque" else Lang.t("Blur", "Blur"),
                        appearance.cardBlur, 0f..60f, "dp",
                        appearance::changeCardBlur, appearance::saveCardEffects,
                    )
                    CardEffectSlider(
                        if (pt) "Transparência" else Lang.t("Transparency", "Transparansi"),
                        appearance.cardTransparency, 0f..100f, "%",
                        appearance::changeCardTransparency, appearance::saveCardEffects,
                    )
                }
                ChoiceRow(
                    if (pt) "Intensidade das animações" else Lang.t("Animation intensity", "Intensitas animasi"),
                    if (pt) listOf("Desativada", "Reduzida", "Padrão", "Intensa")
                    else listOf(Lang.t("Off", "Nonaktif"), Lang.t("Reduced", "Rendah"), Lang.t("Default", "Standar"), Lang.t("Intense", "Intens")),
                    appearance.animationIntensity, appearance::selectAnimationIntensity,
                )
                ToggleRow(
                    if (pt) "Economia automática" else Lang.t("Automatic power saving", "Hemat daya otomatis"),
                    if (appearance.economyActive) {
                        if (pt) "Ativa: desfoque e animações reduzidos" else Lang.t("Active: reduced blur and animations", "Aktif: blur dan animasi dikurangi")
                    } else {
                        if (pt) "Reduz os efeitos quando a economia de bateria do Android está ativa" else Lang.t("Reduce effects when Android Battery Saver is on", "Kurangi efek saat penghemat baterai Android aktif")
                    },
                    appearance.automaticEconomy, appearance::enableAutomaticEconomy,
                )
                TerminalFontSlider(controller)
            }

            Panel(Modifier.padding(top = 10.dp), stringResource(R.string.wallpaper_category)) {
                WallpaperControls(wallpaper)
            }

            Panel(Modifier.padding(top = 10.dp), stringResource(R.string.ui_general)) {
                SettingRow(stringResource(R.string.ui_language), Lang.displayName(), onClick = onLanguage)
                Toggle(stringResource(R.string.ui_keep_screen_on_while_flashing), stringResource(R.string.ui_keep_the_display_awake), "keep_screen_on", true)
                Toggle(stringResource(R.string.ui_terminal_animation), stringResource(R.string.ui_status_and_spinner_during_flashing), "enable_anim", true)
                Toggle(stringResource(R.string.ui_vibrate_when_flash_completes), stringResource(R.string.ui_vibrate_when_flashing_finishes), "vibrate_done", true)
                Toggle(stringResource(R.string.ui_save_log), "/sdcard/XFLasher_logs/", "save_log_file", true)
            }

            Panel(Modifier.padding(top = 10.dp), stringResource(R.string.ui_advanced)) {
                Toggle(stringResource(R.string.ui_back_up_before_img_flash), stringResource(R.string.ui_back_up_the_target_partition_before_writing), "auto_backup", false)
                Toggle(stringResource(R.string.ui_check_partition_and_img_size), stringResource(R.string.ui_compare_sizes_before_flashing), "check_size", true)
                Toggle(stringResource(R.string.ui_reboot_after_successful_flash), stringResource(R.string.ui_reboots_1_5_s_after_success), "auto_reboot", false)
                SettingRow(stringResource(R.string.ui_clear_temporary_files), stringResource(R.string.ui_removes_the_selected_img_zip_copies), onClick = onClearCache)
                SettingRow(
                    Lang.string(R.string.v2_export_diagnostics), "",
                    onClick = { controller.exportDiagnostics() },
                )
            }

            Panel(Modifier.padding(top = 10.dp), when (Lang.getLanguage()) { "pt-BR" -> "Ferramentas disponíveis"; else -> Lang.t("Tool availability", "Ketersediaan tool") }) {
                SettingRow(
                    when (Lang.getLanguage()) { "pt-BR" -> "Verificar"; else -> Lang.t("Check", "Periksa") },
                    when (Lang.getLanguage()) { "pt-BR" -> "Verifica quais ferramentas de root e manipulação de imagens estão disponíveis neste dispositivo."; else -> Lang.t("Checks which root and image tools are available on this device.", "Memeriksa tool root dan image yang tersedia di perangkat ini.") },
                    onClick = if (controller.binaryProbing) null else { { controller.probeAllBinaries() } },
                )
                if (controller.binaryProbing) {
                    androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 14.dp))
                }
                for ((name, path) in controller.binaryProbes) {
                    SettingRow(name, path ?: when (Lang.getLanguage()) { "pt-BR" -> "Não encontrado"; else -> Lang.t("not found", "tidak ditemukan") })
                }
            }
        }
    }
}

@Composable
private fun CardEffectSlider(
    title: String, value: Float, range: ClosedFloatingPointRange<Float>, unit: String,
    onChange: (Float) -> Unit, onFinished: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
            Text("${value.roundToInt()}$unit", color = MaterialTheme.colorScheme.primary)
        }
        AppSlider(title, value, onChange, range, onFinished)
    }
}

@Composable
internal fun TerminalFontSlider(controller: AppController) {
    val title = stringResource(R.string.ui_terminal_font_size)
    val size = controller.terminalFontSize
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
            Text("${size}sp", color = MaterialTheme.colorScheme.primary)
        }
        AppSlider(
            label = title,
            value = size.toFloat(),
            valueRange = 10f..24f,
            steps = 13,
            onValueChange = { controller.terminalFontSize = it.roundToInt() },
            onValueChangeFinished = controller::saveTerminalFont,
        )
        Text(
            "XFLasher • boot.img",
            fontFamily = FontFamily.Monospace,
            fontSize = size.sp,
            lineHeight = (size + 5).sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun SettingRow(title: String, subtitle: String, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    if (LocalAppearance.current.style == UiStyle.MIUIX) {
        BasicComponent(
            title = title, summary = subtitle.ifBlank { null }, onClick = onClick,
            endActions = { trailing() },
        )
        return
    }
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = colors.onSurface, fontSize = 14.sp)
            if (subtitle.isNotBlank()) Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
        }
        trailing()
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val appearance = LocalAppearance.current
    if (appearance.style == UiStyle.MIUIX) {
        SwitchPreference(
            checked, onChange, title, summary = subtitle
        )
    } else {
        SettingRow(title, subtitle, onClick = { onChange(!checked) }) {
            if (appearance.glass) GlassToggle(title, checked, glass = true, onChange = onChange)
            else androidx.compose.material3.Switch(checked, onCheckedChange = null)
        }
    }
}

@Composable
private fun ChoiceRow(title: String, choices: List<String>, selected: Int, select: (Int) -> Unit) {
    val sheet = LocalSelection.current
    SettingRow(title, choices[selected], onClick = { sheet.choices(title, choices, selected, choose = select) })
}
