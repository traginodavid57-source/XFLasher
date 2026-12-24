package com.xflasher.app.core

import android.content.Context
import com.xflasher.app.FlashManager
import com.xflasher.app.Lang
import com.xflasher.app.ShellHelper
import org.mozilla.javascript.BaseFunction
import org.mozilla.javascript.ClassShutter
import org.mozilla.javascript.Context as RhinoContext
import org.mozilla.javascript.ContextFactory
import org.mozilla.javascript.EvaluatorException
import org.mozilla.javascript.RhinoException
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import org.mozilla.javascript.Undefined
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ScriptTemplate(val name: String, val description: String, val script: String)

private fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

/**
 * JavaScript automation host. Scripts run inside Rhino (JavaScript ES6) and use
 * the `xf` object for root operations instead of raw shell strings. This keeps
 * automation structured (real variables, loops, functions, error handling) while
 * still exposing the root capabilities the shell templates relied on.
 */
class ScriptHost(
    private val env: Map<String, String>,
    private val emit: (String) -> Unit
) {
    private val propCache = HashMap<String, String>()

    var lastExit: Int = 0
        private set

    fun quote(value: String): String = shellQuote(value)

    fun sh(cmd: String): String {
        val (code, out) = ShellHelper.runAsRootStreaming(cmd) { line -> emit(line) }
        lastExit = code
        return out.trimEnd('\n')
    }

    fun shell(cmd: String): String = sh(cmd)

    fun run(cmd: String): Int {
        sh(cmd)
        return lastExit
    }

    fun check(cmd: String): String {
        val out = sh(cmd)
        if (lastExit != 0) throw RuntimeException("Command failed (exit $lastExit): $cmd")
        return out
    }

    fun prop(name: String): String {
        propCache[name]?.let { return it }
        val (_, out) = ShellHelper.runAsRootStreaming("getprop ${quote(name)}") { }
        val value = out.trim()
        propCache[name] = value
        return value
    }

    fun slot(): String = env["SLOT"].orEmpty()

    fun partition(name: String): String = FlashManager.resolveTargetPartition(name).second

    fun sha256(path: String): String = FlashEngine.sha256OfFile(path).orEmpty()

    fun exists(path: String): Boolean {
        val (_, out) = ShellHelper.runAsRootStreaming("[ -e ${quote(path)} ] && echo yes || echo no") { }
        return out.trim() == "yes"
    }

    fun read(path: String): String {
        val (_, out) = ShellHelper.runAsRootStreaming("cat ${quote(path)} 2>/dev/null") { }
        return out
    }

    fun size(path: String): Long {
        val (_, out) = ShellHelper.runAsRootStreaming("stat -c %s ${quote(path)} 2>/dev/null || echo 0") { }
        return out.trim().toLongOrNull() ?: 0L
    }

    fun env(name: String): String = env[name].orEmpty()

    fun log(msg: String) {
        msg.split('\n').forEach { emit(it) }
    }

    fun sleep(ms: Int) {
        try {
            Thread.sleep(ms.toLong())
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw RuntimeException("Script interrupted")
        }
    }
}

private class HostFunction(
    scope: Scriptable,
    private val fnName: String,
    private val arity: Int,
    private val body: (Array<Any?>) -> Any?
) : BaseFunction(scope, ScriptableObject.getFunctionPrototype(scope)) {
    override fun getFunctionName(): String = fnName
    override fun getArity(): Int = arity
    override fun call(cx: RhinoContext, scope: Scriptable, thisObj: Scriptable?, args: Array<Any?>): Any? = body(args)
}

private fun argString(args: Array<Any?>, index: Int): String {
    val value = args.getOrNull(index) ?: return ""
    return if (value is CharSequence) value.toString() else RhinoContext.toString(value)
}

private fun argInt(args: Array<Any?>, index: Int): Int {
    val value = args.getOrNull(index) ?: return 0
    return when (value) {
        is Number -> value.toInt()
        else -> RhinoContext.toString(value).trim().toDoubleOrNull()?.toInt() ?: 0
    }
}

private fun buildXfObject(cx: RhinoContext, scope: Scriptable, host: ScriptHost): ScriptableObject {
    val xf = cx.newObject(scope) as ScriptableObject
    fun fn(name: String, arity: Int, body: (Array<Any?>) -> Any?) {
        ScriptableObject.putProperty(xf, name, HostFunction(scope, name, arity, body))
    }
    fn("sh", 1) { host.sh(argString(it, 0)) }
    fn("shell", 1) { host.shell(argString(it, 0)) }
    fn("run", 1) { host.run(argString(it, 0)) }
    fn("check", 1) { host.check(argString(it, 0)) }
    fn("prop", 1) { host.prop(argString(it, 0)) }
    fn("slot", 0) { host.slot() }
    fn("partition", 1) { host.partition(argString(it, 0)) }
    fn("sha256", 1) { host.sha256(argString(it, 0)) }
    fn("exists", 1) { host.exists(argString(it, 0)) }
    fn("read", 1) { host.read(argString(it, 0)) }
    fn("size", 1) { host.size(argString(it, 0)) }
    fn("quote", 1) { host.quote(argString(it, 0)) }
    fn("env", 1) { host.env(argString(it, 0)) }
    fn("log", 1) { host.log(argString(it, 0)); Undefined.instance }
    fn("sleep", 1) { host.sleep(argInt(it, 0)); Undefined.instance }
    return xf
}

private object ScriptContextFactory : ContextFactory() {
    private const val TIMEOUT_MS = 120_000L
    private val deadline = ThreadLocal<Long>()

    @Suppress("DEPRECATION")
    fun <T> withTimeout(timeoutMs: Long = TIMEOUT_MS, block: (RhinoContext) -> T): T {
        deadline.set(System.currentTimeMillis() + timeoutMs)
        val cx = enterContext()
        try {
            return block(cx)
        } finally {
            exit()
            deadline.remove()
        }
    }

    override fun makeContext(): RhinoContext {
        val cx = super.makeContext()
        cx.setOptimizationLevel(-1)
        cx.setLanguageVersion(RhinoContext.VERSION_ES6)
        cx.setInstructionObserverThreshold(10000)
        cx.setMaximumInterpreterStackDepth(512)
        cx.setClassShutter(ClassShutter { false })
        return cx
    }

    override fun observeInstructionCount(cx: RhinoContext, instructionCount: Int) {
        val limit = deadline.get()
        if (limit != null && System.currentTimeMillis() > limit) {
            throw EvaluatorException("Script timed out after 120 seconds")
        }
        if (Thread.currentThread().isInterrupted) {
            throw EvaluatorException("Script interrupted")
        }
    }
}

object ScriptRunner {

    val templates = listOf(
        ScriptTemplate(
            "Check Slot & Partitions",
            "Print active slot and available partitions using JavaScript",
            """
            // JavaScript automation uses the xf helper object.
            xf.log("SLOT=" + xf.slot());
            xf.log("PART_DIR=" + PART_DIR);
            xf.sh("ls -l " + xf.quote(PART_DIR) + " | head -n 40");
            """.trimIndent()
        ),
        ScriptTemplate(
            "Backup Boot to SDCard",
            "Copy current boot partition with JavaScript error handling",
            """
            var out = "/sdcard/XFLasher_manual_boot.img";
            var boot = xf.partition("boot");
            xf.log("Boot block: " + boot);
            var code = xf.run("dd if=" + xf.quote(boot) + " of=" + xf.quote(out) + " bs=4096 2>&1; sync");
            xf.log(code === 0 ? "Backup selesai" : "Backup gagal (kode " + code + ")");
            """.trimIndent()
        ),
        ScriptTemplate(
            "Check Verity & Encryption",
            "Read AVB/verity/encryption properties with a JavaScript loop",
            """
            var keys = [
              "ro.boot.veritymode",
              "ro.boot.verifiedbootstate",
              "ro.boot.flash.locked",
              "ro.crypto.state",
              "ro.crypto.type"
            ];
            for (var i = 0; i < keys.length; i++) {
              var k = keys[i];
              xf.log(k + "=" + xf.prop(k));
            }
            """.trimIndent()
        ),
        ScriptTemplate(
            "Restorecon Userdata/Data",
            "Run restorecon on /data and /metadata and inspect both exit codes",
            """
            var data = xf.run("restorecon -R /data 2>/dev/null");
            var meta = xf.run("restorecon -R /metadata 2>/dev/null");
            xf.log("restorecon selesai (data=" + data + ", metadata=" + meta + ")");
            """.trimIndent()
        )
    )

    fun run(context: Context, script: String, onLine: (String) -> Unit): Pair<Int, String> {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val logDir = File("/storage/emulated/0/XFLasher_logs")
        val logFile = File(logDir, "script_$stamp.log")
        try {
            logDir.mkdirs()
            logFile.writeText("")
        } catch (_: Exception) {
        }

        val log = StringBuilder()
        val lock = Any()
        fun emit(line: String) {
            synchronized(lock) { log.append(line).append('\n') }
            onLine(line)
            try { logFile.appendText(line + "\n") } catch (_: Exception) {
            }
        }

        val partDir = ShellHelper.getPartitionDir()
        val slot = ShellHelper.getSlotSuffix().removePrefix("_")
        val tmpDir = "/data/local/tmp/xflasher_script"
        val env = linkedMapOf(
            "SLOT" to slot,
            "PART_DIR" to partDir,
            "LOG_FILE" to logFile.absolutePath,
            "TMP_DIR" to tmpDir,
            "SU" to "1"
        )
        for (p in listOf("boot", "init_boot", "vendor_boot", "recovery", "vbmeta", "dtbo", "modem")) {
            val (_, block) = FlashManager.resolveTargetPartition(p)
            env["BLOCK_$p"] = block
        }
        ShellHelper.runAsRoot("mkdir -p ${shellQuote(tmpDir)}")
        ShellHelper.runAsRoot("mkdir -p /storage/emulated/0/XFLasher_logs")

        emit(Lang.t("Running JavaScript script...", "Menjalankan skrip JavaScript..."))
        val host = ScriptHost(env, ::emit)
        val result = ScriptContextFactory.withTimeout { cx ->
            val scope = cx.initStandardObjects()
            env.forEach { (key, value) -> ScriptableObject.putProperty(scope, key, value) }
            ScriptableObject.putProperty(scope, "xf", buildXfObject(cx, scope, host))
            try {
                cx.evaluateString(scope, script, "xflasher_script.js", 1, null)
                0
            } catch (e: RhinoException) {
                emit("ERROR: ${e.details()}")
                if (e.lineNumber() > 0) emit("    at line ${e.lineNumber()}")
                1
            } catch (t: Throwable) {
                emit("ERROR: ${t.message ?: t.javaClass.simpleName}")
                1
            }
        }
        if (result == 0) {
            emit(Lang.t("JavaScript finished", "JavaScript selesai"))
        }
        return Pair(result, log.toString())
    }
}
