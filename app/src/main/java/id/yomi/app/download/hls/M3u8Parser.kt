// app/src/main/java/id/yomi/app/download/hls/M3u8Parser.kt
package id.yomi.app.download.hls

/**
 * Mengubah teks playlist HLS menjadi model data. Fungsi murni: tidak ada jaringan, tidak ada Android.
 * Ditulis dari RFC 8216 (bagian 4 dan 5). Sengaja toleran terhadap penyimpangan kecil yang umum di
 * playlist nyata (CRLF, BOM, baris kosong, tag tak dikenal, IV pendek), dan mencatatnya di
 * [ParseOutcome.Success.warnings]. Yang tidak bisa dipakai sama sekali menjadi [ParseOutcome.Failure].
 *
 * Tidak mengambil keputusan kebijakan: playlist live (tanpa ENDLIST) tetap berhasil di-parse dan
 * ditandai lewat [MediaPlaylist.isLive]; penolakannya urusan pemanggil.
 */
object M3u8Parser {

    private val LINE_BREAK = Regex("\r\n|\n|\r")

    /** [baseUrl] adalah URL playlist itu sendiri, dipakai menyusun URL absolut segmen dan variant. */
    fun parse(text: String, baseUrl: String, bareHosts: Boolean = true): ParseOutcome {
        val lines = text.removePrefix("﻿").split(LINE_BREAK).map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty() || !lines.first().startsWith("#EXTM3U")) {
            return ParseOutcome.Failure("Bukan playlist M3U8: baris pertama bukan #EXTM3U.")
        }
        val warnings = ArrayList<String>()
        val resolve = { ref: String ->
            val full = UrlResolver.resolve(baseUrl, ref, bareHosts)
            if (bareHosts && UrlResolver.looksLikeBareHost(ref)) warnings += "URL tanpa skema dianggap host: $ref"
            full
        }
        val isMaster = lines.any { it.startsWith("#EXT-X-STREAM-INF") }
        val isMedia = lines.any { it.startsWith("#EXTINF") }
        if (isMaster && isMedia) warnings += "Playlist berisi STREAM-INF dan EXTINF sekaligus; dianggap master."
        return when {
            isMaster -> parseMaster(lines, resolve, warnings)
            isMedia -> parseMedia(lines, resolve, warnings)
            else -> ParseOutcome.Failure("Playlist tidak berisi variant maupun segmen.")
        }
    }

    // ------------------------------------------------------------ master

    private fun parseMaster(lines: List<String>, resolve: (String) -> String, warnings: MutableList<String>): ParseOutcome {
        val variants = ArrayList<HlsVariant>()
        val renditions = ArrayList<HlsRendition>()
        var pending: Map<String, String>? = null
        for (line in lines) {
            when {
                line.startsWith("#EXT-X-STREAM-INF:") -> pending = AttributeList.parse(line.substringAfter(':'))
                line.startsWith("#EXT-X-MEDIA:") -> renditions += rendition(AttributeList.parse(line.substringAfter(':')), resolve)
                line.startsWith("#") -> Unit
                else -> {
                    val attrs = pending
                    if (attrs == null) {
                        warnings += "Baris URI tanpa STREAM-INF diabaikan: $line"
                    } else {
                        variants += variant(attrs, resolve(line))
                        pending = null
                    }
                }
            }
        }
        if (pending != null) warnings += "STREAM-INF terakhir tanpa URI diabaikan."
        if (variants.isEmpty()) return ParseOutcome.Failure("Master playlist tidak punya variant.")
        return ParseOutcome.Success(MasterPlaylist(variants, renditions), warnings)
    }

    private fun variant(a: Map<String, String>, uri: String): HlsVariant {
        val size = AttributeList.parseResolution(a["RESOLUTION"])
        return HlsVariant(
            uri = uri,
            bandwidth = a["BANDWIDTH"]?.toLongOrNull(),
            averageBandwidth = a["AVERAGE-BANDWIDTH"]?.toLongOrNull(),
            width = size?.first,
            height = size?.second,
            codecs = a["CODECS"],
            frameRate = a["FRAME-RATE"]?.toDoubleOrNull(),
            audioGroup = a["AUDIO"],
            subtitleGroup = a["SUBTITLES"],
        )
    }

    private fun rendition(a: Map<String, String>, resolve: (String) -> String): HlsRendition {
        val type = when (a["TYPE"]?.uppercase()) {
            "AUDIO" -> RenditionType.AUDIO
            "VIDEO" -> RenditionType.VIDEO
            "SUBTITLES" -> RenditionType.SUBTITLES
            "CLOSED-CAPTIONS" -> RenditionType.CLOSED_CAPTIONS
            else -> RenditionType.OTHER
        }
        return HlsRendition(
            type = type,
            groupId = a["GROUP-ID"],
            name = a["NAME"],
            language = a["LANGUAGE"],
            uri = a["URI"]?.takeIf { it.isNotBlank() }?.let(resolve),
            isDefault = a["DEFAULT"].equals("YES", ignoreCase = true),
            autoSelect = a["AUTOSELECT"].equals("YES", ignoreCase = true),
        )
    }

    // ------------------------------------------------------------ media

    /** Rentang dari tag BYTERANGE sebelum offset-nya dihitung. */
    private class RawRange(val length: Long, val offset: Long?)

    private fun parseMedia(lines: List<String>, resolve: (String) -> String, warnings: MutableList<String>): ParseOutcome {
        var version: Int? = null
        var targetDuration: Int? = null
        var mediaSequence = 0L
        var endList = false
        var playlistType: String? = null
        var key: HlsKey? = null
        var map: HlsMap? = null
        var duration: Double? = null
        var range: RawRange? = null
        var discontinuity = false
        val segments = ArrayList<HlsSegment>()

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-VERSION:") -> version = line.substringAfter(':').trim().toIntOrNull()
                line.startsWith("#EXT-X-TARGETDURATION:") -> targetDuration = line.substringAfter(':').trim().toIntOrNull()
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> mediaSequence = line.substringAfter(':').trim().toLongOrNull() ?: 0L
                line.startsWith("#EXT-X-PLAYLIST-TYPE:") -> playlistType = line.substringAfter(':').trim().uppercase()
                line == "#EXT-X-ENDLIST" -> endList = true
                line.startsWith("#EXT-X-DISCONTINUITY-SEQUENCE") -> Unit
                line == "#EXT-X-DISCONTINUITY" -> discontinuity = true
                line.startsWith("#EXTINF:") -> {
                    val value = line.substringAfter(':').substringBefore(',').trim()
                    duration = value.toDoubleOrNull() ?: run {
                        warnings += "Durasi EXTINF tidak terbaca ($value), dianggap 0."
                        0.0
                    }
                }
                line.startsWith("#EXT-X-BYTERANGE:") -> {
                    range = rawRange(line.substringAfter(':'))
                    if (range == null) warnings += "BYTERANGE tidak terbaca: $line"
                }
                line.startsWith("#EXT-X-KEY:") -> key = key(AttributeList.parse(line.substringAfter(':')), resolve, warnings)
                line.startsWith("#EXT-X-MAP:") -> map = map(AttributeList.parse(line.substringAfter(':')), resolve, warnings)
                line.startsWith("#") -> Unit
                else -> {
                    val d = duration
                    if (d == null) {
                        warnings += "URI tanpa EXTINF diabaikan: $line"
                    } else {
                        val uri = resolve(line)
                        segments += HlsSegment(
                            index = segments.size,
                            sequenceNumber = mediaSequence + segments.size,
                            uri = uri,
                            durationSec = d,
                            byteRange = range?.let { absoluteRange(it, uri, segments.lastOrNull(), warnings) },
                            key = key,
                            map = map,
                            discontinuity = discontinuity,
                        )
                    }
                    duration = null
                    range = null
                    discontinuity = false
                }
            }
        }
        if (duration != null) warnings += "EXTINF terakhir tanpa URI diabaikan (playlist terpotong?)."
        if (!endList) warnings += "Tidak ada #EXT-X-ENDLIST: live atau playlist terpotong."
        if (segments.isEmpty()) return ParseOutcome.Failure("Media playlist tidak punya segmen.")
        return ParseOutcome.Success(MediaPlaylist(version, targetDuration, mediaSequence, endList, playlistType, segments), warnings)
    }

    private fun rawRange(value: String): RawRange? {
        val length = value.substringBefore('@').trim().toLongOrNull() ?: return null
        if (length < 0) return null
        val offsetText = value.substringAfter('@', "").trim()
        val offset = if (offsetText.isEmpty()) null else (offsetText.toLongOrNull() ?: return null)
        return RawRange(length, offset)
    }

    /** Tanpa offset, rentang dimulai tepat setelah rentang segmen sebelumnya di sumber yang sama (RFC 8216 4.3.2.2). */
    private fun absoluteRange(raw: RawRange, uri: String, previous: HlsSegment?, warnings: MutableList<String>): ByteRange {
        val explicit = raw.offset
        if (explicit != null) return ByteRange(raw.length, explicit)
        val prev = previous?.byteRange
        if (previous != null && prev != null && previous.uri == uri) return ByteRange(raw.length, prev.endExclusive)
        warnings += "BYTERANGE tanpa offset dan tanpa segmen sebelumnya di sumber yang sama; offset dianggap 0."
        return ByteRange(raw.length, 0L)
    }

    private fun key(a: Map<String, String>, resolve: (String) -> String, warnings: MutableList<String>): HlsKey? {
        val method = a["METHOD"]?.uppercase()
        if (method == null) {
            warnings += "EXT-X-KEY tanpa METHOD diabaikan."
            return null
        }
        if (method == "NONE") return null
        val rawIv = a["IV"]
        val iv = rawIv?.trim()?.removePrefix("0x")?.removePrefix("0X")?.lowercase()
        val validIv = iv?.takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }
        if (rawIv != null && validIv == null) warnings += "IV tidak valid, memakai IV dari nomor urut: $rawIv"
        return HlsKey(method, a["URI"]?.takeIf { it.isNotBlank() }?.let(resolve), validIv, a["KEYFORMAT"])
    }

    private fun map(a: Map<String, String>, resolve: (String) -> String, warnings: MutableList<String>): HlsMap? {
        val uri = a["URI"]?.takeIf { it.isNotBlank() }
        if (uri == null) {
            warnings += "EXT-X-MAP tanpa URI diabaikan."
            return null
        }
        val raw = a["BYTERANGE"]?.let { rawRange(it) }
        return HlsMap(resolve(uri), raw?.let { ByteRange(it.length, it.offset ?: 0L) })
    }
}
