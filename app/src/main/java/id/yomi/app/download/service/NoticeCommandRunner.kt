// app/src/main/java/id/yomi/app/download/service/NoticeCommandRunner.kt
package id.yomi.app.download.service

/** Yang dibutuhkan runner dari manager unduhan. Dipisah supaya bisa dites tanpa Android. */
interface CommandTarget {
    suspend fun pauseAll()
    suspend fun resumeAll()
    suspend fun resume(id: Long)
    suspend fun retry(id: Long)

    /** False bila tugas tidak sedang menunggu pilihan (sudah dipilih dari tempat lain). */
    suspend fun continueWithoutTrack(id: Long): Boolean
}

/**
 * @property message catatan untuk log.
 * @property mayStartWork true bila perintah mungkin membuat unduhan berjalan lagi sehingga layanan latar belakang perlu dinyalakan.
 */
data class CommandOutcome(val message: String, val mayStartWork: Boolean)

/** Menjalankan [NoticeCommand] pada manager. Murni dan teruji. */
class NoticeCommandRunner(private val target: CommandTarget) {

    suspend fun run(command: NoticeCommand): CommandOutcome = when (command) {
        NoticeCommand.PauseAll -> {
            target.pauseAll()
            CommandOutcome("jeda semua", mayStartWork = false)
        }
        NoticeCommand.ResumeAll -> {
            target.resumeAll()
            CommandOutcome("lanjut semua", mayStartWork = true)
        }
        is NoticeCommand.Resume -> {
            target.resume(command.taskId)
            CommandOutcome("coba lagi (lanjut) #${command.taskId}", mayStartWork = true)
        }
        is NoticeCommand.Retry -> {
            target.retry(command.taskId)
            CommandOutcome("coba lagi (ulang) #${command.taskId}", mayStartWork = true)
        }
        is NoticeCommand.SkipTrack -> {
            val done = target.continueWithoutTrack(command.taskId)
            CommandOutcome(
                if (done) "lanjut tanpa track #${command.taskId}" else "lanjut tanpa track diabaikan #${command.taskId}: tidak menunggu pilihan",
                mayStartWork = done,
            )
        }
    }
}
