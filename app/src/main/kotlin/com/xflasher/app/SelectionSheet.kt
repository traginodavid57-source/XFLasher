package com.xflasher.app

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Checkbox as MiuixCheckbox
import top.yukonga.miuix.kmp.window.WindowBottomSheet

internal val LocalSelection = staticCompositionLocalOf<SelectionState> { error("Missing SelectionHost") }

internal class SelectionState {
    var title by mutableStateOf("")
        private set
    var content by mutableStateOf<(@Composable () -> Unit)?>(null)
        private set
    var visible by mutableStateOf(false)
        private set
    private var onClose: (() -> Unit)? = null

    fun open(title: String, content: @Composable () -> Unit) {
        if (this.content != null) return
        this.title = title
        this.content = content
        visible = true
    }

    fun close(action: () -> Unit = {}) {
        if (!visible) return
        onClose = action
        visible = false
    }

    fun finish() {
        content = null
        visible = false
        val action = onClose
        onClose = null
        action?.invoke()
    }

    fun choices(
        title: String,
        labels: List<String>,
        selected: Int,
        preview: @Composable (Int) -> Unit = {},
        choose: (Int) -> Unit,
    ) {
        open(title) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                labels.forEachIndexed { index, label ->
                    SettingRow(label, "", onClick = { close { choose(index) } }) {
                        preview(index)
                        if (LocalAppearance.current.style == UiStyle.MIUIX) {
                            MiuixCheckbox(androidx.compose.ui.state.ToggleableState(index == selected), null)
                        } else {
                            RadioButton(index == selected, null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SelectionHost(content: @Composable () -> Unit) {
    val state = remember { SelectionState() }
    val menu = state.content
    val appearance = LocalAppearance.current
    val supported = Build.VERSION.SDK_INT >= 31 && androidx.compose.ui.platform.LocalView.current.isHardwareAccelerated &&
        (appearance.style != UiStyle.MIUIX || appearance.effects)
    // Capture the whole app, including the bar, only while a sheet needs it.
    val backdrop = if (menu != null && supported && !appearance.economyActive) rememberLayerBackdrop() else null
    CompositionLocalProvider(LocalSelection provides state) {
        Box(Modifier.fillMaxSize()) {
            Box(if (backdrop != null) Modifier.fillMaxSize().layerBackdrop(backdrop) else Modifier.fillMaxSize()) {
                content()
            }
            if (menu != null) {
                when (appearance.style) {
                    UiStyle.GLASS -> GlassSheet(state, backdrop, menu)
                    UiStyle.MIUIX -> MiuixSheet(state, backdrop, menu)
                    UiStyle.MATERIAL -> MaterialSheet(state, backdrop, menu)
                }
            }
        }
    }
}

@Composable
private fun frostedSheet(backdrop: Backdrop?, glass: Boolean): Modifier {
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val shape = RoundedCornerShape(if (glass) 26.dp else 24.dp)
    if (backdrop == null) return if (glass) Modifier.clip(shape).background(surface) else Modifier
    return Modifier.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            if (glass) vibrancy()
            blur(if (glass) 14.dp.toPx() else 9.dp.toPx())
            if (glass) lens(20.dp.toPx(), 28.dp.toPx(), depthEffect = true)
        },
        highlight = null,
        shadow = null,
        onDrawSurface = { drawRect(surface.copy(alpha = if (glass) .72f else .88f)) },
    )
}

@Composable
private fun MiuixSheet(state: SelectionState, backdrop: Backdrop?, menu: @Composable () -> Unit) {
    WindowBottomSheet(
        show = state.visible,
        title = state.title,
        modifier = frostedSheet(backdrop, glass = false),
        backgroundColor = if (backdrop == null) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent,
        onDismissRequest = { state.close() },
        onDismissFinished = state::finish,
    ) {
        Column(Modifier.navigationBarsPadding()) { menu() }
    }
}

@Composable
private fun MaterialSheet(state: SelectionState, backdrop: Backdrop?, menu: @Composable () -> Unit) {
    InWindowSheet(state, backdrop, menu, glass = false)
}

@Composable
private fun SheetTitle(title: String) {
    Text(title, Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun GlassSheet(state: SelectionState, backdrop: Backdrop?, menu: @Composable () -> Unit) {
    InWindowSheet(state, backdrop, menu, glass = true)
}

@Composable
private fun InWindowSheet(state: SelectionState, backdrop: Backdrop?, menu: @Composable () -> Unit, glass: Boolean) {
    val appearance = LocalAppearance.current
    val motion = appearance.effectiveAnimationIntensity
    val transition = remember { MutableTransitionState(false) }
    transition.targetState = state.visible
    if (transition.isIdle && !transition.currentState && !state.visible) {
        LaunchedEffect(Unit) { state.finish() }
    }
    BackHandler { state.close() }
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val drag = rememberDraggableState { delta ->
        scope.launch { offset.snapTo((offset.value + delta).coerceAtLeast(0f)) }
    }
    AnimatedVisibility(
        transition,
        enter = if (motion == 2) fadeIn() else fadeIn(animationSpec = appearance.motionSpring(stiffness = 400f)),
        exit = if (motion == 2) fadeOut() else fadeOut(animationSpec = appearance.motionSpring(stiffness = 400f)),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .28f))
                .clickable(remember { MutableInteractionSource() }, indication = null) { state.close() })
            Column(
                Modifier.animateEnterExit(
                    enter = if (motion == 2) slideInVertically { it } else slideInVertically(animationSpec = appearance.motionSpring(stiffness = 400f)) { it },
                    exit = if (motion == 2) slideOutVertically { it } else slideOutVertically(animationSpec = appearance.motionSpring(stiffness = 400f)) { it },
                )
                    .windowInsetsPadding(WindowInsets.safeDrawing).imePadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .widthIn(max = 560.dp).fillMaxWidth()
                    .graphicsLayer { translationY = offset.value }
                    .draggable(
                        state = drag,
                        orientation = Orientation.Vertical,
                        onDragStopped = { velocity ->
                            if (offset.value > threshold || velocity > 900f) state.close()
                            else offset.animateTo(0f, appearance.motionSpring())
                        },
                    )
                    .then(
                        if (!glass && backdrop == null)
                            Modifier.clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                        else frostedSheet(backdrop, glass = glass)
                    )
                    .padding(horizontal = 6.dp, vertical = 12.dp),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(2.dp)))
                SheetTitle(state.title)
                menu()
            }
        }
    }
}
