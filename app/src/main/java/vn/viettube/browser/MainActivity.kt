package vn.viettube.browser

import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.viettube.browser.diag.Diagnostics
import vn.viettube.browser.engine.PlaybackInfo
import vn.viettube.browser.engine.WebViewEngine
import vn.viettube.browser.media.PlaybackService
import vn.viettube.browser.ui.BrowserScreen
import vn.viettube.browser.ui.theme.VietTubeTheme
import vn.viettube.browser.vm.BrowserViewModel

class MainActivity : ComponentActivity() {

    private val vm: BrowserViewModel by viewModels()
    private lateinit var engine: WebViewEngine
    private var fullscreenView: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val keepAlive = Handler(Looper.getMainLooper())
    private val keepAliveTask = object : Runnable {
        override fun run() {
            keepAlive.postDelayed(this, 5000)
            try {
                engine.keepAlive()
            } catch (_: Exception) {
            }
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    Diagnostics.log("POWER", "SCREEN_OFF")
                    vm.onScreenOff()
                    if (vm.state.value.mediaPlaying) {
                        PlaybackService.start(this@MainActivity)
                    }
                    engine.forcePlay()
                }
                Intent.ACTION_SCREEN_ON -> {
                    Diagnostics.log("POWER", "SCREEN_ON")
                    engine.onResume()
                }
                Intent.ACTION_USER_PRESENT -> {
                    Diagnostics.log("POWER", "USER_PRESENT")
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Diagnostics.log("ACT", "onCreate")
        engine = WebViewEngine(this, object : WebViewEngine.Listener {
            override fun onPageStarted(url: String) = vm.onPageStarted(url)
            override fun onPageFinished(url: String) = vm.onPageFinished(url)
            override fun onProgress(progress: Int) = vm.onProgress(progress)
            override fun onTitle(title: String) = vm.onTitle(title)
            override fun onPlaybackInfo(info: PlaybackInfo) = vm.onPlaybackInfo(info)
            override fun onAuthState(signedIn: Boolean) = vm.onAuthState(signedIn)
            override fun onDiag(message: String) {}
            override fun onRecoverySignal(kind: String) = vm.onRecoverySignal(kind)
            override fun onError(message: String) = vm.onError(message)
            override fun onShowFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) = showFullscreen(view, callback)
            override fun onHideFullscreen() = hideFullscreen()
            override fun onRendererGone() {
                Diagnostics.log("ACT", "renderer gone -> recreate")
                recreate()
            }
        })

        vm.onExitFullscreen = { hideFullscreen() }
        vm.onEnterPip = { enterPip() }
        vm.onShare = { url ->
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, url)
            }
            try {
                startActivity(Intent.createChooser(send, "Chia sẻ liên kết"))
            } catch (_: Exception) {
            }
        }
        vm.onShareText = { text ->
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "VietTube - Nhật ký lỗi")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            try {
                startActivity(Intent.createChooser(send, "Xuất nhật ký lỗi"))
            } catch (_: Exception) {
            }
        }
        vm.onOpenExternal = { url ->
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: Exception) {
                Diagnostics.log("ACT", "open-external-error")
            }
        }

        setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            VietTubeTheme(themeMode = state.themeMode) {
                BrowserScreen(vm = vm, engine = engine)
            }
        }

        vm.attachEngine(engine)
        handleIntent(intent)

        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {
        }

        registerNetworkCallback()
        keepAlive.postDelayed(keepAliveTask, 5000)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 2001)
            }
        }
    }

    private fun registerNetworkCallback() {
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    Diagnostics.log("NET", "available")
                    runOnUiThread {
                        try {
                            engine.onResume()
                        } catch (_: Exception) {
                        }
                    }
                }

                override fun onLost(network: Network) {
                    Diagnostics.log("NET", "lost")
                }
            }
            cm.registerDefaultNetworkCallback(cb)
            networkCallback = cb
        } catch (_: Exception) {
        }
    }

    private fun handleIntent(intent: Intent?) {
        val data = intent?.data
        if (intent?.action == Intent.ACTION_VIEW && data != null) {
            Diagnostics.log("ACT", "open-link host=" + (data.host ?: ""))
            vm.navigate(data.toString())
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun showFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (fullscreenView != null) {
            callback.onCustomViewHidden()
            return
        }
        Diagnostics.log("ACT", "fullscreen enter")
        fullscreenView = view
        fullscreenCallback = callback
        try {
            val content = findViewById<ViewGroup>(android.R.id.content)
            content.addView(
                view,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        } catch (_: Exception) {
        }
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        vm.setFullscreen(true)
    }

    private fun hideFullscreen() {
        val v = fullscreenView ?: return
        Diagnostics.log("ACT", "fullscreen exit")
        try {
            (v.parent as? ViewGroup)?.removeView(v)
        } catch (_: Exception) {
        }
        fullscreenView = null
        try {
            fullscreenCallback?.onCustomViewHidden()
        } catch (_: Exception) {
        }
        fullscreenCallback = null
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        showSystemBars()
        vm.setFullscreen(false)
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun showSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
    }

    private fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                Diagnostics.log("ACT", "enter PiP")
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            } catch (_: Exception) {
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        Diagnostics.log("ACT", "PiP=" + isInPictureInPictureMode)
        vm.setPipMode(isInPictureInPictureMode)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        Diagnostics.log("ACT", "onUserLeaveHint")
    }

    override fun onStart() {
        super.onStart()
        Diagnostics.log("ACT", "onStart")
    }

    override fun onResume() {
        super.onResume()
        Diagnostics.log("ACT", "onResume")
        engine.onResume()
        keepAlive.removeCallbacks(keepAliveTask)
        keepAlive.postDelayed(keepAliveTask, 5000)
    }

    override fun onPause() {
        Diagnostics.log("ACT", "onPause")
        super.onPause()
    }

    override fun onStop() {
        Diagnostics.log("ACT", "onStop")
        super.onStop()
        vm.onAppBackground()
        engine.onStop()
    }

    override fun onDestroy() {
        Diagnostics.log("ACT", "onDestroy finishing=" + isFinishing)
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        }
        try {
            networkCallback?.let { (getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)?.unregisterNetworkCallback(it) }
        } catch (_: Exception) {
        }
        keepAlive.removeCallbacks(keepAliveTask)
        vm.detachEngine()
        engine.destroy()
        if (isFinishing) {
            PlaybackService.stop(this)
        }
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        engine.onRequestPermissionsResult(requestCode, grantResults)
    }
}
