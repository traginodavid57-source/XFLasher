package com.xflasher.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private fun vectorIcon(name: String, pathData: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString(pathData).toNodes(),
        fill = SolidColor(Color.Black)
    ).build()

// Lightning bolt mark for flashing a partition image.
val FlashIcon: ImageVector by lazy {
    vectorIcon(
        "Flash",
        "M7,2v11h3v9l7,-12h-4l4,-8z"
    )
}

// Floppy-disk mark for backups.
val BackupIcon: ImageVector by lazy {
    vectorIcon(
        "Backup",
        "M17,3H5C3.89,3 3,3.9 3,5v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V7L17,3zM12,19c-1.66,0 -3,-1.34 -3,-3s1.34,-3 3,-3s3,1.34 3,3S13.66,19 12,19zM15,9H5V5h10V9z"
    )
}

// Three sliders mark for the tools / advanced utilities hub.
val ToolsIcon: ImageVector by lazy {
    vectorIcon(
        "Tools",
        "M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6H13zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2H21zM15,9h2V7h4V5h-4V3h-2V9z"
    )
}

// Partition-stack mark for inspect/file pages.
val InspectIcon: ImageVector by lazy {
    vectorIcon(
        "Inspect",
        "M4,4h16v4H4V4zM4,10h7v10H4V10zM13,10h7v4h-7V10zM13,16h7v4h-7V16z"
    )
}

// Three stacked block bars for partition and slot management.
val PartitionIcon: ImageVector by lazy {
    vectorIcon(
        "Partitions",
        "M4,4h16v4H4V4zM4,10h16v4H4V10zM4,16h10v4H4V16zM16,16h4v4h-4V16z"
    )
}

// Code brackets for the JavaScript automation runner.
val ScriptIcon: ImageVector by lazy {
    vectorIcon(
        "Script",
        "M9.4,16.6L4.8,12l4.6,-4.6L8,6l-6,6l6,6L9.4,16.6zM14.6,16.6l4.6,-4.6l-4.6,-4.6L16,6l6,6l-6,6L14.6,16.6z"
    )
}

// Clock arrow for flash history.
val HistoryIcon: ImageVector by lazy {
    vectorIcon(
        "History",
        "M13,3c-4.97,0 -9,4.03 -9,9H1l3.89,3.89l0.07,0.14L9,12H6c0,-3.87 3.13,-7 7,-7s7,3.13 7,7s-3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42C8.27,19.99 10.51,21 13,21c4.97,0 9,-4.03 9,-9s-4.03,-9 -9,-9zM12,8v5l4.28,2.54l0.72,-1.21l-3.5,-2.08V8H12z"
    )
}

// Shield mark for root/AVB protection tools.
val ShieldIcon: ImageVector by lazy {
    vectorIcon(
        "Shield",
        "M12,2L4,5v6c0,5 3.4,9.4 8,11c4.6,-1.6 8,-6 8,-11V5L12,2zM10.5,15.5l-3,-3l1.4,-1.4l1.6,1.6l3.6,-3.6l1.4,1.4L10.5,15.5z"
    )
}

// Heartbeat/pulse mark for the boot watchdog tool.
val WatchdogIcon: ImageVector by lazy {
    vectorIcon(
        "Watchdog",
        "M3,12h3l2,-6l4,12l2.5,-8l1.5,2h5v2h-6l-1.2,-1.6L12,21L7.5,9L6.5,14H3V12z"
    )
}
