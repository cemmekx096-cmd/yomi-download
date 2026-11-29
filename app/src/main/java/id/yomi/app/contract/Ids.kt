package id.yomi.app.contract

/**
 * Id stabil berbentuk string.
 * Contoh SeriesId: "<sourceId>:<idDiSumber>" untuk anime dari sumber, atau "local:<namaFolder>" untuk anime lokal.
 */
@JvmInline
value class SourceId(val value: String)

@JvmInline
value class SeriesId(val value: String)

@JvmInline
value class EpisodeId(val value: String)

@JvmInline
value class TaskId(val value: String)
