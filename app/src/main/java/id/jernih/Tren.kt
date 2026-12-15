package id.jernih

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class LaguTren(val judul: String, val artis: String, val url: String)

/** Daftar lagu paling sering diputar dari feed resmi Apple Music. Hanya judul dan artis, tanpa audio. */
object Tren {
    fun muat(negara: String): List<LaguTren> {
        val u = "https://rss.marketingtools.apple.com/api/v2/$negara/music/most-played/25/songs.json"
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.setRequestProperty("User-Agent", "Pixora/2.3")
        val teks = try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
        val arr = JSONObject(teks).getJSONObject("feed").getJSONArray("results")
        val hasil = ArrayList<LaguTren>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            hasil.add(LaguTren(o.optString("name"), o.optString("artistName"), o.optString("url")))
        }
        return hasil
    }
}
