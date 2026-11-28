// app/src/main/java/id/yomi/app/download/storage/FileNameSanitizer.kt
package id.yomi.app.download.storage

import java.text.Normalizer
import java.util.Locale

/**
 * Membersihkan nama file/folder dan menangani nama kembar.
 *
 * Logika murni (tanpa Android, tanpa I/O) supaya bisa dites otomatis.
 *
 * Batas panjang dihitung dalam BYTE UTF-8, bukan jumlah karakter: sistem file Android membatasi
 * satu nama maksimum 255 byte, dan judul berhuruf Jepang/Korea/Mandarin memakan 3 byte per karakter.
 */
object FileNameSanitizer {

    const val DEFAULT_MAX_BYTES = 120
    const val DEFAULT_FALLBACK = "Untitled"
    private const val MAX_EXTENSION_LENGTH = 8
    private const val MAX_DUPLICATE_ATTEMPTS = 10_000

    /** Karakter yang dilarang di Windows/FAT/exFAT. Diganti spasi supaya kata tidak menempel. */
    private val FORBIDDEN = setOf('\\', '/', ':', '*', '?', '"', '<', '>', '|')

    /** Nama yang dicadangkan Windows, berlaku juga bila diikuti ekstensi (mis. "CON.txt"). */
    private val RESERVED = setOf("CON", "PRN", "AUX", "NUL") +
        (1..9).map { "COM$it" } +
        (1..9).map { "LPT$it" }

    /**
     * Mengubah teks apa pun menjadi satu nama file/folder yang aman.
     * Tidak pernah mengembalikan string kosong.
     */
    fun sanitize(
        raw: String,
        maxBytes: Int = DEFAULT_MAX_BYTES,
        fallback: String = DEFAULT_FALLBACK,
    ): String {
        require(maxBytes > 0) { "maxBytes harus > 0, dapat $maxBytes" }
        val name = tidy(raw, maxBytes)
            .ifEmpty { tidy(fallback, maxBytes) }
            .ifEmpty { DEFAULT_FALLBACK }
        return protectReserved(name)
    }

    /** Ekstensi: hanya huruf/angka kecil, tanpa titik, maksimum 8 karakter. Bisa kosong. */
    fun sanitizeExtension(raw: String): String =
        raw.lowercase(Locale.ROOT)
            .filter { it in 'a'..'z' || it in '0'..'9' }
            .take(MAX_EXTENSION_LENGTH)

    /**
     * Mencari nama file yang belum dipakai. Urutan percobaan:
     * "Nama.ext", "Nama (1).ext", "Nama (2).ext", dst.
     *
     * [isTaken] menerima nama file lengkap (dengan ekstensi) dan menjawab apakah sudah dipakai.
     * Nama diasumsikan sudah lewat [sanitize].
     */
    fun uniqueFileName(baseName: String, extension: String, isTaken: (String) -> Boolean): String {
        val ext = sanitizeExtension(extension)
        for (attempt in 0..MAX_DUPLICATE_ATTEMPTS) {
            val stem = if (attempt == 0) baseName else "$baseName ($attempt)"
            val candidate = if (ext.isEmpty()) stem else "$stem.$ext"
            if (!isTaken(candidate)) return candidate
        }
        error("Tidak menemukan nama bebas untuk '$baseName' setelah $MAX_DUPLICATE_ATTEMPTS percobaan")
    }

    /** Versi untuk daftar nama yang sudah ada. Perbandingan tidak peka huruf besar/kecil. */
    fun uniqueFileName(baseName: String, extension: String, existing: Collection<String>): String {
        val taken = existing.mapTo(HashSet()) { it.lowercase(Locale.ROOT) }
        return uniqueFileName(baseName, extension) { it.lowercase(Locale.ROOT) in taken }
    }

    // ---------------------------------------------------------------- internal

    /** Membersihkan, merapikan, dan memotong. Boleh menghasilkan string kosong. */
    private fun tidy(raw: String, maxBytes: Int): String {
        val cleaned = clean(raw).trimStart('.', ' ')
        return truncateUtf8(cleaned, maxBytes).trimEnd('.', ' ')
    }

    /** Normalisasi Unicode, buang karakter kontrol/format, ganti terlarang dan spasi, rapikan spasi. */
    private fun clean(raw: String): String {
        val normalized = Normalizer.normalize(raw, Normalizer.Form.NFC)
        val sb = StringBuilder(normalized.length)
        var pendingSpace = false
        var i = 0
        while (i < normalized.length) {
            val cp = normalized.codePointAt(i)
            i += Character.charCount(cp)
            val type = Character.getType(cp)
            val isSpace = (cp < 0x80 && cp.toChar() in FORBIDDEN) ||
                Character.isWhitespace(cp) ||
                type == Character.SPACE_SEPARATOR.toInt() ||
                type == Character.LINE_SEPARATOR.toInt() ||
                type == Character.PARAGRAPH_SEPARATOR.toInt()
            val isDropped = type == Character.CONTROL.toInt() ||
                type == Character.FORMAT.toInt() ||
                type == Character.SURROGATE.toInt() // surrogate tunggal (tidak berpasangan)
            when {
                isSpace -> pendingSpace = true
                isDropped -> Unit
                else -> {
                    if (pendingSpace && sb.isNotEmpty()) sb.append(' ')
                    pendingSpace = false
                    sb.appendCodePoint(cp)
                }
            }
        }
        return sb.toString()
    }

    /** Memotong di batas code point supaya karakter tidak terbelah di tengah. */
    private fun truncateUtf8(text: String, maxBytes: Int): String {
        var bytes = 0
        var end = 0
        while (end < text.length) {
            val cp = text.codePointAt(end)
            val size = utf8Size(cp)
            if (bytes + size > maxBytes) break
            bytes += size
            end += Character.charCount(cp)
        }
        return text.substring(0, end)
    }

    private fun utf8Size(codePoint: Int): Int = when {
        codePoint < 0x80 -> 1
        codePoint < 0x800 -> 2
        codePoint < 0x10000 -> 3
        else -> 4
    }

    private fun protectReserved(name: String): String {
        val stem = name.substringBefore('.').trimEnd(' ')
        return if (stem.uppercase(Locale.ROOT) in RESERVED) "_$name" else name
    }
}
