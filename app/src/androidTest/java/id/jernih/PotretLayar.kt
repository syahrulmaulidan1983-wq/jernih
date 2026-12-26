package id.jernih

import android.content.Intent
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import java.io.File

class PotretLayar {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private fun shell(s: String) { ins.uiAutomation.executeShellCommand(s).use { java.io.FileInputStream(it.fileDescriptor).readBytes() } }

    @Test fun potret() {
        val c = ins.targetContext
        shell("pm grant ${c.packageName} android.permission.READ_EXTERNAL_STORAGE")
        shell("pm grant ${c.packageName} android.permission.POST_NOTIFICATIONS")
        val a = ins.startActivitySync(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        for (i in 1..4) {
            Thread.sleep(250); shell("screencap -p /sdcard/0pembuka$i.png")
            val ada = MainActivity::class.java.getDeclaredField("pembuka").apply { isAccessible = true }.get(a) != null
            android.util.Log.e("POTRET", "pembuka jepretan $i masih tampil=$ada")
        }
        Thread.sleep(5000)
        fun medan(n: String, v: Any?) = MainActivity::class.java.getDeclaredField(n).apply { isAccessible = true }.set(a, v)
        fun panggil(n: String, vararg x: Any) {
            ins.runOnMainSync {
                val m = MainActivity::class.java.declaredMethods.first { it.name == n && it.parameterTypes.size == x.size }
                m.isAccessible = true; m.invoke(a, *x)
            }
        }
        fun foto(n: String) { Thread.sleep(2500); shell("screencap -p /sdcard/$n.png") }
        fun coba(n: String, f: () -> Unit) { try { f(); foto(n) } catch (e: Throwable) { android.util.Log.e("POTRET", n, e.cause ?: e) } }
        coba("1tautkan") { panggil("connectScreen") }
        coba("2beranda") { medan("linked", true); panggil("home") }
        coba("2bberanda") { Thread.sleep(1300) }
        coba("3galeri") { panggil("galeri", 0, 0) }
        coba("4editor") { panggil("mulaiMedia", Uri.fromFile(File("/sdcard/Android/data/${c.packageName}/files/contoh.mp4").takeIf { it.canRead() } ?: File(c.filesDir, "contoh.mp4").also { f -> c.assets.open("pjs_biasa.ttf").close(); ins.context.assets.open("contoh.mp4").use { i -> f.outputStream().use { i.copyTo(it) } } }), true); Thread.sleep(3000) }
        coba("5proses") { panggil("tampilkanProses", "Sedang diproses", false, true) }
        coba("6hasil") {
            panggil("sembunyikanProses")
            val o = File(c.cacheDir, "hasil.mp4"); ins.context.assets.open("contoh.mp4").use { i -> o.outputStream().use { i.copyTo(it) } }
            medan("out", o); panggil("tampilHasil")
        }
        fun ketuk(v: android.view.View, t: String): Boolean {
            if (v is android.widget.TextView && v.text.toString().contains(t)) { v.performClick(); return true }
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) if (ketuk(v.getChildAt(i), t)) return true
            return false
        }
        coba("6bputar") { ins.runOnMainSync { check(ketuk(a.window.decorView, "Putar hasil")) }; Thread.sleep(1500) }
        fun gulir(v: android.view.View) { if (v is android.widget.ScrollView) v.scrollTo(0, 100000); if (v is android.view.ViewGroup) for (i in 0 until v.childCount) gulir(v.getChildAt(i)) }
        coba("6c1siap") { panggil("tampilHasil"); Thread.sleep(600); ins.runOnMainSync { gulir(a.window.decorView) } }
        coba("6c2unggah") { ins.runOnMainSync { val o = MainActivity::class.java.getDeclaredField("out").apply { isAccessible = true }.get(a) as java.io.File; Kirim.sumber = "${o.absolutePath}:${o.length()}:${o.lastModified()}"; Kirim.mulai(); Kirim.perbarui(42, "Mengunggah ke WhatsApp... 4,2 dari 10,0 MB") }; panggil("tampilProgres") }
        coba("6c3proses") { ins.runOnMainSync { Kirim.perbarui(85, "Menunggu jawaban WhatsApp...") }; panggil("tampilProgres") }
        coba("6c4sukses") { ins.runOnMainSync { Kirim.akhir(StatusKirim.TERKONFIRMASI, "Status diterima server WhatsApp.") }; panggil("tampilProgres") }
        coba("6c5gagal") { panggil("tampilHasil"); Thread.sleep(600); ins.runOnMainSync { gulir(a.window.decorView); Kirim.mulai() }; panggil("tampilProgres"); ins.runOnMainSync { Kirim.akhir(StatusKirim.GAGAL, "Koneksi terputus.") }; panggil("tampilProgres") }
        coba("6d1lain") { ins.runOnMainSync { Kirim.sumber = "berkas-lain"; Kirim.mulai(); Kirim.perbarui(50, "x") }; panggil("tampilHasil"); Thread.sleep(600); ins.runOnMainSync { gulir(a.window.decorView) }; Thread.sleep(300) }
        coba("6d2bersih") { ins.runOnMainSync { Kirim.akhir(StatusKirim.GAGAL, "x"); Kirim.selesai = null } }
        coba("6d3galeri") { repeat(12) { panggil("galeri", 0, 0); Thread.sleep(250) }; android.util.Log.e("POTRET", "utas setelah 12x galeri: " + Thread.getAllStackTraces().keys.count { it.name.startsWith("pool-") }) }
        coba("6e1batal") {
            fun f(n: String) = MainActivity::class.java.getDeclaredField(n).apply { isAccessible = true }
            ins.runOnMainSync {
                val b = android.graphics.Bitmap.createBitmap(640, 480, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(-0xff7f3f)
                f("orig").set(a, b); f("isVideo").set(a, false); f("out").set(a, null); f("sibuk").set(a, false)
                MainActivity::class.java.getDeclaredMethod("terapkanFoto").apply { isAccessible = true }.invoke(a)
                MainActivity::class.java.getDeclaredMethod("batalEkspor").apply { isAccessible = true }.invoke(a)
            }
            Thread.sleep(45000)
            android.util.Log.e("POTRET", "setelah dibatalkan: out=" + f("out").get(a) + " sibuk=" + f("sibuk").get(a) + " (harus null false)")
        }
        coba("7status") { panggil("statusScreen") }
        coba("8fps") { panggil("naikFps") }
        coba("8bpilih") { panggil("galeri", 2, 7) }
        coba("9tentang") { panggil("tentang") }
        fun layar(): Int = MainActivity::class.java.getDeclaredField("layar").apply { isAccessible = true }.getInt(a)
        fun kembaliHp() { ins.runOnMainSync { a.onBackPressed() }; Thread.sleep(900) }
        coba("11tab") { panggil("home"); Thread.sleep(900); panggil("tentang"); Thread.sleep(150); shell("screencap -p /sdcard/11gerak.png"); Thread.sleep(900) }
        coba("10mundur") {
            panggil("home"); Thread.sleep(600); panggil("statusScreen"); Thread.sleep(600); panggil("naikFps"); Thread.sleep(600)
            kembaliHp(); val x = layar(); kembaliHp(); val y = layar()
            android.util.Log.e("POTRET", "mundur layar=$x lalu=$y (harus 6 lalu 3) pembuka=" + MainActivity::class.java.getDeclaredField("pembuka").apply { isAccessible = true }.get(a))
        }
    }
}
