package vn.viettube.browser.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.libraryDataStore by preferencesDataStore(name = "viettube_library")

/** Cài đặt thư viện / ghi nhớ tiến trình / tiếp tục xem (DataStore Preferences). */
data class LibrarySettings(
    /** "ask" = luôn hỏi, "auto" = tự động tiếp tục, "never" = không tiếp tục. */
    val resumeMode: String = "ask",
    /** Số giây lùi lại khi tiếp tục (0, 3, 5 hoặc 10). */
    val rewindSeconds: Int = 5,
    val autoOpenLast: Boolean = false,
    val rememberProgress: Boolean = true,
    /** 0 = không giới hạn; 7 / 30 / 90 / 365 ngày. */
    val historyRetentionDays: Int = 0,
    val pauseHistory: Boolean = false,
    val announce: Boolean = true
)

class LibraryPrefs(private val context: Context) {

    private object Keys {
        val RESUME_MODE = stringPreferencesKey("resume_mode")
        val REWIND = intPreferencesKey("rewind_seconds")
        val AUTO_OPEN_LAST = booleanPreferencesKey("auto_open_last")
        val REMEMBER_PROGRESS = booleanPreferencesKey("remember_progress")
        val RETENTION_DAYS = intPreferencesKey("history_retention_days")
        val PAUSE_HISTORY = booleanPreferencesKey("pause_history")
        val ANNOUNCE = booleanPreferencesKey("announce")
    }

    val settings: Flow<LibrarySettings> = context.libraryDataStore.data.map { p ->
        LibrarySettings(
            resumeMode = p[Keys.RESUME_MODE] ?: "ask",
            rewindSeconds = p[Keys.REWIND] ?: 5,
            autoOpenLast = p[Keys.AUTO_OPEN_LAST] ?: false,
            rememberProgress = p[Keys.REMEMBER_PROGRESS] ?: true,
            historyRetentionDays = p[Keys.RETENTION_DAYS] ?: 0,
            pauseHistory = p[Keys.PAUSE_HISTORY] ?: false,
            announce = p[Keys.ANNOUNCE] ?: true
        )
    }

    suspend fun setResumeMode(v: String) {
        context.libraryDataStore.edit { it[Keys.RESUME_MODE] = if (v == "auto" || v == "never") v else "ask" }
    }

    suspend fun setRewindSeconds(v: Int) {
        context.libraryDataStore.edit { it[Keys.REWIND] = if (v in listOf(0, 3, 5, 10)) v else 5 }
    }

    suspend fun setAutoOpenLast(v: Boolean) {
        context.libraryDataStore.edit { it[Keys.AUTO_OPEN_LAST] = v }
    }

    suspend fun setRememberProgress(v: Boolean) {
        context.libraryDataStore.edit { it[Keys.REMEMBER_PROGRESS] = v }
    }

    suspend fun setHistoryRetentionDays(v: Int) {
        context.libraryDataStore.edit { it[Keys.RETENTION_DAYS] = if (v > 0) v else 0 }
    }

    suspend fun setPauseHistory(v: Boolean) {
        context.libraryDataStore.edit { it[Keys.PAUSE_HISTORY] = v }
    }

    suspend fun setAnnounce(v: Boolean) {
        context.libraryDataStore.edit { it[Keys.ANNOUNCE] = v }
    }

    /** Khôi phục cài đặt từ bản sao lưu (chuỗi key→value). */
    suspend fun restore(map: Map<String, String>) {
        context.libraryDataStore.edit { p ->
            map["resumeMode"]?.let { p[Keys.RESUME_MODE] = if (it == "auto" || it == "never") it else "ask" }
            map["rewindSeconds"]?.toIntOrNull()?.let { if (it in listOf(0, 3, 5, 10)) p[Keys.REWIND] = it }
            map["autoOpenLast"]?.toBooleanStrictOrNull()?.let { p[Keys.AUTO_OPEN_LAST] = it }
            map["rememberProgress"]?.toBooleanStrictOrNull()?.let { p[Keys.REMEMBER_PROGRESS] = it }
            map["historyRetentionDays"]?.toIntOrNull()?.let { p[Keys.RETENTION_DAYS] = if (it > 0) it else 0 }
            map["pauseHistory"]?.toBooleanStrictOrNull()?.let { p[Keys.PAUSE_HISTORY] = it }
            map["announce"]?.toBooleanStrictOrNull()?.let { p[Keys.ANNOUNCE] = it }
        }
    }
}
