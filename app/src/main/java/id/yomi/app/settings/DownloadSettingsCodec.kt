// app/src/main/java/id/yomi/app/settings/DownloadSettingsCodec.kt
package id.yomi.app.settings

import id.yomi.app.contract.DownloadSettings
import id.yomi.app.contract.FileFormat
import id.yomi.app.contract.QualityPreference

/** Pengaturan unduhan <-> peta teks. */
internal object DownloadSettingsCodec {

    fun encode(s: DownloadSettings, w: KvWriter) {
        w.put("downloads.wifiOnly", s.wifiOnly)
        w.putInt("downloads.speedLimitKbps", s.speedLimitKbps)
        w.put("downloads.maxConcurrentTasks", s.maxConcurrentTasks)
        w.put("downloads.connectionsPerFile", s.connectionsPerFile)
        w.put("downloads.hlsParallelSegments", s.hlsParallelSegments)
        w.put("downloads.episodesPerBatch", s.episodesPerBatch)
        w.put("downloads.defaultFormat", s.defaultFormat)
        w.put("downloads.defaultQuality", s.defaultQuality)
        w.put("downloads.autoDeleteAfterWatched", s.autoDeleteAfterWatched)
        w.put("downloads.downloadNextWhileWatching", s.downloadNextWhileWatching)
        w.putInt("downloads.preferredHeight", s.preferredHeight)
        w.putList("downloads.preferredProviders", s.preferredProviders)
    }

    fun decode(r: KvReader): DownloadSettings {
        val d = DownloadSettings()
        // Batas kecepatan nol atau kurang berarti tanpa batas.
        val speed = r.intOrNull("downloads.speedLimitKbps", d.speedLimitKbps, 0..10_000_000)?.takeIf { it > 0 }
        return DownloadSettings(
            wifiOnly = r.bool("downloads.wifiOnly", d.wifiOnly),
            speedLimitKbps = speed,
            maxConcurrentTasks = r.int("downloads.maxConcurrentTasks", d.maxConcurrentTasks, 1..8),
            connectionsPerFile = r.int("downloads.connectionsPerFile", d.connectionsPerFile, 1..16),
            hlsParallelSegments = r.int("downloads.hlsParallelSegments", d.hlsParallelSegments, 1..32),
            episodesPerBatch = r.int("downloads.episodesPerBatch", d.episodesPerBatch, 1..50),
            defaultFormat = r.enum("downloads.defaultFormat", FileFormat.AUTO),
            defaultQuality = r.enum("downloads.defaultQuality", QualityPreference.HIGHEST),
            autoDeleteAfterWatched = r.bool("downloads.autoDeleteAfterWatched", d.autoDeleteAfterWatched),
            downloadNextWhileWatching = r.bool("downloads.downloadNextWhileWatching", d.downloadNextWhileWatching),
            preferredHeight = r.intOrNull("downloads.preferredHeight", d.preferredHeight, 1..10_000),
            preferredProviders = r.list("downloads.preferredProviders", d.preferredProviders),
        )
    }
}
