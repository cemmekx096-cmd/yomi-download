// app/src/main/java/id/yomi/app/ui/AnimeRoute.kt
package id.yomi.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SourceId
import id.yomi.app.library.SeriesIds
import id.yomi.app.ui.anime.AnimeHost
import id.yomi.app.ui.anime.AnimeNavigation

/**
 * Halaman anime versi UI baru untuk anime yang sudah ada di pustaka (disukai, diperbarui, riwayat,
 * unduhan, lokal). Memutar episode lewat [AnimePlayViewModel]. Tombol Unduh sementara membuka halaman
 * anime lama (yang punya dialog unduh lengkap) sampai dialog Unduh baru selesai.
 */
@Composable
fun AnimeRoute(
    seriesId: String,
    onBack: () -> Unit,
    onPlay: (PlayRequest) -> Unit,
    onOpenLegacy: (sourceKey: String, ref: String) -> Unit,
    onOpenSource: (sourceKey: String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val player: AnimePlayViewModel = viewModel()

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    LaunchedEffect(player.error) {
        player.error?.let {
            toast(it)
            player.error = null
        }
    }

    val navigation = remember(seriesId) {
        object : AnimeNavigation {
            override fun back() = onBack()
            override fun openSource(id: SourceId) = onOpenSource(id.value)
            override fun searchGenre(genre: String, inLibrary: Boolean) = toast("Cari berdasarkan genre belum tersedia.")
            override fun alternatives() = toast("Alternatif sumber belum tersedia.")
            override fun saveCover() = toast("Simpan sampul belum tersedia.")
            override fun downloadDialog() {
                val parsed = SeriesIds.parse(seriesId)
                if (parsed == null || parsed.first == "local") {
                    toast("Anime dari perangkat tidak bisa diunduh.")
                } else {
                    toast("Unduh dari halaman anime lama (dialog baru menyusul).")
                    onOpenLegacy(parsed.first, parsed.second)
                }
            }
            override fun filter() = Unit
            override fun settings() = onOpenSettings()
            override fun play(episodeId: EpisodeId) {
                player.play(episodeId.value, onPlay)
            }
        }
    }

    AnimeHost(seriesId = SeriesId(seriesId), navigation = navigation)

    player.pending?.let { choice ->
        AlertDialog(
            onDismissRequest = { player.dismiss() },
            title = { Text("Putar dengan kualitas") },
            text = {
                LazyColumn {
                    items(choice.options) { option ->
                        TextButton(onClick = { player.choose(option) }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = option.label + if (option == choice.recommended) "   (disarankan)" else "",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { player.dismiss() }) { Text("Batal") } },
        )
    }
}
