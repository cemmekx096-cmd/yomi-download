// app/src/main/java/id/yomi/app/local/LocalScanBuilder.kt
package id.yomi.app.local

import id.yomi.app.library.EpisodeNumbers

/**
 * Menyusun anime lokal dari hasil pindai: tiap subfolder adalah satu anime, tiap file video di
 * dalamnya satu episode (urutan alami nama file). Folder tanpa video dilewati. Murni.
 */
object LocalScanBuilder {

    fun build(folders: List<ScannedFolder>): List<LocalSeriesData> = folders
        .filterNot { LocalFileNames.isHidden(it.name) || it.name.isBlank() }
        .sortedWith(compareBy(LocalFileNames.natural) { it.name })
        .mapNotNull { folder ->
            val videos = folder.files
                .filter { !LocalFileNames.isHidden(it.name) && LocalFileNames.isVideo(it.name) }
                .sortedWith(compareBy(LocalFileNames.natural) { it.name })
            if (videos.isEmpty()) return@mapNotNull null
            val cover = folder.files
                .filter { !LocalFileNames.isHidden(it.name) && LocalFileNames.isCover(it.name) }
                .minByOrNull { LocalFileNames.coverRank(it.name) }
            LocalSeriesData(
                seriesId = LocalIds.series(folder.name),
                title = folder.name,
                coverUri = cover?.uri,
                episodes = videos.mapIndexed { index, f ->
                    val title = LocalFileNames.stripExtension(f.name)
                    LocalEpisodeData(
                        episodeId = LocalIds.episode(f.uri),
                        uri = f.uri,
                        title = title,
                        number = EpisodeNumbers.resolve(-1f, title, index),
                        sortIndex = index,
                        modifiedAtMillis = f.modifiedAtMillis,
                    )
                },
            )
        }
}
