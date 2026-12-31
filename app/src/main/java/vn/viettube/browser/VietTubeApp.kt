package vn.viettube.browser

import android.app.Application
import vn.viettube.browser.data.SettingsStore

class VietTubeApp : Application() {
    lateinit var prefs: SettingsStore
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = SettingsStore(this)
    }
}
