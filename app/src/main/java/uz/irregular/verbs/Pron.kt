package uz.irregular.verbs

/**
 * Talaffuz — o'zbek harflarida yozilgan yaqinlashtirilgan transkripsiya.
 * Yangi fe'l qo'shsangiz, shu yerga ham uning shakllarini qo'shing.
 *
 * Belgilar:
 *  ey = "ey", ou = "ou" (o-u), ay = "ay"
 *  ö  = "ö"/"ё" kabi cho'ziq tovush (lörn, börn)
 *  θ  = til uchini tishlar orasiga qo'yib "s" ga o'xshash (think → θink)
 *  e  = ochiq "e" (ingl. æ ga yaqin, "ye"/"ae" oralig'i)
 */
object Pron {

    private val map: Map<String, String> = mapOf(
        "be" to "bi", "was" to "voz", "were" to "vör", "been" to "bin",
        "become" to "bikam", "became" to "bikeym",
        "begin" to "bigin", "began" to "bigen", "begun" to "bigan",
        "bend" to "bend", "bent" to "bent",
        "bet" to "bet",
        "bite" to "bayt", "bit" to "bit", "bitten" to "bitn",
        "bleed" to "blid", "bled" to "bled",
        "blow" to "blou", "blew" to "blu", "blown" to "bloun",
        "break" to "breyk", "broke" to "brouk", "broken" to "broukn",
        "bring" to "bring", "brought" to "brot",
        "build" to "bild", "built" to "bilt",
        "burn" to "börn", "burnt" to "börnt", "burned" to "börnd",
        "buy" to "bay", "bought" to "bot",
        "catch" to "kech", "caught" to "kot",
        "choose" to "chuz", "chose" to "chouz", "chosen" to "chouzn",
        "come" to "kam", "came" to "keym",
        "cost" to "kost",
        "cut" to "kat",
        "deal" to "dil", "dealt" to "delt",
        "dig" to "dig", "dug" to "dag",
        "do" to "du", "did" to "did", "done" to "dan",
        "draw" to "dro", "drew" to "dru", "drawn" to "dron",
        "dream" to "drim", "dreamt" to "dremt", "dreamed" to "drimd",
        "drink" to "drink", "drank" to "drenk", "drunk" to "drank",
        "drive" to "drayv", "drove" to "drouv", "driven" to "drivn",
        "eat" to "it", "ate" to "eyt", "eaten" to "itn",
        "fall" to "fol", "fell" to "fel", "fallen" to "folen",
        "feed" to "fid", "fed" to "fed",
        "feel" to "fil", "felt" to "felt",
        "fight" to "fayt", "fought" to "fot",
        "find" to "faynd", "found" to "faund",
        "fly" to "flay", "flew" to "flu", "flown" to "floun",
        "forbid" to "forbid", "forbade" to "forbed", "forbidden" to "forbidn",
        "forget" to "forget", "forgot" to "forgot", "forgotten" to "forgotn",
        "forgive" to "forgiv", "forgave" to "forgeyv", "forgiven" to "forgivn",
        "freeze" to "friz", "froze" to "frouz", "frozen" to "frouzn",
        "get" to "get", "got" to "got", "gotten" to "gotn",
        "give" to "giv", "gave" to "geyv", "given" to "givn",
        "go" to "gou", "went" to "vent", "gone" to "gon",
        "grow" to "grou", "grew" to "gru", "grown" to "groun",
        "hang" to "heng", "hung" to "hang",
        "have" to "hev", "had" to "hed",
        "hear" to "hir", "heard" to "hörd",
        "hide" to "hayd", "hid" to "hid", "hidden" to "hidn",
        "hit" to "hit",
        "hold" to "hould", "held" to "held",
        "hurt" to "hört",
        "keep" to "kip", "kept" to "kept",
        "know" to "nou", "knew" to "nyu", "known" to "noun",
        "lay" to "ley", "laid" to "leyd",
        "lead" to "lid", "led" to "led",
        "learn" to "lörn", "learnt" to "lörnt", "learned" to "lörnd",
        "leave" to "liv", "left" to "left",
        "lend" to "lend", "lent" to "lent",
        "let" to "let",
        "lie" to "lay", "lain" to "leyn",
        "light" to "layt", "lit" to "lit",
        "lose" to "luz", "lost" to "lost",
        "make" to "meyk", "made" to "meyd",
        "mean" to "min", "meant" to "ment",
        "meet" to "mit", "met" to "met",
        "pay" to "pey", "paid" to "peyd",
        "put" to "put",
        "quit" to "kvit",
        "read" to "red", // V1 uchun alohida: rid (pronOf ichida)
        "ride" to "rayd", "rode" to "roud", "ridden" to "ridn",
        "ring" to "ring", "rang" to "reng", "rung" to "rang",
        "rise" to "rayz", "rose" to "rouz", "risen" to "rizn",
        "run" to "ran", "ran" to "ren",
        "say" to "sey", "said" to "sed",
        "see" to "si", "saw" to "so", "seen" to "sin",
        "seek" to "sik", "sought" to "sot",
        "sell" to "sel", "sold" to "sould",
        "send" to "send", "sent" to "sent",
        "set" to "set",
        "shake" to "sheyk", "shook" to "shuk", "shaken" to "sheykn",
        "shine" to "shayn", "shone" to "shon",
        "shoot" to "shut", "shot" to "shot",
        "show" to "shou", "showed" to "shoud", "shown" to "shoun",
        "shrink" to "shrink", "shrank" to "shrenk", "shrunk" to "shrank",
        "shut" to "shat",
        "sing" to "sing", "sang" to "seng", "sung" to "sang",
        "sink" to "sink", "sank" to "senk", "sunk" to "sank",
        "sit" to "sit", "sat" to "set",
        "sleep" to "slip", "slept" to "slept",
        "slide" to "slayd", "slid" to "slid",
        "speak" to "spik", "spoke" to "spouk", "spoken" to "spoukn",
        "spend" to "spend", "spent" to "spent",
        "spread" to "spred",
        "stand" to "stend", "stood" to "stud",
        "steal" to "stil", "stole" to "stoul", "stolen" to "stouln",
        "stick" to "stik", "stuck" to "stak",
        "strike" to "strayk", "struck" to "strak",
        "swear" to "sver", "swore" to "svor", "sworn" to "svorn",
        "sweep" to "svip", "swept" to "svept",
        "swim" to "svim", "swam" to "svem", "swum" to "svam",
        "take" to "teyk", "took" to "tuk", "taken" to "teykn",
        "teach" to "tich", "taught" to "tot",
        "tear" to "ter", "tore" to "tor", "torn" to "torn",
        "tell" to "tel", "told" to "tould",
        "think" to "θink", "thought" to "θot",
        "throw" to "θrou", "threw" to "θru", "thrown" to "θroun",
        "understand" to "andestend", "understood" to "andestud",
        "wake" to "veyk", "woke" to "vouk", "woken" to "voukn",
        "wear" to "ver", "wore" to "vor", "worn" to "vorn",
        "win" to "vin", "won" to "van",
        "write" to "rayt", "wrote" to "rout", "written" to "ritn"
    )

    /** Qo'shilgan "soxta" (chalg'ituvchi) -ed shakllar: [IPA, o'zbekcha o'qilishi] */
    private val extraUz = HashMap<String, String>()
    private val extraIpa = HashMap<String, String>()

    private fun uz(word: String, form: Int): String {
        val w = word.trim().lowercase()
        if (w == "read" && form == 1) return "rid"
        return map[w] ?: extraUz[w] ?: ""
    }

    private fun ipa(word: String, form: Int): String {
        val w = word.trim().lowercase()
        if (w == "read" && form == 1) return "riːd"
        return Ipa.map[w] ?: extraIpa[w] ?: ""
    }

    /** Faqat o'zbekcha o'qilishi (masalan "vent"). "was/were" -> "voz / vör". */
    fun uzOf(word: String, form: Int): String {
        val p = word.split("/").map { uz(it, form) }
        return if (p.any { it.isEmpty() }) "" else p.joinToString(" / ")
    }

    /** Faqat IPA (masalan "went"). */
    fun ipaOf(word: String, form: Int): String {
        val p = word.split("/").map { ipa(it, form) }
        return if (p.any { it.isEmpty() }) "" else p.joinToString(" / ")
    }

    /**
     * Ko'rsatish uchun: "/ɡəʊ/ (gou)" — avval xalqaro transkripsiya, qavsda o'zbekcha o'qilishi.
     * form: 1=V1, 2=V2, 3=V3 ("read" uchun muhim). Topilmasa bo'sh qator.
     */
    fun br(word: String, form: Int): String {
        val u = uzOf(word, form)
        if (u.isEmpty()) return ""
        val i = ipaOf(word, form)
        return if (i.isEmpty()) "($u)" else "/$i/ ($u)"
    }

    /** Oddiy (to'g'ri) -ed shakl hosil qiladi va talaffuzini eslab qoladi. */
    fun regular(v1: String): String {
        val w = when {
            v1.endsWith("e") -> v1 + "d"
            v1.length > 1 && v1.endsWith("y") && v1[v1.length - 2] !in "aeiou" -> v1.dropLast(1) + "ied"
            else -> v1 + "ed"
        }
        val bu = uz(v1, 1)
        val bi = ipa(v1, 1).replace("ˈ", "").replace("ˌ", "")
        if (bu.isNotEmpty() && w !in map) {
            val l = bu.last()
            extraUz[w] = bu + when {
                l == 't' || l == 'd' -> "id"
                l in "pkfsθh" -> "t"
                else -> "d"
            }
            if (bi.isNotEmpty()) {
                val c = bi.last()
                extraIpa[w] = bi + when {
                    c == 't' || c == 'd' -> "ɪd"
                    c in "pkfsʃθ" -> "t"
                    else -> "d"
                }
            }
        }
        return w
    }
}
