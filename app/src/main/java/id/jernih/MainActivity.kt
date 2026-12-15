package id.jernih

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaCodecInfo
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.text.TextUtils
import android.transition.Fade
import android.transition.Slide
import android.transition.TransitionManager
import android.transition.TransitionSet
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.effect.OverlayEffect
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.effect.Presentation
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min
import wa.Wa

private class Panah(c: Context, warna: Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = warna; style = Paint.Style.STROKE; strokeWidth = 3f * c.resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val path = Path()
        path.moveTo(w * 0.58f, h * 0.28f); path.lineTo(w * 0.38f, h * 0.5f); path.lineTo(w * 0.58f, h * 0.72f)
        cv.drawPath(path, p)
    }
}

class MainActivity : Activity(), wa.Events {
    private lateinit var host: FrameLayout
    private lateinit var root: LinearLayout
    private lateinit var info: TextView
    private lateinit var panelBox: FrameLayout
    private var media: Uri? = null
    private var isVideo = false
    private var linked = false
    private var inEditor = false
    private var out: File? = null

    private var orig: Bitmap? = null
    private var prevSrc: Bitmap? = null
    private var atur = Atur(55, 35, 25, 10, 10)
    private var autoAtur = Atur(55, 35, 25, 10, 10)
    private var resIdx = 1
    private var gen = 0
    private var tab = 0
    private var cmp: ZoomCompareView? = null
    private val sbs = arrayOfNulls<SeekBar>(5)

    private var durUs = 0L
    private var tPos = 0L
    private var vW = 0
    private var vH = 0
    private var cmpFile: File? = null
    private var cmpOffsetUs = 0L
    private var cmpDurUs = 0L
    private var cmpBar: SeekBar? = null
    private var sibuk = false

    // musik dan lirik
    private var music: Uri? = null
    private var musicJudul = ""
    private var musicArtis = ""
    private var musicDurUs = 0L
    private var musicStartMs = 0L
    private var musicBerkas = ""
    private var puncak: FloatArray? = null
    private var gel: GelombangView? = null
    private var lirikView: LirikPreviewView? = null
    private lateinit var previewBox: FrameLayout
    private var prevAfter: Bitmap? = null
    private var videoFrame: Bitmap? = null
    private var lirikSumber = ""
    private var gl = GayaLirik()
    private val pewaktu = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private var vEfek: JernihEffect? = null
    private var tickVideo: Runnable? = null
    private var batasIdx = 0
    private var volMusik = 80
    private var volAsli = 100
    private var asliMute = false
    private var durFoto = 15
    private var lirik: List<Baris>? = null
    private var lirikOn = true
    private var lirikGeser = 0
    private var mp: MediaPlayer? = null

    private val hijau = Color.parseColor("#0A47D6")
    private val hijau2 = Color.parseColor("#1F78FF")
    private val gelap = Color.parseColor("#0A2A5E")
    private val redup = Color.parseColor("#4A6490")
    private val kaca = Color.parseColor("#B8FFFFFF")
    private val preset = listOf(Atur(55, 35, 25, 10, 10), Atur(35, 20, 45, 5, 8), Atur(80, 55, 15, 25, 0), Atur(40, 35, 65, 20, 15))

    private fun d(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun bg() = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#BCD9FF"), Color.parseColor("#E4F0FF"), Color.WHITE))
    private fun lp(w: Int, h: Int, wt: Float = 0f) = LinearLayout.LayoutParams(w, h, wt)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        host = FrameLayout(this).apply { fitsSystemWindows = true; background = bg() }
        setContentView(host)
        connectScreen()
        thread { safe { Wa.start(filesDir.absolutePath, this) } }
    }

    override fun onDestroy() { hentikanPutar(); player?.release(); player = null; super.onDestroy() }

    override fun onStop() { player?.pause(); hentikanPutar(); super.onStop() }

    override fun onBackPressed() { if (inEditor) kembali() else super.onBackPressed() }

    private fun safe(f: () -> Unit) = try { f() } catch (e: Throwable) { note(e.message ?: "Gagal") }

    // ---------- komponen tampilan ----------
    private fun screen(title: String, scroll: Boolean = true, withInfo: Boolean = true, back: Boolean = false) {
        TransitionManager.beginDelayedTransition(host, TransitionSet().addTransition(Fade()).addTransition(Slide(Gravity.END)).setDuration(240))
        host.removeAllViews()
        cmp = null; cmpBar = null
        for (i in sbs.indices) sbs[i] = null
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(d(18), d(12), d(18), d(12))
        }
        if (scroll) host.addView(ScrollView(this).apply { isFillViewport = true; addView(root) }, FrameLayout.LayoutParams(-1, -1))
        else host.addView(root, FrameLayout.LayoutParams(-1, -1))
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        if (back) {
            val tb = FrameLayout(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
                elevation = d(3).toFloat()
                isClickable = true
                setOnClickListener { kembali() }
                addView(Panah(this@MainActivity, hijau), FrameLayout.LayoutParams(-1, -1))
            }
            bar.addView(tb, lp(d(44), d(44)).apply { rightMargin = d(12) })
        } else {
            bar.addView(ImageView(this).apply { setImageResource(R.drawable.logo) }, lp(d(34), d(34)))
        }
        bar.addView(TextView(this).apply {
            text = title; textSize = 22f; setTextColor(gelap); typeface = Typeface.DEFAULT_BOLD
            setPadding(d(10), 0, 0, 0)
        })
        root.addView(bar, lp(-1, -2))
        if (withInfo) info = text("", 15f)
    }

    private fun text(s: String, size: Float, color: Int = gelap, parent: LinearLayout = root) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color); gravity = Gravity.CENTER
        setPadding(0, d(8), 0, d(8)); parent.addView(this, lp(-1, -2))
    }

    private fun kartu(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply { setColor(kaca); cornerRadius = d(28).toFloat() }
        elevation = d(4).toFloat()
        setPadding(d(18), d(14), d(18), d(18))
        root.addView(this, lp(-1, -2).apply { topMargin = d(12) })
    }

    private fun button(s: String, utama: Boolean = true, parent: LinearLayout = root, bobot: Float = 0f, f: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; textSize = 15f; stateListAnimator = null; maxLines = 1
        setTextColor(if (utama) Color.WHITE else hijau)
        background = if (utama) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(hijau2, hijau)).apply { cornerRadius = d(28).toFloat() }
        else GradientDrawable().apply { setColor(Color.parseColor("#E6FFFFFF")); cornerRadius = d(28).toFloat() }
        elevation = d(3).toFloat()
        setOnClickListener { f() }
        val l = if (bobot > 0f) lp(0, d(52), bobot).apply { marginStart = d(4); marginEnd = d(4) } else lp(-1, d(56))
        l.topMargin = d(10)
        parent.addView(this, l)
    }

    private fun kecil(s: String, utama: Boolean, f: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; textSize = 13f; stateListAnimator = null; minWidth = 0; minimumWidth = 0
        setPadding(d(14), 0, d(14), 0)
        setTextColor(if (utama) Color.WHITE else hijau)
        background = if (utama) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(hijau2, hijau)).apply { cornerRadius = d(20).toFloat() }
        else GradientDrawable().apply { setColor(Color.parseColor("#E6FFFFFF")); cornerRadius = d(20).toFloat(); setStroke(d(1), Color.parseColor("#C5D7F2")) }
        setOnClickListener { f() }
    }

    private fun field(h: String, parent: LinearLayout = root, awal: String = "") = EditText(this).apply {
        hint = h; setText(awal); setTextColor(gelap); setHintTextColor(redup); textSize = 15f; setSingleLine()
        setPadding(d(16), 0, d(16), 0)
        background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = d(20).toFloat(); setStroke(d(1), Color.parseColor("#C5D7F2")) }
        parent.addView(this, lp(-1, d(48)).apply { topMargin = d(8) })
    }

    private fun chips(nama: List<String>, pilih: Int, parent: LinearLayout = root, f: (Int) -> Unit): LinearLayout {
        val row = LinearLayout(this)
        val semua = mutableListOf<Button>()
        fun warnai(sel: Int) {
            semua.forEachIndexed { i, bt ->
                val on = i == sel
                bt.setTextColor(if (on) Color.WHITE else gelap)
                bt.background = if (on) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(hijau2, hijau)).apply { cornerRadius = d(22).toFloat() }
                else GradientDrawable().apply { setColor(Color.parseColor("#D9FFFFFF")); cornerRadius = d(22).toFloat(); setStroke(d(1), Color.parseColor("#C5D7F2")) }
            }
        }
        nama.forEachIndexed { i, n ->
            val bt = Button(this).apply {
                text = n; isAllCaps = false; textSize = 14f; stateListAnimator = null; minWidth = 0; minimumWidth = 0
                setPadding(d(16), 0, d(16), 0)
                setOnClickListener { warnai(i); f(i) }
            }
            semua.add(bt)
            row.addView(bt, lp(-2, d(42)).apply { rightMargin = d(8) })
        }
        warnai(pilih)
        val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
        parent.addView(hs, lp(-1, -2).apply { topMargin = d(8) })
        return row
    }

    private fun slider(p: LinearLayout, nama: String, awal: Int, maks: Int = 100, fmt: (Int) -> String = { "$it" },
                       onVal: (Int) -> Unit, onStop: () -> Unit = {}): SeekBar {
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val v = TextView(this).apply { text = fmt(awal); setTextColor(redup); textSize = 14f }
        row.addView(TextView(this).apply { text = nama; setTextColor(gelap); textSize = 15f }, lp(0, -2, 1f))
        row.addView(v)
        p.addView(row, lp(-1, -2).apply { topMargin = d(12) })
        val sb = SeekBar(this).apply {
            max = maks; progress = awal
            progressTintList = ColorStateList.valueOf(hijau)
            thumbTintList = ColorStateList.valueOf(hijau)
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#D3E2F8"))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, pr: Int, user: Boolean) { v.text = fmt(pr); onVal(pr) }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) { onStop() }
            })
        }
        p.addView(sb, lp(-1, -2))
        return sb
    }

    private fun setAtur(a: Atur) {
        atur = a
        val v = intArrayOf(a.tajam, a.detail, a.noise, a.kontras, a.warna)
        for (i in 0..4) sbs[i]?.progress = v[i]
        atur = a
        if (isVideo) sinkronEfek()
    }

    // ---------- layar hubungkan ----------
    private var qr: ImageView? = null
    private var kode: TextView? = null
    private fun connectScreen() {
        inEditor = false
        screen("Pixora")
        text("Status WhatsApp,\njernih dan tajam.", 30f).apply { gravity = Gravity.START; typeface = Typeface.DEFAULT_BOLD }
        info.text = "Tautkan sekali, lalu kirim foto dan video HD langsung ke Status."
        info.setTextColor(redup)
        val k = kartu()
        text("Nomor WhatsApp", 14f, redup, k)
        val phone = field("Contoh 6281234567890", k)
        phone.inputType = 3
        val kd = text("", 34f, hijau, kartu())
        kd.typeface = Typeface.DEFAULT_BOLD
        kd.letterSpacing = 0.12f
        kode = kd
        button("Minta kode tautan") {
            val n = phone.text.toString().filter { it.isDigit() }
            note("Meminta kode...")
            thread { safe {
                val c = Wa.pair(n)
                runOnUiThread { kd.text = c }
                note("Buka WhatsApp, Perangkat tertaut, Tautkan dengan nomor telepon, lalu masukkan kode di atas.")
            } }
        }
        text("Atau pindai QR dari HP lain", 13f, redup)
        qr = ImageView(this).apply { adjustViewBounds = true; root.addView(this, lp(d(200), d(200))) }
    }

    private fun home() {
        inEditor = false
        screen("Pixora")
        info.text = "Pilih foto atau video yang mau dijernihkan."
        info.setTextColor(redup)
        button("Pilih foto") { pick("image/*", 1) }
        button("Pilih video", false) { pick("video/*", 1) }
    }

    private fun resetMusik() {
        hentikanPutar()
        music = null; musicJudul = ""; musicArtis = ""; musicDurUs = 0; musicStartMs = 0; musicBerkas = ""; puncak = null
        volMusik = 80; volAsli = 100; asliMute = false; durFoto = 15
        lirik = null; lirikOn = true; lirikGeser = 0; gl = GayaLirik(); lirikSumber = ""
    }

    private fun kembali() { player?.release(); player = null; vEfek = null; resetMusik(); home() }

    // ---------- editor satu halaman ----------
    private fun editor() {
        inEditor = true
        screen(if (isVideo) "Jernihkan video" else "Jernihkan foto", scroll = false, withInfo = false, back = true)
        out = null; cmpFile = null; gen++; tab = 0; autoAtur = atur
        val cv = ZoomCompareView(this)
        cmp = cv
        previewBox = FrameLayout(this)
        root.addView(previewBox, lp(-1, 0).apply { weight = 1f; topMargin = d(8) })
        previewBox.addView(cv, FrameLayout.LayoutParams(-1, -1))
        info = TextView(this).apply {
            textSize = 13f; setTextColor(redup); maxLines = 2; gravity = Gravity.CENTER
            ellipsize = TextUtils.TruncateAt.END; setPadding(0, d(6), 0, d(6))
        }
        root.addView(info, lp(-1, -2))
        cv.onZoom = { z -> if (z > 1f) note("Zoom ${"%.1f".format(z)}x. Ketuk dua kali untuk kembali.") }
        if (!isVideo) cv.set(prevSrc ?: orig!!, null)
        note("Cubit untuk zoom. Geser garis untuk membandingkan.")
        chips(listOf("Alat", if (isVideo) "Video" else "Hasil", "Musik", "Lirik"), 0) { tab = it; tampilTab() }
        panelBox = FrameLayout(this).apply { background = GradientDrawable().apply { setColor(kaca); cornerRadius = d(24).toFloat() } }
        root.addView(panelBox, lp(-1, (resources.displayMetrics.heightPixels * 0.30f).toInt()).apply { topMargin = d(8) })
        val aksi = LinearLayout(this)
        root.addView(aksi, lp(-1, -2))
        button("Kirim ke Status", false, aksi, 1f) { kirimDialog() }
        button(if (isVideo) "Jernihkan video" else "Terapkan HD", true, aksi, 1.3f) { if (isVideo) exportVideo(0, 60000, false) else terapkanFoto() }
        if (isVideo) siapkanPemutar()
        tampilTab()
        if (!isVideo) refreshPreview()
    }

    private fun dasarLirik(): Bitmap? = if (isVideo) videoFrame else (prevAfter ?: prevSrc)

    private fun pilihPreview() {
        previewBox.removeAllViews()
        lirikView = null
        val dasar = dasarLirik()
        val p = player
        if (tab == 3 && music != null && dasar != null) {
            p?.pause()
            val lv = LirikPreviewView(this)
            lv.dasar = dasar; lv.baris = lirik; lv.gaya = gl; lv.geserUs = lirikGeser * 100_000L
            lv.waktuUs = musicStartMs * 1000L + 1_000_000L
            lv.memutar = mp != null
            lirikView = lv
            previewBox.addView(lv, FrameLayout.LayoutParams(-1, -1))
            note("Geser lirik untuk memindahkan. Cubit untuk mengubah ukuran.")
        } else if (isVideo && p != null && (tab == 0 || tab == 2)) {
            previewBox.addView(buatPemutar(p), FrameLayout.LayoutParams(-1, -1))
            note("Ketuk untuk memutar. Geser garis untuk membandingkan sebelum dan sesudah.")
        } else {
            p?.pause()
            cmp?.let { previewBox.addView(it, FrameLayout.LayoutParams(-1, -1)) }
        }
    }

    private fun tampilTab() {
        if (!inEditor || !::previewBox.isInitialized) return
        panelBox.removeAllViews()
        for (i in sbs.indices) sbs[i] = null
        pilihPreview()
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(d(16), d(4), d(16), d(14)) }
        panelBox.addView(ScrollView(this).apply { addView(col) }, FrameLayout.LayoutParams(-1, -1))
        when (tab) { 0 -> tabAlat(col); 1 -> tabHasil(col); 2 -> tabMusik(col); else -> tabLirik(col) }
    }

    private fun ubah(a: Atur) { atur = a; if (isVideo) sinkronEfek() }

    private fun sinkronEfek() {
        val a = atur
        vEfek?.let { it.tajam = a.tajam / 100f * 1.6f; it.noise = a.noise / 100f; it.kontras = a.kontras / 100f * 0.35f; it.warna = a.warna / 100f * 0.6f }
        segarkanVideo()
    }

    private fun segarkanVideo() {
        val p = player ?: return
        if (!p.isPlaying) p.seekTo(p.currentPosition)
    }

    private fun bitrateUntuk(durS: Double): Int {
        val dasar = when (resIdx) { 0 -> 6_000_000; 1 -> 12_000_000; else -> 40_000_000 }
        val mb = when (batasIdx) { 0 -> 16; 1 -> 32; else -> 0 }
        if (mb == 0) return dasar
        val muat = mb * 1024.0 * 1024.0 * 8 * 0.92 / max(durS, 1.0) - 128_000
        return min(dasar.toDouble(), muat).coerceAtLeast(500_000.0).toInt()
    }

    private fun perkiraanMb(): String {
        val durS = min(60.0, max(1.0, durUs / 1e6))
        return "%.0f".format((bitrateUntuk(durS) + 128_000) * durS / 8 / 1048576)
    }

    private fun ramah(e: Throwable): String {
        val m = e.message ?: e.toString()
        val l = m.lowercase()
        val isi = when {
            e is OutOfMemoryError || "outofmemory" in l -> "Memori HP tidak cukup untuk file sebesar ini. Pilih batas ukuran lebih kecil lalu jernihkan lagi."
            "413" in l || "too large" in l || "entity" in l -> "File terlalu besar untuk Status. Pilih batas ukuran yang lebih kecil, misalnya 16 MB."
            "timeout" in l || "deadline" in l || "timed out" in l -> "Koneksi lambat atau terputus saat mengunggah. Coba lagi dengan koneksi yang lebih baik."
            "resolve" in l || "no such host" in l || "network" in l || "connection" in l -> "Tidak ada koneksi internet yang stabil."
            "belum tersambung" in l || "not logged" in l -> "WhatsApp belum tersambung. Tautkan ulang di layar awal."
            else -> "Gagal mengirim ke Status."
        }
        return "$isi\nKode: ${m.take(120)}"
    }

    private fun siapkanPemutar() {
        player?.release()
        val a = atur
        val ef = JernihEffect(a.tajam / 100f * 1.6f, a.noise / 100f, a.kontras / 100f * 0.35f, a.warna / 100f * 0.6f)
        ef.split = 0.5f
        vEfek = ef
        val p = ExoPlayer.Builder(this).build()
        p.setMediaItem(MediaItem.fromUri(media!!))
        p.setVideoEffects(listOf<Effect>(ef))
        p.repeatMode = Player.REPEAT_MODE_ONE
        p.prepare()
        p.playWhenReady = false
        player = p
    }

    private fun buatPemutar(p: ExoPlayer): View {
        val ef = vEfek!!
        val box = FrameLayout(this).apply {
            background = GradientDrawable().apply { setColor(Color.parseColor("#0B1220")); cornerRadius = d(28).toFloat() }
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
        }
        val tv = TextureView(this)
        box.addView(tv, FrameLayout.LayoutParams(1, 1, Gravity.CENTER))
        val pis = PemisahView(this, ef)
        box.addView(pis, FrameLayout.LayoutParams(1, 1, Gravity.CENTER))
        val sb = SeekBar(this).apply {
            max = 1000
            progressTintList = ColorStateList.valueOf(Color.WHITE)
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#66FFFFFF"))
        }
        box.addView(sb, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(d(8), 0, d(8), d(6)) })
        box.addOnLayoutChangeListener { _, l, t, r, b, _, _, _, _ ->
            val w = r - l; val h = b - t
            if (w > 0 && h > 0 && vH > 0) {
                val ar = vW.toFloat() / vH
                var tw = w; var th = (w / ar).toInt()
                if (th > h) { th = h; tw = (h * ar).toInt() }
                for (v in listOf<View>(tv, pis)) {
                    val lpv = v.layoutParams as FrameLayout.LayoutParams
                    if (lpv.width != tw || lpv.height != th) { lpv.width = tw; lpv.height = th; v.layoutParams = lpv }
                }
            }
        }
        p.setVideoTextureView(tv)
        pis.memutar = p.isPlaying
        pis.onTap = { if (p.isPlaying) p.pause() else p.play(); pis.memutar = p.isPlaying; pis.invalidate() }
        pis.onGeser = { segarkanVideo() }
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, pr: Int, user: Boolean) {
                if (user) { val dur = p.duration; if (dur > 0) p.seekTo(dur * pr / 1000) }
            }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
        tickVideo?.let { pewaktu.removeCallbacks(it) }
        val r = object : Runnable {
            override fun run() {
                if (!sb.isAttachedToWindow) return
                val dur = p.duration
                if (dur > 0 && !sb.isPressed) sb.progress = (p.currentPosition * 1000 / dur).toInt()
                if (pis.memutar != p.isPlaying) { pis.memutar = p.isPlaying; pis.invalidate() }
                pewaktu.postDelayed(this, 250)
            }
        }
        tickVideo = r
        pewaktu.postDelayed(r, 250)
        return box
    }

    private fun tabAlat(col: LinearLayout) {
        chips(listOf("Otomatis", "Foto", "Potret", "Teks", "Malam"), 0, col) { i ->
            setAtur(if (i == 0) autoAtur else preset[i - 1])
            if (!isVideo) refreshPreview()
        }
        val stop = { if (!isVideo) refreshPreview() }
        sbs[0] = slider(col, "Pertajam", atur.tajam, onVal = { ubah(atur.copy(tajam = it)) }, onStop = stop)
        if (!isVideo) sbs[1] = slider(col, "Detail halus", atur.detail, onVal = { ubah(atur.copy(detail = it)) }, onStop = stop)
        sbs[2] = slider(col, "Kurangi noise", atur.noise, onVal = { ubah(atur.copy(noise = it)) }, onStop = stop)
        sbs[3] = slider(col, "Kontras", atur.kontras, onVal = { ubah(atur.copy(kontras = it)) }, onStop = stop)
        sbs[4] = slider(col, "Warna hidup", atur.warna, onVal = { ubah(atur.copy(warna = it)) }, onStop = stop)
    }

    private fun tabHasil(col: LinearLayout) {
        text("Resolusi hasil", 14f, gelap, col).gravity = Gravity.START
        val ket = text("", 13f, redup, col)
        ket.gravity = Gravity.START
        fun ukuran() {
            if (isVideo) {
                val s = when (resIdx) { 0 -> 720; 1 -> 1080; else -> 2160 }
                val k = s.toFloat() / min(vW, vH)
                ket.text = "Hasil sekitar ${(vW * k).toInt() / 2 * 2} x ${(vH * k).toInt() / 2 * 2}. Asli $vW x $vH. Perkiraan ukuran ${perkiraanMb()} MB."
            } else {
                val o = orig!!
                val (w, h) = targetFoto()
                ket.text = "Hasil $w x $h piksel. Asli ${o.width} x ${o.height}."
            }
        }
        chips(if (isVideo) listOf("720p", "1080p", "4K") else listOf("Asli", "2x", "4x"), resIdx, col) { resIdx = it; ukuran() }
        if (isVideo) {
            text("Batas ukuran file", 14f, gelap, col).gravity = Gravity.START
            chips(listOf("16 MB", "32 MB", "Bebas"), batasIdx, col) { batasIdx = it; ukuran() }
        }
        ukuran()
        if (isVideo) {
            slider(col, "Posisi frame", min(100, (tPos * 100 / max(durUs, 1L)).toInt()),
                fmt = { "%.1f dtk".format(durUs / 1e6 * it / 100) }, onVal = {}, onStop = {})
                .setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar, p: Int, u: Boolean) {}
                    override fun onStartTrackingTouch(s: SeekBar) {}
                    override fun onStopTrackingTouch(s: SeekBar) {
                        tPos = durUs * s.progress / 100
                        val u = media!!
                        thread { frameAt(u, tPos)?.let { f -> videoFrame = f; runOnUiThread { cmp?.set(f, null) } } }
                    }
                })
        }
        if (isVideo || music != null) {
            val sb = slider(col, "Periksa hasil", 0, fmt = { "$it%" }, onVal = {}, onStop = {})
            sb.isEnabled = cmpFile != null
            sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, u: Boolean) {}
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) { bandingkan(s.progress) }
            })
            cmpBar = sb
        }
        if (isVideo) button("Pratinjau 3 detik", false, col) { exportVideo(tPos, 3000, true) }
        button("Reset zoom", false, col) { cmp?.reset() }
    }

    private fun wkt(ms: Long): String { val s = ms / 1000; return "${s / 60}:${"%02d".format(s % 60)}" }
    private fun klipMs(): Long = if (isVideo) min(60_000L, max(1000L, durUs / 1000)) else durFoto * 1000L

    private fun tabMusik(col: LinearLayout) {
        if (isVideo) {
            text("Suara asli video", 14f, gelap, col).gravity = Gravity.START
            chips(listOf("Nyala", "Mati"), if (asliMute) 1 else 0, col) { asliMute = it == 1 }
            slider(col, "Volume suara asli", volAsli, onVal = { volAsli = it })
        }
        button("Pilih file lagu", music == null, col) { pick("audio/*", 2) }
        button("Ambil audio dari video", false, col) { pick("video/*", 5) }
        if (music == null) {
            text("Lagu diambil dari perangkatmu. Audio dari video hanya dipakai di Pixora dan tidak disimpan.", 12f, redup, col).gravity = Gravity.START
            return
        }
        val t = text(if (musicArtis.isBlank()) musicJudul else "$musicJudul - $musicArtis", 15f, gelap, col)
        t.gravity = Gravity.START; t.typeface = Typeface.DEFAULT_BOLD
        val g = GelombangView(this)
        gel = g
        g.puncak = puncak; g.durMs = max(1000L, musicDurUs / 1000); g.klipMs = klipMs(); g.mulaiMs = musicStartMs
        col.addView(g, lp(-1, d(84)).apply { topMargin = d(6) })
        val lab = text("", 13f, gelap, col)
        fun label() { lab.text = "Mulai ${wkt(musicStartMs)}    Selesai ${wkt(min(musicStartMs + klipMs(), g.durMs))}" }
        label()
        g.onMulai = { ms -> musicStartMs = ms; label(); mp?.seekTo(ms.toInt()) }
        lateinit var bp: Button
        bp = button(if (mp != null) "Henti" else "Putar dari ${wkt(musicStartMs)}", false, col) {
            putarPratinjau(); bp.text = if (mp != null) "Henti" else "Putar dari ${wkt(musicStartMs)}"
        }
        slider(col, "Volume musik", volMusik, onVal = { volMusik = it; try { mp?.setVolume(it / 100f, it / 100f) } catch (e: Exception) {} })
        if (!isVideo) slider(col, "Durasi video", durFoto - 5, maks = 55, fmt = { "${it + 5} dtk" },
            onVal = { durFoto = it + 5; g.klipMs = klipMs(); label(); g.invalidate() })
        button("Hapus musik", false, col) { hentikanPutar(); music = null; lirik = null; puncak = null; tampilTab() }
    }

    private fun tabLirik(col: LinearLayout) {
        if (music == null) {
            text("Pilih lagu dulu di tab Musik. Lirik mengikuti waktu lagu.", 14f, redup, col).gravity = Gravity.START
            return
        }
        val l = lirik
        val st = text(if (l == null) "Belum ada lirik. Pilih salah satu cara di bawah." else "Lirik siap: ${l.size} baris ($lirikSumber).", 13f, redup, col)
        st.gravity = Gravity.START
        chips(listOf("File .lrc", "Folder lagu", "Dalam lagu"), -1, col) { i ->
            when (i) {
                0 -> pick("*/*", 3)
                1 -> startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 4)
                else -> {
                    st.text = "Membaca lirik dari dalam lagu..."
                    val u = music!!
                    thread {
                        val r = try { LirikTertanam.baca(this, u) } catch (e: Throwable) { null }
                        runOnUiThread {
                            if (r == null) st.text = "Lagu ini tidak menyimpan lirik bertanda waktu."
                            else { lirik = r; lirikSumber = "dalam lagu"; tampilTab() }
                        }
                    }
                }
            }
        }
        lateinit var bp: Button
        bp = button(if (mp != null) "Henti" else "Putar pratinjau", false, col) {
            putarPratinjau(); bp.text = if (mp != null) "Henti" else "Putar pratinjau"
        }
        text("Gaya", 14f, gelap, col).gravity = Gravity.START
        chips(listOf("Satu baris", "Tiga baris", "Kartu kaca"), gl.gaya, col) { gl.gaya = it; lirikView?.invalidate() }
        text("Warna", 14f, gelap, col).gravity = Gravity.START
        chips(listOf("Putih", "Kuning", "Biru muda"), gl.warna, col) { gl.warna = it; lirikView?.invalidate() }
        slider(col, "Ukuran", ((gl.skala * 100).toInt() - 40).coerceIn(0, 260), maks = 260, fmt = { "${it + 40}%" },
            onVal = { gl.skala = (it + 40) / 100f; lirikView?.invalidate() })
        text("Tampilkan lirik", 14f, gelap, col).gravity = Gravity.START
        chips(listOf("Hidup", "Mati"), if (lirikOn) 0 else 1, col) { lirikOn = it == 0 }
        slider(col, "Geser waktu lirik", 50 + lirikGeser, fmt = { "%.1f dtk".format((it - 50) / 10f) },
            onVal = { lirikGeser = it - 50; lirikView?.geserUs = lirikGeser * 100_000L; lirikView?.invalidate() })
        text("Angka plus membuat lirik muncul lebih cepat, minus lebih lambat.", 12f, redup, col).gravity = Gravity.START
        button("Reset posisi dan ukuran", false, col) { gl.px = 0.5f; gl.py = 0.78f; gl.skala = 1f; tampilTab() }
    }

    private val ticker = object : Runnable {
        override fun run() {
            val p = mp ?: return
            try {
                val pos = p.currentPosition.toLong()
                if (pos >= musicStartMs + klipMs()) p.seekTo(musicStartMs.toInt())
                gel?.let { it.posisiMs = pos; it.invalidate() }
                lirikView?.let { it.waktuUs = pos * 1000L; it.memutar = true; it.invalidate() }
            } catch (e: Exception) {}
            pewaktu.postDelayed(this, 33)
        }
    }

    private fun putarPratinjau() {
        if (mp != null) { hentikanPutar(); return }
        val u = music ?: return
        try {
            mp = MediaPlayer().apply {
                setDataSource(this@MainActivity, u)
                setOnPreparedListener { it.seekTo(musicStartMs.toInt()); it.setVolume(volMusik / 100f, volMusik / 100f); it.start(); pewaktu.post(ticker) }
                setOnErrorListener { _, _, _ -> hentikanPutar(); true }
                prepareAsync()
            }
        } catch (e: Exception) { hentikanPutar() }
    }

    private fun hentikanPutar() {
        pewaktu.removeCallbacks(ticker)
        try { mp?.release() } catch (e: Exception) {}
        mp = null
        gel?.let { it.posisiMs = -1; it.invalidate() }
        lirikView?.let { it.memutar = false; it.waktuUs = musicStartMs * 1000L + 1_000_000L; it.invalidate() }
    }

    private fun ambilAudioVideo(u: Uri) {
        val nama = namaBerkas(u)
        val f = File(cacheDir, "audio_video.m4a")
        f.delete()
        note("Mengambil audio dari video...")
        val item = EditedMediaItem.Builder(MediaItem.fromUri(u)).setRemoveVideo(true).build()
        Transformer.Builder(this).setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(c: Composition, r: ExportResult) { thread { setMusik(Uri.fromFile(f), "", "", nama) } }
                override fun onError(c: Composition, r: ExportResult, e: ExportException) { note("Gagal mengambil audio: ${e.message}") }
            }).build().start(Composition.Builder(listOf(EditedMediaItemSequence(listOf(item), false))).build(), f.absolutePath)
    }

    private fun bacaTeks(u: Uri): String = contentResolver.openInputStream(u)!!.bufferedReader().use { it.readText() }

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    private fun cariLrc(tree: Uri, nama: String): Uri? {
        val antre = ArrayDeque<String>()
        antre.add(DocumentsContract.getTreeDocumentId(tree))
        var cek = 0
        val target = norm(nama)
        while (antre.isNotEmpty() && cek < 4000) {
            val id = antre.removeFirst()
            val anak = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
            contentResolver.query(anak, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE), null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    cek++
                    val did = c.getString(0)
                    val n = c.getString(1) ?: ""
                    val m = c.getString(2) ?: ""
                    if (m == DocumentsContract.Document.MIME_TYPE_DIR) antre.add(did)
                    else if (n.endsWith(".lrc", true) && norm(n.substringBeforeLast('.')) == target) return DocumentsContract.buildDocumentUriUsingTree(tree, did)
                }
            }
        }
        return null
    }

    private fun cariLirikOtomatis() {
        val u = music ?: return
        val nama = musicBerkas
        thread {
            var l: List<Baris>? = null
            var sumber = ""
            try { l = LirikTertanam.baca(this, u); if (l != null) sumber = "dalam lagu" } catch (e: Throwable) {}
            if (l == null) {
                val t = getSharedPreferences("pixora", Context.MODE_PRIVATE).getString("pohon", null)
                if (t != null && nama.isNotBlank()) {
                    try {
                        val f = cariLrc(Uri.parse(t), nama)
                        if (f != null) { val p = Lirik.parse(bacaTeks(f)); if (p.isNotEmpty()) { l = p; sumber = "folder lagu" } }
                    } catch (e: Throwable) {}
                }
            }
            val hasil = l
            if (hasil != null) runOnUiThread {
                if (music == u) {
                    lirik = hasil; lirikSumber = sumber
                    if (inEditor) { note("Lirik ditemukan: ${hasil.size} baris ($sumber)"); if (tab == 2 || tab == 3) tampilTab() }
                }
            }
        }
    }

    private fun namaBerkas(u: Uri): String {
        var n = ""
        try {
            contentResolver.query(u, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0) n = c.getString(i) ?: ""
                }
            }
        } catch (e: Exception) {}
        return n.substringBeforeLast('.')
    }

    private fun setMusik(u: Uri, judul: String, artis: String, berkas: String) {
        var j = judul; var a = artis
        try {
            val m = MediaMetadataRetriever()
            m.setDataSource(this, u)
            musicDurUs = (m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L) * 1000
            if (j.isBlank()) j = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: ""
            if (a.isBlank()) a = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: ""
            m.release()
        } catch (e: Exception) {}
        if (j.isBlank()) j = berkas
        music = u; musicJudul = j; musicArtis = a; musicBerkas = berkas; musicStartMs = 0; lirik = null; lirikSumber = ""; puncak = null
        gl.judul = j
        runOnUiThread { hentikanPutar(); if (inEditor) { tampilTab(); note("Musik dipilih: $j") } }
        thread {
            try {
                val p = Gelombang.hitung(this, u, 240)
                puncak = p
                runOnUiThread { gel?.let { it.puncak = p; it.invalidate() } }
            } catch (e: Throwable) {}
        }
        cariLirikOtomatis()
    }

    private fun kirimDialog() {
        if (out == null) { note(if (isVideo) "Tekan Jernihkan video dulu" else "Tekan Terapkan HD dulu"); return }
        val et = EditText(this).apply { hint = "Keterangan (boleh kosong)"; setPadding(d(20), d(12), d(20), d(12)) }
        AlertDialog.Builder(this).setTitle("Kirim ke Status").setView(et)
            .setPositiveButton("Kirim") { _, _ -> send(et.text.toString()) }
            .setNegativeButton("Batal", null).show()
    }

    private fun targetFoto(): Pair<Int, Int> {
        val o = orig!!
        val f = when (resIdx) { 0 -> 1f; 1 -> 2f; else -> 4f }
        val long = max(o.width, o.height)
        val tl = min(4096, (long * f).toInt())
        val k = tl.toFloat() / long
        return Pair(max(2, (o.width * k).toInt()), max(2, (o.height * k).toInt()))
    }

    private fun refreshPreview() {
        val src = prevSrc ?: return
        val g = ++gen
        val a = atur
        note("Menghitung pratinjau...")
        thread {
            try {
                val r = Enhancer.jernihkan(src, a, src.width, src.height)
                runOnUiThread { if (g == gen) { prevAfter = r; cmp?.set(src, r); note("Pratinjau siap. Tekan Terapkan HD untuk hasil penuh.") } }
            } catch (e: Throwable) { note("Gagal: ${e.message}") }
        }
    }

    private fun terapkanFoto() {
        if (sibuk) return
        val o = orig ?: return
        sibuk = true
        val a = atur
        val (w, h) = targetFoto()
        note("Memproses foto $w x $h, tunggu sebentar...")
        thread {
            try {
                val r = Enhancer.jernihkan(o, a, w, h)
                val f = File(cacheDir, "hd.jpg")
                f.outputStream().use { r.compress(Bitmap.CompressFormat.JPEG, 97, it) }
                runOnUiThread {
                    sibuk = false
                    gen++
                    cmp?.set(o, r)
                    if (music != null) exportFotoMusik(f) else { out = f; note("Sudah HD $w x $h. Cubit foto untuk memeriksa detail.") }
                }
            } catch (e: Throwable) { sibuk = false; note("Gagal: ${e.message}") }
        }
    }

    // ---------- video ----------
    private fun frameAt(u: Uri, us: Long): Bitmap? = try {
        val r = MediaMetadataRetriever()
        r.setDataSource(this, u)
        val f = r.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST)
        r.release(); f
    } catch (e: Exception) { null }

    private fun bandingkan(pct: Int) {
        val f = cmpFile ?: return
        val t = cmpDurUs * pct / 100
        val off = cmpOffsetUs
        val u = media
        thread {
            val b = if (isVideo && u != null) frameAt(u, off + t) else orig
            val a = frameAt(Uri.fromFile(f), t)
            if (b != null && a != null) runOnUiThread { cmp?.set(b, a) }
        }
    }

    private fun volume(v: Float): List<AudioProcessor> {
        if (v >= 0.999f) return listOf()
        val p = ChannelMixingAudioProcessor()
        p.putChannelMixingMatrix(ChannelMixingMatrix.create(1, 1).scaleBy(v))
        p.putChannelMixingMatrix(ChannelMixingMatrix.create(2, 2).scaleBy(v))
        return listOf<AudioProcessor>(p)
    }

    private fun lirikFx(w: Int, h: Int): List<Effect> {
        val l = lirik
        if (!lirikOn || music == null || l == null || l.isEmpty()) return listOf()
        val geser = musicStartMs * 1000L + lirikGeser * 100_000L
        val g = gl.salin()
        if (g.gaya != 2) g.judul = ""
        return listOf<Effect>(OverlayEffect(listOf<TextureOverlay>(LirikOverlay(l, geser, w, h, g, true), LirikOverlay(l, geser, w, h, g, false))))
    }

    private fun musikItem(): EditedMediaItem {
        val klip = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(musicStartMs).build()
        val mi = MediaItem.Builder().setUri(music!!).setClippingConfiguration(klip).build()
        return EditedMediaItem.Builder(mi).setRemoveVideo(true).setEffects(Effects(volume(volMusik / 100f), listOf())).build()
    }

    private fun exportVideo(startUs: Long, lenMs: Long, pratinjau: Boolean) {
        if (sibuk) return
        val u = media ?: return
        sibuk = true
        val s = when (resIdx) { 0 -> 720; 1 -> 1080; else -> 2160 }
        val k = s.toFloat() / min(vW, vH)
        val w = (vW * k).toInt() / 2 * 2
        val h = (vH * k).toInt() / 2 * 2
        val br = bitrateUntuk(min(60.0, max(1.0, durUs / 1e6)))
        val klip = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startUs / 1000).setEndPositionMs(startUs / 1000 + lenMs).build()
        val item = MediaItem.Builder().setUri(u).setClippingConfiguration(klip).build()
        val a = atur
        val fx = mutableListOf<Effect>(
            Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT),
            JernihEffect(a.tajam / 100f * 1.6f, a.noise / 100f, a.kontras / 100f * 0.35f, a.warna / 100f * 0.6f)
        )
        fx.addAll(lirikFx(w, h))
        val main = EditedMediaItem.Builder(item)
            .setEffects(Effects(if (asliMute) listOf() else volume(volAsli / 100f), fx))
            .setRemoveAudio(asliMute).build()
        val seq = mutableListOf(EditedMediaItemSequence(listOf(main), false))
        if (music != null) seq.add(EditedMediaItemSequence(listOf(musikItem()), true))
        val f = File(cacheDir, if (pratinjau) "pv.mp4" else "hd.mp4")
        f.delete()
        val enc = DefaultEncoderFactory.Builder(this)
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder().setBitrate(br)
                    .setBitrateMode(MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR).build())
            .setEnableFallback(true).build()
        val h0 = Handler(Looper.getMainLooper())
        val ph = ProgressHolder()
        var jalan = true
        lateinit var t: Transformer
        t = Transformer.Builder(this).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(enc)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(c: Composition, r: ExportResult) {
                    jalan = false; sibuk = false
                    if (pratinjau) { cmpFile = f; cmpOffsetUs = startUs; cmpDurUs = min(3_000_000L, max(durUs - startUs, 1L)) }
                    else { out = f; cmpFile = f; cmpOffsetUs = 0; cmpDurUs = min(60_000_000L, durUs) }
                    cmpBar?.apply { isEnabled = true; progress = 0 }
                    bandingkan(0)
                    note(if (pratinjau) "Pratinjau siap. Buka tab Video, geser Periksa hasil, cubit untuk zoom." else "Video sudah HD $w x $h (${"%.1f".format(f.length() / 1048576.0)} MB). Periksa hasilnya, lalu kirim.")
                }
                override fun onError(c: Composition, r: ExportResult, e: ExportException) {
                    jalan = false; sibuk = false; note("Gagal: ${e.message}")
                }
            }).build()
        h0.post(object : Runnable {
            override fun run() {
                if (!jalan) return
                if (t.getProgress(ph) != Transformer.PROGRESS_STATE_NOT_STARTED) note("Memproses video ${ph.progress}%")
                h0.postDelayed(this, 500)
            }
        })
        note("Memproses video...")
        t.start(Composition.Builder(seq).build(), f.absolutePath)
    }

    private fun exportFotoMusik(photo: File) {
        sibuk = true
        val item = MediaItem.Builder().setUri(Uri.fromFile(photo)).setImageDurationMs(durFoto * 1000L).build()
        val fx = mutableListOf<Effect>(Presentation.createForWidthAndHeight(1080, 1920, Presentation.LAYOUT_SCALE_TO_FIT))
        fx.addAll(lirikFx(1080, 1920))
        val main = EditedMediaItem.Builder(item).setEffects(Effects(listOf(), fx)).setFrameRate(30).build()
        val seq = mutableListOf(EditedMediaItemSequence(listOf(main), false), EditedMediaItemSequence(listOf(musikItem()), true))
        val f = File(cacheDir, "hd.mp4")
        f.delete()
        note("Membuat video dari foto dan musik...")
        Transformer.Builder(this).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(c: Composition, r: ExportResult) {
                    sibuk = false; out = f; cmpFile = f; cmpOffsetUs = 0; cmpDurUs = durFoto * 1_000_000L
                    if (tab == 1) tampilTab()
                    bandingkan(0)
                    note("Video sudah jadi. Periksa frame di tab Hasil, lalu kirim.")
                }
                override fun onError(c: Composition, r: ExportResult, e: ExportException) { sibuk = false; note("Gagal: ${e.message}") }
            }).build().start(Composition.Builder(seq).build(), f.absolutePath)
    }

    // ---------- pilih berkas ----------
    private fun pick(type: String, code: Int) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE)
        startActivityForResult(i, code)
    }

    override fun onActivityResult(q: Int, r: Int, d: Intent?) {
        val u = d?.data ?: return
        if (q == 2) { thread { setMusik(u, "", "", namaBerkas(u)) }; return }
        if (q == 5) { ambilAudioVideo(u); return }
        if (q == 4) {
            try { contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (e: Exception) {}
            getSharedPreferences("pixora", Context.MODE_PRIVATE).edit().putString("pohon", u.toString()).apply()
            note("Folder lagu disimpan. Mencari lirik...")
            cariLirikOtomatis()
            return
        }
        if (q == 3) {
            thread {
                try {
                    val teks = contentResolver.openInputStream(u)!!.bufferedReader().use { it.readText() }
                    val l = Lirik.parse(teks)
                    runOnUiThread {
                        if (l.isEmpty()) note("File tidak berisi lirik bertanda waktu (.lrc)")
                        else { lirik = l; lirikSumber = "file .lrc"; note("Lirik dimuat: ${l.size} baris"); if (tab == 2 || tab == 3) tampilTab() }
                    }
                } catch (e: Throwable) { note("Gagal membaca lirik: ${e.message}") }
            }
            return
        }
        media = u; resetMusik()
        isVideo = contentResolver.getType(u)?.startsWith("video") == true
        resIdx = 1
        Toast.makeText(this, "Memuat...", Toast.LENGTH_SHORT).show()
        thread { safe {
            if (isVideo) {
                val m = MediaMetadataRetriever()
                m.setDataSource(this, u)
                val w = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)!!.toInt()
                val h = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)!!.toInt()
                val rot = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toInt() ?: 0
                durUs = (m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L) * 1000
                m.release()
                if (rot == 90 || rot == 270) { vW = h; vH = w } else { vW = w; vH = h }
                tPos = 0
                val f0 = frameAt(u, 0)
                videoFrame = f0
                if (f0 != null) atur = Enhancer.otomatis(f0)
                runOnUiThread { editor(); if (f0 != null) cmp?.set(f0, null) }
            } else {
                val o = muatFoto(u)
                val k = min(1f, 1280f / max(o.width, o.height))
                prevSrc = if (k < 1f) Bitmap.createScaledBitmap(o, (o.width * k).toInt(), (o.height * k).toInt(), true) else o
                orig = o; prevAfter = null
                atur = Enhancer.otomatis(prevSrc!!)
                runOnUiThread { editor() }
            }
        } }
    }

    private fun muatFoto(u: Uri): Bitmap {
        val batas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(u)!!.use { BitmapFactory.decodeStream(it, null, batas) }
        val sisi = max(batas.outWidth, batas.outHeight)
        var skala = 1
        while (sisi / (skala * 2) >= 4096) skala *= 2
        val opsi = BitmapFactory.Options().apply { inSampleSize = skala }
        var b = contentResolver.openInputStream(u)!!.use { BitmapFactory.decodeStream(it, null, opsi) }!!
        val putar = try {
            contentResolver.openInputStream(u)!!.use {
                when (android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                    6 -> 90f
                    3 -> 180f
                    8 -> 270f
                    else -> 0f
                }
            }
        } catch (e: Exception) { 0f }
        if (putar != 0f) {
            val m = Matrix().apply { postRotate(putar) }
            b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
        }
        val s = max(b.width, b.height)
        if (s > 4096) {
            val k = 4096f / s
            b = Bitmap.createScaledBitmap(b, (b.width * k).toInt(), (b.height * k).toInt(), true)
        }
        return b
    }

    // ---------- kirim ----------
    private fun send(cap: String) {
        val f = out ?: return note(if (isVideo) "Tekan Jernihkan video dulu" else "Tekan Terapkan HD dulu")
        note("Menyiapkan file...")
        thread {
            try {
                val video = f.extension == "mp4"
                if (video) Faststart.perbaiki(f)
                var w = 0; var h = 0; var secs = 0
                val pic: Bitmap
                if (video) {
                    val m = MediaMetadataRetriever()
                    m.setDataSource(f.absolutePath)
                    val vw = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt() ?: 0
                    val vh = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt() ?: 0
                    val rot = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toInt() ?: 0
                    if (rot == 90 || rot == 270) { w = vh; h = vw } else { w = vw; h = vh }
                    secs = ((m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L) / 1000.0 + 0.5).toInt()
                    m.release()
                    pic = frameAt(Uri.fromFile(f), 0)!!
                } else {
                    pic = BitmapFactory.decodeFile(f.path)
                    w = pic.width; h = pic.height
                }
                val t = ByteArrayOutputStream()
                Bitmap.createScaledBitmap(pic, 128, max(1, 128 * pic.height / pic.width), true).compress(Bitmap.CompressFormat.JPEG, 70, t)
                note("Mengirim ${"%.1f".format(f.length() / 1048576.0)} MB ke Status...")
                Wa.send(f.absolutePath, t.toByteArray(), cap, video, w, h, secs)
                runOnUiThread { hasil(true, "Status terkirim") }
            } catch (e: Throwable) {
                runOnUiThread { hasil(false, ramah(e)) }
            }
        }
    }

    private fun hasil(ok: Boolean, s: String) {
        info.text = s
        info.setTextColor(Color.WHITE)
        info.maxLines = 5
        info.textSize = 17f
        info.typeface = Typeface.DEFAULT_BOLD
        info.background = GradientDrawable().apply { setColor(if (ok) hijau else Color.parseColor("#B3261E")); cornerRadius = d(24).toFloat() }
        info.setPadding(d(16), d(12), d(16), d(12))
        Toast.makeText(this, s, Toast.LENGTH_LONG).show()
        getar(if (ok) longArrayOf(0, 70, 90, 70) else longArrayOf(0, 350))
    }

    @Suppress("DEPRECATION")
    private fun getar(pola: LongArray) {
        try {
            val v = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(pola, -1)) else v.vibrate(pola, -1)
        } catch (e: Exception) {}
    }

    // ---------- WhatsApp ----------
    override fun code(s: String) = runOnUiThread {
        val m = QRCodeWriter().encode(s, BarcodeFormat.QR_CODE, 600, 600)
        val px = IntArray(360000) { if (m[it % 600, it / 600]) Color.BLACK else Color.WHITE }
        qr?.setImageBitmap(Bitmap.createBitmap(px, 600, 600, Bitmap.Config.ARGB_8888))
    }
    override fun ready() = runOnUiThread { if (!linked) { linked = true; home() } }
    override fun note(s: String) = runOnUiThread {
        if (!::info.isInitialized) return@runOnUiThread
        info.text = s
        info.setTextColor(redup)
        info.textSize = if (inEditor) 13f else 15f
        if (inEditor) info.maxLines = 2
        info.typeface = Typeface.DEFAULT
        info.background = null
        info.setPadding(0, d(6), 0, d(6))
    }
}
