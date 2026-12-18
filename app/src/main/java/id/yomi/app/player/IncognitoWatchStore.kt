// app/src/main/java/id/yomi/app/player/IncognitoWatchStore.kt
package id.yomi.app.player

/**
 * Pembungkus [WatchStore] untuk Mode penyamaran: saat [incognito] aktif, posisi tonton tidak ditulis
 * maupun dihapus. Membaca tetap berjalan, jadi lanjut dari posisi lama tetap bisa.
 */
class IncognitoWatchStore(
    private val inner: WatchStore,
    private val incognito: () -> Boolean,
) : WatchStore {
    override fun get(key: String): WatchProgress? = inner.get(key)

    override fun put(key: String, progress: WatchProgress) {
        if (!incognito()) inner.put(key, progress)
    }

    override fun remove(key: String) {
        if (!incognito()) inner.remove(key)
    }
}
