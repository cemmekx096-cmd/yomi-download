// app/src/main/java/id/yomi/app/download/storage/StoragePaths.kt
package id.yomi.app.download.storage

/**
 * Menghitung nama folder, nama file, dan folder sementara untuk satu task (blueprint 1.9).
 *
 * Murni (tanpa Android, tanpa I/O): daftar nama yang sudah ada diberikan oleh pemanggil.
 * Pemanggil wajib menyertakan juga nama yang sudah dipesan task lain yang belum selesai di folder
 * yang sama, supaya dua task yang dibuat bersamaan tidak mendapat nama yang sama.
 *
 * Bentuk hasil akhir: <root>/<Judul Anime>/<Judul Anime> - E01.<ext>
 */
object StoragePaths {

    /** Batas byte bagian judul pada nama; menyisakan ruang untuk " - E01", ekstensi, dan " (n)". */
    const val TITLE_MAX_BYTES = 100

    /** Nama file sementara untuk unduhan satu file utuh (HTTP). */
    const val TEMP_MEDIA_FILE_NAME = "media.part"

    private const val EPISODE_TITLE_MAX_BYTES = 60
    private const val MAX_EPISODE_NUMBER = 10_000f
    private const val TEMP_ROOT = "tmp"
    private const val MAX_STEM_EXTENSION_LENGTH = 8
    private const val MAX_TAG_LENGTH = 12

    data class PlannedPaths(
        /** Nama folder judul di bawah root tujuan. */
        val seriesFolder: String,
        /** Nama file hasil akhir, sudah unik terhadap nama yang diberikan. */
        val fileName: String,
        /** Folder sementara relatif terhadap folder data app, mis. "tmp/42". */
        val tempDir: String,
    )

    /** Satu-satunya pintu masuk saat membuat task: semua path dihitung di sini, sekali. */
    fun planPaths(
        seriesTitle: String,
        episodeNumber: Float?,
        episodeTitle: String?,
        extension: String,
        existingNames: Collection<String>,
        taskId: Long,
    ): PlannedPaths {
        val base = baseName(seriesTitle, episodeNumber, episodeTitle)
        return PlannedPaths(
            seriesFolder = seriesFolderName(seriesTitle),
            fileName = FileNameSanitizer.uniqueFileName(base, extension, existingNames),
            tempDir = tempDir(taskId),
        )
    }

    fun seriesFolderName(seriesTitle: String): String =
        FileNameSanitizer.sanitize(seriesTitle, TITLE_MAX_BYTES)

    /** "<Judul Anime> - E01", tanpa ekstensi. */
    fun baseName(seriesTitle: String, episodeNumber: Float?, episodeTitle: String?): String =
        seriesFolderName(seriesTitle) + " - " + episodeLabel(episodeNumber, episodeTitle)

    /**
     * Nomor valid (0 sampai di bawah 10000): "E01", "E12", "E100", "E05.5".
     * Nomor tidak ada atau tidak valid (null, negatif, NaN, tak hingga): pakai judul episode
     * yang sudah dibersihkan, atau "Episode" bila judul juga kosong.
     */
    fun episodeLabel(episodeNumber: Float?, episodeTitle: String?): String {
        val valid = episodeNumber != null &&
            episodeNumber.isFinite() &&
            episodeNumber >= 0f &&
            episodeNumber < MAX_EPISODE_NUMBER
        if (valid) return "E" + formatNumber(episodeNumber!!)
        return FileNameSanitizer.sanitize(episodeTitle.orEmpty(), EPISODE_TITLE_MAX_BYTES, fallback = "Episode")
    }

    /** Folder sementara milik satu task. Unik per task, jadi unduhan bersamaan tidak bentrok. */
    fun tempDir(taskId: Long): String {
        require(taskId >= 0) { "taskId tidak boleh negatif: $taskId" }
        return "$TEMP_ROOT/$taskId"
    }

    /** Nama file sementara satu segmen HLS. Track berbeda (video, audio) memakai [trackIndex] berbeda. */
    fun segmentFileName(trackIndex: Int, partIndex: Int): String {
        require(trackIndex >= 0 && partIndex >= 0) { "indeks tidak boleh negatif: $trackIndex, $partIndex" }
        return "t${trackIndex}_seg_${partIndex.toString().padStart(5, '0')}"
    }

    /**
     * Nama file pendamping (subtitle, audio terpisah) yang mengikuti nama video (blueprint bagian 3).
     * Contoh: ("Judul - E01.mkv", "id", "srt") menjadi "Judul - E01.id.srt".
     * [tag] kosong berarti tanpa penanda bahasa.
     */
    fun sidecarFileName(videoFileName: String, tag: String, extension: String): String {
        val cleanTag = tag.lowercase()
            .filter { it in 'a'..'z' || it in '0'..'9' || it == '-' }
            .take(MAX_TAG_LENGTH)
        val ext = FileNameSanitizer.sanitizeExtension(extension)
        return buildString {
            append(stripExtension(videoFileName))
            if (cleanTag.isNotEmpty()) append('.').append(cleanTag)
            if (ext.isNotEmpty()) append('.').append(ext)
        }
    }

    // ---------------------------------------------------------------- internal

    private fun formatNumber(number: Float): String {
        val plain = number.toBigDecimal().stripTrailingZeros().toPlainString()
        val intPart = plain.substringBefore('.').padStart(2, '0')
        val fraction = plain.substringAfter('.', "")
        return if (fraction.isEmpty()) intPart else "$intPart.$fraction"
    }

    /**
     * Membuang ekstensi hanya bila bagian setelah titik terakhir terlihat seperti ekstensi
     * (1 sampai 8 huruf/angka ASCII). Judul yang mengandung titik, mis. "Mr. Robot - E01", aman.
     */
    private fun stripExtension(name: String): String {
        val dot = name.lastIndexOf('.')
        if (dot <= 0) return name
        val candidate = name.substring(dot + 1)
        val looksLikeExtension = candidate.length in 1..MAX_STEM_EXTENSION_LENGTH &&
            candidate.all { it.code < 128 && it.isLetterOrDigit() }
        return if (looksLikeExtension) name.substring(0, dot) else name
    }
}
