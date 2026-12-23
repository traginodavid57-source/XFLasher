package com.xflasher.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight

/** Page heading: plain on a solid background, on a panel only when a wallpaper is behind it. */
@Composable
internal fun PageHeader(overWallpaper: Boolean, content: @Composable ColumnScope.() -> Unit) {
    if (overWallpaper) Panel(content = content) else Column(Modifier.fillMaxWidth(), content = content)
}

/** Wallpaper layer that panels may sample. Null when there is nothing worth blurring. */
internal val LocalPanelBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * One group of related content. Only the backdrop is blurred, never the children.
 * Glass refracts, Miuix only blurs, Material stays a tonal surface.
 */
@Composable
internal fun Panel(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val style = LocalAppearance.current.style
    val dark = LocalAppearance.current.dark
    val colors = MaterialTheme.colorScheme
    val backdrop = LocalPanelBackdrop.current
    val shape = RoundedCornerShape(
        when (style) {
            UiStyle.GLASS -> 18.dp
            UiStyle.MIUIX -> 16.dp
            UiStyle.MATERIAL -> 12.dp
        }
    )
    val surface = when {
        backdrop == null || style == UiStyle.MATERIAL ->
            Modifier.clip(shape).background(colors.surfaceContainer.copy(alpha = .92f))
        style == UiStyle.GLASS -> Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(10.dp.toPx())
                lens(10.dp.toPx(), 16.dp.toPx())
            },
            highlight = { Highlight.Default },
            onDrawSurface = { drawRect(colors.surface.copy(alpha = if (dark) .56f else .62f)) },
        )
        else -> Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = { blur(20.dp.toPx()) },
            highlight = null,
            shadow = null,
            onDrawSurface = { drawRect(colors.surface.copy(alpha = .76f)) },
        )
    }
    val edge = if (style == UiStyle.GLASS && backdrop == null) {
        Modifier.border(1.dp, colors.outlineVariant.copy(alpha = .6f), shape)
    } else Modifier
    Column(modifier.fillMaxWidth().then(surface).then(edge).padding(vertical = 6.dp)) {
        if (title != null) Text(
            title,
            Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Medium,
        )
        content()
    }
}
