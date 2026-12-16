package id.jernih

import android.animation.Animator
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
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
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.transition.Fade
import android.transition.TransitionManager
import android.transition.TransitionSet
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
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
import androidx.media3.effect.Presentation
import androidx.media3.effect.TextureOverlay
import androidx.media3.exoplayer.ExoPlayer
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
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min
import wa.Wa

class MainActivity : Activity(), wa.Events {
    private lateinit var host: FrameLayout
    private lateinit var isi: FrameLayout
    private lateinit var root: LinearLayout
    private lateinit var info: TextView
    private lateinit var panelBox: FrameLayout
    private lateinit var previewBox: FrameLayout
    private val anims = ArrayList<Animator>()
    private val latar = ArrayList<Animator>()
    private val pewaktu = Handler(Looper.getMainLooper())

    // 0 awal, 1 nomor, 2 kode, 3 beranda, 4 editor
    private var layar = 0
    private var linked = false
    private var media: Uri? = null
    private var isVideo = false
    private var out: File? = null

    private var orig: Bitmap? = null
    private var prevSrc: Bitmap? = null
    private var prevAfter: Bitmap? = null
    private var videoFrame: Bitmap? = null
    private var atur = Atur(55, 35, 25, 10, 10)
    private var autoAtur = Atur(55, 35, 25, 10, 10)
    private var resIdx = 1
    private var batasIdx = 0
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
    private var player: ExoPlayer? = null
    private var vEfek: JernihEffect? = null
    private var tickVideo: Runnable? = null

    // musik dan lirik
    private var music: Uri? = null
    private var musicJudul = ""
    private var musicArtis = ""
    private var musicBerkas = ""
    private var musicDurUs = 0L
    private var musicStartMs = 0L
    private var volMusik = 80
    private var volAsli = 100
    private var asliMute = false
    private var durFoto = 15
    private var puncak: FloatArray? = null
    private var gel: GelombangView? = null
    private var mp: MediaPlayer? = null
    private var lirik: List<Baris>? = null
    private var lirikSumber = ""
    private var lirikPerkiraan = false
    private var lirikStatus = 0 // 0 belum, 1 mencari, 2 ditemukan, 3 tidak ditemukan
    private var lirikCatatan = ""
    private var langkahTv: TextView? = null
    private var lirikOn = true
    private var lirikGeser = 0
    private var gl = GayaLirik()
    private var lirikView: LirikPreviewView? = null
    private var cariGen = 0
    private var rowsLirik: List<LinearLayout> = emptyList()
    private var barisSorot = -2
    private var perbaruiLabel: (() -> Unit)? = null

    private val hijau = Color.parseColor("#0A47D6")
    private val hijau2 = Color.parseColor("#1A6DF0")
    private val gelap = Color.parseColor("#0A2A5E")
    private val redup = Color.parseColor("#4A6490")
    private val kaca = Color.parseColor("#B8FFFFFF")
    private val merah = Color.parseColor("#B3261E")
    private val preset = listOf(Atur(55, 35, 25, 10, 10), Atur(35, 20, 45, 5, 8), Atur(80, 55, 15, 25, 0), Atur(40, 35, 65, 20, 15))

    private fun d(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun lp(w: Int, h: Int, wt: Float = 0f) = LinearLayout.LayoutParams(w, h, wt)
    private fun bg() = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#B5D4FF"), Color.parseColor("#DCEBFF"), Color.parseColor("#F4F9FF"), Color.WHITE))
    private fun bulat(c: Int, r: Int, garis: Int = 0) = GradientDrawable().apply { setColor(c); cornerRadius = d(r).toFloat(); if (garis != 0) setStroke(d(1), garis) }
    private fun gradTombol(r: Int) = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(hijau2, hijau)).apply { cornerRadius = d(r).toFloat() }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        host = FrameLayout(this).apply { background = bg() }
        setContentView(host)
        blobs()
        isi = FrameLayout(this).apply { fitsSystemWindows = true }
        host.addView(isi, FrameLayout.LayoutParams(-1, -1))
        splash()
        pewaktu.postDelayed({ if (!linked && layar == 0) connectScreen() }, 7000)
        thread { safe { Wa.start(filesDir.absolutePath, this) } }
    }

    override fun onDestroy() {
        hentikanPutar(); player?.release(); player = null
        anims.forEach { it.cancel() }; latar.forEach { it.cancel() }
        super.onDestroy()
    }

    override fun onStop() { player?.pause(); hentikanPutar(); super.onStop() }

    override fun onBackPressed() {
        when (layar) {
            4 -> kembali()
            2 -> connectScreen()
            else -> super.onBackPressed()
        }
    }

    private fun safe(f: () -> Unit) = try { f() } catch (e: Throwable) { note(e.message ?: "Gagal") }

    // ---------- animasi dan komponen ----------
    private fun loop(v: View, prop: android.util.Property<View, Float>, a: Float, b: Float, dur: Long, delay: Long = 0, simpan: ArrayList<Animator> = anims) {
        val o = ObjectAnimator.ofFloat(v, prop, a, b)
        o.duration = dur; o.startDelay = delay
        o.repeatCount = ValueAnimator.INFINITE; o.repeatMode = ValueAnimator.REVERSE
        o.interpolator = android.view.animation.AccelerateDecelerateInterpolator()
        o.start(); simpan.add(o)
    }

    private fun blobs() {
        val lapis = FrameLayout(this)
        fun satu(warna: String, ukuran: Int, x: Int, y: Int, dx: Int, dy: Int, dur: Long) {
            val v = View(this)
            v.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = d(ukuran) / 2f
                setColors(intArrayOf(Color.parseColor(warna), Color.TRANSPARENT))
            }
            val p = FrameLayout.LayoutParams(d(ukuran), d(ukuran)); p.leftMargin = d(x); p.topMargin = d(y)
            lapis.addView(v, p)
            loop(v, View.TRANSLATION_X, 0f, d(dx).toFloat(), dur, 0, latar)
            loop(v, View.TRANSLATION_Y, 0f, d(dy).toFloat(), dur + 2000, 0, latar)
        }
        satu("#995AA9FF", 340, -110, -90, 40, 30, 9000)
        satu("#8C8FD8FF", 300, 140, 250, -34, 40, 11000)
        satu("#807C9BFF", 320, -20, 520, 30, -30, 13000)
        host.addView(lapis, FrameLayout.LayoutParams(-1, -1))
    }

    private fun masuk(vs: List<View>) {
        vs.forEachIndexed { i, v ->
            v.alpha = 0f; v.translationY = d(18).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(i * 90L).setDuration(520).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun logo(ukuran: Int): FrameLayout {
        val f = FrameLayout(this)
        f.clipChildren = false
        val ring = View(this)
        ring.background = GradientDrawable().apply { setColor(Color.TRANSPARENT); cornerRadius = d(ukuran / 3).toFloat(); setStroke(d(2), Color.parseColor("#8C1A6DF0")) }
        f.addView(ring, FrameLayout.LayoutParams(d(ukuran), d(ukuran)))
        f.addView(ImageView(this).apply { setImageResource(R.drawable.logo); scaleType = ImageView.ScaleType.FIT_CENTER }, FrameLayout.LayoutParams(d(ukuran), d(ukuran)))
        for (a in listOf(ObjectAnimator.ofFloat(ring, View.SCALE_X, 0.9f, 1.5f), ObjectAnimator.ofFloat(ring, View.SCALE_Y, 0.9f, 1.5f), ObjectAnimator.ofFloat(ring, View.ALPHA, 0.9f, 0f))) {
            a.duration = 2400; a.repeatCount = ValueAnimator.INFINITE; a.interpolator = DecelerateInterpolator(); a.start(); anims.add(a)
        }
        loop(f, View.TRANSLATION_Y, -d(3).toFloat(), d(3).toFloat(), 1600)
        return f
    }

    // ---------- kerangka layar ----------
    private fun screen(title: String?, scroll: Boolean = true, withInfo: Boolean = true, back: Boolean = false, aksiKembali: () -> Unit = { kembali() }) {
        TransitionManager.beginDelayedTransition(isi, TransitionSet().addTransition(Fade()).setDuration(220))
        anims.forEach { it.cancel() }; anims.clear()
        isi.removeAllViews()
        cmp = null; cmpBar = null; gel = null; lirikView = null; langkahTv = null
        for (i in sbs.indices) sbs[i] = null
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            setPadding(d(18), d(12), d(18), d(12))
        }
        if (scroll) isi.addView(ScrollView(this).apply { isFillViewport = true; clipChildren = false; addView(root) }, FrameLayout.LayoutParams(-1, -1))
        else isi.addView(root, FrameLayout.LayoutParams(-1, -1))
        if (title != null) {
            val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            if (back) {
                val tb = FrameLayout(this).apply {
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
                    elevation = d(3).toFloat(); isClickable = true
                    setOnClickListener { aksiKembali() }
                    addView(Panah(this@MainActivity, hijau), FrameLayout.LayoutParams(-1, -1))
                    tekan()
                }
                bar.addView(tb, lp(d(44), d(44)).apply { rightMargin = d(12) })
            }
            bar.addView(TextView(this).apply { text = title; textSize = 22f; setTextColor(gelap); typeface = Typeface.DEFAULT_BOLD })
            root.addView(bar, lp(-1, -2))
        }
        if (withInfo) info = text("", 14f, redup)
    }

    private fun text(s: String, size: Float, color: Int = gelap, parent: LinearLayout = root) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color); gravity = Gravity.CENTER
        setPadding(0, d(6), 0, d(6)); parent.addView(this, lp(-1, -2))
    }

    private fun kartu(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = bulat(kaca, 26, Color.WHITE)
        elevation = d(4).toFloat()
        setPadding(d(18), d(14), d(18), d(18))
        root.addView(this, lp(-1, -2).apply { topMargin = d(12) })
    }

    private fun button(s: String, utama: Boolean = true, parent: LinearLayout = root, bobot: Float = 0f, f: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; textSize = 15f; stateListAnimator = null; maxLines = 1
        setTextColor(if (utama) Color.WHITE else hijau)
        background = if (utama) gradTombol(28) else bulat(Color.parseColor("#E6FFFFFF"), 28, Color.WHITE)
        elevation = d(3).toFloat()
        setOnClickListener { f() }
        tekan()
        val l = if (bobot > 0f) lp(0, d(52), bobot).apply { marginStart = d(4); marginEnd = d(4) } else lp(-1, d(56))
        l.topMargin = d(10)
        parent.addView(this, l)
    }

    private fun field(h: String, parent: LinearLayout = root, awal: String = "") = EditText(this).apply {
        hint = h; setText(awal); setTextColor(gelap); setHintTextColor(redup); textSize = 15f; setSingleLine()
        setPadding(d(16), 0, d(16), 0)
        background = bulat(Color.WHITE, 20, Color.parseColor("#C5D7F2"))
        parent.addView(this, lp(-1, d(48)).apply { topMargin = d(8) })
    }

    private fun chips(nama: List<String>, pilih: Int, parent: LinearLayout = root, f: (Int) -> Unit): LinearLayout {
        val row = LinearLayout(this)
        val semua = mutableListOf<Button>()
        fun warnai(sel: Int) {
            semua.forEachIndexed { i, bt ->
                val on = i == sel
                bt.setTextColor(if (on) Color.WHITE else gelap)
                bt.background = if (on) gradTombol(22) else bulat(Color.parseColor("#D9FFFFFF"), 22, Color.parseColor("#C5D7F2"))
            }
        }
        nama.forEachIndexed { i, n ->
            val bt = Button(this).apply {
                text = n; isAllCaps = false; textSize = 14f; stateListAnimator = null; minWidth = 0; minimumWidth = 0
                setPadding(d(16), 0, d(16), 0)
                setOnClickListener { warnai(i); pop(); f(i) }
                tekan()
            }
            semua.add(bt)
            row.addView(bt, lp(-2, d(42)).apply { rightMargin = d(8) })
        }
        warnai(pilih)
        parent.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }, lp(-1, -2).apply { topMargin = d(8) })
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

    private fun tabBar(nama: List<String>, pilih: Int, f: (Int) -> Unit): FrameLayout {
        val bar = FrameLayout(this).apply { background = bulat(Color.parseColor("#C8FFFFFF"), 26, Color.WHITE); setPadding(d(4), d(4), d(4), d(4)) }
        val ind = View(this).apply { background = bulat(Color.WHITE, 22); elevation = d(3).toFloat() }
        bar.addView(ind, FrameLayout.LayoutParams(1, d(44)))
        val row = LinearLayout(this)
        val btns = nama.map { n ->
            Button(this).apply { text = n; isAllCaps = false; textSize = 14f; stateListAnimator = null; background = null; setTextColor(gelap); typeface = Typeface.DEFAULT_BOLD }
        }
        var lebar = 0
        var aktif = pilih
        fun geser(i: Int, animasi: Boolean) {
            aktif = i
            val tx = (i * lebar).toFloat()
            if (animasi) ind.animate().translationX(tx).setDuration(240).setInterpolator(DecelerateInterpolator()).start() else ind.translationX = tx
            btns.forEachIndexed { j, b -> b.setTextColor(if (j == i) hijau else gelap) }
        }
        btns.forEachIndexed { i, b ->
            row.addView(b, lp(0, d(44), 1f))
            b.setOnClickListener { geser(i, true); f(i) }
            b.tekan()
        }
        bar.addView(row, FrameLayout.LayoutParams(-1, d(44)))
        bar.addOnLayoutChangeListener { _, l, _, r, _, _, _, _, _ ->
            val w = (r - l - d(8)) / nama.size
            if (w > 0 && w != lebar) {
                lebar = w
                ind.layoutParams = (ind.layoutParams as FrameLayout.LayoutParams).apply { width = w }
                geser(aktif, false)
            }
        }
        return bar
    }

    private fun setAtur(a: Atur) {
        atur = a
        val v = intArrayOf(a.tajam, a.detail, a.noise, a.kontras, a.warna)
        for (i in 0..4) sbs[i]?.progress = v[i]
        atur = a
        if (isVideo) sinkronEfek()
    }

    // ---------- awal dan tautkan nomor ----------
    private fun splash() {
        layar = 0
        screen(null, scroll = false, withInfo = false)
        root.gravity = Gravity.CENTER
        root.addView(logo(96), lp(d(96), d(96)))
        text("Pixora", 30f).typeface = Typeface.DEFAULT_BOLD
        info = text("Menyambungkan WhatsApp...", 14f, redup)
    }

    private fun langkah(n: Int): LinearLayout {
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER }
        listOf("Nomor", "Kode", "Selesai").forEachIndexed { i, t ->
            val on = i + 1 <= n
            val item = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            item.addView(View(this).apply { background = bulat(if (on) hijau2 else Color.parseColor("#C5D7F2"), 4) }, lp(d(if (i + 1 == n) 22 else 8), d(8)))
            item.addView(TextView(this).apply { text = t; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setTextColor(if (on) hijau else redup); setPadding(d(6), 0, 0, 0) })
            row.addView(item, lp(-2, -2).apply { leftMargin = d(8); rightMargin = d(8) })
        }
        return row
    }

    private fun normalisasi(s: String): String {
        val x = s.filter { it.isDigit() }
        return when {
            x.startsWith("62") -> x
            x.startsWith("0") -> "62" + x.drop(1)
            x.startsWith("8") -> "62$x"
            else -> x
        }
    }

    private fun goyang(v: View) { ObjectAnimator.ofFloat(v, View.TRANSLATION_X, 0f, -d(10).toFloat(), d(10).toFloat(), -d(8).toFloat(), d(8).toFloat(), 0f).setDuration(350).start() }

    private fun connectScreen() {
        layar = 1
        screen(null, scroll = true, withInfo = false)
        root.addView(View(this), lp(1, d(24)))
        val lg = logo(76)
        root.addView(lg, lp(d(76), d(76)))
        val judul = text("Tautkan WhatsApp", 30f).apply { typeface = Typeface.DEFAULT_BOLD; setPadding(0, d(16), 0, d(4)) }
        val sub = text("Cukup nomor WhatsApp-mu. Tidak perlu memindai QR dari HP lain.", 14f, redup)
        val k = kartu()
        text("Nomor WhatsApp", 13f, redup, k).apply { gravity = Gravity.START; typeface = Typeface.DEFAULT_BOLD }
        val baris = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        baris.addView(TextView(this).apply { text = "+62"; textSize = 16f; typeface = Typeface.DEFAULT_BOLD; setTextColor(gelap); gravity = Gravity.CENTER; background = bulat(Color.WHITE, 20, Color.parseColor("#C5D7F2")) }, lp(d(64), d(54)))
        val et = EditText(this).apply {
            hint = "812 3456 7890"; textSize = 17f; setTextColor(gelap); setHintTextColor(redup); setSingleLine()
            inputType = InputType.TYPE_CLASS_PHONE
            setPadding(d(16), 0, d(16), 0)
            background = bulat(Color.WHITE, 20, Color.parseColor("#C5D7F2"))
        }
        baris.addView(et, lp(0, d(54), 1f).apply { leftMargin = d(10) })
        k.addView(baris, lp(-1, -2).apply { topMargin = d(10) })
        text("Boleh mengetik 0812... juga. Pixora mengubahnya otomatis.", 12f, redup, k).gravity = Gravity.START
        info = text("", 13f, merah)
        root.addView(View(this), lp(1, 0, 1f))
        root.addView(langkah(1), lp(-2, -2).apply { topMargin = d(8) })
        lateinit var tb: Button
        tb = button("Minta kode tautan") {
            val n = normalisasi(et.text.toString())
            if (n.length < 10) { goyang(et); note("Nomor terlalu pendek. Periksa lagi nomormu."); return@button }
            tb.isEnabled = false; tb.text = "Meminta kode..."
            info.setTextColor(redup); info.text = ""
            thread {
                try {
                    val c = Wa.pair(n)
                    runOnUiThread { kodeScreen(n, c) }
                } catch (e: Throwable) {
                    runOnUiThread { tb.isEnabled = true; tb.text = "Minta kode tautan"; info.setTextColor(merah); info.text = ramahTaut(e) }
                }
            }
        }
        text("Data tautan hanya disimpan di HP-mu.", 12f, redup)
        masuk(listOf(lg, judul, sub, k))
    }

    private fun ramahTaut(e: Throwable): String {
        val m = (e.message ?: e.toString())
        val l = m.lowercase()
        val isi = when {
            "resolve" in l || "network" in l || "connection" in l || "timeout" in l -> "Tidak ada koneksi internet yang stabil. Coba lagi."
            "phone" in l || "number" in l || "invalid" in l -> "Nomor tidak dikenali WhatsApp. Periksa lagi nomormu."
            else -> "Gagal meminta kode. Coba lagi sebentar lagi."
        }
        return "$isi\nKode: ${m.take(100)}"
    }

    private fun kodeScreen(nomor: String, kode: String) {
        layar = 2
        screen("Masukkan kode", scroll = true, withInfo = false, back = true, aksiKembali = { connectScreen() })
        val kk = kartu()
        text("Kode tautan untuk +$nomor", 13f, redup, kk).typeface = Typeface.DEFAULT_BOLD
        val baris = LinearLayout(this).apply { gravity = Gravity.CENTER; clipChildren = false }
        val huruf = kode.replace("-", "").uppercase()
        huruf.forEachIndexed { i, ch ->
            if (i == 4) baris.addView(View(this).apply { background = bulat(Color.parseColor("#9DB6DE"), 2) }, lp(d(10), d(3)).apply { leftMargin = d(2); rightMargin = d(2) })
            val kotak = TextView(this).apply {
                text = ch.toString(); textSize = 24f; typeface = Typeface.DEFAULT_BOLD; setTextColor(hijau); gravity = Gravity.CENTER
                background = bulat(Color.WHITE, 14, Color.parseColor("#C5D7F2")); elevation = d(2).toFloat()
            }
            baris.addView(kotak, lp(d(36), d(50)).apply { leftMargin = d(3); rightMargin = d(3) })
            loop(kotak, View.TRANSLATION_Y, 0f, -d(3).toFloat(), 1300, i * 110L)
        }
        kk.addView(baris, lp(-1, -2).apply { topMargin = d(14); bottomMargin = d(12) })
        val jalur = FrameLayout(this).apply { background = bulat(Color.parseColor("#D3E2F8"), 3) }
        val isiJalur = View(this).apply { background = gradTombol(3); pivotX = 0f }
        jalur.addView(isiJalur, FrameLayout.LayoutParams(-1, -1))
        kk.addView(jalur, lp(-1, d(6)))
        val cd = ValueAnimator.ofFloat(1f, 0f).apply { duration = 120_000; interpolator = android.view.animation.LinearInterpolator(); addUpdateListener { isiJalur.scaleX = it.animatedValue as Float } }
        cd.start(); anims.add(cd)
        val br = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        br.addView(TextView(this).apply { text = "Berlaku sebentar. Minta kode baru bila ditolak."; textSize = 12f; setTextColor(redup) }, lp(0, -2, 1f))
        br.addView(Button(this).apply {
            text = "Salin kode"; isAllCaps = false; textSize = 13f; stateListAnimator = null; minWidth = 0; minimumWidth = 0
            setTextColor(hijau); background = bulat(Color.WHITE, 17, Color.parseColor("#C5D7F2")); setPadding(d(14), 0, d(14), 0)
            setOnClickListener {
                (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("kode", huruf))
                Toast.makeText(this@MainActivity, "Kode disalin", Toast.LENGTH_SHORT).show(); getar(longArrayOf(0, 30))
            }
            tekan()
        }, lp(-2, d(34)))
        kk.addView(br, lp(-1, -2).apply { topMargin = d(8) })
        val lk = kartu()
        text("Di HP-mu", 13f, redup, lk).apply { gravity = Gravity.START; typeface = Typeface.DEFAULT_BOLD }
        listOf("Buka WhatsApp, lalu ketuk menu Perangkat tertaut.", "Ketuk Tautkan perangkat, lalu pilih Tautkan dengan nomor telepon.", "Masukkan kode di atas. Kode berlaku sebentar saja.").forEachIndexed { i, t ->
            val r = LinearLayout(this)
            r.addView(TextView(this).apply { text = "${i + 1}"; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE); gravity = Gravity.CENTER; background = gradTombol(14) }, lp(d(28), d(28)))
            r.addView(TextView(this).apply { text = t; textSize = 14f; setTextColor(gelap); setPadding(d(12), d(2), 0, 0) }, lp(0, -2, 1f))
            lk.addView(r, lp(-1, -2).apply { topMargin = d(12) })
        }
        info = text("", 14f, gelap).apply { setPadding(0, d(16), 0, d(6)) }
        val titik = ValueAnimator.ofInt(0, 4).apply {
            duration = 1400; repeatCount = ValueAnimator.INFINITE
            addUpdateListener { info.text = "Menunggu kamu memasukkan kode" + ".".repeat(it.animatedValue as Int) }
        }
        titik.start(); anims.add(titik)
        root.addView(View(this), lp(1, 0, 1f))
        root.addView(langkah(2), lp(-2, -2).apply { topMargin = d(8) })
        lateinit var ulang: Button
        ulang = button("Minta kode baru", false) {
            ulang.isEnabled = false; ulang.text = "Meminta kode..."
            thread {
                try { val c = Wa.pair(nomor); runOnUiThread { kodeScreen(nomor, c) } }
                catch (e: Throwable) { runOnUiThread { ulang.isEnabled = true; ulang.text = "Minta kode baru"; titik.cancel(); info.setTextColor(merah); info.text = ramahTaut(e) } }
            }
        }
        masuk(listOf(kk, lk))
    }

    // ---------- beranda ----------
    private fun home() {
        layar = 3
        screen(null, scroll = true, withInfo = false)
        val atas = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; clipChildren = false }
        atas.addView(logo(42), lp(d(42), d(42)))
        atas.addView(TextView(this).apply { text = "Pixora"; textSize = 24f; typeface = Typeface.DEFAULT_BOLD; setTextColor(gelap); setPadding(d(10), 0, 0, 0) }, lp(0, -2, 1f))
        val pil = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; background = bulat(kaca, 20, Color.WHITE); setPadding(d(12), d(7), d(12), d(7)) }
        val titik = View(this).apply { background = bulat(hijau2, 4) }
        pil.addView(titik, lp(d(8), d(8)))
        pil.addView(TextView(this).apply { text = "WhatsApp terhubung"; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setTextColor(gelap); setPadding(d(8), 0, 0, 0) })
        for (a in listOf(ObjectAnimator.ofFloat(titik, View.SCALE_X, 1f, 1.7f), ObjectAnimator.ofFloat(titik, View.SCALE_Y, 1f, 1.7f), ObjectAnimator.ofFloat(titik, View.ALPHA, 1f, 0.3f))) {
            a.duration = 900; a.repeatCount = ValueAnimator.INFINITE; a.repeatMode = ValueAnimator.REVERSE; a.start(); anims.add(a)
        }
        atas.addView(pil)
        root.addView(atas, lp(-1, -2))
        val teks = SpannableString("Foto dan video,\njernih dan tajam.")
        val aw = teks.indexOf("jernih")
        teks.setSpan(ForegroundColorSpan(hijau), aw, aw + 6, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val judul = TextView(this).apply { text = teks; textSize = 34f; typeface = Typeface.DEFAULT_BOLD; setTextColor(gelap); setPadding(0, d(22), 0, d(6)) }
        root.addView(judul, lp(-1, -2))
        val sub = TextView(this).apply { text = "Pertajam, beri lagu dan lirik, lalu kirim ke Status dari satu tempat."; textSize = 14f; setTextColor(redup); setPadding(0, 0, 0, d(10)) }
        root.addView(sub, lp(-1, -2))
        val demo = FrameLayout(this).apply { background = bulat(kaca, 26, Color.WHITE); elevation = d(4).toFloat(); setPadding(d(8), d(8), d(8), d(8)) }
        demo.addView(DemoView(this), FrameLayout.LayoutParams(-1, d(210)))
        root.addView(demo, lp(-1, -2).apply { topMargin = d(8) })
        val fl = LinearLayout(this).apply { clipChildren = false }
        listOf("Penajam", "Musik", "Lirik").forEachIndexed { i, t ->
            val c = TextView(this).apply { text = t; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; setTextColor(gelap); background = bulat(kaca, 21, Color.WHITE); setPadding(d(16), d(11), d(16), d(11)) }
            fl.addView(c, lp(-2, -2).apply { rightMargin = d(8) })
            loop(c, View.TRANSLATION_Y, -d(4).toFloat(), d(4).toFloat(), 1800, i * 600L)
        }
        root.addView(fl, lp(-1, -2).apply { topMargin = d(14) })
        root.addView(View(this), lp(1, 0, 1f))
        val b1 = button("Pilih foto") { pick("image/*", 1) }
        val b2 = button("Pilih video", false) { pick("video/*", 1) }
        val ket = text("Diproses di HP-mu. Baru diunggah saat kamu menekan Kirim.", 12f, redup)
        masuk(listOf(atas, judul, sub, demo, fl, b1, b2, ket))
    }

    private fun resetMusik() {
        hentikanPutar()
        cariGen++
        music = null; musicJudul = ""; musicArtis = ""; musicBerkas = ""; musicDurUs = 0; musicStartMs = 0; puncak = null
        volMusik = 80; volAsli = 100; asliMute = false; durFoto = 15
        lirik = null; lirikOn = true; lirikGeser = 0; gl = GayaLirik(); lirikSumber = ""; lirikPerkiraan = false; lirikStatus = 0; lirikCatatan = ""
    }

    private fun kembali() { player?.release(); player = null; vEfek = null; resetMusik(); home() }

    // ---------- editor ----------
    private fun editor() {
        layar = 4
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
        root.addView(tabBar(listOf("Alat", if (isVideo) "Video" else "Hasil", "Musik", "Lirik"), 0) { tab = it; tampilTab() }, lp(-1, d(52)))
        panelBox = FrameLayout(this).apply { background = bulat(kaca, 24, Color.WHITE) }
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
        if (music != null && dasar != null && (tab == 3 || (tab == 2 && !isVideo))) {
            p?.pause()
            val lv = LirikPreviewView(this)
            lv.dasar = dasar
            lv.baris = if (lirikOn) lirik else listOf(Baris(0, ""))
            lv.gaya = gl; lv.geserUs = lirikGeser * 100_000L
            lv.waktuUs = musicStartMs * 1000L + 1_000_000L
            lv.memutar = mp != null
            lv.progres = 0f
            lv.onTap = { putarPratinjau(); lv.memutar = mp != null; lv.invalidate() }
            lirikView = lv
            previewBox.addView(lv, FrameLayout.LayoutParams(-1, -1))
            note("Ketuk untuk memutar lagu. Geser lirik untuk memindahkan, cubit untuk mengubah ukuran.")
        } else if (isVideo && p != null && (tab == 0 || tab == 2)) {
            previewBox.addView(buatPemutar(p), FrameLayout.LayoutParams(-1, -1))
            note("Ketuk untuk memutar. Geser garis untuk membandingkan sebelum dan sesudah.")
        } else {
            p?.pause()
            cmp?.let { previewBox.addView(it, FrameLayout.LayoutParams(-1, -1)) }
        }
    }

    private fun tampilTab() {
        if (layar != 4 || !::previewBox.isInitialized) return
        panelBox.removeAllViews()
        for (i in sbs.indices) sbs[i] = null
        gel = null; langkahTv = null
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
            background = bulat(Color.parseColor("#0B1220"), 28)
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

    // ---------- musik dan lirik ----------
    private fun wkt(ms: Long): String { val s = max(0L, ms) / 1000; return "${s / 60}:${"%02d".format(s % 60)}" }
    private fun klipMs(): Long = if (isVideo) min(60_000L, max(1000L, durUs / 1000)) else durFoto * 1000L
    private fun durMs(): Long = max(1000L, musicDurUs / 1000)

    private fun lencana(): TextView = TextView(this).apply {
        textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setPadding(d(11), d(5), d(11), d(5))
        when (lirikStatus) {
            1 -> { text = "Mencari lirik..."; setTextColor(hijau); background = bulat(Color.parseColor("#E3EEFF"), 14) }
            2 -> {
                text = if (lirikPerkiraan) "Lirik perkiraan" else "Lirik ditemukan"
                setTextColor(if (lirikPerkiraan) Color.parseColor("#8A5A00") else hijau)
                background = bulat(Color.parseColor(if (lirikPerkiraan) "#FFF1D6" else "#E3EEFF"), 14)
            }
            3 -> { text = "Lirik tidak ditemukan"; setTextColor(merah); background = bulat(Color.parseColor("#FFE9E6"), 14) }
            4 -> { text = "Tanpa lirik"; setTextColor(redup); background = bulat(Color.parseColor("#E8EEF8"), 14) }
            else -> { text = "Belum dicari"; setTextColor(redup); background = bulat(Color.parseColor("#E8EEF8"), 14) }
        }
    }

    private fun tabMusik(col: LinearLayout) {
        rowsLirik = emptyList(); barisSorot = -2
        if (isVideo) {
            text("Suara asli video", 14f, gelap, col).gravity = Gravity.START
            chips(listOf("Nyala", "Mati"), if (asliMute) 1 else 0, col) { asliMute = it == 1 }
            slider(col, "Volume suara asli", volAsli, onVal = { volAsli = it })
        }
        if (music == null) {
            button("Pilih file lagu", true, col) { pick("audio/*", 2) }
            button("Ambil audio dari video", false, col) { pick("video/*", 5) }
            text("Lagu diambil dari perangkatmu. Pixora membaca judul dan artis lagu, lalu mencarikan liriknya otomatis.", 12f, redup, col).gravity = Gravity.START
            return
        }
        val sc = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val kiri = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        kiri.addView(TextView(this).apply { text = musicJudul; textSize = 16f; typeface = Typeface.DEFAULT_BOLD; setTextColor(gelap); setSingleLine(); ellipsize = TextUtils.TruncateAt.END })
        kiri.addView(TextView(this).apply { text = (if (musicArtis.isBlank()) "" else "$musicArtis. ") + "Durasi ${wkt(durMs())}"; textSize = 12f; setTextColor(redup); setSingleLine(); ellipsize = TextUtils.TruncateAt.END })
        sc.addView(kiri, lp(0, -2, 1f))
        sc.addView(lencana())
        col.addView(sc, lp(-1, -2).apply { topMargin = d(8) })
        when (lirikStatus) {
            1 -> langkahTv = text(lirikCatatan, 12f, redup, col).apply { gravity = Gravity.START }
            3 -> galatLirik(col)
            2 -> if (lirikPerkiraan) text("Lirik ini tidak punya waktu, jadi dibagi rata di sepanjang lagu. Hasilnya perkiraan dan kurang tepat. Pilih file .lrc di tab Lirik untuk hasil yang tepat.", 12f, Color.parseColor("#8A5A00"), col).gravity = Gravity.START
        }
        val g = GelombangView(this)
        gel = g
        g.puncak = puncak; g.durMs = durMs(); g.klipMs = klipMs(); g.mulaiMs = musicStartMs
        col.addView(g, lp(-1, d(84)).apply { topMargin = d(10) })
        val lab = text("", 13f, gelap, col)
        val label = { lab.text = "Mulai ${wkt(musicStartMs)}    Selesai ${wkt(min(musicStartMs + klipMs(), durMs()))}    Durasi video ${wkt(klipMs())}" }
        perbaruiLabel = label
        label()
        g.onMulai = { ms ->
            musicStartMs = ms; label()
            try { mp?.seekTo(ms.toInt()) } catch (e: Exception) {}
            lirik?.let { warnaiBaris(LirikRender.idxAt(it, ms * 1000L + 400_000L)) }
        }
        lateinit var bp: Button
        bp = button(if (mp != null) "Henti" else "Putar dari ${wkt(musicStartMs)}", false, col) {
            putarPratinjau(); bp.text = if (mp != null) "Henti" else "Putar dari ${wkt(musicStartMs)}"
        }
        slider(col, "Volume musik", volMusik, onVal = { volMusik = it; try { mp?.setVolume(it / 100f, it / 100f) } catch (e: Exception) {} })
        if (!isVideo) slider(col, "Durasi video", durFoto - 5, maks = 55, fmt = { "${it + 5} dtk" },
            onVal = { durFoto = it + 5; g.klipMs = klipMs(); label(); g.invalidate(); lirik?.let { l -> warnaiBaris(barisSorot.coerceAtLeast(-1).let { b -> if (b < l.size) b else -1 }) } })
        if (lirikStatus == 2 && lirik != null && lirikOn) daftarLirik(col)
        button("Ganti lagu", false, col) { pick("audio/*", 2) }
        button("Hapus musik", false, col) { hentikanPutar(); resetMusik(); tampilTab() }
    }

    private fun galatLirik(col: LinearLayout) {
        val k = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bulat(Color.parseColor("#FFF1EF"), 18, Color.parseColor("#FFD2CC")); setPadding(d(14), d(12), d(14), d(14)) }
        k.addView(TextView(this).apply { text = "Lirik tidak ditemukan"; textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(merah) })
        k.addView(TextView(this).apply { text = lirikCatatan; textSize = 13f; setTextColor(gelap); setPadding(0, d(4), 0, 0) })
        val et = field("Coba judul lain", k, musicJudul)
        button("Cari ulang", true, k) { cariLirikOtomatis(et.text.toString()) }
        chips(listOf("File .lrc", "Folder lagu", "Lanjut tanpa lirik"), -1, k) { i ->
            when (i) {
                0 -> pick("*/*", 3)
                1 -> startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 4)
                else -> { cariGen++; lirikOn = false; lirik = null; lirikStatus = 4; tampilTab() }
            }
        }
        col.addView(k, lp(-1, -2).apply { topMargin = d(10) })
    }

    private fun daftarLirik(col: LinearLayout) {
        val l = lirik ?: return
        text("Lirik. Ketuk baris untuk memulai lagu dari sana.", 13f, gelap, col).apply { gravity = Gravity.START; typeface = Typeface.DEFAULT_BOLD }
        val kotak = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val rows = ArrayList<LinearLayout>()
        for (i in 0 until min(l.size, 300)) {
            val b = l[i]
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(d(12), d(6), d(12), d(6)); minimumHeight = d(44); isClickable = true
                setOnClickListener { pilihDariBaris(i) }
                tekan()
            }
            row.addView(TextView(this).apply { text = wkt(b.us / 1000); textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setTextColor(redup) }, lp(d(40), -2))
            row.addView(TextView(this).apply { text = if (b.teks.isBlank()) "..." else b.teks; textSize = 15f; setTextColor(gelap) }, lp(0, -2, 1f))
            kotak.addView(row, lp(-1, -2))
            rows.add(row)
        }
        col.addView(kotak, lp(-1, -2).apply { topMargin = d(6) })
        rowsLirik = rows
        warnaiBaris(LirikRender.idxAt(l, musicStartMs * 1000L + 400_000L))
    }

    private fun warnaiBaris(now: Int) {
        val l = lirik ?: return
        val mulai = musicStartMs
        val akhir = musicStartMs + klipMs()
        rowsLirik.forEachIndexed { i, row ->
            if (i >= l.size) return@forEachIndexed
            val ms = l[i].us / 1000
            val dalam = ms in mulai..akhir
            val waktu = row.getChildAt(0) as TextView
            val teks = row.getChildAt(1) as TextView
            if (i == now) {
                row.background = gradTombol(16)
                waktu.setTextColor(Color.parseColor("#DCEBFF")); teks.setTextColor(Color.WHITE); teks.typeface = Typeface.DEFAULT_BOLD
            } else {
                row.background = null
                waktu.setTextColor(redup)
                teks.setTextColor(if (dalam) gelap else Color.parseColor("#7C93BA")); teks.typeface = Typeface.DEFAULT
            }
        }
        barisSorot = now
    }

    private fun pilihDariBaris(i: Int) {
        val l = lirik ?: return
        val maks = max(0L, durMs() - klipMs())
        val s = (l[i].us / 1000 - 300).coerceIn(0L, maks)
        musicStartMs = s
        gel?.let { it.mulaiMs = s; it.invalidate() }
        perbaruiLabel?.invoke()
        try { mp?.seekTo(s.toInt()) } catch (e: Exception) {}
        lirikView?.let { it.waktuUs = s * 1000L + 1_000_000L; it.invalidate() }
        warnaiBaris(LirikRender.idxAt(l, s * 1000L + 400_000L))
        getar(longArrayOf(0, 15))
    }

    private fun tabLirik(col: LinearLayout) {
        if (music == null) {
            text("Pilih lagu dulu di tab Musik. Lirik dicari otomatis dari judul dan artis lagu.", 14f, redup, col).gravity = Gravity.START
            return
        }
        val sc = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        sc.addView(TextView(this).apply { text = "Sumber: " + (if (lirikSumber.isBlank()) "belum ada" else lirikSumber); textSize = 13f; setTextColor(redup) }, lp(0, -2, 1f))
        sc.addView(lencana())
        col.addView(sc, lp(-1, -2).apply { topMargin = d(6) })
        if (lirikStatus == 1) langkahTv = text(lirikCatatan, 12f, redup, col).apply { gravity = Gravity.START }
        if (lirikStatus == 3) galatLirik(col)
        chips(listOf("Cari online", "File .lrc", "Folder lagu", "Dalam lagu"), -1, col) { i ->
            when (i) {
                0 -> cariLirikOtomatis()
                1 -> pick("*/*", 3)
                2 -> startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 4)
                else -> muatTertanam()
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
        chips(listOf("Hidup", "Mati"), if (lirikOn) 0 else 1, col) { lirikOn = it == 0; pilihPreview() }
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
                lirikView?.let {
                    it.waktuUs = pos * 1000L; it.memutar = true
                    it.progres = ((pos - musicStartMs).toFloat() / max(1L, klipMs())).coerceIn(0f, 1f)
                    it.invalidate()
                }
                val l = lirik
                if (l != null && rowsLirik.isNotEmpty()) {
                    val i = LirikRender.idxAt(l, pos * 1000L + lirikGeser * 100_000L)
                    if (i != barisSorot) warnaiBaris(i)
                }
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
        lirikView?.let { it.memutar = false; it.waktuUs = musicStartMs * 1000L + 1_000_000L; it.progres = 0f; it.invalidate() }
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
        if (target.isEmpty()) return null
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

    private fun setLangkah(g: Int, s: String) {
        if (g != cariGen) return
        runOnUiThread { lirikCatatan = s; langkahTv?.text = s }
    }

    private fun muatTertanam() {
        val u = music ?: return
        note("Membaca lirik dari dalam lagu...")
        thread {
            val r = try { LirikTertanam.baca(this, u) } catch (e: Throwable) { null }
            runOnUiThread {
                if (r == null) note("Lagu ini tidak menyimpan lirik bertanda waktu.")
                else { lirik = r; lirikSumber = "dalam lagu"; lirikStatus = 2; lirikPerkiraan = false; lirikOn = true; note("Lirik dimuat: ${r.size} baris"); tampilTab() }
            }
        }
    }

    /** Urutan: internet (beberapa variasi judul), isi file lagu, folder lagu, lalu lirik tanpa waktu dibagi rata. */
    private fun cariLirikOtomatis(judulManual: String? = null) {
        val u = music ?: return
        val g = ++cariGen
        val judul = judulManual?.trim()?.takeIf { it.isNotBlank() } ?: musicJudul
        val artis = if (judulManual != null) "" else musicArtis
        val berkas = musicBerkas
        val dur = (musicDurUs / 1_000_000L).toInt()
        val durMsLagu = musicDurUs / 1000
        lirikStatus = 1; lirikCatatan = "Membaca judul dan artis lagu..."; lirik = null; lirikPerkiraan = false; lirikOn = true
        if (layar == 4 && (tab == 2 || tab == 3)) tampilTab()
        thread {
            var hasil: HasilLirik? = null
            var internetGagal = false
            try { hasil = LirikCari.cari(judul, artis, berkas, dur) { s -> setLangkah(g, s) } } catch (e: Throwable) { internetGagal = true }
            var l: List<Baris>? = hasil?.sinkron
            var sumber = if (l != null) "internet" else ""
            val polos = hasil?.polos
            if (l == null) {
                setLangkah(g, "Memeriksa isi file lagu...")
                try { l = LirikTertanam.baca(this, u); if (l != null) sumber = "dalam lagu" } catch (e: Throwable) {}
            }
            if (l == null) {
                val t = getSharedPreferences("pixora", Context.MODE_PRIVATE).getString("pohon", null)
                if (t != null) {
                    setLangkah(g, "Memeriksa folder lagu...")
                    try {
                        val f = cariLrc(Uri.parse(t), berkas) ?: cariLrc(Uri.parse(t), judul)
                        if (f != null) { val p = Lirik.parse(bacaTeks(f)); if (p.isNotEmpty()) { l = p; sumber = "folder lagu" } }
                    } catch (e: Throwable) {}
                }
            }
            var perkiraan = false
            if (l == null && polos != null && polos.isNotEmpty()) {
                val b = Lirik.bagiRata(polos, durMsLagu)
                if (b.isNotEmpty()) { l = b; sumber = "internet, tanpa waktu"; perkiraan = true }
            }
            val akhir = l; val sm = sumber; val pk = perkiraan; val gagalNet = internetGagal
            runOnUiThread {
                if (g != cariGen || music != u) return@runOnUiThread
                if (akhir != null && akhir.isNotEmpty()) {
                    lirik = akhir; lirikSumber = sm; lirikPerkiraan = pk; lirikStatus = 2
                    note(if (pk) "Lirik tanpa waktu ditemukan. Dibagi rata sebagai perkiraan." else "Lirik ditemukan: ${akhir.size} baris ($sm)")
                } else {
                    lirik = null; lirikStatus = 3
                    lirikCatatan = if (gagalNet) "Tidak bisa mencari di internet karena koneksi bermasalah, dan lirik juga tidak ada di file lagu atau folder lagu. Periksa koneksi lalu cari ulang."
                    else "Sudah dicoba: judul, judul dan artis, nama file, isi file lagu, dan folder lagu. Coba judul lain, atau pilih file .lrc."
                    note("Lirik tidak ditemukan")
                }
                if (layar == 4) tampilTab()
            }
        }
    }

    private fun setMusik(u: Uri, judul: String, artis: String, berkas: String) {
        var j = judul; var a = artis
        var dur = 0L
        try {
            val m = MediaMetadataRetriever()
            m.setDataSource(this, u)
            dur = (m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L) * 1000
            if (j.isBlank()) j = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: ""
            if (a.isBlank()) a = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: ""
            m.release()
        } catch (e: Exception) {}
        if (j.isBlank()) j = LirikCari.bersih(berkas).ifBlank { berkas }
        val jj = j; val aa = a; val dd = dur
        runOnUiThread {
            hentikanPutar()
            music = u; musicJudul = jj; musicArtis = aa; musicBerkas = berkas; musicDurUs = dd; musicStartMs = 0; puncak = null
            lirik = null; lirikSumber = ""; lirikPerkiraan = false; lirikOn = true; lirikStatus = 0
            gl.judul = jj
            if (layar == 4) { note("Musik dipilih: $jj"); }
            cariLirikOtomatis()
            if (layar == 4) tampilTab()
        }
        thread {
            try {
                val p = Gelombang.hitung(this, u, 240)
                runOnUiThread { if (music == u) { puncak = p; gel?.let { it.puncak = p; it.invalidate() } } }
            } catch (e: Throwable) {}
        }
    }

    private fun kirimDialog() {
        if (out == null) { note(if (isVideo) "Tekan Jernihkan video dulu" else "Tekan Terapkan HD dulu"); return }
        val et = EditText(this).apply { hint = "Keterangan (boleh kosong)"; setPadding(d(20), d(12), d(20), d(12)) }
        AlertDialog.Builder(this).setTitle("Kirim ke Status").setView(et)
            .setPositiveButton("Kirim") { _, _ -> send(et.text.toString()) }
            .setNegativeButton("Batal", null).show()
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
        return n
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
                runOnUiThread {
                    if (g == gen) {
                        prevAfter = r; cmp?.set(src, r)
                        lirikView?.let { it.dasar = r; it.invalidate() }
                        note("Pratinjau siap. Tekan Terapkan HD untuk hasil penuh.")
                    }
                }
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
        player?.pause()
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
        pewaktu.post(object : Runnable {
            override fun run() {
                if (!jalan) return
                if (t.getProgress(ph) != Transformer.PROGRESS_STATE_NOT_STARTED) note("Memproses video ${ph.progress}%")
                pewaktu.postDelayed(this, 500)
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
        note("Membuat video dari foto, lagu, dan lirik...")
        Transformer.Builder(this).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(c: Composition, r: ExportResult) {
                    sibuk = false; out = f; cmpFile = f; cmpOffsetUs = 0; cmpDurUs = durFoto * 1_000_000L
                    if (tab == 1) tampilTab()
                    bandingkan(0)
                    note("Video sudah jadi (${"%.1f".format(f.length() / 1048576.0)} MB). Periksa frame di tab Hasil, lalu kirim.")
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
                    val teks = bacaTeks(u)
                    val l = Lirik.parse(teks)
                    runOnUiThread {
                        if (l.isEmpty()) note("File tidak berisi lirik bertanda waktu (.lrc)")
                        else {
                            cariGen++
                            lirik = l; lirikSumber = "file .lrc"; lirikStatus = 2; lirikPerkiraan = false; lirikOn = true
                            note("Lirik dimuat: ${l.size} baris"); tampilTab()
                        }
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
        info.background = bulat(if (ok) hijau else merah, 24)
        info.setPadding(d(16), d(12), d(16), d(12))
        info.scaleX = 0.9f; info.scaleY = 0.9f
        info.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(android.view.animation.OvershootInterpolator(3f)).start()
        Toast.makeText(this, s.lines().first(), Toast.LENGTH_LONG).show()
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
    override fun code(s: String) = runOnUiThread { if (!linked && layar == 0) connectScreen() }
    override fun ready() = runOnUiThread {
        if (!linked) {
            linked = true
            if (layar == 2) getar(longArrayOf(0, 60, 80, 60))
            home()
        }
    }
    override fun note(s: String) = runOnUiThread {
        if (!::info.isInitialized) return@runOnUiThread
        info.text = s
        info.setTextColor(redup)
        info.textSize = if (layar == 4) 13f else 14f
        info.typeface = Typeface.DEFAULT
        info.background = null
        if (layar == 4) info.maxLines = 2
        info.setPadding(0, d(6), 0, d(6))
    }
}
