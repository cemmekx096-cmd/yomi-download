// app/src/main/java/id/yomi/app/player/PlayableFile.kt
package id.yomi.app.player

/** Pemeriksaan file hasil unduhan sebelum diputar. Murni dan teruji. */
object PlayableFile {

    /** Pesan untuk pengguna bila file tidak bisa diputar, null bila boleh dilanjutkan. */
    fun problem(path: String?, exists: Boolean): String? = when {
        path.isNullOrBlank() -> "Lokasi file tidak diketahui."
        !exists -> "File video tidak ditemukan. Mungkin sudah dihapus atau dipindahkan."
        else -> null
    }

    /** Nama file tanpa folder dan tanpa ekstensi, untuk judul. */
    fun titleOf(path: String): String {
        val name = path.trimEnd('/').substringAfterLast('/')
        val stem = name.substringBeforeLast('.', name)
        return stem.ifBlank { name }
    }
}
