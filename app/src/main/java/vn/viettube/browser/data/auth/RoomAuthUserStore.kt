package vn.viettube.browser.data.auth

import vn.viettube.browser.auth.AuthUser
import vn.viettube.browser.auth.AuthUserStore

class RoomAuthUserStore(private val dao: AuthDao) : AuthUserStore {

    override suspend fun findBySubject(subject: String): AuthUser? =
        dao.findBySubject(subject)?.toAuthUser()

    override suspend fun findByEmail(email: String): List<AuthUser> =
        dao.findByEmail(email).map { it.toAuthUser() }

    override suspend fun insert(user: AuthUser): AuthUser {
        val id = dao.insert(user.toEntity())
        return user.copy(id = id)
    }

    override suspend fun update(user: AuthUser): AuthUser {
        val rows = dao.update(user.toEntity())
        check(rows == 1) { "Không cập nhật được tài khoản" }
        return user
    }
}

fun AuthUserEntity.toAuthUser(): AuthUser = AuthUser(
    id = id,
    googleSub = googleSub,
    email = email,
    emailVerified = emailVerified,
    name = name,
    avatarUrl = avatarUrl,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun AuthUser.toEntity(): AuthUserEntity = AuthUserEntity(
    id = id,
    googleSub = googleSub,
    email = email,
    emailVerified = emailVerified,
    name = name,
    avatarUrl = avatarUrl,
    createdAt = createdAt,
    updatedAt = updatedAt
)
