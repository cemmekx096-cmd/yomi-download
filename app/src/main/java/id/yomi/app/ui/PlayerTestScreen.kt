// app/src/main/java/id/yomi/app/ui/PlayerTestScreen.kt
package id.yomi.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import id.yomi.app.contract.PlayerPhase
import id.yomi.app.player.ClockFormat

/**
 * Layar uji pemutar (sementara): tempel link (opsional header), atau pilih file dari HP, lalu putar.
 * Kontrol bawaan PlayerView dipakai dulu; kontrol buatan sendiri menyusul di tahap berikutnya.
 */
@UnstableApi
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerTestScreen(vm: PlayerTestViewModel = viewModel()) {
    val state by vm.player.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // Jeda saat app ke latar belakang (pemutaran latar belakang belum ada).
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) vm.player.pause()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    // Permintaan "putar ini" dari layar lain: diambil sekali lalu dikosongkan.
    val pending by PendingPlay.request.collectAsStateWithLifecycle()
    LaunchedEffect(pending) {
        pending?.let { req ->
            PendingPlay.request.value = null
            when (req) {
                is PlayRequest.File -> vm.playPath(req.path, req.progressKey)
                is PlayRequest.Stream -> vm.playStream(req.source, req.title, req.progressKey)
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.playFile(uri)
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Putar (uji)") }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val context = LocalContext.current
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
                factory = {
                    PlayerView(context).apply {
                        useController = true
                        player = vm.player.exo
                    }
                },
                onRelease = { it.player = null },
            )

            Text(statusLine(state.phase, state.positionMs, state.durationMs, state.bufferedMs, state.isBuffering))
            vm.resumeNote?.let { note ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(note, modifier = Modifier.padding(top = 10.dp))
                    OutlinedButton(onClick = { vm.restartFromBeginning() }) { Text("Dari awal") }
                }
            }
            state.error?.let { err ->
                Text(err.message, color = MaterialTheme.colorScheme.error)
                if (err.canRetry) OutlinedButton(onClick = { vm.player.retry() }) { Text("Coba lagi") }
            }

            OutlinedTextField(
                value = vm.urlText,
                onValueChange = { vm.urlText = it },
                label = { Text("Link video (http/https)") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = vm.headersText,
                onValueChange = { vm.headersText = it },
                label = { Text("Header (opsional, satu per baris: Nama: nilai)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            vm.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.playLink() }) { Text("Putar link") }
                OutlinedButton(onClick = { picker.launch(arrayOf("video/*")) }) { Text("Pilih file") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vm.subtitleCount > 0) {
                    OutlinedButton(onClick = { vm.toggleSubtitles() }) {
                        Text(if (vm.subtitlesOn) "Subtitle: nyala" else "Subtitle: mati")
                    }
                }
                OutlinedButton(onClick = { vm.player.seekBy(-10_000) }) { Text("-10 dtk") }
                OutlinedButton(onClick = { vm.player.seekBy(10_000) }) { Text("+10 dtk") }
            }
        }
    }
}

private fun statusLine(phase: PlayerPhase, pos: Long, dur: Long, buffered: Long, buffering: Boolean): String {
    val name = when (phase) {
        PlayerPhase.IDLE -> "Belum memutar"
        PlayerPhase.LOADING -> "Memuat..."
        PlayerPhase.READY -> "Siap"
        PlayerPhase.ENDED -> "Selesai"
        PlayerPhase.ERROR -> "Gagal"
    }
    val times = if (phase == PlayerPhase.IDLE) "" else
        "  ${ClockFormat.format(pos)} / ${ClockFormat.format(dur)}  (buffer sampai ${ClockFormat.format(buffered)})"
    return name + (if (buffering && phase != PlayerPhase.LOADING) " (buffering)" else "") + times
}
