package id.jernih

import android.app.Activity
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.transition.*
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.media3.common.*
import androidx.media3.effect.Presentation
import androidx.media3.transformer.*
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.concurrent.thread
import wa.Wa

class MainActivity : Activity(), wa.Events {
    private lateinit var root: LinearLayout
    private lateinit var info: TextView
    private var media: Uri? = null
    private var music: Uri? = null
    private var isVideo = false
    private var linked = false
    private var out: File? = null
    private val green = Color.parseColor("#0F6B4F")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 96, 48, 48)
        }
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.WHITE, Color.parseColor("#A8E6C1")))
            addView(root)
        })
        connectScreen()
        thread { safe { Wa.start(filesDir.absolutePath, this) } }
    }

    private fun safe(f: () -> Unit) = try { f() } catch (e: Exception) { note(e.message ?: "Gagal") }

    private fun screen(title: String) {
        TransitionManager.beginDelayedTransition(root, TransitionSet().addTransition(Fade()).addTransition(Slide(Gravity.END)).setDuration(280))
        root.removeAllViews()
        text(title, 26f)
        info = text("", 15f)
    }

    private fun text(s: String, size: Float) = TextView(this).apply {
        text = s; textSize = size; setTextColor(green); gravity = Gravity.CENTER
        setPadding(0, 12, 0, 12); root.addView(this)
    }

    private fun button(s: String, icon: Int, f: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        background = GradientDrawable().apply { setColor(green); cornerRadius = 60f }
        setCompoundDrawablesWithIntrinsicBounds(icon, 0, 0, 0)
        setPadding(48, 24, 48, 24)
        setOnClickListener { f() }
        root.addView(this, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 24 })
    }

    private fun field(h: String) = EditText(this).apply {
        hint = h; setTextColor(green); root.addView(this, LinearLayout.LayoutParams(-1, -2))
    }

    private fun image() = ImageView(this).apply {
        adjustViewBounds = true; root.addView(this, LinearLayout.LayoutParams(-1, 800))
    }

    private var qr: ImageView? = null
    private fun connectScreen() {
        screen("Hubungkan WhatsApp")
        info.text = "Pindai QR dari HP lain, atau pakai kode tautan di HP ini"
        qr = image()
        val phone = field("Nomor, contoh 6281234567890")
        phone.inputType = 3
        button("Minta kode tautan", R.drawable.ic_link) {
            val n = phone.text.toString().filter { it.isDigit() }
            thread { safe { val c = Wa.pair(n); note("Kode: $c\nWhatsApp, Perangkat tertaut, Tautkan dengan nomor telepon") } }
        }
    }

    private fun home() {
        screen("Jernih")
        button("Pilih foto atau video", R.drawable.ic_image) { pick("*/*", 1) }
    }

    private fun editor() {
        screen("Jernihkan")
        out = null
        val v = image()
        if (isVideo) v.setImageBitmap(frame(media!!)) else v.setImageURI(media)
        button(if (music == null) "Tambah musik" else "Ganti musik", R.drawable.ic_music) { pick("audio/*", 2) }
        button("Jadikan HD", R.drawable.ic_image) { process(v) }
        val cap = field("Keterangan")
        button("Kirim ke Status", R.drawable.ic_send) { send(cap.text.toString()) }
        button("Kembali", 0) { music = null; home() }
    }

    private fun pick(type: String, code: Int) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE)
        if (code == 1) i.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
        startActivityForResult(i, code)
    }

    override fun onActivityResult(q: Int, r: Int, d: Intent?) {
        val u = d?.data ?: return
        if (q == 1) { media = u; music = null; isVideo = contentResolver.getType(u)?.startsWith("video") == true }
        else music = u
        editor()
    }

    private fun frame(u: Uri): Bitmap? = android.media.MediaMetadataRetriever().run {
        setDataSource(this@MainActivity, u); val f = getFrameAtTime(0); release(); f
    }

    private fun muatFoto(u: Uri): Bitmap {
        val batas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(u)!!.use { BitmapFactory.decodeStream(it, null, batas) }
        val k0 = minOf(1080f / batas.outWidth, 1920f / batas.outHeight)
        var skala = 1
        while (skala * 2 * k0 <= 1f) skala *= 2
        val opsi = BitmapFactory.Options().apply { inSampleSize = skala }
        val mentah = contentResolver.openInputStream(u)!!.use { BitmapFactory.decodeStream(it, null, opsi) }!!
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
        if (putar == 0f) return mentah
        val m = Matrix().apply { postRotate(putar) }
        return Bitmap.createBitmap(mentah, 0, 0, mentah.width, mentah.height, m, true)
    }

    private fun enhance(): File {
        val src = muatFoto(media!!)
        val k = minOf(1080f / src.width, 1920f / src.height)
        val w = (src.width * k).toInt() / 2 * 2
        val h = (src.height * k).toInt() / 2 * 2
        val s = Bitmap.createScaledBitmap(src, w, h, true)
        val a = IntArray(w * h)
        s.getPixels(a, 0, w, 0, 0, w, h)
        val o = a.copyOf()
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            var p = -0x1000000
            for (sh in intArrayOf(16, 8, 0)) {
                val c = a[i] shr sh and 255
                val n = (a[i - 1] shr sh and 255) + (a[i + 1] shr sh and 255) + (a[i - w] shr sh and 255) + (a[i + w] shr sh and 255)
                p = p or ((c + (4 * c - n) / 8).coerceIn(0, 255) shl sh)
            }
            o[i] = p
        }
        val f = File(cacheDir, "hd.jpg")
        f.outputStream().use { Bitmap.createBitmap(o, w, h, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 95, it) }
        return f
    }

    private fun process(v: ImageView) {
        note("Memproses...")
        v.animate().alpha(0.3f).setDuration(400).start()
        thread { safe {
            val photo = if (isVideo) null else enhance()
            runOnUiThread {
                if (photo != null && music == null) done(v, photo) else safe { export(v, photo) }
            }
        } }
    }

    private fun export(v: ImageView, photo: File?) {
        val item = if (photo != null) MediaItem.Builder().setUri(Uri.fromFile(photo)).setImageDurationMs(15000).build()
            else MediaItem.Builder().setUri(media!!).setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setEndPositionMs(60000).build()).build()
        val fx = Effects(listOf(), listOf<Effect>(Presentation.createForWidthAndHeight(720, 1280, Presentation.LAYOUT_SCALE_TO_FIT)))
        val main = EditedMediaItem.Builder(item).setEffects(fx).setRemoveAudio(music != null)
        if (photo != null) main.setFrameRate(30)
        val seq = mutableListOf(EditedMediaItemSequence(listOf(main.build()), false))
        music?.let { seq.add(EditedMediaItemSequence(listOf(EditedMediaItem.Builder(MediaItem.fromUri(it)).setRemoveVideo(true).build()), true)) }
        val f = File(cacheDir, "hd.mp4")
        f.delete()
        Transformer.Builder(this).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(c: Composition, r: ExportResult) = done(v, f)
                override fun onError(c: Composition, r: ExportResult, e: ExportException) { v.alpha = 1f; note("Gagal: ${e.message}") }
            }).build().start(Composition.Builder(seq).build(), f.absolutePath)
    }

    private fun done(v: ImageView, f: File) {
        out = f
        v.setImageBitmap(if (f.extension == "jpg") BitmapFactory.decodeFile(f.path) else frame(Uri.fromFile(f)))
        v.animate().alpha(1f).setDuration(600).start()
        note("Sudah HD. Siap dikirim.")
    }

    private fun send(cap: String) {
        val f = out ?: return note("Tekan Jadikan HD dulu")
        note("Mengirim...")
        thread { safe {
            val video = f.extension == "mp4"
            val pic = if (video) frame(Uri.fromFile(f))!! else BitmapFactory.decodeFile(f.path)
            val t = ByteArrayOutputStream()
            Bitmap.createScaledBitmap(pic, 72, 72 * pic.height / pic.width, true).compress(Bitmap.CompressFormat.JPEG, 60, t)
            Wa.send(f.readBytes(), t.toByteArray(), cap, video)
            note("Status terkirim")
        } }
    }

    override fun code(s: String) = runOnUiThread {
        val m = QRCodeWriter().encode(s, BarcodeFormat.QR_CODE, 600, 600)
        val px = IntArray(360000) { if (m[it % 600, it / 600]) Color.BLACK else Color.WHITE }
        qr?.setImageBitmap(Bitmap.createBitmap(px, 600, 600, Bitmap.Config.ARGB_8888))
    }
    override fun ready() = runOnUiThread { if (!linked) { linked = true; home() } }
    override fun note(s: String) = runOnUiThread { info.text = s }
}
