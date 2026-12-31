package vn.viettube.browser.data.auth

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "auth_users",
    indices = [
        Index(value = ["google_sub"], unique = true),
        Index(value = ["email"])
    ]
)
data class AuthUserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "google_sub") val googleSub: String,
    @ColumnInfo(name = "email") val email: String,
    @ColumnInfo(name = "email_verified") val emailVerified: Boolean,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "avatar_url") val avatarUrl: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)
