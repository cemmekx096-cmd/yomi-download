// app/src/test/java/id/yomi/app/download/service/ServiceTestData.kt
package id.yomi.app.download.service

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.TrackKind

/** Pembuat data uji bersama untuk tes paket service. */
internal fun info(
    id: Long = 1,
    status: DownloadStatus = DownloadStatus.RUNNING,
    title: String = "Judul - E01",
    done: Long = 0,
    total: Long? = null,
    speed: Long = 0,
    eta: Long? = null,
    phase: String? = null,
    pending: TrackKind? = null,
    error: String? = null,
) = ServiceTaskInfo(
    id = id, title = title, status = status, bytesDone = done, bytesTotal = total,
    speedBytesPerSec = speed, etaSeconds = eta, phase = phase, pendingKind = pending, errorMessage = error,
)
