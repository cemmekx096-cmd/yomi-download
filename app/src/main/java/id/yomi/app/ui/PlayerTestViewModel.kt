// app/src/main/java/id/yomi/app/ui/PlayerTestViewModel.kt
package id.yomi.app.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.media3.common.util.UnstableApi
import java.io.File
import id.yomi.app.App
import id.yomi.app.adapter.PlayDecision
import id.yomi.app.library.LibraryWatchStore
import id.yomi.app.player.ClockFormat
import id.yomi.app.player.PlayableFile
import id.yomi.app.player.PlayerInput
import id.yomi.app.player.IncognitoWatchStore
import id.yomi.app.player.PrefsWatchStore
import id.yomi.app.player.PlayerInputResult
import id.yomi.app.player.PlayerSource
import id.yomi.app.player.PlayerSources
import id.yomi.app.player.SubtitleSidecars
import id.yomi.app.player.SubtitleSource
import id.yomi.app.player.YomiPlayer

/** Penghubung layar uji pemutar: menyimpan isian dan membuat [YomiPlayer] sekali selama layar hidup. */
@UnstableApi
class PlayerTestViewModel(app: Application) : AndroidViewModel(app) {

    val player = YomiPlayer(
        app,
        LibraryWatchStore(
            IncognitoWatchStore(PrefsWatchStore(app)) { (app as App).settings.settings.value.incognito },
            (app as App).library,
            incognito = { (app as App).settings.settings.value.incognito },
        ),
    )

    /** Catatan singkat bila video dilanjutkan dari catatan tontonan, null bila mulai dari awal. */
    var resumeNote by mutableStateOf<String?>(null)
        private set

    /** Jumlah subtitle yang menyertai video yang sedang dimuat, dan apakah teksnya ditampilkan. */
    var subtitleCount by mutableStateOf(0)
        private set
    var subtitlesOn by mutableStateOf(true)
        private set

    fun toggleSubtitles() {
        subtitlesOn = !subtitlesOn
        player.setSubtitlesEnabled(subtitlesOn)
    }

    private fun startPlayback(source: PlayerSource, title: String, progressKey: String? = null) {
        subtitleCount = source.subtitles.size
        subtitlesOn = true
        val start = player.load(source, title, progressKey = progressKey)
        resumeNote = if (start > 0L) "Lanjut dari ${ClockFormat.format(start)}" else null
    }

    /** Memulai dari awal walau tadi dilanjutkan dari catatan. */
    fun restartFromBeginning() {
        player.seekTo(0L)
        resumeNote = null
    }

    var urlText by mutableStateOf("")
    var headersText by mutableStateOf("")

    /** Pesan galat isian, null bila tidak ada. */
    var message by mutableStateOf<String?>(null)
        private set

    fun playLink() {
        when (val r = PlayerInput.build(urlText, headersText)) {
            is PlayerInputResult.Bad -> message = r.message
            is PlayerInputResult.Ok -> {
                message = null
                startPlayback(r.source, PlayerInput.titleOf(r.source.uri))
            }
        }
    }

    fun playFile(uri: Uri) {
        message = null
        startPlayback(PlayerSources.local(uri.toString()), uri.lastPathSegment ?: "file")
    }

    /** Memutar streaming yang sudah diselesaikan dari sebuah episode. */
    fun playStream(source: PlayerSource, title: String, progressKey: String? = null) {
        message = null
        startPlayback(source, title, progressKey)
    }

    /** Memutar file hasil unduhan (path biasa). Bila file hilang, tampil pesan dan tidak ada yang diputar. */
    fun playPath(path: String, progressKey: String? = null) {
        val problem = PlayableFile.problem(path, File(path).isFile)
        if (problem != null) {
            message = problem
            return
        }
        message = null
        val file = File(path)
        val subtitles = SubtitleSidecars.matches(file.name, file.parentFile?.list()?.toList().orEmpty()).map { name ->
            SubtitleSource(
                uri = Uri.fromFile(File(file.parentFile, name)).toString(),
                mimeType = SubtitleSidecars.mimeOfName(name),
                language = SubtitleSidecars.languageOf(file.name, name),
            )
        }
        startPlayback(PlayerSources.local(Uri.fromFile(file).toString()).copy(subtitles = subtitles), PlayableFile.titleOf(path), progressKey = progressKey ?: PlayDecision.fileProgressKey(path))
    }

    override fun onCleared() {
        player.release()
    }
}
