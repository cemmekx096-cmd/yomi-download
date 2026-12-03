// app/src/test/java/id/yomi/app/download/testutil/RoutedHttpTransport.kt
package id.yomi.app.download.testutil

import id.yomi.app.download.net.HttpRequestSpec
import id.yomi.app.download.net.HttpResponse
import id.yomi.app.download.net.HttpTransport

/**
 * Server palsu dengan banyak alamat: tiap URL (persis, termasuk query) punya [FakeHttpTransport]
 * sendiri, jadi satu tes bisa menyajikan playlist dan file di alamat berbeda. URL yang tidak
 * terdaftar dijawab 404. [intercept] boleh menjawab lebih dulu (mis. 403 untuk meniru link kedaluwarsa).
 */
class RoutedHttpTransport(
    val routes: MutableMap<String, FakeHttpTransport> = HashMap(),
    var intercept: (HttpRequestSpec) -> HttpResponse? = { null },
) : HttpTransport {

    val requests = java.util.concurrent.CopyOnWriteArrayList<HttpRequestSpec>()

    fun serve(url: String, data: ByteArray): FakeHttpTransport =
        FakeHttpTransport(data).also { routes[url] = it }

    fun serveText(url: String, text: String): FakeHttpTransport = serve(url, text.toByteArray(Charsets.UTF_8))

    override suspend fun execute(spec: HttpRequestSpec): HttpResponse {
        requests += spec
        intercept(spec)?.let { return it }
        val route = routes[spec.url] ?: return FakeResponse(404, emptyMap(), ByteArray(0), null)
        return route.execute(spec)
    }
}
