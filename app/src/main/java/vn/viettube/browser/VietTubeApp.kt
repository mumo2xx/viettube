package vn.viettube.browser

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import vn.viettube.browser.data.LibraryPrefs
import vn.viettube.browser.data.SettingsStore
import vn.viettube.browser.auth.AuthFailure
import vn.viettube.browser.auth.AuthRepository
import vn.viettube.browser.auth.GoogleIdentity
import vn.viettube.browser.auth.GoogleIdTokenVerifiers
import vn.viettube.browser.auth.GoogleTokenVerifier
import vn.viettube.browser.auth.GoogleTokenVerifierImpl
import vn.viettube.browser.auth.TokenVerificationException
import vn.viettube.browser.data.auth.AndroidKeystoreSessionSigner
import vn.viettube.browser.data.auth.DataStoreAuthSessionStore
import vn.viettube.browser.data.auth.RoomAuthUserStore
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
    lateinit var authRepo: AuthRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        prefs = SettingsStore(this)
        libraryPrefs = LibraryPrefs(this)
        val database = LibraryDatabase.get(this)
        libraryRepo = LibraryRepository(database)
        authRepo = AuthRepository(
            verifier = tokenVerifier(BuildConfig.GOOGLE_WEB_CLIENT_ID),
            users = RoomAuthUserStore(database.authDao()),
            sessions = DataStoreAuthSessionStore(this, AndroidKeystoreSessionSigner())
        )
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

    private fun tokenVerifier(webClientId: String): GoogleTokenVerifier {
        if (webClientId.isBlank()) {
            return object : GoogleTokenVerifier {
                override suspend fun verify(idToken: String, expectedNonce: String): GoogleIdentity {
                    throw TokenVerificationException(AuthFailure.NOT_CONFIGURED)
                }
            }
        }
        return GoogleTokenVerifierImpl(GoogleIdTokenVerifiers.create(webClientId))
    }
}
