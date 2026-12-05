// app/src/main/java/id/yomi/app/download/tracks/TrackPlan.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.model.TrackKind

/** Satu track yang akan diunduh. [hls] true bila link berupa playlist m3u8. */
data class TrackSpec(val kind: TrackKind, val url: String, val hls: Boolean, val extension: String)

/**
 * Rencana satu tugas: satu video, dan bila ada satu audio dan satu subtitle. [tracks] sudah berurutan
 * menurut urutan unduh: audio, subtitle, lalu video.
 */
data class TrackPlan(val groupId: String, val tracks: List<TrackSpec>) {
    val video: TrackSpec get() = tracks.first { it.kind == TrackKind.VIDEO }
    val audio: TrackSpec? get() = tracks.firstOrNull { it.kind == TrackKind.AUDIO }
    val subtitle: TrackSpec? get() = tracks.firstOrNull { it.kind == TrackKind.SUBTITLE }
}

sealed interface PlanResult {
    class Ok(val plans: List<TrackPlan>) : PlanResult
    class Invalid(val problems: List<String>) : PlanResult
}

/**
 * Mengelompokkan link bertanda per id menjadi rencana tugas. Satu id menjadi satu tugas. Tiap id harus
 * punya tepat satu video; audio dan subtitle boleh tidak ada, tetapi tidak boleh ganda (untuk unduhan
 * cukup satu audio dan satu subtitle). Semua masalah dilaporkan sekaligus.
 */
object TrackPlanner {
    private val ORDER = listOf(TrackKind.AUDIO, TrackKind.SUBTITLE, TrackKind.VIDEO)
    private val SUBTITLE_EXTENSIONS = setOf("srt", "vtt", "ass", "ssa", "sub", "ttml", "dfxp", "smi")
    private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "ts", "m4v", "mov", "avi", "flv")
    private val AUDIO_EXTENSIONS = setOf("m4a", "aac", "mp3", "ogg", "opus", "mka", "flac", "wav", "ac3", "eac3")

    fun plan(parse: TaggedParse): PlanResult {
        if (!parse.ok) return PlanResult.Invalid(parse.problems)
        if (parse.links.isEmpty()) return PlanResult.Invalid(listOf("Tidak ada link. Tulis satu per baris, contoh 08539_v:https://situs.com/video.m3u8"))

        val groups = LinkedHashMap<String, MutableList<TaggedLink>>()
        for (link in parse.links) groups.getOrPut(link.id) { ArrayList() }.add(link)

        val problems = ArrayList<String>()
        val plans = ArrayList<TrackPlan>()
        for ((id, links) in groups) {
            val name = if (id.isEmpty()) "(tanpa id)" else "'$id'"
            var ok = true
            for (tag in TrackTag.entries) {
                val same = links.filter { it.tag == tag }
                if (same.size > 1) {
                    problems += "Id $name: tag ${tag.letter} ganda (baris ${same.joinToString(", ") { it.line.toString() }}). Satu tugas hanya memuat satu ${tagName(tag)}."
                    ok = false
                }
            }
            if (links.none { it.tag == TrackTag.VIDEO }) {
                problems += "Id $name: tidak ada link video (tag v)."
                ok = false
            }
            if (!ok) continue
            val specs = links.map { spec(it.tag.kind, it.url) }
            plans += TrackPlan(id, specs.sortedBy { ORDER.indexOf(it.kind) })
        }
        return if (problems.isEmpty()) PlanResult.Ok(plans) else PlanResult.Invalid(problems)
    }

    private fun tagName(tag: TrackTag) = when (tag) {
        TrackTag.VIDEO -> "video"
        TrackTag.AUDIO -> "audio"
        TrackTag.SUBTITLE -> "subtitle"
    }

    fun spec(kind: TrackKind, url: String): TrackSpec {
        val path = url.substringBefore('#').substringBefore('?')
        val lower = path.lowercase()
        val hls = lower.endsWith(".m3u8") || lower.endsWith(".m3u")
        return TrackSpec(kind, url, hls, extensionFor(kind, path, hls))
    }

    /**
     * Ekstensi file hasil. HLS menjadi ts (hasil gabungan aliran). Bila ekstensi di link tidak dikenal,
     * memakai bawaan: mp4 untuk video, m4a untuk audio, srt untuk subtitle. Bawaan srt hanyalah tebakan;
     * subtitle sebenarnya bisa vtt atau ass bila link tidak berekstensi.
     */
    internal fun extensionFor(kind: TrackKind, path: String, hls: Boolean): String {
        if (hls) return "ts"
        val last = path.substringAfter("://").substringAfter('/', "").substringAfterLast('/')
        val ext = if (last.contains('.')) last.substringAfterLast('.').lowercase() else ""
        return when (kind) {
            TrackKind.VIDEO -> if (ext in VIDEO_EXTENSIONS) ext else "mp4"
            TrackKind.AUDIO -> if (ext in AUDIO_EXTENSIONS) ext else "m4a"
            TrackKind.SUBTITLE -> if (ext in SUBTITLE_EXTENSIONS) ext else "srt"
        }
    }
}
