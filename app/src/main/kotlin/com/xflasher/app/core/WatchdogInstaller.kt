package com.xflasher.app.core

import android.content.Context
import com.xflasher.app.FlashManager
import com.xflasher.app.ShellHelper
import java.io.File

object WatchdogInstaller {
    private const val DIR = "/data/xflasher/watchdog"
    private const val SCRIPT_NAME = "xflasher_watchdog.sh"

    private val scriptContent = """
        #!/system/bin/sh
        (
        PENDING=$DIR/pending
        BACKUP=$DIR/boot.img
        TARGET_FILE=$DIR/target
        TIMEOUT_FILE=$DIR/timeout
        [ -f "${'$'}PENDING" ] || exit 0
        TIMEOUT=${'$'}(cat "${'$'}TIMEOUT_FILE" 2>/dev/null || echo 180)
        [ -z "${'$'}TIMEOUT" ] && TIMEOUT=180
        TARGET=${'$'}(cat "${'$'}TARGET_FILE" 2>/dev/null)
        i=0
        while [ ${'$'}i -lt "${'$'}TIMEOUT" ]; do
          if [ "${'$'}(getprop sys.boot_completed)" = "1" ]; then
            rm -f "${'$'}PENDING"
            exit 0
          fi
          sleep 2
          i=${'$'}((i + 2))
        done
        if [ -f "${'$'}BACKUP" ] && [ -n "${'$'}TARGET" ] && [ -b "${'$'}TARGET" ]; then
          dd if="${'$'}BACKUP" of="${'$'}TARGET" bs=4096 2>/dev/null
          sync
          rm -f "${'$'}PENDING"
          reboot
        fi
        ) &
        exit 0
    """.trimIndent()

    fun prepareWatchdog(context: Context, partitionBase: String, backupFile: File, timeoutSec: Int): Pair<Boolean, String> {
        if (!backupFile.exists() || backupFile.length() <= 0) return Pair(false, "Backup file invalid")
        val (_, targetBlock) = FlashManager.resolveTargetPartition(partitionBase)
        val cmd = """
            mkdir -p "$DIR"
            cp "${backupFile.absolutePath}" "$DIR/boot.img"
            echo "$targetBlock" > "$DIR/target"
            echo "$timeoutSec" > "$DIR/timeout"
            touch "$DIR/pending"
            cat > "/data/adb/service.d/$SCRIPT_NAME" <<'XEOF'
$scriptContent
XEOF
            chmod 755 "/data/adb/service.d/$SCRIPT_NAME"
            chmod 700 "$DIR"
            chmod 600 "$DIR"/* 2>/dev/null
            if [ -d /data/adb/ksu ]; then
              mkdir -p /data/adb/ksu/service.d
              cp "/data/adb/service.d/$SCRIPT_NAME" "/data/adb/ksu/service.d/$SCRIPT_NAME"
              chmod 755 "/data/adb/ksu/service.d/$SCRIPT_NAME"
            fi
            echo OK
        """.trimIndent()
        val (code, out) = ShellHelper.runAsRoot(cmd)
        return Pair(code == 0 && out.contains("OK"), out)
    }

    fun cancelWatchdog(): Pair<Int, String> = ShellHelper.runAsRoot("rm -f \"$DIR/pending\"")

    fun isActive(): Boolean {
        val (code, _) = ShellHelper.runAsRoot("[ -f \"$DIR/pending\" ] && echo ok")
        return code == 0
    }

    fun removeAll(): Pair<Int, String> {
        return ShellHelper.runAsRoot("rm -rf \"$DIR\" \"/data/adb/service.d/$SCRIPT_NAME\" \"/data/adb/ksu/service.d/$SCRIPT_NAME\"")
    }

    fun targetPath(): String? {
        val (code, out) = ShellHelper.runAsRoot("cat \"$DIR/target\" 2>/dev/null")
        return if (code == 0) out.trim().takeIf { it.isNotEmpty() } else null
    }

    fun backupPath(): String? {
        val (code, out) = ShellHelper.runAsRoot("ls \"$DIR/boot.img\" 2>/dev/null")
        return if (code == 0) out.trim().takeIf { it.isNotEmpty() } else null
    }
}