package eu.kanade.tachiyomi.network

import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/**
 * Membaca isi respons sebagai dokumen HTML. Alamat permintaan dipakai sebagai alamat dasar sehingga
 * `absUrl(...)` pada elemen bekerja. [html] bisa diisi bila isinya sudah dibaca sebelumnya.
 */
fun Response.asJsoup(html: String? = null): Document =
    Jsoup.parse(html ?: body.string(), request.url.toString())
    