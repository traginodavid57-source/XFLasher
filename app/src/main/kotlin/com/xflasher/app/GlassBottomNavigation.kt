package com.xflasher.app

import androidx.compose.ui.res.stringResource
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixItem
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
        MiuixBar {
            items.forEachIndexed { index, item ->
                MiuixItem(index == selectedIndex, { onSelected(index) }, item.icon, item.label)
            }
        }
        return
    }
    if (appearance.style == UiStyle.MATERIAL) {
        NavigationBar {
            items.forEachIndexed { index, item ->
                NavigationBarItem(
                    selected = index == selectedIndex,
                    onClick = { onSelected(index) },
                    icon = { Icon(item.icon, null) },
                    label = { Text(item.label, maxLines = 1) },
                )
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
