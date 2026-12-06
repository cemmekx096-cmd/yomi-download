// app/src/main/java/id/yomi/app/download/manager/TestInputBuilder.kt
package id.yomi.app.download.manager

import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.repository.NewTask
import id.yomi.app.download.tracks.PlanResult
import id.yomi.app.download.tracks.TaggedLinkParser
import id.yomi.app.download.tracks.TrackPlanner

/** Hasil membaca isian kolom link di layar uji: satu atau beberapa tugas, atau pesan galat. */
sealed interface TestInputResult {
    class Ok(val tasks: List<NewTask>) : TestInputResult
    class Invalid(val message: String) : TestInputResult
}

/**
 * Membaca kolom link layar uji. Link biasa (satu baris tanpa penanda) diteruskan ke [TestTaskBuilder]
 * seperti sebelumnya. Bila ada baris bertanda (id_tag:link, tag v, a, atau s; lihat [TaggedLinkParser]),
 * baris dikelompokkan per id dan tiap kelompok menjadi satu tugas: video sebagai link utama, serta
 * satu audio dan/atau satu subtitle sebagai track tambahan. Mode (Otomatis, HLS, File) hanya berlaku
 * untuk link biasa; link bertanda ditentukan jenisnya dari alamat masing-masing. Murni dan teruji.
 */
object TestInputBuilder {

    fun build(rawText: String, headersText: String, mode: TestMode, nowMillis: Long): TestInputResult {
        if (!TaggedLinkParser.looksTagged(rawText)) {
            return when (val r = TestTaskBuilder.build(rawText, headersText, mode, nowMillis)) {
                is TestTaskResult.Ok -> TestInputResult.Ok(listOf(r.task))
                is TestTaskResult.Invalid -> TestInputResult.Invalid(r.message)
            }
        }
        val parse = TaggedLinkParser.parse(rawText)
        if (!parse.ok) return TestInputResult.Invalid(parse.problems.joinToString("\n"))
        val plans = when (val planned = TrackPlanner.plan(parse)) {
            is PlanResult.Invalid -> return TestInputResult.Invalid(planned.problems.joinToString("\n"))
            is PlanResult.Ok -> planned.plans
        }
        val tasks = ArrayList<NewTask>()
        for ((index, plan) in plans.withIndex()) {
            val video = plan.video
            val base = when (
                val r = TestTaskBuilder.build(video.url, headersText, if (video.hls) TestMode.HLS else TestMode.FILE, nowMillis + index)
            ) {
                is TestTaskResult.Ok -> r.task
                is TestTaskResult.Invalid -> return TestInputResult.Invalid(r.message)
            }
            tasks += base.copy(
                episodeTitle = plan.groupId.ifBlank { base.episodeTitle },
                extraTracks = plan.tracks.filter { it.kind != TrackKind.VIDEO },
            )
        }
        return TestInputResult.Ok(tasks)
    }
}
