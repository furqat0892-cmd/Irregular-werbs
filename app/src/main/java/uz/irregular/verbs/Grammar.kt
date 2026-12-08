package uz.irregular.verbs

import android.content.Context

/**
 * New Round-Up 2 — 22 ta grammatika mavzusi.
 * Savollar va qoidalar app/src/main/assets/grammar.txt faylida (shu faylni tahrirlab,
 * savol qo'shish yoki o'zgartirish mumkin, kodga tegish shart emas).
 *
 * Savol formati: mavzu|tur|savol|to'g'ri javob|noto'g'ri variantlar (;)|tushuntirish
 *   tur: MC = variantli, TR = tarjima (o'zbekcha -> inglizcha gap tanlash), TY = yozish
 */
data class GQ(
    val unit: Int,
    val type: String,
    val q: String,
    val answer: String,
    val wrongs: List<String>,
    val expl: String
) {
    /** To'g'ri javobning ko'rsatiladigan shakli ("isn't/is not" -> "isn't  yoki  is not") */
    fun shownAnswer(): String = answer.split("/").joinToString("  yoki  ")

    /** Variantli savol uchun aralashtirilgan variantlar */
    fun options(): List<String> = (wrongs + answer).shuffled()

    fun check(input: String): Boolean {
        val a = clean(input)
        return answer.split("/").any { clean(it) == a }
    }

    private fun clean(s: String) = Words.norm(s).trimEnd('.', '!', '?', ' ')
}

object Grammar {
    val units: List<Pair<String, String>> = listOf(
        "Personal Pronouns – Be – Have got – Can" to "Kishilik olmoshlari, to be, have got, can",
        "Plurals – This/These – That/Those" to "Ko'plik, ko'rsatish olmoshlari",
        "Possessives" to "Egalik olmoshlari",
        "There is / There are – Some / Any" to "Bor, mavjud; some va any",
        "Present Continuous" to "Hozirgi davomli zamon",
        "Present Simple" to "Hozirgi oddiy zamon",
        "The Imperative" to "Buyruq gaplar",
        "Prepositions of Place" to "Joy predloglari",
        "Prepositions of Time" to "Vaqt predloglari",
        "How much – How many" to "Qancha, nechta",
        "Be going to" to "Kelasi zamon rejalari",
        "Like / Love / Hate + ing" to "Yoqtirmoq, sevmoq, yomon ko'rmoq",
        "Must – Mustn't – Have to – Shall – May" to "Majburiyat, taqiq va ruxsat",
        "Past Simple (Was – Were)" to "O'tgan zamonda to be",
        "Past Simple (Had – Could)" to "O'tgan zamonda had va could",
        "Past Simple (Regular Verbs)" to "To'g'ri fe'llar bilan o'tgan zamon",
        "Past Simple (Irregular Verbs)" to "Noto'g'ri fe'llar bilan o'tgan zamon",
        "Simple Future" to "Kelasi oddiy zamon",
        "Question Words" to "So'roq so'zlari",
        "Adjectives – Adverbs" to "Sifatlar va ravishlar",
        "Comparisons" to "Taqqoslash darajalari",
        "And – But – Or – Because" to "Va, lekin, yoki, chunki"
    )

    var qs: List<GQ> = emptyList()
    var rules: Map<Int, String> = emptyMap()

    fun load(ctx: Context) {
        val qList = ArrayList<GQ>()
        val rMap = HashMap<Int, String>()
        try {
            val lines = ctx.assets.open("grammar.txt").bufferedReader(Charsets.UTF_8).readLines()
            for (line in lines) {
                if (line.isBlank() || line.startsWith("#")) continue
                val p = line.split("|")
                if (p[0] == "R" && p.size >= 3) {
                    val u = p[1].trim().toIntOrNull() ?: continue
                    rMap[u] = p.drop(2).joinToString("|").replace("\\n", "\n")
                } else if (p.size >= 6) {
                    val u = p[0].trim().toIntOrNull() ?: continue
                    qList.add(
                        GQ(
                            u, p[1].trim(), p[2].trim(), p[3].trim(),
                            p[4].split(";").map { it.trim() }.filter { it.isNotEmpty() },
                            p.drop(5).joinToString("|").trim()
                        )
                    )
                }
            }
        } catch (e: Exception) {
            // fayl topilmasa bo'sh qoladi
        }
        qs = qList
        rules = rMap
    }
}
