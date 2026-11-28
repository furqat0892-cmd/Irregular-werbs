package uz.irregular.verbs

import android.content.Context

/**
 * Round Up 2 "Word List" so'zlari.
 * Ma'lumotlar app/src/main/assets/words.txt faylida:
 *   Harf|Inglizcha|O'zbekcha|IPA|O'zbekcha o'qilishi
 * Yangi so'z qo'shish yoki tarjimani o'zgartirish uchun shu faylni tahrirlang.
 */
data class Word(
    val letter: String,
    val en: String,
    val uz: String,
    val ipa: String,
    val read: String
) {
    /** "/ɡəʊ/ (gou)" ko'rinishida */
    fun pron(): String = if (ipa.isEmpty()) "($read)" else "/$ipa/ ($read)"
}

/**
 * kind: 0 = inglizcha -> o'zbekcha (variantli), 1 = o'zbekcha -> inglizcha (variantli),
 *       2 = o'zbekchasini ko'rib inglizchasini yozish
 */
class WQuestion(
    val w: Word,
    val kind: Int,
    val title: String,
    val prompt: String,
    val promptPron: String,
    val options: List<String>,
    val optionPron: List<String>,
    val optionsEn: Boolean,
    val correct: String,
    val accepted: Set<String>
) {
    fun check(ans: String): Boolean =
        if (options.isNotEmpty()) ans == correct else Words.norm(ans) in accepted
}

object Words {
    var all: List<Word> = emptyList()

    fun load(ctx: Context) {
        all = try {
            ctx.assets.open("words.txt").bufferedReader(Charsets.UTF_8).readLines()
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .mapNotNull {
                    val p = it.split("|")
                    if (p.size >= 5) Word(p[0].trim(), p[1].trim(), p[2].trim(), p[3].trim(), p[4].trim())
                    else null
                }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun norm(s: String): String =
        s.lowercase().replace("’", "'").replace(Regex("\\s+"), " ").trim()

    /** Yozma javob uchun qabul qilinadigan shakllar (qavs, defis, apostrof farqlari) */
    private fun variants(en: String): Set<String> {
        val noParen = en.replace(Regex("\\s*\\(.*?\\)"), "")
        val noBrackets = en.replace("(", "").replace(")", "")
        return setOf(en, noParen, noBrackets, en.replace("'", ""), en.replace("-", " "))
            .map { norm(it) }.toSet()
    }

    fun make(w: Word, kind: Int, pool: List<Word>): WQuestion {
        val same = pool.filter { it.uz == w.uz }
        return when (kind) {
            0 -> {
                val bad = pool.map { it.uz }.distinct().filter { it != w.uz }.shuffled().take(3)
                WQuestion(
                    w, 0, "Ma'nosini tanlang", w.en, w.pron(),
                    (bad + w.uz).shuffled(), emptyList(), false, w.uz, setOf(w.uz)
                )
            }

            1 -> {
                val bad = pool.filter { it.uz != w.uz }.shuffled().distinctBy { it.en }.take(3)
                val opts = (bad + w).shuffled()
                WQuestion(
                    w, 1, "Inglizchasini tanlang", w.uz, "",
                    opts.map { it.en }, opts.map { it.pron() }, true, w.en, setOf(w.en)
                )
            }

            else -> WQuestion(
                w, 2, "Inglizchasini yozing", w.uz, "",
                emptyList(), emptyList(), true, w.en,
                same.flatMap { variants(it.en) }.toSet() + variants(w.en)
            )
        }
    }
}
