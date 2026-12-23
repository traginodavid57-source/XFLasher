package com.xflasher.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.xflasher.app.glass.LiquidToggle

@Composable
internal fun GlassToggle(label: String, checked: Boolean, glass: Boolean, onChange: (Boolean) -> Unit) {
    val current by rememberUpdatedState(checked)
    val commit by rememberUpdatedState(onChange)
    val area = Modifier.size(64.dp, 48.dp).semantics { contentDescription = label }
    if (glass) {
        // Only its solid row and the track feed the lens.
        val background = MaterialTheme.colorScheme.surfaceContainer
        LiquidToggle(
            selected = { current },
            onSelect = { commit(it) },
            backdrop = rememberCanvasBackdrop { drawRect(background) },
            modifier = area.semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                onClick { commit(!current); true }
            },
        )
    } else {
        Box(Modifier.size(64.dp, 48.dp), contentAlignment = Alignment.Center) {
            Switch(checked, onChange, Modifier.semantics { contentDescription = label })
        }
    }
}
