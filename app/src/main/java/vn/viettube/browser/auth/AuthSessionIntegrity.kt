package vn.viettube.browser.auth

import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.SecretKey

/** Ký HMAC-SHA256 cho phiên cục bộ; dùng khoá không xuất được trong Android Keystore. */
interface SessionSigner {
    fun sign(data: String): String
    fun verify(data: String, signature: String): Boolean
}

object SessionMac {
    fun canonical(session: AuthSession): String = "v1|" + session.googleSub + "|" + session.issuedAt

    fun sign(data: String, key: SecretKey): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(key)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(data.toByteArray(Charsets.UTF_8)))
    }

    fun verify(data: String, signature: String, key: SecretKey): Boolean {
        val expected = sign(data, key).toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(expected, signature.toByteArray(Charsets.UTF_8))
    }
}
