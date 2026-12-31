package vn.viettube.browser.auth

/**
 * Giới hạn cục bộ các lần đăng nhập thất bại liên tiếp. Đăng nhập Google chạy qua
 * Credential Manager (không có "login endpoint" phía ứng dụng); Google đã có rate limit
 * riêng, lớp này chỉ chống người dùng/tiện ích bấm lặp vô hạn và tạo cooldown rõ ràng.
 */
class AuthAttemptLimiter(
    private val maxFailures: Int = 5,
    private val failureWindowMs: Long = 60_000L,
    private val cooldownMs: Long = 30_000L
) {
    private val failures = ArrayDeque<Long>()
    private var blockedUntil = 0L

    @Synchronized
    fun allow(now: Long): Boolean = now >= blockedUntil

    @Synchronized
    fun recordFailure(now: Long) {
        while (failures.isNotEmpty() && now - failures.first() >= failureWindowMs) {
            failures.removeFirst()
        }
        failures.addLast(now)
        if (failures.size >= maxFailures) {
            blockedUntil = now + cooldownMs
            failures.clear()
        }
    }

    @Synchronized
    fun recordSuccess() {
        failures.clear()
        blockedUntil = 0L
    }
}
