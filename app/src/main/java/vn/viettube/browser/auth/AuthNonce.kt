package vn.viettube.browser.auth

import java.security.SecureRandom
import java.util.Base64

/** Nonce ngẫu nhiên mật mã (256 bit, base64url) để chống phát lại ID token. */
object AuthNonce {
    private val random = SecureRandom()

    fun generate(byteCount: Int = 32): String {
        require(byteCount >= 16) { "nonce quá ngắn" }
        val bytes = ByteArray(byteCount)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}
