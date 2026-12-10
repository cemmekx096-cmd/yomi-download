// app/src/main/java/id/yomi/app/player/WatchProgress.kt
package id.yomi.app.player

/** Catatan tontonan satu video: sampai mana, dan apakah sudah dianggap ditonton. */
data class WatchProgress(
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long,
    val watched: Boolean = false,
)

/** Penyimpanan catatan tontonan. Kunci bebas ("file:/path", "ep:kisskh/…"). */
interface WatchStore {
    fun get(key: String): WatchProgress?
    fun put(key: String, progress: WatchProgress)
    fun remove(key: String)
}

/** Penyimpan di memori, untuk tes dan cadangan. */
class InMemoryWatchStore : WatchStore {
    val data = LinkedHashMap<String, WatchProgress>()
    override fun get(key: String) = data[key]
    override fun put(key: String, progress: WatchProgress) { data[key] = progress }
    override fun remove(key: String) { data.remove(key) }
}

/** Bentuk teks catatan agar muat di satu nilai SharedPreferences. Murni dan teruji. */
object WatchProgressCodec {
    private const val VERSION = "v1"

    fun encode(p: WatchProgress): String =
        listOf(VERSION, p.positionMs, p.durationMs, p.updatedAtMs, if (p.watched) 1 else 0).joinToString("|")

    /** Null bila teks rusak atau dari versi yang tidak dikenal. */
    fun decode(text: String?): WatchProgress? {
        val parts = text?.split('|') ?: return null
        if (parts.size != 5 || parts[0] != VERSION) return null
        val pos = parts[1].toLongOrNull() ?: return null
        val dur = parts[2].toLongOrNull() ?: return null
        val at = parts[3].toLongOrNull() ?: return null
        val watched = when (parts[4]) { "1" -> true; "0" -> false; else -> return null }
        if (pos < 0 || dur < 0) return null
        return WatchProgress(pos, dur, at, watched)
    }
}

/** Aturan kapan dan apa yang disimpan. Murni dan teruji. */
object WatchRules {

    /** Posisi di bawah ini tidak layak disimpan (dianggap belum mulai). */
    const val MIN_POSITION_MS = 5_000L

    /**
     * Catatan yang harus disimpan untuk keadaan sekarang, atau null bila catatan lama sebaiknya dibuang.
     * - Selesai atau sudah melewati ambang ditonton: disimpan sebagai ditonton, posisi 0 (tontonan
     *   berikutnya mulai dari awal).
     * - Posisi kurang dari [MIN_POSITION_MS]: null (mulai dari awal saja).
     * - Selain itu: posisi apa adanya.
     */
    fun toStore(positionMs: Long, durationMs: Long, nowMs: Long, ended: Boolean): WatchProgress? {
        if (ended || ResumePosition.isWatched(positionMs, durationMs)) {
            return WatchProgress(0L, durationMs.coerceAtLeast(0L), nowMs, watched = true)
        }
        if (positionMs < MIN_POSITION_MS) return null
        return WatchProgress(positionMs, durationMs.coerceAtLeast(0L), nowMs, watched = false)
    }

    /** Posisi mulai dari catatan; 0 bila tidak ada catatan. */
    fun startFrom(progress: WatchProgress?): Long =
        if (progress == null || progress.watched) 0L
        else ResumePosition.start(null, progress.positionMs, progress.durationMs)

    /** Kunci yang dibuang agar penyimpanan tidak membengkak: yang terlama bila melebihi [max]. */
    fun keysToPrune(updatedAtByKey: Map<String, Long>, max: Int): List<String> {
        if (max < 0 || updatedAtByKey.size <= max) return emptyList()
        return updatedAtByKey.entries.sortedBy { it.value }.take(updatedAtByKey.size - max).map { it.key }
    }
}

/** Pembatas penyimpanan berkala selama memutar. */
class SaveThrottle(private val intervalMs: Long = 5_000L) {
    private var lastAt: Long? = null

    /** True bila sedang memutar, posisinya layak, dan sudah lewat [intervalMs] sejak simpan terakhir. */
    fun shouldSave(positionMs: Long, isPlaying: Boolean, nowMs: Long): Boolean {
        if (!isPlaying || positionMs < WatchRules.MIN_POSITION_MS) return false
        val last = lastAt
        if (last != null && nowMs - last < intervalMs) return false
        lastAt = nowMs
        return true
    }

    /** Dipanggil saat simpan paksa (jeda, selesai, ganti video) agar jadwal berkala dimulai ulang. */
    fun reset() { lastAt = null }
}
