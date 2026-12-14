package id.jernih

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.drawable.GradientDrawable
import android.media.MediaCodecInfo
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.transition.Fade
import android.transition.Slide
import android.transition.TransitionManager
import android.transition.TransitionSet
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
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
import androidx.media3.effect.Presentation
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

class MainActivity : Activity(), wa.Events {
    private lateinit var root: LinearLayout
    private lateinit var info: TextView
    private var media: Uri? = null
    private var music: Uri? = null
    private var isVideo = false
    private var linked = false
    private var out: File? = null

    private var orig: Bitmap? = null
    private var prevSrc: Bitmap? = null
    private var atur = Atur(55, 35, 25, 10, 10)
    private var resIdx = 1
    private var gen = 0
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

    private val hijau = Color.parseColor("#0B7F5F")
    private val hijau2 = Color.parseColor("#1DB07C")
    private val gelap = Color.parseColor("#12372A")
    private val redup = Color.parseColor("#4F6F61")
    private val kaca = Color.parseColor("#B8FFFFFF")
    private val preset = listOf(Atur(55, 35, 25, 10, 10), Atur(35, 20, 45, 5, 8), Atur(80, 55, 15, 25, 0), Atur(40, 35, 65, 20, 15))

    private fun d(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(d(20), d(48), d(20), d(32))
        }
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#BFE8D2"), Color.parseColor("#E3F5EB"), Color.WHITE))
            addView(root)
        })
        connectScreen()
        thread { safe { Wa.start(filesDir.absolutePath, this) } }
    }

    private fun safe(f: () -> Unit) = try { f() } catch (e: Throwable) { note(e.message ?: "Gagal") }

    // ---------- komponen tampilan ----------
    private fun screen(title: String) {
        TransitionManager.beginDelayedTransition(root, TransitionSet().addTransition(Fade()).addTransition(Slide(Gravity.END)).setDuration(260))
        root.removeAllViews()
        cmp = null; cmpBar = null
        for (i in sbs.indices) sbs[i] = null
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(ImageView(this).apply { setImageResource(R.drawable.ic_app) }, LinearLayout.LayoutParams(d(30), d(30)))
        bar.addView(TextView(this).apply {
            text = title; textSize = 24f; setTextColor(gelap); typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(d(10), 0, 0, 0)
        })
        root.addView(bar, LinearLayout.LayoutParams(-1, -2))
        info = text("", 15f)
    }

    private fun text(s: String, size: Float, color: Int = gelap, parent: LinearLayout = root) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color); gravity = Gravity.CENTER
        setPadding(0, d(8), 0, d(8)); parent.addView(this, LinearLayout.LayoutParams(-1, -2))
    }

    private fun kartu(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply { setColor(kaca); cornerRadius = d(28).toFloat() }
        elevation = d(4).toFloat()
        setPadding(d(18), d(14), d(18), d(18))
        root.addView(this, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(12) })
    }

    private fun button(s: String, utama: Boolean = true, parent: LinearLayout = root, f: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; textSize = 16f; stateListAnimator = null
        setTextColor(if (utama) Color.WHITE else hijau)
        background = if (utama) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(hijau2, hijau)).apply { cornerRadius = d(28).toFloat() }
        else GradientDrawable().apply { setColor(Color.parseColor("#E6FFFFFF")); cornerRadius = d(28).toFloat() }
        elevation = d(3).toFloat()
        setOnClickListener { f() }
        parent.addView(this, LinearLayout.LayoutParams(-1, d(56)).apply { topMargin = d(12) })
    }

    private fun field(h: String) = EditText(this).apply {
        hint = h; setTextColor(gelap); setHintTextColor(redup); textSize = 16f
        setPadding(d(18), 0, d(18), 0)
        background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = d(20).toFloat(); setStroke(d(1), Color.parseColor("#CFE6DA")) }
        root.addView(this, LinearLayout.LayoutParams(-1, d(54)).apply { topMargin = d(8) })
    }

    private fun chips(nama: List<String>, pilih: Int, parent: LinearLayout = root, f: (Int) -> Unit): LinearLayout {
        val row = LinearLayout(this)
        val semua = mutableListOf<Button>()
        fun warnai(sel: Int) {
            semua.forEachIndexed { i, bt ->
                val on = i == sel
                bt.setTextColor(if (on) Color.WHITE else gelap)
                bt.background = if (on) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(hijau2, hijau)).apply { cornerRadius = d(22).toFloat() }
                else GradientDrawable().apply { setColor(Color.parseColor("#D9FFFFFF")); cornerRadius = d(22).toFloat() }
            }
        }
        nama.forEachIndexed { i, n ->
            val bt = Button(this).apply {
                text = n; isAllCaps = false; textSize = 14f; stateListAnimator = null; minWidth = 0; minimumWidth = 0
                setPadding(d(16), 0, d(16), 0)
                setOnClickListener { warnai(i); f(i) }
            }
            semua.add(bt)
            row.addView(bt, LinearLayout.LayoutParams(-2, d(44)).apply { rightMargin = d(8) })
        }
        warnai(pilih)
        val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
        parent.addView(hs, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(12) })
        return row
    }

    private fun slider(p: LinearLayout, idx: Int, nama: String, awal: Int, onVal: (Int) -> Unit, onStop: () -> Unit) {
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val v = TextView(this).apply { text = "$awal"; setTextColor(redup); textSize = 14f }
        row.addView(TextView(this).apply { text = nama; setTextColor(gelap); textSize = 15f }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(v)
        p.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(14) })
        val sb = SeekBar(this).apply {
            max = 100; progress = awal
            progressTintList = ColorStateList.valueOf(hijau)
            thumbTintList = ColorStateList.valueOf(hijau)
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#D3E8DD"))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, pr: Int, user: Boolean) { v.text = "$pr"; onVal(pr) }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) { onStop() }
            })
        }
        sbs[idx] = sb
        p.addView(sb, LinearLayout.LayoutParams(-1, -2))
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
        screen("Jernih")
        text("Status WhatsApp,\njernih dan tajam.", 30f).apply { gravity = Gravity.START; typeface = android.graphics.Typeface.DEFAULT_BOLD }
        info.text = "Tautkan sekali, lalu kirim foto dan video HD langsung ke Status."
        info.setTextColor(redup)
        val k = kartu()
        text("Nomor WhatsApp", 14f, redup, k)
        val phone = field("Contoh 6281234567890")
        root.removeView(phone)
        k.addView(phone, LinearLayout.LayoutParams(-1, d(54)))
        phone.inputType = 3
        val kd = text("", 34f, hijau, kartu())
        kd.typeface = android.graphics.Typeface.DEFAULT_BOLD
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
        qr = ImageView(this).apply { adjustViewBounds = true; root.addView(this, LinearLayout.LayoutParams(d(200), d(200))) }
    }

    private fun home() {
        screen("Jernih")
        info.text = "Pilih foto atau video yang mau dijernihkan."
        info.setTextColor(redup)
        button("Pilih foto") { pick("image/*", 1) }
        button("Pilih video", false) { pick("video/*", 1) }
    }

    // ---------- editor ----------
    private fun editor() {
        screen(if (isVideo) "Jernihkan video" else "Jernihkan foto")
        out = null; cmpFile = null; gen++
        val cv = ZoomCompareView(this)
        cmp = cv
        root.addView(cv, LinearLayout.LayoutParams(-1, d(400)).apply { topMargin = d(8) })
        val zl = text("Cubit atau ketuk dua kali untuk zoom. Geser garis untuk membandingkan.", 13f, redup)
        cv.onZoom = { z -> zl.text = "Zoom ${"%.1f".format(z)}x. Geser dengan satu jari. Ketuk dua kali untuk kembali." }
        if (!isVideo) { val o = orig!!; cv.set(prevSrc ?: o, null) }

        val ct = kartu()
        text("Pratinjau", 13f, redup, ct)
        val nm = listOf("Otomatis", "Foto", "Potret", "Teks", "Malam")
        val auto = atur
        chips(nm, 0, ct) { i ->
            setAtur(if (i == 0) auto else preset[i - 1])
            if (!isVideo) refreshPreview()
        }
        val onStop = { if (!isVideo) refreshPreview() }
        slider(ct, 0, "Pertajam", atur.tajam, { atur = atur.copy(tajam = it) }, onStop)
        if (!isVideo) slider(ct, 1, "Detail halus", atur.detail, { atur = atur.copy(detail = it) }, onStop)
        slider(ct, 2, "Kurangi noise", atur.noise, { atur = atur.copy(noise = it) }, onStop)
        slider(ct, 3, "Kontras", atur.kontras, { atur = atur.copy(kontras = it) }, onStop)
        slider(ct, 4, "Warna hidup", atur.warna, { atur = atur.copy(warna = it) }, onStop)

        val rs = kartu()
        text("Resolusi hasil", 14f, gelap, rs).gravity = Gravity.START
        val ket = text("", 13f, redup, rs)
        fun ukuran() {
            if (isVideo) {
                val s = when (resIdx) { 0 -> 720; 1 -> 1080; else -> 2160 }
                val k = s.toFloat() / min(vW, vH)
                ket.text = "Hasil sekitar ${(vW * k).toInt() / 2 * 2} x ${(vH * k).toInt() / 2 * 2} piksel. Asli $vW x $vH."
            } else {
                val o = orig!!
                val (w, h) = targetFoto()
                ket.text = "Hasil $w x $h piksel. Asli ${o.width} x ${o.height}."
            }
        }
        chips(if (isVideo) listOf("720p", "1080p", "4K") else listOf("Asli", "2x", "4x"), resIdx, rs) { resIdx = it; ukuran() }
        ukuran()

        if (isVideo) {
            val pk = kartu()
            text("Posisi frame yang diperiksa", 14f, gelap, pk).gravity = Gravity.START
            val sb = SeekBar(this).apply {
                max = 100
                progressTintList = ColorStateList.valueOf(hijau); thumbTintList = ColorStateList.valueOf(hijau)
                progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#D3E8DD"))
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar, p: Int, u: Boolean) {}
                    override fun onStartTrackingTouch(s: SeekBar) {}
                    override fun onStopTrackingTouch(s: SeekBar) {
                        tPos = durUs * s.progress / 100
                        val u = media!!
                        thread { frameAt(u, tPos)?.let { f -> runOnUiThread { cmp?.set(f, null) } } }
                    }
                })
            }
            pk.addView(sb, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(8) })
            val cb = kartu()
            text("Periksa hasil (setelah pratinjau atau selesai)", 14f, gelap, cb).gravity = Gravity.START
            val sb2 = SeekBar(this).apply {
                max = 100; isEnabled = false
                progressTintList = ColorStateList.valueOf(hijau); thumbTintList = ColorStateList.valueOf(hijau)
                progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#D3E8DD"))
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar, p: Int, u: Boolean) {}
                    override fun onStartTrackingTouch(s: SeekBar) {}
                    override fun onStopTrackingTouch(s: SeekBar) { bandingkan(s.progress) }
                })
            }
            cmpBar = sb2
            cb.addView(sb2, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(8) })
        }

        button("Reset zoom", false) { cv.reset() }
        button(if (music == null) "Tambah musik" else "Ganti musik", false) { pick("audio/*", 2) }
        if (isVideo) button("Pratinjau 3 detik", false) { exportVideo(tPos, 3000, true) }
        button(if (isVideo) "Jernihkan video" else "Terapkan HD") { if (isVideo) exportVideo(0, 60000, false) else terapkanFoto() }
        val cap = field("Keterangan")
        button("Kirim ke Status") { send(cap.text.toString()) }
        button("Kembali", false) { music = null; home() }
        if (!isVideo) refreshPreview()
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
        sibuk = true
        val o = orig ?: return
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
        val u = media ?: return
        val f = cmpFile ?: return
        val t = cmpDurUs * pct / 100
        val off = cmpOffsetUs
        thread {
            val b = frameAt(u, off + t)
            val a = frameAt(Uri.fromFile(f), t)
            if (b != null && a != null) runOnUiThread { cmp?.set(b, a) }
        }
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
        val fx = listOf<Effect>(
            Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT),
            JernihEffect(a.tajam / 100f * 1.6f, a.noise / 100f, a.kontras / 100f * 0.35f, a.warna / 100f * 0.6f)
        )
        val main = EditedMediaItem.Builder(item).setEffects(Effects(listOf(), fx)).setRemoveAudio(music != null)
        val seq = mutableListOf(EditedMediaItemSequence(listOf(main.build()), false))
        music?.let { seq.add(EditedMediaItemSequence(listOf(EditedMediaItem.Builder(MediaItem.fromUri(it)).setRemoveVideo(true).build()), true)) }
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
                    note(if (pratinjau) "Pratinjau siap. Geser untuk memeriksa frame, cubit untuk zoom." else "Video sudah HD $w x $h. Periksa hasilnya, lalu kirim.")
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
        val item = MediaItem.Builder().setUri(Uri.fromFile(photo)).setImageDurationMs(15000).build()
        val fx = Effects(listOf(), listOf<Effect>(Presentation.createForWidthAndHeight(1080, 1920, Presentation.LAYOUT_SCALE_TO_FIT)))
        val main = EditedMediaItem.Builder(item).setEffects(fx).setFrameRate(30).build()
        val seq = mutableListOf(EditedMediaItemSequence(listOf(main), false))
        music?.let { seq.add(EditedMediaItemSequence(listOf(EditedMediaItem.Builder(MediaItem.fromUri(it)).setRemoveVideo(true).build()), true)) }
        val f = File(cacheDir, "hd.mp4")
        f.delete()
        note("Membuat video dari foto dan musik...")
        Transformer.Builder(this).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(c: Composition, r: ExportResult) { out = f; note("Sudah HD. Siap dikirim.") }
                override fun onError(c: Composition, r: ExportResult, e: ExportException) { note("Gagal: ${e.message}") }
            }).build().start(Composition.Builder(seq).build(), f.absolutePath)
    }

    // ---------- pilih berkas ----------
    private fun pick(type: String, code: Int) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE)
        startActivityForResult(i, code)
    }

    override fun onActivityResult(q: Int, r: Int, d: Intent?) {
        val u = d?.data ?: return
        if (q == 2) { music = u; if (::info.isInitialized && cmp != null) note("Musik dipilih"); return }
        media = u; music = null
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
        info.textSize = 18f
        info.typeface = android.graphics.Typeface.DEFAULT_BOLD
        info.background = GradientDrawable().apply { setColor(if (ok) hijau else Color.parseColor("#B3261E")); cornerRadius = d(24).toFloat() }
        info.setPadding(d(16), d(14), d(16), d(14))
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
        info.textSize = 15f
        info.background = null
        info.setPadding(0, d(8), 0, d(8))
    }
}
