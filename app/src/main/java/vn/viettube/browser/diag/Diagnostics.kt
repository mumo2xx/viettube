package vn.viettube.browser.diag

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Nhật ký chẩn đoán cục bộ. Không ghi cookie, mật khẩu, token hay query string. */
object Diagnostics {
    private const val MAX_LINES = 500
    private const val MAX_FILE_BYTES = 200 * 1024L
    const val FILE_NAME = "VietTube_Debug_Log.txt"

    private val lines = ArrayDeque<String>()
    private val fmt = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    @Volatile
    private var file: File? = null

    @Volatile
    private var appContext: Context? = null

    @Volatile
    var enabled: Boolean = false

    fun init(ctx: Context) {
        appContext = ctx.applicationContext
        if (file == null) {
            file = File(ctx.applicationContext.filesDir, "diag.log")
        }
    }

    fun setEnabledState(v: Boolean) {
        enabled = v
    }

    @Synchronized
    fun log(tag: String, msg: String) {
        if (!enabled && tag != "ERR" && tag != "CRASH") return
        val line = fmt.format(Date()) + " [" + tag + "] " + sanitize(msg)
        lines.addLast(line)
        while (lines.size > MAX_LINES) lines.removeFirst()
        val f = file
        if (f != null) {
            try {
                if (f.exists() && f.length() > MAX_FILE_BYTES) {
                    val old = f.readText()
                    f.writeText(old.substring(old.length / 2))
                }
                f.appendText(line + "\n")
            } catch (_: Exception) {
            }
        }
    }

    @Synchronized
    fun dump(): String = lines.joinToString("\n")

    @Synchronized
    fun clear() {
        lines.clear()
        try {
            file?.delete()
        } catch (_: Exception) {
        }
    }

    private fun header(ctx: Context): String {
        val sb = StringBuilder()
        sb.append("VietTube diagnostics\n")
        try {
            val pm = ctx.packageManager
            val pi = pm.getPackageInfo(ctx.packageName, 0)
            sb.append("app=" + pi.versionName + " (" + (if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()) + ")\n")
        } catch (_: Exception) {
        }
        sb.append("android=" + Build.VERSION.RELEASE + " sdk=" + Build.VERSION.SDK_INT + "\n")
        try {
            val wp = android.webkit.WebView.getCurrentWebViewPackage()
            if (wp != null) sb.append("webview=" + wp.packageName + " " + wp.versionName + "\n")
        } catch (_: Exception) {
        }
        try {
            val rt = Runtime.getRuntime()
            sb.append("mem=used " + (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024) + "MB / total " + rt.totalMemory() / (1024 * 1024) + "MB\n")
        } catch (_: Exception) {
        }
        sb.append("----\n")
        return sb.toString()
    }

    /** Xuất file TXT ra vùng lưu trữ ngoài của app (Android/data/<package>/files/VietTube_Debug_Log.txt). */
    @Synchronized
    fun exportText(): String {
        val ctx = appContext
        val body = dump()
        val text = if (ctx != null) header(ctx) + body else "VietTube diagnostics\n" + body
        if (ctx != null) {
            try {
                val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
                File(dir, FILE_NAME).writeText(text)
            } catch (_: Exception) {
            }
        }
        return text
    }

    private fun sanitize(s: String): String = s.replace(Regex("\\?[^\\s]+"), "").take(300)
}
