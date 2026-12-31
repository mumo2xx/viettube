package vn.viettube.browser

import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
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

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> engine.forcePlay()
                Intent.ACTION_SCREEN_ON -> engine.onResume()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        engine = WebViewEngine(this, object : WebViewEngine.Listener {
            override fun onPageStarted(url: String) = vm.onPageStarted(url)
            override fun onPageFinished(url: String) = vm.onPageFinished(url)
            override fun onProgress(progress: Int) = vm.onProgress(progress)
            override fun onTitle(title: String) = vm.onTitle(title)
            override fun onMediaState(playing: Boolean, title: String) = vm.onMediaState(playing, title)
            override fun onError(message: String) = vm.onError(message)
            override fun onShowFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) = showFullscreen(view, callback)
            override fun onHideFullscreen() = hideFullscreen()
            override fun onRendererGone() {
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
            }
            ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 2001)
            }
        }
    }

    private fun handleIntent(intent: Intent?) {
        val data = intent?.data
        if (intent?.action == Intent.ACTION_VIEW && data != null) {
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
        vm.setPipMode(isInPictureInPictureMode)
    }

    override fun onResume() {
        super.onResume()
        engine.onResume()
    }

    override fun onStop() {
        super.onStop()
        engine.onStop()
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        }
        vm.detachEngine()
        engine.destroy()
        PlaybackService.stop(this)
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        engine.onRequestPermissionsResult(requestCode, grantResults)
    }
}
