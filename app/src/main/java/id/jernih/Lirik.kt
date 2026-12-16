package id.jernih

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.max

class Baris(val us: Long, val teks: String)

/** sinkron: lirik bertanda waktu. polos: lirik tanpa waktu (baris demi baris). */
class HasilLirik(val sinkron: List<Baris>?, val polos: List<String>?, val judul: String, val artis: String)

object Lirik {
    private val tag = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

    fun parse(lrc: String): List<Baris> {
        val hasil = ArrayList<Baris>()
        for (line in lrc.lines()) {
            val ms = tag.findAll(line).toList()
            if (ms.isEmpty()) continue
            val teks = line.substring(ms.last().range.last + 1).trim()
            for (m in ms) {
                val mnt = m.groupValues[1].toLong()
                val s = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val ribu = if (frac.isEmpty()) 0L else frac.padEnd(3, '0').take(3).toLong()
                hasil.add(Baris((mnt * 60 + s) * 1_000_000L + ribu * 1000L, teks))
            }
        }
        return hasil.sortedBy { it.us }
    }

    /** Membagi lirik tanpa waktu rata di sepanjang lagu. Hasilnya hanya perkiraan. */
    fun bagiRata(polos: List<String>, durMs: Long): List<Baris> {
        val baris = polos.map { it.trim() }.filter { it.isNotBlank() && !(it.startsWith("[") && it.endsWith("]")) }
        if (baris.isEmpty()) return emptyList()
        val per = max(1L, durMs * 1000L / baris.size)
        return baris.mapIndexed { i, t -> Baris(i * per, t) }
    }
}

/** Mencari lirik di LRCLIB dengan beberapa variasi judul sampai ketemu. */
object LirikCari {
    private val kurung = Regex("""\s*[\(\[\{][^)\]}]*[)\]}]""")
    private val sampah = Regex("""(?i)\b(official|video|music video|lyrics?|lirik|audio|hd|4k|mv|remastered|ft\.?|feat\.?|featuring)\b.*$""")
    private val ekstensi = Regex("""(?i)\.(mp3|m4a|aac|wav|flac|ogg|opus|mp4)$""")
    private val nomor = Regex("""^\d{1,3}[\.\-\s]+""")
    private val spasi = Regex("""\s+""")

    fun bersih(s: String): String {
        var t = s.replace('_', ' ')
        t = ekstensi.replace(t, "")
        t = kurung.replace(t, "")
        t = sampah.replace(t, "")
        t = nomor.replace(t, "")
        return spasi.replace(t, " ").trim(' ', '-')
    }

    private fun kata(s: String): Set<String> = s.lowercase().split(Regex("""[^\p{L}\p{N}]+""")).filter { it.isNotBlank() }.toSet()
    private fun datar(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    private fun mirip(a: String, b: String): Double {
        val ka = kata(a); val kb = kata(b)
        if (ka.isEmpty() || kb.isEmpty()) return 0.0
        val jacc = ka.intersect(kb).size.toDouble() / ka.union(kb).size
        val da = datar(a); val db = datar(b)
        val isi = da.isNotEmpty() && db.isNotEmpty() && (da.contains(db) || db.contains(da))
        return if (isi) max(jacc, 0.85) else jacc
    }

    private fun ambil(u: String): String? {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.setRequestProperty("User-Agent", "Pixora/2.5")
        try {
            val kode = c.responseCode
            if (kode == 404) return null
            if (kode >= 400) throw IOException("HTTP $kode")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun isiString(o: JSONObject, k: String): String? = if (o.isNull(k)) null else o.optString(k).takeIf { it.isNotBlank() && it != "null" }

    private class Kandidat(val skor: Double, val sinkron: String?, val polos: String?, val judul: String, val artis: String)

    private fun nilai(o: JSONObject, j: String, a: String, durasiS: Int): Kandidat? {
        if (o.optBoolean("instrumental")) return null
        val sinkron = isiString(o, "syncedLyrics")
        val polos = isiString(o, "plainLyrics")
        if (sinkron == null && polos == null) return null
        val nama = o.optString("trackName")
        val seni = o.optString("artistName")
        val st = mirip(bersih(nama), j)
        if (st < 0.5) return null
        val sa = if (a.isNotBlank()) mirip(bersih(seni), a) else 0.5
        var skor = st + sa * 0.5
        val dur = o.optDouble("duration", 0.0)
        if (durasiS > 0 && dur > 0) {
            val dd = abs(dur - durasiS)
            skor += if (dd <= 2) 0.5 else if (dd <= 6) 0.25 else if (dd > 20) -0.4 else 0.0
        }
        skor += if (sinkron != null) 0.4 else 0.05
        return Kandidat(skor, sinkron, polos, nama, seni)
    }

    private fun garisPolos(s: String): List<String> = s.lines().map { it.trim() }.filter { it.isNotBlank() }

    /** Melempar IOException bila internet tidak tersedia. Mengembalikan null bila tidak ada hasil. */
    fun cari(judul: String, artis: String, berkas: String, durasiS: Int, langkah: (String) -> Unit): HasilLirik? {
        var j = bersih(judul)
        var a = bersih(artis)
        val f = bersih(berkas)
        val q = LinkedHashSet<String>()
        val bagian = berkas.replace('_', ' ').replace(ekstensi, "").split(" - ", limit = 2)
        if (bagian.size == 2) {
            val x = bersih(bagian[0]); val y = bersih(bagian[1])
            if (j.isBlank()) { j = y; if (a.isBlank()) a = x }
            if (y.isNotBlank()) { q.add(if (x.isNotBlank()) "$y $x" else y) }
        }
        if (j.isNotBlank() && a.isNotBlank()) q.add("$j $a")
        if (j.isNotBlank()) q.add(j)
        if (f.isNotBlank()) q.add(f)
        if (j.isBlank() && f.isNotBlank()) j = f
        if (j.isBlank()) return null
        var terbaik: Kandidat? = null
        if (a.isNotBlank()) {
            langkah("Mencari lirik: $j oleh $a")
            val u = "https://lrclib.net/api/get?track_name=${URLEncoder.encode(j, "UTF-8")}&artist_name=${URLEncoder.encode(a, "UTF-8")}" +
                (if (durasiS > 0) "&duration=$durasiS" else "")
            val r = ambil(u)
            if (r != null) terbaik = nilai(JSONObject(r), j, a, durasiS)
        }
        var n = 0
        for (kataCari in q) {
            if (terbaik != null && terbaik.sinkron != null && terbaik.skor >= 1.9) break
            n++
            langkah("Mencari lirik ($n dari ${q.size}): $kataCari")
            val r = ambil("https://lrclib.net/api/search?q=" + URLEncoder.encode(kataCari, "UTF-8")) ?: continue
            val arr = JSONArray(r)
            for (i in 0 until arr.length()) {
                val k = nilai(arr.getJSONObject(i), j, a, durasiS) ?: continue
                if (terbaik == null || k.skor > terbaik.skor) terbaik = k
            }
        }
        val t = terbaik ?: return null
        val sinkron = t.sinkron?.let { Lirik.parse(it) }?.takeIf { it.isNotEmpty() }
        val polos = (t.polos ?: t.sinkron?.lines()?.map { it.replace(Regex("""\[[^\]]*]"""), "") }?.joinToString("\n"))?.let { garisPolos(it) }
        if (sinkron == null && (polos == null || polos.isEmpty())) return null
        return HasilLirik(sinkron, polos, t.judul, t.artis)
    }
}
