package vn.viettube.browser.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.CancellationException

/**
 * Lấy ID token từ Credential Manager (Google Identity). Không dùng GoogleSignIn API cũ.
 * Luồng OAuth (throttling, PKCE/state, đồng thuận) do Credential Manager/Google Play Services
 * đảm nhiệm; ứng dụng không có redirect URI hay client secret.
 */
class CredentialManagerGoogleIdTokenSource(
    private val context: Context,
    private val webClientId: String
) : GoogleCredentialSource {

    override suspend fun requestIdToken(nonce: String): String {
        if (webClientId.isBlank()) throw AuthException(AuthFailure.NOT_CONFIGURED)
        if (nonce.isBlank()) throw AuthException(AuthFailure.TOKEN_INVALID)

        val option = GetGoogleIdOption.Builder()
            .setServerClientId(webClientId)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .setNonce(nonce)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        val response = try {
            CredentialManager.create(context).getCredential(context = context, request = request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            throw AuthException(AuthFailure.CANCELLED, e)
        } catch (e: NoCredentialException) {
            throw AuthException(AuthFailure.NO_CREDENTIAL, e)
        } catch (e: GetCredentialProviderConfigurationException) {
            throw AuthException(AuthFailure.PROVIDER_UNAVAILABLE, e)
        } catch (e: GetCredentialUnsupportedException) {
            throw AuthException(AuthFailure.PROVIDER_UNAVAILABLE, e)
        } catch (e: GetCredentialInterruptedException) {
            throw AuthException(AuthFailure.INTERRUPTED, e)
        } catch (e: GetCredentialException) {
            throw AuthException(AuthFailure.UNKNOWN, e)
        } catch (e: Exception) {
            throw AuthException(AuthFailure.UNKNOWN, e)
        }

        val credential = response.credential
        if (credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            throw AuthException(AuthFailure.TOKEN_INVALID)
        }
        return try {
            GoogleIdTokenCredential.createFrom(credential.data).idToken
        } catch (e: GoogleIdTokenParsingException) {
            throw AuthException(AuthFailure.TOKEN_INVALID, e)
        } catch (e: Exception) {
            throw AuthException(AuthFailure.TOKEN_INVALID, e)
        }
    }

    /** Xoá trạng thái đăng nhập Google đã lưu trong Credential Manager (không đụng cookie YouTube). */
    suspend fun clearCredentialState() {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Đăng xuất cục bộ vẫn thành công dù nhà cung cấp không xoá được trạng thái.
        }
    }
}
