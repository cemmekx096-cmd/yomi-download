// app/src/main/java/id/yomi/app/download/db/YomiDatabase.kt
package id.yomi.app.download.db

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import id.yomi.app.download.db.dao.DownloadTaskDao
import id.yomi.app.download.db.dao.PartStateDao
import id.yomi.app.download.db.dao.TrackTaskDao
import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.db.entity.PartStateEntity
import id.yomi.app.download.db.entity.TrackTaskEntity

/**
 * Database utama Yomi. Saat ini berisi tabel unduhan; tabel pustaka (anime, episode, riwayat)
 * ditambahkan di versi berikutnya lewat bump [version].
 *
 * PENTING: [fallbackToDestructiveMigration] dipakai selama app belum dirilis. Bila skema berubah,
 * seluruh isi database (antrean unduhan) dihapus. Sebelum rilis ganti dengan Migration sungguhan;
 * skema tiap versi diekspor ke app/schemas oleh KSP untuk keperluan itu.
 */
@Database(
    entities = [
        DownloadTaskEntity::class,
        TrackTaskEntity::class,
        PartStateEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class YomiDatabase : RoomDatabase() {

    abstract fun downloadTaskDao(): DownloadTaskDao

    abstract fun trackTaskDao(): TrackTaskDao

    abstract fun partStateDao(): PartStateDao

    companion object {
        private const val TAG = "YomiDatabase"
        private const val FILE_NAME = "yomi.db"

        @Volatile
        private var instance: YomiDatabase? = null

        /** Satu instance untuk seluruh app. Aman dipanggil dari thread mana pun. */
        fun get(context: Context): YomiDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }

        private fun build(appContext: Context): YomiDatabase =
            Room.databaseBuilder(appContext, YomiDatabase::class.java, FILE_NAME)
                .fallbackToDestructiveMigration()
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        Log.i(TAG, "Database baru dibuat: $FILE_NAME")
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        Log.i(TAG, "Database dibuka: $FILE_NAME, versi ${db.version}")
                    }
                })
                .build()
    }
}
