// app/src/main/java/id/yomi/app/download/service/NoticeActionReceiver.kt
package id.yomi.app.download.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import id.yomi.app.App
import id.yomi.app.download.manager.DownloadTaskManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Menerima ketukan tombol di notifikasi dan meneruskannya ke manager unduhan lewat
 * [NoticeCommandRunner]. Bila perintah bisa membuat unduhan berjalan lagi, layanan latar
 * belakang juga dinyalakan (ketukan tombol notifikasi diperkirakan boleh memulai layanan dari
 * latar belakang; belum terbukti, jadi hasilnya dicatat di log).
 */
class NoticeActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val command = NoticeIntents.decode(intent)
        if (command == null) {
            Log.w(TAG, "aksi tidak dikenal: ${intent.action}")
            return
        }
        val appContext = context.applicationContext
        val engine = (appContext as App).engine
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val outcome = NoticeCommandRunner(ManagerTarget(engine.manager)).run(command)
                Log.i(TAG, outcome.message)
                if (outcome.mayStartWork) {
                    val started = DownloadService.start(appContext)
                    Log.i(TAG, "menyalakan layanan dari notifikasi: ${if (started) "diminta" else "ditolak"}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "perintah gagal: $command", e)
            } finally {
                pending.finish()
            }
        }
    }

    /** Menyambungkan [CommandTarget] ke manager sungguhan. */
    private class ManagerTarget(private val manager: DownloadTaskManager) : CommandTarget {
        override suspend fun pauseAll() = manager.pauseAll()
        override suspend fun resumeAll() = manager.resumeAll()
        override suspend fun resume(id: Long) = manager.resume(id)
        override suspend fun retry(id: Long) = manager.retry(id)
        override suspend fun continueWithoutTrack(id: Long): Boolean = manager.continueWithoutTrack(id)
    }

    private companion object {
        const val TAG = "YomiNotice"
    }
}
