package com.xflasher.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults

/** Page heading: plain on a solid background, on a panel only when a wallpaper is behind it. */
@Composable
internal fun PageHeader(overWallpaper: Boolean, content: @Composable ColumnScope.() -> Unit) {
    if (overWallpaper) Panel(content = content) else Column(Modifier.fillMaxWidth(), content = content)
}

/** Wallpaper layer that panels may sample. Null when there is nothing worth blurring. */
internal val LocalPanelBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * One group of related content, built with the same library as the style's navigation bar:
 * Kyant Backdrop for Glass, the Miuix Card for Miuix and the Material 3 Card for Material.
 */
@Composable
internal fun Panel(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val style = LocalAppearance.current.style
    val colors = MaterialTheme.colorScheme
    val backdrop = LocalPanelBackdrop.current
    val outer = modifier.fillMaxWidth()
    val body: @Composable ColumnScope.() -> Unit = {
        if (title != null) Text(
            title,
            Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Medium,
        )
        content()
    }
    when (style) {
        UiStyle.GLASS -> {
            val shape = RoundedCornerShape(22.dp)
            // Same recipe as the LiquidBottomTabs container.
            val surface = if (backdrop == null) {
                Modifier.clip(shape).background(colors.surfaceContainer)
            } else Modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(8.dp.toPx())
                    lens(24.dp.toPx(), 24.dp.toPx())
                },
                onDrawSurface = { drawRect(colors.surface.copy(alpha = .4f)) },
            )
            Column(outer.then(surface).padding(vertical = 6.dp), content = body)
        }
        UiStyle.MIUIX -> {
            val surface = colors.surfaceContainer
            MiuixCard(
                modifier = if (backdrop == null) outer else outer.drawBackdrop(
                    backdrop = backdrop,
                    shape = { RoundedCornerShape(16.dp) },
                    effects = { blur(24.dp.toPx()) },
                    highlight = null,
                    shadow = null,
                    onDrawSurface = { drawRect(surface.copy(alpha = .78f)) },
                ),
                cornerRadius = 16.dp,
                insideMargin = PaddingValues(vertical = 6.dp),
                colors = MiuixCardDefaults.defaultColors(
                    color = if (backdrop == null) surface else Color.Transparent,
                ),
                content = body,
            )
        }
        UiStyle.MATERIAL -> Card(
            modifier = outer,
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh.copy(alpha = .94f)),
        ) {
            Column(Modifier.padding(vertical = 6.dp), content = body)
        }
    }
}
