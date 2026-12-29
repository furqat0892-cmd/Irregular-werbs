package uz.irregular.verbs

import android.content.Context

/**
 * Round Up 2: darslik (formulalar), speaking va harflar o'qilishi ma'lumotlari.
 * Fayllar app/src/main/assets/ papkasida:
 *   lessons.txt  – F (formula), X (misol), W (tipik xato) qatorlari
 *   speaking.txt – Q (savol-javob), D (dialog) qatorlari
 *   phonics.txt  – H (bo'lim), P (o'qilish qoidasi) qatorlari
 * Qisqa tushuntirish matni esa grammar.txt dagi R| qatorlarida turadi.
 */
data class Formula(val label: String, val text: String)
data class Example(val en: String, val uz: String)
data class Mistake(val wrong: String, val right: String, val why: String)

class Lesson {
    val formulas = ArrayList<Formula>()
    val examples = ArrayList<Example>()
    val mistakes = ArrayList<Mistake>()
}

data class SpeakQ(val unit: Int, val q: String, val model: String, val uz: String)
data class DialogLine(val who: String, val en: String, val uz: String)

data class PhonItem(
    val pattern: String,
    val sound: String,
    val words: List<Pair<String, String>>,
    val note: String
) {
    /** "cat (ket) · map (mep)" ko'rinishida */
    fun wordsText(): String = words.joinToString("  ·  ") { "${it.first} (${it.second})" }

    /** Ovozda o'qiladigan matn */
    fun speakText(): String = words.joinToString(", ") { it.first }
}

class PhonSection(val title: String, val intro: String) {
    val items = ArrayList<PhonItem>()
}

/** Harflar o'qilishi bo'yicha mashq savoli */
class PhonQ(
    val word: String,
    val options: List<String>,
    val correct: String,
    val expl: String
)

object Lessons {
    var lessons: Map<Int, Lesson> = emptyMap()
    var speakQs: List<SpeakQ> = emptyList()
    var dialogs: Map<Int, List<DialogLine>> = emptyMap()
    var phonics: List<PhonSection> = emptyList()

    private fun readLines(ctx: Context, name: String): List<String> = try {
        ctx.assets.open(name).bufferedReader(Charsets.UTF_8).readLines()
    } catch (e: Exception) {
        emptyList()
    }

    fun load(ctx: Context) {
        parseLessons(readLines(ctx, "lessons.txt"))
        parseSpeaking(readLines(ctx, "speaking.txt"))
        parsePhonics(readLines(ctx, "phonics.txt"))
    }

    fun parseLessons(lines: List<String>) {
        val map = HashMap<Int, Lesson>()
        for (line in lines) {
            if (line.isBlank() || line.startsWith("#")) continue
            val p = line.split("|")
            if (p.size < 4) continue
            val u = p[1].trim().toIntOrNull() ?: continue
            val les = map.getOrPut(u) { Lesson() }
            when (p[0]) {
                "F" -> les.formulas.add(Formula(p[2].trim(), p.drop(3).joinToString("|").trim()))
                "X" -> les.examples.add(Example(p[2].trim(), p[3].trim()))
                "W" -> if (p.size >= 5) les.mistakes.add(
                    Mistake(p[2].trim(), p[3].trim(), p.drop(4).joinToString("|").trim())
                )
            }
        }
        lessons = map
    }

    fun parseSpeaking(lines: List<String>) {
        val qs = ArrayList<SpeakQ>()
        val ds = HashMap<Int, MutableList<DialogLine>>()
        for (line in lines) {
            if (line.isBlank() || line.startsWith("#")) continue
            val p = line.split("|")
            if (p.size < 5) continue
            val u = p[1].trim().toIntOrNull() ?: continue
            when (p[0]) {
                "Q" -> qs.add(SpeakQ(u, p[2].trim(), p[3].trim(), p.drop(4).joinToString("|").trim()))
                "D" -> ds.getOrPut(u) { ArrayList() }
                    .add(DialogLine(p[2].trim(), p[3].trim(), p.drop(4).joinToString("|").trim()))
            }
        }
        speakQs = qs
        dialogs = ds
    }

    fun parsePhonics(lines: List<String>) {
        val secs = ArrayList<PhonSection>()
        for (line in lines) {
            if (line.isBlank() || line.startsWith("#")) continue
            val p = line.split("|")
            if (p[0] == "H" && p.size >= 3) {
                secs.add(PhonSection(p[1].trim(), p.drop(2).joinToString("|").trim()))
            } else if (p[0] == "P" && p.size >= 4 && secs.isNotEmpty()) {
                val words = p[3].split(";").mapNotNull {
                    val kv = it.split("=")
                    if (kv.size == 2 && kv[0].isNotBlank()) Pair(kv[0].trim(), kv[1].trim()) else null
                }
                val note = if (p.size >= 5) p.drop(4).joinToString("|").trim() else ""
                secs.last().items.add(PhonItem(p[1].trim(), p[2].trim(), words, note))
            }
        }
        phonics = secs
    }

    /** O'qilish qoidalari bo'yicha mashq: "cat" qanday o'qiladi? */
    fun phonQuiz(n: Int): List<PhonQ> {
        val all = ArrayList<Triple<String, String, String>>() // so'z, o'qilishi, qoida
        val seen = HashSet<String>()
        for (s in phonics) for (item in s.items) for ((w, r) in item.words) {
            if (seen.add(w.lowercase())) all.add(Triple(w, r, item.pattern))
        }
        if (all.size < 4) return emptyList()
        val out = ArrayList<PhonQ>()
        for (t in all.shuffled().take(n)) {
            val bad = all.map { it.second }.distinct().filter { it != t.second }.shuffled().take(3)
            out.add(
                PhonQ(
                    t.first,
                    (bad + t.second).shuffled(),
                    t.second,
                    "«${t.third}» qoidasi: ${t.first} → ${t.second}"
                )
            )
        }
        return out
    }

    /**
     * Aytilgan gapni namuna bilan solishtiradi.
     * Qaytaradi: moslik foizi va namunadagi har bir so'z uchun (so'z, aytilganmi).
     */
    fun compare(heard: String, model: String): Pair<Int, List<Pair<String, Boolean>>> {
        fun tokens(s: String) = s.lowercase().replace("’", "'")
            .replace(Regex("[^a-z0-9']+"), " ").trim().split(" ").filter { it.isNotEmpty() }
        val h = tokens(heard).toSet()
        val m = tokens(model)
        if (m.isEmpty()) return Pair(0, emptyList())
        val flags = m.map { Pair(it, h.any { x -> Speech.near(it, x) }) }
        val pct = flags.count { it.second } * 100 / m.size
        return Pair(pct, flags)
    }
}
