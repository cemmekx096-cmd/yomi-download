// app/src/main/java/id/yomi/app/player/ClockFormat.kt
package id.yomi.app.player

/** Format waktu pemutaran: "m:ss", atau "j:mm:ss" bila sejam lebih. Murni dan teruji. */
object ClockFormat {
    fun format(ms: Long): String {
        val total = (ms.coerceAtLeast(0L)) / 1000L
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}
