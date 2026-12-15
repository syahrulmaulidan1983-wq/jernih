package id.jernih

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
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
import android.provider.OpenableColumns
import android.text.TextUtils
import android.transition.Fade
import android.transition.Slide
import android.transition.TransitionManager
import android.transition.TransitionSet
import android.view.Gravity
import android.view.View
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
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.effect.OverlayEffect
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
    private var musicStartS = 0
    private var volMusik = 80
    private var volAsli = 100
    private var asliMute = false
    private var durFoto = 15
    private var lirik: List<Baris>? = null
    private var lirikOn = true
    private var lirikGeser = 0
    private var lirikWarna = 0
    private var lirikUkuran = 1
    private var lirikPos = 2
    private var mp: MediaPlayer? = null
    private var pendingJudul = ""
    private var pendingArtis = ""
    private var tren: Pair<String, List<LaguTren>>? = null
    private var mpUrl = ""
    private val warnaLirik = intArrayOf(Color.WHITE, Color.parseColor("#FFE066"), Color.parseColor("#8FD0FF"))
    private val ukuranLirik = floatArrayOf(0.042f, 0.056f, 0.072f)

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

    override fun onDestroy() { hentikanPutar(); super.onDestroy() }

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
        trenKartu()
    }

    private fun trenKartu() {
        val k = kartu()
        text("Lagu sedang ramai", 17f, gelap, k).apply { gravity = Gravity.START; typeface = Typeface.DEFAULT_BOLD }
        val st = text("Memuat...", 12f, redup, k)
        st.gravity = Gravity.START
        val daftar = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        k.addView(daftar, lp(-1, -2))
        fun isi(label: String, l: List<LaguTren>) {
            st.text = if (pendingJudul.isBlank()) "$label. Ketuk lagu untuk memakai judulnya mencari lirik. Audio tetap dari file milikmu."
            else "Judul dipilih: $pendingJudul. Pilih foto atau video, lalu di tab Musik pilih file lagunya dari HP."
            daftar.removeAllViews()
            l.forEachIndexed { i, g ->
                val row = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL; setPadding(d(12), d(10), d(12), d(10))
                    background = GradientDrawable().apply { setColor(Color.parseColor("#D9FFFFFF")); cornerRadius = d(18).toFloat() }
                    isClickable = true
                    setOnClickListener {
                        AlertDialog.Builder(this@MainActivity).setTitle("${g.judul} - ${g.artis}")
                            .setItems(arrayOf("Pakai judul ini untuk lirik", "Dengarkan di Apple Music")) { _, w ->
                                if (w == 0) {
                                    pendingJudul = g.judul; pendingArtis = g.artis
                                    st.text = "Judul dipilih: ${g.judul}. Pilih foto atau video, lalu di tab Musik pilih file lagunya dari HP."
                                } else if (g.url.isNotBlank()) {
                                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(g.url))) } catch (e: Exception) {}
                                }
                            }.setNegativeButton("Batal", null).show()
                    }
                }
                row.addView(TextView(this).apply { text = "${i + 1}"; textSize = 15f; setTextColor(hijau); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER }, lp(d(30), -2))
                val kol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                kol.addView(TextView(this).apply { text = g.judul; textSize = 15f; setTextColor(gelap); typeface = Typeface.DEFAULT_BOLD; setSingleLine(); ellipsize = TextUtils.TruncateAt.END })
                kol.addView(TextView(this).apply { text = g.artis; textSize = 12f; setTextColor(redup); setSingleLine(); ellipsize = TextUtils.TruncateAt.END })
                row.addView(kol, lp(0, -2, 1f))
                daftar.addView(row, lp(-1, -2).apply { topMargin = d(6) })
            }
        }
        val c = tren
        if (c != null) { isi(c.first, c.second); return }
        thread {
            try {
                var l: List<LaguTren>? = null
                var label = "Paling sering diputar di Apple Music Indonesia"
                try { l = Tren.muat("id") } catch (e: Exception) {}
                if (l == null || l.isEmpty()) { l = Tren.muat("us"); label = "Paling sering diputar di Apple Music (global)" }
                tren = Pair(label, l)
                runOnUiThread { isi(label, l) }
            } catch (e: Throwable) { runOnUiThread { st.text = "Gagal memuat daftar: ${e.message}" } }
        }
    }

    private fun resetMusik() {
        hentikanPutar()
        music = null; musicJudul = ""; musicArtis = ""; musicDurUs = 0; musicStartS = 0
        volMusik = 80; volAsli = 100; asliMute = false; durFoto = 15
        lirik = null; lirikOn = true; lirikGeser = 0
    }

    private fun kembali() { resetMusik(); home() }

    // ---------- editor satu halaman ----------
    private fun editor() {
        inEditor = true
        screen(if (isVideo) "Jernihkan video" else "Jernihkan foto", scroll = false, withInfo = false, back = true)
        out = null; cmpFile = null; gen++; tab = 0; autoAtur = atur
        val cv = ZoomCompareView(this)
        cmp = cv
        root.addView(cv, lp(-1, 0).apply { weight = 1f; topMargin = d(8) })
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
        tampilTab()
        if (!isVideo) refreshPreview()
    }

    private fun tampilTab() {
        panelBox.removeAllViews()
        for (i in sbs.indices) sbs[i] = null
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(d(16), d(4), d(16), d(14)) }
        panelBox.addView(ScrollView(this).apply { addView(col) }, FrameLayout.LayoutParams(-1, -1))
        when (tab) { 0 -> tabAlat(col); 1 -> tabHasil(col); 2 -> tabMusik(col); else -> tabLirik(col) }
    }

    private fun tabAlat(col: LinearLayout) {
        chips(listOf("Otomatis", "Foto", "Potret", "Teks", "Malam"), 0, col) { i ->
            setAtur(if (i == 0) autoAtur else preset[i - 1])
            if (!isVideo) refreshPreview()
        }
        val stop = { if (!isVideo) refreshPreview() }
        sbs[0] = slider(col, "Pertajam", atur.tajam, onVal = { atur = atur.copy(tajam = it) }, onStop = stop)
        if (!isVideo) sbs[1] = slider(col, "Detail halus", atur.detail, onVal = { atur = atur.copy(detail = it) }, onStop = stop)
        sbs[2] = slider(col, "Kurangi noise", atur.noise, onVal = { atur = atur.copy(noise = it) }, onStop = stop)
        sbs[3] = slider(col, "Kontras", atur.kontras, onVal = { atur = atur.copy(kontras = it) }, onStop = stop)
        sbs[4] = slider(col, "Warna hidup", atur.warna, onVal = { atur = atur.copy(warna = it) }, onStop = stop)
    }

    private fun tabHasil(col: LinearLayout) {
        text("Resolusi hasil", 14f, gelap, col).gravity = Gravity.START
        val ket = text("", 13f, redup, col)
        ket.gravity = Gravity.START
        fun ukuran() {
            if (isVideo) {
                val s = when (resIdx) { 0 -> 720; 1 -> 1080; else -> 2160 }
                val k = s.toFloat() / min(vW, vH)
                ket.text = "Hasil sekitar ${(vW * k).toInt() / 2 * 2} x ${(vH * k).toInt() / 2 * 2}. Asli $vW x $vH."
            } else {
                val o = orig!!
                val (w, h) = targetFoto()
                ket.text = "Hasil $w x $h piksel. Asli ${o.width} x ${o.height}."
            }
        }
        chips(if (isVideo) listOf("720p", "1080p", "4K") else listOf("Asli", "2x", "4x"), resIdx, col) { resIdx = it; ukuran() }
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
                        thread { frameAt(u, tPos)?.let { f -> runOnUiThread { cmp?.set(f, null) } } }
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

    private fun tabMusik(col: LinearLayout) {
        if (isVideo) {
            text("Suara asli video", 14f, gelap, col).gravity = Gravity.START
            chips(listOf("Nyala", "Mati"), if (asliMute) 1 else 0, col) { asliMute = it == 1 }
            slider(col, "Volume suara asli", volAsli, onVal = { volAsli = it })
        }
        if (music == null) {
            text(if (pendingJudul.isBlank()) "Belum ada musik. Pilih lagu dari HP atau dari pustaka gratis." else "Judul dipilih: $pendingJudul. Pilih file lagunya dari HP, liriknya dicari dengan judul ini.", 14f, redup, col).gravity = Gravity.START
            button("Pilih dari HP", true, col) { pick("audio/*", 2) }
            button("Pustaka musik online", false, col) { pustaka() }
            return
        }
        val t = text(if (musicArtis.isBlank()) musicJudul else "$musicJudul - $musicArtis", 15f, gelap, col)
        t.gravity = Gravity.START; t.typeface = Typeface.DEFAULT_BOLD
        chips(listOf("Putar atau henti", "Dari HP", "Pustaka", "Hapus"), -1, col) { i ->
            when (i) {
                0 -> putarLokal()
                1 -> pick("audio/*", 2)
                2 -> pustaka()
                else -> { hentikanPutar(); music = null; lirik = null; tampilTab() }
            }
        }
        slider(col, "Volume musik", volMusik, onVal = { volMusik = it })
        val detikMaks = max(1, (musicDurUs / 1_000_000L).toInt() - 1)
        slider(col, "Mulai lagu dari", min(musicStartS, detikMaks), maks = detikMaks, fmt = { "$it dtk" }, onVal = { musicStartS = it })
        if (!isVideo) slider(col, "Durasi video", durFoto - 5, maks = 55, fmt = { "${it + 5} dtk" }, onVal = { durFoto = it + 5 })
    }

    private fun tabLirik(col: LinearLayout) {
        if (music == null) {
            text("Pilih musik dulu di tab Musik. Lirik mengikuti waktu lagu.", 14f, redup, col).gravity = Gravity.START
            return
        }
        val fj = field("Judul lagu", col, musicJudul)
        val fa = field("Artis (boleh kosong)", col, musicArtis)
        val st = text(if (lirik == null) "Belum ada lirik." else "Lirik siap: ${lirik!!.size} baris.", 13f, redup, col)
        st.gravity = Gravity.START
        button("Cari lirik otomatis", true, col) {
            st.text = "Mencari lirik..."
            val j = fj.text.toString(); val a = fa.text.toString()
            thread {
                try {
                    val l = Lirik.cari(j, a)
                    runOnUiThread {
                        if (l == null) st.text = "Lirik tidak ditemukan. Coba ubah judul atau pakai file .lrc."
                        else { lirik = l; st.text = "Lirik siap: ${l.size} baris." }
                    }
                } catch (e: Throwable) { runOnUiThread { st.text = "Gagal mencari lirik: ${e.message}" } }
            }
        }
        button("Pilih file lirik (.lrc)", false, col) { pick("*/*", 3) }
        text("Tampilkan lirik", 14f, gelap, col).gravity = Gravity.START
        chips(listOf("Hidup", "Mati"), if (lirikOn) 0 else 1, col) { lirikOn = it == 0 }
        text("Warna", 14f, gelap, col).gravity = Gravity.START
        chips(listOf("Putih", "Kuning", "Biru muda"), lirikWarna, col) { lirikWarna = it }
        text("Ukuran", 14f, gelap, col).gravity = Gravity.START
        chips(listOf("Kecil", "Sedang", "Besar"), lirikUkuran, col) { lirikUkuran = it }
        text("Posisi", 14f, gelap, col).gravity = Gravity.START
        chips(listOf("Atas", "Tengah", "Bawah"), lirikPos, col) { lirikPos = it }
        slider(col, "Geser waktu lirik", 50 + lirikGeser, fmt = { "%.1f dtk".format((it - 50) / 10f) }, onVal = { lirikGeser = it - 50 })
        text("Angka plus membuat lirik muncul lebih cepat, minus lebih lambat.", 12f, redup, col).gravity = Gravity.START
    }

    // ---------- pustaka musik online ----------
    private fun pustaka() {
        val dlg = Dialog(this, android.R.style.Theme_Material_Light_NoActionBar)
        val kolom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; fitsSystemWindows = true; background = bg()
            setPadding(d(18), d(12), d(18), d(12))
        }
        dlg.setContentView(kolom)
        dlg.setOnDismissListener { hentikanPutar() }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val tb = FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
            elevation = d(3).toFloat(); isClickable = true
            setOnClickListener { dlg.dismiss() }
            addView(Panah(this@MainActivity, hijau), FrameLayout.LayoutParams(-1, -1))
        }
        bar.addView(tb, lp(d(44), d(44)).apply { rightMargin = d(12) })
        bar.addView(TextView(this).apply { text = "Pustaka musik"; textSize = 22f; setTextColor(gelap); typeface = Typeface.DEFAULT_BOLD })
        kolom.addView(bar, lp(-1, -2))
        val prefs = getSharedPreferences("pixora", Context.MODE_PRIVATE)
        val st = TextView(this).apply { textSize = 13f; setTextColor(redup); setPadding(0, d(8), 0, d(4)) }
        val daftar = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val kunci = field("Client ID Jamendo", kolom, prefs.getString("jamendo", "") ?: "")
        kolom.addView(st, lp(-1, -2))
        val cari = field("Cari lagu atau artis", kolom)
        fun muat(q: String) {
            val k = kunci.text.toString().trim()
            if (k.isEmpty()) { st.text = "Isi Client ID dulu. Daftar gratis di devportal.jamendo.com, buat aplikasi, lalu tempel Client ID di atas."; return }
            prefs.edit().putString("jamendo", k).apply()
            st.text = if (q.isBlank()) "Memuat lagu populer minggu ini..." else "Mencari..."
            thread {
                try {
                    val l = Jamendo.cari(k, q)
                    runOnUiThread {
                        st.text = if (l.isEmpty()) "Tidak ada hasil." else if (q.isBlank()) "Populer minggu ini. Lisensi Creative Commons, cek syarat pakainya." else "Hasil pencarian. Lisensi Creative Commons, cek syarat pakainya."
                        daftar.removeAllViews()
                        for (g in l) {
                            val row = LinearLayout(this).apply {
                                gravity = Gravity.CENTER_VERTICAL; setPadding(d(14), d(10), d(10), d(10))
                                background = GradientDrawable().apply { setColor(kaca); cornerRadius = d(20).toFloat() }
                            }
                            val kiri = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                            kiri.addView(TextView(this).apply {
                                text = g.judul; textSize = 15f; setTextColor(gelap); typeface = Typeface.DEFAULT_BOLD
                                setSingleLine(); ellipsize = TextUtils.TruncateAt.END
                            })
                            kiri.addView(TextView(this).apply {
                                text = "${g.artis}  ${g.durasi / 60}:${"%02d".format(g.durasi % 60)}"; textSize = 12f; setTextColor(redup)
                                setSingleLine(); ellipsize = TextUtils.TruncateAt.END
                            })
                            row.addView(kiri, lp(0, -2, 1f))
                            row.addView(kecil("Putar", false) { putarUrl(g.url) }, lp(-2, d(38)).apply { rightMargin = d(6) })
                            row.addView(kecil("Pakai", true) {
                                hentikanPutar()
                                st.text = "Mengunduh ${g.judul}..."
                                thread {
                                    try {
                                        val f = File(cacheDir, "musik.mp3")
                                        Jamendo.unduh(g.url, f)
                                        runOnUiThread { dlg.dismiss() }
                                        setMusik(Uri.fromFile(f), g.judul, g.artis)
                                    } catch (e: Throwable) { runOnUiThread { st.text = "Gagal mengunduh: ${e.message}" } }
                                }
                            }, lp(-2, d(38)))
                            daftar.addView(row, lp(-1, -2).apply { topMargin = d(8) })
                        }
                    }
                } catch (e: Throwable) { runOnUiThread { st.text = "Gagal memuat: ${e.message}" } }
            }
        }
        val br = LinearLayout(this)
        br.addView(kecil("Cari", true) { muat(cari.text.toString()) }, lp(-2, d(40)).apply { rightMargin = d(8) })
        br.addView(kecil("Populer minggu ini", false) { muat("") }, lp(-2, d(40)))
        kolom.addView(br, lp(-1, -2).apply { topMargin = d(8) })
        kolom.addView(ScrollView(this).apply { addView(daftar) }, lp(-1, 0).apply { weight = 1f; topMargin = d(8) })
        dlg.show()
        if (kunci.text.isNotBlank()) muat("") else st.text = "Isi Client ID dulu. Daftar gratis di devportal.jamendo.com, buat aplikasi, lalu tempel Client ID di atas."
    }

    private fun putarUrl(url: String) {
        if (mpUrl == url && mp != null) { hentikanPutar(); return }
        hentikanPutar()
        try {
            mpUrl = url
            mp = MediaPlayer().apply { setDataSource(url); setOnPreparedListener { it.start() }; setOnCompletionListener { hentikanPutar() }; prepareAsync() }
        } catch (e: Exception) { hentikanPutar() }
    }

    private fun putarLokal() {
        val u = music ?: return
        if (mp != null) { hentikanPutar(); return }
        try {
            mpUrl = "lokal"
            mp = MediaPlayer().apply {
                setDataSource(this@MainActivity, u)
                setOnPreparedListener { it.seekTo(musicStartS * 1000); it.setVolume(volMusik / 100f, volMusik / 100f); it.start() }
                setOnCompletionListener { hentikanPutar() }
                prepareAsync()
            }
        } catch (e: Exception) { hentikanPutar() }
    }

    private fun hentikanPutar() {
        try { mp?.release() } catch (e: Exception) {}
        mp = null; mpUrl = ""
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

    private fun setMusik(u: Uri, judul: String, artis: String) {
        var j = judul; var a = artis
        try {
            val m = MediaMetadataRetriever()
            m.setDataSource(this, u)
            musicDurUs = (m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L) * 1000
            if (j.isBlank()) j = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: ""
            if (a.isBlank()) a = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: ""
            m.release()
        } catch (e: Exception) {}
        hentikanPutar()
        music = u; musicJudul = j; musicArtis = a; musicStartS = 0; lirik = null
        runOnUiThread { if (inEditor) { tampilTab(); note("Musik dipilih: $j") } }
        try {
            val l = Lirik.cari(j, a)
            if (l != null) { lirik = l; runOnUiThread { if (inEditor) { note("Lirik ditemukan: ${l.size} baris"); if (tab == 3) tampilTab() } } }
        } catch (e: Throwable) {}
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
                runOnUiThread { if (g == gen) { cmp?.set(src, r); note("Pratinjau siap. Tekan Terapkan HD untuk hasil penuh.") } }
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
        val geser = musicStartS * 1_000_000L + lirikGeser * 100_000L
        val ov = LirikOverlay(l, geser, w, h, warnaLirik[lirikWarna], ukuranLirik[lirikUkuran], lirikPos)
        return listOf<Effect>(OverlayEffect(listOf<TextureOverlay>(ov)))
    }

    private fun musikItem(): EditedMediaItem {
        val klip = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(musicStartS * 1000L).build()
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
        val br = when (resIdx) { 0 -> 6_000_000; 1 -> 12_000_000; else -> 40_000_000 }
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
                    note(if (pratinjau) "Pratinjau siap. Buka tab Video, geser Periksa hasil, cubit untuk zoom." else "Video sudah HD $w x $h. Periksa hasilnya, lalu kirim.")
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
        if (q == 2) { thread { setMusik(u, pendingJudul.ifBlank { namaBerkas(u) }, pendingArtis); pendingJudul = ""; pendingArtis = "" }; return }
        if (q == 3) {
            thread {
                try {
                    val teks = contentResolver.openInputStream(u)!!.bufferedReader().use { it.readText() }
                    val l = Lirik.parse(teks)
                    runOnUiThread {
                        if (l.isEmpty()) note("File tidak berisi lirik bertanda waktu (.lrc)")
                        else { lirik = l; note("Lirik dimuat: ${l.size} baris"); if (tab == 3) tampilTab() }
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
                if (f0 != null) atur = Enhancer.otomatis(f0)
                runOnUiThread { editor(); if (f0 != null) cmp?.set(f0, null) }
            } else {
                val o = muatFoto(u)
                val k = min(1f, 1280f / max(o.width, o.height))
                prevSrc = if (k < 1f) Bitmap.createScaledBitmap(o, (o.width * k).toInt(), (o.height * k).toInt(), true) else o
                orig = o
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
        note("Mengirim ke Status...")
        thread {
            try {
                val video = f.extension == "mp4"
                val pic = if (video) frameAt(Uri.fromFile(f), 0)!! else BitmapFactory.decodeFile(f.path)
                val t = ByteArrayOutputStream()
                Bitmap.createScaledBitmap(pic, 72, max(1, 72 * pic.height / pic.width), true).compress(Bitmap.CompressFormat.JPEG, 60, t)
                Wa.send(f.readBytes(), t.toByteArray(), cap, video)
                runOnUiThread { hasil(true, "Status terkirim") }
            } catch (e: Throwable) {
                runOnUiThread { hasil(false, "Gagal mengirim: ${e.message}") }
            }
        }
    }

    private fun hasil(ok: Boolean, s: String) {
        info.text = s
        info.setTextColor(Color.WHITE)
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
        info.typeface = Typeface.DEFAULT
        info.background = null
        info.setPadding(0, d(6), 0, d(6))
    }
}
