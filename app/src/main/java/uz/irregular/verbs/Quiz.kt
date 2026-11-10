package uz.irregular.verbs

/** Savol turlari */
enum class QType { TYPE_V2, TYPE_V3, TYPE_BOTH, CH_V2, CH_V3, MEANING, SENTENCE }

/** Test rejimlari (menyudagi kartochkalar) */
enum class Mode(val title: String, val desc: String, val types: List<QType>) {
    TYPE_V2("Past Simple yozing", "V1 beriladi — V2 ni o'zingiz yozasiz", listOf(QType.TYPE_V2)),
    TYPE_V3("Past Participle yozing", "V1 beriladi — V3 ni o'zingiz yozasiz", listOf(QType.TYPE_V3)),
    TYPE_BOTH("Uch shakl (qiyin)", "V1 beriladi — V2 va V3 ni birga yozasiz", listOf(QType.TYPE_BOTH)),
    CHOICE_V2("Variantli: V2", "To'g'ri Past Simple shaklini tanlang", listOf(QType.CH_V2)),
    CHOICE_V3("Variantli: V3", "To'g'ri Past Participle shaklini tanlang", listOf(QType.CH_V3)),
    MEANING("Ma'no testi", "Inglizcha ↔ o'zbekcha", listOf(QType.MEANING)),
    SENTENCE("Gap ichida", "Bo'sh joyga to'g'ri shaklni qo'ying", listOf(QType.SENTENCE)),
    MIXED("Aralash test", "Barcha turlar bir joyda", QType.values().toList()),
    MISTAKES("Xatolar ustida ishlash", "Oldin xato qilgan fe'llaringiz", QType.values().toList())
}

/**
 * Bitta savol.
 * options bo'sh bo'lsa — yoziladigan savol (labels bo'yicha maydonlar), aks holda variantli.
 */
class Question(
    val verb: Verb,
    val kind: String,
    val prompt: String,
    val hint: String,
    val labels: List<String>,
    val accepted: List<List<String>>,
    val options: List<String>,
    val correct: String
) {
    fun check(input: List<String>): Boolean {
        if (options.isNotEmpty()) return input.firstOrNull() == correct
        return accepted.indices.all { i ->
            (input.getOrNull(i) ?: "").trim().lowercase() in accepted[i]
        }
    }
}

object Quiz {

    private val pastSentences = listOf(
        "Yesterday she ___ (%s).",
        "Last week we ___ (%s).",
        "A year ago I ___ (%s).",
        "Yesterday they ___ (%s)."
    )
    private val perfectSentences = listOf(
        "I have already ___ (%s).",
        "She has just ___ (%s).",
        "They have never ___ (%s).",
        "We have ___ (%s) it before."
    )

    /** Oddiy (regular) -ed shakl — chalg'ituvchi variant sifatida ishlatiladi */
    private fun reg(v: String): String = when {
        v.endsWith("e") -> v + "d"
        v.length > 1 && v.endsWith("y") && v[v.length - 2] !in "aeiou" -> v.dropLast(1) + "ied"
        else -> v + "ed"
    }

    private fun disp(s: String) = s.replace("/", " / ")

    /** "was/were" -> ["was", "were", "was/were", "was / were"] */
    private fun acc(s: String): List<String> {
        val parts = s.split("/").map { it.trim().lowercase() }
        return (parts + s.lowercase() + disp(s).lowercase()).distinct()
    }

    private fun options(correct: String, priority: List<String>, pool: List<String>): List<String> {
        val bad = acc(correct).toSet()
        fun ok(p: String) = acc(p).none { it in bad }
        val res = LinkedHashSet<String>()
        for (p in priority.shuffled()) {
            if (res.size >= 2) break
            if (ok(p)) res.add(p)
        }
        for (p in pool.shuffled()) {
            if (res.size >= 3) break
            if (ok(p)) res.add(p)
        }
        res.add(correct)
        return res.map { disp(it) }.shuffled()
    }

    fun generate(mode: Mode, count: Int, pool: List<Verb>): List<Question> {
        val verbs = ArrayList<Verb>()
        while (verbs.size < count) verbs.addAll(pool.shuffled())
        return verbs.take(count).map { make(mode.types.random(), it) }
    }

    private fun make(t: QType, v: Verb): Question = when (t) {
        QType.TYPE_V2 -> Question(
            v, "Past Simple (V2) ni yozing", v.v1, "(${v.uz})",
            listOf("V2"), listOf(acc(v.v2)), emptyList(), disp(v.v2)
        )

        QType.TYPE_V3 -> Question(
            v, "Past Participle (V3) ni yozing", v.v1, "(${v.uz})",
            listOf("V3"), listOf(acc(v.v3)), emptyList(), disp(v.v3)
        )

        QType.TYPE_BOTH -> Question(
            v, "V2 va V3 ni yozing", v.v1, "(${v.uz})",
            listOf("V2 (Past Simple)", "V3 (Past Participle)"),
            listOf(acc(v.v2), acc(v.v3)), emptyList(),
            "${disp(v.v2)} · ${disp(v.v3)}"
        )

        QType.CH_V2 -> Question(
            v, "Past Simple (V2) ni tanlang", v.v1, "(${v.uz})",
            emptyList(), emptyList(),
            options(v.v2, listOf(reg(v.v1), v.v3, v.v1), Verbs.all.map { it.v2 }),
            disp(v.v2)
        )

        QType.CH_V3 -> Question(
            v, "Past Participle (V3) ni tanlang", v.v1, "(${v.uz})",
            emptyList(), emptyList(),
            options(v.v3, listOf(reg(v.v1), v.v2, v.v1), Verbs.all.map { it.v3 }),
            disp(v.v3)
        )

        QType.MEANING ->
            if ((0..1).random() == 0) Question(
                v, "Ma'nosini tanlang", v.v1, "",
                emptyList(), emptyList(),
                options(v.uz, emptyList(), Verbs.all.map { it.uz }),
                disp(v.uz)
            ) else Question(
                v, "Inglizcha fe'lni (V1) tanlang", v.uz, "",
                emptyList(), emptyList(),
                options(v.v1, emptyList(), Verbs.all.map { it.v1 }),
                disp(v.v1)
            )

        QType.SENTENCE ->
            if ((0..1).random() == 0) Question(
                v, "Past Simple — gapni to'ldiring",
                pastSentences.random().format(v.v1), "(${v.uz})",
                emptyList(), emptyList(),
                options(v.v2, listOf(reg(v.v1), v.v3, v.v1), Verbs.all.map { it.v2 }),
                disp(v.v2)
            ) else Question(
                v, "Present Perfect — gapni to'ldiring",
                perfectSentences.random().format(v.v1), "(${v.uz})",
                emptyList(), emptyList(),
                options(v.v3, listOf(reg(v.v1), v.v2, v.v1), Verbs.all.map { it.v3 }),
                disp(v.v3)
            )
    }
}
