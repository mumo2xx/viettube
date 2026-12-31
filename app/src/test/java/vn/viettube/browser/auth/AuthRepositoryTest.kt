package vn.viettube.browser.auth

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthRepositoryTest {

    private class FakeUsers : AuthUserStore {
        val items = mutableListOf<AuthUser>()
        private var nextId = 1L

        override suspend fun findBySubject(subject: String): AuthUser? =
            items.firstOrNull { it.googleSub == subject }

        override suspend fun findByEmail(email: String): List<AuthUser> =
            items.filter { it.email.equals(email, ignoreCase = true) }

        override suspend fun insert(user: AuthUser): AuthUser {
            check(items.none { it.googleSub == user.googleSub }) { "sub trùng" }
            val saved = user.copy(id = nextId++)
            items += saved
            return saved
        }

        override suspend fun update(user: AuthUser): AuthUser {
            val index = items.indexOfFirst { it.googleSub == user.googleSub }
            check(index >= 0) { "không tìm thấy tài khoản" }
            items[index] = user
            return user
        }
    }

    private class FakeSessions : AuthSessionStore {
        private val flow = MutableStateFlow<AuthSession?>(null)
        override val session: Flow<AuthSession?> = flow
        val current: AuthSession? get() = flow.value

        override suspend fun save(session: AuthSession) {
            flow.value = session
        }

        override suspend fun clear() {
            flow.value = null
        }
    }

    private class Fixture {
        var now = 1_700_000_000_000L
        var identity = GoogleIdentity(
            subject = "sub-1",
            email = "An@Example.com",
            emailVerified = true,
            name = "An",
            avatarUrl = "https://example.com/avatar.png"
        )
        var verifierFailure: AuthFailure? = null
        var sourceFailure: AuthFailure? = null
        var sourceCalls = 0
        var verifierCalls = 0
        var verifierNonce: String? = null
        var sourceNonce: String? = null

        val users = FakeUsers()
        val sessions = FakeSessions()

        val verifier = object : GoogleTokenVerifier {
            override suspend fun verify(idToken: String, expectedNonce: String): GoogleIdentity {
                verifierCalls++
                verifierNonce = expectedNonce
                verifierFailure?.let { throw TokenVerificationException(it) }
                return identity
            }
        }

        val source = GoogleCredentialSource { nonce ->
            sourceCalls++
            sourceNonce = nonce
            sourceFailure?.let { throw AuthException(it) }
            "id-token"
        }

        val limiter = AuthAttemptLimiter()
        val repo = AuthRepository(
            verifier = verifier,
            users = users,
            sessions = sessions,
            limiter = limiter,
            clock = { now },
            nonceFactory = { "nonce-123" }
        )
    }

    @Test
    fun newAccountIsCreatedAndSessionStoredWithoutToken() = runTest {
        val f = Fixture()
        val result = f.repo.signIn(f.source)

        assertTrue(result is SignInResult.Success)
        val user = (result as SignInResult.Success).user
        assertEquals("sub-1", user.googleSub)
        assertEquals("an@example.com", user.email)
        assertEquals("An", user.name)
        assertEquals("https://example.com/avatar.png", user.avatarUrl)
        assertTrue(user.emailVerified)
        assertEquals(f.now, user.createdAt)
        assertEquals(f.now, user.updatedAt)
        assertEquals(1, f.users.items.size)
        assertEquals(AuthSession("sub-1", f.now), f.sessions.current)
        assertEquals("nonce-123", f.sourceNonce)
        assertEquals("nonce-123", f.verifierNonce)
    }

    @Test
    fun returningUserIsMatchedBySubjectAndProfileIsUpdated() = runTest {
        val f = Fixture()
        val first = (f.repo.signIn(f.source) as SignInResult.Success).user
        f.now += 60_000L
        f.identity = f.identity.copy(
            email = "an.updated@example.com",
            name = "An Nguyễn",
            avatarUrl = "https://example.com/new.png"
        )

        val second = (f.repo.signIn(f.source) as SignInResult.Success).user

        assertEquals(1, f.users.items.size)
        assertEquals(first.id, second.id)
        assertEquals("an.updated@example.com", second.email)
        assertEquals("An Nguyễn", second.name)
        assertEquals("https://example.com/new.png", second.avatarUrl)
        assertEquals(first.createdAt, second.createdAt)
        assertEquals(f.now, second.updatedAt)
        assertEquals(AuthSession("sub-1", f.now), f.sessions.current)
    }

    @Test
    fun sameEmailWithDifferentSubjectIsRejectedAndNotLinked() = runTest {
        val f = Fixture()
        val existing = f.users.insert(
            AuthUser(
                googleSub = "sub-old",
                email = "an@example.com",
                emailVerified = true,
                name = "Tài khoản cũ",
                avatarUrl = "",
                createdAt = 1L,
                updatedAt = 1L
            )
        )
        // Giả sử token mới có cùng email nhưng sub khác (ví dụ tài khoản Google khác).
        f.identity = f.identity.copy(email = existing.email, subject = "sub-new")

        val result = f.repo.signIn(f.source)

        assertEquals(SignInResult.Failure(AuthFailure.EMAIL_CONFLICT), result)
        assertEquals(1, f.users.items.size)
        assertEquals("sub-old", f.users.items.single().googleSub)
        assertNull(f.sessions.current)
    }

    @Test
    fun changingProfileEmailToAnotherAccountsEmailIsRejected() = runTest {
        val f = Fixture()
        f.users.insert(
            AuthUser(
                googleSub = "sub-1",
                email = "an@example.com",
                emailVerified = true,
                name = "An",
                avatarUrl = "",
                createdAt = 1L,
                updatedAt = 1L
            )
        )
        f.users.insert(
            AuthUser(
                googleSub = "sub-2",
                email = "binh@example.com",
                emailVerified = true,
                name = "Bình",
                avatarUrl = "",
                createdAt = 2L,
                updatedAt = 2L
            )
        )
        f.identity = f.identity.copy(subject = "sub-1", email = "binh@example.com")

        val result = f.repo.signIn(f.source)

        assertEquals(SignInResult.Failure(AuthFailure.EMAIL_CONFLICT), result)
        assertEquals("an@example.com", f.users.findBySubject("sub-1")?.email)
        assertNull(f.sessions.current)
    }

    @Test
    fun unverifiedEmailFromVerifierIsRejected() = runTest {
        val f = Fixture()
        f.identity = f.identity.copy(emailVerified = false)

        val result = f.repo.signIn(f.source)

        assertEquals(SignInResult.Failure(AuthFailure.EMAIL_UNVERIFIED), result)
        assertTrue(f.users.items.isEmpty())
        assertNull(f.sessions.current)
    }

    @Test
    fun blankSubjectOrEmailIsRejected() = runTest {
        val f = Fixture()
        f.identity = f.identity.copy(subject = "  ")
        assertEquals(SignInResult.Failure(AuthFailure.TOKEN_INVALID), f.repo.signIn(f.source))

        f.identity = f.identity.copy(subject = "sub-1", email = "")
        assertEquals(SignInResult.Failure(AuthFailure.TOKEN_INVALID), f.repo.signIn(f.source))
        assertTrue(f.users.items.isEmpty())
        assertNull(f.sessions.current)
    }

    @Test
    fun tokenVerificationFailureIsRejected() = runTest {
        val f = Fixture()
        f.verifierFailure = AuthFailure.TOKEN_INVALID

        val result = f.repo.signIn(f.source)

        assertEquals(SignInResult.Failure(AuthFailure.TOKEN_INVALID), result)
        assertTrue(f.users.items.isEmpty())
        assertNull(f.sessions.current)
    }

    @Test
    fun cancelledCredentialRequestDoesNotCreateSession() = runTest {
        val f = Fixture()
        f.sourceFailure = AuthFailure.CANCELLED

        val result = f.repo.signIn(f.source)

        assertEquals(SignInResult.Failure(AuthFailure.CANCELLED), result)
        assertEquals(0, f.verifierCalls)
        assertTrue(f.users.items.isEmpty())
        assertNull(f.sessions.current)
    }

    @Test
    fun repeatedFailuresTriggerLocalCooldown() = runTest {
        val f = Fixture()
        f.sourceFailure = AuthFailure.UNKNOWN
        repeat(5) {
            assertEquals(SignInResult.Failure(AuthFailure.UNKNOWN), f.repo.signIn(f.source))
        }
        assertEquals(5, f.sourceCalls)

        f.sourceFailure = null
        assertEquals(SignInResult.Failure(AuthFailure.TOO_MANY_ATTEMPTS), f.repo.signIn(f.source))
        assertEquals(5, f.sourceCalls)

        f.now += 30_001L
        val result = f.repo.signIn(f.source)
        assertTrue(result is SignInResult.Success)
        assertEquals(6, f.sourceCalls)
    }

    @Test
    fun restoreSessionReturnsUserAndRejectsExpiredOrMissingAccount() = runTest {
        val f = Fixture()
        val user = (f.repo.signIn(f.source) as SignInResult.Success).user
        val session = f.sessions.current
        assertNotNull(session)

        assertEquals(
            SessionRestoreResult.Valid(user),
            f.repo.restoreSession(session, f.now + 1_000L)
        )

        // Phiên quá 30 ngày bị xoá và coi như hết hạn.
        val expired = f.repo.restoreSession(session, f.now + AuthRepository.DEFAULT_SESSION_MAX_AGE_MS + 1L)
        assertEquals(SessionRestoreResult.Expired, expired)
        assertNull(f.sessions.current)

        // Phiên trỏ tới tài khoản không tồn tại bị xoá, không đăng nhập.
        f.sessions.save(AuthSession("ghost", f.now))
        val ghost = f.repo.restoreSession(f.sessions.current, f.now)
        assertEquals(SessionRestoreResult.SignedOut, ghost)
        assertNull(f.sessions.current)
    }

    @Test
    fun signOutClearsLocalSession() = runTest {
        val f = Fixture()
        assertTrue(f.repo.signIn(f.source) is SignInResult.Success)
        assertNotNull(f.sessions.current)

        f.repo.signOut()

        assertNull(f.sessions.current)
    }
}
