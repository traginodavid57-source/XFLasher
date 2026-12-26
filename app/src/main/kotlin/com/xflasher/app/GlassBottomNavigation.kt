package com.xflasher.app

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import kotlin.math.roundToInt
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassShadows
import androidx.compose.foundation.shape.CornerSize
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.material.GlassDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.shadow.Shadow
import com.kyant.backdrop.shadow.InnerShadow
import com.xflasher.app.glass.LiquidBottomTab
import com.xflasher.app.glass.LiquidBottomTabs
import com.xflasher.app.glass.LocalLiquidExpandedFraction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings

private data class NavItem(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val caption: String = label,
)

@Composable
internal fun GlassBottomNavigation(
    style: NavStyle,
    selectedIndex: Int,
    backdrop: Backdrop?,
    miuixBackdrop: MiuixBackdrop?,
    onSelected: (Int) -> Unit,
) {
    val items = listOf(
        NavItem(stringResource(R.string.home_title), Icons.Filled.Home),
        NavItem(stringResource(R.string.flash_center_title), Icons.Filled.FlashOn),
        NavItem(stringResource(R.string.backup_center_title), Icons.Filled.Backup),
        NavItem(stringResource(R.string.nav_tools), Icons.Filled.Build, stringResource(R.string.nav_tools_compact)),
        NavItem(stringResource(R.string.about_title), Icons.Filled.Info),
        NavItem(stringResource(R.string.nav_settings_short), Icons.Filled.Settings),
    )
    val colors = MaterialTheme.colorScheme
    val appearance = LocalAppearance.current
    val showLabels = appearance.navigationLabels
    if (appearance.navigationLabelMode == 2) {
        if (style == NavStyle.GLASS && backdrop != null) {
            LiquidBottomTabs({ selectedIndex }, onSelected, backdrop, items.size,
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp).widthIn(max = 520.dp).fillMaxWidth(),
                expandable = true,
            ) {
                val fraction = LocalLiquidExpandedFraction.current
                items.forEachIndexed { index, item ->
                    val active = index == selectedIndex
                    Row(
                        Modifier.weight(if (active) 1f + 1.5f * fraction else 1f).fillMaxHeight()
                            .selectable(selected = active, onClick = { onSelected(index) }, role = androidx.compose.ui.semantics.Role.Tab),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(item.icon, item.label, Modifier.size(24.dp), colors.onSurface)
                        if (active && fraction > .25f) {
                            Spacer(Modifier.width(4.dp))
                            Text(item.caption, Modifier.weight(1f, fill = false), fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = colors.onSurface.copy(alpha = fraction))
                        }
                    }
                }
            }
        } else ExpandableNavigation(items, selectedIndex, onSelected, backdrop, style, miuixBackdrop)
        return
    }
    when (style) {
        NavStyle.HYPEROS_3 -> {
            MiuixBar(items, selectedIndex, onSelected, backdrop)
            return
        }
        NavStyle.HYPEROS_4 -> {
            GlassNavigationBar(
                items = remember(items, showLabels) {
                    items.map { GlassNavigationItem(it.icon, if (showLabels) it.caption else "", it.label) }
                },
                selectedIndex = selectedIndex,
                onSelect = onSelected,
                backdrop = if (appearance.economyActive) null else miuixBackdrop,
                style = GlassDefaults.style(LocalAppearance.current.dark),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).widthIn(max = 520.dp),
                defaultWindowInsetsPadding = false,
            )
            return
        }
        NavStyle.MATERIAL_YOU, NavStyle.EXPRESSIVE -> {
            MaterialBar(items, selectedIndex, onSelected, backdrop, style == NavStyle.EXPRESSIVE)
            return
        }
        NavStyle.GLASS -> Unit
    }
    val panel = Modifier.padding(start = 19.dp, end = 19.dp, bottom = 10.dp)
        .widthIn(max = 480.dp).fillMaxWidth().selectableGroup()
    val tabs: @Composable RowScope.() -> Unit = {
        items.forEachIndexed { index, item ->
            val active = index == selectedIndex
            val tint = if (backdrop == null && active) colors.primary else colors.onSurface
            LiquidBottomTab(
                onClick = { onSelected(index) },
                modifier = Modifier.semantics { selected = active },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(item.icon, item.label, Modifier.size(26.dp), tint)
                    if (showLabels) Text(item.caption, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    if (backdrop == null) {
        Row(panel.background(colors.surfaceContainer, CircleShape).height(64.dp).padding(4.dp), content = tabs)
    } else {
        LiquidBottomTabs({ selectedIndex }, onSelected, backdrop, items.size, panel, content = tabs)
    }
}


private fun Modifier.frostedBar(backdrop: Backdrop?, color: Color, radius: androidx.compose.ui.unit.Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return if (backdrop == null) clip(shape).background(color) else drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = { blur(14.dp.toPx()) },
        highlight = null,
        shadow = null,
        onDrawSurface = { drawRect(color.copy(alpha = .78f)) },
    )
}

@Composable
private fun MiuixBar(
    items: List<NavItem>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    backdrop: Backdrop?,
) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalAppearance.current
    val shape = RoundedCornerShape(24.dp)
    val optical = if (backdrop != null && appearance.cardEffects) Modifier.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = { if (appearance.effectiveCardBlur > 0f) blur(appearance.effectiveCardBlur.dp.toPx()) },
        onDrawSurface = { drawRect(colors.surfaceContainer.copy(alpha = 1f - appearance.cardTransparency / 100f)) },
    ) else Modifier.clip(shape).background(colors.surfaceContainer)
    BoxWithConstraints(Modifier.padding(horizontal = 8.dp, vertical = 8.dp).widthIn(max = 520.dp).fillMaxWidth()) {
        // Miuix reserves 12 dp at both ends and between destinations.
        val width = (maxWidth - 12.dp * (items.size + 1)) / items.size
        FloatingNavigationBar(
            modifier = optical,
            color = Color.Transparent,
            cornerRadius = 24.dp,
            shadowElevation = if (backdrop == null || !appearance.cardEffects) 1.dp else 0.dp,
            defaultWindowInsetsPadding = false,
        ) {
            items.forEachIndexed { index, item ->
                FloatingNavigationBarItem(
                    selected = index == selectedIndex,
                    onClick = { onSelected(index) },
                    icon = item.icon,
                    label = if (LocalAppearance.current.navigationLabels) item.caption else "",
                    modifier = Modifier.width(width),
                )
            }
        }
    }
}

@Composable
private fun MaterialBar(
    items: List<NavItem>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    backdrop: Backdrop?,
    expressive: Boolean,
) {
    val context = LocalContext.current
    val appearance = LocalAppearance.current
    val dark = appearance.dark
    val fallback = MaterialTheme.colorScheme
    val colors = remember(context, dark, fallback) {
        if (android.os.Build.VERSION.SDK_INT < 31) fallback
        else if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    val shape = RoundedCornerShape(if (expressive) 24.dp else 28.dp)
    val surface = colors.surfaceContainerHigh
    val optical = if (backdrop != null && appearance.cardEffects) Modifier.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = { if (appearance.effectiveCardBlur > 0f) blur(appearance.effectiveCardBlur.dp.toPx()) },
        highlight = null,
        shadow = null,
        innerShadow = null,
        onDrawSurface = { drawRect(surface.copy(alpha = 1f - appearance.cardTransparency / 100f)) },
    ) else Modifier.clip(shape).background(surface)
    val modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
        .widthIn(max = 520.dp).fillMaxWidth()
        .height(if (expressive) 64.dp else 60.dp)
        .then(optical)
    val showLabels = LocalAppearance.current.navigationLabels
    val currentSelection by rememberUpdatedState(selectedIndex)
    val select by rememberUpdatedState(onSelected)
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    val animatedPosition by animateFloatAsState(selectedIndex.toFloat(), animationSpec = appearance.motionSpring(), label = "Material navigation indicator")
    val position = dragPosition ?: animatedPosition
    MaterialTheme(colorScheme = colors) {
        BoxWithConstraints(modifier.pointerInput(items.size) {
            detectHorizontalDragGestures(
                onDragStart = { dragPosition = currentSelection.toFloat() },
                onDragCancel = { dragPosition = null },
                onDragEnd = {
                    dragPosition?.let { select(it.roundToInt().coerceIn(items.indices)) }
                    dragPosition = null
                },
                onHorizontalDrag = { change, amount ->
                    change.consume()
                    val slotWidth = size.width.toFloat() / items.size
                    dragPosition = ((dragPosition ?: currentSelection.toFloat()) + amount / slotWidth)
                        .coerceIn(0f, items.lastIndex.toFloat())
                },
            )
        }) {
            val slot = maxWidth / items.size
            val indicatorWidth = slot - 4.dp
            val indicatorHeight = maxHeight - 8.dp
            val indicatorTop = (maxHeight - indicatorHeight) / 2
            Box(Modifier.offset(x = slot * position + (slot - indicatorWidth) / 2, y = indicatorTop)
                .size(indicatorWidth, indicatorHeight)
                .background(colors.secondaryContainer, CircleShape))
            Row(Modifier.fillMaxSize().selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                items.forEachIndexed { index, item ->
                    val active = index == position.roundToInt()
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .selectable(selected = index == selectedIndex, onClick = { onSelected(index) }, role = androidx.compose.ui.semantics.Role.Tab),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(Modifier.height(if (showLabels) 30.dp else 32.dp), contentAlignment = Alignment.Center) {
                            Icon(item.icon, item.label, Modifier.size(24.dp),
                                if (active) colors.onSecondaryContainer else colors.onSurfaceVariant)
                        }
                        if (showLabels) Text(item.caption, fontSize = 10.sp, lineHeight = 14.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (active) colors.onSecondaryContainer else colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
internal fun NavigationStyleRow(appearance: Appearance) {
    val sheet = LocalSelection.current
    val title = stringResource(R.string.nav_style_title)
    val options = appearance.navOptions
    val labels = options.map { stringResource(it.title) }
    val selected = options.indexOf(appearance.navigation)
    SettingRow(title, labels[selected], onClick = {
        sheet.choices(title, labels, selected, preview = { NavigationPreview(options[it]) }) {
            appearance.selectNavigation(options[it])
        }
    })
}

@Composable
private fun NavigationPreview(style: NavStyle) {
    val colors = MaterialTheme.colorScheme
    val labels = style == NavStyle.HYPEROS_4 || style == NavStyle.EXPRESSIVE
    val capsule = style == NavStyle.HYPEROS_4 || style == NavStyle.GLASS
    val surface = if (style == NavStyle.GLASS) colors.surfaceContainerHigh.copy(alpha = .72f)
        else colors.surfaceContainerHigh
    Row(
        Modifier.padding(end = 10.dp).width(98.dp).height(40.dp)
            .background(surface, CircleShape)
            .border(1.dp, colors.outlineVariant, CircleShape).padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(Icons.Filled.Home, Icons.Filled.FlashOn).forEachIndexed { index, icon ->
            val active = index == 0
            val color = if (active) colors.primary else colors.onSurfaceVariant
            val pill = if (active && capsule) Modifier.background(colors.primary.copy(alpha = .16f), CircleShape)
                else Modifier
            Column(Modifier.weight(1f).fillMaxHeight().then(pill),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                val indicator = if (active && !capsule && style != NavStyle.HYPEROS_3)
                    Modifier.background(colors.secondaryContainer, CircleShape) else Modifier
                Box(Modifier.size(32.dp, 18.dp).then(indicator), contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(15.dp), color)
                }
                if (labels) {
                    Text(stringResource(if (active) R.string.home_title else R.string.flash_center_title),
                        fontSize = 9.sp, lineHeight = 10.sp, color = color, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ExpandableNavigation(
    items: List<NavItem>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    backdrop: Backdrop?,
    style: NavStyle,
    miuixBackdrop: MiuixBackdrop?,
) {
    val appearance = LocalAppearance.current
    val context = LocalContext.current
    val dark = appearance.dark
    val base = MaterialTheme.colorScheme
    val material = style == NavStyle.MATERIAL_YOU || style == NavStyle.EXPRESSIVE
    val colors = remember(base, material, context, dark) {
        if (!material || android.os.Build.VERSION.SDK_INT < 31) base
        else if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    val glass = style == NavStyle.GLASS || style == NavStyle.HYPEROS_4
    val surface = if (material) colors.surfaceContainerHigh else colors.surfaceContainer
    val nativeGlass = style == NavStyle.HYPEROS_4
    val indicator = if (nativeGlass) GlassNavigationBarDefaults.indicatorColor() else if (material) colors.secondaryContainer else colors.primary.copy(alpha = if (glass) .22f else .16f)
    val activeTint = if (nativeGlass) MiuixTheme.colorScheme.onBackground else if (material) colors.onSecondaryContainer else colors.primary
    val expressive = style == NavStyle.EXPRESSIVE
    val shape = RoundedCornerShape(if (expressive || style == NavStyle.HYPEROS_3) 24.dp else if (material) 28.dp else 32.dp)
    val optical = if (nativeGlass) Modifier.glassPanel(
        backdrop = if (appearance.economyActive) null else miuixBackdrop,
        shape = GlassShape(CornerSize(50), CornerSize(50), CornerSize(50), CornerSize(50)),
        style = GlassDefaults.style(dark),
        material = GlassNavigationBarDefaults.material(),
        stroke = GlassNavigationBarDefaults.stroke(),
        shadow = GlassShadows.Float,
        shading = false,
    ) else if (material && backdrop != null && appearance.cardEffects) Modifier.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = { if (appearance.effectiveCardBlur > 0f) blur(appearance.effectiveCardBlur.dp.toPx()) },
        highlight = null,
        shadow = null,
        innerShadow = null,
        onDrawSurface = { drawRect(surface.copy(alpha = 1f - appearance.cardTransparency / 100f)) },
    ) else if (backdrop != null && appearance.cardEffects) Modifier.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = { if (appearance.effectiveCardBlur > 0f) blur(appearance.effectiveCardBlur.dp.toPx()) },
        onDrawSurface = { drawRect(surface.copy(alpha = 1f - appearance.cardTransparency / 100f)) },
    ) else Modifier.clip(shape).background(surface)
    val iconsBackdrop = rememberLayerBackdrop()
    val lensBackdrop = if (backdrop != null) rememberCombinedBackdrop(backdrop, iconsBackdrop) else null
    val currentSelection by rememberUpdatedState(selectedIndex)
    val select by rememberUpdatedState(onSelected)
    var pressed by remember { mutableStateOf(false) }
    var drag by remember { mutableStateOf<Float?>(null) }
    var releasedPosition by remember { mutableStateOf<Float?>(null) }
    val activeIndex = (drag?.roundToInt() ?: selectedIndex).coerceIn(items.indices)
    BoxWithConstraints(
        Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            .widthIn(max = 520.dp).fillMaxWidth().height(60.dp)
            .then(optical)
            .padding(4.dp).selectableGroup()
            .pointerInput(items.size) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        pressed = event.changes.any { it.pressed }
                    }
                }
            }
            .pointerInput(items.size) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = releasedPosition ?: currentSelection.toFloat() },
                    onDragCancel = { releasedPosition = drag; drag = null },
                    onDragEnd = {
                        releasedPosition = drag
                        drag?.let { select(it.roundToInt().coerceIn(items.indices)) }
                        drag = null
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        drag = ((drag ?: currentSelection.toFloat()) + amount / (size.width.toFloat() / items.size))
                            .coerceIn(0f, items.lastIndex.toFloat())
                    },
                )
            },
    ) {
        val slot = maxWidth / items.size
        val positionAnimation = remember { androidx.compose.animation.core.Animatable(selectedIndex.toFloat()) }
        androidx.compose.runtime.LaunchedEffect(drag, selectedIndex, releasedPosition, appearance.effectiveAnimationIntensity) {
            val live = drag
            if (live != null) positionAnimation.snapTo(live)
            else {
                releasedPosition?.let { positionAnimation.snapTo(it) }
                positionAnimation.animateTo(selectedIndex.toFloat(), appearance.motionSpring(dampingRatio = .9f, stiffness = 350f))
                releasedPosition = null
            }
        }
        val position = drag ?: releasedPosition?.let { positionAnimation.value } ?: positionAnimation.value
        val progress by animateFloatAsState(if (drag != null) 1f else 0f, animationSpec = appearance.motionSpring(), label = "Lens drag")
        val pressScale by animateFloatAsState(if (nativeGlass && pressed && drag == null) .90f else 1f, animationSpec = appearance.motionSpring(dampingRatio = .85f, stiffness = 500f), label = "MIUIX capsule press")
        val weights = items.indices.map { index ->
            val w by animateFloatAsState(if (drag == null && index == selectedIndex) 2.5f else 1f, animationSpec = appearance.motionSpring(dampingRatio = .85f, stiffness = 350f), label = "Expandable slot $index")
            w.coerceAtLeast(1f)
        }
        val totalWeight = weights.sum()
        val p = position.coerceIn(0f, items.lastIndex.toFloat())
        val left = p.toInt()
        val right = (left + 1).coerceAtMost(items.lastIndex)
        val fraction = p - left
        val startWeight = weights.take(left).sum() + weights[left] * fraction
        val widthWeight = weights[left] + (weights[right] - weights[left]) * fraction
        val pressedColor = if (nativeGlass) GlassNavigationBarDefaults.indicatorPressedColor() else indicator
        Box(Modifier.offset(x = maxWidth * (startWeight / totalWeight))
            .width(maxWidth * (widthWeight / totalWeight))
            .then(if (material) Modifier.align(Alignment.CenterStart).height(52.dp).padding(horizontal = 1.dp) else Modifier.fillMaxHeight())
            .graphicsLayer { scaleX = if (material) 1f else pressScale * (1f + .12f * progress); scaleY = if (material) 1f else pressScale * (1f + .06f * progress) }
            .background(androidx.compose.ui.graphics.lerp(indicator, pressedColor, progress.coerceIn(0f, 1f)), CircleShape))
        Row(Modifier.fillMaxSize().layerBackdrop(iconsBackdrop), verticalAlignment = Alignment.CenterVertically) {
        items.forEachIndexed { index, item ->
            val active = index == activeIndex
            val expanded = drag == null && index == selectedIndex
            val weight = weights[index]
            val opacity by animateFloatAsState(if (expanded) 1f else 0f, animationSpec = appearance.motionTween(180), label = "Navigation label opacity")
            val lensScale by animateFloatAsState(
                1f,
                animationSpec = appearance.motionSpring(dampingRatio = .75f, stiffness = 400f),
                label = "Glass lens scale",
            )
            Row(
                Modifier.weight(weight).fillMaxHeight()
                    .graphicsLayer { scaleX = lensScale; scaleY = lensScale }
                    .clip(CircleShape)
                    
                    .selectable(selected = index == selectedIndex, onClick = { onSelected(index) }, role = androidx.compose.ui.semantics.Role.Tab)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(item.icon, item.label, Modifier.size(22.dp),
                    if (active || nativeGlass) activeTint else colors.onSurfaceVariant)
                if (opacity > .01f && weight > 1.35f) {
                    Spacer(Modifier.width(4.dp))
                    Text(item.caption, Modifier.weight(1f, fill = false),
                        fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = activeTint.copy(alpha = opacity))
                }
            }
        }
    }

    }
}
