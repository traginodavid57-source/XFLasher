package com.xflasher.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xflasher.app.core.AvbPatcher
import com.xflasher.app.core.BackupEngine
import com.xflasher.app.core.BatchQueue
import com.xflasher.app.core.BinaryProvider
import com.xflasher.app.core.BootImageParser
import com.xflasher.app.core.BootInfo
import com.xflasher.app.core.EngineResult
import com.xflasher.app.core.FlashEngine
import com.xflasher.app.core.FlashOptions
import com.xflasher.app.core.FlashRecord
import com.xflasher.app.core.FlashProfile
import com.xflasher.app.core.FstabMode
import com.xflasher.app.core.HashCenter
import com.xflasher.app.core.HeaderSanity
import com.xflasher.app.core.HistoryStore
import com.xflasher.app.core.KernelInfo
import com.xflasher.app.core.KernelInspector
import com.xflasher.app.core.LogicalPartition
import com.xflasher.app.core.LpSpec
import com.xflasher.app.core.PartitionInfo
import com.xflasher.app.core.PartitionScanner
import com.xflasher.app.core.ProfileEntry
import com.xflasher.app.core.ProfileStore
import com.xflasher.app.core.QueueItem
import com.xflasher.app.core.ReleaseInfo
import com.xflasher.app.core.RootInfo
import com.xflasher.app.core.RootInspector
import com.xflasher.app.core.RootPatcher
import com.xflasher.app.core.ScriptRunner
import com.xflasher.app.core.SlotManager
import com.xflasher.app.core.SuperManager
import com.xflasher.app.core.UpdateChecker
import com.xflasher.app.core.VerityInspector
import com.xflasher.app.core.WatchdogInstaller
import com.xflasher.app.core.ZipEntryInfo
import com.xflasher.app.core.ZipInspector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DeviceSnapshot(
    val manufacturer: String = "",
    val model: String = "",
    val android: String = "",
    val api: Int = 0,
    val build: String = "",
    val abi: String = "",
    val kernel: String = "",
    val slot: String = "",
    val partDir: String = "",
    val rootAvailable: Boolean? = null,
    val rootLabel: String = Lang.t("Checking...", "Memeriksa..."),
    val detection: String = "",
    val loading: Boolean = true
)

class TerminalState(val title: String, val badge: String) {
    val lines = mutableStateListOf<String>()
    var running by mutableStateOf(true)
    var success by mutableStateOf<Boolean?>(null)
    var resultText by mutableStateOf("")
    var progress by mutableStateOf<Pair<Long, Long>?>(null)

    fun addLine(line: String) {
        line.split('\n').forEach { part ->
            lines.add(part)
        }
        if (lines.size > 2200) {
            val kept = lines.takeLast(2200)
            lines.clear()
            lines.addAll(kept)
        }
    }
}

data class TaskOutcome(
    val success: Boolean,
    val summary: String,
    val exitCode: Int = if (success) 0 else 1
)

enum class FlashSection { IMAGE, ZIP, QUEUE, PROFILES }
enum class BackupSection { RECOVERY, ENGINE }
enum class ToolPage { ROOT_BOOT, WATCHDOG, PARTITIONS, SUPER, SCRIPTS, INSPECT, HISTORY, SETTINGS }

class AppController(application: android.app.Application) : androidx.lifecycle.AndroidViewModel(application) {
    private val context: Context = application

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val prefs = context.getSharedPreferences("xflasher_prefs", Context.MODE_PRIVATE)

    // ---------- global ----------
    var language by mutableStateOf(Lang.getLanguage())
    var message by mutableStateOf<String?>(null)
    var terminal by mutableStateOf<TerminalState?>(null)
    var toolPage by mutableStateOf<ToolPage?>(null)
    var toolsExperimentalNoticeSeen by mutableStateOf(false)

    // ---------- settings ----------
    var keepScreenOn by mutableStateOf(prefs.getBoolean("keep_screen_on", true))
    var enableAnim by mutableStateOf(prefs.getBoolean("enable_anim", true))
    var checkSizePref by mutableStateOf(prefs.getBoolean("check_size", true))
    var autoRebootPref by mutableStateOf(prefs.getBoolean("auto_reboot", false))
    var saveLogPref by mutableStateOf(prefs.getBoolean("save_log_file", true))
    var vibratePref by mutableStateOf(prefs.getBoolean("vibrate_done", true))
    var terminalFontSize by mutableStateOf(prefs.getInt("terminal_font_size", 11))

    // ---------- device / diagnostics ----------
    var device by mutableStateOf(DeviceSnapshot(
        manufacturer = Build.MANUFACTURER,
        model = Build.MODEL,
        android = Build.VERSION.RELEASE,
        api = Build.VERSION.SDK_INT,
        build = Build.DISPLAY,
        abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
        kernel = System.getProperty("os.version").orEmpty(),
        rootLabel = "—",
        loading = false,
    ))
    var rootDetail by mutableStateOf<RootInfo?>(null)
    var verity by mutableStateOf<Map<String, String>>(emptyMap())
    var partitionItems by mutableStateOf<List<PartitionItem>>(emptyList())
    var partitions by mutableStateOf<List<PartitionInfo>>(emptyList())
    var partitionsLoading by mutableStateOf(false)
    var watchdogActive by mutableStateOf(false)

    // ---------- flash ----------
    var flashSection by mutableStateOf(FlashSection.IMAGE)
    var selectedImage by mutableStateOf<File?>(null)
    var selectedZip by mutableStateOf<File?>(null)
    var selectedPartition by mutableStateOf("")
    var detectedImageHeader by mutableStateOf("")
    var zipEntryCount by mutableStateOf(0)
    var zipIsAnyKernel by mutableStateOf(false)

    var optVerify by mutableStateOf(true)
    var optAutoBackup by mutableStateOf(prefs.getBoolean("auto_backup", false))
    var optSparse by mutableStateOf(true)
    var optDecompress by mutableStateOf(true)
    var optInactiveSlot by mutableStateOf(false)
    var optForceHeader by mutableStateOf(false)
    var optForceOversize by mutableStateOf(false)

    // ---------- queue / profiles ----------
    var queue by mutableStateOf<List<QueueItem>>(emptyList())
    var queueValidation by mutableStateOf("")
    var queueValidating by mutableStateOf(false)
    var profiles by mutableStateOf<List<FlashProfile>>(emptyList())

    // ---------- backup ----------
    var backupSection by mutableStateOf(BackupSection.RECOVERY)
    var recoveryInfo by mutableStateOf<RecoveryInfo?>(null)
    var recoveryBackups by mutableStateOf<List<BackupEntry>>(emptyList())
    var recoveryLoading by mutableStateOf(false)
    var selectedRecoveryParts by mutableStateOf(setOf("boot", "init_boot", "vendor_boot", "dtbo"))

    // ---------- history ----------
    var history by mutableStateOf<List<FlashRecord>>(emptyList())

    // ---------- inspectors / tools ----------
    var zipEntries by mutableStateOf<List<ZipEntryInfo>>(emptyList())
    var zipInspectLabel by mutableStateOf("")
    var bootInfo by mutableStateOf<BootInfo?>(null)
    var kernelInfo by mutableStateOf<KernelInfo?>(null)
    var inspectBootLabel by mutableStateOf("")
    var hashResult by mutableStateOf("")
    var lpdumpText by mutableStateOf("")
    var logicalPartitions by mutableStateOf<List<LogicalPartition>>(emptyList())
    var superPlan by mutableStateOf("")
    var updateRelease by mutableStateOf<ReleaseInfo?>(null)
    var updateChecked by mutableStateOf(false)
    var updateLoading by mutableStateOf(false)
    var binaryProbes by mutableStateOf<Map<String, String?>>(emptyMap())
    var binaryProbing by mutableStateOf(false)

    init {
        refreshQueueFromState()
        refreshProfiles()
        refreshHistory()
        refreshSettingsState()
    }

    private fun refreshSettingsState() {
        optAutoBackup = prefs.getBoolean("auto_backup", optAutoBackup)
    }

    // ---------- settings actions ----------
    fun setBoolPref(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
        when (key) {
            "keep_screen_on" -> keepScreenOn = value
            "enable_anim" -> enableAnim = value
            "auto_backup" -> {
                optAutoBackup = value
                message = msg("Auto-backup preference saved", "Preferensi auto-backup disimpan")
            }
            "check_size" -> checkSizePref = value
            "auto_reboot" -> autoRebootPref = value
            "save_log_file" -> saveLogPref = value
            "vibrate_done" -> vibratePref = value
        }
    }

    fun cycleTerminalFont() {
        val next = when (terminalFontSize) {
            11 -> 13
            13 -> 15
            else -> 11
        }
        terminalFontSize = next
        prefs.edit().putInt("terminal_font_size", next).apply()
    }

    fun changeLanguage(code: String) {
        Lang.setLanguage(code)
        language = code
    }

    private fun msg(en: String, id: String): String = Lang.t(en, id)

    // ---------- file import ----------
    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun copyUriToCache(uri: Uri, fileName: String): File? = withContext(Dispatchers.IO) {
        try {
            val safeName = fileName.substringAfterLast('/').substringAfterLast('\\')
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "import_${System.currentTimeMillis()}" }
            val dir = File(context.cacheDir, "xflash_tmp")
            if (!dir.exists()) dir.mkdirs()
            val out = File(dir, safeName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null
            ShellHelper.runAsRoot("chmod 644 \"${out.absolutePath}\"")
            out
        } catch (_: Exception) {
            null
        }
    }

    suspend fun importUri(uri: Uri, fallbackPrefix: String): File? {
        val display = withContext(Dispatchers.IO) { resolveDisplayName(uri) }
        val name = display?.takeIf { it.isNotBlank() }
            ?: "${fallbackPrefix}_${System.currentTimeMillis()}"
        return copyUriToCache(uri, name)
    }

    fun openUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            message = msg("No app available to open link", "Tidak ada aplikasi untuk membuka tautan")
        }
    }

    private fun vibrateDone() {
        if (!vibratePref) return
        try {
            val effect = VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                @Suppress("DEPRECATION")
                v.vibrate(effect)
            }
        } catch (_: Exception) {
        }
    }

    suspend fun selectImage(file: File) {
        selectedImage = file
        detectedImageHeader = withContext(Dispatchers.IO) { HeaderSanity.detect(file) }
    }

    suspend fun selectZip(file: File) {
        selectedZip = file
        val result = withContext(Dispatchers.IO) {
            val entries = ZipInspector.list(file.absolutePath)
            entries.size to ZipInspector.isAnyKernel(file.absolutePath)
        }
        zipEntryCount = result.first
        zipIsAnyKernel = result.second
    }

    fun buildOptions(dryRun: Boolean = false): FlashOptions = FlashOptions(
        autoBackup = optAutoBackup,
        verifyAfter = optVerify,
        allowSparseExpand = optSparse,
        allowDecompress = optDecompress,
        forceHeaderMismatch = optForceHeader,
        forceOversize = optForceOversize || !checkSizePref,
        dryRun = dryRun,
        targetInactiveSlot = optInactiveSlot
    )

    suspend fun partitionSize(partition: String): Long = withContext(Dispatchers.IO) {
        FlashManager.getPartitionSize(partition)
    }

    // ---------- device / diagnostics ----------
    fun refreshDevice() {
        device = device.copy(loading = true)
        scope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                val rooted = ShellHelper.isRootAvailable()
                val slot = if (rooted) ShellHelper.getSlotSuffix() else ""
                val partDir = if (rooted) ShellHelper.getPartitionDir() else ""
                val summary = if (rooted) FlashManager.detectSummary() else ""
                val rootLabel = if (rooted) {
                    val (_, out) = ShellHelper.runAsRoot(
                        "su -v 2>/dev/null || ksud -V 2>/dev/null || magisk -v 2>/dev/null || uname -r"
                    )
                    val rootActive = Lang.t("root active", "root aktif")
                    val line = out.lines().firstOrNull { it.trim().isNotEmpty() }?.trim() ?: rootActive
                    if (line.contains("KernelSU", ignoreCase = true)) line else "$line ($rootActive)"
                } else {
                    Lang.t("Root not active", "Root tidak aktif")
                }
                val abi = if (Build.SUPPORTED_ABIS.isNotEmpty()) Build.SUPPORTED_ABIS[0] else "-"
                DeviceSnapshot(
                    manufacturer = Build.MANUFACTURER,
                    model = Build.MODEL,
                    android = Build.VERSION.RELEASE,
                    api = Build.VERSION.SDK_INT,
                    build = Build.DISPLAY ?: "-",
                    abi = abi,
                    kernel = System.getProperty("os.version") ?: "-",
                    slot = slot,
                    partDir = partDir,
                    rootAvailable = rooted,
                    rootLabel = rootLabel,
                    detection = summary,
                    loading = false
                )
            }
            device = snapshot
            if (snapshot.rootAvailable == true) {
                rootDetail = withContext(Dispatchers.IO) { RootInspector.inspect() }
                verity = withContext(Dispatchers.IO) { VerityInspector.readAll() }
                refreshWatchdog()
                refreshPartitions()
                refreshRecovery()
            } else {
                rootDetail = null
                verity = emptyMap()
                watchdogActive = false
                partitionItems = emptyList()
                partitions = emptyList()
                recoveryInfo = null
                recoveryBackups = emptyList()
            }
        }
    }

    fun refreshPartitions() {
        if (partitionsLoading) return
        partitionsLoading = true
        scope.launch {
            val (items, scanned, activeSlot) = withContext(Dispatchers.IO) {
                if (!ShellHelper.isRootAvailable()) return@withContext Triple(
                    emptyList<PartitionItem>(), emptyList<PartitionInfo>(), ""
                )
                val standard = FlashManager.getDetectedPartitionItems()
                val blocks = PartitionScanner.scan()
                Triple(standard, blocks, ShellHelper.getSlotSuffix())
            }
            val standardBases = items.map { it.name.removeSuffix("_a").removeSuffix("_b") }.toSet()
            val grouped = LinkedHashMap<String, PartitionInfo>()
            for (part in scanned) {
                val base = part.name.removeSuffix("_a").removeSuffix("_b")
                if (base in standardBases) continue
                val prev = grouped[base]
                if (prev == null || (activeSlot.isNotEmpty() && part.name.endsWith(activeSlot) && !prev.name.endsWith(activeSlot))) {
                    grouped[base] = part
                }
            }
            val extraItems = grouped.map { (base, part) ->
                PartitionItem(
                    name = part.name,
                    label = "$base • ${Lang.t("Detected", "Terdeteksi")}",
                    detected = true,
                    slotAware = part.name.endsWith("_a") || part.name.endsWith("_b")
                )
            }
            partitionItems = items + extraItems
            partitions = scanned
            partitionsLoading = false
        }
    }

    // ---------- terminal engine ----------
    private fun runTerminal(
        title: String,
        badge: String,
        onDone: (TaskOutcome) -> Unit = {},
        block: (emit: (String) -> Unit, progress: (Long, Long) -> Unit) -> TaskOutcome
    ) {
        if (terminal?.running == true) {
            message = msg("Another operation is still running", "Operasi lain masih berjalan")
            return
        }
        val state = TerminalState(title, badge)
        terminal = state
        val emit: (String) -> Unit = { line ->
            mainHandler.post { state.addLine(line) }
        }
        val progress: (Long, Long) -> Unit = { written, total ->
            mainHandler.post { state.progress = written to total }
        }
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                try {
                    block(emit, progress)
                } catch (t: Throwable) {
                    emit("ERROR: ${t.message}")
                    TaskOutcome(false, "Operation failed: ${t.message}")
                }
            }
            state.running = false
            state.success = outcome.success
            state.resultText = outcome.summary
            state.progress = null
            vibrateDone()
            onDone(outcome)
        }
    }

    fun dismissTerminal() {
        if (terminal?.running == true) return
        terminal = null
    }

    fun copyText(label: String, text: String) {
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
            message = msg("Copied to clipboard", "Disalin ke papan klip")
        } catch (_: Exception) {
            message = msg("Could not copy to clipboard", "Gagal menyalin ke papan klip")
        }
    }

    fun rebootDevice() {
        scope.launch {
            withContext(Dispatchers.IO) { ShellHelper.runAsRoot("svc power reboot || reboot") }
        }
    }

    private fun recordHistory(
        mode: String,
        partition: String,
        sourceName: String,
        sizeBytes: Long,
        sha256: String?,
        exitCode: Int,
        durationMs: Long,
        usedNative: Boolean
    ) {
        HistoryStore.add(
            context,
            FlashRecord(
                timestamp = System.currentTimeMillis(),
                mode = mode,
                partition = partition,
                sourceName = sourceName,
                sizeBytes = sizeBytes,
                sha256 = sha256,
                exitCode = exitCode,
                durationMs = durationMs,
                usedNative = usedNative
            )
        )
        refreshHistory()
    }

    fun refreshHistory() {
        history = HistoryStore.list(context)
    }

    private fun saveLogIfNeeded(prefix: String, state: TerminalState) {
        if (!saveLogPref) return
        try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
            val safe = prefix.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val fileName = "${safe}_${stamp}.log"
            val tmpFile = File(context.cacheDir, fileName)
            tmpFile.writeText(state.lines.joinToString("\n"))
            val destDir = "/storage/emulated/0/XFLasher_logs"
            scope.launch(Dispatchers.IO) {
                ShellHelper.runAsRoot(
                    "mkdir -p \"$destDir\" && cp \"${tmpFile.absolutePath}\" \"$destDir/$fileName\" && chmod 644 \"$destDir/$fileName\""
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun publishOutput(file: File, prefix: String, emit: (String) -> Unit): String? {
        return try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
            val safePrefix = prefix.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val destDir = "/storage/emulated/0/XFLasher_outputs"
            val dest = "$destDir/${safePrefix}_${stamp}.img"
            val (code, out) = ShellHelper.runAsRoot(
                "mkdir -p \"$destDir\" && cp \"${file.absolutePath}\" \"$dest\" && chmod 644 \"$dest\" 2>&1"
            )
            if (code == 0) {
                emit("Saved to: $dest")
                dest
            } else {
                emit("WARNING: Could not copy output to $dest: ${out.trim().take(120)}")
                null
            }
        } catch (e: Exception) {
            emit("WARNING: Could not save output: ${e.message}")
            null
        }
    }

    // ---------- flash image / anykernel ----------
    fun startFlashImage(dryRun: Boolean) {
        val file = selectedImage
        val partition = selectedPartition.trim()
        if (file == null || !file.exists()) {
            message = msg("Select .img file first", "Pilih file .img terlebih dahulu")
            return
        }
        if (partition.isEmpty()) {
            message = msg("Select target partition first", "Pilih partisi tujuan terlebih dahulu")
            return
        }
        val options = buildOptions(dryRun)
        val stateTitle = if (dryRun) msg("Simulation (no write)", "Simulasi tanpa menulis") else msg("Write .img image", "Tulis image .img")
        val badge = if (dryRun) msg("SIMULATION", "SIMULASI") else partition.uppercase()
        if (terminal?.running == true) return
        val state = TerminalState(stateTitle, badge)
        terminal = state
        val emit: (String) -> Unit = { line -> mainHandler.post { state.addLine(line) } }
        val progress: (Long, Long) -> Unit = { w, t -> mainHandler.post { state.progress = w to t } }
        scope.launch {
            val res: EngineResult = withContext(Dispatchers.IO) {
                FlashEngine.flashImage(
                    context,
                    file.absolutePath,
                    partition,
                    options,
                    { line -> emit(line) },
                    { w, t -> progress(w, t) }
                )
            }
            state.running = false
            state.success = res.exitCode == 0
            val summary = when {
                res.exitCode == 0 && dryRun -> msg("Simulation completed, nothing was written", "Simulasi selesai, tidak ada yang ditulis")
                res.exitCode == 0 -> msg("Flash completed successfully", "Flash berhasil diselesaikan")
                else -> msg("Flash failed with code ${res.exitCode}", "Flash gagal dengan kode ${res.exitCode}")
            }
            state.resultText = summary
            emit("\n$summary\n")
            vibrateDone()
            recordHistory(
                mode = if (dryRun) "dry-run" else "image",
                partition = partition,
                sourceName = file.name,
                sizeBytes = file.length(),
                sha256 = res.sha256,
                exitCode = res.exitCode,
                durationMs = res.durationMs,
                usedNative = res.usedNative
            )
            if (res.exitCode == 0 && !dryRun) {
                saveLogIfNeeded("flash_$partition", state)
                selectedImage = null
                detectedImageHeader = ""
                if (autoRebootPref) {
                    message = msg("Auto-reboot in 1.5 seconds", "Mulai ulang otomatis dalam 1,5 detik")
                    mainHandler.postDelayed({ rebootDevice() }, 1500)
                }
            }
        }
    }

    fun startFlashAnyKernel() {
        val file = selectedZip
        if (file == null || !file.exists()) {
            message = msg("Select AnyKernel .zip first", "Pilih file .zip AnyKernel terlebih dahulu")
            return
        }
        if (terminal?.running == true) return
        val state = TerminalState(msg("Install AnyKernel", "Pasang AnyKernel"), "AnyKernel")
        terminal = state
        val emit: (String) -> Unit = { line -> mainHandler.post { state.addLine(line) } }
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                FlashEngine.flashAnyKernel(context, file.absolutePath) { line -> emit(line) }
            }
            state.running = false
            state.success = res.exitCode == 0
            val summary = if (res.exitCode == 0) {
                msg("AnyKernel installed", "AnyKernel terpasang")
            } else {
                msg("AnyKernel install failed (code ${res.exitCode})", "Pemasangan AnyKernel gagal (kode ${res.exitCode})")
            }
            state.resultText = summary
            emit("\n$summary\n")
            vibrateDone()
            recordHistory(
                mode = "anykernel",
                partition = "auto",
                sourceName = file.name,
                sizeBytes = file.length(),
                sha256 = res.sha256,
                exitCode = res.exitCode,
                durationMs = res.durationMs,
                usedNative = res.usedNative
            )
            if (res.exitCode == 0) {
                saveLogIfNeeded("anykernel", state)
                selectedZip = null
                zipEntryCount = 0
                zipIsAnyKernel = false
                if (autoRebootPref) {
                    message = msg("Auto-reboot in 1.5 seconds", "Mulai ulang otomatis dalam 1,5 detik")
                    mainHandler.postDelayed({ rebootDevice() }, 1500)
                }
            }
        }
    }

    // ---------- queue / profiles ----------
    private fun refreshQueueFromState() {
        // queue state is owned directly; placeholder for symmetry
    }

    fun addCurrentSelectionToQueue(slotPolicy: String, headerCheck: Boolean) {
        val file = selectedImage
        val partition = selectedPartition.trim()
        if (file == null || !file.exists()) {
            message = msg("Select .img file first", "Pilih file .img terlebih dahulu")
            return
        }
        if (partition.isEmpty()) {
            message = msg("Select target partition first", "Pilih partisi tujuan terlebih dahulu")
            return
        }
        queue = queue + QueueItem(
            filePath = file.absolutePath,
            partition = partition,
            slotPolicy = slotPolicy,
            headerCheck = headerCheck
        )
        message = msg("Added to queue", "Ditambahkan ke antrean")
    }

    fun removeQueueItem(id: String) {
        queue = queue.filterNot { it.id == id }
    }

    fun clearQueue() {
        queue = emptyList()
        queueValidation = ""
    }

    fun validateQueue() {
        val items = queue
        if (items.isEmpty()) {
            queueValidation = msg("Queue is empty. Add an image and partition first.", "Antrean kosong. Tambahkan image dan partisi tujuan terlebih dahulu.")
            return
        }
        queueValidating = true
        queueValidation = msg("Checking queue...", "Memeriksa antrean...")
        scope.launch {
            val lines = mutableListOf<String>()
            val ok = withContext(Dispatchers.IO) {
                val bq = BatchQueue(context)
                items.forEach { bq.add(it.copy(status = "pending")) }
                bq.validateAll { line -> synchronized(lines) { lines.add(line) } }
            }
            queueValidating = false
            queueValidation = lines.joinToString("\n") + if (ok) "\n" + msg("Queue is ready", "Antrean siap dijalankan") else ""
        }
    }

    fun runQueue() {
        val items = queue
        if (items.isEmpty()) {
            message = msg("Queue is empty", "Antrean kosong")
            return
        }
        if (terminal?.running == true) return
        val state = TerminalState(msg("Batch queue", "Antrean batch"), msg("${items.size} items", "${items.size} item"))
        terminal = state
        val emit: (String) -> Unit = { line -> mainHandler.post { state.addLine(line) } }
        val progress: (Long, Long) -> Unit = { w, t -> mainHandler.post { state.progress = w to t } }
        var updatedItems = items
        val exitCodes = mutableMapOf<String, Int>()
        scope.launch {
            val (result, newItems) = withContext(Dispatchers.IO) {
                val bq = BatchQueue(context)
                items.forEach { bq.add(it.copy(status = "pending")) }
                val res = bq.run(
                    buildOptions(),
                    { line -> emit(line) },
                    { w, t -> progress(w, t) },
                    { item, code -> exitCodes[item.id] = code }
                )
                res to bq.items.map { it.copy() }
            }
            updatedItems = newItems
            queue = updatedItems
            state.running = false
            state.success = result.exitCode == 0
            val summary = if (result.exitCode == 0) {
                msg("Queue completed", "Antrean selesai")
            } else {
                msg("Queue stopped with code ${result.exitCode}", "Antrean berhenti dengan kode ${result.exitCode}")
            }
            state.resultText = summary
            emit("\n$summary\n")
            vibrateDone()
            for (item in updatedItems) {
                val f = File(item.filePath)
                recordHistory(
                    mode = "queue",
                    partition = item.partition,
                    sourceName = f.name,
                    sizeBytes = if (f.exists()) f.length() else 0L,
                    sha256 = item.expectedSha256,
                    exitCode = exitCodes[item.id] ?: if (item.status == "success") 0 else 1,
                    durationMs = result.durationMs,
                    usedNative = result.usedNative
                )
            }
            if (result.exitCode == 0) saveLogIfNeeded("queue", state)
        }
    }

    fun refreshProfiles() {
        profiles = ProfileStore.list(context)
    }

    fun saveQueueAsProfile(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) {
            message = msg("Enter a profile name", "Masukkan nama profil")
            return
        }
        if (queue.isEmpty()) {
            message = msg("Queue is empty", "Antrean kosong")
            return
        }
        val profile = FlashProfile(
            name = clean,
            version = 1,
            entries = queue.map {
                ProfileEntry(
                    filePath = it.filePath,
                    partition = it.partition,
                    expectedSha256 = it.expectedSha256,
                    slotPolicy = it.slotPolicy,
                    headerCheck = it.headerCheck
                )
            },
            createdAt = System.currentTimeMillis()
        )
        ProfileStore.save(context, profile)
        refreshProfiles()
        message = msg("Profile saved", "Profil disimpan")
    }

    fun loadProfileToQueue(profile: FlashProfile) {
        queue = profile.entries.map {
            QueueItem(
                filePath = it.filePath,
                partition = it.partition,
                expectedSha256 = it.expectedSha256,
                slotPolicy = it.slotPolicy,
                headerCheck = it.headerCheck
            )
        }
        queueValidation = ""
        flashSection = FlashSection.QUEUE
        message = msg("Profile loaded into queue", "Profil dimuat ke antrean")
    }

    fun importProfileFromFile(file: File) {
        val p = ProfileStore.importFromFile(context, file)
        if (p == null) {
            message = msg("Invalid profile file", "File profil tidak valid")
        } else {
            refreshProfiles()
            message = msg("Profile imported: ${p.name}", "Profil diimpor: ${p.name}")
        }
    }

    fun exportProfile(profile: FlashProfile) {
        val f = ProfileStore.exportToSdcard(context, profile)
        message = if (f != null) {
            msg("Exported to ${f.absolutePath}", "Diekspor ke ${f.absolutePath}")
        } else {
            msg("Export failed", "Ekspor gagal")
        }
    }

    fun deleteProfile(profile: FlashProfile) {
        ProfileStore.delete(context, profile.name)
        refreshProfiles()
    }

    // ---------- backup ----------
    fun refreshRecovery() {
        recoveryLoading = true
        scope.launch {
            if (!withContext(Dispatchers.IO) { ShellHelper.isRootAvailable() }) {
                recoveryInfo = null
                recoveryBackups = emptyList()
                recoveryLoading = false
                return@launch
            }
            val info = withContext(Dispatchers.IO) { BackupManager.detectRecovery() }
            val backups = withContext(Dispatchers.IO) { BackupManager.listBackups(info) }
            recoveryInfo = info
            recoveryBackups = backups
            recoveryLoading = false
        }
    }

    fun toggleRecoveryPartition(part: String, checked: Boolean) {
        selectedRecoveryParts = if (checked) selectedRecoveryParts + part else selectedRecoveryParts - part
    }

    fun startRecoveryBackup(onDone: (Boolean, RecoveryInfo) -> Unit = { _, _ -> }) {
        val info = recoveryInfo ?: return
        val parts = FlashManager.backupPartitions.filter { it in selectedRecoveryParts }
        if (parts.isEmpty()) {
            message = msg("Select at least one partition", "Pilih minimal satu partisi")
            return
        }
        runTerminal(msg("Recovery backup", "Backup recovery"), "BACKUP", onDone = { outcome ->
            refreshRecovery()
            onDone(outcome.success, info)
        }) { emit, _ ->
            val (code, _) = BackupManager.createRecoveryBackup(info, parts, emit)
            TaskOutcome(code == 0, if (code == 0) msg("Backup completed", "Backup selesai") else msg("Backup failed (code $code)", "Backup gagal (kode $code)"), code)
        }
    }

    fun restoreRecoveryBackup(backup: BackupEntry) {
        runTerminal(msg("Restore backup", "Pulihkan backup"), "RESTORE") { emit, _ ->
            val (code, _) = BackupManager.restoreFromBackupFolder(backup) { emit(it) }
            TaskOutcome(code == 0, if (code == 0) msg("Restore completed", "Pemulihan selesai") else msg("Restore failed (code $code)", "Pemulihan gagal (kode $code)"), code)
        }
    }

    fun deleteRecoveryBackup(backup: BackupEntry) {
        scope.launch {
            withContext(Dispatchers.IO) { BackupManager.deleteBackupFolder(backup) }
            refreshRecovery()
            message = msg("Backup deleted", "Backup dihapus")
        }
    }

    fun startEngineBackup(partition: String, compress: Boolean) {
        val part = partition.trim()
        if (part.isEmpty()) {
            message = msg("Enter a partition name", "Masukkan nama partisi")
            return
        }
        runTerminal(msg("Partition backup", "Backup partisi"), part.uppercase()) { emit, progress ->
            val res = BackupEngine.backupPartition(context, part, compress, { emit(it) }, { w, t -> progress(w, t) })
            TaskOutcome(res.exitCode == 0, if (res.exitCode == 0) msg("Backup saved", "Backup disimpan") else msg("Backup failed (code ${res.exitCode})", "Backup gagal (kode ${res.exitCode})"), res.exitCode)
        }
    }

    fun startEngineRestore(file: File, partition: String, expectedSha: String?, force: Boolean) {
        val part = partition.trim()
        if (part.isEmpty()) {
            message = msg("Enter a partition name", "Masukkan nama partisi")
            return
        }
        runTerminal(msg("Partition restore", "Pulihkan partisi"), part.uppercase()) { emit, progress ->
            val res = BackupEngine.restoreBackup(context, file, part, expectedSha, force, { emit(it) }, { w, t -> progress(w, t) })
            TaskOutcome(res.exitCode == 0, if (res.exitCode == 0) msg("Restore completed", "Pemulihan selesai") else msg("Restore failed (code ${res.exitCode})", "Pemulihan gagal (kode ${res.exitCode})"), res.exitCode)
        }
    }

    // ---------- tools: root / boot / avb ----------
    fun patchBoot(file: File, fstabMode: FstabMode, injectRoot: Boolean) {
        runTerminal(msg("Patch boot image", "Patch image boot"), "BOOT PATCH") { emit, _ ->
            val res = RootPatcher.patchBoot(context, file, fstabMode, injectRoot) { emit(it) }
            val saved = if (res.success && res.outFile != null) publishOutput(res.outFile, "boot_patched", emit) else null
            val summary = when {
                res.success && saved != null -> msg("Patched boot image saved: $saved", "Hasil patch boot disimpan: $saved")
                res.success && res.outFile != null -> msg("Patched boot image: ${res.outFile.absolutePath}", "Image boot hasil patch: ${res.outFile.absolutePath}")
                else -> msg("Boot patch failed or was incomplete", "Patch boot gagal atau tidak lengkap")
            }
            emit(summary)
            TaskOutcome(res.success, summary)
        }
    }

    fun patchVbmetaDisableVerity(file: File) {
        runTerminal(msg("Patch vbmeta", "Patch vbmeta"), "AVB") { emit, _ ->
            val (out, msgText) = AvbPatcher.patchDisableVerity(context, file)
            emit(msgText)
            if (out != null) {
                val saved = publishOutput(out, "vbmeta_patched", emit)
                val summary = if (saved != null) {
                    msg("Patched vbmeta saved: $saved", "Hasil patch vbmeta disimpan: $saved")
                } else {
                    msg("Patched vbmeta: ${out.absolutePath}", "Vbmeta hasil patch: ${out.absolutePath}")
                }
                emit(summary)
                TaskOutcome(true, summary)
            } else {
                TaskOutcome(false, msgText)
            }
        }
    }

    fun stripAvbFooter(file: File, zeroVbmeta: Boolean) {
        runTerminal(msg("Strip AVB footer", "Hapus AVB footer"), "AVB") { emit, _ ->
            val (out, msgText) = AvbPatcher.stripAvbFooter(context, file, zeroVbmeta)
            emit(msgText)
            if (out != null) {
                val saved = publishOutput(out, "boot_noavb", emit)
                val summary = if (saved != null) {
                    msg("Stripped boot image saved: $saved", "Image boot tanpa footer AVB disimpan: $saved")
                } else {
                    msg("Stripped boot image: ${out.absolutePath}", "Image boot tanpa footer AVB: ${out.absolutePath}")
                }
                emit(summary)
                TaskOutcome(true, summary)
            } else {
                TaskOutcome(false, msgText)
            }
        }
    }

    suspend fun inspectBootFile(file: File) {
        inspectBootLabel = file.name
        val parsed = withContext(Dispatchers.IO) { BootImageParser.parse(file) }
        bootInfo = parsed
        kernelInfo = withContext(Dispatchers.IO) {
            KernelInspector.inspectBootImage(context, file) { }
        }
    }

    // ---------- tools: partitions / slots / watchdog ----------
    fun mirrorPartition(partitionBase: String) {
        val part = partitionBase.trim()
        if (part.isEmpty()) return
        runTerminal(msg("Copy slot", "Salin slot"), part.uppercase()) { emit, _ ->
            val (code, _) = SlotManager.mirrorPartition(part) { emit(it) }
            TaskOutcome(code == 0, if (code == 0) msg("Slot copy finished", "Penyalinan slot selesai") else msg("Slot copy failed (code $code)", "Penyalinan slot gagal (kode $code)"), code)
        }
    }

    fun setActiveSlot(slotSuffix: String) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { SlotManager.setActiveSlot(slotSuffix) }
            message = if (result.first == 0) {
                msg("Active slot change requested for $slotSuffix", "Perubahan slot aktif diminta untuk $slotSuffix")
            } else {
                msg("Slot change failed: ${result.second.take(160)}", "Perubahan slot gagal: ${result.second.take(160)}")
            }
            refreshDevice()
        }
    }

    fun refreshWatchdog() {
        scope.launch {
            watchdogActive = withContext(Dispatchers.IO) { WatchdogInstaller.isActive() }
        }
    }

    fun installWatchdog(partition: String, backupFile: File, timeoutSec: Int) {
        val part = partition.trim()
        if (part.isEmpty()) return
        runTerminal(msg("Install watchdog", "Pasang watchdog"), part.uppercase(), onDone = { refreshWatchdog() }) { emit, _ ->
            val (ok, out) = WatchdogInstaller.prepareWatchdog(context, part, backupFile, timeoutSec.coerceAtLeast(30))
            emit(out)
            TaskOutcome(ok, if (ok) msg("Watchdog armed", "Watchdog terpasang") else msg("Watchdog failed", "Pemasangan watchdog gagal"))
        }
    }

    fun cancelWatchdog() {
        scope.launch {
            withContext(Dispatchers.IO) { WatchdogInstaller.cancelWatchdog() }
            refreshWatchdog()
            message = msg("Pending watchdog flag cleared", "Penanda watchdog tertunda dibersihkan")
        }
    }

    fun removeWatchdog() {
        scope.launch {
            withContext(Dispatchers.IO) { WatchdogInstaller.removeAll() }
            refreshWatchdog()
            message = msg("Watchdog removed", "Watchdog dihapus")
        }
    }

    // ---------- tools: super ----------
    fun loadSuperInfo() {
        scope.launch {
            val raw = withContext(Dispatchers.IO) { SuperManager.lpdumpRaw() }
            lpdumpText = raw
            logicalPartitions = withContext(Dispatchers.IO) { SuperManager.parseLpdump(raw) }
        }
    }

    fun backupSuperMetadata() {
        scope.launch {
            val f = withContext(Dispatchers.IO) { SuperManager.backupSuperMetadata { } }
            message = if (f != null) msg("Saved: ${f.absolutePath}", "Disimpan: ${f.absolutePath}") else msg("Save failed", "Gagal menyimpan")
        }
    }

    fun attemptLiveResize(partition: String, newSizeBytes: Long) {
        if (partition.isBlank() || newSizeBytes <= 0L) {
            message = msg("Enter partition and valid size", "Masukkan nama partisi dan ukuran yang valid")
            return
        }
        runTerminal(msg("Live resize", "Ubah ukuran langsung"), partition.uppercase()) { emit, _ ->
            val (code, _) = SuperManager.attemptLiveResize(partition.trim(), newSizeBytes) { emit(it) }
            TaskOutcome(code == 0, if (code == 0) msg("Resize command finished", "Perintah ubah ukuran selesai") else msg("Resize failed (code $code)", "Gagal mengubah ukuran (kode $code)"), code)
        }
    }

    fun buildOfflineSuperPlan(superImg: String, workDir: String, outSuper: String) {
        val specs = logicalPartitions.map { p ->
            LpSpec(
                name = p.name,
                imagePath = "$workDir/${p.name}.img",
                sizeBytes = p.sizeBytes,
                group = p.group.ifBlank { "main" },
                readonly = p.attributes.contains("readonly", ignoreCase = true)
            )
        }
        if (specs.isEmpty()) {
            message = msg("Load lpdump first", "Muat lpdump terlebih dahulu")
            return
        }
        scope.launch {
            superPlan = withContext(Dispatchers.IO) {
                SuperManager.offlineRepackPlan(superImg.trim(), workDir.trim(), specs, outSuper.trim()) { }
            }
        }
    }

    // ---------- tools: scripts ----------
    fun runScript(script: String) {
        if (script.isBlank()) {
            message = msg("Script is empty", "Skrip kosong")
            return
        }
        runTerminal(msg("JavaScript automation", "Otomasi JavaScript"), "JS") { emit, _ ->
            val (code, _) = ScriptRunner.run(context, script) { emit(it) }
            TaskOutcome(code == 0, if (code == 0) msg("Script completed", "Skrip selesai") else msg("Script failed (code $code)", "Skrip gagal (kode $code)"), code)
        }
    }

    // ---------- tools: zip / hash / updates ----------
    suspend fun inspectZipFile(file: File) {
        zipInspectLabel = file.name
        zipEntries = withContext(Dispatchers.IO) { ZipInspector.list(file.absolutePath) }
    }

    fun refreshZipInspect() {
        val z = selectedZip ?: return
        scope.launch {
            zipInspectLabel = z.name
            zipEntries = withContext(Dispatchers.IO) { ZipInspector.list(z.absolutePath) }
        }
    }

    suspend fun computeHash(file: File, algo: String) {
        hashResult = msg("Computing...", "Menghitung...")
        val result = withContext(Dispatchers.IO) { HashCenter.compute(algo, file.absolutePath) }
        hashResult = result ?: msg("Hash failed", "Hash gagal")
    }

    fun verifyHash(file: File, algo: String, expected: String) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { HashCenter.verify(algo, file.absolutePath, expected) }
            message = if (ok) msg("Checksum matches", "Checksum cocok") else msg("Checksum does not match", "Checksum tidak cocok")
        }
    }

    fun checkUpdates() {
        if (updateLoading) return
        updateLoading = true
        updateChecked = false
        scope.launch {
            val release = withContext(Dispatchers.IO) { UpdateChecker.fetchLatest() }
            updateLoading = false
            updateChecked = true
            updateRelease = release
            if (release == null) {
                message = msg("Could not reach update server", "Tidak dapat menghubungi server pembaruan")
            }
        }
    }

    // ---------- diagnostics / maintenance ----------
    fun exportDiagnostics() {
        val rec = recoveryInfo
        val diag = buildString {
            appendLine("=== XFLasher Diagnostics ===")
            appendLine("Version : 2.0")
            appendLine("Language: ${Lang.getLanguage()}")
            appendLine("Device  : ${device.manufacturer} ${device.model}")
            appendLine("Android : ${device.android} (API ${device.api})")
            appendLine("Build   : ${device.build}")
            appendLine("ABI     : ${device.abi}")
            appendLine("Kernel  : ${device.kernel}")
            appendLine("Root    : ${device.rootLabel}")
            appendLine("Slot    : ${if (device.slot.isNotEmpty()) device.slot else "Non-A/B"}")
            appendLine("PartDir : ${device.partDir}")
            appendLine("Recovery: ${rec?.name ?: "Unknown"} (${rec?.detectedBy ?: "-"})")
            appendLine("RecPath : ${rec?.baseDir ?: "-"}/${if (rec?.isCustomRecovery == true) rec.serial + "/" else ""}")
            appendLine("Detected: ${device.detection}")
            appendLine()
            appendLine("=== Verity / Crypto ===")
            for ((k, v) in verity) appendLine("$k=$v")
            appendLine()
            appendLine("=== History (${history.size}) ===")
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            for (h in history) {
                appendLine("${fmt.format(Date(h.timestamp))} | ${h.mode} | ${h.partition} | ${h.sourceName} | exit=${h.exitCode} | ${h.durationMs}ms")
            }
        }
        copyText("XFLasher Diagnostics", diag)
        message = msg("Diagnostics copied to clipboard", "Diagnostik disalin ke papan klip")
    }

    fun clearTempCache() {
        try {
            val dir = File(context.cacheDir, "xflash_tmp")
            val count = dir.listFiles()?.size ?: 0
            val freed = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
            dir.deleteRecursively()
            selectedImage = null
            selectedZip = null
            selectedPartition = ""
            detectedImageHeader = ""
            message = msg("Cache cleared: $count files (${freed / 1024} KB)", "Cache dibersihkan: $count file (${freed / 1024} KB)")
        } catch (_: Exception) {
            message = msg("Failed to clear cache", "Gagal membersihkan cache")
        }
    }

    fun binaryStatus(): List<Pair<String, Boolean>> =
        binaryProbes.map { (name, path) -> name to (path != null) }

    fun probeAllBinaries() {
        if (binaryProbing) return
        binaryProbing = true
        scope.launch {
            val names = listOf("magiskboot", "ksud", "lpdump", "lpunpack", "lpmake", "lptools", "simg2img", "lz4", "zstd", "tar", "unzip", "busybox")
            val result = withContext(Dispatchers.IO) {
                names.associateWith { name -> BinaryProvider.find(name) }
            }
            binaryProbes = result
            binaryProbing = false
        }
    }

    fun probeBinary(name: String, onResult: (String?) -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { BinaryProvider.find(name) }
            onResult(result)
        }
    }

    fun readLpdump() = lpdumpText

    fun applyText(text: String) {
        // no-op placeholder
    }
}
