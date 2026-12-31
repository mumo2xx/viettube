package vn.viettube.browser.auth

import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier
import com.google.api.client.http.HttpTransport
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.JsonFactory
import com.google.api.client.json.gson.GsonFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Tạo GoogleIdTokenVerifier (thư viện chính thức của Google). Việc xác minh chữ ký,
 * issuer, audience và thời hạn do thư viện thực hiện; các kiểm tra claim bổ sung
 * (nonce, email_verified, sub/email) nằm ở [GoogleTokenVerifierImpl].
 */
object GoogleIdTokenVerifiers {
    private val ISSUERS = listOf("accounts.google.com", "https://accounts.google.com")

    fun create(
        webClientId: String,
        transport: HttpTransport = NetHttpTransport(),
        jsonFactory: JsonFactory = GsonFactory.getDefaultInstance()
    ): GoogleIdTokenVerifier {
        require(webClientId.isNotBlank()) { "GOOGLE_WEB_CLIENT_ID trống" }
        return GoogleIdTokenVerifier.Builder(transport, jsonFactory)
            .setAudience(listOf(webClientId))
            .setIssuers(ISSUERS)
            .build()
    }
}

/**
 * Xác minh ID token do Credential Manager trả về. Không dùng dữ liệu hồ sơ hiển thị
 * trên màn hình chọn tài khoản (GoogleIdTokenCredential.displayName/email) — chỉ dùng
 * claim đã được xác minh từ token.
 */
class GoogleTokenVerifierImpl(
    private val verifier: GoogleIdTokenVerifier
) : GoogleTokenVerifier {

    override suspend fun verify(idToken: String, expectedNonce: String): GoogleIdentity =
        withContext(Dispatchers.IO) {
            if (idToken.isBlank() || expectedNonce.isBlank()) {
                throw TokenVerificationException(AuthFailure.TOKEN_INVALID)
            }
            val token = try {
                verifier.verify(idToken)
            } catch (e: IOException) {
                throw TokenVerificationException(AuthFailure.NETWORK_ERROR, e)
            } catch (e: Exception) {
                throw TokenVerificationException(AuthFailure.TOKEN_INVALID, e)
            } ?: throw TokenVerificationException(AuthFailure.TOKEN_INVALID)

            val payload = token.payload
            val subject = payload.subject?.trim().orEmpty()
            val email = payload.email?.trim().orEmpty()
            if (subject.isEmpty() || email.isEmpty()) {
                throw TokenVerificationException(AuthFailure.TOKEN_INVALID)
            }
            if (payload.emailVerified != true) {
                throw TokenVerificationException(AuthFailure.EMAIL_UNVERIFIED)
            }
            val nonce = payload.get("nonce") as? String
            if (nonce == null || nonce != expectedNonce) {
                throw TokenVerificationException(AuthFailure.TOKEN_INVALID)
            }
            val name = (payload.get("name") as? String)?.trim().orEmpty()
            val avatar = (payload.get("picture") as? String)?.trim().orEmpty()
            GoogleIdentity(
                subject = subject,
                email = email,
                emailVerified = true,
                name = name.take(200),
                avatarUrl = avatar.take(2048)
            )
        }
}
