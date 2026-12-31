package vn.viettube.browser.auth

/**
 * Tài khoản cấp ứng dụng VietTube, độc lập hoàn toàn với cookie đăng nhập YouTube
 * trong WebView. Không lưu mật khẩu, không lưu ID token.
 */
data class AuthUser(
    val id: Long = 0L,
    val googleSub: String,
    val email: String,
    val emailVerified: Boolean,
    val name: String,
    val avatarUrl: String,
    val createdAt: Long,
    val updatedAt: Long
)

/** Phiên cục bộ: chỉ nhận diện tài khoản (sub) + thời điểm tạo. Không chứa token. */
data class AuthSession(
    val googleSub: String,
    val issuedAt: Long
)

/** Claim đã được xác minh từ ID token do Google ký. */
data class GoogleIdentity(
    val subject: String,
    val email: String,
    val emailVerified: Boolean,
    val name: String,
    val avatarUrl: String
)

enum class AuthFailure {
    NOT_CONFIGURED,
    CANCELLED,
    NO_CREDENTIAL,
    PROVIDER_UNAVAILABLE,
    INTERRUPTED,
    NETWORK_ERROR,
    TOKEN_INVALID,
    EMAIL_UNVERIFIED,
    EMAIL_CONFLICT,
    SESSION_EXPIRED,
    TOO_MANY_ATTEMPTS,
    STORAGE_ERROR,
    UNKNOWN
}

sealed interface SignInResult {
    data class Success(val user: AuthUser) : SignInResult
    data class Failure(val reason: AuthFailure) : SignInResult
}

sealed interface SessionRestoreResult {
    data class Valid(val user: AuthUser) : SessionRestoreResult
    data object SignedOut : SessionRestoreResult
    data object Expired : SessionRestoreResult
}

/** Lỗi có thể được ánh xạ thành thông báo tiếng Việt cho người dùng. */
class AuthException(val failure: AuthFailure, cause: Throwable? = null) :
    Exception(failure.name, cause)

class TokenVerificationException(val failure: AuthFailure, cause: Throwable? = null) :
    Exception(failure.name, cause)
