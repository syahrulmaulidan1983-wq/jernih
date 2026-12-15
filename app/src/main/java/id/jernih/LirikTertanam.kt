package id.jernih

import android.content.Context
import android.net.Uri
import java.nio.charset.Charset

/** Membaca lirik bertanda waktu yang tersimpan di dalam file lagu (MP3 ID3 USLT/SYLT dan M4A ©lyr). */
object LirikTertanam {
    private fun baca(ctx: Context, u: Uri, maks: Int, dariAkhir: Boolean): ByteArray {
        ctx.contentResolver.openInputStream(u)!!.use { s ->
            if (dariAkhir) {
                var total = 0L
                val tmp = ByteArray(65536)
                // hitung panjang dengan membaca; lalu ambil ekor
                val ekor = ArrayDeque<ByteArray>()
                var simpan = 0L
                while (true) {
                    val r = s.read(tmp)
                    if (r < 0) break
                    total += r
                    ekor.addLast(tmp.copyOf(r)); simpan += r
                    while (simpan - ekor.first().size >= maks) { simpan -= ekor.removeFirst().size }
                }
                val out = java.io.ByteArrayOutputStream()
                for (b in ekor) out.write(b)
                return out.toByteArray()
            }
            val buf = ByteArray(maks)
            var n = 0
            while (n < maks) { val r = s.read(buf, n, maks - n); if (r < 0) break; n += r }
            return buf.copyOf(n)
        }
    }

    fun baca(ctx: Context, u: Uri): List<Baris>? {
        val kepala = baca(ctx, u, 3_000_000, false)
        if (kepala.size > 10 && kepala[0] == 'I'.code.toByte() && kepala[1] == 'D'.code.toByte() && kepala[2] == '3'.code.toByte()) {
            id3(kepala)?.let { return it }
        }
        val l1 = mp4(kepala)
        if (l1 != null) return l1
        val ekor = baca(ctx, u, 3_000_000, true)
        return mp4(ekor)
    }

    private fun sync(b: ByteArray, o: Int) = ((b[o].toInt() and 0x7F) shl 21) or ((b[o + 1].toInt() and 0x7F) shl 14) or
        ((b[o + 2].toInt() and 0x7F) shl 7) or (b[o + 3].toInt() and 0x7F)

    private fun int4(b: ByteArray, o: Int) = ((b[o].toInt() and 255) shl 24) or ((b[o + 1].toInt() and 255) shl 16) or
        ((b[o + 2].toInt() and 255) shl 8) or (b[o + 3].toInt() and 255)

    private fun cs(enc: Int): Charset = when (enc) {
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> Charsets.ISO_8859_1
    }

    /** Mencari akhir string bertanda nol mulai dari o, menurut penyandian. */
    private fun akhirNol(b: ByteArray, o: Int, enc: Int, batas: Int): Int {
        var i = o
        if (enc == 1 || enc == 2) { while (i + 1 < batas) { if (b[i].toInt() == 0 && b[i + 1].toInt() == 0) return i; i += 2 }; return batas }
        while (i < batas) { if (b[i].toInt() == 0) return i; i++ }
        return batas
    }

    private fun id3(b: ByteArray): List<Baris>? {
        val ver = b[3].toInt()
        if (ver < 3) return null
        val ukuran = sync(b, 6)
        val akhir = min(b.size, 10 + ukuran)
        var p = 10
        if ((b[5].toInt() and 0x40) != 0 && p + 4 <= akhir) p += (if (ver == 4) sync(b, p) else int4(b, p) + 4)
        var hasil: List<Baris>? = null
        while (p + 10 <= akhir) {
            val id = String(b, p, 4, Charsets.ISO_8859_1)
            if (id[0].code == 0) break
            val fs = if (ver == 4) sync(b, p + 4) else int4(b, p + 4)
            val a = p + 10
            val z = min(a + fs, akhir)
            if (fs <= 0 || a >= akhir) break
            try {
                if (id == "SYLT") sylt(b, a, z)?.let { hasil = it }
                if (id == "USLT" && hasil == null) uslt(b, a, z)?.let { hasil = it }
            } catch (e: Exception) {}
            p = a + fs
        }
        return hasil
    }

    private fun uslt(b: ByteArray, a: Int, z: Int): List<Baris>? {
        val enc = b[a].toInt()
        val deskAwal = a + 4
        val deskAkhir = akhirNol(b, deskAwal, enc, z)
        val teksAwal = deskAkhir + (if (enc == 1 || enc == 2) 2 else 1)
        if (teksAwal >= z) return null
        val teks = String(b, teksAwal, z - teksAwal, cs(enc))
        val l = Lirik.parse(teks)
        return if (l.isNotEmpty()) l else null
    }

    private fun sylt(b: ByteArray, a: Int, z: Int): List<Baris>? {
        val enc = b[a].toInt()
        val format = b[a + 4].toInt()
        if (format != 2) return null
        val deskAkhir = akhirNol(b, a + 6, enc, z)
        var p = deskAkhir + (if (enc == 1 || enc == 2) 2 else 1)
        val out = ArrayList<Baris>()
        while (p < z) {
            val e = akhirNol(b, p, enc, z)
            if (e >= z) break
            val t = String(b, p, e - p, cs(enc)).trim('\n', '\r')
            p = e + (if (enc == 1 || enc == 2) 2 else 1)
            if (p + 4 > z) break
            val ms = int4(b, p).toLong() and 0xFFFFFFFFL
            p += 4
            out.add(Baris(ms * 1000L, t))
        }
        return if (out.isNotEmpty()) out.sortedBy { it.us } else null
    }

    private fun mp4(b: ByteArray): List<Baris>? {
        val kunci = byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte())
        var i = 0
        while (i + 24 < b.size) {
            if (b[i] == kunci[0] && b[i + 1] == kunci[1] && b[i + 2] == kunci[2] && b[i + 3] == kunci[3] &&
                b[i + 8] == 'd'.code.toByte() && b[i + 9] == 'a'.code.toByte() && b[i + 10] == 't'.code.toByte() && b[i + 11] == 'a'.code.toByte()) {
                val ds = int4(b, i + 4)
                val awal = i + 20
                val len = ds - 16
                if (len > 0 && awal + len <= b.size) {
                    val l = Lirik.parse(String(b, awal, len, Charsets.UTF_8))
                    if (l.isNotEmpty()) return l
                }
            }
            i++
        }
        return null
    }

    private fun min(a: Int, b: Int) = if (a < b) a else b
}
