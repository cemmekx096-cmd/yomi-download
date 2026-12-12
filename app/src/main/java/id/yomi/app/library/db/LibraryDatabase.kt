// app/src/main/java/id/yomi/app/library/db/LibraryDatabase.kt
package id.yomi.app.library.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import id.yomi.app.library.db.dao.LibraryDao
import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.library.db.entity.LibrarySeriesEntity

/**
 * Database pustaka (anime, episode, status tonton). SENGAJA terpisah dari database unduhan (yomi.db):
 * database unduhan memakai fallbackToDestructiveMigration, jadi menaikkan versinya akan menghapus unduhan.
 *
 * Database ini berisi data pengguna (disukai, riwayat). Sebelum rilis, perubahan skema WAJIB lewat Migration
 * sungguhan; sampai itu ada, perubahan skema di masa pengembangan menghapus isinya (fallbackToDestructiveMigration),
 * jadi jangan mengandalkan isinya sampai migrasi pertama ditulis.
 */
@Database(
    entities = [LibrarySeriesEntity::class, LibraryEpisodeEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class LibraryDatabase : RoomDatabase() {

    abstract fun libraryDao(): LibraryDao

    companion object {
        private const val FILE_NAME = "yomi_library.db"

        @Volatile
        private var instance: LibraryDatabase? = null

        fun get(context: Context): LibraryDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, LibraryDatabase::class.java, FILE_NAME)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
