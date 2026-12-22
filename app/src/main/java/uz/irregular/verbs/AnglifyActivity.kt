package uz.irregular.verbs

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

/** Dars yo'li: har dars 10 ta fe'l (2 ta Pack) + tinglash, gap tuzish, speaking. */
class AnglifyActivity : Activity() {

    private class Sentence(val en: String, val answer: String, val uz: String)

    private val bg = Color.parseColor("#F4F6FA")
    private val ink = Color.parseColor("#2B0A4A")
    private val muted = Color.parseColor("#7A7194")
    private val line = Color.parseColor("#D5D8EA")
    private val blue = Color.parseColor("#16A8FF")
    private val blueDark = Color.parseColor("#0A7BF5")
    private val purple = Color.parseColor("#A39DFF")
    private val purpleDark = Color.parseColor("#7671FF")
    private val green = Color.parseColor("#77F28C")
    private val greenDark = Color.parseColor("#1E7A34")
    private val red = Color.parseColor("#E5484D")

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var prefs: SharedPreferences
    private val lessons = Verbs.all.chunked(10)
    private var sentences: Map<String, Sentence> = emptyMap()
    private var back: (() -> Unit)? = null
    private var tts: TextToSpeech? = null
    private var ttsOk = false
    private var speechCb: ((String) -> Unit)? = null

    private val packNames = listOf("Kartochkalar", "Juftlash", "So'zni tanlash", "Tarjimani tanlash", "So'z yig'ish")
    private val extraKeys = listOf("listen", "build", "speak")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        prefs = getSharedPreferences("anglify", Context.MODE_PRIVATE)
        sentences = loadSentences()
        tts = TextToSpeech(this) { s ->
            if (s == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale.US) ?: TextToSpeech.LANG_NOT_SUPPORTED
                ttsOk = r >= TextToSpeech.LANG_AVAILABLE
            }
        }
        showMap()
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        val b = back
        if (b == null) super.onBackPressed() else b()
    }

    private fun loadSentences(): Map<String, Sentence> =
        assets.open("irregular_sentences.txt").bufferedReader().readLines().mapNotNull { l ->
            val p = l.split("|")
            val word = p.getOrNull(1)?.substringAfter('*', "")?.substringBefore('*') ?: ""
            if (p.size < 3 || word.isEmpty()) null
            else p[0] to Sentence(p[1].replace("*", ""), word, p[2])
        }.toMap()

    private fun say(text: String) {
        if (ttsOk) tts?.speak(text.replace("/", ", "), TextToSpeech.QUEUE_FLUSH, null, "a")
        else toast("Ovoz ishlamayapti: telefonda inglizcha Google TTS ni yoqing")
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun forms(v: Verb) = "${v.v1} – ${v.v2} – ${v.v3}"

    // ---------- Ko'rinish yordamchilari ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun shape(fill: Int, radius: Int = 20, stroke: Int? = null): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(fill)
        d.cornerRadius = dp(radius).toFloat()
        if (stroke != null) d.setStroke(dp(2), stroke)
        return d
    }

    /** Pastki "soya"li karta, Anglify uslubida */
    private fun raised(fill: Int, edge: Int, radius: Int = 20): LayerDrawable {
        val d = LayerDrawable(arrayOf(shape(edge, radius), shape(fill, radius, if (fill == Color.WHITE) edge else null)))
        d.setLayerInset(1, 0, 0, 0, dp(5))
        return d
    }

    private fun tv(s: String, size: Float, color: Int = ink, bold: Boolean = true, center: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        if (center) t.gravity = Gravity.CENTER
        return t
    }

    private fun lp(top: Int = 0, h: Int = WRAP, w: Int = MATCH): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h)
        p.topMargin = dp(top)
        return p
    }

    private fun vertical(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun card(fill: Int = Color.WHITE, edge: Int = line, click: (() -> Unit)? = null): LinearLayout {
        val c = vertical()
        c.background = raised(fill, edge)
        c.setPadding(dp(18), dp(16), dp(18), dp(20))
        if (click != null) c.setOnClickListener { click() }
        return c
    }

    private fun button(label: String, fill: Int = blue, edge: Int = blueDark, color: Int = Color.WHITE, click: (TextView) -> Unit): TextView {
        val t = tv(label, 17f, color, true, true)
        t.background = raised(fill, edge, 16)
        t.setPadding(dp(10), dp(13), dp(10), dp(17))
        t.setOnClickListener { click(t) }
        return t
    }

    private fun option(label: String, click: (TextView) -> Unit) = button(label, Color.WHITE, line, ink, click)

    private fun header(title: String, col: LinearLayout, goBack: () -> Unit) {
        back = goBack
        val t = tv("←  $title", 20f)
        t.setPadding(0, dp(6), 0, dp(10))
        t.setOnClickListener { goBack() }
        col.addView(t, lp())
    }

    private fun scroll(col: LinearLayout): ScrollView {
        col.setPadding(dp(18), dp(16), dp(18), dp(28))
        val s = ScrollView(this)
        s.isFillViewport = true
        s.addView(col)
        return s
    }

    private fun show(col: LinearLayout) {
        val s = scroll(col)
        s.setBackgroundColor(bg)
        setContentView(s)
    }

    private fun progressRow(pct: Int): LinearLayout {
        val r = LinearLayout(this)
        r.gravity = Gravity.CENTER_VERTICAL
        val p = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        p.max = 100
        p.progress = pct
        r.addView(p, LinearLayout.LayoutParams(0, dp(12), 1f))
        val t = tv("  $pct%", 15f, Color.parseColor("#FFB300"))
        r.addView(t)
        return r
    }

    // ---------- Natijalar (saqlash) ----------

    private fun best(l: Int, key: String) = prefs.getInt("p_${l}_$key", -1)

    private fun save(l: Int, key: String, pct: Int) {
        if (pct > best(l, key)) prefs.edit().putInt("p_${l}_$key", pct).apply()
    }

    private fun packs(l: Int) = lessons[l].chunked(5)

    private fun allKeys(l: Int) =
        packs(l).indices.flatMap { p -> packNames.indices.map { "k${p}_$it" } } + extraKeys

    private fun lessonPct(l: Int): Int {
        val k = allKeys(l)
        return k.sumOf { maxOf(best(l, it), 0) } / k.size
    }

    // ---------- Dars yo'li ----------

    private inner class Dashes(private val toRight: Boolean) : View(this@AnglifyActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = blue
            style = Paint.Style.STROKE
            strokeWidth = dp(6).toFloat()
            strokeCap = Paint.Cap.ROUND
            pathEffect = DashPathEffect(floatArrayOf(dp(12).toFloat(), dp(14).toFloat()), 0f)
        }

        override fun onDraw(canvas: Canvas) {
            val a = width * (if (toRight) 0.22f else 0.78f)
            val b = width - a
            val path = Path()
            path.moveTo(a, 0f)
            path.cubicTo(a, height * 0.8f, b, height * 0.2f, b, height.toFloat())
            canvas.drawPath(path, paint)
        }
    }

    private fun showMap() {
        val col = vertical()
        header("Dars yo'li", col) { finish() }
        col.addView(tv("${Verbs.all.size} ta noto'g'ri fe'l · ${lessons.size} ta dars", 14f, muted, false), lp())
        val current = lessons.indices.firstOrNull { lessonPct(it) < 100 } ?: -1
        var currentView: View? = null
        for (l in lessons.indices) {
            val left = l % 2 == 0
            if (l > 0) col.addView(Dashes(!left), lp(0, dp(56)))
            val node = tv("${lessonPct(l)}%\n${l + 1}-dars\n${lessons[l].first().v1} … ${lessons[l].last().v1}", 15f, Color.WHITE, true, true)
            node.background = raised(blue, blueDark, 34)
            node.setOnClickListener { showLesson(l) }
            val wrap = vertical()
            wrap.gravity = if (left) Gravity.START else Gravity.END
            if (l == current) {
                val tip = tv("Sizning darsingiz shu yerda", 13f)
                tip.background = shape(Color.WHITE, 10, line)
                tip.setPadding(dp(12), dp(8), dp(12), dp(8))
                wrap.addView(tip, lp(0, WRAP, WRAP))
                currentView = wrap
            }
            wrap.addView(node, lp(6, dp(136), dp(136)))
            col.addView(wrap, lp())
        }
        show(col)
        val target = currentView ?: return
        val scroller = col.parent as ScrollView
        scroller.post { if (current > 1) scroller.scrollTo(0, target.top - dp(80)) }
    }

    private fun showLesson(l: Int) {
        val col = vertical()
        header("${l + 1}-dars", col) { showMap() }

        val hw = card(green, Color.parseColor("#5FD473"))
        hw.addView(tv("Homework   ${lessonPct(l)}%", 28f, Color.parseColor("#0B4D12")))
        col.addView(hw, lp(4))

        packs(l).forEachIndexed { p, verbs ->
            val done = packNames.indices.count { best(l, "k${p}_$it") >= 0 }
            val perfect = packNames.indices.count { best(l, "k${p}_$it") == 100 }
            val pct = packNames.indices.sumOf { maxOf(best(l, "k${p}_$it"), 0) } / packNames.size
            val c = card(purple, purpleDark) { showPack(l, p) }
            c.addView(tv("Pack ${p + 1}      ⭐ $done/5   🪙 $perfect/5", 21f))
            c.addView(tv(verbs.joinToString(", ") { it.v1 }, 14f, ink, false), lp(6))
            c.addView(tv("$pct%      $done / 5", 16f), lp(12))
            col.addView(c, lp(12))
        }

        val info = listOf(
            Triple("listen", "Tinglash", "Audioni tinglang va bo'sh joyni to'ldiring."),
            Triple("build", "Gap tuzing", "Berilgan so'zlardan foydalanib, ingliz tilida to'liq gap tuzing."),
            Triple("speak", "Speaking", "Fe'lning uch shaklini va gapni ovoz chiqarib ayting.")
        )
        for ((key, title, desc) in info) {
            val c = card { startExtra(l, key) }
            c.addView(tv(title, 19f))
            c.addView(tv(desc, 14f, ink, false), lp(4))
            c.addView(progressRow(maxOf(best(l, key), 0)), lp(12))
            col.addView(c, lp(12))
        }
        show(col)
    }

    private fun showPack(l: Int, p: Int) {
        val col = vertical()
        header("Pack ${p + 1}", col) { showLesson(l) }
        val verbs = packs(l)[p]
        packNames.forEachIndexed { e, name ->
            val c = card { startPackExercise(l, p, e) }
            c.addView(tv(name, 19f))
            c.addView(progressRow(maxOf(best(l, "k${p}_$e"), 0)), lp(10))
            col.addView(c, lp(10))
        }
        col.addView(tv("Fe'llar bo'yicha natija", 16f, muted), lp(20))
        for (v in verbs) {
            val c = card()
            val title = tv("▾  ${forms(v)}", 17f)
            c.addView(title)
            val body = vertical()
            body.visibility = View.GONE
            body.addView(tv(v.uz, 16f), lp(8))
            for (e in 1 until packNames.size) {
                val tries = prefs.getInt("t_${v.v1}_$e", 0)
                val mark = when (tries) { 0 -> "—"; 1 -> "✅"; else -> "✅  $tries-urinish" }
                body.addView(tv("${packNames[e]}:  $mark", 14f, if (tries > 1) red else ink, false), lp(6))
            }
            c.addView(body)
            c.setOnClickListener {
                body.visibility = if (body.visibility == View.GONE) View.VISIBLE else View.GONE
            }
            col.addView(c, lp(10))
        }
        show(col)
    }

    // ---------- Mashqlar umumiy qismi ----------

    /** Bitta topshiriq: verb + ekran chizuvchi. Xato qilinsa navbat oxiriga qaytadi. */
    private class Task(val verb: Verb, val draw: (LinearLayout, (Boolean, String) -> Unit) -> Unit) {
        var tries = 0
    }

    private fun run(title: String, tasks: List<Task>, exit: () -> Unit, store: (Task) -> Unit, finishPct: (Int) -> Unit) {
        val queue = ArrayDeque(tasks)
        var firstTryOk = 0
        var solved = 0
        fun next() {
            if (queue.isEmpty()) {
                val pct = firstTryOk * 100 / tasks.size
                finishPct(pct)
                val col = vertical()
                header(title, col, exit)
                col.addView(tv(if (pct == 100) "A'lo! 🎉" else "Mashq tugadi", 34f, ink, true, true), lp(60))
                col.addView(tv("Birinchi urinishda: $firstTryOk / ${tasks.size}  ($pct%)", 18f, muted, true, true), lp(12))
                col.addView(button("Davom etish") { exit() }, lp(32))
                show(col)
                return
            }
            val task = queue.first()
            val col = vertical()
            header(title, col, exit)
            col.addView(progressRow(solved * 100 / tasks.size), lp())
            val sheet = vertical()
            sheet.setPadding(dp(20), dp(16), dp(20), dp(16))
            sheet.visibility = View.GONE
            var answered = false
            task.draw(col) { ok, correct ->
                if (answered) return@draw
                answered = true
                task.tries++
                queue.removeFirst()
                if (ok) {
                    solved++
                    if (task.tries == 1) firstTryOk++
                    store(task)
                } else {
                    queue.addLast(task)
                }
                val tone = if (ok) greenDark else red
                sheet.setBackgroundColor(Color.parseColor(if (ok) "#DCFCE7" else "#FFE4E6"))
                sheet.addView(tv(if (ok) "To'g'ri ✓" else "Xato ✗", 28f, tone))
                if (correct.isNotEmpty()) sheet.addView(tv(correct, 16f), lp(4))
                sheet.addView(button("Davom etish", if (ok) greenDark else red, ink) { next() }, lp(12))
                sheet.visibility = View.VISIBLE
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .hideSoftInputFromWindow(col.windowToken, 0)
            }
            val root = vertical()
            root.setBackgroundColor(bg)
            root.addView(scroll(col), LinearLayout.LayoutParams(MATCH, 0, 1f))
            root.addView(sheet, lp())
            setContentView(root)
        }
        next()
    }

    private fun prompt(col: LinearLayout, label: String, text: String, speak: String? = null) {
        val c = card()
        c.addView(tv(label, 14f, muted, false))
        c.addView(tv(text, 28f), lp(10))
        if (speak != null) {
            c.addView(button("🔊 Eshitish") { say(speak) }, lp(14))
        }
        col.addView(c, lp(16))
    }

    /** Bo'laklardan yig'ish: bosilgan bo'lak javobga o'tadi, qayta bosilsa qaytadi. */
    private fun tiles(col: LinearLayout, pieces: List<String>, answer: List<String>, done: (Boolean, String) -> Unit, correct: String) {
        val chosen = mutableListOf<Int>()
        val shuffled = pieces.shuffled()
        val result = card()
        val pool = vertical()
        var locked = false
        fun redraw() {
            result.removeAllViews()
            pool.removeAllViews()
            if (chosen.isEmpty()) result.addView(tv("…", 20f, muted, false, true))
            val inResult = chosen.toList()
            val rest = shuffled.indices.filter { it !in chosen }
            fun grid(into: LinearLayout, ids: List<Int>, tap: (Int) -> Unit) {
                for (row in ids.chunked(3)) {
                    val r = LinearLayout(this)
                    for (i in row) {
                        val p = LinearLayout.LayoutParams(0, WRAP, 1f)
                        p.setMargins(dp(3), dp(3), dp(3), dp(3))
                        r.addView(option(shuffled[i]) { if (!locked) tap(i) }, p)
                    }
                    into.addView(r, lp())
                }
            }
            grid(result, inResult) { chosen.remove(it); redraw() }
            grid(pool, rest) { chosen.add(it); redraw() }
        }
        redraw()
        col.addView(result, lp(16))
        col.addView(pool, lp(16))
        col.addView(button("Tekshirish") {
            if (chosen.size < answer.size) toast("Avval so'zlarni joylashtiring")
            else {
                locked = true
                done(chosen.map { shuffled[it].lowercase() } == answer.map { it.lowercase() }, correct)
            }
        }, lp(16))
    }

    private fun choice(col: LinearLayout, options: List<String>, right: String, done: (Boolean, String) -> Unit, correct: String) {
        for (o in options.shuffled()) {
            col.addView(option(o) { t ->
                val ok = o == right
                t.background = shape(if (ok) green else Color.parseColor("#FFC9CC"), 16)
                done(ok, correct)
            }, lp(10))
        }
    }

    // ---------- Pack mashqlari ----------

    private fun startPackExercise(l: Int, p: Int, e: Int) {
        val verbs = packs(l)[p]
        val key = "k${p}_$e"
        val exit = { showPack(l, p) }
        when (e) {
            0 -> showCards(l, p, verbs, 0)
            1 -> showMatch(l, p, verbs)
            else -> {
                val tasks = verbs.shuffled().map { v ->
                    Task(v) { col, done ->
                        val others = Verbs.all.filter { it.v1 != v.v1 && it.uz != v.uz }.shuffled().take(3)
                        val answer = "${forms(v)}\n${v.uz}"
                        when (e) {
                            2 -> {
                                prompt(col, "🇺🇿 Inglizchasini tanlang", v.uz)
                                choice(col, others.map { forms(it) } + forms(v), forms(v), done, answer)
                            }
                            3 -> {
                                prompt(col, "🇬🇧 Tarjimasini tanlang", forms(v), forms(v).replace("–", ","))
                                choice(col, others.map { it.uz } + v.uz, v.uz, done, answer)
                            }
                            else -> {
                                prompt(col, "V1 → V2 → V3 tartibida yig'ing", v.uz)
                                val right = listOf(v.v1, v.v2, v.v3)
                                val reg = Pron.regular(v.v1)
                                val extra = listOf(reg, others[0].v2, others[1].v3).filter { it !in right }.take(2)
                                tiles(col, right + extra, right, done, answer)
                            }
                        }
                    }
                }
                run(packNames[e], tasks, exit,
                    { t -> prefs.edit().putInt("t_${t.verb.v1}_$e", t.tries).apply() },
                    { save(l, key, it) })
            }
        }
    }

    private fun showCards(l: Int, p: Int, verbs: List<Verb>, i: Int) {
        val v = verbs[i]
        val col = vertical()
        header("Kartochkalar  ${i + 1}/${verbs.size}", col) { showPack(l, p) }
        val c = card()
        c.addView(tv("🇺🇿", 40f))
        c.addView(tv(v.uz, 30f), lp(16))
        c.addView(tv("${v.v1}  ${Pron.br(v.v1, 1)}\n${v.v2}  ${Pron.br(v.v2, 2)}\n${v.v3}  ${Pron.br(v.v3, 3)}", 24f, blueDark), lp(20))
        sentences[v.v1]?.let { c.addView(tv("${it.en}\n${it.uz}", 15f, muted, false), lp(16)) }
        col.addView(c, lp(16))
        val spoken = "${v.v1}, ${v.v2}, ${v.v3}"
        col.addView(button("🔊 Eshitish") { say(spoken) }, lp(16))
        col.addView(button(if (i + 1 < verbs.size) "Keyingisi →" else "Tugatish") {
            if (i + 1 < verbs.size) showCards(l, p, verbs, i + 1)
            else {
                save(l, "k${p}_0", 100)
                showPack(l, p)
            }
        }, lp(10))
        show(col)
        say(spoken)
    }

    private fun showMatch(l: Int, p: Int, verbs: List<Verb>) {
        val col = vertical()
        header("Juftlash", col) { showPack(l, p) }
        col.addView(tv("O'zbekcha va inglizcha juftini toping", 15f, muted, false), lp())
        var picked: Pair<Verb, TextView>? = null
        var pickedLeft = false
        var mistakes = 0
        var found = 0
        fun tap(v: Verb, t: TextView, left: Boolean) {
            val prev = picked
            if (prev == null || pickedLeft == left) {
                prev?.second?.background = raised(Color.WHITE, line, 16)
                picked = v to t
                pickedLeft = left
                t.background = raised(Color.WHITE, blue, 16)
                return
            }
            picked = null
            if (prev.first == v) {
                for (x in listOf(prev.second, t)) {
                    x.background = shape(green, 16)
                    x.setOnClickListener(null)
                }
                say("${v.v1}, ${v.v2}, ${v.v3}")
                if (++found == verbs.size) {
                    save(l, "k${p}_1", verbs.size * 100 / (verbs.size + mistakes))
                    col.addView(button("Davom etish") { showPack(l, p) }, lp(20))
                }
            } else {
                mistakes++
                prev.second.background = raised(Color.WHITE, line, 16)
                toast("Xato, yana urinib ko'ring")
            }
        }
        val rights = verbs.shuffled()
        verbs.shuffled().forEachIndexed { i, v ->
            val row = LinearLayout(this)
            val w = rights[i]
            val a = option(v.uz) { tap(v, it, true) }
            val b = option("${w.v1}\n${w.v2}\n${w.v3}") { tap(w, it, false) }
            a.gravity = Gravity.CENTER
            val pa = LinearLayout.LayoutParams(0, MATCH, 1f)
            pa.rightMargin = dp(12)
            row.addView(a, pa)
            row.addView(b, LinearLayout.LayoutParams(0, WRAP, 1f))
            col.addView(row, lp(10))
        }
        show(col)
    }

    // ---------- Tinglash, gap tuzish, speaking ----------

    private fun startExtra(l: Int, key: String) {
        val verbs = lessons[l].filter { it.v1 in sentences }.shuffled()
        val tasks = verbs.map { v ->
            val s = sentences.getValue(v.v1)
            Task(v) { col, done ->
                when (key) {
                    "listen" -> listenTask(col, s, done)
                    "build" -> {
                        prompt(col, "🇺🇿 Ingliz tilida gap tuzing", s.uz)
                        val words = s.en.split(" ")
                        tiles(col, words, words, done, s.en)
                    }
                    else -> speakTask(col, v, s, done)
                }
            }
        }
        val title = when (key) { "listen" -> "Tinglash"; "build" -> "Gap tuzing"; else -> "Speaking" }
        run(title, tasks, { showLesson(l) }, { }, { save(l, key, it) })
    }

    private fun listenTask(col: LinearLayout, s: Sentence, done: (Boolean, String) -> Unit) {
        val gap = s.en.replaceFirst(Regex("\\b${Regex.escape(s.answer)}\\b"), "_____")
        prompt(col, "Audioni tinglang va bo'sh joyni to'ldiring", gap, s.en)
        col.addView(tv(s.uz, 15f, muted, false), lp(10))
        val input = EditText(this)
        input.hint = "Eshitgan so'zingiz"
        input.setSingleLine(true)
        input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        input.setTextColor(ink)
        input.setHintTextColor(muted)
        input.background = shape(Color.WHITE, 16, line)
        input.setPadding(dp(16), dp(14), dp(16), dp(14))
        col.addView(input, lp(12))
        col.addView(button("Tekshirish") {
            val x = input.text.toString().trim()
            if (x.isEmpty()) toast("Javobni yozing")
            else {
                input.isEnabled = false
                done(x.equals(s.answer, true), s.en)
            }
        }, lp(12))
        say(s.en)
    }

    private val homophones = mapOf(
        "be" to "bee", "been" to "bean bin", "blew" to "blue", "ate" to "eight", "won" to "one",
        "one" to "won", "threw" to "through", "rode" to "road rowed", "rose" to "rows", "led" to "lead",
        "read" to "red reed", "made" to "maid", "meet" to "meat", "see" to "sea", "seen" to "scene",
        "write" to "right", "hear" to "here", "heard" to "herd", "sent" to "cent scent", "wore" to "war",
        "knew" to "new", "know" to "no", "known" to "none", "sell" to "cell", "sought" to "sort",
        "lain" to "lane", "wear" to "where", "tear" to "tare", "beat" to "beet", "rung" to "wrung"
    )

    private fun heardWord(words: Set<String>, forms: String) = forms.split("/").any { f ->
        val w = f.lowercase()
        w in words || homophones[w]?.split(" ")?.any { it in words } == true
    }

    private fun speakTask(col: LinearLayout, v: Verb, s: Sentence, done: (Boolean, String) -> Unit) {
        val three = v.v1.length % 2 == 0
        if (three) prompt(col, "Uch shaklini ayting: ${v.uz}", forms(v), "${v.v1}, ${v.v2}, ${v.v3}")
        else prompt(col, "Gapni ayting: ${s.uz}", s.en, s.en)
        val heard = tv("", 15f, muted, false, true)
        col.addView(button("🎤 Gapirish") {
            listen { text ->
                val words = text.lowercase().split(Regex("[^a-z']+")).toSet()
                val ok = if (three) listOf(v.v1, v.v2, v.v3).all { heardWord(words, it) }
                else s.en.split(" ").count { heardWord(words, it) } * 10 >= s.en.split(" ").size * 7 &&
                        heardWord(words, s.answer)
                heard.text = "Eshitildi: $text"
                done(ok, "Eshitildi: $text")
            }
        }, lp(16))
        col.addView(heard, lp(8))
        col.addView(option("Hozir gapira olmayman (o'tkazish)") { done(true, "O'tkazib yuborildi") }, lp(12))
    }

    private fun listen(cb: (String) -> Unit) {
        speechCb = cb
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(i, 78)
        } catch (e: Exception) {
            toast("Telefonda ovozni aniqlash topilmadi (Google ilovasi kerak)")
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 78 && resultCode == RESULT_OK) {
            data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { speechCb?.invoke(it) }
        }
    }
}
