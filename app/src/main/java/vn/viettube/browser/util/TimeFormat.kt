package vn.viettube.browser.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Các hàm định dạng thời gian thuần Kotlin (có unit test JVM). */
object TimeFormat {

    /** "45 phút 20 giây", "1 giờ 2 phút 3 giây", "20 giây". */
    fun spoken(ms: Long): String {
        val total = (ms.coerceAtLeast(0L) / 1000L).toInt()
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        val sb = StringBuilder()
        if (h > 0) sb.append(h).append(" giờ ")
        if (m > 0) sb.append(m).append(" phút ")
        if (s > 0 || sb.isEmpty()) sb.append(s).append(" giây")
        return sb.toString().trim()
    }

    /** "45:20" hoặc "1:02:03". */
    fun clock(ms: Long): String {
        val total = (ms.coerceAtLeast(0L) / 1000L).toInt()
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%d:%02d", m, s)
    }

    fun percent(positionMs: Long, durationMs: Long): Int {
        if (durationMs <= 0) return 0
        return ((positionMs.coerceIn(0L, durationMs) * 100) / durationMs).toInt().coerceIn(0, 100)
    }

    fun dateStamp(now: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))

    fun startOfDay(now: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = now
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    /** 0 = hôm nay, 1 = hôm qua, 2 = 7 ngày gần đây, 3 = 30 ngày gần đây, 4 = cũ hơn. */
    fun dayBucket(time: Long, now: Long): Int {
        val today = startOfDay(now)
        val day = 86_400_000L
        return when {
            time >= today -> 0
            time >= today - day -> 1
            time >= today - 7 * day -> 2
            time >= today - 30 * day -> 3
            else -> 4
        }
    }

    fun bucketLabel(bucket: Int): String = when (bucket) {
        0 -> "Hôm nay"
        1 -> "Hôm qua"
        2 -> "7 ngày gần đây"
        3 -> "30 ngày gần đây"
        else -> "Cũ hơn"
    }

    /** Khoảng [from, to) của từng nhóm thời gian để xóa lịch sử theo nhóm/ngày. */
    fun bucketRange(bucket: Int, now: Long): LongArray {
        val today = startOfDay(now)
        val day = 86_400_000L
        return when (bucket) {
            0 -> longArrayOf(today, now + 1)
            1 -> longArrayOf(today - day, today)
            2 -> longArrayOf(today - 7 * day, today - day)
            3 -> longArrayOf(today - 30 * day, today - 7 * day)
            else -> longArrayOf(0L, today - 30 * day)
        }
    }
}
