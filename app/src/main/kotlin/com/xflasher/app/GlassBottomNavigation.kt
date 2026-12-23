package com.xflasher.app

import androidx.compose.ui.res.stringResource
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarDisplayMode
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.xflasher.app.glass.LiquidBottomTab
import com.xflasher.app.glass.LiquidBottomTabs
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings

private data class NavItem(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
internal fun GlassBottomNavigation(
    selectedIndex: Int,
    backdrop: Backdrop?,
    onSelected: (Int) -> Unit,
) {
    val items = listOf(
        NavItem(stringResource(R.string.home_title), Icons.Filled.Home),
        NavItem(stringResource(R.string.flash_center_title), Icons.Filled.FlashOn),
        NavItem(stringResource(R.string.backup_center_title), Icons.Filled.Backup),
        NavItem(stringResource(R.string.about_title), Icons.Filled.Info),
        NavItem(stringResource(R.string.nav_settings_short), Icons.Filled.Settings),
    )
    val appearance = LocalAppearance.current
    val colors = MaterialTheme.colorScheme
    if (appearance.style == UiStyle.MIUIX) {
        val shape = RoundedCornerShape(24.dp)
        val surface = colors.surfaceContainer
        FloatingNavigationBar(
            modifier = if (backdrop == null) Modifier else Modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = { blur(24.dp.toPx()) },
                highlight = null,
                shadow = null,
                onDrawSurface = { drawRect(surface.copy(alpha = .78f)) },
            ),
            color = if (backdrop == null) surface else Color.Transparent,
            cornerRadius = 24.dp,
            shadowElevation = if (backdrop == null) 1.dp else 0.dp,
            // The component already adds the navigation bar height to its bottom gap.
            defaultWindowInsetsPadding = false,
            mode = FloatingNavigationBarDisplayMode.IconAndText,
        ) {
            items.forEachIndexed { index, item ->
                FloatingNavigationBarItem(
                    selected = index == selectedIndex,
                    onClick = { onSelected(index) },
                    icon = item.icon,
                    label = item.label,
                    modifier = Modifier.width(54.dp).semantics(mergeDescendants = true) {
                        selected = index == selectedIndex
                        role = Role.Tab
                        onClick { onSelected(index); true }
                    },
                )
            }
        }
        return
    }
    if (appearance.style == UiStyle.MATERIAL) {
        Surface(
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                .widthIn(max = 480.dp).fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.surfaceContainerHigh,
            tonalElevation = 3.dp,
            shadowElevation = 3.dp,
        ) {
            NavigationBar(containerColor = Color.Transparent, windowInsets = WindowInsets(0, 0, 0, 0)) {
                items.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = index == selectedIndex,
                        onClick = { onSelected(index) },
                        icon = { Icon(item.icon, null) },
                        label = { Text(item.label, maxLines = 1) },
                    )
                }
            }
        }
        return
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
                Icon(item.icon, null, Modifier.size(26.dp), tint)
                Text(item.label, color = tint, fontSize = 11.sp, lineHeight = 15.sp, maxLines = 1)
            }
        }
    }
    if (backdrop == null) {
        Row(panel.background(colors.surfaceContainer, CircleShape).height(64.dp).padding(4.dp), content = tabs)
    } else {
        LiquidBottomTabs({ selectedIndex }, onSelected, backdrop, items.size, panel, tabs)
    }
}
