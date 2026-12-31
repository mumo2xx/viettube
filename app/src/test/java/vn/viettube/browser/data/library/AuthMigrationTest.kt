package vn.viettube.browser.data.library

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import vn.viettube.browser.data.auth.AUTH_MIGRATION_1_2

/**
 * Kiểm thử migration Room v1 → v2 (thêm `auth_users`) bằng SQLite thật trên JVM.
 *
 * Tạo database v2 hiện tại, chèn dữ liệu thư viện, hạ version và xoá bảng auth để mô phỏng
 * database v1.3, rồi mở Room với [AUTH_MIGRATION_1_2]. Room sẽ tự kiểm tra schema sau khi
 * chạy migration; nếu SQL không khớp entity, lần mở này sẽ ném lỗi.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AuthMigrationTest {

    private lateinit var context: Context
    private val dbName = "auth-migration-test.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    @Test
    fun migration1To2AddsAuthUsersAndKeepsLibraryData() {
        val created = Room.databaseBuilder(context, LibraryDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        created.openHelper.writableDatabase.execSQL(
            "INSERT INTO videos " +
                "(videoId, title, channelName, channelId, thumbnailUrl, durationMs, contentType, url, updatedAt) " +
                "VALUES ('vid', 'Video v1.3', 'Kênh', '', '', 1234, 'video', 'https://youtu.be/vid', 42)"
        )
        created.close()

        // Mô phỏng database v1.3: bảng auth_users chưa tồn tại.
        val raw = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null)
        assertEquals(2, raw.version)
        raw.execSQL("DROP TABLE `auth_users`")
        raw.version = 1
        raw.close()

        val migrated = Room.databaseBuilder(context, LibraryDatabase::class.java, dbName)
            .addMigrations(AUTH_MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        val db = migrated.openHelper.writableDatabase

        db.query("SELECT title FROM videos WHERE videoId = ?", arrayOf("vid")).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Video v1.3", cursor.getString(0))
        }
        db.query("SELECT COUNT(*) FROM auth_users").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
        db.query(
            "SELECT name FROM sqlite_master WHERE type = 'index' AND name IN " +
                "('index_auth_users_google_sub', 'index_auth_users_email')"
        ).use { cursor ->
            assertEquals(2, cursor.count)
        }
        migrated.close()
    }
}
