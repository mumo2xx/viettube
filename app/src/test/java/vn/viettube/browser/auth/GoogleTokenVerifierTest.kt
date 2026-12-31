package vn.viettube.browser.auth

import com.google.api.client.json.gson.GsonFactory
import com.google.api.client.http.LowLevelHttpResponse
import com.google.api.client.testing.http.MockHttpTransport
import com.google.api.client.testing.http.MockLowLevelHttpRequest
import com.google.api.client.testing.http.MockLowLevelHttpResponse
import com.google.gson.Gson
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.fail
import org.junit.Test
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import java.io.IOException

/**
 * Kiểm thử xác minh ID token thật bằng GoogleIdTokenVerifier (thư viện chính thức) với
 * "https://www.googleapis.com/oauth2/v1/certs" được thay bằng transport giả trả về chứng chỉ
 * tự ký trong bộ test. Không gọi mạng, không dùng tài khoản Google thật.
 */
class GoogleTokenVerifierTest {

    private val clientId = "test-web-client.apps.googleusercontent.com"
    private val expectedNonce = "expected-nonce-123"

    private fun resource(name: String): String =
        checkNotNull(javaClass.getResourceAsStream(name)) { "Thiếu test resource $name" }
            .bufferedReader().use { it.readText() }

    private val privateKey: PrivateKey by lazy {
        val pem = resource("/auth/test_key.pem")
        val body = pem.substringAfter("-----BEGIN PRIVATE KEY-----")
            .substringBefore("-----END PRIVATE KEY-----")
            .replace(Regex("\\s"), "")
        val spec = PKCS8EncodedKeySpec(Base64.getDecoder().decode(body))
        KeyFactory.getInstance("RSA").generatePrivate(spec)
    }

    private fun verifier(): GoogleTokenVerifier {
        val certPem = resource("/auth/test_cert.pem")
        // Endpoint certs cũ của Google trả về JSON dạng map kid -> PEM, không phải JWKS có "keys".
        val certsJson = Gson().toJson(mapOf("viettube-test" to certPem))
        val transport = MockHttpTransport.Builder()
            .setLowLevelHttpResponse(
                MockLowLevelHttpResponse()
                    .setContent(certsJson)
                    .setContentType("application/json")
                    .addHeader("Cache-Control", "public, max-age=3600")
            )
            .build()
        return GoogleTokenVerifierImpl(
            GoogleIdTokenVerifiers.create(clientId, transport, GsonFactory.getDefaultInstance())
        )
    }

    private fun nowSeconds(): Long = System.currentTimeMillis() / 1000L

    private fun defaultPayload(): MutableMap<String, Any?> {
        val now = nowSeconds()
        return linkedMapOf(
            "iss" to "https://accounts.google.com",
            "aud" to clientId,
            "sub" to "sub-1",
            "email" to "an@example.com",
            "email_verified" to true,
            "name" to "An",
            "picture" to "https://example.com/avatar.png",
            "nonce" to expectedNonce,
            "iat" to now,
            "exp" to now + 3600
        )
    }

    private fun token(
        payload: Map<String, Any?>,
        key: PrivateKey = privateKey
    ): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString(
            Gson().toJson(mapOf("alg" to "RS256", "kid" to "viettube-test", "typ" to "JWT"))
                .toByteArray(Charsets.UTF_8)
        )
        val body = encoder.encodeToString(
            Gson().toJson(payload).toByteArray(Charsets.UTF_8)
        )
        val signingInput = header + "." + body
        val signature = Signature.getInstance("SHA256withRSA").run {
            initSign(key)
            update(signingInput.toByteArray(Charsets.US_ASCII))
            sign()
        }
        return signingInput + "." + encoder.encodeToString(signature)
    }

    private suspend fun expectFailure(expected: AuthFailure, idToken: String) {
        try {
            verifier().verify(idToken, expectedNonce)
            fail("Mong đợi TokenVerificationException($expected)")
        } catch (e: TokenVerificationException) {
            assertEquals(expected, e.failure)
        }
    }

    @Test
    fun validGoogleIdTokenReturnsVerifiedClaims() = runTest {
        val identity = verifier().verify(token(defaultPayload()), expectedNonce)

        assertEquals("sub-1", identity.subject)
        assertEquals("an@example.com", identity.email)
        assertEquals(true, identity.emailVerified)
        assertEquals("An", identity.name)
        assertEquals("https://example.com/avatar.png", identity.avatarUrl)
    }

    @Test
    fun wrongAudienceIsRejected() = runTest {
        val p = defaultPayload().apply { put("aud", "someone-else.apps.googleusercontent.com") }
        expectFailure(AuthFailure.TOKEN_INVALID, token(p))
    }

    @Test
    fun wrongIssuerIsRejected() = runTest {
        val p = defaultPayload().apply { put("iss", "https://evil.example") }
        expectFailure(AuthFailure.TOKEN_INVALID, token(p))
    }

    @Test
    fun expiredTokenIsRejected() = runTest {
        val now = nowSeconds()
        val p = defaultPayload().apply {
            put("iat", now - 7200)
            put("exp", now - 3600)
        }
        expectFailure(AuthFailure.TOKEN_INVALID, token(p))
    }

    @Test
    fun tokenSignedByAnotherKeyIsRejected() = runTest {
        val otherKey = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
            .generateKeyPair().private
        expectFailure(AuthFailure.TOKEN_INVALID, token(defaultPayload(), otherKey))
    }

    @Test
    fun unverifiedEmailIsRejected() = runTest {
        val p = defaultPayload().apply { put("email_verified", false) }
        expectFailure(AuthFailure.EMAIL_UNVERIFIED, token(p))
    }

    @Test
    fun mismatchedNonceIsRejected() = runTest {
        val p = defaultPayload().apply { put("nonce", "another-nonce") }
        expectFailure(AuthFailure.TOKEN_INVALID, token(p))
    }

    @Test
    fun missingNonceIsRejected() = runTest {
        val p = defaultPayload().apply { remove("nonce") }
        expectFailure(AuthFailure.TOKEN_INVALID, token(p))
    }

    @Test
    fun missingSubjectOrEmailIsRejected() = runTest {
        expectFailure(AuthFailure.TOKEN_INVALID, token(defaultPayload().apply { put("sub", "") }))
        expectFailure(AuthFailure.TOKEN_INVALID, token(defaultPayload().apply { put("email", "") }))
    }

    @Test
    fun malformedTokenIsRejected() = runTest {
        expectFailure(AuthFailure.TOKEN_INVALID, "not-a-jwt")
    }

    @Test
    fun resultIsNotNullForValidToken() = runTest {
        assertNotNull(verifier().verify(token(defaultPayload()), expectedNonce))
    }

    @Test
    fun certificateFetchFailureIsReportedAsNetworkError() = runTest {
        val failingRequest = object : MockLowLevelHttpRequest() {
            override fun execute(): LowLevelHttpResponse = throw IOException("offline")
        }
        val transport = MockHttpTransport.Builder()
            .setLowLevelHttpRequest(failingRequest)
            .build()
        val verifier = GoogleTokenVerifierImpl(
            GoogleIdTokenVerifiers.create(clientId, transport, GsonFactory.getDefaultInstance())
        )
        try {
            verifier.verify(token(defaultPayload()), expectedNonce)
            fail("Mong đợi TokenVerificationException(NETWORK_ERROR)")
        } catch (e: TokenVerificationException) {
            assertEquals(AuthFailure.NETWORK_ERROR, e.failure)
        }
    }
}
