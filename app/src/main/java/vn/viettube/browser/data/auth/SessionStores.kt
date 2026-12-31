package vn.viettube.browser.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.viettube.browser.auth.AuthSession
import vn.viettube.browser.auth.AuthSessionStore
import vn.viettube.browser.auth.SessionMac
import vn.viettube.browser.auth.SessionSigner
import java.io.File
import java.io.IOException
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Khoá HMAC nằm trong Android Keystore (không xuất được). Phiên trong DataStore được ký
 * HMAC-SHA256; giá trị bị sửa hoặc thiếu chữ ký bị coi như chưa đăng nhập.
 */
class AndroidKeystoreSessionSigner(
    private val alias: String = "viettube_session_hmac_v1"
) : SessionSigner {

    @Volatile
    private var cached: SecretKey? = null

    override fun sign(data: String): String = SessionMac.sign(data, key())

    override fun verify(data: String, signature: String): Boolean {
        return try {
            SessionMac.verify(data, signature, key())
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    private fun key(): SecretKey {
        cached?.let { return it }
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = (keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.secretKey
        val key = existing ?: KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
            "AndroidKeyStore"
        ).apply {
            init(
                KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                )
                    .setKeySize(256)
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .build()
            )
        }.generateKey()
        cached = key
        return key
    }
}

/**
 * Phiên đăng nhập lưu trong noBackupFilesDir (không vào Auto Backup / JSON backup).
 * Chỉ lưu sub, issuedAt và chữ ký HMAC — tuyệt đối không lưu ID token.
 */
class DataStoreAuthSessionStore(
    context: Context,
    private val signer: SessionSigner
) : AuthSessionStore {

    private object Keys {
        val SUBJECT = stringPreferencesKey("google_sub")
        val ISSUED_AT = longPreferencesKey("issued_at")
        val SIGNATURE = stringPreferencesKey("signature")
    }

    private val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = {
            File(context.applicationContext.noBackupFilesDir, "viettube_auth.preferences_pb")
        }
    )

    override val session: Flow<AuthSession?> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { p ->
            val subject = p[Keys.SUBJECT]
            val issuedAt = p[Keys.ISSUED_AT]
            val signature = p[Keys.SIGNATURE]
            if (subject.isNullOrBlank() || issuedAt == null || issuedAt <= 0L || signature.isNullOrBlank()) {
                return@map null
            }
            val s = AuthSession(subject, issuedAt)
            if (!signer.verify(SessionMac.canonical(s), signature)) return@map null
            s
        }
        .flowOn(Dispatchers.IO)

    override suspend fun save(session: AuthSession) {
        withContext(Dispatchers.IO) {
            val signature = signer.sign(SessionMac.canonical(session))
            dataStore.edit { p ->
                p[Keys.SUBJECT] = session.googleSub
                p[Keys.ISSUED_AT] = session.issuedAt
                p[Keys.SIGNATURE] = signature
            }
        }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) {
            dataStore.edit { it.clear() }
        }
    }
}
