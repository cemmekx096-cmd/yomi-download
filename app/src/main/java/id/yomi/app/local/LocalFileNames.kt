// app/src/main/java/id/yomi/app/local/LocalFileNames.kt
package id.yomi.app.local

/** Aturan nama file untuk pemindaian folder lokal. Murni. */
object LocalFileNames {
    private val VIDEO = setOf("mkv", "mp4", "m4v", "webm", "avi", "mov", "ts", "flv", "3gp")
    private val IMAGE = setOf("jpg", "jpeg", "png", "webp")
    private val COVER_NAMES = listOf("cover", "poster", "folder", "thumb", "thumbnail")

    fun extension(name: String): String = name.substringAfterLast('.', "").lowercase()

    fun isVideo(name: String): Boolean = extension(name) in VIDEO

    fun stripExtension(name: String): String =
        if (name.contains('.') && name.substringAfterLast('.').length in 1..5) name.substringBeforeLast('.') else name

    /** True bila nama itu gambar sampul yang dikenal: cover/poster/folder/thumb(nail) berekstensi gambar. */
    fun isCover(name: String): Boolean =
        extension(name) in IMAGE && stripExtension(name).lowercase() in COVER_NAMES

    /** Urutan sampul yang dipilih bila ada beberapa: indeks lebih kecil lebih diutamakan. */
    fun coverRank(name: String): Int = COVER_NAMES.indexOf(stripExtension(name).lowercase())

    /**
     * Nama folder utama yang enak dibaca dari id dokumen SAF ("primary:Yomi/localanime" menjadi
     * "Yomi/localanime"). Bila bagian setelah titik dua kosong, dipakai "Penyimpanan utama".
     */
    fun folderLabel(treeDocumentId: String): String {
        val path = treeDocumentId.substringAfter(':', treeDocumentId).trim('/')
        return path.ifBlank { "Penyimpanan utama" }
    }

    /** Subfolder `localanime` di dalam folder root Yomi (huruf besar kecil diabaikan). */
    fun isLocalAnimeFolder(name: String): Boolean = name.trim().equals("localanime", ignoreCase = true)

    /** Folder dan file tersembunyi (diawali titik) diabaikan. */
    fun isHidden(name: String): Boolean = name.startsWith(".")

    /**
     * Urutan "alami": bagian angka dibandingkan sebagai bilangan ("ep2" sebelum "ep10"), huruf tanpa
     * membedakan besar kecil.
     */
    val natural: Comparator<String> = Comparator { a, b -> compareNatural(a, b) }

    private fun compareNatural(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                var ei = i
                while (ei < a.length && a[ei].isDigit()) ei++
                var ej = j
                while (ej < b.length && b[ej].isDigit()) ej++
                val na = a.substring(i, ei).trimStart('0')
                val nb = b.substring(j, ej).trimStart('0')
                if (na.length != nb.length) return na.length - nb.length
                val c = na.compareTo(nb)
                if (c != 0) return c
                i = ei
                j = ej
            } else {
                val c = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                if (c != 0) return c
                i++
                j++
            }
        }
        return (a.length - i) - (b.length - j)
    }
}
