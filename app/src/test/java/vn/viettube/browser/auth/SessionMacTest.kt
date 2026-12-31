package vn.viettube.browser.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.spec.SecretKeySpec

class SessionMacTest {

    private val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "HmacSHA256")
    private val otherKey = SecretKeySpec(ByteArray(32) { (it + 1).toByte() }, "HmacSHA256")
    private val session = AuthSession(googleSub = "sub-abc", issuedAt = 1_700_000_000_000L)

    @Test
    fun signatureVerifiesForUnchangedSession() {
        val data = SessionMac.canonical(session)
        val signature = SessionMac.sign(data, key)

        assertTrue(SessionMac.verify(data, signature, key))
        assertFalse(SessionMac.verify(data, signature, otherKey))
    }

    @Test
    fun tamperingWithSubjectOrTimestampInvalidatesSignature() {
        val data = SessionMac.canonical(session)
        val signature = SessionMac.sign(data, key)

        assertFalse(SessionMac.verify(SessionMac.canonical(session.copy(googleSub = "sub-attacker")), signature, key))
        assertFalse(SessionMac.verify(SessionMac.canonical(session.copy(issuedAt = session.issuedAt + 1)), signature, key))
        assertFalse(SessionMac.verify(data, signature.dropLast(1) + "A", key))
    }
}
