package vn.viettube.browser.diag

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Nhật ký chẩn đoán cục bộ. Không ghi cookie, mật khẩu, token hay query string. */
object Diagnostics {
    private const val MAX_LINES = 400
    private const val MAX_FILE_BYTES = 200 * 1024L
    private val lines = ArrayDeque<String>()
    private val fmt = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    @Volatile
    private var file: File? = null

    @Volatile
    private var appContext: Context? = null

    fun init(ctx: Context) {
        appContext = ctx.applicationContext
        if (file == null) {
            file = File(ctx.applicationContext.filesDir, "diag.log")
        }
    }

    @Synchronized
    fun log(tag: String, msg: String) {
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

    /** Xuất file TXT ra vùng lưu trữ ngoài của app (Android/data/<package>/files/) và trả nội dung. */
    @Synchronized
    fun exportText(): String {
        val text = "VietTube diagnostics\n" + dump()
        val ctx = appContext
        if (ctx != null) {
            try {
                val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
                File(dir, "viettube-diag.txt").writeText(text)
            } catch (_: Exception) {
            }
        }
        return text
    }

    private fun sanitize(s: String): String = s.replace(Regex("\\?[^\\s]+"), "").take(300)
}
