// app/src/main/java/id/yomi/app/download/service/NoticeCommand.kt
package id.yomi.app.download.service

/** Perintah yang bisa dipicu dari tombol di notifikasi. */
sealed interface NoticeCommand {
    /** Jeda semua unduhan yang antre atau berjalan. */
    data object PauseAll : NoticeCommand

    /** Lanjutkan semua yang dijeda, kecuali yang menunggu pilihan soal audio atau subtitle. */
    data object ResumeAll : NoticeCommand

    /** "Coba lagi" untuk tugas yang dijeda. */
    data class Resume(val taskId: Long) : NoticeCommand

    /** "Coba lagi" untuk tugas yang gagal. */
    data class Retry(val taskId: Long) : NoticeCommand

    /** "Lanjut tanpa audio/subtitle" untuk tugas yang menunggu pilihan. */
    data class SkipTrack(val taskId: Long) : NoticeCommand
}

/**
 * Penerjemah antara [NoticeCommand] dan bentuk yang bisa dititipkan di Intent (teks aksi + id tugas).
 * Murni dan teruji; pembuatan PendingIntent-nya ada di lapisan Android ([NoticeIntents]).
 */
object NoticeCommands {

    const val ACTION_PAUSE_ALL = "id.yomi.app.action.PAUSE_ALL"
    const val ACTION_RESUME_ALL = "id.yomi.app.action.RESUME_ALL"
    const val ACTION_RESUME = "id.yomi.app.action.RESUME"
    const val ACTION_RETRY = "id.yomi.app.action.RETRY"
    const val ACTION_SKIP_TRACK = "id.yomi.app.action.SKIP_TRACK"

    /** Nilai id tugas untuk perintah yang tidak menyangkut satu tugas. */
    const val NO_TASK = -1L

    fun actionOf(command: NoticeCommand): String = when (command) {
        NoticeCommand.PauseAll -> ACTION_PAUSE_ALL
        NoticeCommand.ResumeAll -> ACTION_RESUME_ALL
        is NoticeCommand.Resume -> ACTION_RESUME
        is NoticeCommand.Retry -> ACTION_RETRY
        is NoticeCommand.SkipTrack -> ACTION_SKIP_TRACK
    }

    fun taskIdOf(command: NoticeCommand): Long = when (command) {
        NoticeCommand.PauseAll, NoticeCommand.ResumeAll -> NO_TASK
        is NoticeCommand.Resume -> command.taskId
        is NoticeCommand.Retry -> command.taskId
        is NoticeCommand.SkipTrack -> command.taskId
    }

    /**
     * Kebalikan [actionOf] dan [taskIdOf]. Null bila aksi tidak dikenal, atau perintah per tugas
     * datang tanpa id yang sah (id negatif).
     */
    fun decode(action: String?, taskId: Long): NoticeCommand? = when (action) {
        ACTION_PAUSE_ALL -> NoticeCommand.PauseAll
        ACTION_RESUME_ALL -> NoticeCommand.ResumeAll
        ACTION_RESUME -> taskId.takeIf { it >= 0 }?.let { NoticeCommand.Resume(it) }
        ACTION_RETRY -> taskId.takeIf { it >= 0 }?.let { NoticeCommand.Retry(it) }
        ACTION_SKIP_TRACK -> taskId.takeIf { it >= 0 }?.let { NoticeCommand.SkipTrack(it) }
        else -> null
    }

    /** Tombol di notifikasi perhatian menjadi perintah untuk tugasnya. */
    fun from(type: NoticeActionType, taskId: Long): NoticeCommand = when (type) {
        NoticeActionType.SKIP_TRACK -> NoticeCommand.SkipTrack(taskId)
        NoticeActionType.RESUME -> NoticeCommand.Resume(taskId)
        NoticeActionType.RETRY -> NoticeCommand.Retry(taskId)
    }

    /**
     * Kode permintaan PendingIntent. Android menganggap dua PendingIntent sama bila Intent-nya sama
     * (extra tidak dihitung) dan kodenya sama, jadi kode harus berbeda untuk id tugas berbeda.
     */
    fun requestCode(command: NoticeCommand): Int = actionOf(command).hashCode() * 31 + taskIdOf(command).hashCode()
}
