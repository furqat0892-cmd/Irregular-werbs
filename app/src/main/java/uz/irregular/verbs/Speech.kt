package uz.irregular.verbs

import android.content.Intent
import android.speech.RecognizerIntent

/** Talaffuzni yumshoq tekshirish: biroz noto'g'ri eshitilgan so'z ham qabul qilinadi. */
object Speech {
    /** Hozir aytilishi kerak bo'lgan matn */
    var target = ""

    fun tokens(s: String): List<String> = s.lowercase().replace("’", "'").replace("'", "")
        .split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

    /** So'z qanchalik uzun bo'lsa, shuncha ko'p harf xatosiga ruxsat */
    fun near(a: String, b: String): Boolean {
        if (a == b) return true
        val allowed = when {
            a.length <= 2 || a.any { it.isDigit() } -> 0
            // birinchi harf to'g'ri bo'lsa ko'proq xatoga ruxsat (father ~ fader, lekin mother != brother)
            b.firstOrNull() != a[0] -> if (a.length <= 6) 1 else 2
            a.length <= 3 -> 1
            a.length <= 6 -> 2
            else -> 3
        }
        return distance(a, b) <= allowed
    }

    private fun distance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            prev = cur
        }
        return prev[b.length]
    }

    /** Namunadagi so'zlarning necha foizi eshitildi (0..100) */
    fun score(model: String, heard: String): Int {
        val want = tokens(model)
        val got = tokens(heard)
        if (want.isEmpty()) return 0
        // "grandson" va "grand son" bir xil hisoblanadi
        if (near(want.joinToString(""), got.joinToString(""))) return 100
        return want.count { w -> got.any { near(w, it) } } * 100 / want.size
    }

    /** Telefon taklif qilgan variantlardan namunaga eng yaqinini oladi */
    fun best(data: Intent?): String? =
        data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.maxByOrNull { score(target, it) }
}
