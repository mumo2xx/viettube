package vn.viettube.browser

import android.app.Application
import vn.viettube.browser.data.SettingsStore
import vn.viettube.browser.diag.Diagnostics

class VietTubeApp : Application() {
    lateinit var prefs: SettingsStore
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = SettingsStore(this)
        Diagnostics.init(this)
        Diagnostics.setEnabledState(prefs.diagEnabled)
        Diagnostics.log("APP", "onCreate")
    }
}
