// path: app/src/main/java/id/yomi/app/ui/anime/EpisodeOptionsLogic.kt
package id.yomi.app.ui.anime

import id.yomi.app.contract.EpisodeListOptions
import id.yomi.app.contract.EpisodeSort

private val DefaultOptions = EpisodeListOptions()

/**
 * True bila ada Filter yang menyala atau Urutkan yang berbeda dari bawaan. Dipakai menandai ikon filter
 * di bilah atas. Pilihan Tampilan (Judul atau Nomor, gambar kecil) tidak dihitung karena tidak
 * menyaring atau mengurutkan.
 */
fun hasActiveEpisodeFilters(options: EpisodeListOptions): Boolean =
    options.filterDownloaded ||
        options.filterUnwatched ||
        options.filterBookmarked ||
        options.sortBy != DefaultOptions.sortBy ||
        options.descending != DefaultOptions.descending

/**
 * Memilih urutan. Mengetuk urutan yang sedang dipakai membalik arahnya (naik atau turun); mengetuk urutan
 * lain memakainya dengan arah yang sama seperti sebelumnya.
 */
fun withSort(options: EpisodeListOptions, sort: EpisodeSort): EpisodeListOptions =
    if (options.sortBy == sort) {
        options.copy(descending = !options.descending)
    } else {
        options.copy(sortBy = sort)
    }
