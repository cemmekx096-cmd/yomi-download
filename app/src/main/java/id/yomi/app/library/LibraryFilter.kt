// app/src/main/java/id/yomi/app/library/LibraryFilter.kt
package id.yomi.app.library

import id.yomi.app.contract.LibraryQuery

/** Penggabung dan pemecah daftar genre yang disimpan sebagai satu teks (dipisah baris baru). */
object GenreCodec {
    private const val SEP = '\n'

    fun encode(genres: List<String>): String =
        genres.map { it.trim().replace(SEP, ' ') }.filter { it.isNotEmpty() }.distinct().joinToString(SEP.toString())

    fun decode(text: String): List<String> =
        if (text.isEmpty()) emptyList() else text.split(SEP).map { it.trim() }.filter { it.isNotEmpty() }
}

/** Pencarian teks dan klik genre di Home. Murni. */
object LibraryFilter {

    /**
     * Teks: cocok bila judul memuat teks (huruf besar-kecil diabaikan, spasi tepi dibuang).
     * Genre: cocok bila salah satu genre sama persis (huruf besar-kecil diabaikan). Keduanya harus cocok.
     * Teks atau genre kosong diabaikan.
     */
    fun matches(title: String, genres: List<String>, query: LibraryQuery): Boolean {
        val text = query.text?.trim().orEmpty()
        if (text.isNotEmpty() && !title.contains(text, ignoreCase = true)) return false
        val genre = query.genre?.trim().orEmpty()
        if (genre.isNotEmpty() && genres.none { it.equals(genre, ignoreCase = true) }) return false
        return true
    }
}
