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

// https://simpleicons.org/ · GitHub
val GitHubIcon by lazy {
    vectorIcon("GitHub", "M12 .297c-6.63 0-12 5.373-12 12 0 5.303 3.438 9.8 8.205 11.385.6.113.82-.258.82-.577 0-.285-.01-1.04-.015-2.04-3.338.724-4.042-1.61-4.042-1.61C4.422 18.07 3.633 17.7 3.633 17.7c-1.087-.744.084-.729.084-.729 1.205.084 1.838 1.236 1.838 1.236 1.07 1.835 2.809 1.305 3.495.998.108-.776.417-1.305.76-1.605-2.665-.3-5.466-1.332-5.466-5.93 0-1.31.465-2.38 1.235-3.22-.135-.303-.54-1.523.105-3.176 0 0 1.005-.322 3.3 1.23.96-.267 1.98-.399 3-.405 1.02.006 2.04.138 3 .405 2.28-1.552 3.285-1.23 3.285-1.23.645 1.653.24 2.873.12 3.176.765.84 1.23 1.91 1.23 3.22 0 4.61-2.805 5.625-5.475 5.92.42.36.81 1.096.81 2.22 0 1.606-.015 2.896-.015 3.286 0 .315.21.69.825.57C20.565 22.092 24 17.592 24 12.297c0-6.627-5.373-12-12-12")
}

// https://simpleicons.org/ · Telegram
val TelegramIcon by lazy {
    vectorIcon("Telegram", "M11.944 0A12 12 0 0 0 0 12a12 12 0 0 0 12 12 12 12 0 0 0 12-12A12 12 0 0 0 12 0a12 12 0 0 0-.056 0zm4.962 7.224c.1-.002.321.023.465.14a.506.506 0 0 1 .171.325c.016.093.036.306.02.472-.18 1.898-.962 6.502-1.36 8.627-.168.9-.499 1.201-.82 1.23-.696.065-1.225-.46-1.9-.902-1.056-.693-1.653-1.124-2.678-1.8-1.185-.78-.417-1.21.258-1.91.177-.184 3.247-2.977 3.307-3.23.007-.032.014-.15-.056-.212s-.174-.041-.249-.024c-.106.024-1.793 1.14-5.061 3.345-.48.33-.913.49-1.302.48-.428-.008-1.252-.241-1.865-.44-.752-.245-1.349-.374-1.297-.789.027-.216.325-.437.893-.663 3.498-1.524 5.83-2.529 6.998-3.014 3.332-1.386 4.025-1.627 4.476-1.635z")
}
