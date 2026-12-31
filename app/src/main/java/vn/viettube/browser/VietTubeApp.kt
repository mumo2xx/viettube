package vn.viettube.browser

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import vn.viettube.browser.data.LibraryPrefs
import vn.viettube.browser.data.SettingsStore
import vn.viettube.browser.data.library.LibraryDatabase
import vn.viettube.browser.data.library.LibraryRepository
import vn.viettube.browser.diag.Diagnostics
import vn.viettube.browser.util.YtUrl

class VietTubeApp : Application() {
    lateinit var prefs: SettingsStore
        private set
    lateinit var libraryPrefs: LibraryPrefs
        private set
    lateinit var libraryRepo: LibraryRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        prefs = SettingsStore(this)
        libraryPrefs = LibraryPrefs(this)
        libraryRepo = LibraryRepository(LibraryDatabase.get(this))
        Diagnostics.init(this)
        Diagnostics.setEnabledState(prefs.diagEnabled)
        Diagnostics.log("APP", "onCreate")
        // v1.3: nhập lịch sử cũ (SharedPreferences v1.2) vào Room nếu DB còn trống — không làm mất dữ liệu cũ.
        appScope.launch {
            try {
                val old = prefs.history().map { it.title to it.url }
                if (old.isNotEmpty()) {
                    val n = libraryRepo.importLegacyHistory(old) { url -> YtUrl.videoId(url) }
                    if (n > 0) Diagnostics.log("LIB", "legacy-history-imported " + n)
                }
            } catch (e: Exception) {
                Diagnostics.log("LIB", "legacy-import-error " + e.javaClass.simpleName)
            }
        }
    }
}
