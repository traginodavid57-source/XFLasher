package com.xflasher.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    material: Boolean,
    onSelected: (Int) -> Unit,
) {
    val items = listOf(
        NavItem(Lang.t("Home", "Beranda"), Icons.Filled.Home),
        NavItem(Lang.t("Flash", "Flash"), Icons.Filled.FlashOn),
        NavItem(Lang.t("Backup", "Backup"), Icons.Filled.Backup),
        NavItem(Lang.t("About", "Tentang"), Icons.Filled.Info),
        NavItem(Lang.t("Settings", "Setelan"), Icons.Filled.Settings),
    )
    if (material) {
        MaterialTheme(colorScheme = darkColorScheme()) {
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
        }
        return
    }
    val panel = Modifier.padding(start = 19.dp, end = 19.dp, bottom = 10.dp)
        .widthIn(max = 480.dp).fillMaxWidth().selectableGroup()
    val tabs: @Composable RowScope.() -> Unit = {
        items.forEachIndexed { index, item ->
            val active = index == selectedIndex
            val tint = if (backdrop == null && active) Color(0xFF83B9FF) else Color.White
            LiquidBottomTab(
                onClick = { onSelected(index) },
                modifier = Modifier.semantics { selected = active },
            ) {
                Icon(item.icon, null, Modifier.size(26.dp), tint)
                Text(item.label, color = tint, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1)
            }
        }
    }
    if (backdrop == null) {
        Row(panel.background(Color(0xFF1A1A22), CircleShape).height(64.dp).padding(4.dp), content = tabs)
    } else {
        LiquidBottomTabs({ selectedIndex }, onSelected, backdrop, items.size, panel, tabs)
    }
}
