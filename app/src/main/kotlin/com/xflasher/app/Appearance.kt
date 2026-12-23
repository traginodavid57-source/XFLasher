package com.xflasher.app

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.scale
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.shapes.Capsule
import com.xflasher.app.glass.LiquidButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import top.yukonga.miuix.kmp.basic.TextButton as MiuixButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDark
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLight

internal enum class UiStyle(val title: String) {
    GLASS("Liquid Glass"), MIUIX("Miuix (HyperOS)"), MATERIAL("Material 3")
}

internal enum class ColorMode(val title: Int) {
    AUTO(R.string.mode_system), LIGHT(R.string.mode_light), DARK(R.string.mode_dark)
}

@Stable
internal class Appearance(private val prefs: SharedPreferences) {
    var effects by mutableStateOf(prefs.getBoolean("liquid_glass", true))
        private set
    // Older versions used the effects flag as the entire style selector.
    var style by mutableStateOf(UiStyle.entries.find { it.name == prefs.getString("ui_style", null) }
        ?: if (effects) UiStyle.GLASS else UiStyle.MATERIAL)
        private set
    var mode by mutableStateOf(ColorMode.entries.find { it.name == prefs.getString("color_mode", null) }
        ?: ColorMode.AUTO)
        private set
    val dark: Boolean
        @Composable get() = mode == ColorMode.DARK || (mode == ColorMode.AUTO && isSystemInDarkTheme())
    val glass get() = style == UiStyle.GLASS && effects && Build.VERSION.SDK_INT >= 31

    fun selectStyle(value: UiStyle) {
        style = value
        prefs.edit().putString("ui_style", value.name).apply()
    }

    fun selectMode(value: ColorMode) {
        mode = value
        prefs.edit().putString("color_mode", value.name).apply()
    }

    fun enableEffects(value: Boolean) {
        effects = value
        prefs.edit().putBoolean("liquid_glass", value).putString("ui_style", style.name).apply()
    }
}

internal val LocalAppearance = staticCompositionLocalOf<Appearance> { error("Missing XFlasherTheme") }

@Composable
internal fun XFlasherTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val appearance = remember(context) {
        Appearance(context.getSharedPreferences("xflasher_prefs", Context.MODE_PRIVATE))
    }
    val dark = appearance.dark
    val miuix = remember(dark) { if (dark) miuixDark() else miuixLight() }
    val palette = remember(appearance.style, dark) {
        val base = if (dark) darkColorScheme() else lightColorScheme()
        when (appearance.style) {
            UiStyle.MATERIAL -> base
            UiStyle.MIUIX -> base.copy(
                primary = miuix.primary, onPrimary = miuix.onPrimary,
                background = miuix.surface, onBackground = miuix.onBackground,
                surface = miuix.surfaceContainer, onSurface = miuix.onSurface,
                surfaceContainer = miuix.surfaceContainer, onSurfaceVariant = miuix.onSurfaceSecondary,
            )
            UiStyle.GLASS -> if (dark) base.copy(
                primary = Color(0xFF83B9FF), onPrimary = Color(0xFF082853),
                background = Color(0xFF0D0E13), surface = Color(0xFF181A22),
                surfaceContainer = Color(0xFF181A22),
            ) else base.copy(
                primary = Color(0xFF0055B4), background = Color(0xFFF2F5FA),
                surface = Color.White, surfaceContainer = Color.White,
            )
        }
    }
    CompositionLocalProvider(LocalAppearance provides appearance) {
        // Keep the composition tree stable across style changes, including scroll state.
        MiuixTheme(colors = miuix) {
            MaterialTheme(colorScheme = palette) {
                CompositionLocalProvider(LocalContentColor provides palette.onSurface, content = content)
            }
        }
    }
}

internal enum class ButtonRole { PRIMARY, SECONDARY, DESTRUCTIVE }

@Composable
internal fun AppButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: ButtonRole = ButtonRole.SECONDARY,
) {
    val appearance = LocalAppearance.current
    val colors = MaterialTheme.colorScheme
    when {
        appearance.style == UiStyle.MIUIX -> MiuixButton(
            label, onClick, modifier, enabled,
            colors = when (role) {
                ButtonRole.PRIMARY -> ButtonDefaults.textButtonColorsPrimary()
                ButtonRole.SECONDARY -> ButtonDefaults.textButtonColors()
                ButtonRole.DESTRUCTIVE -> ButtonDefaults.textButtonColors(
                    color = colors.errorContainer, textColor = colors.onErrorContainer,
                )
            },
        )
        appearance.glass && enabled -> {
            val surface = when (role) {
                ButtonRole.PRIMARY -> colors.primary
                ButtonRole.SECONDARY -> colors.surfaceContainerHigh
                ButtonRole.DESTRUCTIVE -> colors.error
            }
            val content = when (role) {
                ButtonRole.PRIMARY -> colors.onPrimary
                ButtonRole.SECONDARY -> colors.onSurface
                ButtonRole.DESTRUCTIVE -> colors.onError
            }
            LiquidButton(
                onClick = onClick,
                backdrop = LocalPanelBackdrop.current ?: rememberCanvasBackdrop { drawRect(colors.background) },
                modifier = modifier,
                shape = RoundedCornerShape(14.dp),
                surfaceColor = surface.copy(alpha = .88f),
            ) {
                Text(label, color = content, style = MaterialTheme.typography.labelLarge)
            }
        }
        else -> {
            val shape = RoundedCornerShape(10.dp)
            when (role) {
                ButtonRole.PRIMARY -> Button(onClick, modifier, enabled, shape) { Text(label) }
                ButtonRole.SECONDARY -> FilledTonalButton(onClick, modifier, enabled, shape) { Text(label) }
                ButtonRole.DESTRUCTIVE -> Button(
                    onClick, modifier, enabled, shape,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = colors.error, contentColor = colors.onError,
                    ),
                ) { Text(label) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChangeFinished: () -> Unit,
) {
    val appearance = LocalAppearance.current
    if (appearance.style == UiStyle.MIUIX) {
        MiuixSlider(value, onValueChange, valueRange = valueRange, onValueChangeFinished = onValueChangeFinished)
    } else if (appearance.glass) {
        val colors = MaterialTheme.colorScheme
        val backdrop = LocalPanelBackdrop.current ?: rememberCanvasBackdrop { drawRect(colors.background) }
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val dragged by interaction.collectIsDraggedAsState()
        val progress by animateFloatAsState(if (pressed || dragged) 1f else 0f, label = "Glass thumb")
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            onValueChangeFinished = onValueChangeFinished,
            interactionSource = interaction,
            thumb = {
                Box(Modifier.size(34.dp, 22.dp).scale(1f + .15f * progress).drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        blur(5.dp.toPx() * (1f - progress))
                        lens(10.dp.toPx() * progress, 14.dp.toPx() * progress,
                            chromaticAberration = true)
                    },
                    onDrawSurface = { drawRect(colors.primary.copy(alpha = .88f - .38f * progress)) },
                ))
            },
        )
    } else {
        Slider(value, onValueChange, valueRange = valueRange, onValueChangeFinished = onValueChangeFinished)
    }
}
