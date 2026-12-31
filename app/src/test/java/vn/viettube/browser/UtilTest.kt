package vn.viettube.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.viettube.browser.util.TimeFormat
import vn.viettube.browser.util.YtUrl

class UtilTest {

    @Test
    fun spoken_minutes_seconds() {
        assertEquals("45 phút 20 giây", TimeFormat.spoken((45 * 60 + 20) * 1000L))
    }

    @Test
    fun spoken_hours_minutes_seconds() {
        assertEquals("1 giờ 2 phút 3 giây", TimeFormat.spoken((3600 + 120 + 3) * 1000L))
    }

    @Test
    fun clock_formats() {
        assertEquals("1:02:03", TimeFormat.clock(3_723_000L))
        assertEquals("45:20", TimeFormat.clock(2_720_000L))
    }

    @Test
    fun percent_calculation() {
        assertEquals(50, TimeFormat.percent(50_000L, 100_000L))
        assertEquals(0, TimeFormat.percent(10L, 0L))
        assertEquals(100, TimeFormat.percent(200_000L, 100_000L))
    }

    @Test
    fun video_id_parsing() {
        assertEquals("dQw4w9WgXcQ", YtUrl.videoId("https://m.youtube.com/watch?v=dQw4w9WgXcQ&t=3s"))
        assertEquals("abcdefghijk", YtUrl.videoId("https://youtu.be/abcdefghijk?t=10"))
        assertEquals("abcdefghijk", YtUrl.videoId("https://m.youtube.com/shorts/abcdefghijk"))
        assertEquals("abcdefghijk", YtUrl.videoId("https://www.youtube.com/live/abcdefghijk"))
    }

    @Test
    fun timestamp_param_detection() {
        assertTrue(YtUrl.hasTimestampParam("https://m.youtube.com/watch?v=abcdefghijk&t=12s"))
        assertFalse(YtUrl.hasTimestampParam("https://m.youtube.com/watch?v=abcdefghijk"))
    }

    @Test
    fun share_url_with_time() {
        assertEquals("https://youtu.be/abcdefghijk?t=42s", YtUrl.shareUrlWithTime("abcdefghijk", 42))
        assertEquals("https://youtu.be/abcdefghijk?t=0s", YtUrl.shareUrlWithTime("abcdefghijk", -5))
    }
}
