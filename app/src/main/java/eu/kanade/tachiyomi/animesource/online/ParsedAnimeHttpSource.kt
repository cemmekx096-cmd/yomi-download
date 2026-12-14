package eu.kanade.tachiyomi.animesource.online

import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.network.asJsoup
import okhttp3.Response
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * Sumber berbasis HTML: tinggal isi penyeleksi CSS dan fungsi pemetaan elemen. Nama fungsi sama dengan
 * Aniyomi supaya extension yang sudah ada bisa dipakai tanpa diubah.
 */
abstract class ParsedAnimeHttpSource : AnimeHttpSource() {

    // ---- Populer ----
    protected abstract fun popularAnimeSelector(): String
    protected abstract fun popularAnimeFromElement(element: Element): SAnime
    protected abstract fun popularAnimeNextPageSelector(): String?

    override fun popularAnimeParse(response: Response): AnimesPage =
        pageFrom(response.asJsoup(), popularAnimeSelector(), ::popularAnimeFromElement, popularAnimeNextPageSelector())

    // ---- Terbaru ----
    protected abstract fun latestUpdatesSelector(): String
    protected abstract fun latestUpdatesFromElement(element: Element): SAnime
    protected abstract fun latestUpdatesNextPageSelector(): String?

    override fun latestUpdatesParse(response: Response): AnimesPage =
        pageFrom(response.asJsoup(), latestUpdatesSelector(), ::latestUpdatesFromElement, latestUpdatesNextPageSelector())

    // ---- Cari ----
    protected abstract fun searchAnimeSelector(): String
    protected abstract fun searchAnimeFromElement(element: Element): SAnime
    protected abstract fun searchAnimeNextPageSelector(): String?

    override fun searchAnimeParse(response: Response): AnimesPage =
        pageFrom(response.asJsoup(), searchAnimeSelector(), ::searchAnimeFromElement, searchAnimeNextPageSelector())

    // ---- Detail ----
    protected abstract fun animeDetailsParse(document: Document): SAnime

    override fun animeDetailsParse(response: Response): SAnime = animeDetailsParse(response.asJsoup())

    // ---- Episode ----
    protected abstract fun episodeListSelector(): String
    protected abstract fun episodeFromElement(element: Element): SEpisode

    override fun episodeListParse(response: Response): List<SEpisode> =
        response.asJsoup().select(episodeListSelector()).map(::episodeFromElement)

    // ---- Video ----
    protected abstract fun videoListSelector(): String
    protected abstract fun videoFromElement(element: Element): Video

    /** Hanya dipakai extension yang menyelesaikan alamat video di halaman terpisah. */
    protected open fun videoUrlParse(document: Document): String =
        throw UnsupportedOperationException("videoUrlParse tidak diimplementasikan oleh sumber ini")

    override fun videoListParse(response: Response): List<Video> =
        response.asJsoup().select(videoListSelector()).map(::videoFromElement)

    private fun pageFrom(
        document: Document,
        selector: String,
        fromElement: (Element) -> SAnime,
        nextPageSelector: String?,
    ): AnimesPage {
        val animes = document.select(selector).map(fromElement)
        val hasNext = nextPageSelector?.let { document.select(it).first() != null } ?: false
        return AnimesPage(animes, hasNext)
    }
}
