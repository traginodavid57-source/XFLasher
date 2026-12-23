package com.xflasher.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.stringResource
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Checkbox as MiuixCheckbox
import top.yukonga.miuix.kmp.extra.SuperSwitch
import top.yukonga.miuix.kmp.extra.WindowDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SettingsScreen(
    wallpaper: Wallpaper,
    onLanguage: () -> Unit,
    onClearCache: () -> Unit,
) {
    val appearance = LocalAppearance.current
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("xflasher_prefs", Context.MODE_PRIVATE) }
    var fontSize by remember { mutableIntStateOf(prefs.getInt("terminal_font_size", 11)) }

    @Composable
    fun Toggle(title: String, subtitle: String, key: String, default: Boolean) {
        var checked by remember { mutableStateOf(prefs.getBoolean(key, default)) }
        ToggleRow(title, subtitle, checked) {
            checked = it
            prefs.edit().putBoolean(key, it).apply()
        }
    }

    Column(
        Modifier.fillMaxSize().background(if (wallpaper.image == null) colors.background else Color.Transparent)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
            Panel(Modifier.padding(top = 12.dp)) {
                Text(stringResource(R.string.settings_title), Modifier.padding(horizontal = 14.dp, vertical = 6.dp), color = colors.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.ui_appearance), Modifier.padding(horizontal = 14.dp, vertical = 6.dp), color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                ChoiceRow(stringResource(R.string.style_title), UiStyle.entries.map { it.title }, appearance.style.ordinal) {
                    appearance.selectStyle(UiStyle.entries[it])
                }
                ChoiceRow(stringResource(R.string.mode_title), ColorMode.entries.map { stringResource(it.title) }, appearance.mode.ordinal) {
                    appearance.selectMode(ColorMode.entries[it])
                }
                ToggleRow(
                    stringResource(R.string.optical_effects),
                    stringResource(R.string.optical_effects_summary),
                    appearance.effects,
                    appearance::enableEffects,
                )
                SettingRow(stringResource(R.string.ui_terminal_font_size), "${fontSize}sp", onClick = {
                    fontSize = when (fontSize) { 11 -> 13; 13 -> 15; else -> 11 }
                    prefs.edit().putInt("terminal_font_size", fontSize).apply()
                })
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
            }
        }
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
    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = colors.outlineVariant.copy(alpha = .5f))
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val appearance = LocalAppearance.current
    if (appearance.style == UiStyle.MIUIX) {
        SuperSwitch(
            checked, onChange, title, summary = subtitle
        )
    } else {
        SettingRow(title, subtitle, onClick = { onChange(!checked) }) {
            GlassToggle(title, checked, appearance.glass, onChange)
        }
    }
}

@Composable
private fun ChoiceRow(title: String, choices: List<String>, selected: Int, select: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    SettingRow(title, choices[selected], onClick = { open = true })
    val miuix = LocalAppearance.current.style == UiStyle.MIUIX
    val options: @Composable () -> Unit = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            choices.forEachIndexed { index, label ->
                SettingRow(label, "", onClick = { open = false; select(index) }) {
                    if (miuix) MiuixCheckbox(index == selected, null)
                    else RadioButton(index == selected, null)
                }
            }
        }
    }
    if (miuix) {
        WindowDialog(show = open, title = title, onDismissRequest = { open = false }, content = options)
    } else if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = options,
            confirmButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}
