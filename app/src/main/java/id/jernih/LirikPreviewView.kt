package id.jernih

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewOutlineProvider
import kotlin.math.abs

/** Pratinjau foto atau frame video dengan lirik. Geser untuk memindahkan, cubit untuk mengubah ukuran, ketuk untuk memutar. */
class LirikPreviewView(ctx: Context) : View(ctx) {
    var dasar: Bitmap? = null
    var baris: List<Baris>? = null
    var gaya = GayaLirik()
    var waktuUs = 0L
    var geserUs = 0L
    var memutar = false
    var progres = -1f
    var onTap: (() -> Unit)? = null
    private val dens = ctx.resources.displayMetrics.density
    private fun dp(v: Float) = v * dens
    private val cat = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val putih = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val gelapP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 10, 30, 70) }
    private val jalur = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 255, 255, 255) }
    private val isiJalur = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val sampel = listOf(
        Baris(0, "Contoh lirik yang bisa kamu geser"),
        Baris(4_000_000, "Cubit untuk mengubah ukuran"),
        Baris(8_000_000, "Baris berikutnya muncul di sini")
    )
    private var rw = 1f
    private var rh = 1f
    private var lx = 0f
    private var ly = 0f
    private var awalX = 0f
    private var awalY = 0f
    private var bergerak = false

    init {
        background = GradientDrawable().apply { setColor(Color.parseColor("#0B1220")); cornerRadius = 28f * ctx.resources.displayMetrics.density }
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
    }

    private val sd = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            gaya.skala = (gaya.skala * d.scaleFactor).coerceIn(0.4f, 3f)
            bergerak = true
            invalidate()
            return true
        }
    })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        sd.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lx = e.x; ly = e.y; awalX = e.x; awalY = e.y; bergerak = false }
            MotionEvent.ACTION_POINTER_DOWN -> bergerak = true
            MotionEvent.ACTION_POINTER_UP -> {
                val n = if (e.actionIndex == 0) 1 else 0
                lx = e.getX(n); ly = e.getY(n)
            }
            MotionEvent.ACTION_MOVE -> if (!sd.isInProgress && e.pointerCount == 1) {
                if (abs(e.x - awalX) > dp(6f) || abs(e.y - awalY) > dp(6f)) bergerak = true
                if (bergerak) {
                    gaya.px = (gaya.px + (e.x - lx) / rw).coerceIn(0.05f, 0.95f)
                    gaya.py = (gaya.py + (e.y - ly) / rh).coerceIn(0.05f, 0.95f)
                    invalidate()
                }
                lx = e.x; ly = e.y
            }
            MotionEvent.ACTION_UP -> if (!bergerak) onTap?.invoke()
        }
        return true
    }

    override fun onDraw(c: Canvas) {
        val b = dasar ?: return
        val ar = b.width.toFloat() / b.height
        var fw = width.toFloat(); var fh = fw / ar
        if (fh > height) { fh = height.toFloat(); fw = fh * ar }
        val l = (width - fw) / 2f; val t = (height - fh) / 2f
        rw = fw; rh = fh
        c.drawBitmap(b, null, RectF(l, t, l + fw, t + fh), cat)
        c.save(); c.clipRect(l, t, l + fw, t + fh); c.translate(l, t)
        val nyata = baris?.takeIf { it.isNotEmpty() }
        val iw = fw.toInt(); val ih = fh.toInt()
        if (nyata == null) {
            LirikRender.blok(c, iw, ih, sampel, 1, gaya, 1f)
        } else {
            val tt = waktuUs + geserUs
            val i = LirikRender.idxAt(nyata, tt)
            if (!memutar) {
                LirikRender.blok(c, iw, ih, nyata, i.coerceAtLeast(0), gaya, 1f)
            } else if (i >= 0) {
                val e = LirikRender.ease((tt - nyata[i].us) / LirikRender.MASUK.toFloat())
                if (i >= 1 && e < 1f) LirikRender.blok(c, iw, ih, nyata, i - 1, gaya, 1f - e)
                c.save(); c.translate(0f, (1f - e) * 0.015f * ih)
                LirikRender.blok(c, iw, ih, nyata, i, gaya, LirikRender.opasitas(nyata, i, tt))
                c.restore()
            }
        }
        if (progres >= 0f) {
            val y = fh - dp(10f)
            c.drawRoundRect(dp(14f), y, fw - dp(14f), y + dp(4f), dp(2f), dp(2f), jalur)
            c.drawRoundRect(dp(14f), y, dp(14f) + (fw - dp(28f)) * progres.coerceIn(0f, 1f), y + dp(4f), dp(2f), dp(2f), isiJalur)
        }
        c.restore()
        if (!memutar) {
            c.drawCircle(width / 2f, dp(52f), dp(26f), gelapP)
            val p = Path()
            p.moveTo(width / 2f - dp(7f), dp(52f) - dp(11f)); p.lineTo(width / 2f + dp(12f), dp(52f)); p.lineTo(width / 2f - dp(7f), dp(52f) + dp(11f)); p.close()
            c.drawPath(p, putih)
        }
        if (memutar) postInvalidateOnAnimation()
    }
}
