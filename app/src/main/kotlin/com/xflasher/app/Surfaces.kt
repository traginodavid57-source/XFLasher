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
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults


/** Wallpaper layer that panels may sample. Null when there is nothing worth blurring. */
internal val LocalPanelBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * One group of related content, using the current interface theme:
 * Kyant Backdrop for Glass, the Miuix Card for Miuix and the Material 3 Card for Material.
 */
@Composable
internal fun Panel(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val appearance = LocalAppearance.current
    val style = appearance.style
    val colors = MaterialTheme.colorScheme
    val backdrop = if (appearance.cardEffects) LocalPanelBackdrop.current else null
    val blurRadius = appearance.effectiveCardBlur.dp
    val opacity = 1f - appearance.cardTransparency / 100f
    val outer = modifier.fillMaxWidth()
    val body: @Composable ColumnScope.() -> Unit = {
        if (title != null) Text(
            title,
            Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Medium,
        )
        content()
    }
    val shape = RoundedCornerShape(when (style) {
        UiStyle.GLASS -> 14.dp
        UiStyle.MIUIX -> 16.dp
        UiStyle.MATERIAL -> 12.dp
    })
    val surface = if (style == UiStyle.MATERIAL) colors.surfaceContainerHigh else colors.surfaceContainer
    val fill = if (backdrop == null) surface else Color.Transparent
    val panel = if (backdrop == null) outer else outer.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = { if (blurRadius.value > 0f) blur(blurRadius.toPx()) },
        highlight = null,
        shadow = null,
        onDrawSurface = { drawRect(surface.copy(alpha = opacity)) },
    )
    when (style) {
        UiStyle.GLASS -> Column(
            panel.clip(shape).background(fill).padding(vertical = 6.dp),
            content = body,
        )
        UiStyle.MIUIX -> MiuixCard(
            modifier = panel,
            cornerRadius = 16.dp,
            insideMargin = PaddingValues(vertical = 6.dp),
            colors = MiuixCardDefaults.defaultColors(color = fill),
            content = body,
        )
        UiStyle.MATERIAL -> Card(
            modifier = panel,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = fill),
        ) {
            Column(Modifier.padding(vertical = 6.dp), content = body)
        }
    }
}
