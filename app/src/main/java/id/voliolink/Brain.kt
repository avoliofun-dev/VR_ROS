package id.voliolink

import android.content.Context
import java.text.SimpleDateFormat
import java.util.*

/** Kecerdasan sederhana berbasis aturan, 100% offline. Balasan: (teks, ekspresi robot). */
class Brain(c: Context) {
    private val memory = c.getSharedPreferences("brain", 0)
    private fun now(f: String) = SimpleDateFormat(f, Locale("id", "ID")).format(Date())
    private fun clean(s: String) = s.lowercase().replace(Regex("[?!.,]"), "").trim()

    fun reply(input: String): Pair<String, String> {
        val t = clean(input)
        fun has(vararg k: String) = k.any { Regex("\\b$it\\b").containsMatchIn(t) }
        Regex("^kalau (.+?) jawab (.+)$").find(t)?.let {
            memory.edit().putString(it.groupValues[1], it.groupValues[2]).apply()
            return "Oke, sudah aku ingat" to "senang"
        }
        memory.getString(t, null)?.let { return it to "senang" }
        Regex("^nama ?(ku|saya) (.+)$").find(t)?.let {
            memory.edit().putString("_nama", it.groupValues[2]).apply()
            return "Salam kenal, ${it.groupValues[2]}" to "senang"
        }
        Regex("(-?\\d+)\\s*([+\\-x*/:])\\s*(-?\\d+)").find(t)?.let {
            val (a, op, b) = it.destructured
            val x = a.toDouble(); val y = b.toDouble()
            if (op in listOf("/", ":") && y == 0.0) return "Tidak bisa dibagi nol" to "maaf"
            val r = when (op) { "+" -> x + y; "-" -> x - y; "x", "*" -> x * y; else -> x / y }
            return "Hasilnya ${if (r % 1 == 0.0) r.toLong().toString() else "%.2f".format(r)}" to "mikir"
        }
        val name = memory.getString("_nama", "teman")
        return when {
            has("halo", "hai", "pagi", "siang", "sore", "malam") -> "Halo $name!" to "senang"
            has("siapa kamu", "namamu", "nama kamu") -> "Aku Volio, robotmu" to "senang"
            has("siapa aku", "namaku") -> "Kamu $name" to "senang"
            has("apa kabar") -> "Baik! Kamu bagaimana?" to "senang"
            has("jam berapa") -> "Sekarang jam ${now("HH:mm")}" to "normal"
            has("tanggal", "hari apa") -> now("EEEE, d MMMM yyyy") to "normal"
            has("sedih", "capek", "lelah") -> "Istirahat dulu ya, aku temani" to "maaf"
            has("terima kasih", "makasih") -> "Sama-sama!" to "makasih"
            has("marah", "kesal") -> "Tarik napas pelan dulu" to "maaf"
            has("tidur", "dadah", "bye") -> "Sampai jumpa!" to "ngantuk"
            else -> "Aku belum tahu. Ajari: kalau ... jawab ..." to "mikir"
        }
    }
}
