package com.xflasher.app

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
import androidx.compose.animation.AnimatedVisibility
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
    private lateinit var scrollView: ScrollView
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
    private lateinit var tvLangSwitch: TextView

    private lateinit var layoutHome: LinearLayout
    private lateinit var layoutFlash: LinearLayout
    private lateinit var layoutBackup: LinearLayout
    private lateinit var layoutAbout: LinearLayout

    private lateinit var flashHub: LinearLayout
    private lateinit var flashPartitionMenu: LinearLayout
    private lateinit var flashAnyKernelMenu: LinearLayout



    private lateinit var tvHeroDevice: TextView
    private lateinit var tvRootStatus: TextView
    private lateinit var tvSlotStatus: TextView
    private lateinit var tvAndroidApi: TextView
    private lateinit var tvDeviceModel: TextView
    private lateinit var tvSystemVersion: TextView
    private lateinit var tvArch: TextView
    private lateinit var tvKernel: TextView
    private lateinit var tvPartDir: TextView

    private lateinit var tvImgPath: TextView
    private lateinit var tvZipPath: TextView
    private lateinit var tvSelectedPartition: TextView
    private lateinit var tvLog: TextView

    private lateinit var tvRecoveryInfo: TextView
    private lateinit var tvRecoveryPath: TextView
    private lateinit var backupPartitionContainer: LinearLayout
    private lateinit var backupListContainer: LinearLayout

    private lateinit var btnFlashImg: Button
    private lateinit var btnFlashZip: Button

    private var selectedImgFile: File? = null
    private var selectedZipFile: File? = null
    private var selectedPartitionName: String = ""
    private var currentTab by mutableIntStateOf(0)
    private var isBusyNow: Boolean = false
    private var composeNavVisible by mutableStateOf(true)
    private val wallpaper by lazy { Wallpaper(this) }
    private val glassKey = "liquid_glass"
    private var glassEnabled by mutableStateOf(true)

    private var currentRecoveryInfo: RecoveryInfo? = null
    private val backupPartitionChecks = mutableMapOf<String, CheckBox>()

    private val mainHandler = Handler(Looper.getMainLooper())

    private val pickImgLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val file = copyUriToCache(uri, "input_image.img")
            if (file != null) {
                selectedImgFile = file
                tvImgPath.text = "File : ${file.name}\n${Lang.t("Size", "Ukuran")} : ${file.length() / 1024} KB\nCache: ${file.absolutePath}"
                appendLog(Lang.t("IMG file selected", "File IMG dipilih") + ": ${file.absolutePath}")
                showStyledPartitionPickerDialog(file)
            }
        }
    }

    private val pickZipLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val file = copyUriToCache(uri, "anykernel.zip")
            if (file != null) {
                selectedZipFile = file
                tvZipPath.text = "File : ${file.name}\n${Lang.t("Size", "Ukuran")} : ${file.length() / 1024} KB\nCache: ${file.absolutePath}"
                btnFlashZip.isEnabled = true
                btnFlashZip.alpha = 1f
                appendLog(Lang.t("AnyKernel ZIP file selected", "File AnyKernel ZIP dipilih") + ": ${file.absolutePath}")
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("current_tab", currentTab)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Crash handler para ver o erro no logcat
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            android.util.Log.e("XFLasherCrash", "Crash onCreate", throwable)
        }

        Lang.init(this)
        glassEnabled = getSharedPreferences("xflasher_prefs", MODE_PRIVATE).getBoolean(glassKey, true)
        supportActionBar?.hide()
        // Status bar is now transparent via theme, no need to set color here

        legacyLayout = layoutInflater.inflate(R.layout.activity_main_unslop, null, false)
        val composeRoot = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val navBackdrop = if (glassEnabled && composeNavVisible && Build.VERSION.SDK_INT >= 31) {
                    rememberLayerBackdrop()
                } else null
                LaunchedEffect(wallpaper.version) { wallpaper.load() }
                SideEffect {
                    legacyLayout.setBackgroundColor(
                        if (wallpaper.image != null) Color.TRANSPARENT else getColor(R.color.unslop_bg)
                    )
                }
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().then(
                        if (navBackdrop != null) Modifier.layerBackdrop(navBackdrop) else Modifier
                    )) {
                        WallpaperLayer(wallpaper, Modifier.fillMaxSize())
                        AndroidView(
                            factory = { legacyLayout },
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (currentTab == 4 && composeNavVisible) {
                            SettingsScreen(
                                glass = glassEnabled && Build.VERSION.SDK_INT >= 31,
                                onGlassChange = { glassEnabled = it },
                                wallpaper = wallpaper,
                                onLanguage = ::showLanguagePickerDialog,
                                onClearCache = ::clearTempCache,
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = composeNavVisible,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .then(if (glassEnabled) Modifier.navigationBarsPadding() else Modifier),
                    ) {
                        GlassBottomNavigation(
                            selectedIndex = currentTab,
                            backdrop = navBackdrop,
                            material = !glassEnabled,
                            onSelected = ::switchTab,
                        )
                    }
                }
            }
        }
        setContentView(composeRoot)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val decorView = window.decorView
            decorView.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            )
        }

        scrollView = legacyView(R.id.scrollView)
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
        tvLangSwitch = legacyView(R.id.tvLangSwitch)

        layoutHome = legacyView(R.id.layoutHome)
        layoutFlash = legacyView(R.id.layoutFlash)
        layoutBackup = legacyView(R.id.layoutBackup)
        layoutAbout = legacyView(R.id.layoutAbout)

        flashHub = legacyView(R.id.flashHub)
        flashPartitionMenu = legacyView(R.id.flashPartitionMenu)
        flashAnyKernelMenu = legacyView(R.id.flashAnyKernelMenu)


        tvHeroDevice = legacyView(R.id.tvHeroDevice)
        tvRootStatus = legacyView(R.id.tvRootStatus)
        tvSlotStatus = legacyView(R.id.tvSlotStatus)
        tvAndroidApi = legacyView(R.id.tvAndroidApi)
        tvDeviceModel = legacyView(R.id.tvDeviceModel)
        tvSystemVersion = legacyView(R.id.tvSystemVersion)
        tvArch = legacyView(R.id.tvArch)
        tvKernel = legacyView(R.id.tvKernel)
        tvPartDir = legacyView(R.id.tvPartDir)

        tvImgPath = legacyView(R.id.tvImgPath)
        tvZipPath = legacyView(R.id.tvZipPath)
        tvSelectedPartition = legacyView(R.id.tvSelectedPartition)
        tvLog = legacyView(R.id.tvLog)

        tvRecoveryInfo = legacyView(R.id.tvRecoveryInfo)
        tvRecoveryPath = legacyView(R.id.tvRecoveryPath)
        backupPartitionContainer = legacyView(R.id.backupPartitionContainer)
        backupListContainer = legacyView(R.id.backupListContainer)

        btnFlashImg = legacyView(R.id.btnFlashImg)
        btnFlashZip = legacyView(R.id.btnFlashZip)

        // Semua lateinit sudah diinisialisasi di atas, baru terapkan terjemahan
        applyStaticXmlTranslations()

        btnFlashImg.alpha = 0.5f
        btnFlashZip.alpha = 0.5f

        tvLangSwitch.text = if (Lang.isIndo()) "ID" else "EN"
        legacyView<View>(R.id.cardLangSwitch).setOnClickListener {
            showLanguagePickerDialog()
        }

        setupBackupPartitionCheckboxes()
        setupBackNavigation()



        legacyView<Button>(R.id.btnGoPartitionMode).setOnClickListener { showFlashSubMenu(1) }
        legacyView<Button>(R.id.btnGoAnyKernelMode).setOnClickListener { showFlashSubMenu(2) }
        legacyView<Button>(R.id.btnBackFromPartition).setOnClickListener { showFlashSubMenu(0) }
        legacyView<Button>(R.id.btnBackFromAnyKernel).setOnClickListener { showFlashSubMenu(0) }

        legacyView<Button>(R.id.btnPickImg).setOnClickListener { pickImgLauncher.launch("*/*") }
        legacyView<Button>(R.id.btnPickZip).setOnClickListener { pickZipLauncher.launch("*/*") }

        btnFlashImg.setOnClickListener { confirmRiskAndFlashImage() }
        btnFlashZip.setOnClickListener { confirmRiskAndFlashAnyKernel() }

        legacyView<Button>(R.id.btnCheckRoot).setOnClickListener { checkDeviceAndRoot() }
        legacyView<Button>(R.id.btnClearLog).setOnClickListener { tvLog.text = Lang.t("Ready...\n", "Siap...\n") }

        legacyView<Button>(R.id.btnRefreshRecovery).setOnClickListener { refreshRecoveryAndBackups() }
        legacyView<Button>(R.id.btnCreateRecoveryBackup).setOnClickListener { confirmCreateRecoveryBackup() }

        btnCopyTerminal.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("XFLasher Log", tvTerminalLog.text.toString()))
            Toast.makeText(this, Lang.t("Terminal log copied!", "Log terminal disalin!"), Toast.LENGTH_SHORT).show()
        }

        btnTerminalDone.setOnClickListener {
            if (!isBusyNow) closeTerminalToCurrentTab()
        }

        btnTerminalReboot.setOnClickListener {
            showStyledRebootConfirmDialog()
        }

        legacyView<View>(R.id.rowDevAuthor).setOnClickListener {
            openUrl("https://t.me/sennamyb")
        }
        legacyView<View>(R.id.rowTelegram).setOnClickListener {
            openUrl("https://t.me/sennamyb")
        }
        legacyView<View>(R.id.rowGithub).setOnClickListener {
            openUrl("https://github.com/sennamyb")
        }
        legacyView<View>(R.id.rowUpdates).setOnClickListener {
            switchTab(4)
        }
        legacyView<View>(R.id.rowRefreshInfo).setOnClickListener {
            checkDeviceAndRoot()
            Toast.makeText(this, Lang.t("Diagnostics updated!", "Diagnostik diperbarui!"), Toast.LENGTH_SHORT).show()
        }
        legacyView<View>(R.id.rowModuleSettings).setOnClickListener {
            switchTab(1)
        }
        legacyView<Button>(R.id.btnExportDiagnostics).setOnClickListener {
            exportDiagnosticsToClipboard()
        }

        fillBasicDeviceInfo()
        switchTab(0)
        checkDeviceAndRoot()
        refreshRecoveryAndBackups()

        savedInstanceState?.getInt("current_tab")?.takeIf { it != 0 }?.let(::switchTab)
    }

    private fun applyStaticXmlTranslations() {
        legacyView<TextView>(R.id.tvTitleHome).text = Lang.t("Home", "Beranda")
        legacyView<TextView>(R.id.tvTitleFlash).text = Lang.t("Flash Center", "Pusat Flash")
        legacyView<TextView>(R.id.tvTitleBackup).text = Lang.t("Backup Center", "Pusat Backup")
        legacyView<TextView>(R.id.tvTitleAbout).text = Lang.t("About XFLasher", "Tentang XFLasher")



        legacyView<TextView>(R.id.tvLblRootStatus).text = Lang.t("Root status", "Status Root")
        legacyView<TextView>(R.id.tvLblSlotStatus).text = Lang.t("Slot / Bootloader", "Slot / Bootloader")
        legacyView<TextView>(R.id.tvLblAndroidApi).text = Lang.t("Android / API", "Android / API")
        legacyView<TextView>(R.id.tvLblDeviceModel).text = Lang.t("Device model", "Model perangkat")
        legacyView<TextView>(R.id.tvLblSystemVersion).text = Lang.t("System version", "Versi sistem")
        legacyView<TextView>(R.id.tvLblArch).text = Lang.t("System architecture", "Arsitektur sistem")
        legacyView<TextView>(R.id.tvLblKernel).text = Lang.t("Kernel version", "Versi kernel")
        legacyView<TextView>(R.id.tvLblPartDir).text = Lang.t("Partition directory", "Direktori partisi")
        legacyView<TextView>(R.id.tvRootStatus).text = Lang.t("Checking...", "Memeriksa...")
        legacyView<TextView>(R.id.tvSlotStatus).text = Lang.t("Checking...", "Memeriksa...")
        legacyView<Button>(R.id.btnCheckRoot).text = Lang.t("Refresh Device Status", "Segarkan Status Perangkat")

        legacyView<TextView>(R.id.tvFlashHubSub).text = Lang.t(
            "Choose the type of file you want to flash:",
            "Pilih jenis file yang ingin kamu flash:"
        )
        legacyView<TextView>(R.id.tvCardPartTitle).text = Lang.t("Flash Partition (.img)", "Flash Partisi (.img)")
        legacyView<TextView>(R.id.tvCardPartDesc).text = Lang.t(
            "Flash raw image files to boot, init_boot, vendor_boot, recovery, vbmeta, dtbo, modem, or bootloader partitions (lk / abl / xbl).",
            "Flash file image mentah ke boot, init_boot, vendor_boot, recovery, vbmeta, dtbo, modem, atau bootloader (lk / abl / xbl)."
        )
        legacyView<Button>(R.id.btnGoPartitionMode).text = Lang.t("Open Partition Flash Menu", "Buka Menu Flash Partisi")
        legacyView<TextView>(R.id.tvCardAkTitle).text = Lang.t("Flash AnyKernel (.zip)", "Flash AnyKernel (.zip)")
        legacyView<TextView>(R.id.tvCardAkDesc).text = Lang.t(
            "Flash AnyKernel3 packages (.zip) automatically via update-binary script.",
            "Flash paket AnyKernel3 (.zip) otomatis melalui script update-binary."
        )
        legacyView<Button>(R.id.btnGoAnyKernelMode).text = Lang.t("Open AnyKernel Flash Menu", "Buka Menu Flash AnyKernel")

        legacyView<Button>(R.id.btnBackFromPartition).text = Lang.t("Back", "Kembali")
        legacyView<TextView>(R.id.tvModePartTitle).text = Lang.t("Mode: Flash Partition (.img)", "Mode: Flash Partisi (.img)")
        legacyView<TextView>(R.id.tvImgPath).text = Lang.t("No .img file selected yet", "Belum ada file .img dipilih")
        legacyView<TextView>(R.id.tvSelectedPartition).text = Lang.t("Target partition: (not selected)", "Partisi target: (belum dipilih)")
        legacyView<Button>(R.id.btnPickImg).text = Lang.t("XFLash - Select .img File", "XFLash - Pilih File .img")
        legacyView<Button>(R.id.btnFlashImg).text = Lang.t("Start Flash (.img)", "Mulai Flash (.img)")

        legacyView<Button>(R.id.btnBackFromAnyKernel).text = Lang.t("Back", "Kembali")
        legacyView<TextView>(R.id.tvModeAkTitle).text = Lang.t("Mode: Flash AnyKernel (.zip)", "Mode: Flash AnyKernel (.zip)")
        legacyView<TextView>(R.id.tvZipPath).text = Lang.t("No .zip file selected yet", "Belum ada file .zip dipilih")
        legacyView<TextView>(R.id.tvTargetAutoAk).text = Lang.t("Target partition: Automatic by AnyKernel3", "Partisi target: Otomatis oleh AnyKernel3")
        legacyView<Button>(R.id.btnPickZip).text = Lang.t("XFLash - Select .zip File", "XFLash - Pilih File .zip")
        legacyView<Button>(R.id.btnFlashZip).text = Lang.t("Start Flash (AnyKernel)", "Mulai Flash (AnyKernel)")

        legacyView<TextView>(R.id.tvLblDetectedRecovery).text = Lang.t("Detected Custom Recovery", "Custom Recovery Terdeteksi")
        legacyView<TextView>(R.id.tvRecoveryInfo).text = Lang.t("Detecting recovery...", "Mendeteksi recovery...")
        legacyView<TextView>(R.id.tvRecoveryPath).text = Lang.t("Path: -", "Lokasi: -")
        legacyView<Button>(R.id.btnRefreshRecovery).text = Lang.t("Re-detect Recovery & Refresh Backups", "Deteksi Ulang Recovery & Segarkan Backup")
        legacyView<TextView>(R.id.tvLblCreateBackup).text = Lang.t("Create Recovery-Compatible Backup", "Buat Backup Kompatibel Recovery")
        legacyView<TextView>(R.id.tvCreateBackupDesc).text = Lang.t(
            "Saved in native .emmc.win format with SHA256 checksum so TWRP / OrangeFox / PBRP can detect it directly.",
            "Disimpan dalam format .emmc.win asli dengan checksum SHA256 agar TWRP / OrangeFox / PBRP langsung mendeteksinya."
        )
        legacyView<Button>(R.id.btnCreateRecoveryBackup).text = Lang.t("Create Backup Now", "Buat Backup Sekarang")
        legacyView<TextView>(R.id.tvLblExistingBackups).text = Lang.t("Existing Recovery Backups", "Daftar Backup Recovery")

        legacyView<TextView>(R.id.tvAboutDesc).text = Lang.t(
            "A tool for flashing raw .img partitions, AnyKernel3 .zip packages, and creating custom recovery backups via root.",
            "Alat untuk flash partisi .img mentah, paket AnyKernel3 .zip, dan membuat backup custom recovery via root."
        )
        legacyView<TextView>(R.id.tvRowRefreshTitle).text = Lang.t("Refresh Diagnostics", "Segarkan Diagnostik")
        legacyView<TextView>(R.id.tvRowRefreshSub).text = Lang.t(
            "Update root status, slot, and partition list",
            "Perbarui status root, slot, dan daftar partisi"
        )
        legacyView<TextView>(R.id.tvRowFlashTitle).text = Lang.t("Flash Center", "Pusat Flash")
        legacyView<TextView>(R.id.tvRowFlashSub).text = Lang.t("Open main flash menu", "Buka menu utama flash")
        legacyView<TextView>(R.id.tvRowSettingsTitle).text = Lang.t("Settings", "Pengaturan")
        legacyView<TextView>(R.id.tvRowSettingsSub).text = Lang.t(
            "Flash preferences, auto-reboot, font size & logs",
            "Preferensi flash, auto-reboot, ukuran font & log"
        )
        legacyView<TextView>(R.id.tvSectionDev).text = Lang.t("Developer", "Pengembang")
        legacyView<TextView>(R.id.tvDevRole).text = Lang.t("Author & Maintainer", "Penulis & Pemelihara")
        legacyView<TextView>(R.id.tvSectionContact).text = Lang.t("Contact & Links", "Kontak & Tautan")
        legacyView<Button>(R.id.btnExportDiagnostics).text = Lang.t("Export diagnostics", "Ekspor diagnostik")
        legacyView<TextView>(R.id.tvLblLogOutput).text = Lang.t("Log Output", "Keluaran Log")
        legacyView<Button>(R.id.btnClearLog).text = Lang.t("Clear Log", "Hapus Log")
        legacyView<TextView>(R.id.tvLog).text = Lang.t("Ready...\n", "Siap...\n")

        btnCopyTerminal.text = Lang.t("Copy Log", "Salin Log")
        btnTerminalDone.text = Lang.t("Operation in progress, please wait...", "Sedang memproses, mohon tunggu...")
        btnTerminalReboot.text = Lang.t("Reboot Device", "Reboot Perangkat")
        tvCuteAnim.text = Lang.t("Preparing XFLash process...", "Menyiapkan proses XFLash...")
        tvTerminalLog.text = Lang.t("Waiting for command...\n", "Menunggu perintah...\n")
    }

    private fun showLanguagePickerDialog() {
        val dp = resources.displayMetrics.density
        val current = Lang.getLanguage()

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
            text = Lang.t("Select Language", "Pilih Bahasa")
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
        })

        container.addView(TextView(this).apply {
            text = Lang.t("Choose display language for XFLasher", "Pilih bahasa tampilan untuk XFLasher")
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 12f
            setPadding(0, (4 * dp).toInt(), 0, (12 * dp).toInt())
        })

        fun makeOptionRow(label: String, code: String): LinearLayout {
            val selected = current == code
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (selected) "#1B2436" else "#181A22"))
                    cornerRadius = 14f * dp
                    setStroke(
                        ((if (selected) 2f else 1f) * dp).toInt(),
                        if (selected) Color.parseColor("#3B82F6") else Color.parseColor("#232836")
                    )
                }
                setPadding((14 * dp).toInt(), (12 * dp).toInt(), (14 * dp).toInt(), (12 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * dp).toInt() }
            }
            row.addView(TextView(this).apply {
                text = label
                setTextColor(Color.WHITE)
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(TextView(this).apply {
                text = if (selected) Lang.t("Active", "Aktif") else ""
                setTextColor(Color.parseColor("#4ADE80"))
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
            })
            return row
        }

        val rowEn = makeOptionRow("English", "en")
        val rowId = makeOptionRow("Bahasa Indonesia", "id")
        container.addView(rowEn)
        container.addView(rowId)

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, (8 * dp).toInt(), 0, 0)
        }
        val btnClose = TextView(this).apply {
            text = Lang.t("Cancel", "Batal")
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setPadding((14 * dp).toInt(), (10 * dp).toInt(), (14 * dp).toInt(), (10 * dp).toInt())
        }
        footer.addView(btnClose)
        container.addView(footer)

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_Translucent_NoTitleBar)
            .setView(container)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        rowEn.setOnClickListener {
            Lang.setLanguage("en")
            dialog.dismiss()
            recreate()
        }
        rowId.setOnClickListener {
            Lang.setLanguage("id")
            dialog.dismiss()
            recreate()
        }
        btnClose.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun setupBackupPartitionCheckboxes() {
        val dp = resources.displayMetrics.density
        backupPartitionContainer.removeAllViews()
        backupPartitionChecks.clear()

        for (part in FlashManager.backupPartitions) {
            val cb = CheckBox(this).apply {
                text = part
                setTextColor(Color.WHITE)
                textSize = 13f
                isChecked = part == "boot" || part == "init_boot" || part == "vendor_boot" || part == "dtbo"
                buttonTintList = ColorStateList.valueOf(Color.parseColor("#3B82F6"))
                setPadding((8 * dp).toInt(), (6 * dp).toInt(), (8 * dp).toInt(), (6 * dp).toInt())
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#181A22"))
                    cornerRadius = 12f * dp
                    setStroke((1f * dp).toInt(), Color.parseColor("#232836"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (6 * dp).toInt() }
            }
            backupPartitionChecks[part] = cb
            backupPartitionContainer.addView(cb)
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (layoutTerminal.visibility == View.VISIBLE) {
                    if (isBusyNow) {
                        Toast.makeText(this@MainActivity, Lang.t("Operation in progress! Please wait until finished.", "Operasi sedang berjalan! Mohon tunggu selesai."), Toast.LENGTH_SHORT).show()
                    } else {
                        closeTerminalToCurrentTab()
                    }
                    return
                }

                if (currentTab == 1 && (flashPartitionMenu.visibility == View.VISIBLE || flashAnyKernelMenu.visibility == View.VISIBLE)) {
                    showFlashSubMenu(0)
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
        scrollView.visibility = View.VISIBLE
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
            Toast.makeText(this, Lang.t("Cannot open URL: ", "Tidak dapat membuka tautan: ") + url, Toast.LENGTH_SHORT).show()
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
            appendLine("Root    : ${tvRootStatus.text}")
            appendLine("Slot    : ${tvSlotStatus.text}")
            appendLine("PartDir : ${tvPartDir.text}")
            appendLine("Recovery: ${rec?.name ?: "Unknown"} (${rec?.detectedBy ?: "-"})")
            appendLine("RecPath : ${rec?.baseDir ?: "-"}/${if (rec?.isCustomRecovery == true) rec.serial + "/" else ""}")
            appendLine()
            appendLine("=== Log Output ===")
            appendLine(tvLog.text.toString())
        }
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("XFLasher Diagnostics", diag))
        Toast.makeText(this, Lang.t("Diagnostics copied to clipboard!", "Diagnostik disalin ke clipboard!"), Toast.LENGTH_SHORT).show()
    }

    private fun clearTempCache() {
        val dir = File(cacheDir, "xflash_tmp")
        val count = dir.listFiles()?.size ?: 0
        val freed = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
        dir.deleteRecursively()
        selectedImgFile = null
        selectedZipFile = null
        selectedPartitionName = ""
        tvImgPath.text = Lang.t("No .img file selected yet", "Belum ada file .img dipilih")
        tvZipPath.text = Lang.t("No .zip file selected yet", "Belum ada file .zip dipilih")
        tvSelectedPartition.text = Lang.t("Target partition: (not selected)", "Partisi target: (belum dipilih)")
        btnFlashImg.isEnabled = false
        btnFlashZip.isEnabled = false
        btnFlashImg.alpha = 0.5f
        btnFlashZip.alpha = 0.5f
        Toast.makeText(
            this,
            Lang.t("Cache cleared: $count files (${freed / 1024} KB)", "Cache dibersihkan: $count file (${freed / 1024} KB)"),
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
        tvHeroDevice.text = Build.MODEL
        tvDeviceModel.text = model
        tvAndroidApi.text = "Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}"
        tvSystemVersion.text = Build.DISPLAY ?: "-"
        val abi = if (Build.SUPPORTED_ABIS.isNotEmpty()) Build.SUPPORTED_ABIS[0] else "-"
        tvArch.text = abi
        tvKernel.text = System.getProperty("os.version") ?: "-"
    }

    private fun switchTab(index: Int) {
        currentTab = index
        layoutHome.visibility = if (index == 0) View.VISIBLE else View.GONE
        layoutFlash.visibility = if (index == 1) View.VISIBLE else View.GONE
        layoutBackup.visibility = if (index == 2) View.VISIBLE else View.GONE
        layoutAbout.visibility = if (index == 3) View.VISIBLE else View.GONE
        // Settings (4) is Compose: hide the legacy scroll content underneath it.
        scrollView.visibility = if (index == 4) View.INVISIBLE else View.VISIBLE


        if (index == 1) showFlashSubMenu(0)
        if (index == 2) refreshRecoveryAndBackups()
    }

    private fun showFlashSubMenu(menuIndex: Int) {
        flashHub.visibility = if (menuIndex == 0) View.VISIBLE else View.GONE
        flashPartitionMenu.visibility = if (menuIndex == 1) View.VISIBLE else View.GONE
        flashAnyKernelMenu.visibility = if (menuIndex == 2) View.VISIBLE else View.GONE
    }

    private fun setBottomNavigationVisible(visible: Boolean) {
        composeNavVisible = visible
    }

    private fun <T : View> legacyView(id: Int): T = legacyLayout.findViewById(id)

    private fun refreshRecoveryAndBackups() {
        tvRecoveryInfo.text = Lang.t("Detecting custom recovery...", "Mendeteksi custom recovery...")
        tvRecoveryPath.text = Lang.t("Path: scanning...", "Lokasi: memindai...")
        thread {
            val info = BackupManager.detectRecovery()
            val backups = BackupManager.listBackups(info)
            runOnUiThread {
                currentRecoveryInfo = info
                val modeLabel = if (info.isCustomRecovery) {
                    Lang.t("Custom Recovery", "Custom Recovery")
                } else {
                    Lang.t("No Custom Recovery (Standard)", "Tidak Ada Custom Recovery (Standar)")
                }
                tvRecoveryInfo.text = "${Lang.t("Mode", "Mode")}     : ${info.name}\n${Lang.t("Status", "Status")}   : $modeLabel\n${Lang.t("Detected", "Terdeteksi")} : ${info.detectedBy}"
                tvRecoveryPath.text = if (info.isCustomRecovery) {
                    "${Lang.t("Path", "Lokasi")}     : ${info.baseDir}/${info.serial}/"
                } else {
                    "${Lang.t("Path", "Lokasi")}     : ${info.baseDir}/"
                }
                renderBackupList(backups)
            }
        }
    }

    private fun renderBackupList(backups: List<BackupEntry>) {
        val dp = resources.displayMetrics.density
        backupListContainer.removeAllViews()

        if (backups.isEmpty()) {
            backupListContainer.addView(TextView(this).apply {
                text = Lang.t("No backups found yet.", "Belum ada backup ditemukan.")
                setTextColor(Color.parseColor("#9CA3AF"))
                textSize = 12f
                setPadding(0, (6 * dp).toInt(), 0, (6 * dp).toInt())
            })
            return
        }

        for (b in backups) {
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
            }

            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt())
            }

            col.addView(TextView(this).apply {
                text = b.folderName
                setTextColor(Color.WHITE)
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
            })

            col.addView(TextView(this).apply {
                val partsText = b.partitions.joinToString(", ").ifEmpty { Lang.t("none", "tidak ada") }
                text = "${Lang.t("Type", "Tipe")}: ${b.recoveryType} | ${Lang.t("Partitions", "Partisi")}: $partsText"
                setTextColor(Color.parseColor("#93C5FD"))
                textSize = 11.5f
                setPadding(0, (4 * dp).toInt(), 0, (2 * dp).toInt())
            })

            col.addView(TextView(this).apply {
                text = b.fullPath
                setTextColor(Color.parseColor("#8E8E93"))
                textSize = 10.5f
                typeface = Typeface.MONOSPACE
            })

            val btnRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, (10 * dp).toInt(), 0, 0)
            }

            val btnRestore = TextView(this).apply {
                text = Lang.t("Restore", "Pulihkan")
                setTextColor(Color.WHITE)
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#16A34A"))
                    cornerRadius = 10f * dp
                }
                setPadding(0, (8 * dp).toInt(), 0, (8 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = (6 * dp).toInt()
                }
                setOnClickListener { confirmRestoreBackup(b) }
            }

            val btnDelete = TextView(this).apply {
                text = Lang.t("Delete", "Hapus")
                setTextColor(Color.parseColor("#FCA5A5"))
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3B1D1D"))
                    cornerRadius = 10f * dp
                    setStroke((1f * dp).toInt(), Color.parseColor("#7F1D1D"))
                }
                setPadding(0, (8 * dp).toInt(), 0, (8 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (6 * dp).toInt()
                }
                setOnClickListener { confirmDeleteBackup(b) }
            }

            btnRow.addView(btnRestore)
            btnRow.addView(btnDelete)
            col.addView(btnRow)
            card.addView(col)
            backupListContainer.addView(card)
        }
    }

    private fun confirmCreateRecoveryBackup() {
        val info = currentRecoveryInfo
        if (info == null) {
            Toast.makeText(this, Lang.t("Recovery info not ready yet. Refresh first.", "Info recovery belum siap. Segarkan dulu."), Toast.LENGTH_SHORT).show()
            return
        }
        val selected = FlashManager.backupPartitions.filter { backupPartitionChecks[it]?.isChecked == true }
        if (selected.isEmpty()) {
            Toast.makeText(this, Lang.t("Select at least one partition to backup.", "Pilih setidaknya satu partisi untuk di-backup."), Toast.LENGTH_SHORT).show()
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
            text = Lang.t("Create Backup", "Buat Backup")
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvBadge = TextView(this).apply {
            text = if (isCustom) info.name else Lang.t("Standard", "Standar")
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
                Lang.t("Mode: ${info.name} Recovery Backup", "Mode: Backup Recovery ${info.name}")
            } else {
                Lang.t("Mode: Standard Backup (No Custom Recovery)", "Mode: Backup Standar (Tanpa Custom Recovery)")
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
            text = "${Lang.t("Target", "Target")} : $targetPath\n${Lang.t("Parts", "Partisi")}  : ${selected.joinToString(", ")}\n${Lang.t("Format", "Format")} : $formatDesc"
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
                Lang.t(
                    "Note:\nBackup will be saved in recovery format so it is directly detected in the ${info.name} Restore menu.",
                    "Catatan:\nBackup akan disimpan dalam format recovery sehingga langsung terdeteksi di menu Restore ${info.name}."
                )
            } else {
                Lang.t(
                    "Note:\nNo custom recovery detected. Backup will be saved as raw .img files in /sdcard/XFLasher_Backups/. Moving the backup to external storage (SD Card / OTG / PC) is recommended so it can still be restored if the device bootloops or hardbricks.",
                    "Catatan:\nCustom recovery tidak terdeteksi. Backup akan disimpan sebagai file .img biasa di /sdcard/XFLasher_Backups/. Disarankan memindahkan hasil backup ke penyimpanan eksternal (SD Card / OTG / PC) agar tetap bisa di-restore jika HP bootloop atau hardbrick."
                )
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
            text = Lang.t("Cancel", "Batal")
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
            text = Lang.t("Start Backup", "Mulai Backup")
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
            text = Lang.t("Move Backup to External Storage", "Pindahkan Backup ke Penyimpanan Eksternal")
            setTextColor(Color.parseColor("#FCD34D"))
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
        })

        container.addView(TextView(this).apply {
            text = Lang.t(
                "No custom recovery was detected on this device.\n\n" +
                        "Your backup is currently stored on internal storage:\n" +
                        "${info.baseDir}/\n\n" +
                        "If the device bootloops or hardbricks, you cannot access Android or a custom recovery to restore from internal storage.\n\n" +
                        "Copy the backup folder to an SD Card, OTG flash drive, PC, or a second device so it can be restored via fastboot / SP Flash Tool / second device running XFLasher.",
                "Custom recovery tidak terdeteksi pada perangkat ini.\n\n" +
                        "Backup kamu saat ini tersimpan di penyimpanan internal:\n" +
                        "${info.baseDir}/\n\n" +
                        "Jika perangkat bootloop atau hardbrick, kamu tidak bisa masuk ke Android maupun custom recovery untuk me-restore dari penyimpanan internal.\n\n" +
                        "Salin folder backup ke SD Card, flashdisk OTG, PC, atau perangkat kedua agar tetap bisa di-restore lewat fastboot / SP Flash Tool / XFLasher di perangkat lain."
            )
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
            text = Lang.t("I Understand", "Saya Mengerti")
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
        scrollView.visibility = View.GONE
        setBottomNavigationVisible(false)
        layoutTerminal.visibility = View.VISIBLE

        tvTerminalLog.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSp.toFloat())
        tvCuteAnim.setTextSize(TypedValue.COMPLEX_UNIT_SP, (fontSp + 1).toFloat())

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tvTerminalTargetBadge.text = Lang.t("BACKUP", "BACKUP")
        tvTerminalTargetBadge.setBackgroundColor(Color.parseColor("#12231A"))
        tvTerminalTargetBadge.setTextColor(Color.parseColor("#4ADE80"))
        cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#0F172A"))
        cardTerminalAnim.strokeColor = Color.parseColor("#1E3A8A")
        tvCuteMascot.setTextColor(Color.parseColor("#38BDF8"))
        tvCuteMascot.text = Lang.t("[|] BACKUP RUNNING", "[|] BACKUP BERJALAN")
        tvCuteAnim.text = Lang.t("Creating backup...", "Membuat backup...")
        pbTerminal.indeterminateTintList = ColorStateList.valueOf(Color.parseColor("#38BDF8"))
        pbTerminal.visibility = View.VISIBLE
        tvTerminalLog.text = ""
        btnTerminalDone.isEnabled = false
        btnTerminalDone.alpha = 0.7f
        btnTerminalDone.text = Lang.t("Backup in progress, please wait...", "Backup sedang berjalan, mohon tunggu...")
        btnTerminalDone.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1E293B"))
        btnTerminalReboot.visibility = View.GONE

        val isRunning = AtomicBoolean(true)
        val spinners = arrayOf("[|]", "[/]", "[-]", "[\\]")
        val animRunnable = object : Runnable {
            var idx = 0
            override fun run() {
                if (!isRunning.get()) return
                tvCuteMascot.text = "${spinners[idx % spinners.size]} " + Lang.t("BACKUP RUNNING", "BACKUP BERJALAN")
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
                    tvCuteMascot.text = Lang.t("[OK] BACKUP COMPLETE", "[OK] BACKUP SELESAI")
                    tvCuteAnim.text = Lang.t("Backup saved successfully.", "Backup berhasil disimpan.")
                    tvCuteMascot.setTextColor(Color.parseColor("#34D399"))
                } else {
                    cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#2A1215"))
                    cardTerminalAnim.strokeColor = Color.parseColor("#EF4444")
                    tvCuteMascot.text = Lang.t("[WARN] BACKUP PARTIAL/FAILED", "[PERINGATAN] BACKUP SEBAGIAN/GAGAL")
                    tvCuteAnim.text = Lang.t("Backup finished with code $exitCode. Check log.", "Backup selesai dengan kode $exitCode. Cek log.")
                    tvCuteMascot.setTextColor(Color.parseColor("#F87171"))
                }
                btnTerminalDone.text = Lang.t("Back to Backup Center", "Kembali ke Pusat Backup")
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
            .setTitle(Lang.t("Restore Backup", "Pulihkan Backup"))
            .setMessage(
                Lang.t(
                    "Folder    : ${backup.folderName}\n" +
                            "Partitions: ${backup.partitions.joinToString(", ")}\n\n" +
                            "This will overwrite those partitions.\n" +
                            "Make sure the backup matches your current ROM/slot.",
                    "Folder    : ${backup.folderName}\n" +
                            "Partisi   : ${backup.partitions.joinToString(", ")}\n\n" +
                            "Tindakan ini akan menimpa partisi tersebut.\n" +
                            "Pastikan backup sesuai dengan ROM/slot saat ini."
                )
            )
            .setPositiveButton(Lang.t("Restore Now", "Pulihkan Sekarang")) { _, _ -> runRestoreTerminal(backup) }
            .setNegativeButton(Lang.t("Cancel", "Batal"), null)
            .show()
    }

    private fun runRestoreTerminal(backup: BackupEntry) {
        val prefs = getSharedPreferences("xflasher_prefs", MODE_PRIVATE)
        val fontSp = prefs.getInt("terminal_font_size", 11)

        isBusyNow = true
        scrollView.visibility = View.GONE
        setBottomNavigationVisible(false)
        layoutTerminal.visibility = View.VISIBLE

        tvTerminalLog.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSp.toFloat())
        tvCuteAnim.setTextSize(TypedValue.COMPLEX_UNIT_SP, (fontSp + 1).toFloat())

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tvTerminalTargetBadge.text = Lang.t("RESTORE", "PULIHKAN")
        tvTerminalTargetBadge.setBackgroundColor(Color.parseColor("#2A1215"))
        tvTerminalTargetBadge.setTextColor(Color.parseColor("#FCA5A5"))
        cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#0F172A"))
        cardTerminalAnim.strokeColor = Color.parseColor("#1E3A8A")
        tvCuteMascot.setTextColor(Color.parseColor("#38BDF8"))
        tvCuteMascot.text = Lang.t("[|] RESTORE RUNNING", "[|] RESTORE BERJALAN")
        tvCuteAnim.text = Lang.t("Restoring partitions from backup...", "Memulihkan partisi dari backup...")
        pbTerminal.indeterminateTintList = ColorStateList.valueOf(Color.parseColor("#38BDF8"))
        pbTerminal.visibility = View.VISIBLE
        tvTerminalLog.text = ""
        btnTerminalDone.isEnabled = false
        btnTerminalDone.alpha = 0.7f
        btnTerminalDone.text = Lang.t("Restore in progress, please wait...", "Restore sedang berjalan, mohon tunggu...")
        btnTerminalDone.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1E293B"))
        btnTerminalReboot.visibility = View.GONE

        val isRunning = AtomicBoolean(true)
        val spinners = arrayOf("[|]", "[/]", "[-]", "[\\]")
        val animRunnable = object : Runnable {
            var idx = 0
            override fun run() {
                if (!isRunning.get()) return
                tvCuteMascot.text = "${spinners[idx % spinners.size]} " + Lang.t("RESTORE RUNNING", "RESTORE BERJALAN")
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
                    tvCuteMascot.text = Lang.t("[OK] RESTORE COMPLETE", "[OK] RESTORE SELESAI")
                    tvCuteAnim.text = Lang.t("Restore finished successfully.", "Restore berhasil diselesaikan.")
                    tvCuteMascot.setTextColor(Color.parseColor("#34D399"))
                } else {
                    cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#2A1215"))
                    cardTerminalAnim.strokeColor = Color.parseColor("#EF4444")
                    tvCuteMascot.text = Lang.t("[FAIL] RESTORE ERROR", "[GAGAL] ERROR RESTORE")
                    tvCuteAnim.text = Lang.t("Restore finished with code $exitCode.", "Restore selesai dengan kode $exitCode.")
                    tvCuteMascot.setTextColor(Color.parseColor("#F87171"))
                }
                btnTerminalDone.text = Lang.t("Back to Backup Center", "Kembali ke Pusat Backup")
                btnTerminalDone.isEnabled = true
                btnTerminalDone.alpha = 1f
                btnTerminalReboot.visibility = View.VISIBLE
                btnTerminalReboot.isEnabled = true
                btnTerminalReboot.text = Lang.t("Reboot Device", "Reboot Perangkat")
                btnTerminalReboot.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#16A34A"))
            }
        }
    }

    private fun confirmDeleteBackup(backup: BackupEntry) {
        AlertDialog.Builder(this)
            .setTitle(Lang.t("Delete Backup", "Hapus Backup"))
            .setMessage(Lang.t("Delete backup folder '${backup.folderName}' permanently?", "Hapus folder backup '${backup.folderName}' secara permanen?"))
            .setPositiveButton(Lang.t("Delete", "Hapus")) { _, _ ->
                thread {
                    BackupManager.deleteBackupFolder(backup)
                    runOnUiThread {
                        Toast.makeText(this, Lang.t("Backup deleted.", "Backup dihapus."), Toast.LENGTH_SHORT).show()
                        refreshRecoveryAndBackups()
                    }
                }
            }
            .setNegativeButton(Lang.t("Cancel", "Batal"), null)
            .show()
    }

    private fun checkDeviceAndRoot() {
        thread {
            val rooted = ShellHelper.isRootAvailable()
            val slot = ShellHelper.getSlotSuffix()
            val partDir = ShellHelper.getPartitionDir()
            val abi = if (Build.SUPPORTED_ABIS.isNotEmpty()) Build.SUPPORTED_ABIS[0] else "-"
            val summary = FlashManager.detectSummary()

            val rootVer = if (rooted) {
                val (_, out) = ShellHelper.runAsRoot(
                    "su -v 2>/dev/null || ksud -V 2>/dev/null || magisk -v 2>/dev/null || uname -r"
                )
                val line = out.lines().firstOrNull { it.trim().isNotEmpty() }?.trim() ?: "Root OK"
                if (line.contains("KernelSU", ignoreCase = true)) line else "$line (Root OK)"
            } else {
                Lang.t("No Root", "Tidak ada Root")
            }

            val bootType = when {
                summary.contains("MediaTek") -> "MTK"
                summary.contains("Qualcomm") -> "QCOM"
                else -> "A/B"
            }

            runOnUiThread {
                tvRootStatus.text = rootVer
                tvSlotStatus.text = if (slot.isNotEmpty()) "Slot ${slot.uppercase()} ($bootType)\n$abi" else "Non-A/B ($bootType)\n$abi"
                tvPartDir.text = partDir
                appendLog(Lang.t("Status", "Status") + ": root=$rooted, slot=${slot.ifEmpty { "Non-A/B" }}, dir=$partDir")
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
                    text = Lang.t("Select Target Partition", "Pilih Partisi Target")
                    setTextColor(Color.WHITE)
                    textSize = 19f
                    setTypeface(typeface, Typeface.BOLD)
                })

                container.addView(TextView(this).apply {
                    text = Lang.t(
                        "File: ${imgFile.name} (${imgFile.length() / 1024} KB)\nColor indicator shows partition risk level.",
                        "File: ${imgFile.name} (${imgFile.length() / 1024} KB)\nWarna indikator menunjukkan tingkat risiko partisi."
                    )
                    setTextColor(Color.parseColor("#9CA3AF"))
                    textSize = 12f
                    setPadding(0, (4 * dp).toInt(), 0, (12 * dp).toInt())
                })

                val legendRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, 0, 0, (10 * dp).toInt())
                }
                legendRow.addView(makeLegendChip(Lang.t("Safe/Low", "Aman/Rendah"), "#22C55E", dp))
                legendRow.addView(makeLegendChip(Lang.t("Medium", "Sedang"), "#F59E0B", dp))
                legendRow.addView(makeLegendChip(Lang.t("High/Critical", "Tinggi/Kritis"), "#EF4444", dp))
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
                        val statusText = if (item.detected) Lang.t("Detected", "Terdeteksi") else Lang.t("Not found", "Tidak ditemukan")
                        val statusColor = if (item.detected) "#4ADE80" else "#6B7280"
                        text = "Target: ${item.name}  |  <font color='$statusColor'>$statusText</font>"
                        textSize = 11.5f
                        setTextColor(Color.parseColor("#9CA3AF"))
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            setText(Html.fromHtml(text.toString(), Html.FROM_HTML_MODE_LEGACY))
                        }
                    }
                    textCol.addView(tvDetail)

                    textCol.addView(TextView(this).apply {
                        text = Lang.t(
                            "Risk: ${risk.level} (Hardbrick ${risk.hardbrickPercent}%)",
                            "Risiko: ${risk.level} (Hardbrick ${risk.hardbrickPercent}%)"
                        )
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
                    text = Lang.t("Manual", "Manual")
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
                    text = Lang.t("Cancel", "Batal")
                    setTextColor(Color.parseColor("#9CA3AF"))
                    textSize = 13f
                    setTypeface(typeface, Typeface.BOLD)
                    setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
                }
                footer.addView(btnCancel)

                val btnPick = TextView(this).apply {
                    text = Lang.t("Select Partition", "Pilih Partisi")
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
                    tvSelectedPartition.text = Lang.t(
                        "Target partition: ${chosen.name}\nRisk level: ${r.level}",
                        "Partisi target: ${chosen.name}\nTingkat risiko: ${r.level}"
                    )
                    btnFlashImg.isEnabled = true
                    btnFlashImg.alpha = 1f
                    appendLog(Lang.t("Target partition selected: ${chosen.name} (${r.level})", "Partisi target dipilih: ${chosen.name} (${r.level})"))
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
            text = Lang.t("Manual Partition Name", "Nama Partisi Manual")
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
        })

        val editText = EditText(this).apply {
            hint = Lang.t("e.g. boot / vendor_boot / lk", "contoh: boot / vendor_boot / lk")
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
            text = Lang.t("Cancel", "Batal")
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
        }
        val btnOk = TextView(this).apply {
            text = Lang.t("Apply", "Terapkan")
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
                tvSelectedPartition.text = Lang.t("Target partition: $name (manual)", "Partisi target: $name (manual)")
                btnFlashImg.isEnabled = true
                btnFlashImg.alpha = 1f
                appendLog(Lang.t("Manual target partition: $name", "Partisi target manual: $name"))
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
            text = Lang.t("Flash Risk Warning", "Peringatan Risiko Flash")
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
            text = Lang.t("Level: ${risk.level}", "Tingkat: ${risk.level}")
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
            text = Lang.t("Target Partition", "Partisi Target") + " : $targetName\n$fileDesc$extra"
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

        barsContainer.addView(makeStyledRiskBar(Lang.t("Bootloop Chance", "Kemungkinan Bootloop"), risk.bootloopPercent, Color.parseColor("#F59E0B"), dp))
        barsContainer.addView(makeStyledRiskBar(Lang.t("Hardbrick Chance", "Kemungkinan Hardbrick"), risk.hardbrickPercent, Color.parseColor("#EF4444"), dp))
        barsContainer.addView(makeStyledRiskBar(Lang.t("Safe Chance", "Kemungkinan Aman"), risk.safePercent, Color.parseColor("#22C55E"), dp))
        container.addView(barsContainer)

        val tvNote = TextView(this).apply {
            text = Lang.t("Note", "Catatan") + ":\n${risk.note}"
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
            text = Lang.t("Back", "Kembali")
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
            text = Lang.t("I'm Sure, Flash!", "Saya Yakin, Flash!")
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
            Toast.makeText(this, Lang.t("Select .img file first via XFLash button!", "Pilih file .img dulu lewat tombol XFLash!"), Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedPartitionName.isEmpty()) {
            Toast.makeText(this, Lang.t("Select target partition first!", "Pilih partisi target terlebih dahulu!"), Toast.LENGTH_SHORT).show()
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
                    Lang.t(
                        "WARNING: IMG size (${imgSize / 1024} KB) is LARGER than partition (${partSize / 1024} KB)!",
                        "PERINGATAN: Ukuran IMG (${imgSize / 1024} KB) LEBIH BESAR dari partisi (${partSize / 1024} KB)!"
                    )
                } else if (partSize > 0) {
                    Lang.t("Partition: ${partSize / 1024} KB (sufficient)", "Partisi: ${partSize / 1024} KB (cukup)")
                } else null
                val fileDesc = "File   : ${img.name} (${imgSize / 1024} KB)"
                runOnUiThread {
                    showStyledRiskDialog(selectedPartitionName, fileDesc, risk, sizeWarning) {
                        startTerminalFlash(false, img, selectedPartitionName)
                    }
                }
            }
        } else {
            val fileDesc = "File   : ${img.name} (${img.length() / 1024} KB)"
            showStyledRiskDialog(selectedPartitionName, fileDesc, risk) {
                startTerminalFlash(false, img, selectedPartitionName)
            }
        }
    }

    private fun confirmRiskAndFlashAnyKernel() {
        val zip = selectedZipFile
        if (zip == null || !zip.exists()) {
            Toast.makeText(this, Lang.t("Select AnyKernel .zip file first via XFLash button!", "Pilih file AnyKernel .zip dulu lewat tombol XFLash!"), Toast.LENGTH_SHORT).show()
            return
        }
        val risk = FlashManager.getAnyKernelRisk()
        val fileDesc = "File   : ${zip.name} (${zip.length() / 1024} KB)"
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
            text = Lang.t("Reboot Device?", "Reboot Perangkat?")
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
        })

        container.addView(TextView(this).apply {
            text = Lang.t(
                "The device will reboot now. Make sure the operation has completely finished.",
                "Perangkat akan melakukan reboot sekarang. Pastikan proses telah selesai sepenuhnya."
            )
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 13f
            setPadding(0, (8 * dp).toInt(), 0, (16 * dp).toInt())
        })

        val footer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        val btnCancel = TextView(this).apply {
            text = Lang.t("Cancel", "Batal")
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
            text = Lang.t("Reboot Now", "Reboot Sekarang")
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
            Toast.makeText(this, Lang.t("Rebooting...", "Melakukan reboot..."), Toast.LENGTH_SHORT).show()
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
        scrollView.visibility = View.GONE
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
        btnTerminalDone.text = Lang.t("Flashing in progress, please wait...", "Flash sedang berjalan, mohon tunggu...")
        btnTerminalDone.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1E293B"))
        btnTerminalReboot.visibility = View.GONE
        btnTerminalReboot.isEnabled = false

        val isRunning = AtomicBoolean(true)
        val spinners = arrayOf("[|]", "[/]", "[-]", "[\\]")
        val statuses = arrayOf(
            Lang.t("Preparing XFLash process...", "Menyiapkan proses XFLash..."),
            Lang.t("Writing data to partition block...", "Menulis data ke blok partisi..."),
            Lang.t("Syncing disk (sync)...", "Sinkronisasi disk (sync)..."),
            Lang.t("Finalizing process...", "Menyelesaikan proses...")
        )

        val animRunnable = object : Runnable {
            var idx = 0
            var dotState = true
            override fun run() {
                if (!isRunning.get()) return
                if (enableAnim) {
                    tvCuteMascot.text = "${spinners[idx % spinners.size]} " + Lang.t("XFLASH RUNNING", "XFLASH BERJALAN")
                    tvCuteAnim.text = statuses[idx % statuses.size]
                } else {
                    tvCuteMascot.text = "XFLASH TERMINAL"
                    tvCuteAnim.text = Lang.t("Processing...", "Memproses...")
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
                    if (isAnyKernel) "=== FLASH AnyKernel ZIP ===\nFile: ${file.absolutePath}\n\n"
                    else "=== FLASH IMG -> $partition ===\nFile: ${file.absolutePath}\n\n"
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
                    tvCuteMascot.text = Lang.t("[OK] FLASH SUCCESS", "[OK] FLASH BERHASIL")
                    tvCuteAnim.text = Lang.t("FLASH COMPLETED! Code: 0 (Success)", "FLASH SELESAI! Kode: 0 (Sukses)")
                    tvCuteMascot.setTextColor(Color.parseColor("#34D399"))
                    tvTerminalTargetBadge.setBackgroundColor(Color.parseColor("#064E3B"))
                    tvTerminalTargetBadge.setTextColor(Color.parseColor("#6EE7B7"))

                    btnTerminalDone.text = Lang.t("Back to XFLasher", "Kembali ke XFLasher")
                    btnTerminalDone.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1E293B"))
                    btnTerminalReboot.visibility = View.VISIBLE
                    btnTerminalReboot.isEnabled = true
                    btnTerminalReboot.text = Lang.t("Reboot Device Now", "Reboot Perangkat Sekarang")
                    btnTerminalReboot.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#16A34A"))
                } else {
                    cardTerminalAnim.setCardBackgroundColor(Color.parseColor("#2A1215"))
                    cardTerminalAnim.strokeColor = Color.parseColor("#EF4444")
                    tvCuteMascot.text = Lang.t("[FAIL] FLASH ERROR", "[GAGAL] ERROR FLASH")
                    tvCuteAnim.text = Lang.t("Flash failed / warning. Code: $exitCode", "Flash gagal / peringatan. Kode: $exitCode")
                    tvCuteMascot.setTextColor(Color.parseColor("#F87171"))
                    tvTerminalTargetBadge.setBackgroundColor(Color.parseColor("#450A0A"))
                    tvTerminalTargetBadge.setTextColor(Color.parseColor("#FCA5A5"))

                    btnTerminalDone.text = Lang.t("Back to XFLasher (Code $exitCode)", "Kembali ke XFLasher (Kode $exitCode)")
                    btnTerminalDone.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1E293B"))
                    btnTerminalReboot.visibility = View.VISIBLE
                    btnTerminalReboot.isEnabled = true
                    btnTerminalReboot.text = Lang.t("Reboot Device", "Reboot Perangkat")
                    btnTerminalReboot.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#D97706"))
                }

                if (saveLogFile) saveTerminalLogToFile(partition, exitCode)
                tvLog.append("\n=== " + Lang.t("FLASH FINISHED", "FLASH SELESAI") + " (exit=$exitCode) ===\n")
                btnTerminalDone.isEnabled = true
                btnTerminalDone.alpha = 1f

                if (exitCode == 0 && autoReboot) {
                    Toast.makeText(this@MainActivity, Lang.t("Auto-reboot in 1.5 seconds...", "Auto-reboot dalam 1,5 detik..."), Toast.LENGTH_SHORT).show()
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
                    tvTerminalLog.append("\n[" + Lang.t("Log saved", "Log disimpan") + ": $destDir/$fileName]\n")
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
            appendLog(Lang.t("Failed to copy file: ", "Gagal copy file: ") + "${e.message}")
            null
        }
    }

    private fun appendLog(msg: String) {
        tvLog.append("$msg\n")
    }
}
