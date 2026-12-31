package vn.viettube.browser.auth

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

/**
 * Luồng đăng nhập cấp ứng dụng:
 *   1. Sinh nonce mới → lấy ID token qua Credential Manager.
 *   2. Xác minh token bằng GoogleIdTokenVerifier (chữ ký, issuer, audience, hạn, nonce, email_verified).
 *   3. Tìm tài khoản theo `sub`; cập nhật hồ sơ nếu đã có, tạo mới nếu chưa.
 *      Nếu email trùng với tài khoản có `sub` khác → từ chối, KHÔNG tự liên kết.
 *   4. Lưu phiên cục bộ (chỉ sub + issuedAt, không lưu ID token).
 *
 * Mọi thao tác đăng nhập được tuần tự hoá bằng Mutex để tránh hai luồng cùng ghi.
 */
class AuthRepository(
    private val verifier: GoogleTokenVerifier,
    private val users: AuthUserStore,
    private val sessions: AuthSessionStore,
    private val limiter: AuthAttemptLimiter = AuthAttemptLimiter(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val nonceFactory: () -> String = { AuthNonce.generate() },
    private val sessionMaxAgeMs: Long = DEFAULT_SESSION_MAX_AGE_MS
) {
    val session: Flow<AuthSession?> = sessions.session

    private val signInMutex = Mutex()

    suspend fun signIn(source: GoogleCredentialSource): SignInResult = signInMutex.withLock {
        if (!limiter.allow(clock())) {
            return@withLock SignInResult.Failure(AuthFailure.TOO_MANY_ATTEMPTS)
        }

        val nonce = nonceFactory()
        val idToken = try {
            source.requestIdToken(nonce)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AuthException) {
            if (e.failure != AuthFailure.CANCELLED && e.failure != AuthFailure.NOT_CONFIGURED) {
                limiter.recordFailure(clock())
            }
            return@withLock SignInResult.Failure(e.failure)
        } catch (e: Exception) {
            limiter.recordFailure(clock())
            return@withLock SignInResult.Failure(AuthFailure.UNKNOWN)
        }

        val identity = try {
            verifier.verify(idToken, nonce)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TokenVerificationException) {
            limiter.recordFailure(clock())
            return@withLock SignInResult.Failure(e.failure)
        } catch (e: Exception) {
            limiter.recordFailure(clock())
            return@withLock SignInResult.Failure(AuthFailure.TOKEN_INVALID)
        }

        if (identity.subject.isBlank() || identity.email.isBlank()) {
            limiter.recordFailure(clock())
            return@withLock SignInResult.Failure(AuthFailure.TOKEN_INVALID)
        }
        if (!identity.emailVerified) {
            limiter.recordFailure(clock())
            return@withLock SignInResult.Failure(AuthFailure.EMAIL_UNVERIFIED)
        }

        val now = clock()
        val user = try {
            persistUser(identity, now)
        } catch (e: CancellationException) {
            throw e
        } catch (e: EmailConflictException) {
            limiter.recordFailure(now)
            return@withLock SignInResult.Failure(AuthFailure.EMAIL_CONFLICT)
        } catch (e: Exception) {
            limiter.recordFailure(now)
            return@withLock SignInResult.Failure(AuthFailure.STORAGE_ERROR)
        }

        try {
            sessions.save(AuthSession(googleSub = user.googleSub, issuedAt = now))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            limiter.recordFailure(now)
            return@withLock SignInResult.Failure(AuthFailure.STORAGE_ERROR)
        }

        limiter.recordSuccess()
        SignInResult.Success(user)
    }

    /**
     * Khôi phục tài khoản từ phiên đã ký. Phiên quá hạn, sai định dạng hoặc trỏ tới tài khoản
     * không còn tồn tại sẽ bị xoá. UI chỉ được coi [SessionRestoreResult.Valid] là đã đăng nhập.
     */
    suspend fun restoreSession(session: AuthSession?, now: Long = clock()): SessionRestoreResult {
        if (session == null) return SessionRestoreResult.SignedOut
        if (session.googleSub.isBlank() || session.issuedAt <= 0L || session.issuedAt > now + CLOCK_SKEW_MS) {
            clearQuietly()
            return SessionRestoreResult.Expired
        }
        if (now - session.issuedAt > sessionMaxAgeMs) {
            clearQuietly()
            return SessionRestoreResult.Expired
        }
        val user = try {
            users.findBySubject(session.googleSub)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return SessionRestoreResult.SignedOut
        }
        if (user == null) {
            clearQuietly()
            return SessionRestoreResult.SignedOut
        }
        return SessionRestoreResult.Valid(user)
    }

    suspend fun signOut() {
        sessions.clear()
    }

    private suspend fun persistUser(identity: GoogleIdentity, now: Long): AuthUser {
        val email = identity.email.trim().lowercase(Locale.ROOT)
        val existing = users.findBySubject(identity.subject)
        if (existing != null) {
            // Không cho đổi email trùng với một tài khoản Google khác; danh tính là `sub`.
            if (!email.equals(existing.email, ignoreCase = true)) {
                val others = users.findByEmail(email).filter { it.googleSub != identity.subject }
                if (others.isNotEmpty()) throw EmailConflictException()
            }
            return users.update(
                existing.copy(
                    email = email,
                    emailVerified = identity.emailVerified,
                    name = identity.name.trim().ifBlank { existing.name },
                    avatarUrl = safeAvatarUrl(identity.avatarUrl).ifBlank { existing.avatarUrl },
                    updatedAt = now
                )
            )
        }

        // Không bao giờ chiếm tài khoản chỉ vì email trùng: danh tính là Google `sub`.
        val others = users.findByEmail(email).filter { it.googleSub != identity.subject }
        if (others.isNotEmpty()) throw EmailConflictException()

        return users.insert(
            AuthUser(
                googleSub = identity.subject,
                email = email,
                emailVerified = identity.emailVerified,
                name = identity.name.trim().ifBlank { email.substringBefore('@') },
                avatarUrl = safeAvatarUrl(identity.avatarUrl),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private fun safeAvatarUrl(url: String): String {
        val v = url.trim()
        return if (v.length <= 2048 && v.startsWith("https://", ignoreCase = true)) v else ""
    }

    private class EmailConflictException : Exception()

    private suspend fun clearQuietly() {
        try {
            sessions.clear()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    companion object {
        /** Phiên cục bộ hết hạn sau 30 ngày kể từ lần đăng nhập Google gần nhất. */
        const val DEFAULT_SESSION_MAX_AGE_MS = 30L * 24L * 60L * 60L * 1000L
        private const val CLOCK_SKEW_MS = 5L * 60L * 1000L
    }
}
