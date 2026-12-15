package id.jernih

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlaySettings
import kotlin.math.max
import kotlin.math.min

/** gaya: 0 satu baris besar, 1 tiga baris, 2 kartu kaca. px dan py adalah titik tengah (0..1). */
class GayaLirik(var gaya: Int = 0, var warna: Int = 0, var skala: Float = 1f, var px: Float = 0.5f, var py: Float = 0.78f, var judul: String = "") {
    fun salin() = GayaLirik(gaya, warna, skala, px, py, judul)
}

object LirikRender {
    val warnaTeks = intArrayOf(Color.WHITE, Color.parseColor("#FFE066"), Color.parseColor("#8FD0FF"))
    const val MASUK = 260_000L
    const val KELUAR = 260_000L
    const val MAKS = 8_000_000L

    fun ease(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }

    fun idxAt(b: List<Baris>, t: Long): Int {
        var lo = 0; var hi = b.size - 1; var r = -1
        while (lo <= hi) { val m = (lo + hi) ushr 1; if (b[m].us <= t) { r = m; lo = m + 1 } else hi = m - 1 }
        return r
    }

    /** Seberapa terlihat baris i pada waktu t: naik halus saat mulai, turun halus bila ada jeda panjang. */
    fun opasitas(b: List<Baris>, i: Int, t: Long): Float {
        if (i < 0) return 0f
        val mulai = b[i].us
        val berikut = if (i + 1 < b.size) b[i + 1].us else Long.MAX_VALUE
        val akhir = min(berikut, mulai + MAKS)
        var a = ease((t - mulai) / MASUK.toFloat())
        if (akhir < berikut) {
            if (t >= akhir) return 0f
            a = min(a, 1f - ease((t - (akhir - KELUAR)) / KELUAR.toFloat()))
        }
        return a
    }

    private class Teks(val garis: StaticLayout?, val isi: StaticLayout)

    private fun cat(px: Float, warna: Int, tebal: Boolean, opak: Int, garis: Boolean) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = px
        typeface = if (tebal) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        if (garis) {
            style = Paint.Style.STROKE; strokeWidth = px * 0.14f; strokeJoin = Paint.Join.ROUND
            color = Color.BLACK; alpha = (opak * 0.55f).toInt()
        } else { color = warna; alpha = opak }
    }

    private fun teks(s: String, lebar: Int, px: Float, warna: Int, tebal: Boolean, opak: Int, garis: Boolean): Teks {
        val i = StaticLayout.Builder.obtain(s, 0, s.length, cat(px, warna, tebal, opak, false), lebar)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.08f).build()
        val g = if (garis) StaticLayout.Builder.obtain(s, 0, s.length, cat(px, warna, tebal, opak, true), lebar)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.08f).build() else null
        return Teks(g, i)
    }

    /** Menggambar satu blok lirik untuk baris i. alpha 0..1. */
    fun blok(c: Canvas, w: Int, h: Int, b: List<Baris>, i: Int, g: GayaLirik, alpha: Float) {
        if (i < 0 || i >= b.size || b[i].teks.isBlank()) return
        val op = (255 * alpha).toInt().coerceIn(0, 255)
        if (op == 0) return
        val sisi = min(w, h).toFloat()
        val k = g.skala
        val warna = warnaTeks[g.warna.coerceIn(0, 2)]
        val kaca = g.gaya == 2
        val pad = if (kaca) sisi * 0.035f * k else 0f
        val lebarBlok = if (kaca) (w * 0.80f * k).coerceIn(w * 0.45f, w * 0.94f) else w * 0.86f
        val lebarTeks = max(40, (lebarBlok - 2 * pad).toInt())
        val gap = sisi * 0.018f * k
        val bagian = ArrayList<Teks>()
        val prev = b.getOrNull(i - 1)?.takeIf { it.teks.isNotBlank() }
        val next = b.getOrNull(i + 1)?.takeIf { it.teks.isNotBlank() }
        when (g.gaya) {
            0 -> bagian.add(teks(b[i].teks, lebarTeks, sisi * 0.07f * k, warna, true, op, true))
            1 -> {
                if (prev != null) bagian.add(teks(prev.teks, lebarTeks, sisi * 0.04f * k, warna, false, (op * 0.55f).toInt(), true))
                bagian.add(teks(b[i].teks, lebarTeks, sisi * 0.058f * k, warna, true, op, true))
                if (next != null) bagian.add(teks(next.teks, lebarTeks, sisi * 0.04f * k, warna, false, (op * 0.55f).toInt(), true))
            }
            else -> {
                if (g.judul.isNotBlank()) bagian.add(teks(g.judul, lebarTeks, sisi * 0.026f * k, warna, false, (op * 0.8f).toInt(), false))
                bagian.add(teks(b[i].teks, lebarTeks, sisi * 0.05f * k, warna, true, op, false))
                if (next != null) bagian.add(teks(next.teks, lebarTeks, sisi * 0.033f * k, warna, false, (op * 0.7f).toInt(), false))
            }
        }
        var tinggi = 2 * pad
        bagian.forEachIndexed { n, t -> tinggi += t.isi.height + (if (n > 0) gap else 0f) }
        var kiri = g.px * w - lebarBlok / 2f
        var atas = g.py * h - tinggi / 2f
        kiri = if (lebarBlok < w) kiri.coerceIn(w * 0.02f, w - lebarBlok - w * 0.02f) else 0f
        atas = if (tinggi < h) atas.coerceIn(h * 0.02f, h - tinggi - h * 0.02f) else 0f
        c.save()
        c.translate(kiri, atas)
        if (kaca) {
            val isi = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((107 * alpha).toInt(), 10, 30, 70) }
            val tepi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = max(1f, sisi * 0.002f)
                color = Color.argb((100 * alpha).toInt(), 255, 255, 255)
            }
            val r = sisi * 0.045f * k
            val rc = RectF(0f, 0f, lebarBlok, tinggi)
            c.drawRoundRect(rc, r, r, isi)
            c.drawRoundRect(rc, r, r, tepi)
        }
        var y = pad
        bagian.forEachIndexed { n, t ->
            if (n > 0) y += gap
            c.save(); c.translate(pad, y)
            t.garis?.draw(c); t.isi.draw(c)
            c.restore()
            y += t.isi.height
        }
        c.restore()
    }
}

/** Lapisan lirik untuk ekspor video. Dua lapisan: baris lama memudar keluar, baris baru muncul halus. */
class LirikOverlay(
    private val baris: List<Baris>,
    private val geserUs: Long,
    private val w: Int,
    private val h: Int,
    private val g: GayaLirik,
    private val sebelumnya: Boolean
) : BitmapOverlay() {
    private val k = min(1f, 1080f / min(w, h))
    private val bw = max(2, (w * k).toInt())
    private val bh = max(2, (h * k).toInt())
    private val kosong: Bitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
    private var idxCache = -99
    private var bmpCache: Bitmap? = null

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val t = presentationTimeUs + geserUs
        val i = LirikRender.idxAt(baris, t)
        val tg = if (sebelumnya) i - 1 else i
        if (tg < 0) return kosong
        if (sebelumnya && t - baris[i].us >= LirikRender.MASUK) return kosong
        if (tg != idxCache || bmpCache == null) {
            idxCache = tg
            val bm = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            LirikRender.blok(Canvas(bm), bw, bh, baris, tg, g, 1f)
            bmpCache = bm
        }
        return bmpCache!!
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val t = presentationTimeUs + geserUs
        val i = LirikRender.idxAt(baris, t)
        var a = 0f
        var dy = 0f
        if (i >= 0) {
            val e = LirikRender.ease((t - baris[i].us) / LirikRender.MASUK.toFloat())
            if (sebelumnya) { if (i >= 1) a = 1f - e }
            else { a = LirikRender.opasitas(baris, i, t); dy = -(1f - e) * 0.03f }
        }
        // Gambar dibuat lebih kecil dari video bila video di atas 1080p, jadi diskalakan kembali.
        return OverlaySettings.Builder().setAlphaScale(a).setBackgroundFrameAnchor(0f, dy).setScale(1f / k, 1f / k).build()
    }
}
