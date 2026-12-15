package id.jernih

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.media3.effect.BitmapOverlay
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.min

class Baris(val us: Long, val teks: String)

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

    /** Mencari lirik bertanda waktu di LRCLIB berdasarkan judul dan artis. */
    fun cari(judul: String, artis: String): List<Baris>? {
        val q = URLEncoder.encode("$judul $artis".trim(), "UTF-8")
        val c = URL("https://lrclib.net/api/search?q=$q").openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.setRequestProperty("User-Agent", "Pixora/2.2")
        val teks = try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
        val arr = JSONArray(teks)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.isNull("syncedLyrics")) continue
            val s = o.optString("syncedLyrics")
            if (s.isBlank()) continue
            val p = parse(s)
            if (p.isNotEmpty()) return p
        }
        return null
    }
}

/** Menggambar baris lirik yang sedang dinyanyikan di atas video, mengikuti waktu lagu. */
class LirikOverlay(
    private val baris: List<Baris>,
    private val geserUs: Long,
    private val lebarVideo: Int,
    private val tinggiVideo: Int,
    private val warna: Int,
    private val ukuran: Float,
    private val posisi: Int
) : BitmapOverlay() {
    private val k = min(1f, 1080f / min(lebarVideo, tinggiVideo))
    private val bw = (lebarVideo * k).toInt().coerceAtLeast(2)
    private val bh = (tinggiVideo * k).toInt().coerceAtLeast(2)
    private var idx = -2
    private var cache: Bitmap? = null

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val t = presentationTimeUs + geserUs
        val i = baris.indexOfLast { it.us <= t }
        val c = cache
        if (c == null || i != idx) {
            idx = i
            cache = gambar(i)
        }
        return cache!!
    }

    private fun lay(s: String, px: Float, tebal: Boolean, opak: Int): Pair<StaticLayout, StaticLayout> {
        val lebar = (bw * 0.86f).toInt()
        val isi = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = px
            color = warna
            alpha = opak
            typeface = if (tebal) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        val garis = TextPaint(isi).apply {
            style = Paint.Style.STROKE
            strokeWidth = px * 0.18f
            strokeJoin = Paint.Join.ROUND
            color = Color.BLACK
            alpha = (opak * 0.8f).toInt()
        }
        val a = StaticLayout.Builder.obtain(s, 0, s.length, garis, lebar).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        val b = StaticLayout.Builder.obtain(s, 0, s.length, isi, lebar).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        return Pair(a, b)
    }

    private fun cetak(c: Canvas, p: Pair<StaticLayout, StaticLayout>, y: Float) {
        val lebar = (bw * 0.86f)
        c.save()
        c.translate((bw - lebar) / 2f, y)
        p.first.draw(c)
        p.second.draw(c)
        c.restore()
    }

    private fun gambar(i: Int): Bitmap {
        val bm = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        if (i < 0 || baris[i].teks.isBlank()) return bm
        val c = Canvas(bm)
        val sisi = min(bw, bh).toFloat()
        val besar = sisi * ukuran
        val a = lay(baris[i].teks, besar, true, 255)
        val next = baris.getOrNull(i + 1)?.takeIf { it.teks.isNotBlank() }
        val b = next?.let { lay(it.teks, besar * 0.7f, false, 140) }
        val celah = sisi * 0.02f
        val total = a.second.height.toFloat() + (if (b != null) celah + b.second.height else 0f)
        val y = when (posisi) {
            0 -> bh * 0.12f
            1 -> (bh - total) / 2f
            else -> bh * 0.80f - total
        }
        cetak(c, a, y)
        if (b != null) cetak(c, b, y + a.second.height + celah)
        return bm
    }
}
