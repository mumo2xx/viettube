package vn.viettube.browser.data.auth

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v1 → v2: thêm bảng `auth_users` (tài khoản ứng dụng). Không sửa bảng thư viện cũ.
 * SQL phải khớp chính xác schema Room sinh cho AuthUserEntity (tên bảng/cột/index).
 */
val AUTH_MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `auth_users` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`google_sub` TEXT NOT NULL, " +
                "`email` TEXT NOT NULL, " +
                "`email_verified` INTEGER NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`avatar_url` TEXT NOT NULL, " +
                "`created_at` INTEGER NOT NULL, " +
                "`updated_at` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_auth_users_google_sub` " +
                "ON `auth_users` (`google_sub`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_auth_users_email` " +
                "ON `auth_users` (`email`)"
        )
    }
}
