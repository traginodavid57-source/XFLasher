package com.xflasher.app.ui

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xflasher.app.AppController
import com.xflasher.app.Lang
import com.xflasher.app.R
import com.xflasher.app.actionButtonShape
import com.xflasher.app.TerminalState

import com.xflasher.app.*
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop as miuixLayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop as rememberMiuixBackdrop
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.*

@Composable
internal fun XFlasherApp(controller: AppController) {
    val selection = LocalSelection.current
    val onLanguage = {
        selection.choices(Lang.string(R.string.ui_select_language), Lang.names.toList(),
            Lang.tags.indexOf(Lang.getLanguage())) { Lang.setLanguage(Lang.tags[it]) }
    }
    val context = LocalContext.current
    val activity = context as? Activity
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val wallpaper = remember(context) { Wallpaper(context) }
    val appearance = LocalAppearance.current
    val lightBars = !appearance.dark
    val navigation = appearance.navigation
    val navBlur = android.os.Build.VERSION.SDK_INT >= 31 && LocalView.current.isHardwareAccelerated &&
        (appearance.style != UiStyle.MIUIX || appearance.effects || navigation == NavStyle.GLASS)
    val hyperOs4 = navigation == NavStyle.HYPEROS_4
    val miuixBackdrop = if (navBlur && hyperOs4 && !appearance.economyActive && android.os.Build.VERSION.SDK_INT >= 33) {
        rememberMiuixBackdrop()
    } else null
    val navBackdrop = if (navBlur && !hyperOs4 &&
        (navigation == NavStyle.GLASS || appearance.cardEffects)
    ) rememberLayerBackdrop() else null
    val panelBackdrop = if (navBlur && wallpaper.image != null &&
        (appearance.cardEffects || appearance.glass) &&
        (appearance.style != UiStyle.MIUIX || appearance.effects)
    ) rememberLayerBackdrop() else null
    var navHeight by remember { mutableIntStateOf(0) }
    val bottom = with(LocalDensity.current) { navHeight.toDp() } + 12.dp
    LaunchedEffect(wallpaper) { wallpaper.load() }
    androidx.compose.runtime.SideEffect {
        activity?.window?.let { window ->
            androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = lightBars
                isAppearanceLightNavigationBars = lightBars
            }
        }
    }

    val terminalRunning = controller.terminal?.running == true
    val keepScreen = controller.keepScreenOn

    DisposableEffect(terminalRunning, keepScreen) {
        val window = activity?.window
        if (window != null && terminalRunning && keepScreen) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(controller.message) {
        val m = controller.message
        if (m != null) {
            snackbarHostState.showSnackbar(m)
            controller.message = null
        }
    }

    BackHandler(enabled = selectedTab == 3 && controller.toolPage != null) {
        controller.toolPage = null
    }
    BackHandler(enabled = (selectedTab != 3 || controller.toolPage == null) && selectedTab != 0) {
        selectedTab = 0
    }

    fun selectTab(index: Int) {
        selectedTab = index
        if (index != 3) controller.toolPage = null
        if (index == 1 && controller.partitionItems.isEmpty()) controller.refreshPartitions()
        if (index == 2) controller.refreshRecovery()
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().then(
            when {
                miuixBackdrop != null -> Modifier.miuixLayerBackdrop(miuixBackdrop)
                navBackdrop != null -> Modifier.layerBackdrop(navBackdrop)
                else -> Modifier
            }
        )) {
            Box(Modifier.fillMaxSize().then(
                if (panelBackdrop != null) Modifier.layerBackdrop(panelBackdrop) else Modifier
            ).background(MaterialTheme.colorScheme.background)) {
                WallpaperLayer(wallpaper, Modifier.fillMaxSize())
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalPanelBackdrop provides panelBackdrop) {
                Box(Modifier.fillMaxSize().windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                ), contentAlignment = Alignment.TopCenter) {
                    if (selectedTab == 5) {
                        SettingsScreen(wallpaper, bottom, onLanguage, controller::clearTempCache, controller)
                    } else {
                        Box(Modifier.widthIn(max = 820.dp).fillMaxSize().padding(bottom = bottom)) {
                            when (selectedTab) {
                                0 -> HomeScreen(controller, ::selectTab, onLanguage)
                                1 -> FlashScreen(controller)
                                2 -> BackupScreen(controller)
                                3 -> ToolsScreen(controller, onLanguage)
                                4 -> AboutScreen(controller)
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).onSizeChanged { navHeight = it.height }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .navigationBarsPadding()) {
            GlassBottomNavigation(navigation, selectedTab, navBackdrop, miuixBackdrop, ::selectTab)
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom))
    }

    val terminal = controller.terminal
    if (terminal != null) {
        TerminalDialog(controller, terminal)
    }
}

@Composable
private fun TerminalDialog(controller: AppController, state: TerminalState) {
    Dialog(
        onDismissRequest = {
            if (!state.running) controller.dismissTerminal()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusChip(
                            text = state.badge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    val statusText = when {
                        state.running -> Lang.string(R.string.v2_operation_in_progress)
                        state.success == true -> Lang.string(R.string.v2_completed)
                        else -> Lang.string(R.string.v2_failed)
                    }
                    val statusColor = when {
                        state.running -> MaterialTheme.colorScheme.primary
                        state.success == true -> StatusOk
                        else -> StatusDanger
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor
                    )
                    Spacer(Modifier.height(10.dp))
                    val p = state.progress
                    if (state.running) {
                        if (p != null && p.second > 0) {
                            val ratio = (p.first.toFloat() / p.second.toFloat()).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxWidth().height(4.dp),
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                drawStopIndicator = {}
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${(ratio * 100).toInt()}%  ${formatBytes(p.first)} / ${formatBytes(p.second)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (controller.enableAnim) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(4.dp),
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        } else {
                            Text(
                                text = Lang.string(R.string.v2_processing),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (!state.resultText.isNullOrBlank()) {
                        Text(
                            text = state.resultText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (state.success == true) StatusOk else StatusDanger
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    if (state.lines.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (state.running) {
                                    Lang.string(R.string.v2_waiting_for_command_output)
                                } else {
                                    Lang.string(R.string.v2_no_log_output_was_produced)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val verticalScroll = rememberScrollState()
                        val horizontalScroll = rememberScrollState()
                        LaunchedEffect(state.lines.size, verticalScroll.maxValue) {
                            verticalScroll.scrollTo(verticalScroll.maxValue)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(horizontalScroll)
                        ) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(verticalScroll)
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                state.lines.forEach { line ->
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = controller.terminalFontSize.sp,
                                            lineHeight = (controller.terminalFontSize + 5).sp
                                        ),
                                        color = when {
                                            line.startsWith("ERROR") || line.contains("FAILED", ignoreCase = true) -> StatusDanger
                                            line.startsWith("WARNING") || line.startsWith("SKIP") -> StatusWarn
                                            line.startsWith("VERIFY OK") || line.startsWith("[OK]") -> StatusOk
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        softWrap = false,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                controller.copyText("XFLasher Log", state.lines.joinToString("\n"))
                            },
                            shape = actionButtonShape(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(Lang.string(R.string.v2_copy_log), style = MaterialTheme.typography.labelLarge)
                        }
                        if (!state.running && state.success == true) {
                            OutlinedButton(
                                onClick = { controller.rebootDevice() },
                                shape = actionButtonShape(),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(Lang.string(R.string.v2_reboot), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { controller.dismissTerminal() },
                        enabled = !state.running,
                        shape = actionButtonShape(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(
                            style = MaterialTheme.typography.labelLarge,
                            text = if (state.running) {
                                Lang.string(R.string.v2_please_wait)
                            } else {
                                Lang.string(R.string.v2_done)
                            }
                        )
                    }
                }
            }
        }
    }
}
