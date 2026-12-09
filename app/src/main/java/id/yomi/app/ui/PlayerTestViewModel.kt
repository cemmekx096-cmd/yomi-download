// app/src/main/java/id/yomi/app/ui/PlayerTestViewModel.kt
package id.yomi.app.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.media3.common.util.UnstableApi
import id.yomi.app.player.PlayerInput
import id.yomi.app.player.PlayerInputResult
import id.yomi.app.player.PlayerSources
import id.yomi.app.player.YomiPlayer

/** Penghubung layar uji pemutar: menyimpan isian dan membuat [YomiPlayer] sekali selama layar hidup. */
@UnstableApi
class PlayerTestViewModel(app: Application) : AndroidViewModel(app) {

    val player = YomiPlayer(app)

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
                player.load(r.source, PlayerInput.titleOf(r.source.uri))
            }
        }
    }

    fun playFile(uri: Uri) {
        message = null
        player.load(PlayerSources.local(uri.toString()), uri.lastPathSegment ?: "file")
    }

    override fun onCleared() {
        player.release()
    }
}
