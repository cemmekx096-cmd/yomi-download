// path: app/src/main/java/id/yomi/app/ui/anime/AnimeModels.kt
package id.yomi.app.ui.anime

import id.yomi.app.contract.DownloadOptions
import id.yomi.app.contract.Episode
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.EpisodeListOptions
import id.yomi.app.contract.FileFormat
import id.yomi.app.contract.ResumeTarget
import id.yomi.app.contract.Series
import id.yomi.app.contract.SeriesOrigin
import id.yomi.app.contract.SeriesStatus
import id.yomi.app.contract.SourceId

/** Keadaan halaman anime. Immutable, dipakai langsung oleh [AnimeScreen]. */
data class AnimeUiState(
    val series: Series? = null,
    /** Episode yang tampil (sudah mengikuti Filter, Urutkan, dan Tampilan). */
    val episodes: List<Episode> = emptyList(),
    /** Jumlah SELURUH episode, tidak terpengaruh filter. Dipakai kolom info dan judul daftar episode. */
    val totalEpisodeCount: Int = 0,
    /** Apakah judul tiap episode berbeda-beda (dihitung dari daftar lengkap). Bila tidak, daftar cukup menampilkan "Episode N". */
    val episodeTitlesVary: Boolean = false,
    val options: EpisodeListOptions = EpisodeListOptions(),
    /** Mode pilih di daftar episode. Tidak kosong = mode pilih aktif. */
    val selected: Set<EpisodeId> = emptySet(),
    /** Label dan tujuan tombol play melayang. */
    val resume: ResumeTarget? = null,
    /** Terisi saat dialog Unduh dibuka. */
    val downloadOptions: DownloadOptions? = null,
    val episodesPerBatch: Int = 5,
    val defaultDestinationLabel: String = "",
    val isRefreshing: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    /** True bila pemuatan selesai tetapi anime tidak ditemukan. */
    val notFound: Boolean
        get() = !isLoading && series == null
}

/** Pilihan cakupan di dialog Unduh. */
enum class DownloadScope { ALL, NEXT_N, SELECTED }

/**
 * Aksi pada ikon unduh di baris episode. START = mulai mengunduh episode yang belum terunduh
 * (membuka dialog Unduh, H1-B4); lainnya diteruskan ke DownloadManager lewat penyambung.
 */
enum class EpisodeDownloadAction { START, PAUSE, RESUME, CANCEL, DELETE, RETRY }

/** Pilihan pengguna di dialog Unduh. */
data class DownloadChoice(
    val scope: DownloadScope,
    val videoVariantId: String?,
    val audioIds: List<String>,
    val format: FileFormat,
    val destinationUri: String?,
    val startNow: Boolean,
)

/**
 * Aksi halaman anime. Aksi untuk daftar episode dan dialog Unduh (H1-B2 sampai H1-B4) punya isi bawaan
 * kosong supaya batch sekarang bisa dibuild; dilengkapi di batch tersebut.
 */
interface AnimeActions {
    fun onBack()
    fun onRefresh()
    fun onToggleFavorite()
    fun onOpenSource()
    fun onGenre(genre: String, inLibrary: Boolean)
    fun onAlternatives()
    fun onSaveCover()
    fun onOpenDownloadDialog()
    fun onOpenFilter()
    fun onOpenSettings()

    // ---- H1-B2: daftar episode ----
    fun onEpisode(id: EpisodeId) {}
    fun onResume() {}
    fun onSwipeBookmark(id: EpisodeId) {}
    fun onSwipeWatched(id: EpisodeId) {}
    fun onToggleSelect(id: EpisodeId) {}
    fun onSelectAll() {}
    fun onInvertSelection() {}
    fun onClearSelection() {}
    fun onMarkWatched(watched: Boolean) {}
    fun onBookmark(bookmarked: Boolean) {}
    fun onMarkPrevious() {}
    fun onMarkFollowing() {}
    fun onDownloadSelected() {}
    fun onEpisodeDownload(id: EpisodeId, action: EpisodeDownloadAction) {}

    // ---- H1-B3 dan H1-B4: sheet filter dan dialog Unduh ----
    fun onRequestDownloadOptions() {}
    fun onConfirmDownload(choice: DownloadChoice) {}
    fun onOptions(options: EpisodeListOptions) {}
    fun onSaveOptionsAsDefault() {}
}

/** Perpindahan keluar dari halaman anime. Diimplementasikan akar UI (bukan urusan ViewModel). */
interface AnimeNavigation {
    fun back()
    fun openSource(id: SourceId)
    fun searchGenre(genre: String, inLibrary: Boolean)
    fun alternatives()
    fun saveCover()
    fun downloadDialog()
    fun filter()
    fun settings()
    fun play(episodeId: EpisodeId)
}

/** Fitur yang belum tersedia, ditampilkan sebagai pemberitahuan sementara. */
enum class AnimeNotice { SOURCE, GENRE, ALTERNATIVES, SAVE_COVER, DOWNLOAD, FILTER, SETTINGS, PLAYER }

/** Kolom info di bawah header: Sumber, Terjemahan, Status, dan jumlah episode. */
enum class AnimeInfoKind { SOURCE, TRANSLATION, STATUS, EPISODES }

/** Kolom yang tampil: Terjemahan disembunyikan bila tanpa bahasa, Status disembunyikan bila UNKNOWN. */
fun visibleInfoKinds(series: Series): List<AnimeInfoKind> = buildList {
    add(AnimeInfoKind.SOURCE)
    if (!series.languageLabel.isNullOrBlank()) add(AnimeInfoKind.TRANSLATION)
    if (series.status != SeriesStatus.UNKNOWN) add(AnimeInfoKind.STATUS)
    add(AnimeInfoKind.EPISODES)
}

/** Kolom Sumber hanya bisa diketuk untuk anime dari sumber (bukan anime lokal). */
fun canOpenSource(series: Series): Boolean = series.origin == SeriesOrigin.SOURCE && series.sourceId != null

const val DESCRIPTION_COLLAPSED_CHARS = 180

/** Tombol "Selengkapnya" hanya perlu bila deskripsi panjang atau banyak baris. */
fun descriptionNeedsToggle(description: String?): Boolean =
    description != null && (description.length > DESCRIPTION_COLLAPSED_CHARS || description.count { it == '\n' } >= 3)
