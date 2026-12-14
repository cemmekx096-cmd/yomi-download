package eu.kanade.tachiyomi.animesource.online

import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import id.yomi.app.sources.UrlPaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.security.MessageDigest

/**
 * Versi ringkas AnimeHttpSource Aniyomi. Fungsi abstrak (request/parse) sama persis dengan aslinya,
 * ditambah fungsi suspend publik (getPopularAnime dst.) yang dipanggil oleh UI APK.
 */
abstract class AnimeHttpSource {

    protected val network: NetworkHelper = NetworkHelper

    abstract val name: String
    abstract val lang: String
    abstract val baseUrl: String
    abstract val supportsLatest: Boolean

    open val id: Long by lazy {
        val key = "${name.lowercase()}/$lang/1"
        val bytes = MessageDigest.getInstance("MD5").digest(key.toByteArray())
        (0..7).map { (bytes[it].toLong() and 0xff) shl (8 * (7 - it)) }.reduce(Long::or) and Long.MAX_VALUE
    }

    open val headers: Headers by lazy { headersBuilder().build() }

    open val client: OkHttpClient
        get() = network.client

    protected open fun headersBuilder(): Headers.Builder =
        Headers.Builder().add("User-Agent", NetworkHelper.DEFAULT_USER_AGENT)

    // ---- Popular / Latest / Search ----
    protected abstract fun popularAnimeRequest(page: Int): Request
    protected abstract fun popularAnimeParse(response: Response): AnimesPage

    protected abstract fun latestUpdatesRequest(page: Int): Request
    protected abstract fun latestUpdatesParse(response: Response): AnimesPage

    protected abstract fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList): Request
    protected abstract fun searchAnimeParse(response: Response): AnimesPage

    // ---- Detail / Episode ----
    protected open fun animeDetailsRequest(anime: SAnime): Request = GET(baseUrl + anime.url, headers)
    protected abstract fun animeDetailsParse(response: Response): SAnime

    protected open fun episodeListRequest(anime: SAnime): Request = GET(baseUrl + anime.url, headers)
    protected abstract fun episodeListParse(response: Response): List<SEpisode>

    // ---- Video (dipakai di tahap player) ----
    protected open fun videoListRequest(episode: SEpisode): Request = GET(baseUrl + episode.url, headers)
    protected abstract fun videoListParse(response: Response): List<Video>

    /** Urutan akhir daftar video; sumber boleh menimpa (mis. menaruh kualitas pilihan di depan). */
    protected open fun List<Video>.sort(): List<Video> = this

    /** Menyimpan alamat anime tanpa domain: "https://situs.com/anime/x/?a=1" menjadi "/anime/x/?a=1". */
    protected fun SAnime.setUrlWithoutDomain(url: String) {
        this.url = UrlPaths.withoutDomain(url)
    }

    /** Sama seperti untuk anime, untuk episode. */
    protected fun SEpisode.setUrlWithoutDomain(url: String) {
        this.url = UrlPaths.withoutDomain(url)
    }

    open fun getFilterList(): AnimeFilterList = AnimeFilterList()

    // ---- API publik untuk UI ----
    suspend fun getPopularAnime(page: Int): AnimesPage =
        execute(popularAnimeRequest(page)) { popularAnimeParse(it) }

    suspend fun getLatestUpdates(page: Int): AnimesPage =
        execute(latestUpdatesRequest(page)) { latestUpdatesParse(it) }

    suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList = getFilterList()): AnimesPage =
        execute(searchAnimeRequest(page, query, filters)) { searchAnimeParse(it) }

    suspend fun getAnimeDetails(anime: SAnime): SAnime =
        execute(animeDetailsRequest(anime)) { animeDetailsParse(it) }

    suspend fun getEpisodeList(anime: SAnime): List<SEpisode> =
        execute(episodeListRequest(anime)) { episodeListParse(it) }

    suspend fun getVideoList(episode: SEpisode): List<Video> =
        execute(videoListRequest(episode)) { videoListParse(it).sort() }

    private suspend fun <T> execute(request: Request, parse: (Response) -> T): T =
        withContext(Dispatchers.IO) {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                parse(response)
            }
        }
}
