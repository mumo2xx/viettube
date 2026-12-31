package vn.viettube.browser.auth

import kotlinx.coroutines.flow.Flow

/** Kho tài khoản ứng dụng. Tìm kiếm danh tính luôn ưu tiên `googleSub`, không dùng email để đăng nhập. */
interface AuthUserStore {
    suspend fun findBySubject(subject: String): AuthUser?
    suspend fun findByEmail(email: String): List<AuthUser>
    suspend fun insert(user: AuthUser): AuthUser
    suspend fun update(user: AuthUser): AuthUser
}

/**
 * Phiên đăng nhập cục bộ. Bản cài đặt thật dùng DataStore + HMAC khoá Android Keystore;
 * hợp đồng: giá trị bị sửa/xoá dấu vết phải bị coi là không hợp lệ (trả null).
 */
interface AuthSessionStore {
    val session: Flow<AuthSession?>
    suspend fun save(session: AuthSession)
    suspend fun clear()
}

/** Nguồn lấy ID token từ Google. Chỉ nhận nonce do tầng nghiệp vụ sinh ra. */
fun interface GoogleCredentialSource {
    suspend fun requestIdToken(nonce: String): String
}

/** Xác minh ID token và trả về claim đã tin cậy. */
interface GoogleTokenVerifier {
    suspend fun verify(idToken: String, expectedNonce: String): GoogleIdentity
}
