package com.xflasher.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarDisplayMode
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import com.xflasher.app.glass.LiquidBottomTab
import com.xflasher.app.glass.LiquidBottomTabs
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
    when (style) {
        NavStyle.HYPEROS_3, NavStyle.HYPEROS_4 -> {
            MiuixBar(items, selectedIndex, onSelected, backdrop, style == NavStyle.HYPEROS_4)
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
                Icon(item.icon, item.label, Modifier.size(26.dp), tint)
            }
        }
    }
    if (backdrop == null) {
        Row(panel.background(colors.surfaceContainer, CircleShape).height(64.dp).padding(4.dp), content = tabs)
    } else {
        LiquidBottomTabs({ selectedIndex }, onSelected, backdrop, items.size, panel, tabs)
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
    labeled: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val radius = if (labeled) 32.dp else 24.dp
    val position by animateFloatAsState(selectedIndex.toFloat(), spring(stiffness = 500f), label = "navSelection")
    val indicator = colors.primary.copy(alpha = .16f)
    val outline = colors.onSurface.copy(alpha = .14f)
    BoxWithConstraints(Modifier.padding(horizontal = 8.dp).widthIn(max = 520.dp).fillMaxWidth()) {
        // FloatingNavigationBar 0.8.7 reserves 12 dp at the ends and between items.
        val width = (maxWidth - 12.dp * (items.size + 1)) / items.size
        val density = LocalDensity.current
        val labelScale = (width.value / 50f).coerceIn(.8f, 1.2f)
        val bar = Modifier.frostedBar(backdrop, colors.surfaceContainer, radius)
        val decorated = if (!labeled) bar else bar
            .border(1.dp, outline, RoundedCornerShape(radius))
            .drawBehind {
                val pitch = width.toPx() + 12.dp.toPx()
                val index = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr) position
                    else items.lastIndex - position
                val inset = 3.dp.toPx()
                drawRoundRect(
                    color = indicator,
                    topLeft = Offset(inset + index * pitch, inset),
                    size = Size(pitch + 12.dp.toPx() - 2 * inset, size.height - 2 * inset),
                    cornerRadius = CornerRadius(size.height / 2),
                )
            }
        FloatingNavigationBar(
            modifier = decorated,
            color = Color.Transparent,
            cornerRadius = radius,
            shadowElevation = if (backdrop == null) 1.dp else 0.dp,
            defaultWindowInsetsPadding = false,
            mode = if (labeled) FloatingNavigationBarDisplayMode.IconAndText
                else FloatingNavigationBarDisplayMode.IconOnly,
        ) {
            items.forEachIndexed { index, item ->
                CompositionLocalProvider(LocalDensity provides Density(density.density,
                    if (labeled) minOf(density.fontScale, labelScale) else density.fontScale)) {
                    FloatingNavigationBarItem(
                        selected = index == selectedIndex,
                        onClick = { onSelected(index) },
                        icon = item.icon,
                        label = if (labeled) item.caption else item.label,
                        modifier = Modifier.width(width).semantics(mergeDescendants = true) {
                            contentDescription = item.label
                            selected = index == selectedIndex
                            role = Role.Tab
                            onClick { onSelected(index); true }
                        },
                    )
                }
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
    val dark = LocalAppearance.current.dark
    val fallback = MaterialTheme.colorScheme
    val colors = remember(context, dark, fallback) {
        if (android.os.Build.VERSION.SDK_INT < 31) fallback
        else if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    val modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
        .widthIn(max = 520.dp).fillMaxWidth()
        .frostedBar(backdrop, colors.surfaceContainerHigh, if (expressive) 32.dp else 40.dp)
    val insets = WindowInsets(0, 0, 0, 0)
    MaterialTheme(colorScheme = colors) {
        if (expressive) {
            ShortNavigationBar(modifier, containerColor = Color.Transparent, windowInsets = insets) {
                items.forEachIndexed { index, item ->
                    ShortNavigationBarItem(
                        selected = index == selectedIndex,
                        onClick = { onSelected(index) },
                        icon = { Icon(item.icon, item.label) },
                        label = { Text(item.caption, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        } else {
            NavigationBar(modifier, containerColor = Color.Transparent, windowInsets = insets) {
                items.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = index == selectedIndex,
                        onClick = { onSelected(index) },
                        icon = { Icon(item.icon, item.label) },
                    )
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
