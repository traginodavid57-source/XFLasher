package com.xflasher.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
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

private val Screen = Color(0xFF0D0E13)
private val RowColor = Color(0xFF181A22) // must match the GlassToggle backdrop
private val Muted = Color(0xFF9CA3AF)
private val Accent = Color(0xFF83B9FF)

@Composable
internal fun SettingsScreen(
    glass: Boolean,
    onGlassChange: (Boolean) -> Unit,
    wallpaper: Wallpaper,
    onLanguage: () -> Unit,
    onClearCache: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("xflasher_prefs", Context.MODE_PRIVATE) }
    var fontSize by remember { mutableIntStateOf(prefs.getInt("terminal_font_size", 11)) }

    @Composable
    fun Toggle(title: String, subtitle: String, key: String, default: Boolean) {
        var checked by remember { mutableStateOf(prefs.getBoolean(key, default)) }
        SettingRow(title, subtitle) {
            GlassToggle(title, checked, glass) {
                checked = it
                prefs.edit().putBoolean(key, it).apply()
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Accent)) {
    Column(
        Modifier.fillMaxSize().background(if (wallpaper.image == null) Screen else Color.Transparent)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(Lang.t("Settings", "Pengaturan"), Modifier.padding(top = 16.dp), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)

            Section(Lang.t("Appearance", "Tampilan"))
            var liquid by remember { mutableStateOf(prefs.getBoolean("liquid_glass", true)) }
            listOf(true to "Liquid Glass", false to "Material 3").forEach { (value, name) ->
                val choose = {
                    liquid = value
                    prefs.edit().putBoolean("liquid_glass", value).apply()
                    onGlassChange(value)
                }
                SettingRow(name, Lang.t("Navigation and switch style", "Gaya navigasi dan sakelar"), onClick = choose) {
                    RadioButton(selected = liquid == value, onClick = choose)
                }
            }
            SettingRow(Lang.t("Terminal font size", "Ukuran font terminal"), "${fontSize}sp", onClick = {
                fontSize = when (fontSize) { 11 -> 13; 13 -> 15; else -> 11 }
                prefs.edit().putInt("terminal_font_size", fontSize).apply()
            })

            Section("Wallpaper")
            WallpaperControls(wallpaper)

            Section(Lang.t("General", "Umum"))
            SettingRow(Lang.t("Language", "Bahasa"), if (Lang.isIndo()) "Bahasa Indonesia" else "English", onClick = onLanguage)
            Toggle(Lang.t("Keep screen on while flashing", "Layar tetap menyala saat flash"), Lang.t("Keep the display awake", "Layar tidak mati"), "keep_screen_on", true)
            Toggle(Lang.t("Terminal animation", "Animasi terminal"), Lang.t("Status and spinner during flashing", "Status dan spinner saat flashing"), "enable_anim", true)
            Toggle(Lang.t("Vibrate when flash completes", "Getar saat flash selesai"), Lang.t("Vibrate when flashing finishes", "Bergetar ketika flashing berakhir"), "vibrate_done", true)
            Toggle(Lang.t("Save log", "Simpan log"), "/sdcard/XFLasher_logs/", "save_log_file", true)

            Section(Lang.t("Advanced", "Lanjutan"))
            Toggle(Lang.t("Back up before .img flash", "Backup sebelum flash .img"), Lang.t("Back up the target partition before writing", "Backup partisi target sebelum menulis"), "auto_backup", false)
            Toggle(Lang.t("Check partition and .img size", "Cek ukuran partisi dan .img"), Lang.t("Compare sizes before flashing", "Bandingkan ukuran sebelum flash"), "check_size", true)
            Toggle(Lang.t("Reboot after successful flash", "Reboot setelah flash sukses"), Lang.t("Reboots 1.5 s after success", "Reboot 1,5 detik setelah sukses"), "auto_reboot", false)
            SettingRow(Lang.t("Clear temporary files", "Bersihkan file sementara"), Lang.t("Removes the selected .img / .zip copies", "Menghapus salinan .img / .zip terpilih"), onClick = onClearCache)
        }
    }
    }
}

@Composable
private fun Section(title: String) =
    Text(title, Modifier.padding(top = 20.dp, bottom = 6.dp).background(Screen).padding(horizontal = 4.dp), color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)

@Composable
internal fun SettingRow(title: String, subtitle: String, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().background(RowColor)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = Color.White, fontSize = 14.sp)
            Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        trailing()
    }
    HorizontalDivider(color = Screen)
}
