package id.jernih

class Baris(val us: Long, val teks: String)

object Lirik {
    private val tag = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

    fun parse(lrc: String): List<Baris> {
        val hasil = ArrayList<Baris>()
        for (line in lrc.lines()) {
            val ms = tag.findAll(line).toList()
            if (ms.isEmpty()) continue
            val teks = line.substring(ms.last().range.last + 1).trim()
            for (m in ms) {
                val mnt = m.groupValues[1].toLong()
                val s = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val ribu = if (frac.isEmpty()) 0L else frac.padEnd(3, '0').take(3).toLong()
                hasil.add(Baris((mnt * 60 + s) * 1_000_000L + ribu * 1000L, teks))
            }
        }
        return hasil.sortedBy { it.us }
    }
}
