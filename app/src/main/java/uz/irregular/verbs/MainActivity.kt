package uz.irregular.verbs

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {

    // Ranglar
    private val cBg = Color.parseColor("#0F172A")
    private val cCard = Color.parseColor("#1E293B")
    private val cLine = Color.parseColor("#334155")
    private val cAccent = Color.parseColor("#38BDF8")
    private val cGreen = Color.parseColor("#16A34A")
    private val cRed = Color.parseColor("#DC2626")
    private val cText = Color.parseColor("#F8FAFC")
    private val cMuted = Color.parseColor("#94A3B8")

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var prefs: SharedPreferences
    private var count = 20
    private var onMenu = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = cBg
        window.navigationBarColor = cBg
        prefs = getSharedPreferences("verbs", Context.MODE_PRIVATE)
        count = prefs.getInt("count", 20)
        Words.load(this)
        Grammar.load(this)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale.US)
                ttsOk = r != null && r != TextToSpeech.LANG_MISSING_DATA &&
                        r != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
        showMenu()
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }

    // ---------- Ovoz va talaffuz ----------

    private var tts: TextToSpeech? = null
    private var ttsOk = false

    private fun say(text: String) {
        if (!ttsOk) {
            Toast.makeText(
                this,
                "Ovoz ishlamayapti: telefon sozlamalarida inglizcha matndan nutq (Google TTS) ni yoqing",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        tts?.speak(text.replace("/", ", "), TextToSpeech.QUEUE_FLUSH, null, "v")
    }

    private fun sayVerb(v: Verb) = say("${v.v1}, ${v.v2}, ${v.v3}")

    private fun disp(s: String) = s.replace("/", " / ")

    /** Uch qator: so'z + talaffuzi (IPA va o'zbekcha o'qilishi) */
    private fun triple(v: Verb): String =
        "${v.v1}  ${Pron.br(v.v1, 1)}\n${disp(v.v2)}  ${Pron.br(v.v2, 2)}\n${disp(v.v3)}  ${Pron.br(v.v3, 3)}"

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (onMenu) super.onBackPressed() else (backAction ?: { showMenu() })()
    }

    /** "Orqaga" tugmasi bosilganda qaysi ekranga qaytish (null = bosh menyu) */
    private var backAction: (() -> Unit)? = null

    // ---------- Yordamchi funksiyalar ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(fill: Int, radius: Int = 16, stroke: Int? = null): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(fill)
        d.cornerRadius = dp(radius).toFloat()
        if (stroke != null) d.setStroke(dp(1), stroke)
        return d
    }

    private fun tv(
        s: String,
        size: Float,
        color: Int = cText,
        bold: Boolean = false,
        center: Boolean = false
    ): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        if (center) t.gravity = Gravity.CENTER
        return t
    }

    private fun lp(top: Int = 0, h: Int = WRAP): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(MATCH, h)
        p.topMargin = dp(top)
        return p
    }

    private fun box(click: (() -> Unit)? = null): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(dp(16), dp(14), dp(16), dp(14))
        l.background = rounded(cCard, 16, cLine)
        if (click != null) {
            l.isClickable = true
            l.setOnClickListener { click() }
        }
        return l
    }

    private fun btn(label: String, fill: Int, color: Int = Color.WHITE, size: Float = 16f): Button {
        val b = Button(this)
        b.text = label
        b.isAllCaps = false
        b.textSize = size
        b.setTextColor(color)
        b.background = rounded(fill, 14)
        b.stateListAnimator = null
        b.minHeight = dp(52)
        b.minimumHeight = dp(52)
        return b
    }

    private fun page(col: LinearLayout): ScrollView {
        col.setPadding(dp(18), dp(22), dp(18), dp(28))
        val s = ScrollView(this)
        s.setBackgroundColor(cBg)
        s.isFillViewport = true
        s.addView(col)
        return s
    }

    private fun vertical(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        return l
    }

    // ---------- Menyu ----------

    private fun showMenu() {
        onMenu = true
        backAction = null
        val col = vertical()
        col.addView(tv("Irregular Verbs", 30f, cAccent, true))
        col.addView(tv("Noto'g'ri fe'llar testi · ${Verbs.all.size} ta fe'l", 14f, cMuted), lp(4))

        col.addView(tv("Savollar soni", 13f, cMuted), lp(22))
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (n in listOf(10, 20, 30)) {
            val sel = n == count
            val b = btn("$n", if (sel) cAccent else cCard, if (sel) cBg else cText, 17f)
            b.setOnClickListener {
                count = n
                prefs.edit().putInt("count", n).apply()
                showMenu()
            }
            val p = LinearLayout.LayoutParams(0, dp(48), 1f)
            p.rightMargin = dp(8)
            row.addView(b, p)
        }
        col.addView(row, lp(8))

        col.addView(tv("Test turlari", 13f, cMuted), lp(22))
        val wrongCount = prefs.getStringSet("wrong", emptySet())!!.size
        for (m in Mode.values()) {
            val c = box { startQuiz(m) }
            c.addView(tv(m.title, 17f, cText, true))
            var d = m.desc
            if (m == Mode.MISTAKES) d = "Xato qilgan fe'llaringiz: $wrongCount ta"
            c.addView(tv(d, 13f, cMuted), lp(2))
            val best = prefs.getInt("best_${m.name}", -1)
            if (best >= 0) c.addView(tv("Eng yaxshi natija: $best%", 12f, cAccent), lp(4))
            col.addView(c, lp(10))
        }

        val gc = box { showGrammarMenu() }
        gc.addView(tv("Grammatika testlari (Round-Up 2)", 17f, cText, true))
        gc.addView(tv("22 ta mavzu: qisqa qoida, test va takrorlash", 13f, cMuted), lp(2))
        col.addView(gc, lp(18))

        val wc = box { showWordMenu() }
        wc.addView(tv("So'zlar testi (Word List)", 17f, cText, true))
        wc.addView(
            tv("Round Up 2 lug'ati: A–Z harflar bo'yicha, ${Words.all.size} ta so'z, talaffuz bilan", 13f, cMuted),
            lp(2)
        )
        col.addView(wc, lp(10))

        val list = box { showList() }
        list.addView(tv("Fe'llar ro'yxati", 17f, cText, true))
        list.addView(tv("V1 · V2 · V3 jadvali, talaffuz, ovoz va qidiruv", 13f, cMuted), lp(2))
        col.addView(list, lp(10))

        val help = box { showHelp() }
        help.addView(tv("Talaffuz qo'llanmasi", 17f, cText, true))
        help.addView(tv("Belgilar qanday o'qilishi", 13f, cMuted), lp(2))
        col.addView(help, lp(10))

        setContentView(page(col))
    }

    // ---------- Test ----------

    private fun startQuiz(m: Mode) {
        val pool: List<Verb>
        if (m == Mode.MISTAKES) {
            val w = prefs.getStringSet("wrong", emptySet())!!
            pool = Verbs.all.filter { it.v1 in w }
            if (pool.isEmpty()) {
                Toast.makeText(this, "Hozircha xato yo'q — avval boshqa test yeching!", Toast.LENGTH_LONG).show()
                return
            }
        } else {
            pool = Verbs.all
        }
        val qs = Quiz.generate(m, count, pool)
        showQuestion(m, qs, 0, 0, mutableListOf())
    }

    private fun showQuestion(m: Mode, qs: List<Question>, i: Int, score: Int, wrong: MutableList<Question>) {
        onMenu = false
        val q = qs[i]
        var answered = false
        var now = score

        val col = vertical()

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.addView(tv("${i + 1} / ${qs.size}", 14f, cMuted), LinearLayout.LayoutParams(0, WRAP, 1f))
        head.addView(tv("✔ $score", 14f, cAccent, true))
        col.addView(head, lp())

        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        bar.max = qs.size
        bar.progress = i
        col.addView(bar, lp(8, dp(8)))

        val pc = box()
        pc.gravity = Gravity.CENTER_HORIZONTAL
        pc.addView(tv(q.kind, 13f, cAccent, false, true), lp())
        pc.addView(tv(q.prompt, 28f, cText, true, true), lp(12))
        if (q.promptPron.isNotEmpty()) pc.addView(tv(q.promptPron, 17f, cAccent, false, true), lp(4))
        if (q.hint.isNotEmpty()) pc.addView(tv(q.hint, 15f, cMuted, false, true), lp(6))
        val speak = tv("🔊 Eshitish", 15f, cAccent, true, true)
        speak.setPadding(dp(12), dp(10), dp(12), dp(4))
        pc.addView(speak, lp(6))
        col.addView(pc, lp(18))

        val fb = tv("", 16f, cText, true, true)
        fb.visibility = View.GONE
        val detail = tv("", 14f, cMuted, false, false)
        detail.visibility = View.GONE
        detail.setPadding(dp(8), dp(10), dp(8), dp(2))
        speak.setOnClickListener {
            if (answered) sayVerb(q.verb)
            else if (q.promptPron.isNotEmpty()) say(q.verb.v1)
            else Toast.makeText(this, "Javob bergach eshitasiz", Toast.LENGTH_SHORT).show()
        }
        val next = btn(if (i + 1 < qs.size) "Keyingisi →" else "Natijani ko'rish", cAccent, cBg, 17f)
        next.visibility = View.GONE
        next.setOnClickListener {
            if (i + 1 < qs.size) showQuestion(m, qs, i + 1, now, wrong)
            else showResult(m, qs.size, now, wrong)
        }

        fun afterAnswer(ok: Boolean) {
            answered = true
            if (ok) now++ else wrong.add(q)
            val set = prefs.getStringSet("wrong", emptySet())!!.toMutableSet()
            if (ok) {
                if (m == Mode.MISTAKES) set.remove(q.verb.v1)
            } else {
                set.add(q.verb.v1)
            }
            prefs.edit().putStringSet("wrong", set).apply()
            val cp = if (q.correctPron.isEmpty()) "" else "\n${q.correctPron}"
            fb.text = if (ok) "To'g'ri! ✓   ${q.correct}$cp" else "Xato ✗   To'g'ri javob: ${q.correct}$cp"
            fb.setTextColor(if (ok) Color.parseColor("#4ADE80") else Color.parseColor("#F87171"))
            fb.visibility = View.VISIBLE
            detail.text = triple(q.verb)
            detail.visibility = View.VISIBLE
            sayVerb(q.verb)
            next.visibility = View.VISIBLE
        }

        if (q.options.isNotEmpty()) {
            // Variantli savol
            val bs = ArrayList<Button>()
            for ((oi, o) in q.options.withIndex()) {
                val op = q.optionPron.getOrNull(oi) ?: ""
                val b = btn(if (op.isEmpty()) o else "$o\n$op", cCard, cText, 18f)
                b.background = rounded(cCard, 14, cLine)
                bs.add(b)
                b.setOnClickListener {
                    if (answered) return@setOnClickListener
                    val ok = q.check(listOf(o))
                    for (k in q.options.indices) {
                        if (q.options[k] == q.correct) bs[k].background = rounded(cGreen, 14)
                    }
                    if (!ok) b.background = rounded(cRed, 14)
                    afterAnswer(ok)
                }
                col.addView(b, lp(10))
            }
        } else {
            // Yoziladigan savol
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            val fields = ArrayList<EditText>()
            val check = btn("Tekshirish", cAccent, cBg, 17f)

            fun doCheck() {
                if (answered) return
                val inp = fields.map { it.text.toString().trim().lowercase() }
                if (inp.any { it.isEmpty() }) {
                    Toast.makeText(this, "Javobni yozing", Toast.LENGTH_SHORT).show()
                    return
                }
                fields.forEach { it.isEnabled = false }
                imm.hideSoftInputFromWindow(col.windowToken, 0)
                check.visibility = View.GONE
                afterAnswer(q.check(inp))
            }

            q.labels.forEachIndexed { idx, lab ->
                val e = EditText(this)
                e.hint = lab
                e.setHintTextColor(cMuted)
                e.setTextColor(cText)
                e.textSize = 20f
                e.background = rounded(cCard, 14, cLine)
                e.setPadding(dp(16), dp(12), dp(16), dp(12))
                e.setSingleLine(true)
                e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                val last = idx == q.labels.size - 1
                e.imeOptions = if (last) EditorInfo.IME_ACTION_DONE else EditorInfo.IME_ACTION_NEXT
                if (last) {
                    e.setOnEditorActionListener { _, _, _ ->
                        doCheck()
                        true
                    }
                }
                fields.add(e)
                col.addView(e, lp(12))
            }
            check.setOnClickListener { doCheck() }
            col.addView(check, lp(14))

            fields[0].requestFocus()
            fields[0].postDelayed({
                imm.showSoftInput(fields[0], InputMethodManager.SHOW_IMPLICIT)
            }, 250)
        }

        col.addView(fb, lp(18))
        col.addView(detail, lp(6))
        col.addView(next, lp(12))

        setContentView(page(col))
    }

    // ---------- Natija ----------

    private fun showResult(m: Mode, total: Int, score: Int, wrong: List<Question>) {
        onMenu = false
        val pct = score * 100 / total
        val key = "best_${m.name}"
        if (pct > prefs.getInt(key, -1)) prefs.edit().putInt(key, pct).apply()

        val msg = when {
            pct >= 90 -> "Ajoyib! 🏆"
            pct >= 70 -> "Yaxshi! 👍"
            pct >= 50 -> "Yomon emas, davom eting 💪"
            else -> "Ko'proq mashq qiling 📚"
        }

        val col = vertical()
        col.addView(tv(m.title, 14f, cMuted, false, true), lp())
        col.addView(tv("$pct%", 56f, cAccent, true, true), lp(16))
        col.addView(tv("$score / $total to'g'ri", 18f, cText, false, true), lp(4))
        col.addView(tv(msg, 18f, cText, true, true), lp(8))

        val uniq = wrong.distinctBy { it.verb.v1 }
        if (uniq.isNotEmpty()) {
            col.addView(tv("Xatolar", 13f, cMuted), lp(26))
            val b = box()
            uniq.forEachIndexed { k, q ->
                val v = q.verb
                val r = tv(
                    "${v.v1}  →  ${v.v2.replace("/", " / ")}  →  ${v.v3.replace("/", " / ")}",
                    16f, cText, true
                )
                b.addView(r, lp(if (k == 0) 0 else 14))
                b.addView(tv(v.uz, 12f, cMuted), lp(0))
                b.addView(tv(triple(v), 13f, cAccent), lp(4))
                r.setOnClickListener { sayVerb(v) }
            }
            col.addView(b, lp(8))
        }

        val again = btn("Qayta boshlash", cAccent, cBg, 17f)
        again.setOnClickListener { startQuiz(m) }
        col.addView(again, lp(26))
        val menu = btn("Menyu", cCard, cText, 17f)
        menu.background = rounded(cCard, 14, cLine)
        menu.setOnClickListener { showMenu() }
        col.addView(menu, lp(10))

        setContentView(page(col))
    }

    // ---------- So'zlar testi (Word List) ----------

    private val cEn = Color.parseColor("#EF4444")      // inglizcha so'zlar — qizil
    private val cEnSoft = Color.parseColor("#F87171")  // inglizcha talaffuz — och qizil

    private fun letterTitle(key: String) = when (key) {
        "*" -> "Hamma harflar (aralash)"
        "!" -> "Xato so'zlar"
        else -> "$key harfi"
    }

    private fun showWordMenu() {
        onMenu = false
        backAction = { showMenu() }
        val col = vertical()
        val back = tv("← Menyu", 15f, cAccent, true)
        back.setOnClickListener { showMenu() }
        col.addView(back, lp())
        col.addView(tv("So'zlar testi", 26f, cText, true), lp(10))
        col.addView(
            tv("Word List · ${Words.all.size} ta so'z. Inglizcha so'zlar qizil rangda.", 13f, cMuted),
            lp(4)
        )
        if (Words.all.isEmpty()) {
            col.addView(tv("So'zlar fayli (assets/words.txt) topilmadi.", 15f, cRed), lp(20))
            setContentView(page(col))
            return
        }

        col.addView(tv("Savol turi", 13f, cMuted), lp(20))
        val types = listOf("Aralash", "EN→UZ", "UZ→EN", "Yozish")
        val cur = prefs.getInt("wtype", 0)
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        types.forEachIndexed { idx, name ->
            val sel = idx == cur
            val b = btn(name, if (sel) cAccent else cCard, if (sel) cBg else cText, 13f)
            b.setOnClickListener {
                prefs.edit().putInt("wtype", idx).apply()
                showWordMenu()
            }
            val p = LinearLayout.LayoutParams(0, dp(44), 1f)
            p.rightMargin = dp(6)
            row.addView(b, p)
        }
        col.addView(row, lp(8))

        col.addView(tv("Harfni tanlang (ostida so'zlar soni)", 13f, cMuted), lp(20))
        val letters = Words.all.map { it.letter }.distinct()
        letters.chunked(5).forEach { chunk ->
            val r = LinearLayout(this)
            r.orientation = LinearLayout.HORIZONTAL
            for (L in chunk) {
                val n = Words.all.count { it.letter == L }
                val best = prefs.getInt("wbest_$L", -1)
                val b = btn("$L\n$n", cCard, cText, 17f)
                b.background = rounded(cCard, 14, if (best >= 90) cGreen else cLine)
                b.setOnClickListener { startWordQuiz(L) }
                val p = LinearLayout.LayoutParams(0, dp(66), 1f)
                p.rightMargin = dp(6)
                r.addView(b, p)
            }
            for (k in chunk.size until 5) {
                val p = LinearLayout.LayoutParams(0, dp(66), 1f)
                p.rightMargin = dp(6)
                r.addView(View(this), p)
            }
            col.addView(r, lp(6))
        }

        val allCard = box { startWordQuiz("*") }
        allCard.addView(tv("Hamma harflar (aralash)", 17f, cText, true))
        allCard.addView(tv("Tasodifiy $count ta so'z", 13f, cMuted), lp(2))
        col.addView(allCard, lp(18))

        val wn = prefs.getStringSet("wwrong", emptySet())!!.size
        val wrongCard = box { startWordQuiz("!") }
        wrongCard.addView(tv("Xato so'zlar", 17f, cText, true))
        wrongCard.addView(tv("Oldin xato qilgan so'zlaringiz: $wn ta", 13f, cMuted), lp(2))
        col.addView(wrongCard, lp(10))

        setContentView(page(col))
    }

    private fun startWordQuiz(key: String) {
        val all = Words.all
        val pool: List<Word> = when (key) {
            "*" -> all.shuffled().take(count)
            "!" -> {
                val w = prefs.getStringSet("wwrong", emptySet())!!
                all.filter { it.en in w }.shuffled()
            }
            else -> all.filter { it.letter == key }.shuffled()
        }
        if (pool.isEmpty()) {
            Toast.makeText(this, "Hozircha xato so'z yo'q — avval harf testini yeching!", Toast.LENGTH_LONG).show()
            return
        }
        val t = prefs.getInt("wtype", 0)
        val qs = pool.map { Words.make(it, if (t == 0) (0..2).random() else t - 1, all) }
        showWordQuestion(key, qs, 0, 0, mutableListOf())
    }

    private fun showWordQuestion(key: String, qs: List<WQuestion>, i: Int, score: Int, wrong: MutableList<Word>) {
        onMenu = false
        backAction = { showWordMenu() }
        val q = qs[i]
        var answered = false
        var now = score

        val col = vertical()

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.addView(
            tv("${letterTitle(key)} · ${i + 1} / ${qs.size}", 14f, cMuted),
            LinearLayout.LayoutParams(0, WRAP, 1f)
        )
        head.addView(tv("✔ $score", 14f, cAccent, true))
        col.addView(head, lp())

        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        bar.max = qs.size
        bar.progress = i
        col.addView(bar, lp(8, dp(8)))

        val pc = box()
        pc.gravity = Gravity.CENTER_HORIZONTAL
        pc.addView(tv(q.title, 13f, cAccent, false, true), lp())
        if (q.kind == 0) {
            pc.addView(tv(q.prompt, 32f, cEn, true, true), lp(12))
            pc.addView(tv(q.promptPron, 17f, cEnSoft, false, true), lp(4))
        } else {
            pc.addView(tv(q.prompt, 26f, cText, true, true), lp(12))
        }
        val speak = tv("🔊 Eshitish", 15f, cAccent, true, true)
        speak.setPadding(dp(12), dp(10), dp(12), dp(4))
        pc.addView(speak, lp(6))
        col.addView(pc, lp(18))

        val fb = tv("", 16f, cText, true, true)
        fb.visibility = View.GONE
        val dEn = tv(q.w.en, 22f, cEn, true, true)
        val dPr = tv(q.w.pron(), 16f, cEnSoft, false, true)
        val dUz = tv(q.w.uz, 14f, cMuted, false, true)
        val dBox = vertical()
        dBox.addView(dEn)
        dBox.addView(dPr, lp(2))
        dBox.addView(dUz, lp(2))
        dBox.visibility = View.GONE

        speak.setOnClickListener {
            if (q.kind == 0 || answered) say(q.w.en)
            else Toast.makeText(this, "Javob bergach eshitasiz", Toast.LENGTH_SHORT).show()
        }

        val next = btn(if (i + 1 < qs.size) "Keyingisi →" else "Natijani ko'rish", cAccent, cBg, 17f)
        next.visibility = View.GONE
        next.setOnClickListener {
            if (i + 1 < qs.size) showWordQuestion(key, qs, i + 1, now, wrong)
            else showWordResult(key, qs.size, now, wrong)
        }

        fun afterAnswer(ok: Boolean) {
            answered = true
            if (ok) now++ else wrong.add(q.w)
            val set = prefs.getStringSet("wwrong", emptySet())!!.toMutableSet()
            if (ok) {
                if (key == "!") set.remove(q.w.en)
            } else {
                set.add(q.w.en)
            }
            prefs.edit().putStringSet("wwrong", set).apply()
            fb.text = when {
                ok -> "To'g'ri! ✓"
                q.kind == 0 -> "Xato ✗   To'g'ri javob: ${q.correct}"
                else -> "Xato ✗"
            }
            fb.setTextColor(if (ok) Color.parseColor("#4ADE80") else Color.parseColor("#F87171"))
            fb.visibility = View.VISIBLE
            dBox.visibility = View.VISIBLE
            next.visibility = View.VISIBLE
            say(q.w.en)
        }

        if (q.options.isNotEmpty()) {
            val bs = ArrayList<Button>()
            for ((oi, o) in q.options.withIndex()) {
                val op = q.optionPron.getOrNull(oi) ?: ""
                val b = btn(if (op.isEmpty()) o else "$o\n$op", cCard, if (q.optionsEn) cEn else cText, 18f)
                b.background = rounded(cCard, 14, cLine)
                bs.add(b)
                b.setOnClickListener {
                    if (answered) return@setOnClickListener
                    val ok = q.check(o)
                    for (k in q.options.indices) {
                        if (q.options[k] == q.correct) {
                            bs[k].background = rounded(cGreen, 14)
                            bs[k].setTextColor(Color.WHITE)
                        }
                    }
                    if (!ok) {
                        b.background = rounded(cRed, 14)
                        b.setTextColor(Color.WHITE)
                    }
                    afterAnswer(ok)
                }
                col.addView(b, lp(10))
            }
        } else {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            val e = EditText(this)
            e.hint = "Inglizcha so'z"
            e.setHintTextColor(cMuted)
            e.setTextColor(cEn)
            e.textSize = 22f
            e.background = rounded(cCard, 14, cLine)
            e.setPadding(dp(16), dp(12), dp(16), dp(12))
            e.setSingleLine(true)
            e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            e.imeOptions = EditorInfo.IME_ACTION_DONE
            val check = btn("Tekshirish", cAccent, cBg, 17f)

            fun doCheck() {
                if (answered) return
                val s = e.text.toString().trim()
                if (s.isEmpty()) {
                    Toast.makeText(this, "Javobni yozing", Toast.LENGTH_SHORT).show()
                    return
                }
                e.isEnabled = false
                imm.hideSoftInputFromWindow(col.windowToken, 0)
                check.visibility = View.GONE
                afterAnswer(q.check(s))
            }
            e.setOnEditorActionListener { _, _, _ ->
                doCheck()
                true
            }
            check.setOnClickListener { doCheck() }
            col.addView(e, lp(14))
            col.addView(check, lp(14))
            e.requestFocus()
            e.postDelayed({ imm.showSoftInput(e, InputMethodManager.SHOW_IMPLICIT) }, 250)
        }

        col.addView(fb, lp(18))
        col.addView(dBox, lp(8))
        col.addView(next, lp(12))

        setContentView(page(col))
    }

    private fun showWordResult(key: String, total: Int, score: Int, wrong: List<Word>) {
        onMenu = false
        backAction = { showWordMenu() }
        val pct = score * 100 / total
        val bk = "wbest_$key"
        if (pct > prefs.getInt(bk, -1)) prefs.edit().putInt(bk, pct).apply()

        val msg = when {
            pct >= 90 -> "Ajoyib! 🏆"
            pct >= 70 -> "Yaxshi! 👍"
            pct >= 50 -> "Yomon emas, davom eting 💪"
            else -> "Ko'proq mashq qiling 📚"
        }

        val col = vertical()
        col.addView(tv(letterTitle(key), 14f, cMuted, false, true), lp())
        col.addView(tv("$pct%", 56f, cAccent, true, true), lp(16))
        col.addView(tv("$score / $total to'g'ri", 18f, cText, false, true), lp(4))
        col.addView(tv(msg, 18f, cText, true, true), lp(8))

        val uniq = wrong.distinctBy { it.en }
        if (uniq.isNotEmpty()) {
            col.addView(tv("Xatolar (bossangiz ovoz chiqadi)", 13f, cMuted), lp(26))
            val b = box()
            uniq.forEachIndexed { k, w ->
                val item = vertical()
                item.addView(tv(w.en, 18f, cEn, true))
                item.addView(tv(w.pron(), 14f, cEnSoft), lp(1))
                item.addView(tv(w.uz, 13f, cMuted), lp(1))
                item.setOnClickListener { say(w.en) }
                b.addView(item, lp(if (k == 0) 0 else 14))
            }
            col.addView(b, lp(8))
        }

        val again = btn("Qayta boshlash", cAccent, cBg, 17f)
        again.setOnClickListener { startWordQuiz(key) }
        col.addView(again, lp(26))
        val menu = btn("So'zlar menyusi", cCard, cText, 17f)
        menu.background = rounded(cCard, 14, cLine)
        menu.setOnClickListener { showWordMenu() }
        col.addView(menu, lp(10))

        setContentView(page(col))
    }

    // ---------- Grammatika testlari (New Round-Up 2) ----------

    private fun gTitle(key: String) = when {
        key == "*" -> "Hamma mavzular aralash"
        key == "!" -> "Xato savollar"
        key.startsWith("u") -> "${key.substring(1)}-mavzu"
        key.startsWith("m") -> "${key.substring(1)}-mavzular aralash"
        else -> key
    }

    private fun gid(q: GQ) = "${q.unit}#${q.q}"

    private fun showGrammarMenu() {
        onMenu = false
        backAction = { showMenu() }
        val col = vertical()
        val back = tv("← Menyu", 15f, cAccent, true)
        back.setOnClickListener { showMenu() }
        col.addView(back, lp())
        col.addView(tv("Grammatika testlari", 26f, cText, true), lp(10))
        col.addView(
            tv("New Round-Up 2 · ${Grammar.units.size} ta mavzu · ${Grammar.qs.size} ta savol", 13f, cMuted),
            lp(4)
        )
        if (Grammar.qs.isEmpty()) {
            col.addView(tv("Savollar fayli (assets/grammar.txt) topilmadi.", 15f, cRed), lp(20))
            setContentView(page(col))
            return
        }

        col.addView(tv("Takrorlash (eski mavzular tez unutiladi)", 13f, cMuted), lp(20))
        val reps = listOf(
            "m1-7" to "1–7 mavzular aralash",
            "m8-14" to "8–14 mavzular aralash",
            "m15-22" to "15–22 mavzular aralash",
            "*" to "Hamma mavzular aralash"
        )
        for ((k, t) in reps) {
            val c = box { startGrammarQuiz(k) }
            c.addView(tv(t, 17f, cText, true))
            val best = prefs.getInt("gbest_$k", -1)
            c.addView(
                tv(if (best >= 0) "20 ta tasodifiy savol · eng yaxshi: $best%" else "20 ta tasodifiy savol", 13f, cMuted),
                lp(2)
            )
            col.addView(c, lp(8))
        }
        val gn = prefs.getStringSet("gwrong", emptySet())!!.size
        val wrongCard = box { startGrammarQuiz("!") }
        wrongCard.addView(tv("Xato savollar", 17f, cText, true))
        wrongCard.addView(tv("Oldin xato qilgan savollaringiz: $gn ta", 13f, cMuted), lp(2))
        col.addView(wrongCard, lp(8))

        col.addView(tv("Mavzular (qoida + test)", 13f, cMuted), lp(20))
        Grammar.units.forEachIndexed { idx, (en, uz) ->
            val u = idx + 1
            val c = box { showUnitIntro(u) }
            c.addView(tv("$u. $en", 16f, cEn, true))
            c.addView(tv(uz, 13f, cMuted), lp(2))
            val best = prefs.getInt("gbest_u$u", -1)
            val st = when {
                best < 0 -> "Hali yechilmagan"
                best >= 80 -> "✓ $best%"
                else -> "Takrorlash kerak · $best%"
            }
            val sc = when {
                best < 0 -> cMuted
                best >= 80 -> Color.parseColor("#4ADE80")
                else -> Color.parseColor("#FBBF24")
            }
            c.addView(tv(st, 12f, sc), lp(4))
            col.addView(c, lp(8))
        }
        setContentView(page(col))
    }

    private fun showUnitIntro(u: Int) {
        onMenu = false
        backAction = { showGrammarMenu() }
        val (en, uz) = Grammar.units[u - 1]
        val n = Grammar.qs.count { it.unit == u }
        val col = vertical()
        val back = tv("← Mavzular", 15f, cAccent, true)
        back.setOnClickListener { showGrammarMenu() }
        col.addView(back, lp())
        col.addView(tv("$u. $en", 22f, cEn, true), lp(10))
        col.addView(tv(uz, 14f, cMuted), lp(2))
        col.addView(tv("Qisqa qoida", 13f, cMuted), lp(20))
        val b = box()
        b.addView(tv(Grammar.rules[u] ?: "—", 16f, cText))
        col.addView(b, lp(8))
        val start = btn("Testni boshlash ($n ta savol)", cAccent, cBg, 17f)
        start.setOnClickListener { startGrammarQuiz("u$u") }
        col.addView(start, lp(22))
        setContentView(page(col))
    }

    private fun startGrammarQuiz(key: String) {
        val all = Grammar.qs
        val pool: List<GQ> = when {
            key == "*" -> all.shuffled().take(20)
            key == "!" -> {
                val w = prefs.getStringSet("gwrong", emptySet())!!
                all.filter { gid(it) in w }.shuffled()
            }
            key.startsWith("u") -> {
                val u = key.substring(1).toInt()
                all.filter { it.unit == u }.shuffled()
            }
            key.startsWith("m") -> {
                val r = key.substring(1).split("-").map { it.toInt() }
                all.filter { it.unit in r[0]..r[1] }.shuffled().take(20)
            }
            else -> emptyList()
        }
        if (pool.isEmpty()) {
            Toast.makeText(this, "Hozircha xato savol yo'q — avval mavzu testini yeching!", Toast.LENGTH_LONG).show()
            return
        }
        showGrammarQuestion(key, pool, 0, 0, mutableListOf())
    }

    private fun showGrammarQuestion(key: String, qs: List<GQ>, i: Int, score: Int, wrong: MutableList<GQ>) {
        onMenu = false
        backAction = { showGrammarMenu() }
        val q = qs[i]
        var answered = false
        var now = score

        val col = vertical()

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.addView(
            tv("${gTitle(key)} · ${i + 1} / ${qs.size}", 14f, cMuted),
            LinearLayout.LayoutParams(0, WRAP, 1f)
        )
        head.addView(tv("✔ $score", 14f, cAccent, true))
        col.addView(head, lp())

        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        bar.max = qs.size
        bar.progress = i
        col.addView(bar, lp(8, dp(8)))

        val kind = when (q.type) {
            "TY" -> "Yozing"
            "TR" -> "Inglizchasini tanlang"
            else -> "To'g'ri javobni tanlang"
        }
        val pc = box()
        pc.gravity = Gravity.CENTER_HORIZONTAL
        pc.addView(tv("${q.unit}-mavzu · $kind", 13f, cAccent, false, true), lp())
        pc.addView(tv(q.q, 22f, if (q.type == "TR") cText else cEn, true, true), lp(12))
        col.addView(pc, lp(18))

        val first = q.answer.split("/")[0]
        val full = if ("___" in q.q) q.q.replace("___", first) else first

        val fb = tv("", 16f, cText, true, true)
        fb.visibility = View.GONE
        val ex = tv(q.expl, 15f, cText, false, true)
        ex.visibility = View.GONE
        ex.setPadding(dp(8), dp(10), dp(8), dp(2))
        val speak = tv("🔊 To'g'ri javobni eshitish", 15f, cAccent, true, true)
        speak.visibility = View.GONE
        speak.setPadding(dp(12), dp(10), dp(12), dp(4))
        speak.setOnClickListener { say(full) }

        val next = btn(if (i + 1 < qs.size) "Keyingisi →" else "Natijani ko'rish", cAccent, cBg, 17f)
        next.visibility = View.GONE
        next.setOnClickListener {
            if (i + 1 < qs.size) showGrammarQuestion(key, qs, i + 1, now, wrong)
            else showGrammarResult(key, qs.size, now, wrong)
        }

        fun afterAnswer(ok: Boolean) {
            answered = true
            if (ok) now++ else wrong.add(q)
            val set = prefs.getStringSet("gwrong", emptySet())!!.toMutableSet()
            if (ok) {
                if (key == "!") set.remove(gid(q))
            } else {
                set.add(gid(q))
            }
            prefs.edit().putStringSet("gwrong", set).apply()
            fb.text = if (ok) "To'g'ri! ✓" else "Xato ✗   To'g'ri javob: ${q.shownAnswer()}"
            fb.setTextColor(if (ok) Color.parseColor("#4ADE80") else Color.parseColor("#F87171"))
            fb.visibility = View.VISIBLE
            ex.visibility = View.VISIBLE
            speak.visibility = View.VISIBLE
            next.visibility = View.VISIBLE
        }

        if (q.type != "TY") {
            val opts = q.options()
            val bs = ArrayList<Button>()
            for (o in opts) {
                val b = btn(o, cCard, cEn, 17f)
                b.background = rounded(cCard, 14, cLine)
                bs.add(b)
                b.setOnClickListener {
                    if (answered) return@setOnClickListener
                    val ok = o == q.answer
                    for (k in opts.indices) {
                        if (opts[k] == q.answer) {
                            bs[k].background = rounded(cGreen, 14)
                            bs[k].setTextColor(Color.WHITE)
                        }
                    }
                    if (!ok) {
                        b.background = rounded(cRed, 14)
                        b.setTextColor(Color.WHITE)
                    }
                    afterAnswer(ok)
                }
                col.addView(b, lp(10))
            }
        } else {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            val e = EditText(this)
            e.hint = "Javobni yozing"
            e.setHintTextColor(cMuted)
            e.setTextColor(cEn)
            e.textSize = 22f
            e.background = rounded(cCard, 14, cLine)
            e.setPadding(dp(16), dp(12), dp(16), dp(12))
            e.setSingleLine(true)
            e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            e.imeOptions = EditorInfo.IME_ACTION_DONE
            val check = btn("Tekshirish", cAccent, cBg, 17f)

            fun doCheck() {
                if (answered) return
                val s = e.text.toString().trim()
                if (s.isEmpty()) {
                    Toast.makeText(this, "Javobni yozing", Toast.LENGTH_SHORT).show()
                    return
                }
                e.isEnabled = false
                imm.hideSoftInputFromWindow(col.windowToken, 0)
                check.visibility = View.GONE
                afterAnswer(q.check(s))
            }
            e.setOnEditorActionListener { _, _, _ ->
                doCheck()
                true
            }
            check.setOnClickListener { doCheck() }
            col.addView(e, lp(14))
            col.addView(check, lp(14))
            e.requestFocus()
            e.postDelayed({ imm.showSoftInput(e, InputMethodManager.SHOW_IMPLICIT) }, 250)
        }

        col.addView(fb, lp(18))
        col.addView(ex, lp(4))
        col.addView(speak, lp(4))
        col.addView(next, lp(12))

        setContentView(page(col))
    }

    private fun showGrammarResult(key: String, total: Int, score: Int, wrong: List<GQ>) {
        onMenu = false
        backAction = { showGrammarMenu() }
        val pct = score * 100 / total
        val bk = "gbest_$key"
        if (pct > prefs.getInt(bk, -1)) prefs.edit().putInt(bk, pct).apply()

        val msg = when {
            pct >= 90 -> "Ajoyib! 🏆"
            pct >= 70 -> "Yaxshi! 👍"
            pct >= 50 -> "Yomon emas, davom eting 💪"
            else -> "Qoidani qayta o'qib, yana urinib ko'ring 📚"
        }

        val col = vertical()
        col.addView(tv(gTitle(key), 14f, cMuted, false, true), lp())
        col.addView(tv("$pct%", 56f, cAccent, true, true), lp(16))
        col.addView(tv("$score / $total to'g'ri", 18f, cText, false, true), lp(4))
        col.addView(tv(msg, 18f, cText, true, true), lp(8))

        if (wrong.isNotEmpty()) {
            col.addView(tv("Xatolar", 13f, cMuted), lp(26))
            val b = box()
            wrong.distinctBy { gid(it) }.forEachIndexed { k, q ->
                val item = vertical()
                item.addView(tv(q.q, 16f, if (q.type == "TR") cText else cEn, true))
                item.addView(tv("To'g'ri: ${q.shownAnswer()}", 14f, Color.parseColor("#4ADE80")), lp(2))
                item.addView(tv(q.expl, 13f, cMuted), lp(2))
                b.addView(item, lp(if (k == 0) 0 else 14))
            }
            col.addView(b, lp(8))
        }

        val again = btn("Qayta boshlash", cAccent, cBg, 17f)
        again.setOnClickListener { startGrammarQuiz(key) }
        col.addView(again, lp(26))
        val menu = btn("Mavzular", cCard, cText, 17f)
        menu.background = rounded(cCard, 14, cLine)
        menu.setOnClickListener { showGrammarMenu() }
        col.addView(menu, lp(10))

        setContentView(page(col))
    }

    // ---------- Talaffuz qo'llanmasi ----------

    private fun showHelp() {
        onMenu = false
        val col = vertical()
        val back = tv("← Menyu", 15f, cAccent, true)
        back.setOnClickListener { showMenu() }
        col.addView(back, lp())
        col.addView(tv("Talaffuz qo'llanmasi", 24f, cText, true), lp(10))
        col.addView(
            tv(
                "Har bir inglizcha so'z yonida qavs ichida o'zbekcha harflarda o'qilishi yozilgan, masalan go (gou).\n\n" +
                        "Bu taxminiy o'qilish: ingliz tovushlariga eng yaqin o'zbek harflari tanlangan.",
                15f, cMuted
            ), lp(10)
        )

        val b = box()
        val rows = listOf(
            "ey" to "«ey» kabi — make → meyk",
            "ou" to "«o'u» kabi, cho'zib — go → gou",
            "ay" to "«ay» kabi — buy → bay",
            "ö" to "«yo/ö» oralig'idagi cho'ziq tovush — learn → lörn",
            "e" to "«e» va «a» oralig'idagi ochiq tovush — sat → set",
            "θ" to "til uchini tishlar orasiga qo'yib «s» ga o'xshash — think → θink",
            "v" to "inglizcha «w» — lablarni dumaloq qilib: was → voz",
            "a" to "qisqa, «a»ga yaqin — come → kam",
            "🔊" to "telefon ovozi bilan o'qib beradi (savolda va ro'yxatda)"
        )
        rows.forEachIndexed { k, (sym, txt) ->
            val r = LinearLayout(this)
            r.orientation = LinearLayout.HORIZONTAL
            r.addView(tv(sym, 18f, cAccent, true), LinearLayout.LayoutParams(dp(44), WRAP))
            r.addView(tv(txt, 14f, cText), LinearLayout.LayoutParams(0, WRAP, 1f))
            b.addView(r, lp(if (k == 0) 0 else 10))
        }
        col.addView(b, lp(8))

        val menu = btn("Menyu", cCard, cText, 17f)
        menu.background = rounded(cCard, 14, cLine)
        menu.setOnClickListener { showMenu() }
        col.addView(menu, lp(18))
        setContentView(page(col))
    }

    // ---------- Fe'llar ro'yxati ----------

    private fun showList() {
        onMenu = false
        val root = vertical()
        root.setBackgroundColor(cBg)
        root.setPadding(dp(18), dp(22), dp(18), dp(12))

        val back = tv("← Menyu", 15f, cAccent, true)
        back.setOnClickListener { showMenu() }
        root.addView(back, lp())
        root.addView(tv("Fe'llar ro'yxati", 24f, cText, true), lp(10))

        val search = EditText(this)
        search.hint = "Qidirish (inglizcha yoki o'zbekcha)"
        search.setHintTextColor(cMuted)
        search.setTextColor(cText)
        search.textSize = 16f
        search.setSingleLine(true)
        search.background = rounded(cCard, 14, cLine)
        search.setPadding(dp(16), dp(12), dp(16), dp(12))
        root.addView(search, lp(12))

        val listCol = vertical()
        val sv = ScrollView(this)
        sv.addView(listCol)
        val sp = LinearLayout.LayoutParams(MATCH, 0, 1f)
        sp.topMargin = dp(12)
        root.addView(sv, sp)

        fun fill(query: String) {
            listCol.removeAllViews()
            val q = query.trim().lowercase()
            for (v in Verbs.all) {
                if (q.isNotEmpty() && !(v.v1.contains(q) || v.v2.contains(q) || v.v3.contains(q) ||
                            v.uz.lowercase().contains(q))
                ) continue
                val b = box { sayVerb(v) }
                val r = LinearLayout(this)
                r.orientation = LinearLayout.HORIZONTAL
                r.addView(tv(v.v1, 16f, cText, true), LinearLayout.LayoutParams(0, WRAP, 1f))
                r.addView(tv(v.v2.replace("/", " / "), 16f, cAccent, true), LinearLayout.LayoutParams(0, WRAP, 1.2f))
                r.addView(
                    tv(v.v3.replace("/", " / "), 16f, Color.parseColor("#4ADE80"), true),
                    LinearLayout.LayoutParams(0, WRAP, 1.2f)
                )
                b.addView(r, lp())
                b.addView(tv(v.uz + "   🔊", 13f, cMuted), lp(2))
                b.addView(
                    tv(
                        "${Pron.br(v.v1, 1)}\n${Pron.br(v.v2, 2)}\n${Pron.br(v.v3, 3)}",
                        13f, cAccent
                    ), lp(4)
                )
                listCol.addView(b, lp(8))
            }
        }
        fill("")
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                fill(s?.toString() ?: "")
            }
        })

        setContentView(root)
    }
}
