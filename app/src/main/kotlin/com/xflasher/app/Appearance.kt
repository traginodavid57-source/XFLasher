package com.xflasher.app

import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.xflasher.app.glass.LiquidSlider
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.CircleShape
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

internal enum class NavStyle(val title: Int) {
    HYPEROS_3(R.string.nav_hyperos_3),
    HYPEROS_4(R.string.nav_hyperos_4),
    MATERIAL_YOU(R.string.nav_material_you),
    EXPRESSIVE(R.string.nav_expressive),
    GLASS(R.string.nav_glass),
}

internal enum class ColorMode(val title: Int) {
    AUTO(R.string.mode_system), LIGHT(R.string.mode_light), DARK(R.string.mode_dark)
}

@Stable
internal class Appearance(private val prefs: SharedPreferences) {
    var effects by mutableStateOf(prefs.getBoolean("liquid_glass", true))
        private set
    var navigationLabelMode by mutableStateOf(prefs.getInt("navigation_label_mode", if (prefs.getBoolean("navigation_labels", true)) 1 else 0).coerceIn(0, 2))
        private set
    val navigationLabels get() = navigationLabelMode == 1
    fun selectNavigationLabelMode(value: Int) {
        navigationLabelMode = value.coerceIn(0, 2)
        saveProfile()
    }
    var cardEffects by mutableStateOf(prefs.getBoolean("card_effects", true))
        private set
    var cardBlur by mutableStateOf(prefs.getFloat("card_blur", 28f).coerceIn(0f, 60f))
        private set
    var cardTransparency by mutableStateOf(prefs.getFloat("card_transparency", 55f).coerceIn(0f, 100f))
        private set

    // Stored preferences and temporary rendering limits are intentionally separate.
    var animationIntensity by mutableStateOf(2)
        private set
    var automaticEconomy by mutableStateOf(prefs.getBoolean("appearance_auto_economy", false))
        private set
    var systemPowerSaving by mutableStateOf(false)
        private set
    val economyActive get() = automaticEconomy && systemPowerSaving
    val effectiveAnimationIntensity get() = if (economyActive) minOf(animationIntensity, 1) else animationIntensity
    val effectiveCardBlur get() = if (economyActive) minOf(cardBlur, 8f) else cardBlur

    fun selectAnimationIntensity(value: Int) {
        animationIntensity = value.coerceIn(0, 3)
        saveProfile()
    }

    fun enableAutomaticEconomy(value: Boolean) {
        automaticEconomy = value
        prefs.edit().putBoolean("appearance_auto_economy", value).apply()
    }

    fun updatePowerSaving(value: Boolean) { systemPowerSaving = value }

    fun <T> motionSpring(
        dampingRatio: Float = 1f,
        stiffness: Float = 1500f,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = when (effectiveAnimationIntensity) {
        0 -> snap()
        1 -> spring(maxOf(dampingRatio, 1f), stiffness * 2.25f, visibilityThreshold)
        3 -> spring(dampingRatio, stiffness * .65f, visibilityThreshold)
        else -> spring(dampingRatio, stiffness, visibilityThreshold)
    }

    fun motionTween(duration: Int): FiniteAnimationSpec<Float> = when (effectiveAnimationIntensity) {
        0 -> snap()
        1 -> tween((duration * .6f).toInt())
        3 -> tween((duration * 1.35f).toInt())
        else -> tween(duration)
    }

    fun enableCardEffects(value: Boolean) {
        cardEffects = value
        saveProfile()
    }
    fun changeCardBlur(value: Float) { cardBlur = value.coerceIn(0f, 60f) }
    fun changeCardTransparency(value: Float) { cardTransparency = value.coerceIn(0f, 100f) }
    fun saveCardEffects() {
        saveProfile()
    }
    // Older versions used the effects flag as the entire style selector.
    var style by mutableStateOf(UiStyle.entries.find { it.name == prefs.getString("ui_style", null) }
        ?: if (effects) UiStyle.GLASS else UiStyle.MATERIAL)
        private set
    var mode by mutableStateOf(ColorMode.entries.find { it.name == prefs.getString("color_mode", null) }
        ?: ColorMode.AUTO)
        private set
    private val miuixOptions = listOf(NavStyle.HYPEROS_3, NavStyle.HYPEROS_4, NavStyle.GLASS)
    private val materialOptions = listOf(NavStyle.MATERIAL_YOU, NavStyle.EXPRESSIVE, NavStyle.GLASS)
    private var miuixNav by mutableStateOf(restoreNav("nav_miuix", miuixOptions))
    private var materialNav by mutableStateOf(restoreNav("nav_material", materialOptions))

    private fun restoreNav(key: String, choices: List<NavStyle>): NavStyle {
        val saved = prefs.getString(key, null)
        return choices.firstOrNull { it.name == saved } ?: choices.first()
    }

    val navOptions get() = when (style) {
        UiStyle.MIUIX -> miuixOptions
        UiStyle.MATERIAL -> materialOptions
        UiStyle.GLASS -> listOf(NavStyle.GLASS)
    }

    val navigation get() = when (style) {
        UiStyle.MIUIX -> miuixNav
        UiStyle.MATERIAL -> materialNav
        UiStyle.GLASS -> NavStyle.GLASS
    }

    private fun profileKey() = "appearance_${style.name}_${navigation.name}_"

    private fun saveProfile() {
        val key = profileKey()
        prefs.edit().putInt(key + "labels", navigationLabelMode)
            .putBoolean(key + "effects", cardEffects)
            .putFloat(key + "blur", cardBlur)
            .putFloat(key + "transparency", cardTransparency)
            .putInt(key + "animation_intensity", animationIntensity).apply()
    }

    private fun loadProfile() {
        val key = profileKey()
        navigationLabelMode = prefs.getInt(key + "labels", prefs.getInt("navigation_label_mode", if (prefs.getBoolean("navigation_labels", true)) 1 else 0)).coerceIn(0, 2)
        cardEffects = prefs.getBoolean(key + "effects", prefs.getBoolean("card_effects", true))
        cardBlur = prefs.getFloat(key + "blur", prefs.getFloat("card_blur", 28f)).coerceIn(0f, 60f)
        cardTransparency = prefs.getFloat(key + "transparency", prefs.getFloat("card_transparency", 55f)).coerceIn(0f, 100f)
        animationIntensity = prefs.getInt(key + "animation_intensity", 2).coerceIn(0, 3)
    }

    init { loadProfile() }

    fun selectNavigation(value: NavStyle) {
        if (value !in navOptions || style == UiStyle.GLASS || value == navigation) return
        saveProfile()
        val key = if (style == UiStyle.MIUIX) {
            miuixNav = value
            "nav_miuix"
        } else {
            materialNav = value
            "nav_material"
        }
        prefs.edit().putString(key, value.name).apply()
        loadProfile()
    }

    val dark: Boolean
        @Composable get() = mode == ColorMode.DARK || (mode == ColorMode.AUTO && isSystemInDarkTheme())
    val glass get() = style == UiStyle.GLASS && Build.VERSION.SDK_INT >= 31

    fun selectStyle(value: UiStyle) {
        if (style == value) return
        saveProfile()
        style = value
        loadProfile()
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
    DisposableEffect(context, appearance) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                appearance.updatePowerSaving(powerManager.isPowerSaveMode)
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        appearance.updatePowerSaving(powerManager.isPowerSaveMode)
        onDispose { context.unregisterReceiver(receiver) }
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

@Composable
internal fun actionButtonShape() = when (LocalAppearance.current.style) {
    UiStyle.MATERIAL -> CircleShape
    UiStyle.MIUIX -> RoundedCornerShape(ButtonDefaults.CornerRadius)
    UiStyle.GLASS -> RoundedCornerShape(16.dp)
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
        else -> {
            val shape = actionButtonShape()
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

@Composable
internal fun AppSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChangeFinished: () -> Unit,
    steps: Int = 0,
) {
    val appearance = LocalAppearance.current
    if (appearance.style == UiStyle.MIUIX) {
        MiuixSlider(value, onValueChange, valueRange = valueRange, steps = steps, onValueChangeFinished = onValueChangeFinished)
    } else if (appearance.glass) {
        val colors = MaterialTheme.colorScheme
        val backdrop = LocalPanelBackdrop.current ?: rememberCanvasBackdrop { drawRect(colors.background) }
        LiquidSlider(
            value = { value },
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            steps = steps,
            visibilityThreshold = (valueRange.endInclusive - valueRange.start) * 0.0001f,
            backdrop = backdrop,
            modifier = Modifier.semantics { contentDescription = label },
        )
    } else {
        Slider(value, onValueChange, valueRange = valueRange, steps = steps, onValueChangeFinished = onValueChangeFinished)
    }
}
