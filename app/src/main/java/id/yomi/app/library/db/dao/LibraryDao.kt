// app/src/main/java/id/yomi/app/library/db/dao/LibraryDao.kt
package id.yomi.app.library.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import id.yomi.app.library.db.entity.EpisodeCountRow
import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.library.db.entity.LibrarySeriesEntity
import kotlinx.coroutines.flow.Flow

/**
 * Akses tabel pustaka. Memakai @Upsert (bukan REPLACE) supaya menyimpan ulang anime tidak
 * menghapus episodenya lewat cascade.
 */
@Dao
interface LibraryDao {

    // ------------------------------------------------------------ anime

    @Upsert
    suspend fun upsertSeries(series: LibrarySeriesEntity)

    @Query("SELECT * FROM library_series WHERE seriesId = :id")
    suspend fun series(id: String): LibrarySeriesEntity?

    @Query("SELECT * FROM library_series WHERE seriesId = :id")
    fun observeSeries(id: String): Flow<LibrarySeriesEntity?>

    @Query("SELECT * FROM library_series WHERE isFavorite = 1 ORDER BY favoriteAtMillis DESC, title COLLATE NOCASE")
    fun observeFavorites(): Flow<List<LibrarySeriesEntity>>

    @Query("SELECT * FROM library_series WHERE origin = 'LOCAL' ORDER BY title COLLATE NOCASE")
    fun observeLocalSeries(): Flow<List<LibrarySeriesEntity>>

    @Query("UPDATE library_series SET isFavorite = :favorite, favoriteAtMillis = :now WHERE seriesId = :id")
    suspend fun setFavorite(id: String, favorite: Boolean, now: Long): Int

    // ------------------------------------------------------------ episode

    @Upsert
    suspend fun upsertEpisodes(episodes: List<LibraryEpisodeEntity>)

    @Query("SELECT * FROM library_episodes WHERE episodeId = :episodeId")
    suspend fun episode(episodeId: String): LibraryEpisodeEntity?

    @Query("SELECT * FROM library_episodes WHERE seriesId = :seriesId ORDER BY sortIndex")
    suspend fun episodes(seriesId: String): List<LibraryEpisodeEntity>

    @Query("SELECT * FROM library_episodes WHERE seriesId = :seriesId ORDER BY sortIndex")
    fun observeEpisodes(seriesId: String): Flow<List<LibraryEpisodeEntity>>

    @Query(
        "SELECT seriesId, COUNT(*) AS total, SUM(watched) AS watched, SUM(isNew) AS newCount " +
            "FROM library_episodes GROUP BY seriesId",
    )
    fun observeEpisodeCounts(): Flow<List<EpisodeCountRow>>
}
