package id.jernih

import android.content.Intent
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Menjalankan ekspor sungguhan pada video 1080p60 berat dengan tiga trek suara, tiga kali berturut-turut. */
@RunWith(AndroidJUnit4::class)
class UjiEncode {
    @Test fun ekspor() {
        val ins = InstrumentationRegistry.getInstrumentation()
        val c = ins.targetContext
        c.getSharedPreferences("pixora", 0).edit().clear().commit()
        val catatan = File(c.getExternalFilesDir(null), "hasil_uji.txt"); catatan.delete()
        fun tulis(s: String) { Log.e("POTRET", s); catatan.appendText(s + "\n") }
        val kasus = listOf("berat", "v90", "v120", "tegak", "ringan", "berat", "ringan")
        val a = ins.startActivitySync(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        Thread.sleep(4000)
        fun f(n: String) = MainActivity::class.java.getDeclaredField(n).apply { isAccessible = true }
        fun m(n: String, vararg t: Class<*>) = MainActivity::class.java.getDeclaredMethod(n, *t).apply { isAccessible = true }
        kasus.forEachIndexed { putaran, nama ->
            val src = File(c.cacheDir, "$nama.mp4")
            ins.context.assets.open("$nama.mp4").use { i -> src.outputStream().use { i.copyTo(it) } }
            ins.runOnMainSync { m("batalEkspor").invoke(a); f("out").set(a, null); f("sibuk").set(a, false) }
            ins.runOnMainSync {
                f("linked").set(a, true)
                m("mulaiMedia", Uri::class.java, Boolean::class.javaPrimitiveType!!).invoke(a, Uri.fromFile(src), true)
            }
            Thread.sleep(5000)
            ins.runOnMainSync { m("kirimDialog").invoke(a) }
            var lama = 0
            while (f("out").get(a) == null && lama < 300) { Thread.sleep(1000); lama++ }
            Thread.sleep(2000)
            val o = f("out").get(a) as File?
            if (o == null) { tulis("$putaran $nama GAGAL: tidak ada hasil setelah $lama detik"); return@forEachIndexed }
            val ex = MediaExtractor(); ex.setDataSource(o.absolutePath)
            var video = ""; var audio = 0; var frame = 0; var durasi = 0L
            for (i in 0 until ex.trackCount) {
                val t = ex.getTrackFormat(i); val mime = t.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("video/")) {
                    video = "$mime ${t.getInteger(MediaFormat.KEY_WIDTH)}x${t.getInteger(MediaFormat.KEY_HEIGHT)}"
                    durasi = t.getLong(MediaFormat.KEY_DURATION)
                    ex.selectTrack(i); while (ex.sampleTime >= 0) { frame++; if (!ex.advance()) break }; ex.unselectTrack(i)
                } else if (mime.startsWith("audio/")) audio++
            }
            ex.release()
            val fps = if (durasi > 0) frame * 1_000_000.0 / durasi else 0.0
            tulis("$putaran $nama OK: asal=${src.length()} hasil=${o.length()} $video fps=${"%.1f".format(fps)} trekSuara=$audio detik=$lama mbps=${"%.2f".format(o.length() * 8.0 / durasi)}")
            val s = ins.uiAutomation.executeShellCommand("screencap -p /sdcard/enc_$putaran.png"); android.os.ParcelFileDescriptor.AutoCloseInputStream(s).use { it.readBytes() }
        }
    }
}
