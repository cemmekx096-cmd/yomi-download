// path: app/src/test/java/id/yomi/app/ui/anime/AnimeLogicTest.kt
package id.yomi.app.ui.anime

import id.yomi.app.contract.Series
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesOrigin
import id.yomi.app.contract.SeriesStatus
import id.yomi.app.contract.SourceId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimeLogicTest {

    private fun series(
        origin: SeriesOrigin = SeriesOrigin.SOURCE,
        status: SeriesStatus = SeriesStatus.ONGOING,
        language: String? = "Korea",
        sourceId: SourceId? = SourceId("demo"),
    ) = Series(
        id = SeriesId("x"),
        origin = origin,
        sourceId = sourceId,
        sourceName = if (origin == SeriesOrigin.SOURCE) "Sumber Demo" else null,
        title = "Judul",
        coverUrl = null,
        description = null,
        genres = emptyList(),
        status = status,
        languageTag = null,
        languageLabel = language,
        totalEpisodes = 10,
        isFavorite = false,
        folderName = null,
    )

    @Test
    fun visibleInfoKinds_lengkap() {
        assertEquals(
            listOf(AnimeInfoKind.SOURCE, AnimeInfoKind.TRANSLATION, AnimeInfoKind.STATUS, AnimeInfoKind.EPISODES),
            visibleInfoKinds(series()),
        )
    }

    @Test
    fun visibleInfoKinds_statusUnknownDisembunyikan() {
        val kinds = visibleInfoKinds(series(status = SeriesStatus.UNKNOWN))
        assertFalse(AnimeInfoKind.STATUS in kinds)
        assertTrue(AnimeInfoKind.EPISODES in kinds)
    }

    @Test
    fun visibleInfoKinds_terjemahanDisembunyikanBilaTanpaBahasa() {
        assertFalse(AnimeInfoKind.TRANSLATION in visibleInfoKinds(series(language = null)))
        assertFalse(AnimeInfoKind.TRANSLATION in visibleInfoKinds(series(language = "  ")))
    }

    @Test
    fun canOpenSource_hanyaAnimeDariSumber() {
        assertTrue(canOpenSource(series()))
        assertFalse(canOpenSource(series(origin = SeriesOrigin.LOCAL, sourceId = null)))
        assertFalse(canOpenSource(series(sourceId = null)))
    }

    @Test
    fun descriptionNeedsToggle_pendekTidakPerlu() {
        assertFalse(descriptionNeedsToggle(null))
        assertFalse(descriptionNeedsToggle("Singkat saja."))
    }

    @Test
    fun descriptionNeedsToggle_panjangAtauBanyakBaris() {
        assertTrue(descriptionNeedsToggle("a".repeat(DESCRIPTION_COLLAPSED_CHARS + 1)))
        assertFalse(descriptionNeedsToggle("a".repeat(DESCRIPTION_COLLAPSED_CHARS)))
        assertTrue(descriptionNeedsToggle("satu\ndua\ntiga\nempat"))
    }

    @Test
    fun uiState_notFoundHanyaSetelahSelesaiMemuat() {
        assertFalse(AnimeUiState(isLoading = true).notFound)
        assertTrue(AnimeUiState().notFound)
        assertFalse(AnimeUiState(series = series()).notFound)
    }
}
