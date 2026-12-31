package vn.viettube.browser.util

/** Tiện ích URL YouTube thuần Kotlin (có unit test JVM). */
object YtUrl {

    fun videoId(url: String): String? {
        val u = url.trim()
        if (u.isEmpty()) return null
        Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(u)?.let { return it.groupValues[1] }
        Regex("(?:youtu\\.be/|/shorts/|/live/|/embed/)([A-Za-z0-9_-]{6,})").find(u)?.let { return it.groupValues[1] }
        return null
    }

    fun watchUrl(id: String): String = "https://m.youtube.com/watch?v=" + id

    fun shareUrlWithTime(id: String, seconds: Long): String = "https://youtu.be/" + id + "?t=" + seconds.coerceAtLeast(0L) + "s"

    fun hasTimestampParam(url: String): Boolean = Regex("[?&]t=\\d+").containsMatchIn(url)

    fun isVideoUrl(url: String): Boolean = videoId(url) != null
}
