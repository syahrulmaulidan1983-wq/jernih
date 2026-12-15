package id.jernih

import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class Lagu(val judul: String, val artis: String, val url: String, val lisensi: String, val durasi: Int)

object Jamendo {
    private fun buka(u: String): HttpURLConnection {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "Pixora/2.2")
        return c
    }

    /** Tanpa kata kunci: daftar lagu paling populer minggu ini. */
    fun cari(kunci: String, q: String): List<Lagu> {
        val dasar = "https://api.jamendo.com/v3.0/tracks/?client_id=${URLEncoder.encode(kunci, "UTF-8")}&format=json&limit=40"
        val u = if (q.isBlank()) "$dasar&order=popularity_week"
        else "$dasar&order=relevance&search=${URLEncoder.encode(q, "UTF-8")}"
        val c = buka(u)
        val teks = try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
        val j = JSONObject(teks)
        val h = j.getJSONObject("headers")
        if (h.optString("status") != "success") throw Exception(h.optString("error_message", "Jamendo menolak permintaan"))
        val arr = j.getJSONArray("results")
        val hasil = ArrayList<Lagu>()
        for (i in 0 until arr.length()) {
            val t = arr.getJSONObject(i)
            if (!t.optBoolean("audiodownload_allowed", true)) continue
            val url = t.optString("audio")
            if (url.isBlank()) continue
            hasil.add(Lagu(t.optString("name"), t.optString("artist_name"), url, t.optString("license_ccurl"), t.optInt("duration")))
        }
        return hasil
    }

    fun unduh(url: String, f: File) {
        val c = buka(url)
        try {
            c.inputStream.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
        } finally { c.disconnect() }
    }
}
