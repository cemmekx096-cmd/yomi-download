// app/src/main/java/id/yomi/app/sources/SourceStatusText.kt
package id.yomi.app.sources

enum class StatusLevel { NEUTRAL, GOOD, WARN, BAD }

/** Teks status sumber siap tampil. */
data class SourceStatusView(val label: String, val detail: String?, val level: StatusLevel)

/** Mengubah catatan kesehatan sumber menjadi teks untuk layar Sumber. Murni. */
object SourceStatusText {
    private const val MAX_ERROR_CHARS = 120

    fun view(health: SourceHealth, nowMillis: Long): SourceStatusView = when (health.status) {
        HealthStatus.UNKNOWN -> SourceStatusView("Belum dipakai", null, StatusLevel.NEUTRAL)
        HealthStatus.HEALTHY -> SourceStatusView(
            "Sehat",
            "Terakhir berhasil ${ago(health.lastOkAtMillis, nowMillis)}",
            StatusLevel.GOOD,
        )
        HealthStatus.DEGRADED -> SourceStatusView("Terganggu", errorDetail(health, nowMillis), StatusLevel.WARN)
        HealthStatus.BROKEN -> SourceStatusView("Rusak", errorDetail(health, nowMillis), StatusLevel.BAD)
    }

    private fun errorDetail(h: SourceHealth, now: Long): String {
        val msg = h.lastError?.replace('\n', ' ')?.trim().orEmpty()
        val shown = if (msg.length > MAX_ERROR_CHARS) msg.take(MAX_ERROR_CHARS).trimEnd() + "…" else msg
        val tail = if (h.consecutiveFailures > 1) " (${h.consecutiveFailures} kali beruntun)" else ""
        val head = "Galat terakhir ${ago(h.lastErrorAtMillis, now)}"
        return if (shown.isEmpty()) head + tail else "$head$tail: $shown"
    }

    /** "baru saja", "5 menit lalu", "3 jam lalu", "2 hari lalu". Waktu di masa depan dianggap "baru saja". */
    fun ago(thenMillis: Long, nowMillis: Long): String {
        val seconds = (nowMillis - thenMillis) / 1000
        return when {
            seconds < 60 -> "baru saja"
            seconds < 3600 -> "${seconds / 60} menit lalu"
            seconds < 86_400 -> "${seconds / 3600} jam lalu"
            else -> "${seconds / 86_400} hari lalu"
        }
    }
}
