package vn.viettube.browser.engine

data class PlaybackInfo(
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelKey: String,
    val channelUrl: String,
    val durationMs: Long,
    val positionMs: Long,
    val playing: Boolean,
    val ended: Boolean,
    val isLive: Boolean,
    val isShort: Boolean,
    val adShowing: Boolean
)
