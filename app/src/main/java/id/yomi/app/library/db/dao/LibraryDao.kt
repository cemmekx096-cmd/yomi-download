// app/src/main/java/id/yomi/app/library/db/dao/LibraryDao.kt
package id.yomi.app.library.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import id.yomi.app.library.HistoryRow
import id.yomi.app.library.UpdateRow
import id.yomi.app.stats.SeriesStatsRow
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
        "SELECT s.seriesId AS seriesId, s.title AS title, s.coverUrl AS coverUrl, e.episodeId AS episodeId, " +
            "e.number AS number, e.positionMs AS positionMs, e.watched AS watched, " +
            "e.lastWatchedAtMillis AS lastWatchedAtMillis " +
            "FROM library_episodes e JOIN library_series s ON s.seriesId = e.seriesId " +
            "WHERE e.lastWatchedAtMillis > 0 ORDER BY e.lastWatchedAtMillis DESC LIMIT 1000",
    )
    fun observeHistoryRows(): Flow<List<HistoryRow>>

    // ------------------------------------------------------------ hapus Riwayat

    @Query("SELECT episodeId FROM library_episodes WHERE lastWatchedAtMillis > 0 AND seriesId IN (:seriesIds)")
    suspend fun historyEpisodeIds(seriesIds: List<String>): List<String>

    @Query("SELECT episodeId FROM library_episodes WHERE lastWatchedAtMillis > 0")
    suspend fun allHistoryEpisodeIds(): List<String>

    /** Menghapus jejak tonton (waktu dan posisi); tanda ditonton dibiarkan. */
    @Query("UPDATE library_episodes SET lastWatchedAtMillis = 0, positionMs = 0 WHERE lastWatchedAtMillis > 0 AND seriesId IN (:seriesIds)")
    suspend fun resetEpisodeHistory(seriesIds: List<String>): Int

    @Query("UPDATE library_episodes SET lastWatchedAtMillis = 0, positionMs = 0 WHERE lastWatchedAtMillis > 0")
    suspend fun resetAllEpisodeHistory(): Int

    @Query("UPDATE library_series SET lastWatchedAtMillis = 0 WHERE seriesId IN (:seriesIds)")
    suspend fun resetSeriesHistory(seriesIds: List<String>): Int

    @Query("UPDATE library_series SET lastWatchedAtMillis = 0 WHERE lastWatchedAtMillis > 0")
    suspend fun resetAllSeriesHistory(): Int

    /** Episode baru milik anime yang disukai, terbaru di atas (untuk tab Diperbarui). */
    @Query(
        "SELECT s.seriesId AS seriesId, s.title AS title, s.coverUrl AS coverUrl, e.episodeId AS episodeId, " +
            "e.number AS number, e.firstSeenAtMillis AS firstSeenAtMillis " +
            "FROM library_episodes e JOIN library_series s ON s.seriesId = e.seriesId " +
            "WHERE e.isNew = 1 AND s.isFavorite = 1 ORDER BY e.firstSeenAtMillis DESC LIMIT 1000",
    )
    fun observeUpdateRows(): Flow<List<UpdateRow>>

    /** Satu baris ringkasan per anime untuk layar Statistik (dijumlah di SQL). */
    @Query(
        "SELECT s.seriesId AS seriesId, s.origin AS origin, s.isFavorite AS isFavorite, " +
            "COUNT(e.episodeId) AS episodeCount, " +
            "COALESCE(SUM(e.watched), 0) AS watchedCount, " +
            "COALESCE(SUM(CASE WHEN e.watched = 0 AND e.positionMs > 0 THEN 1 ELSE 0 END), 0) AS partialCount, " +
            "COALESCE(SUM(CASE WHEN e.watched = 1 THEN COALESCE(e.durationMs, 0) ELSE e.positionMs END), 0) AS watchedMs " +
            "FROM library_series s LEFT JOIN library_episodes e ON e.seriesId = s.seriesId GROUP BY s.seriesId",
    )
    fun observeStatsRows(): Flow<List<SeriesStatsRow>>

    /** Id semua anime yang disukai, untuk cek episode baru. */
    // ------------------------------------------------------------ anime lokal

    @Query("SELECT seriesId FROM library_series WHERE origin = 'LOCAL'")
    suspend fun localSeriesIds(): List<String>

    @Query("DELETE FROM library_series WHERE seriesId IN (:ids)")
    suspend fun deleteSeries(ids: List<String>): Int

    @Query("DELETE FROM library_episodes WHERE episodeId IN (:ids)")
    suspend fun deleteEpisodes(ids: List<String>): Int

    @Query("SELECT seriesId FROM library_series WHERE isFavorite = 1 ORDER BY favoriteAtMillis DESC")
    suspend fun favoriteIds(): List<String>

    /** Menandai semua episode baru sebagai sudah dilihat; mengembalikan jumlah baris yang berubah. */
    @Query("UPDATE library_episodes SET isNew = 0 WHERE isNew = 1")
    suspend fun clearAllNew(): Int

    @Query(
        "SELECT seriesId, COUNT(*) AS total, SUM(watched) AS watched, SUM(isNew) AS newCount " +
            "FROM library_episodes GROUP BY seriesId",
    )
    fun observeEpisodeCounts(): Flow<List<EpisodeCountRow>>
}
