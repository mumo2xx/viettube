package vn.viettube.browser.data.library

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        VideoEntity::class,
        WatchHistoryEntity::class,
        PlaybackProgressEntity::class,
        FavoriteEntity::class,
        WatchLaterEntity::class,
        PlaylistEntity::class,
        PlaylistVideoCrossRef::class,
        FavoriteChannelEntity::class,
        TimestampBookmarkEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LibraryDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    companion object {
        private const val DB_NAME = "viettube_library.db"

        @Volatile
        private var INSTANCE: LibraryDatabase? = null

        fun get(context: Context): LibraryDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LibraryDatabase::class.java,
                    DB_NAME
                )
                    // Tương lai: thêm Migration ở đây, KHÔNG dùng fallbackToDestructiveMigration
                    // để không làm mất dữ liệu người dùng khi nâng cấp schema.
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
