package id.jernih

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.view.MotionEvent
import android.view.View
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object Gelombang {
    /** Menghitung puncak suara (0..1) sebanyak [bar] batang untuk seluruh lagu. */
    fun hitung(ctx: Context, u: Uri, bar: Int): FloatArray {
        val ex = MediaExtractor()
        try {
            ex.setDataSource(ctx, u, null)
            var idx = -1
            var fmt: MediaFormat? = null
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) { idx = i; fmt = f; break }
            }
            if (idx < 0 || fmt == null) return FloatArray(bar) { 0.35f }
            ex.selectTrack(idx)
            val durUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L
            if (durUs <= 0) return FloatArray(bar) { 0.35f }
            val codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(fmt, null, null, 0)
            codec.start()
            val puncak = FloatArray(bar)
            val info = MediaCodec.BufferInfo()
            var masukSelesai = false
            var keluarSelesai = false
            while (!keluarSelesai) {
                if (!masukSelesai) {
                    val ib = codec.dequeueInputBuffer(10_000)
                    if (ib >= 0) {
                        val buf = codec.getInputBuffer(ib)!!
                        val n = ex.readSampleData(buf, 0)
                        if (n < 0) { codec.queueInputBuffer(ib, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); masukSelesai = true }
                        else { codec.queueInputBuffer(ib, 0, n, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val ob = codec.dequeueOutputBuffer(info, 10_000)
                if (ob >= 0) {
                    val out = codec.getOutputBuffer(ob)!!
                    out.order(ByteOrder.nativeOrder())
                    val sb = out.asShortBuffer()
                    var mx = 0
                    while (sb.hasRemaining()) { val v = abs(sb.get().toInt()); if (v > mx) mx = v }
                    val pos = ((info.presentationTimeUs.toDouble() / durUs) * bar).toInt().coerceIn(0, bar - 1)
                    puncak[pos] = max(puncak[pos], mx / 32768f)
                    codec.releaseOutputBuffer(ob, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) keluarSelesai = true
                }
            }
            codec.stop(); codec.release()
            val maks = puncak.max()
            if (maks <= 0f) return FloatArray(bar) { 0.35f }
            return FloatArray(bar) { sqrt(puncak[it] / maks) }
        } finally {
            ex.release()
        }
    }
}

/** Gelombang suara dengan jendela yang menunjukkan bagian lagu yang dipakai. Sentuh atau geser untuk memindahkan jendela. */
class GelombangView(ctx: Context) : View(ctx) {
    var puncak: FloatArray? = null
    var durMs = 1L
    var klipMs = 1L
    var mulaiMs = 0L
    var posisiMs = -1L
    var onMulai: ((Long) -> Unit)? = null
    private val dens = ctx.resources.displayMetrics.density
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tepi = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f * dens; color = Color.parseColor("#0A47D6") }
    private val isiJendela = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(28, 10, 71, 214) }
    private val kepala = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2f * dens; color = Color.parseColor("#0A2A5E") }
    private val rect = RectF()

    private fun lebarKlip(): Double = min(1.0, klipMs.toDouble() / max(1L, durMs))

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val p = puncak
        val n = p?.size ?: 120
        val lb = w / n
        val kf = lebarKlip()
        val sf = (mulaiMs.toDouble() / max(1L, durMs)).coerceIn(0.0, max(0.0, 1.0 - kf))
        val a = (sf * n).toInt(); val z = ((sf + kf) * n).toInt()
        for (i in 0 until n) {
            val v = if (p != null) p[i] else 0.35f
            val bh = max(4f * dens, (0.1f + 0.85f * v) * h)
            bar.color = if (i in a until z) Color.parseColor("#1F78FF") else Color.parseColor("#B9CFF0")
            val x = i * lb + lb * 0.18f
            rect.set(x, (h - bh) / 2f, x + lb * 0.64f, (h + bh) / 2f)
            c.drawRoundRect(rect, lb * 0.3f, lb * 0.3f, bar)
        }
        rect.set((sf * w).toFloat(), 2f * dens, ((sf + kf) * w).toFloat(), h - 2f * dens)
        c.drawRoundRect(rect, 10f * dens, 10f * dens, isiJendela)
        c.drawRoundRect(rect, 10f * dens, 10f * dens, tepi)
        if (posisiMs >= 0) {
            val x = (posisiMs.toDouble() / max(1L, durMs) * w).toFloat()
            c.drawLine(x, 0f, x, h, kepala)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        if (e.actionMasked == MotionEvent.ACTION_DOWN || e.actionMasked == MotionEvent.ACTION_MOVE) {
            val kf = lebarKlip()
            val f = (e.x / width).toDouble().coerceIn(0.0, 1.0)
            val sf = (f - kf / 2).coerceIn(0.0, max(0.0, 1.0 - kf))
            mulaiMs = (sf * durMs).toLong()
            onMulai?.invoke(mulaiMs)
            invalidate()
        }
        return true
    }
}
