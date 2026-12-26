package com.xflasher.app

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import android.app.WallpaperManager
import android.os.ParcelFileDescriptor
import java.io.InputStream
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Custom background: a private copy of the picked image, so no storage permission is needed. */
internal class Wallpaper(private val context: Context) {
    private val prefs = context.getSharedPreferences("xflasher_prefs", Context.MODE_PRIVATE)
    private val file = File(context.filesDir, "wallpaper")

    var image by mutableStateOf<ImageBitmap?>(null)
        private set
    var source by mutableIntStateOf(prefs.getInt("wallpaper_source", 0))
        private set
    var busy by mutableStateOf(false)
        private set
    var dim by mutableFloatStateOf(prefs.getFloat("wallpaper_dim", DIM).coerceIn(0f, .9f))
    var blur by mutableFloatStateOf(prefs.getFloat("wallpaper_blur", 0f).coerceIn(0f, 24f))

    suspend fun load() {
        if (busy) return
        busy = true
        try {
            image = withContext(Dispatchers.IO) { if (file.exists()) decode(file) else null }
        } finally { busy = false }
    }

    private fun decode(source: File): ImageBitmap? = runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, info, _ ->
            require(!info.isAnimated)
            val longest = maxOf(info.size.width, info.size.height)
            require(longest in 1..65535)
            decoder.setTargetSampleSize((longest + 1599) / 1600)
        }.asImageBitmap()
    }.getOrNull()

    private fun copyImage(input: InputStream, temp: File) {
        input.use {
            temp.outputStream().use { output ->
                val buffer = ByteArray(32768)
                var total = 0
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    total += n
                    require(total <= 32 * 1024 * 1024)
                    output.write(buffer, 0, n)
                }
            }
        }
    }

    private fun snapshot(flag: Int, root: Boolean, temp: File) {
        val manager = WallpaperManager.getInstance(context)
        if (flag == WallpaperManager.FLAG_SYSTEM) require(manager.wallpaperInfo == null)
        if (!root) {
            val fd = requireNotNull(manager.getWallpaperFile(flag))
            copyImage(ParcelFileDescriptor.AutoCloseInputStream(fd), temp)
            return
        }
        // Only reached from the explicit read-only retry. No URI or user text enters the shell.
        val name = if (flag == WallpaperManager.FLAG_LOCK) "wallpaper_lock" else "wallpaper"
        val path = "/data/system/users/${android.os.Process.myUid() / 100000}/$name"
        val command = "for f in $path ${path}_orig; do " +
            "[ -f \"\$f\" ] && [ ! -L \"\$f\" ] && exec cat \"\$f\"; done; exit 1"
        val process = ProcessBuilder("su", "-c", command).redirectError(File("/dev/null")).start()
        try {
            copyImage(process.inputStream, temp)
            check(process.waitFor() == 0)
        } finally { process.destroy() }
    }

    suspend fun import(uri: Uri? = null, flag: Int = 0, root: Boolean = false): Boolean {
        if (busy) return false
        busy = true
        try {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val temp = File.createTempFile("wallpaper-", ".tmp", context.filesDir)
                    try {
                        if (uri != null) copyImage(requireNotNull(context.contentResolver.openInputStream(uri)), temp)
                        else snapshot(flag, root, temp)
                        val decoded = requireNotNull(decode(temp))
                        check(temp.renameTo(file))
                        decoded
                    } finally { temp.delete() }
                }.getOrNull()
            } ?: return false
            image = result
            source = flag
            prefs.edit().putInt("wallpaper_source", source).apply()
            return true
        } finally { busy = false }
    }

    fun remove() {
        if (!busy && (!file.exists() || file.delete())) {
            image = null
            source = 0
            prefs.edit().remove("wallpaper_source").apply()
        }
    }

    fun save() = prefs.edit().putFloat("wallpaper_dim", dim).putFloat("wallpaper_blur", blur).apply()

    fun reset() {
        dim = DIM
        blur = 0f
        save()
    }

    private companion object { const val DIM = 0.55f }
}

@Composable
internal fun WallpaperLayer(wallpaper: Wallpaper, modifier: Modifier) {
    val image = wallpaper.image ?: return
    // Keep the entire image within the theme's contrast range, including under bare headings.
    val colors = MaterialTheme.colorScheme
    val appearance = LocalAppearance.current
    val maxOpacity = if (appearance.dark) .4f else .3f
    val blur = if (appearance.economyActive) minOf(wallpaper.blur, 8f) else wallpaper.blur
    Box(modifier.clipToBounds().background(colors.background)) {
        Image(
            image, null,
            Modifier.fillMaxSize().then(
                if (Build.VERSION.SDK_INT >= 31 && blur > 0f) Modifier.blur(blur.dp) else Modifier
            ),
            contentScale = ContentScale.Crop,
            alpha = maxOpacity * (1f - wallpaper.dim),
        )
    }
}

@Composable
internal fun WallpaperControls(wallpaper: Wallpaper) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            if (!wallpaper.import(uri)) Toast.makeText(
                context, context.getString(R.string.ui_could_not_use_this_image), Toast.LENGTH_SHORT
            ).show()
        }
    }
    var denied by remember { mutableIntStateOf(0) }
    fun read(flag: Int, root: Boolean = false) {
        if (wallpaper.busy) return
        denied = 0
        scope.launch {
            if (!wallpaper.import(flag = flag, root = root)) {
                if (!root) denied = flag
                Toast.makeText(context, context.getString(R.string.ui_wallpaper_unavailable), Toast.LENGTH_LONG).show()
            }
        }
    }
    val selection = LocalSelection.current
    val title = stringResource(R.string.ui_choose_image)
    val sources = listOf(
        stringResource(R.string.ui_custom_background),
        stringResource(R.string.ui_home_screen),
        stringResource(R.string.ui_lock_screen),
    )
    val selected = if (wallpaper.image == null) -1 else when (wallpaper.source) {
        WallpaperManager.FLAG_SYSTEM -> 1
        WallpaperManager.FLAG_LOCK -> 2
        else -> 0
    }
    SettingRow(title, sources.getOrNull(selected).orEmpty(), onClick = {
        selection.choices(title, sources, selected) { index ->
            when (index) {
                0 -> picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                1 -> read(WallpaperManager.FLAG_SYSTEM)
                2 -> read(WallpaperManager.FLAG_LOCK)
            }
        }
    })
    if (denied != 0) {
        SettingRow(stringResource(R.string.ui_retry_with_root),
            stringResource(R.string.ui_read_only), onClick = { read(denied, true) })
    }
    if (wallpaper.image == null) return

    WallpaperLayer(wallpaper, Modifier.fillMaxWidth().height(140.dp))
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Text(stringResource(R.string.ui_dimming), color = MaterialTheme.colorScheme.onSurface)
        AppSlider(stringResource(R.string.ui_dimming), wallpaper.dim, { wallpaper.dim = it }, valueRange = 0f..0.9f, onValueChangeFinished = { wallpaper.save() })
        if (Build.VERSION.SDK_INT >= 31) {
            Text(stringResource(R.string.ui_blur), color = MaterialTheme.colorScheme.onSurface)
            AppSlider(stringResource(R.string.ui_blur), wallpaper.blur, { wallpaper.blur = it }, valueRange = 0f..24f, onValueChangeFinished = { wallpaper.save() })
        }
        Row {
            AppButton(stringResource(R.string.ui_reset), { wallpaper.reset() })
            AppButton(stringResource(R.string.ui_remove), { wallpaper.remove() }, Modifier.padding(start = 8.dp), role = ButtonRole.DESTRUCTIVE)
        }
    }
}
