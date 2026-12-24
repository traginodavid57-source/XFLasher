package com.xflasher.app

import androidx.compose.ui.unit.sp
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.Html
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.ScrollView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.viewinterop.AndroidView
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.google.android.material.card.MaterialCardView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var legacyLayout: View
    private lateinit var layoutTerminal: LinearLayout
    private lateinit var tvTerminalDot: TextView
    private lateinit var tvTerminalTargetBadge: TextView
    private lateinit var cardTerminalAnim: MaterialCardView
    private lateinit var tvCuteMascot: TextView
    private lateinit var tvCuteAnim: TextView
    private lateinit var pbTerminal: ProgressBar
    private lateinit var tvTerminalLog: TextView
    private lateinit var terminalScroll: ScrollView
    private lateinit var btnTerminalDone: Button
    private lateinit var btnTerminalReboot: Button
    private lateinit var btnCopyTerminal: TextView
    private var activeSlot by mutableStateOf<String?>(null)
    private var viewedSlot by mutableStateOf<String?>(null)
    private var openRestoreList by mutableStateOf(false)
    private var bootImages by mutableStateOf<Map<String, BootImageInfo>>(emptyMap())
    private var slotFlags by mutableStateOf<Map<String, Pair<Boolean?, Boolean?>>>(emptyMap())
    private var slotPartitions by mutableStateOf<Set<String>?>(null)
    private var checkingDevice by mutableStateOf(false)
    private var bootloaderType by mutableStateOf<String?>(null)
    private var tvRootStatus by mutableStateOf("—")
    private var tvSlotStatus by mutableStateOf("—")
    private var tvAndroidApi by mutableStateOf("—")
    private var tvDeviceModel by mutableStateOf("—")
    private var tvSystemVersion by mutableStateOf("—")
    private var tvArch by mutableStateOf("—")
    private var tvKernel by mutableStateOf("—")
    private var tvPartDir by mutableStateOf("—")
    private var tvImgPath by mutableStateOf("—")
    private var tvZipPath by mutableStateOf("—")
    private var tvSelectedPartition by mutableStateOf("—")
    private var tvLog by mutableStateOf("—")
    private var tvRecoveryInfo by mutableStateOf("—")
    private var tvRecoveryPath by mutableStateOf("—")

    private var flashMenu by mutableIntStateOf(0)
    private var imageReady by mutableStateOf(false)
    private var zipReady by mutableStateOf(false)
    private var entries by mutableStateOf<List<BackupEntry>>(emptyList())
    private val backupPartitionChecks = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()

    private var selectedImgFile: File? = null
    private var selectedZipFile: File? = null
    private var selectedPartitionName: String = ""
    private var currentTab by mutableIntStateOf(0)
    private var isBusyNow: Boolean = false
    private var composeNavVisible by mutableStateOf(true)
    private val wallpaper by lazy { Wallpaper(this) }
    private var currentRecoveryInfo: RecoveryInfo? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    private val pickImgLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val file = copyUriToCache(uri, "input_image.img")
            if (file != null) {
                selectedImgFile = file
                tvImgPath = "${getString(R.string.file_label)}: ${file.name}\n${getString(R.string.ui_size)} : ${file.length() / 1024} KB\nCache: ${file.absolutePath}"
                appendLog(getString(R.string.ui_img_file_selected) + ": ${file.absolutePath}")
                showStyledPartitionPickerDialog(file)
            }
        }
    }

    private val pickZipLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val file = copyUriToCache(uri, "anykernel.zip")
            if (file != null) {
                selectedZipFile = file
                tvZipPath = "${getString(R.string.file_label)}: ${file.name}\n${getString(R.string.ui_size)} : ${file.length() / 1024} KB\nCache: ${file.absolutePath}"
                zipReady = true
                appendLog(getString(R.string.ui_anykernel_zip_file_selected) + ": ${file.absolutePath}")
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("current_tab", currentTab)
        outState.putInt("flash_menu", flashMenu)
        outState.putString("viewed_slot", viewedSlot)
    }

    override fun attachBaseContext(base: android.content.Context) {
        Lang.restore(base)
        super.attachBaseContext(base)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Lang.init(this)
        supportActionBar?.hide()
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        legacyLayout = layoutInflater.inflate(R.layout.activity_main_unslop, null, false)
        val composeRoot = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                XFlasherTheme {
                    val appearance = LocalAppearance.current
                    val glass = appearance.glass && composeNavVisible
                    val lightBars = !appearance.dark && composeNavVisible
                    val miuixBlur = appearance.style == UiStyle.MIUIX && appearance.effects &&
                        composeNavVisible && Build.VERSION.SDK_INT >= 31
                    val navBackdrop = if (glass || miuixBlur) rememberLayerBackdrop() else null
                    val frostedPanels = wallpaper.image != null && (glass || miuixBlur)
                    val panelBackdrop = if (frostedPanels) rememberLayerBackdrop() else null
                    var navigationHeight by remember { mutableIntStateOf(0) }
                    val contentBottom = with(LocalDensity.current) { navigationHeight.toDp() } + 12.dp
                    LaunchedEffect(Unit) { wallpaper.load() }
                    SideEffect {
                        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                            isAppearanceLightStatusBars = lightBars
                            isAppearanceLightNavigationBars = lightBars
                        }
                    }
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().then(
                            if (navBackdrop != null) Modifier.layerBackdrop(navBackdrop) else Modifier
                        )) {
                            Box(Modifier.fillMaxSize().then(
                                if (panelBackdrop != null) Modifier.layerBackdrop(panelBackdrop) else Modifier
                            ).background(MaterialTheme.colorScheme.background)) {
                                WallpaperLayer(wallpaper, Modifier.fillMaxSize())
                            }
                            androidx.compose.runtime.CompositionLocalProvider(
                                LocalPanelBackdrop provides panelBackdrop,
                            ) {
                                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                                ))) {
                                    if (!composeNavVisible) {
                                        AndroidView({ legacyLayout }, Modifier.fillMaxSize().navigationBarsPadding())
                                    } else if (currentTab == 4) {
                                        SettingsScreen(wallpaper = wallpaper, contentBottom = contentBottom, onLanguage = ::showLanguagePickerDialog,
                                            onClearCache = ::clearTempCache)
                                    } else MainPage(contentBottom)
                                }
                            }
                        }
                        if (composeNavVisible && wallpaper.image != null) {
                            val scrim = MaterialTheme.colorScheme.background.copy(alpha = .84f)
                            Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(scrim))
                            Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                                    .windowInsetsBottomHeight(WindowInsets.navigationBars).background(scrim))
                        }
                        if (composeNavVisible) Box(Modifier.align(Alignment.BottomCenter)
                            .onSizeChanged { navigationHeight = it.height }
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            // Miuix already positions its floating bar above the system navigation.
                            .then(if (appearance.style == UiStyle.MIUIX) Modifier else
                                Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)))) {
                            GlassBottomNavigation(selectedIndex = currentTab, backdrop = navBackdrop, onSelected = ::switchTab)
                        }
                    }
                }
            }
        }
        setContentView(composeRoot)

        layoutTerminal = legacyView(R.id.layoutTerminal)
        tvTerminalDot = legacyView(R.id.tvTerminalDot)
        tvTerminalTargetBadge = legacyView(R.id.tvTerminalTargetBadge)
        cardTerminalAnim = legacyView(R.id.cardTerminalAnim)
        tvCuteMascot = legacyView(R.id.tvCuteMascot)
        tvCuteAnim = legacyView(R.id.tvCuteAnim)
        pbTerminal = legacyView(R.id.pbTerminal)
        tvTerminalLog = legacyView(R.id.tvTerminalLog)
        terminalScroll = legacyView(R.id.terminalScroll)
        btnTerminalDone = legacyView(R.id.btnTerminalDone)
        btnTerminalReboot = legacyView(R.id.btnTerminalReboot)
        btnCopyTerminal = legacyView(R.id.btnCopyTerminal)
        setupBackNavigation()
        for (part in FlashManager.backupPartitions) {
            backupPartitionChecks[part] = part in setOf("boot", "init_boot", "vendor_boot", "dtbo")
        }

        btnCopyTerminal.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("XFLasher Log", tvTerminalLog.text.toString()))
            Toast.makeText(this, getString(R.string.ui_terminal_log_copied), Toast.LENGTH_SHORT).show()
        }

        btnTerminalDone.setOnClickListener {
            if (!isBusyNow) closeTerminalToCurrentTab()
        }

        btnTerminalReboot.setOnClickListener {
            showStyledRebootConfirmDialog()
        }

        fillBasicDeviceInfo()
        currentTab = savedInstanceState?.getInt("current_tab")?.coerceIn(0, 4) ?: 0
        flashMenu = savedInstanceState?.getInt("flash_menu") ?: 0
        viewedSlot = savedInstanceState?.getString("viewed_slot")?.takeIf { it == "_a" || it == "_b" }
        tvImgPath = getString(R.string.ui_no_img_file_selected_yet)
        tvZipPath = getString(R.string.ui_no_zip_file_selected_yet)
        tvSelectedPartition = getString(R.string.ui_target_partition_not_selected)
        tvLog = getString(R.string.ready_log)
        btnCopyTerminal.text = getString(R.string.copy_log)
        btnTerminalDone.text = getString(R.string.terminal_in_progress)
        btnTerminalReboot.text = getString(R.string.reboot_device)
        tvCuteAnim.text = getString(R.string.terminal_preparing)
        tvTerminalLog.text = getString(R.string.waiting_command)
    }

    private fun showLanguagePickerDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.ui_select_language)
            .setSingleChoiceItems(Lang.names, Lang.tags.indexOf(Lang.getLanguage())) { dialog, index ->
                dialog.dismiss()
                Lang.setLanguage(Lang.tags[index])
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (layoutTerminal.visibility == View.VISIBLE) {
                    if (isBusyNow) {
                        Toast.makeText(this@MainActivity, getString(R.string.ui_operation_in_progress_please_wait_until_finished), Toast.LENGTH_SHORT).show()
                    } else {
                        closeTerminalToCurrentTab()
                    }
                    return
                }

                if (currentTab == 1 && flashMenu != 0) {
                    showFlashSubMenu(0)
                    return
                }

                if (currentTab == 0 && viewedSlot != null) {
                    viewedSlot = null
                    return
                }

                if (currentTab != 0) {
                    switchTab(0)
                    return
                }

                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
            }
        })
    }

    private fun closeTerminalToCurrentTab() {
        layoutTerminal.visibility = View.GONE
        setBottomNavigationVisible(true)
        if (currentTab == 1) {
            showFlashSubMenu(0)
        } else if (currentTab == 2) {
            refreshRecoveryAndBackups()
        }
    }

    private fun openUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.ui_cannot_open_url) + url, Toast.LENGTH_SHORT).show()
        }
    }

    private fun exportDiagnosticsToClipboard() {
        val prefs = getSharedPreferences("xflasher_prefs", MODE_PRIVATE)
        val rec = currentRecoveryInfo
        val diag = buildString {
            appendLine("=== XFLasher Diagnostics ===")
            appendLine("Version : 1.9")
            appendLine("Language: ${Lang.getLanguage()}")
            appendLine("Device  : ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android : ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Build   : ${Build.DISPLAY}")
            appendLine("ABI     : ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("Kernel  : ${System.getProperty("os.version")}")
            appendLine("Root    : ${tvRootStatus}")
            appendLine("Slot    : ${tvSlotStatus}")
            appendLine("PartDir : ${tvPartDir}")
            appendLine("Recovery: ${rec?.name ?: "Unknown"} (${rec?.detectedBy ?: "-"})")
            appendLine("RecPath : ${rec?.baseDir ?: "-"}/${if (rec?.isCustomRecovery == true) rec.serial + "/" else ""}")
            appendLine()
            appendLine("=== Log Output ===")
            appendLine(tvLog.toString())
        }
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("XFLasher Diagnostics", diag))
        Toast.makeText(this, getString(R.string.ui_diagnostics_copied_to_clipboard), Toast.LENGTH_SHORT).show()
    }

    private fun clearTempCache() {
        val dir = File(cacheDir, "xflash_tmp")
        val count = dir.listFiles()?.size ?: 0
        val freed = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
        dir.deleteRecursively()
        selectedImgFile = null
        selectedZipFile = null
        selectedPartitionName = ""
        tvImgPath = getString(R.string.ui_no_img_file_selected_yet)
        tvZipPath = getString(R.string.ui_no_zip_file_selected_yet)
        tvSelectedPartition = getString(R.string.ui_target_partition_not_selected)
        imageReady = false
        zipReady = false
        Toast.makeText(
            this,
            resources.getQuantityString(R.plurals.cache_cleared, count, count, freed / 1024),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun vibrateOnDone() {
        val prefs = getSharedPreferences("xflasher_prefs", MODE_PRIVATE)
        if (!prefs.getBoolean("vibrate_done", true)) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                @Suppress("DEPRECATION")
                v.vibrate(180)
            }
        } catch (_: Exception) {
        }
    }

    private fun fillBasicDeviceInfo() {
        val model = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        tvDeviceModel = "$model (" + Build.DEVICE + ")"
        thread {
            val suffix = runCatching {
                ProcessBuilder("getprop", "ro.boot.slot_suffix").start()
                    .inputStream.bufferedReader().use { it.readText().trim() }
            }.getOrNull()
            runOnUiThread {
                if (activeSlot == null && suffix in listOf("_a", "_b")) activeSlot = suffix
            }
        }
        tvAndroidApi = "Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}"
        tvSystemVersion = Build.DISPLAY ?: "-"
        val abi = if (Build.SUPPORTED_ABIS.isNotEmpty()) Build.SUPPORTED_ABIS[0] else "-"
        tvArch = abi
        tvKernel = System.getProperty("os.version") ?: "-"
    }

    private fun switchTab(index: Int) {
        openRestoreList = false
        if (index == 0 && currentTab == 0) viewedSlot = null
        currentTab = index
        if (index == 1) showFlashSubMenu(0)
        if (index == 2) refreshRecoveryAndBackups()
    }

    private fun showFlashSubMenu(menuIndex: Int) {
        flashMenu = menuIndex
    }

    private fun setBottomNavigationVisible(visible: Boolean) {
        composeNavVisible = visible
    }

    private fun <T : View> legacyView(id: Int): T = legacyLayout.findViewById(id)

    private fun refreshRecoveryAndBackups() {
        tvRecoveryInfo = getString(R.string.ui_detecting_custom_recovery)
        tvRecoveryPath = getString(R.string.ui_path_scanning)
        thread {
            if (!ShellHelper.isRootAvailable()) {
                runOnUiThread {
                    currentRecoveryInfo = null
                    entries = emptyList()
                    tvRecoveryInfo = getString(R.string.ui_no_root)
                    tvRecoveryPath = "—"
                }
                return@thread
            }
            val info = BackupManager.detectRecovery()
            val backups = BackupManager.listBackups(info)
            runOnUiThread {
                currentRecoveryInfo = info
                val modeLabel = if (info.isCustomRecovery) {
                    getString(R.string.ui_custom_recovery)
                } else {
                    getString(R.string.ui_no_custom_recovery_standard)
                }
                tvRecoveryInfo = "${getString(R.string.ui_mode)}     : ${info.name}\n${getString(R.string.ui_status)}   : $modeLabel\n${getString(R.string.ui_detected_detail)} : ${info.detectedBy}"
                tvRecoveryPath = if (info.isCustomRecovery) {
                    "${getString(R.string.ui_path_detail)}     : ${info.baseDir}/${info.serial}/"
                } else {
                    "${getString(R.string.ui_path_detail)}     : ${info.baseDir}/"
                }
                renderBackupList(backups)
            }
        }
    }

    private fun renderBackupList(backups: List<BackupEntry>) {
        entries = backups
    }

    @Composable
    private fun MainPage(contentBottom: Dp) {
        val colors = MaterialTheme.colorScheme
        val scroll = androidx.compose.runtime.key(currentTab, flashMenu, viewedSlot) { rememberScrollState() }
        val inset = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
        Column(Modifier.fillMaxSize().verticalScroll(scroll)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = contentBottom),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (currentTab == 0 && viewedSlot != null) 4.dp else 10.dp)) {
                PageHeader(wallpaper.image != null) {
                    Text(when (currentTab) {
                        0 -> "XFLasher"
                        1 -> getString(R.string.ui_flash_center)
                        2 -> getString(R.string.ui_backup_center)
                        else -> getString(R.string.ui_about_xflasher)
                    }, inset, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                    if (currentTab == 1 && flashMenu == 0) Text(getString(R.string.ui_choose_the_type_of_file_you_want), inset, color = colors.onSurfaceVariant, fontSize = 13.sp)
                    if (currentTab == 3) Text(getString(R.string.ui_a_tool_for_flashing_raw_img_partitions), inset, color = colors.onSurfaceVariant, fontSize = 13.sp)
                }
                when (currentTab) {
                    0 -> {
                        val detail = viewedSlot
                        if (detail != null) {
                            SlotDetails(detail)
                        } else {
                            Panel(title = getString(R.string.home_device)) {
                                InfoRow(getString(R.string.home_model), tvDeviceModel)
                                InfoRow(getString(R.string.system_version_label), tvSystemVersion)
                                InfoRow(getString(R.string.kernel_version_label), tvKernel)
                                InfoRow(getString(R.string.home_slot_suffix), activeSlot ?: "—")
                                bootloaderType?.let { InfoRow("Bootloader", it) }
                                InfoRow(getString(R.string.android_api_label), tvAndroidApi)
                                InfoRow(getString(R.string.home_arch), tvArch)
                                InfoRow(getString(R.string.root_status_label), tvRootStatus)
                                if (tvPartDir != "—") InfoRow(getString(R.string.home_partitions), tvPartDir)
                            }
                            for (suffix in listOf("_a", "_b")) {
                                if (activeSlot != null || slotPartitions?.contains("boot$suffix") == true) {
                                    SlotPanel(suffix)
                                }
                            }
                            AppButton(getString(R.string.ui_refresh_device_status), ::checkDeviceAndRoot,
                                Modifier.fillMaxWidth(), enabled = !checkingDevice)
                        }
                    }
                    1 -> when (flashMenu) {
                        0 -> {
                            Panel(title = getString(R.string.ui_flash_partition_img)) {
                                Text(getString(R.string.ui_flash_raw_image_files_to_boot_init), inset, color = colors.onSurface, fontSize = 13.sp)
                                AppButton(getString(R.string.ui_open_partition_flash_menu), { showFlashSubMenu(1) }, inset.fillMaxWidth())
                            }
                            Panel(title = getString(R.string.flash_anykernel_title)) {
                                Text(getString(R.string.ui_flash_anykernel3_packages_zip_automatically_via_update), inset, color = colors.onSurface, fontSize = 13.sp)
                                AppButton(getString(R.string.ui_open_anykernel_flash_menu), { showFlashSubMenu(2) }, inset.fillMaxWidth())
                            }
                        }
                        else -> {
                            val img = flashMenu == 1
                            Panel(title = if (img) getString(R.string.ui_mode_flash_partition_img) else getString(R.string.mode_flash_anykernel)) {
                                Text(if (img) tvImgPath else tvZipPath, inset, color = colors.onSurface, fontSize = 13.sp)
                                Text(if (img) tvSelectedPartition else getString(R.string.ui_target_partition_automatic_by_anykernel3), inset, color = colors.onSurfaceVariant, fontSize = 13.sp)
                                AppButton(if (img) getString(R.string.ui_xflash_select_img_file) else getString(R.string.ui_xflash_select_zip_file), {
                                    if (img) pickImgLauncher.launch("*/*") else pickZipLauncher.launch("*/*")
                                }, inset.fillMaxWidth())
                            }
                            // The write action sits apart from file selection.
                            AppButton(if (img) getString(R.string.ui_start_flash_img) else getString(R.string.ui_start_flash_anykernel), {
                                if (img) confirmRiskAndFlashImage() else confirmRiskAndFlashAnyKernel()
                            }, Modifier.padding(top = 8.dp).fillMaxWidth(), enabled = if (img) imageReady else zipReady, role = ButtonRole.DESTRUCTIVE)
                            AppButton(getString(R.string.back), { showFlashSubMenu(0) })
                        }
                    }
                    2 -> {
                        Panel {
                            InfoRow(getString(R.string.ui_detected_custom_recovery), "$tvRecoveryInfo\n$tvRecoveryPath")
                            AppButton(getString(R.string.ui_re_detect_recovery_refresh_backups), ::refreshRecoveryAndBackups, inset.fillMaxWidth())
                        }
                        Panel(title = getString(R.string.ui_create_recovery_compatible_backup)) {
                            Text(getString(R.string.ui_saved_in_native_emmc_win_format_with), inset, color = colors.onSurfaceVariant, fontSize = 13.sp)
                            FlashManager.backupPartitions.toList().chunked(2).forEach { pair ->
                                Row(Modifier.padding(horizontal = 14.dp)) {
                                    pair.forEach { part ->
                                        val checked = backupPartitionChecks[part] == true
                                        Row(Modifier.weight(1f).heightIn(min = 48.dp).toggleable(checked,
                                            role = androidx.compose.ui.semantics.Role.Checkbox,
                                            onValueChange = { backupPartitionChecks[part] = it }),
                                            verticalAlignment = Alignment.CenterVertically) {
                                            if (LocalAppearance.current.style == UiStyle.MIUIX) {
                                                top.yukonga.miuix.kmp.basic.Checkbox(checked, null)
                                            } else androidx.compose.material3.Checkbox(checked, null)
                                            Text(part, Modifier.padding(start = 10.dp), color = colors.onSurface, fontSize = 14.sp)
                                        }
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                            AppButton(getString(R.string.ui_create_backup_now), ::confirmCreateRecoveryBackup, inset.fillMaxWidth(), role = ButtonRole.PRIMARY)
                        }
                        val restoreAnchor = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
                        LaunchedEffect(openRestoreList) {
                            if (openRestoreList) {
                                androidx.compose.runtime.withFrameNanos { }
                                restoreAnchor.bringIntoView()
                            }
                        }
                        Panel(title = getString(R.string.ui_existing_recovery_backups),
                            modifier = Modifier.bringIntoViewRequester(restoreAnchor)) {
                            if (entries.isEmpty()) Text(getString(R.string.ui_no_backups_found_yet), inset, color = colors.onSurfaceVariant, fontSize = 13.sp)
                            entries.forEach { b ->
                                SettingRow(b.folderName, "${b.recoveryType} · ${b.partitions.joinToString()}\n${b.fullPath}")
                                Row(inset, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AppButton(getString(R.string.ui_restore), { confirmRestoreBackup(b) }, Modifier.weight(1f))
                                    AppButton(getString(R.string.ui_delete), { confirmDeleteBackup(b) }, Modifier.weight(1f), role = ButtonRole.DESTRUCTIVE)
                                }
                            }
                        }
                    }
                    else -> {
                        Panel(title = getString(R.string.developer_section)) {
                            SettingRow("sennamyb", getString(R.string.author_role), onClick = { openUrl("https://t.me/sennamyb") })
                        }
                        Panel(title = getString(R.string.contact_section)) {
                            SettingRow("Telegram", "@sennamyb", onClick = { openUrl("https://t.me/sennamyb") })
                            SettingRow("GitHub", "sennamyb", onClick = { openUrl("https://github.com/sennamyb") })
                        }
                        Panel(title = getString(R.string.log_output_label)) {
                            SettingRow(getString(R.string.ui_refresh_diagnostics), getString(R.string.ui_update_root_status_slot_and_partition_list), onClick = ::checkDeviceAndRoot)
                            Text(tvLog, inset, color = colors.onSurface, fontSize = 12.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                            Row(inset, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppButton(getString(R.string.export_diagnostics), ::exportDiagnosticsToClipboard, Modifier.weight(1f))
                                AppButton(getString(R.string.clear_log), { tvLog = getString(R.string.ready_log) }, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun slotTitle(suffix: String): String {
        val title = "Slot " + suffix.last().uppercaseChar()
        return if (suffix == activeSlot) "$title · " + getString(R.string.ui_active) else title
    }

    @Composable
    private fun SlotPanel(suffix: String, detailed: Boolean = false, kernelVersion: String? = null) {
        val partitions = slotPartitions
        Panel {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(slotTitle(suffix), color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (!detailed) {
                    androidx.compose.material3.TextButton(onClick = { viewedSlot = suffix }) {
                        Text(getString(R.string.home_view_slot))
                    }
                }
            }
            if (partitions == null) {
                kernelVersion?.let { InfoRow(getString(R.string.kernel_version_label), it) }
                Text(getString(R.string.home_slot_refresh), Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            } else {
                val boot = bootImages["boot$suffix"]
                val init = bootImages["init_boot$suffix"]
                val unknown = getString(R.string.slot_unknown)
                InfoRow("Boot SHA‑1", boot?.sha1?.take(8) ?: unknown)
                kernelVersion?.let { InfoRow(getString(R.string.kernel_version_label), it) }
                InfoRow("boot.img", boot?.format ?: unknown)
                if ("init_boot$suffix" in partitions) InfoRow("init_boot.img", init?.format ?: unknown)
                if ("vendor_dlkm$suffix" in partitions) InfoRow("vendor_dlkm", getString(R.string.ui_detected_detail))
                if (detailed) {
                    val flags = slotFlags[suffix]
                    flags?.first?.let { InfoRow(getString(R.string.slot_bootable), flagText(it)) }
                    flags?.second?.let { InfoRow(getString(R.string.slot_successful), flagText(it)) }
                    if ("vendor_boot$suffix" in partitions) InfoRow("vendor_boot", "vendor_boot$suffix")
                    boot?.sha1?.let { hash ->
                        Text(getString(R.string.slot_full_hash), Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            Text(hash, Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    private fun flagText(value: Boolean) = getString(if (value) android.R.string.yes else android.R.string.no)

    @Composable
    private fun SlotDetails(suffix: String) {
        var showKernel by remember(suffix) { mutableStateOf(false) }
        SlotPanel(
            suffix,
            detailed = true,
            kernelVersion = tvKernel.takeIf { showKernel && suffix == activeSlot },
        )
        val action = Modifier.fillMaxWidth()
        Text(getString(R.string.slot_action_notice), Modifier.padding(horizontal = 12.dp),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
        AppButton(getString(R.string.flash_center_title), { switchTab(1) }, action)
        AppButton(getString(R.string.backup_center_title), { switchTab(2) }, action)
        AppButton(getString(R.string.ui_restore), {
            switchTab(2)
            openRestoreList = true
        }, action)
        if (suffix == activeSlot) {
            AppButton(getString(R.string.slot_check_kernel), { showKernel = !showKernel }, action)
        }
        AppButton(getString(R.string.ui_refresh_device_status), ::checkDeviceAndRoot, action, enabled = !checkingDevice)
        AppButton(getString(R.string.back), { viewedSlot = null }, action)
    }

    @Composable
    private fun InfoRow(label: String, value: String) {
        val colors = MaterialTheme.colorScheme
        val compact = currentTab == 0
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = if (compact) 2.dp else 7.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(label, Modifier.weight(if (compact) .37f else .42f), color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 17.sp)
            Text(value, Modifier.weight(if (compact) .63f else .58f), color = colors.onSurface, fontSize = 13.sp, lineHeight = 17.sp,
                textAlign = if (compact) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.End)
        }
    }

    private fun confirmCreateRecoveryBackup() {
        val info = currentRecoveryInfo
        if (info == null) {
            Toast.makeText(this, getString(R.string.ui_recovery_info_not_ready_yet_refresh_first), Toast.LENGTH_SHORT).show()
            return
        }
        val selected = FlashManager.backupPartitions.filter { backupPartitionChecks[it] == true }
        if (selected.isEmpty()) {
            Toast.makeText(this, getString(R.string.ui_select_at_least_one_partition_to_backup), Toast.LENGTH_SHORT).show()
            return
        }
        showStyledCreateBackupDialog(info, selected)
    }

    private fun showStyledCreateBackupDialog(info: RecoveryInfo, selected: List<String>) {
        val dp = resources.displayMetrics.density
        val isCustom = info.isCustomRecovery
        val levelColorHex = if (isCustom) "#22C55E" else "#F59E0B"
        val levelColor = Color.parseColor(levelColorHex)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#13151D"))
                cornerRadius = 26f * dp
                setStroke((1.2f * dp).toInt(), Color.parseColor("#2A2F3D"))
            }
            setPadding((20 * dp).toInt(), (20 * dp).toInt(), (20 * dp).toInt(), (16 * dp).toInt())
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tvTitle = TextView(this).apply {
            text = getString(R.string.ui_create_backup)
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvBadge = TextView(this).apply {
            text = if (isCustom) info.name else getString(R.string.ui_standard)
            setTextColor(Color.parseColor("#93C5FD"))
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = 10f * dp
            }
            setPadding((10 * dp).toInt(), (4 * dp).toInt(), (10 * dp).toInt(), (4 * dp).toInt())
        }
        headerRow.addView(tvTitle)
        headerRow.addView(tvBadge)
        container.addView(headerRow)

        val tvLevel = TextView(this).apply {
            text = if (isCustom) {
                getString(R.string.ui_mode_recovery_backup, info.name)
            } else {
                getString(R.string.ui_mode_standard_backup_no_custom_recovery)
            }
            setTextColor(levelColor)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A1D26"))
                cornerRadius = 12f * dp
                setStroke((1f * dp).toInt(), levelColor)
            }
            setPadding((12 * dp).toInt(), (8 * dp).toInt(), (12 * dp).toInt(), (8 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * dp).toInt() }
        }
        container.addView(tvLevel)

        val targetPath = if (isCustom) {
            "${info.baseDir}/${info.serial}/<timestamp>/"
        } else {
            "${info.baseDir}/<timestamp>/"
        }
        val formatDesc = if (isCustom) {
            ".emmc.win + .sha2 + .info"
        } else {
            ".img + .sha256 + .info"
        }

        val tvFileInfo = TextView(this).apply {
            text = "${getString(R.string.ui_target)} : $targetPath\n${getString(R.string.ui_parts)}  : ${selected.joinToString(", ")}\n${getString(R.string.ui_format)} : $formatDesc"
            setTextColor(Color.parseColor("#D1D5DB"))
            textSize = 12f
            setTypeface(Typeface.MONOSPACE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#181A22"))
                cornerRadius = 14f * dp
                setStroke((1f * dp).toInt(), Color.parseColor("#232836"))
            }
            setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * dp).toInt() }
        }
        container.addView(tvFileInfo)

        val tvNote = TextView(this).apply {
            text = if (isCustom) {
                getString(R.string.ui_note_nbackup_will_be_saved_in_recovery, info.name)
            } else {
                getString(R.string.ui_note_nno_custom_recovery_detected_backup_will)
            }
            setTextColor(if (isCustom) Color.parseColor("#9CA3AF") else Color.parseColor("#FCD34D"))
            textSize = 12f
            setLineSpacing(2f * dp, 1f)
            background = GradientDrawable().apply {
                setColor(if (isCustom) Color.parseColor("#181A22") else Color.parseColor("#251E10"))
                cornerRadius = 14f * dp
                if (!isCustom) setStroke((1f * dp).toInt(), Color.parseColor("#78350F"))
            }
            setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * dp).toInt() }
        }
        container.addView(tvNote)

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (16 * dp).toInt() }
        }

        val btnBack = TextView(this).apply {
            text = getString(R.string.ui_cancel)
            setTextColor(Color.parseColor("#E5E7EB"))
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = 14f * dp
                setStroke((1f * dp).toInt(), Color.parseColor("#334155"))
            }
            setPadding((12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = (8 * dp).toInt()
            }
        }

        val btnConfirm = TextView(this).apply {
            text = getString(R.string.ui_start_backup)
            setTextColor(Color.WHITE)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(if (isCustom) Color.parseColor("#2563EB") else Color.parseColor("#D97706"))
                cornerRadius = 14f * dp
            }
            setPadding((12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f).apply {
                marginStart = (8 * dp).toInt()
            }
        }

        footer.addView(btnBack)
        footer.addView(btnConfirm)
        container.addView(footer)

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_Translucent_NoTitleBar)
            .setView(ScrollView(this).apply { addView(container) })
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnBack.setOnClickListener { dialog.dismiss() }
        btnConfirm.setOnClickListener {
            dialog.dismiss()
            runBackupTerminal(info, selected)
        }
        dialog.show()
    }

    private fun showExternalStorageAdviceDialog(info: RecoveryInfo) {
        val dp = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#13151D"))
                cornerRadius = 26f * dp
                setStroke((1.2f * dp).toInt(), Color.parseColor("#78350F"))
            }
            setPadding((20 * dp).toInt(), (20 * dp).toInt(), (20 * dp).toInt(), (16 * dp).toInt())
        }

        container.addView(TextView(this).apply {
            text = getString(R.string.ui_move_backup_to_external_storage)
            setTextColor(Color.parseColor("#FCD34D"))
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
        })

        container.addView(TextView(this).apply {
            text = getString(R.string.ui_no_custom_recovery_was_detected_on_this, info.baseDir)
            setTextColor(Color.parseColor("#D1D5DB"))
            textSize = 12.5f
            setLineSpacing(2f * dp, 1f)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#181A22"))
                cornerRadius = 14f * dp
                setStroke((1f * dp).toInt(), Color.parseColor("#232836"))
            }
            setPadding((12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * dp).toInt() }
        })

        val btnOk = TextView(this).apply {
            text = getString(R.string.ui_i_understand)
            setTextColor(Color.WHITE)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#D97706"))
                cornerRadius = 14f * dp
            }
            setPadding((16 * dp).toInt(), (12 * dp).toInt(), (16 * dp).toInt(), (12 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (16 * dp).toInt() }
        }
        container.addView(btnOk)

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_Translucent_NoTitleBar)
            .setView(ScrollView(this).apply { addView(container) })
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnOk.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun runBackupTerminal(info: RecoveryInfo, selected: List<String>) {
        val prefs = getSharedPreferences("xflasher_prefs", MODE_PRIVATE)
        val fontSp = prefs.getInt("terminal_font_size", 11)

        isBusyNow = true
        setBottomNavigationVisible(false)
        layoutTerminal.visibility = View.VISIBLE

        tvTerminalLog.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSp.toFloat())
        tvCuteAnim.setTextSize(TypedValue.COMPLEX_UNIT_SP, (fontSp + 1).toFloat())

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tvTerminalTargetBadge.text = getString(R.string.ui_backup)
        tvTerminalTargetBadge.setBackgroundColor(Color.parseColor("#12231A"))
        tvTerminalTargetBadge.setTextColor(Color.parseColor("#4ADE80"))
        cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#0F172A"))
        cardTerminalAnim.strokeColor = Color.parseColor("#1E3A8A")
        tvCuteMascot.setTextColor(Color.parseColor("#38BDF8"))
        tvCuteMascot.text = getString(R.string.ui_backup_running)
        tvCuteAnim.text = getString(R.string.ui_creating_backup)
        pbTerminal.indeterminateTintList = ColorStateList.valueOf(Color.parseColor("#38BDF8"))
        pbTerminal.visibility = View.VISIBLE
        tvTerminalLog.text = ""
        btnTerminalDone.isEnabled = false
        btnTerminalDone.alpha = 0.7f
        btnTerminalDone.text = getString(R.string.ui_backup_in_progress_please_wait)
        btnTerminalDone.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1E293B"))
        btnTerminalReboot.visibility = View.GONE

        val isRunning = AtomicBoolean(true)
        val spinners = arrayOf("[|]", "[/]", "[-]", "[\\]")
        val animRunnable = object : Runnable {
            var idx = 0
            override fun run() {
                if (!isRunning.get()) return
                tvCuteMascot.text = "${spinners[idx % spinners.size]} " + getString(R.string.ui_backup_running_detail)
                idx++
                mainHandler.postDelayed(this, 160)
            }
        }
        mainHandler.post(animRunnable)

        thread {
            val onLine: (String) -> Unit = { line ->
                runOnUiThread {
                    tvTerminalLog.append("$line\n")
                    terminalScroll.post { terminalScroll.fullScroll(View.FOCUS_DOWN) }
                }
            }

            val (exitCode, _) = BackupManager.createRecoveryBackup(info, selected, onLine)
            isRunning.set(false)
            isBusyNow = false

            runOnUiThread {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                pbTerminal.visibility = View.GONE
                vibrateOnDone()

                if (exitCode == 0) {
                    cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#06281E"))
                    cardTerminalAnim.strokeColor = Color.parseColor("#10B981")
                    tvCuteMascot.text = getString(R.string.ui_ok_backup_complete)
                    tvCuteAnim.text = getString(R.string.ui_backup_saved_successfully)
                    tvCuteMascot.setTextColor(Color.parseColor("#34D399"))
                } else {
                    cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#2A1215"))
                    cardTerminalAnim.strokeColor = Color.parseColor("#EF4444")
                    tvCuteMascot.text = getString(R.string.ui_warn_backup_partial_failed)
                    tvCuteAnim.text = getString(R.string.ui_backup_finished_with_code_check_log, exitCode)
                    tvCuteMascot.setTextColor(Color.parseColor("#F87171"))
                }
                btnTerminalDone.text = getString(R.string.ui_back_to_backup_center)
                btnTerminalDone.isEnabled = true
                btnTerminalDone.alpha = 1f

                if (!info.isCustomRecovery && exitCode == 0) {
                    showExternalStorageAdviceDialog(info)
                }
            }
        }
    }

    private fun confirmRestoreBackup(backup: BackupEntry) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.ui_restore_backup))
            .setMessage(
                getString(R.string.ui_folder_npartitions_n_nthis_will_overwrite_those, backup.folderName, backup.partitions.joinToString(", "))
            )
            .setPositiveButton(getString(R.string.ui_restore_now)) { _, _ -> runRestoreTerminal(backup) }
            .setNegativeButton(getString(R.string.ui_cancel), null)
            .show()
    }

    private fun runRestoreTerminal(backup: BackupEntry) {
        val prefs = getSharedPreferences("xflasher_prefs", MODE_PRIVATE)
        val fontSp = prefs.getInt("terminal_font_size", 11)

        isBusyNow = true
        setBottomNavigationVisible(false)
        layoutTerminal.visibility = View.VISIBLE

        tvTerminalLog.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSp.toFloat())
        tvCuteAnim.setTextSize(TypedValue.COMPLEX_UNIT_SP, (fontSp + 1).toFloat())

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tvTerminalTargetBadge.text = getString(R.string.ui_restore_detail)
        tvTerminalTargetBadge.setBackgroundColor(Color.parseColor("#2A1215"))
        tvTerminalTargetBadge.setTextColor(Color.parseColor("#FCA5A5"))
        cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#0F172A"))
        cardTerminalAnim.strokeColor = Color.parseColor("#1E3A8A")
        tvCuteMascot.setTextColor(Color.parseColor("#38BDF8"))
        tvCuteMascot.text = getString(R.string.ui_restore_running)
        tvCuteAnim.text = getString(R.string.ui_restoring_partitions_from_backup)
        pbTerminal.indeterminateTintList = ColorStateList.valueOf(Color.parseColor("#38BDF8"))
        pbTerminal.visibility = View.VISIBLE
        tvTerminalLog.text = ""
        btnTerminalDone.isEnabled = false
        btnTerminalDone.alpha = 0.7f
        btnTerminalDone.text = getString(R.string.ui_restore_in_progress_please_wait)
        btnTerminalDone.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1E293B"))
        btnTerminalReboot.visibility = View.GONE

        val isRunning = AtomicBoolean(true)
        val spinners = arrayOf("[|]", "[/]", "[-]", "[\\]")
        val animRunnable = object : Runnable {
            var idx = 0
            override fun run() {
                if (!isRunning.get()) return
                tvCuteMascot.text = "${spinners[idx % spinners.size]} " + getString(R.string.ui_restore_running_detail)
                idx++
                mainHandler.postDelayed(this, 160)
            }
        }
        mainHandler.post(animRunnable)

        thread {
            val onLine: (String) -> Unit = { line ->
                runOnUiThread {
                    tvTerminalLog.append("$line\n")
                    terminalScroll.post { terminalScroll.fullScroll(View.FOCUS_DOWN) }
                }
            }

            val (exitCode, _) = BackupManager.restoreFromBackupFolder(backup, onLine)
            isRunning.set(false)
            isBusyNow = false

            runOnUiThread {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                pbTerminal.visibility = View.GONE
                vibrateOnDone()

                if (exitCode == 0) {
                    cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#06281E"))
                    cardTerminalAnim.strokeColor = Color.parseColor("#10B981")
                    tvCuteMascot.text = getString(R.string.ui_ok_restore_complete)
                    tvCuteAnim.text = getString(R.string.ui_restore_finished_successfully)
                    tvCuteMascot.setTextColor(Color.parseColor("#34D399"))
                } else {
                    cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#2A1215"))
                    cardTerminalAnim.strokeColor = Color.parseColor("#EF4444")
                    tvCuteMascot.text = getString(R.string.ui_fail_restore_error)
                    tvCuteAnim.text = getString(R.string.ui_restore_finished_with_code, exitCode)
                    tvCuteMascot.setTextColor(Color.parseColor("#F87171"))
                }
                btnTerminalDone.text = getString(R.string.ui_back_to_backup_center)
                btnTerminalDone.isEnabled = true
                btnTerminalDone.alpha = 1f
                btnTerminalReboot.visibility = View.VISIBLE
                btnTerminalReboot.isEnabled = true
                btnTerminalReboot.text = getString(R.string.reboot_device)
                btnTerminalReboot.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#16A34A"))
            }
        }
    }

    private fun confirmDeleteBackup(backup: BackupEntry) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.ui_delete_backup))
            .setMessage(getString(R.string.ui_delete_backup_folder_permanently, backup.folderName))
            .setPositiveButton(getString(R.string.ui_delete)) { _, _ ->
                thread {
                    BackupManager.deleteBackupFolder(backup)
                    runOnUiThread {
                        Toast.makeText(this, getString(R.string.ui_backup_deleted), Toast.LENGTH_SHORT).show()
                        refreshRecoveryAndBackups()
                    }
                }
            }
            .setNegativeButton(getString(R.string.ui_cancel), null)
            .show()
    }

    // Probe only block-device names, without reading partition contents.
    private fun readSlotPartitions(directory: String): Set<String>? {
        val names = listOf("boot", "init_boot", "vendor_boot", "vendor_dlkm")
            .flatMap { listOf(it + "_a", it + "_b") }
        val command = "test -d '$directory' || exit 1; for name in " + names.joinToString(" ") +
            "; do if test -b '$directory'/\$name; then echo \$name; fi; done"
        val (code, output) = ShellHelper.runAsRoot(command)
        return if (code == 0) output.lines().filter { it in names }.toSet() else null
    }

    private fun readSlotFlags(index: Int): Pair<Boolean?, Boolean?> {
        // bootctl prints 0 for false even when its exit code is nonzero.
        fun query(operation: String): Boolean? = when (
            ShellHelper.runAsRoot("bootctl $operation $index").second.trim()
        ) {
            "0" -> false
            "1" -> true
            else -> null
        }
        return query("is-slot-bootable") to query("is-slot-marked-successful")
    }

    private fun checkDeviceAndRoot() {
        if (checkingDevice) return
        checkingDevice = true
        thread {
            val rooted = ShellHelper.isRootAvailable()
            if (!rooted) {
                runOnUiThread {
                    checkingDevice = false
                    slotPartitions = null
                    slotFlags = emptyMap()
                    bootImages = emptyMap()
                    bootloaderType = null
                    tvRootStatus = getString(R.string.ui_no_root)
                    tvSlotStatus = "—"
                    tvPartDir = "—"
                }
                return@thread
            }
            val slot = ShellHelper.getSlotSuffix()
            val partDir = ShellHelper.getPartitionDir()
            val abi = if (Build.SUPPORTED_ABIS.isNotEmpty()) Build.SUPPORTED_ABIS[0] else "-"
            val summary = FlashManager.detectSummary()
            val partitions = readSlotPartitions(partDir)
            val images = partitions.orEmpty()
                .filter { it.startsWith("boot_") || it.startsWith("init_boot_") }
                .associateWith { BootImageInfo.read(partDir, it) }
            val flags = if (slot == "_a" || slot == "_b") {
                mapOf("_a" to readSlotFlags(0), "_b" to readSlotFlags(1))
            } else emptyMap()

            val rootVer = if (rooted) {
                val (_, out) = ShellHelper.runAsRoot(
                    "su -v 2>/dev/null || ksud -V 2>/dev/null || magisk -v 2>/dev/null || uname -r"
                )
                val line = out.lines().firstOrNull { it.trim().isNotEmpty() }?.trim() ?: getString(R.string.root_ok)
                if (line.contains("KernelSU", ignoreCase = true)) line else "$line (${getString(R.string.root_ok)})"
            } else {
                getString(R.string.ui_no_root)
            }

            val bootType = when {
                summary.contains("MediaTek") -> "MTK"
                summary.contains("Qualcomm") -> "QCOM"
                else -> "A/B"
            }

            runOnUiThread {
                checkingDevice = false
                if (slot in listOf("_a", "_b")) activeSlot = slot
                slotPartitions = partitions
                slotFlags = flags
                bootImages = images
                bootloaderType = bootType
                tvRootStatus = rootVer
                tvSlotStatus = if (slot.isNotEmpty()) "Slot ${slot.uppercase()} ($bootType)\n$abi" else "${getString(R.string.no_ab_slots)} ($bootType)\n$abi"
                tvPartDir = partDir
                appendLog(getString(R.string.ui_status) + ": root=$rooted, slot=${slot.ifEmpty { "Non-A/B" }}, dir=$partDir")
            }
        }
    }

    private fun showStyledPartitionPickerDialog(imgFile: File) {
        thread {
            val items = FlashManager.getDetectedPartitionItems()
            runOnUiThread {
                val dp = resources.displayMetrics.density

                val container = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#13151D"))
                        cornerRadius = 26f * dp
                        setStroke((1.2f * dp).toInt(), Color.parseColor("#2A2F3D"))
                    }
                    setPadding((18 * dp).toInt(), (18 * dp).toInt(), (18 * dp).toInt(), (14 * dp).toInt())
                }

                container.addView(TextView(this).apply {
                    text = getString(R.string.ui_select_target_partition)
                    setTextColor(Color.WHITE)
                    textSize = 19f
                    setTypeface(typeface, Typeface.BOLD)
                })

                container.addView(TextView(this).apply {
                    text = getString(R.string.ui_file_kb_ncolor_indicator_shows_partition_risk, imgFile.name, imgFile.length() / 1024)
                    setTextColor(Color.parseColor("#9CA3AF"))
                    textSize = 12f
                    setPadding(0, (4 * dp).toInt(), 0, (12 * dp).toInt())
                })

                val legendRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, 0, 0, (10 * dp).toInt())
                }
                legendRow.addView(makeLegendChip(getString(R.string.ui_safe_low), "#22C55E", dp))
                legendRow.addView(makeLegendChip(getString(R.string.ui_medium), "#F59E0B", dp))
                legendRow.addView(makeLegendChip(getString(R.string.ui_high_critical), "#EF4444", dp))
                container.addView(legendRow)

                val scroll = ScrollView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        (420 * dp).toInt().coerceAtMost((resources.displayMetrics.heightPixels * 0.52).toInt())
                    )
                }
                val listLayout = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                }

                var chosenIndex = items.indexOfFirst { it.detected }
                if (chosenIndex < 0) chosenIndex = 0

                val cardViews = mutableListOf<MaterialCardView>()
                val radioViews = mutableListOf<RadioButton>()

                fun refreshSelection() {
                    cardViews.forEachIndexed { idx, card ->
                        val selected = idx == chosenIndex
                        card.strokeColor = if (selected) Color.parseColor("#3B82F6") else Color.parseColor("#232836")
                        card.strokeWidth = ((if (selected) 2f else 1f) * dp).toInt()
                        card.setCardBackgroundColor(
                            Color.parseColor(if (selected) "#1B2436" else "#181A22")
                        )
                        radioViews[idx].isChecked = selected
                    }
                }

                items.forEachIndexed { idx, item ->
                    val risk = FlashManager.getRiskInfo(item.name)
                    val riskColorHex = when {
                        risk.hardbrickPercent >= 50 -> "#EF4444"
                        risk.hardbrickPercent >= 15 -> "#F59E0B"
                        else -> "#22C55E"
                    }

                    val baseName = item.name
                        .removeSuffix("_a")
                        .removeSuffix("_b")
                        .uppercase()

                    val card = MaterialCardView(this).apply {
                        radius = 16f * dp
                        cardElevation = 0f
                        strokeWidth = (1f * dp).toInt()
                        strokeColor = Color.parseColor("#232836")
                        setCardBackgroundColor(Color.parseColor("#181A22"))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = (8 * dp).toInt() }
                        isClickable = true
                        isFocusable = true
                    }

                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding((12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt())
                    }

                    val bar = View(this).apply {
                        layoutParams = LinearLayout.LayoutParams((5 * dp).toInt(), (38 * dp).toInt())
                        setBackgroundColor(Color.parseColor(riskColorHex))
                    }
                    row.addView(bar)

                    val textCol = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        setPadding((12 * dp).toInt(), 0, (8 * dp).toInt(), 0)
                    }

                    textCol.addView(TextView(this).apply {
                        text = baseName
                        setTextColor(Color.WHITE)
                        textSize = 15f
                        setTypeface(typeface, Typeface.BOLD)
                    })

                    val tvDetail = TextView(this).apply {
                        val statusText = if (item.detected) getString(R.string.ui_detected_detail) else getString(R.string.ui_not_found_detail)
                        val statusColor = if (item.detected) "#4ADE80" else "#6B7280"
                        text = "${getString(R.string.ui_target)}: ${item.name}  |  <font color='$statusColor'>$statusText</font>"
                        textSize = 11.5f
                        setTextColor(Color.parseColor("#9CA3AF"))
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            setText(Html.fromHtml(text.toString(), Html.FROM_HTML_MODE_LEGACY))
                        }
                    }
                    textCol.addView(tvDetail)

                    textCol.addView(TextView(this).apply {
                        text = getString(R.string.ui_risk_hardbrick, risk.level, risk.hardbrickPercent)
                        setTextColor(Color.parseColor(riskColorHex))
                        textSize = 10.5f
                        setPadding(0, (2 * dp).toInt(), 0, 0)
                    })

                    row.addView(textCol)

                    val radio = RadioButton(this).apply {
                        isClickable = false
                        isFocusable = false
                        buttonTintList = ColorStateList.valueOf(Color.parseColor("#3B82F6"))
                    }
                    row.addView(radio)

                    card.addView(row)
                    card.setOnClickListener {
                        chosenIndex = idx
                        refreshSelection()
                    }

                    cardViews.add(card)
                    radioViews.add(radio)
                    listLayout.addView(card)
                }

                refreshSelection()
                scroll.addView(listLayout)
                container.addView(scroll)

                val footer = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, (10 * dp).toInt(), 0, 0)
                }

                val btnManual = TextView(this).apply {
                    text = getString(R.string.ui_manual)
                    setTextColor(Color.parseColor("#93C5FD"))
                    textSize = 13f
                    setTypeface(typeface, Typeface.BOLD)
                    setPadding((8 * dp).toInt(), (10 * dp).toInt(), (8 * dp).toInt(), (10 * dp).toInt())
                }
                footer.addView(btnManual)

                footer.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                })

                val btnCancel = TextView(this).apply {
                    text = getString(R.string.ui_cancel)
                    setTextColor(Color.parseColor("#9CA3AF"))
                    textSize = 13f
                    setTypeface(typeface, Typeface.BOLD)
                    setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
                }
                footer.addView(btnCancel)

                val btnPick = TextView(this).apply {
                    text = getString(R.string.ui_select_partition)
                    setTextColor(Color.WHITE)
                    textSize = 13f
                    setTypeface(typeface, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#2563EB"))
                        cornerRadius = 14f * dp
                    }
                    setPadding((16 * dp).toInt(), (10 * dp).toInt(), (16 * dp).toInt(), (10 * dp).toInt())
                }
                footer.addView(btnPick)

                container.addView(footer)

                val dialog = AlertDialog.Builder(this, android.R.style.Theme_Translucent_NoTitleBar)
                    .setView(container)
                    .create()
                dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

                btnManual.setOnClickListener {
                    dialog.dismiss()
                    showManualPartitionDialog()
                }
                btnCancel.setOnClickListener { dialog.dismiss() }
                btnPick.setOnClickListener {
                    val chosen = items[chosenIndex]
                    selectedPartitionName = chosen.name
                    val r = FlashManager.getRiskInfo(chosen.name)
                    tvSelectedPartition = getString(R.string.ui_target_partition_nrisk_level, chosen.name, r.level)
                    imageReady = true
                    appendLog(getString(R.string.ui_target_partition_selected, chosen.name, r.level))
                    dialog.dismiss()
                }

                dialog.show()
            }
        }
    }

    private fun makeLegendChip(label: String, colorHex: String, dp: Float): TextView {
        return TextView(this).apply {
            text = "● $label"
            setTextColor(Color.parseColor(colorHex))
            textSize = 10.5f
            setPadding(0, 0, (10 * dp).toInt(), 0)
        }
    }

    private fun showManualPartitionDialog() {
        val dp = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#13151D"))
                cornerRadius = 24f * dp
                setStroke((1.2f * dp).toInt(), Color.parseColor("#2A2F3D"))
            }
            setPadding((18 * dp).toInt(), (18 * dp).toInt(), (18 * dp).toInt(), (14 * dp).toInt())
        }

        container.addView(TextView(this).apply {
            text = getString(R.string.ui_manual_partition_name)
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
        })

        val editText = EditText(this).apply {
            hint = getString(R.string.ui_e_g_boot_vendor_boot_lk)
            setText("boot")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#6B7280"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#181A22"))
                cornerRadius = 12f * dp
                setStroke((1f * dp).toInt(), Color.parseColor("#2A2F3D"))
            }
            setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
        }
        container.addView(editText, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = (12 * dp).toInt() })

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, (14 * dp).toInt(), 0, 0)
        }
        val btnCancel = TextView(this).apply {
            text = getString(R.string.ui_cancel)
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
        }
        val btnOk = TextView(this).apply {
            text = getString(R.string.ui_apply)
            setTextColor(Color.WHITE)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2563EB"))
                cornerRadius = 14f * dp
            }
            setPadding((16 * dp).toInt(), (10 * dp).toInt(), (16 * dp).toInt(), (10 * dp).toInt())
        }
        footer.addView(btnCancel)
        footer.addView(btnOk)
        container.addView(footer)

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_Translucent_NoTitleBar)
            .setView(container)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnCancel.setOnClickListener { dialog.dismiss() }
        btnOk.setOnClickListener {
            val name = editText.text.toString().trim()
            if (name.isNotEmpty()) {
                selectedPartitionName = name
                tvSelectedPartition = getString(R.string.ui_target_partition_manual, name)
                imageReady = true
                appendLog(getString(R.string.ui_manual_target_partition, name))
            }
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun showStyledRiskDialog(
        targetName: String,
        fileDesc: String,
        risk: RiskInfo,
        sizeWarning: String? = null,
        onConfirm: () -> Unit
    ) {
        val dp = resources.displayMetrics.density

        val levelColorHex = when {
            risk.hardbrickPercent >= 50 -> "#EF4444"
            risk.hardbrickPercent >= 15 -> "#F59E0B"
            else -> "#22C55E"
        }
        val levelColor = Color.parseColor(levelColorHex)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#13151D"))
                cornerRadius = 26f * dp
                setStroke((1.2f * dp).toInt(), Color.parseColor("#2A2F3D"))
            }
            setPadding((20 * dp).toInt(), (20 * dp).toInt(), (20 * dp).toInt(), (16 * dp).toInt())
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tvTitle = TextView(this).apply {
            text = getString(R.string.ui_flash_risk_warning)
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvBadge = TextView(this).apply {
            text = targetName
            setTextColor(Color.parseColor("#93C5FD"))
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = 10f * dp
            }
            setPadding((10 * dp).toInt(), (4 * dp).toInt(), (10 * dp).toInt(), (4 * dp).toInt())
        }
        headerRow.addView(tvTitle)
        headerRow.addView(tvBadge)
        container.addView(headerRow)

        val tvLevel = TextView(this).apply {
            text = getString(R.string.ui_level, risk.level)
            setTextColor(levelColor)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A1D26"))
                cornerRadius = 12f * dp
                setStroke((1f * dp).toInt(), levelColor)
            }
            setPadding((12 * dp).toInt(), (8 * dp).toInt(), (12 * dp).toInt(), (8 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * dp).toInt() }
        }
        container.addView(tvLevel)

        val tvFileInfo = TextView(this).apply {
            val extra = if (!sizeWarning.isNullOrEmpty()) "\n$sizeWarning" else ""
            text = getString(R.string.ui_target_partition) + " : $targetName\n$fileDesc$extra"
            setTextColor(if (!sizeWarning.isNullOrEmpty()) Color.parseColor("#FCA5A5") else Color.parseColor("#D1D5DB"))
            textSize = 12f
            setTypeface(Typeface.MONOSPACE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#181A22"))
                cornerRadius = 14f * dp
                setStroke((1f * dp).toInt(), Color.parseColor("#232836"))
            }
            setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * dp).toInt() }
        }
        container.addView(tvFileInfo)

        val barsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (14 * dp).toInt() }
        }

        barsContainer.addView(makeStyledRiskBar(getString(R.string.ui_bootloop_chance), risk.bootloopPercent, Color.parseColor("#F59E0B"), dp))
        barsContainer.addView(makeStyledRiskBar(getString(R.string.ui_hardbrick_chance), risk.hardbrickPercent, Color.parseColor("#EF4444"), dp))
        barsContainer.addView(makeStyledRiskBar(getString(R.string.ui_safe_chance), risk.safePercent, Color.parseColor("#22C55E"), dp))
        container.addView(barsContainer)

        val tvNote = TextView(this).apply {
            text = getString(R.string.ui_note) + ":\n${risk.note}"
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 12f
            setLineSpacing(2f * dp, 1f)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#181A22"))
                cornerRadius = 14f * dp
            }
            setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * dp).toInt() }
        }
        container.addView(tvNote)

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (16 * dp).toInt() }
        }

        val btnBack = TextView(this).apply {
            text = getString(R.string.back)
            setTextColor(Color.parseColor("#E5E7EB"))
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = 14f * dp
                setStroke((1f * dp).toInt(), Color.parseColor("#334155"))
            }
            setPadding((12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = (8 * dp).toInt()
            }
        }

        val btnConfirm = TextView(this).apply {
            text = getString(R.string.ui_i_m_sure_flash)
            setTextColor(Color.WHITE)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(levelColor)
                cornerRadius = 14f * dp
            }
            setPadding((12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f).apply {
                marginStart = (8 * dp).toInt()
            }
        }

        footer.addView(btnBack)
        footer.addView(btnConfirm)
        container.addView(footer)

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_Translucent_NoTitleBar)
            .setView(ScrollView(this).apply { addView(container) })
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnBack.setOnClickListener { dialog.dismiss() }
        btnConfirm.setOnClickListener {
            dialog.dismiss()
            onConfirm()
        }
        dialog.show()
    }

    private fun makeStyledRiskBar(label: String, percent: Int, color: Int, dp: Float): LinearLayout {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (10 * dp).toInt() }
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topRow.addView(TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#E5E7EB"))
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topRow.addView(TextView(this).apply {
            text = "$percent%"
            setTextColor(color)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
        })
        col.addView(topRow)

        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 100f
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#232836"))
                cornerRadius = 6f * dp
            }
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (10 * dp).toInt()
            ).apply { topMargin = (6 * dp).toInt() }
        }

        if (percent > 0) {
            track.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, percent.toFloat())
                background = GradientDrawable().apply {
                    setColor(color)
                    cornerRadius = 6f * dp
                }
            })
        }
        if (percent < 100) {
            track.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, (100 - percent).toFloat())
            })
        }

        col.addView(track)
        return col
    }

    private fun confirmRiskAndFlashImage() {
        val img = selectedImgFile
        if (img == null || !img.exists()) {
            Toast.makeText(this, getString(R.string.ui_select_img_file_first_via_xflash_button), Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedPartitionName.isEmpty()) {
            Toast.makeText(this, getString(R.string.ui_select_target_partition_first), Toast.LENGTH_SHORT).show()
            return
        }

        val prefs = getSharedPreferences("xflasher_prefs", MODE_PRIVATE)
        val checkSize = prefs.getBoolean("check_size", true)
        val risk = FlashManager.getRiskInfo(selectedPartitionName)

        if (checkSize) {
            thread {
                val partSize = FlashManager.getPartitionSize(selectedPartitionName)
                val imgSize = img.length()
                val sizeWarning = if (partSize > 0 && imgSize > partSize) {
                    getString(R.string.ui_warning_img_size_kb_is_larger_than, imgSize / 1024, partSize / 1024)
                } else if (partSize > 0) {
                    getString(R.string.ui_partition_kb_sufficient, partSize / 1024)
                } else null
                val fileDesc = "${getString(R.string.file_label)}: ${img.name} (${imgSize / 1024} KB)"
                runOnUiThread {
                    showStyledRiskDialog(selectedPartitionName, fileDesc, risk, sizeWarning) {
                        startTerminalFlash(false, img, selectedPartitionName)
                    }
                }
            }
        } else {
            val fileDesc = "${getString(R.string.file_label)}: ${img.name} (${img.length() / 1024} KB)"
            showStyledRiskDialog(selectedPartitionName, fileDesc, risk) {
                startTerminalFlash(false, img, selectedPartitionName)
            }
        }
    }

    private fun confirmRiskAndFlashAnyKernel() {
        val zip = selectedZipFile
        if (zip == null || !zip.exists()) {
            Toast.makeText(this, getString(R.string.ui_select_anykernel_zip_file_first_via_xflash), Toast.LENGTH_SHORT).show()
            return
        }
        val risk = FlashManager.getAnyKernelRisk()
        val fileDesc = "${getString(R.string.file_label)}: ${zip.name} (${zip.length() / 1024} KB)"
        showStyledRiskDialog("AnyKernel (.zip)", fileDesc, risk) {
            startTerminalFlash(true, zip, "auto")
        }
    }

    private fun showStyledRebootConfirmDialog() {
        val dp = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#13151D"))
                cornerRadius = 24f * dp
                setStroke((1.2f * dp).toInt(), Color.parseColor("#2A2F3D"))
            }
            setPadding((20 * dp).toInt(), (20 * dp).toInt(), (20 * dp).toInt(), (16 * dp).toInt())
        }

        container.addView(TextView(this).apply {
            text = getString(R.string.ui_reboot_device)
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
        })

        container.addView(TextView(this).apply {
            text = getString(R.string.ui_the_device_will_reboot_now_make_sure)
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 13f
            setPadding(0, (8 * dp).toInt(), 0, (16 * dp).toInt())
        })

        val footer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        val btnCancel = TextView(this).apply {
            text = getString(R.string.ui_cancel)
            setTextColor(Color.parseColor("#E5E7EB"))
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = 14f * dp
            }
            setPadding(0, (12 * dp).toInt(), 0, (12 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = (8 * dp).toInt()
            }
        }

        val btnReboot = TextView(this).apply {
            text = getString(R.string.ui_reboot_now)
            setTextColor(Color.WHITE)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#16A34A"))
                cornerRadius = 14f * dp
            }
            setPadding(0, (12 * dp).toInt(), 0, (12 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f).apply {
                marginStart = (8 * dp).toInt()
            }
        }

        footer.addView(btnCancel)
        footer.addView(btnReboot)
        container.addView(footer)

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_Translucent_NoTitleBar)
            .setView(container)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnCancel.setOnClickListener { dialog.dismiss() }
        btnReboot.setOnClickListener {
            dialog.dismiss()
            Toast.makeText(this, getString(R.string.ui_rebooting), Toast.LENGTH_SHORT).show()
            thread { ShellHelper.runAsRoot("svc power reboot || reboot") }
        }
        dialog.show()
    }

    private fun startTerminalFlash(isAnyKernel: Boolean, file: File, partition: String) {
        val prefs = getSharedPreferences("xflasher_prefs", MODE_PRIVATE)
        val keepScreenOn = prefs.getBoolean("keep_screen_on", true)
        val enableAnim = prefs.getBoolean("enable_anim", true)
        val autoBackup = prefs.getBoolean("auto_backup", false)
        val autoReboot = prefs.getBoolean("auto_reboot", false)
        val saveLogFile = prefs.getBoolean("save_log_file", true)
        val fontSp = prefs.getInt("terminal_font_size", 11)

        isBusyNow = true
        setBottomNavigationVisible(false)
        layoutTerminal.visibility = View.VISIBLE

        tvTerminalLog.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSp.toFloat())
        tvCuteAnim.setTextSize(TypedValue.COMPLEX_UNIT_SP, (fontSp + 1).toFloat())

        if (keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        tvTerminalTargetBadge.text = if (isAnyKernel) "AnyKernel .zip" else partition
        tvTerminalTargetBadge.setBackgroundColor(Color.parseColor("#12231A"))
        tvTerminalTargetBadge.setTextColor(Color.parseColor("#4ADE80"))

        cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#0F172A"))
        cardTerminalAnim.strokeColor = Color.parseColor("#1E3A8A")
        tvCuteMascot.setTextColor(Color.parseColor("#38BDF8"))
        pbTerminal.indeterminateTintList = ColorStateList.valueOf(Color.parseColor("#38BDF8"))
        pbTerminal.visibility = View.VISIBLE

        tvTerminalLog.text = ""
        btnTerminalDone.isEnabled = false
        btnTerminalDone.alpha = 0.7f
        btnTerminalDone.text = getString(R.string.ui_flashing_in_progress_please_wait)
        btnTerminalDone.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1E293B"))
        btnTerminalReboot.visibility = View.GONE
        btnTerminalReboot.isEnabled = false

        val isRunning = AtomicBoolean(true)
        val spinners = arrayOf("[|]", "[/]", "[-]", "[\\]")
        val statuses = arrayOf(
            getString(R.string.terminal_preparing),
            getString(R.string.ui_writing_data_to_partition_block),
            getString(R.string.ui_syncing_disk_sync),
            getString(R.string.ui_finalizing_process)
        )

        val animRunnable = object : Runnable {
            var idx = 0
            var dotState = true
            override fun run() {
                if (!isRunning.get()) return
                if (enableAnim) {
                    tvCuteMascot.text = "${spinners[idx % spinners.size]} " + getString(R.string.ui_xflash_running)
                    tvCuteAnim.text = statuses[idx % statuses.size]
                } else {
                    tvCuteMascot.setText(R.string.terminal_title)
                    tvCuteAnim.text = getString(R.string.ui_processing)
                }
                tvTerminalDot.alpha = if (dotState) 1.0f else 0.25f
                dotState = !dotState
                idx++
                mainHandler.postDelayed(this, 160)
            }
        }
        mainHandler.post(animRunnable)

        thread {
            val onLine: (String) -> Unit = { line ->
                runOnUiThread {
                    tvTerminalLog.append("$line\n")
                    terminalScroll.post { terminalScroll.fullScroll(View.FOCUS_DOWN) }
                }
            }

            runOnUiThread {
                tvTerminalLog.append(
                    if (isAnyKernel) "=== FLASH AnyKernel ZIP ===\n${getString(R.string.file_label)}: ${file.absolutePath}\n\n"
                    else "=== FLASH IMG -> $partition ===\n${getString(R.string.file_label)}: ${file.absolutePath}\n\n"
                )
            }

            val (exitCode, _) = if (isAnyKernel) {
                val workDir = "/data/local/tmp/xflasher_work"
                val cmd = """
                    export PATH=/data/adb/ksu/bin:/data/adb/magisk:${'$'}PATH
                    rm -rf "$workDir"
                    mkdir -p "$workDir"
                    cd "$workDir"
                    if [ ! -f "${file.absolutePath}" ]; then echo "ERROR: ZIP not found"; exit 1; fi
                    if command -v unzip >/dev/null 2>&1; then
                        unzip -o "${file.absolutePath}" -d "$workDir" > /dev/null 2>&1
                    elif [ -x /data/adb/magisk/busybox ]; then
                        /data/adb/magisk/busybox unzip -o "${file.absolutePath}" -d "$workDir" > /dev/null 2>&1
                    else
                        echo "ERROR: unzip/busybox not found"; exit 3
                    fi
                    if [ ! -f "$workDir/META-INF/com/google/android/update-binary" ]; then
                        echo "ERROR: Not a valid AnyKernel ZIP"; exit 4
                    fi
                    mkdir -p /tmp 2>/dev/null || true
                    sh "$workDir/META-INF/com/google/android/update-binary" 3 1 "${file.absolutePath}" 2>&1
                    RESULT=${'$'}?
                    sync
                    rm -rf "$workDir"
                    echo "Exit code: ${'$'}RESULT"
                    exit ${'$'}RESULT
                """.trimIndent()
                ShellHelper.runAsRootStreaming(cmd, onLine)
            } else {
                val (_, blockPath) = FlashManager.resolveTargetPartition(partition)
                val autoBackupCmd = if (autoBackup) {
                    val backupPath = "/storage/emulated/0/XFLasher_${partition}_auto_backup.img"
                    """
                    echo "Auto-backup: $blockPath -> $backupPath"
                    dd if="$blockPath" of="$backupPath" bs=4096 2>&1
                    """
                } else ""
                val cmd = """
                    export PATH=/data/adb/ksu/bin:/data/adb/magisk:${'$'}PATH
                    if [ ! -f "${file.absolutePath}" ]; then echo "ERROR: IMG file not found"; exit 1; fi
                    SIZE=${'$'}(stat -c%s "${file.absolutePath}" 2>/dev/null || wc -c < "${file.absolutePath}")
                    if [ "${'$'}SIZE" -le 0 ]; then echo "ERROR: IMG file is 0 bytes"; exit 1; fi
                    if [ ! -b "$blockPath" ]; then echo "ERROR: Partition not found: $blockPath"; exit 2; fi
                    $autoBackupCmd
                    echo "Target : $blockPath"
                    echo "Size   : ${'$'}SIZE bytes"
                    dd if="${file.absolutePath}" of="$blockPath" bs=4096 2>&1
                    RESULT=${'$'}?
                    sync
                    echo "Exit code: ${'$'}RESULT"
                    exit ${'$'}RESULT
                """.trimIndent()
                ShellHelper.runAsRootStreaming(cmd, onLine)
            }

            isRunning.set(false)
            isBusyNow = false

            runOnUiThread {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                tvTerminalDot.alpha = 1f
                pbTerminal.visibility = View.GONE
                vibrateOnDone()

                if (exitCode == 0) {
                    cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#06281E"))
                    cardTerminalAnim.strokeColor = Color.parseColor("#10B981")
                    tvCuteMascot.text = getString(R.string.ui_ok_flash_success)
                    tvCuteAnim.text = getString(R.string.ui_flash_completed_code_0_success)
                    tvCuteMascot.setTextColor(Color.parseColor("#34D399"))
                    tvTerminalTargetBadge.setBackgroundColor(Color.parseColor("#064E3B"))
                    tvTerminalTargetBadge.setTextColor(Color.parseColor("#6EE7B7"))

                    btnTerminalDone.text = getString(R.string.ui_back_to_xflasher)
                    btnTerminalDone.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1E293B"))
                    btnTerminalReboot.visibility = View.VISIBLE
                    btnTerminalReboot.isEnabled = true
                    btnTerminalReboot.text = getString(R.string.ui_reboot_device_now)
                    btnTerminalReboot.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#16A34A"))
                } else {
                    cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#2A1215"))
                    cardTerminalAnim.strokeColor = Color.parseColor("#EF4444")
                    tvCuteMascot.text = getString(R.string.ui_fail_flash_error)
                    tvCuteAnim.text = getString(R.string.ui_flash_failed_warning_code, exitCode)
                    tvCuteMascot.setTextColor(Color.parseColor("#F87171"))
                    tvTerminalTargetBadge.setBackgroundColor(Color.parseColor("#450A0A"))
                    tvTerminalTargetBadge.setTextColor(Color.parseColor("#FCA5A5"))

                    btnTerminalDone.text = getString(R.string.ui_back_to_xflasher_code, exitCode)
                    btnTerminalDone.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1E293B"))
                    btnTerminalReboot.visibility = View.VISIBLE
                    btnTerminalReboot.isEnabled = true
                    btnTerminalReboot.text = getString(R.string.reboot_device)
                    btnTerminalReboot.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#D97706"))
                }

                if (saveLogFile) saveTerminalLogToFile(partition, exitCode)
                tvLog += "\n=== " + getString(R.string.ui_flash_finished) + " (exit=$exitCode) ===\n"
                btnTerminalDone.isEnabled = true
                btnTerminalDone.alpha = 1f

                if (exitCode == 0 && autoReboot) {
                    Toast.makeText(this@MainActivity, getString(R.string.ui_auto_reboot_in_1_5_seconds), Toast.LENGTH_SHORT).show()
                    mainHandler.postDelayed({
                        if (!isFinishing) {
                            thread { ShellHelper.runAsRoot("svc power reboot || reboot") }
                        }
                    }, 1500)
                }
            }
        }
    }

    private fun saveTerminalLogToFile(partition: String, exitCode: Int) {
        thread {
            try {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val safePart = partition.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val fileName = "flash_${safePart}_${stamp}.log"
                val tmpFile = File(cacheDir, fileName)
                tmpFile.writeText(tvTerminalLog.text.toString())

                val destDir = "/storage/emulated/0/XFLasher_logs"
                ShellHelper.runAsRoot(
                    "mkdir -p \"$destDir\" && cp \"${tmpFile.absolutePath}\" \"$destDir/$fileName\" && chmod 644 \"$destDir/$fileName\""
                )
                runOnUiThread {
                    tvTerminalLog.append("\n[" + getString(R.string.ui_log_saved) + ": $destDir/$fileName]\n")
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun copyUriToCache(uri: Uri, fileName: String): File? {
        return try {
            val dir = File(cacheDir, "xflash_tmp")
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, fileName)
            contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            thread { ShellHelper.runAsRoot("chmod 644 ${outFile.absolutePath}") }
            outFile
        } catch (e: Exception) {
            appendLog(getString(R.string.ui_failed_to_copy_file) + "${e.message}")
            null
        }
    }

    private fun appendLog(msg: String) {
        tvLog += "$msg\n"
    }
}
