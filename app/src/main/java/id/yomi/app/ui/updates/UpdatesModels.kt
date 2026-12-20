// path: app/src/main/java/id/yomi/app/ui/updates/UpdatesModels.kt
package id.yomi.app.ui.updates

import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesSummary

/** Keadaan layar Diperbarui: episode baru dari anime yang disukai, dikelompokkan per tanggal. */
data class UpdatesUiState(
    val groups: List<DatedGroup<SeriesSummary>> = emptyList(),
    val isRefreshing: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    /** Dari DisplaySettings.relativeTimestamps: "Hari ini" dan "Kemarin" alih-alih tanggal. */
    val relativeDates: Boolean = true,
    /** Dari DisplaySettings.dateFormat. Null = format bawaan sistem. */
    val datePattern: String? = null,
) {
    /** Jumlah judul di semua kelompok. */
    val totalSeries: Int
        get() = groups.sumOf { it.items.size }

    val isEmpty: Boolean
        get() = totalSeries == 0
}

interface UpdatesActions {
    fun onRefresh()
    fun onSeries(id: SeriesId)
}
