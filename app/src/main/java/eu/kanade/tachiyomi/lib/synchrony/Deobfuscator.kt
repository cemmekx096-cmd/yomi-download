package eu.kanade.tachiyomi.lib.synchrony

/**
 * Penguraian skrip yang diacak belum tersedia di Yomi. Pemanggil (mis. StreamWish) sudah membungkusnya
 * dengan runCatching, jadi hasilnya hanya "tidak ada video dari mirror ini", bukan crash.
 */
object Deobfuscator {
    fun deobfuscateScript(source: String): String? =
        throw UnsupportedOperationException("Deobfuscator belum tersedia di Yomi")
}
