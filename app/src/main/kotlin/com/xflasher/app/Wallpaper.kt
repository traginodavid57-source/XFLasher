package com.xflasher.app

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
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
    var version by mutableIntStateOf(0)
        private set
    var dim by mutableFloatStateOf(prefs.getFloat("wallpaper_dim", DIM))
    var blur by mutableFloatStateOf(prefs.getFloat("wallpaper_blur", 0f))

    suspend fun load() {
        image = withContext(Dispatchers.IO) {
            if (file.exists()) decode(file) else null
        }
    }

    // Any failure (bad file, out of memory) falls back to the default background.
    private fun decode(source: File): ImageBitmap? = runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, info, _ ->
            val longest = maxOf(info.size.width, info.size.height)
            decoder.setTargetSampleSize(maxOf(1, (longest + 1599) / 1600))
        }.asImageBitmap()
    }.getOrNull()

    suspend fun import(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val temp = File(context.filesDir, "wallpaper.tmp")
        val ok = runCatching {
            context.contentResolver.openInputStream(uri)!!.use { input ->
                temp.outputStream().use { input.copyTo(it) }
            }
            decode(temp) != null && temp.renameTo(file)
        }.getOrDefault(false)
        temp.delete()
        ok
    }.also { if (it) version++ }

    fun remove() {
        file.delete()
        version++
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
    Box(modifier.clipToBounds()) {
        Image(
            image, null,
            Modifier.fillMaxSize().then(
                if (Build.VERSION.SDK_INT >= 31 && wallpaper.blur > 0f) Modifier.blur(wallpaper.blur.dp) else Modifier
            ),
            contentScale = ContentScale.Crop,
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = wallpaper.dim)))
    }
}

@Composable
internal fun WallpaperControls(wallpaper: Wallpaper) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            if (!wallpaper.import(uri)) Toast.makeText(
                context, Lang.t("Could not use this image", "Gambar tidak dapat digunakan"), Toast.LENGTH_SHORT
            ).show()
        }
    }
    SettingRow(
        Lang.t("Choose image", "Pilih gambar"),
        Lang.t("Custom background", "Latar belakang kustom"),
        onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
    )
    if (wallpaper.image == null) return

    WallpaperLayer(wallpaper, Modifier.fillMaxWidth().height(140.dp))
    Column(Modifier.fillMaxWidth().background(Color(0xFF181A22)).padding(horizontal = 12.dp)) {
        Text(Lang.t("Dimming", "Penggelapan"), color = Color.White)
        Slider(wallpaper.dim, { wallpaper.dim = it }, valueRange = 0.35f..0.9f, onValueChangeFinished = { wallpaper.save() })
        if (Build.VERSION.SDK_INT >= 31) {
            Text(Lang.t("Blur", "Buram"), color = Color.White)
            Slider(wallpaper.blur, { wallpaper.blur = it }, valueRange = 0f..24f, onValueChangeFinished = { wallpaper.save() })
        }
        Row {
            TextButton(onClick = { wallpaper.reset() }) { Text(Lang.t("Reset", "Atur ulang")) }
            TextButton(onClick = { wallpaper.remove() }) { Text(Lang.t("Remove", "Hapus")) }
        }
    }
}
