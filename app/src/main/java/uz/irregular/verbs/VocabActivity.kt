package uz.irregular.verbs

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

/**
 * Darslar lug'ati. Har dars assets/vocab/darsNN.txt faylida (inglizcha|o'zbekcha),
 * yangi fayl qo'shilsa, ro'yxatda o'zi paydo bo'ladi.
 */
class VocabActivity : Activity() {

    private class Word(val en: String, val uz: String)
    private class Lesson(val id: String, val title: String, val words: List<Word>)
    private class Ex(val icon: String, val name: String, val color: String)

    private val exercises = listOf(
        Ex("🃏", "Kartochkalar", "#8B5CF6"), Ex("🔗", "Juftlash", "#6366F1"),
        Ex("🎯", "Inglizchasini tanlang", "#3B82F6"), Ex("🌍", "Tarjimasini tanlang", "#0EA5E9"),
        Ex("🎧", "Eshitib tanlang", "#14B8A6"), Ex("🧩", "Yig'ish", "#10B981"),
        Ex("✍️", "Eshitib yozing", "#65A30D"), Ex("🎤", "Talaffuz", "#22C55E"),
        Ex("🧠", "Xotira o'yini", "#EC4899"), Ex("⚡", "Chaqmoq raund", "#F59E0B"),
        Ex("🐉", "Ajdaho jangi", "#EF4444")
    )

    /** Ko'rsatilmaydigan mashqlar: kartochkalar (0) va xotira o'yini (8) */
    private val shown = exercises.indices.filter { it != 0 && it != 8 }

    private val ink = Color.parseColor("#2B0A4A")
    private val muted = Color.parseColor("#7A7194")
    private val soft = Color.parseColor("#D5D8EA")
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var prefs: SharedPreferences
    private lateinit var lessons: List<Lesson>
    private val handler = Handler(Looper.getMainLooper())
    private var timer: CountDownTimer? = null
    private var back: (() -> Unit)? = null
    private var tts: TextToSpeech? = null
    private var onHeard: ((String) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#F5F5FD")
        window.navigationBarColor = Color.parseColor("#F5F5FD")
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        prefs = getSharedPreferences("vocab", Context.MODE_PRIVATE)
        lessons = (assets.list("vocab") ?: emptyArray()).sorted().map { file ->
            val words = assets.open("vocab/$file").bufferedReader().readLines().mapNotNull {
                val p = it.split("|")
                if (p.size < 2) null else Word(p[0].trim(), p[1].trim())
            }
            val id = file.removeSuffix(".txt")
            Lesson(id, "${id.filter { it.isDigit() }.toIntOrNull() ?: 0}-dars", words)
        }
        tts = TextToSpeech(this) {
            if (it == TextToSpeech.SUCCESS) {
                tts?.setLanguage(Locale.US)
                tts?.setSpeechRate(0.65f)
            }
        }
        showLessons()
    }

    override fun onDestroy() {
        stop()
        tts?.shutdown()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        val b = back
        if (b == null) super.onBackPressed() else b()
    }

    // ---------- Yordamchilar ----------

    private fun stop() {
        handler.removeCallbacksAndMessages(null)
        timer?.cancel()
        timer = null
    }

    private fun later(ms: Long, f: () -> Unit) = handler.postDelayed({ f() }, ms)

    private fun say(s: String) {
        tts?.speak(s, TextToSpeech.QUEUE_FLUSH, null, "v")
    }

    private fun feedback(ok: Boolean, speech: String) {
        if (ok) Sfx.good() else Sfx.bad()
        if (speech.isNotEmpty()) later(500) { say(speech) }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    /** Solishtirish uchun: kichik harf, tinish belgilarisiz */
    private fun clean(s: String) = s.lowercase().replace("’", "'")
        .replace(Regex("[^a-z' ]"), " ").trim().replace(Regex("\\s+"), " ")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun shape(fill: Int, stroke: Int? = null): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(fill)
        d.cornerRadius = dp(18).toFloat()
        if (stroke != null) d.setStroke(dp(2), stroke)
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

    private fun lp(top: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(MATCH, WRAP)
        p.topMargin = dp(top)
        return p
    }

    private fun cell(height: Int = WRAP): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(0, height, 1f)
        p.setMargins(dp(4), dp(3), dp(4), dp(3))
        return p
    }

    private fun vertical() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun button(label: String, color: String, click: (TextView) -> Unit): TextView {
        val t = tv(label, 17f, Color.WHITE, true, true)
        t.background = shape(Color.parseColor(color))
        t.setPadding(dp(10), dp(15), dp(10), dp(15))
        t.setOnClickListener { click(t) }
        t.pressable()
        return t
    }

    private fun option(label: String, click: (TextView) -> Unit): TextView {
        val t = tv(label, 17f, ink, true, true)
        t.background = shape(Color.WHITE, soft)
        t.setPadding(dp(12), dp(14), dp(12), dp(14))
        t.setOnClickListener { click(t) }
        t.pressable()
        return t
    }

    private fun card(vararg texts: Pair<String, Float>): LinearLayout {
        val c = vertical()
        c.background = shape(Color.WHITE, soft)
        c.setPadding(dp(18), dp(18), dp(18), dp(18))
        texts.forEachIndexed { i, (s, size) -> c.addView(tv(s, size, if (i == 0) ink else muted), lp(if (i == 0) 0 else 10)) }
        return c
    }

    private fun page(title: String, goBack: () -> Unit): LinearLayout {
        stop()
        back = goBack
        val col = vertical()
        col.setPadding(dp(18), dp(16), dp(18), dp(28))
        val h = tv("←  $title", 20f)
        h.setPadding(0, dp(6), 0, dp(10))
        h.setOnClickListener { goBack() }
        col.addView(h, lp())
        return col
    }

    private fun show(col: LinearLayout, confetti: Boolean = false) {
        val s = ScrollView(this)
        s.isFillViewport = true
        s.addView(col)
        val root = FrameLayout(this)
        root.background = Pattern(resources.displayMetrics.density)
        root.addView(s)
        if (confetti) root.addView(Confetti(this))
        setContentView(root)
    }

    private fun input(hint: String): EditText {
        val e = EditText(this)
        e.hint = hint
        e.setSingleLine(true)
        e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        e.setTextColor(ink)
        e.setHintTextColor(muted)
        e.background = shape(Color.WHITE, soft)
        e.setPadding(dp(16), dp(14), dp(16), dp(14))
        return e
    }

    private fun hideKeyboard(v: View) =
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(v.windowToken, 0)

    // ---------- Menyular ----------

    private fun key(l: Lesson, p: Int, e: Int) = "${l.id}_all_$e"

    private fun partPct(l: Lesson, p: Int) = shown.sumOf { prefs.getInt(key(l, p, it), 0) } / shown.size

    private fun parts(l: Lesson) = listOf(l.words)

    private fun showLessons() {
        val col = page("Darslar lug'ati") { finish() }
        back = null
        col.addView(tv("${lessons.size} ta dars · ${lessons.sumOf { it.words.size }} ta so'z va ibora", 14f, muted), lp())
        for (l in lessons) {
            col.addView(button("📘 ${l.title}\n${l.words.size} ta · ${partPct(l, 0)}%", "#7C3AED") { showPart(l, 0) }, lp(12))
        }
        show(col)
    }

    private fun showPart(l: Lesson, p: Int) {
        val col = page("${l.title} · ${l.words.size} ta") { showLessons() }
        var row = LinearLayout(this)
        shown.forEachIndexed { n, e ->
            val ex = exercises[e]
            if (n % 2 == 0) {
                row = LinearLayout(this)
                col.addView(row, lp(4))
            }
            val best = prefs.getInt(key(l, p, e), -1)
            val t = button("${ex.icon}\n${ex.name}\n${if (best < 0) "▶" else "$best%"}", ex.color) { start(l, p, e) }
            t.textSize = 14f
            row.addView(t, cell(MATCH))
        }
        if (shown.size % 2 == 1) row.addView(View(this), cell(1))
        dialog(l)?.let { d ->
            col.addView(tv("💬 Qo'shimcha dialog", 18f), lp(22))
            col.addView(button("📖 ${d.title}\nO'qish va eshitish", "#7C3AED") { showDialog(l, d) }, lp(8))
            dialogModes.forEachIndexed { m, (name, color) ->
                val best = prefs.getInt("dlg_${l.id}_$m", -1)
                col.addView(button("$name\n${if (best < 0) "▶" else "$best%"}", color) { playDialog(l, d, m, 0, 0) }, lp(8))
            }
        }
        col.addView(tv("Barcha so'zlar (bosib eshiting)", 18f), lp(22))
        for (w in l.words) {
            val c = card("🔊 ${w.en}" to 17f, w.uz to 14f)
            c.setOnClickListener { say(w.en) }
            col.addView(c, lp(8))
        }
        show(col)
    }

    // ---------- Dialog ----------

    private class Line(val q: String, val qUz: String, val a: String, val aUz: String)
    private class Dialog(val title: String, val lines: List<Line>)

    private val dialogModes = listOf(
        "🎯 Javobni tanlang" to "#0284C7", "🛎️ Savolni tanlang (siz receptionistsiz)" to "#059669",
        "🧩 Javobni yig'ing" to "#D97706", "🎤 Gapirib javob bering" to "#DC2626"
    )

    /** assets/dialog/darsNN.txt bo'lsa, o'sha darsga dialog qo'shiladi */
    private fun dialog(l: Lesson): Dialog? {
        if ("${l.id}.txt" !in (assets.list("dialog") ?: emptyArray())) return null
        val rows = assets.open("dialog/${l.id}.txt").bufferedReader().readLines()
        val lines = rows.mapNotNull {
            val p = it.split("|")
            if (p.size < 4) null else Line(p[0], p[1], p[2], p[3])
        }
        return Dialog(rows.first().removePrefix("#"), lines)
    }

    /** Telefon raqami bittalab o'qilsin */
    private fun spoken(s: String) =
        s.replace(Regex("\\d{3,}")) { it.value.toList().joinToString(" ") }

    private fun bubble(col: LinearLayout, text: String, uz: String, mine: Boolean) {
        val c = card((if (mine) "🧑 " else "🛎️ ") + text to 17f, uz to 13f)
        if (mine) c.background = shape(Color.parseColor("#DCFCE7"), Color.parseColor("#86EFAC"))
        c.setOnClickListener { say(spoken(text)) }
        val p = lp(8)
        if (mine) p.leftMargin = dp(32) else p.rightMargin = dp(32)
        col.addView(c, p)
    }

    private fun showDialog(l: Lesson, d: Dialog) {
        val col = page(d.title) { showPart(l, 0) }
        col.addView(button("🔊 Hammasini eshitish", "#0284C7") {
            d.lines.flatMap { listOf(it.q, it.a) }.forEachIndexed { i, s ->
                tts?.speak(spoken(s), if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "d$i")
            }
        }, lp())
        for (x in d.lines) {
            bubble(col, x.q, x.qUz, false)
            bubble(col, x.a, x.aUz, true)
        }
        show(col)
    }

    /** 0: javobni tanlash, 1: savolni tanlash, 2: javobni yig'ish, 3: gapirish */
    private fun playDialog(l: Lesson, d: Dialog, mode: Int, i: Int, right: Int) {
        if (i == d.lines.size) {
            val pct = right * 100 / d.lines.size
            val key = "dlg_${l.id}_$mode"
            if (pct > prefs.getInt(key, -1)) prefs.edit().putInt(key, pct).apply()
            val col = page(d.title) { showPart(l, 0) }
            col.addView(tv(if (pct >= 80) "🏆" else "💪", 80f, ink, true, true), lp(30))
            col.addView(tv("$pct%", 40f, ink, true, true), lp(8))
            col.addView(button("Davom etish", "#7C3AED") { showPart(l, 0) }, lp(28))
            col.addView(button("🔁 Yana bir marta", "#64748B") { playDialog(l, d, mode, 0, 0) }, lp(10))
            show(col, pct >= 80)
            if (pct >= 50) Sfx.win()
            return
        }
        val x = d.lines[i]
        val col = page("Dialog  ${i + 1}/${d.lines.size}") { showPart(l, 0) }
        val answer = vertical()
        var done = false
        var missed = false

        fun finish(ok: Boolean) {
            if (done) return
            done = true
            val good = ok && !missed
            val text = if (mode == 1) x.q else x.a
            feedback(ok, spoken(text))
            if (mode == 1) bubble(answer, x.q, x.qUz, false) else bubble(answer, x.a, x.aUz, true)
            answer.addView(button("Davom etish →", if (good) "#15803D" else "#7C3AED") {
                playDialog(l, d, mode, i + 1, right + if (good) 1 else 0)
            }, lp(10))
            val scroll = col.parent as ScrollView
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }

        fun choose(options: List<String>, correct: String) {
            for (o in options.shuffled()) {
                col.addView(option(o) { t ->
                    if (!done) {
                        if (o == correct) {
                            t.background = shape(Color.parseColor("#86EFAC"))
                            finish(true)
                        } else {
                            missed = true
                            t.background = shape(Color.parseColor("#FFC9CC"))
                            t.shake()
                            Sfx.bad()
                        }
                    }
                }, lp(10))
            }
        }

        val others = d.lines.filter { it !== x }.shuffled().take(2)
        if (mode == 1) {
            bubble(col, x.a, x.aUz, true)
            col.addView(tv("Bu javobga qaysi savol berilgan?", 15f, muted), lp(14))
            choose(others.map { it.q } + x.q, x.q)
        } else {
            bubble(col, x.q, x.qUz, false)
            when (mode) {
                0 -> {
                    col.addView(tv("Qanday javob berasiz?", 15f, muted), lp(14))
                    choose(others.map { it.a } + x.a, x.a)
                }
                2 -> {
                    col.addView(tv("Javobni yig'ing: ${x.aUz}", 15f, muted), lp(14))
                    assemble(col, x.a) { finish(it) }
                }
                else -> {
                    col.addView(tv("Ayting: ${x.aUz}", 15f, muted), lp(14))
                    col.addView(button("🎤 Javob berish", "#DC2626") {
                        onHeard = { heard ->
                            toast("Eshitildi: $heard")
                            if (Speech.score(numbers(x.a), numbers(heard)) >= 40) finish(true) else {
                                missed = true
                                Sfx.bad()
                            }
                        }
                        Speech.target = x.a
                        listen()
                    }, lp(10))
                    col.addView(button("💡 Namunani eshitish", "#0284C7") {
                        missed = true
                        say(spoken(x.a))
                    }, lp(10))
                    col.addView(button("O'tkazib yuborish", "#64748B") {
                        missed = true
                        finish(true)
                    }, lp(10))
                }
            }
            later(300) { say(spoken(x.q)) }
        }
        col.addView(answer, lp(8))
        show(col)
    }

    private fun numbers(s: String) =
        s.lowercase().replace("twenty-five", "25").replace("twenty five", "25").replace("ten ", "10 ")

    private fun start(l: Lesson, p: Int, e: Int) {
        val words = parts(l)[p]
        when (e) {
            0 -> showCard(l, p, words, 0)
            1 -> showMatch(l, p, words)
            8 -> showMemory(l, p, words)
            9 -> showBlitz(l, p, words)
            else -> ask(l, p, e, ArrayDeque(words.shuffled()), words.size, 0, 3)
        }
    }

    private fun finishScreen(l: Lesson, p: Int, e: Int, pct: Int, note: String) {
        if (pct > prefs.getInt(key(l, p, e), -1)) prefs.edit().putInt(key(l, p, e), pct).apply()
        val col = page(exercises[e].name) { showPart(l, p) }
        col.addView(tv(if (pct >= 80) "🏆" else "💪", 80f, ink, true, true), lp(30))
        col.addView(tv("$pct%", 40f, ink, true, true), lp(8))
        col.addView(tv(note, 17f, muted, true, true), lp(8))
        col.addView(button("Davom etish", "#7C3AED") { showPart(l, p) }, lp(28))
        col.addView(button("🔁 Yana bir marta", "#64748B") { start(l, p, e) }, lp(10))
        show(col, pct >= 80)
        if (pct >= 50) Sfx.win()
    }

    // ---------- Savol-javobli mashqlar ----------

    /** Xato qilingan so'z navbat oxiriga qaytadi; ajdahoda 3 ta xatodan keyin tugaydi */
    private fun ask(l: Lesson, p: Int, e: Int, queue: ArrayDeque<Word>, total: Int, mistakes: Int, lives: Int) {
        val solved = total - queue.distinct().size
        if (queue.isEmpty() || lives == 0) {
            val pct = if (lives == 0) solved * 100 / total / 2 else total * 100 / (total + mistakes)
            finishScreen(l, p, e, pct, if (lives == 0) "Ajdaho yutdi" else "Xatolar: $mistakes")
            return
        }
        val w = queue.first()
        val col = page("${exercises[e].name}  ${solved}/$total") { showPart(l, p) }
        val others = lessons.flatMap { it.words }.filter { it.en != w.en && it.uz != w.uz }.shuffled().take(3)
        val answer = vertical()
        var done = false

        fun check(ok: Boolean) {
            if (done) return
            done = true
            hideKeyboard(col)
            queue.removeFirst()
            if (!ok) {
                queue.addLast(w)
                col.shake()
            }
            feedback(ok, w.en)
            answer.addView(tv(if (ok) "🎉 To'g'ri!" else "😕 Xato", 24f, Color.parseColor(if (ok) "#15803D" else "#DC2626")), lp(8))
            answer.addView(tv("${w.en}\n${w.uz}", 17f), lp(4))
            answer.addView(button("Davom etish", if (ok) "#15803D" else "#DC2626") {
                ask(l, p, e, queue, total, mistakes + if (ok) 0 else 1, if (!ok && e == 10) lives - 1 else lives)
            }, lp(10))
            val scroll = col.parent as ScrollView
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }

        fun choose(options: List<String>, right: String) {
            for (o in options.shuffled()) {
                col.addView(option(o) { t ->
                    if (!done) t.background = shape(Color.parseColor(if (o == right) "#86EFAC" else "#FFC9CC"))
                    check(o == right)
                }, lp(10))
            }
        }

        fun typed(hint: String) {
            val box = input(hint)
            col.addView(box, lp(12))
            col.addView(button("Tekshirish", "#7C3AED") {
                if (box.text.isBlank()) toast("Javobni yozing") else check(clean(box.text.toString()) == clean(w.en))
            }, lp(10))
        }

        fun listenButton() = col.addView(button("🔊 Eshitish", "#0284C7") { say(w.en) }, lp(10))

        when (e) {
            2 -> {
                col.addView(card(w.uz to 26f, "Inglizchasini tanlang" to 14f), lp(4))
                choose(others.map { it.en } + w.en, w.en)
            }
            3 -> {
                col.addView(card(w.en to 26f, "Tarjimasini tanlang" to 14f), lp(4))
                listenButton()
                choose(others.map { it.uz } + w.uz, w.uz)
                say(w.en)
            }
            4 -> {
                col.addView(card("🎧 Nima deyildi?" to 24f), lp(4))
                listenButton()
                choose(others.map { it.en } + w.en, w.en)
                say(w.en)
            }
            5 -> {
                col.addView(card(w.uz to 24f, "Ingliz tilida yig'ing" to 14f), lp(4))
                assemble(col, w.en) { check(it) }
            }
            6 -> {
                col.addView(card("✍️ Eshitganingizni yozing" to 22f, w.uz to 15f), lp(4))
                listenButton()
                typed("Inglizcha")
                say(w.en)
            }
            7 -> {
                col.addView(card(w.en to 26f, w.uz to 15f), lp(4))
                listenButton()
                col.addView(button("🎤 Ayting", "#DC2626") {
                    onHeard = { heard ->
                        toast("Eshitildi: $heard")
                        check(Speech.score(w.en, heard) >= 40)
                    }
                    Speech.target = w.en
                    listen()
                }, lp(10))
                col.addView(button("O'tkazib yuborish", "#64748B") { check(true) }, lp(10))
            }
            else -> {
                col.addView(tv("🐉", 72f, ink, true, true), lp())
                col.addView(tv("Joningiz: ${"❤️".repeat(lives)}", 16f, ink, true, true), lp())
                col.addView(card(w.uz to 24f, "Inglizchasini yozib zarba bering" to 14f), lp(8))
                typed("Inglizcha")
            }
        }
        col.addView(answer, lp(8))
        show(col)
    }

    /** Uzun gap so'zma-so'z emas, ketma-ket bo'laklarga bo'linadi: ko'pi bilan 5 ta (juda uzun bo'lsa 6 ta) */
    private fun chunks(text: String): List<String> {
        val words = text.split(" ")
        val n = minOf(words.size, if (words.size > 14) 6 else 5)
        return (0 until n).map { words.subList(it * words.size / n, (it + 1) * words.size / n).joinToString(" ") }
    }

    /** Ibora bo'lsa so'zlardan, bitta so'z bo'lsa harflardan yig'iladi. Bo'laklar joyidan qimirlamaydi. */
    private fun assemble(col: LinearLayout, text: String, done: (Boolean) -> Unit) {
        val phrase = text.contains(" ")
        val right = if (phrase) chunks(text) else text.map { it.toString() }
        var pieces = right.shuffled()
        if (pieces == right) pieces = right.reversed()
        val gap = if (phrase) " " else ""
        val perRow = if (phrase) 2 else 5
        val chosen = mutableListOf<Int>()
        val line = tv("…", 24f, Color.parseColor("#0A7BF5"), true, true)
        line.minLines = 3
        col.addView(line, lp(14))
        val cells = mutableListOf<TextView>()
        var locked = false
        fun redraw() {
            line.text = if (chosen.isEmpty()) "…" else chosen.joinToString(gap) { pieces[it] }
            cells.forEachIndexed { i, t ->
                val used = i in chosen
                t.text = if (used) "" else pieces[i]
                t.background = if (used) shape(Color.parseColor("#E4E2F5")) else shape(Color.WHITE, soft)
            }
        }
        var row = LinearLayout(this)
        for (i in pieces.indices) {
            if (i % perRow == 0) {
                row = LinearLayout(this)
                col.addView(row, lp())
            }
            val t = tv("", 16f, ink, true, true)
            t.setOnClickListener {
                if (!locked && i !in chosen) {
                    Sfx.pop()
                    chosen.add(i)
                    redraw()
                }
            }
            cells.add(t)
            row.addView(t, cell(dp(56)))
        }
        repeat((perRow - pieces.size % perRow) % perRow) { row.addView(View(this), cell(1)) }
        redraw()
        col.addView(button("⌫ O'chirish", "#64748B") {
            if (!locked && chosen.isNotEmpty()) {
                chosen.removeAt(chosen.lastIndex)
                redraw()
            }
        }, lp(10))
        col.addView(button("Tekshirish", "#7C3AED") {
            if (chosen.size < pieces.size) toast("Hammasini joylashtiring")
            else {
                locked = true
                done(chosen.joinToString(gap) { pieces[it] } == text)
            }
        }, lp(10))
    }

    // ---------- Kartochka, juftlash, xotira, chaqmoq ----------

    private fun showCard(l: Lesson, p: Int, words: List<Word>, i: Int) {
        val w = words[i]
        val col = page("Kartochkalar  ${i + 1}/${words.size}") { showPart(l, p) }
        val c = card(w.uz to 28f, "Inglizchasini eslang, kartani bosing 👆" to 14f)
        c.minimumHeight = dp(220)
        c.setOnClickListener {
            c.removeAllViews()
            c.addView(tv(w.en, 32f, Color.parseColor("#0A7BF5")))
            c.addView(tv(w.uz, 17f, muted), lp(14))
            say(w.en)
        }
        col.addView(c, lp(8))
        col.addView(button("🔊 Eshitish", "#0284C7") { say(w.en) }, lp(14))
        col.addView(button(if (i + 1 < words.size) "Keyingi →" else "Tugatish", "#059669") {
            if (i + 1 < words.size) showCard(l, p, words, i + 1)
            else finishScreen(l, p, 0, 100, "Tanishib chiqdingiz")
        }, lp(10))
        show(col)
    }

    private fun showMatch(l: Lesson, p: Int, words: List<Word>) {
        // ekranga sig'ishi uchun 5 tadan
        fun round(groups: List<List<Word>>, g: Int, mistakes: Int) {
            val group = groups[g]
            var errors = mistakes
            var found = 0
            var picked: Pair<Word, TextView>? = null
            var pickedLeft = false
            val col = page("Juftlash  ${g + 1}/${groups.size}") { showPart(l, p) }
            fun tap(w: Word, t: TextView, left: Boolean) {
                val prev = picked
                if (prev == null || pickedLeft == left) {
                    prev?.second?.background = shape(Color.WHITE, soft)
                    picked = w to t
                    pickedLeft = left
                    t.background = shape(Color.WHITE, Color.parseColor("#16A8FF"))
                    return
                }
                picked = null
                if (prev.first === w) {
                    for (x in listOf(prev.second, t)) {
                        x.background = shape(Color.parseColor("#86EFAC"))
                        x.setOnClickListener(null)
                        x.bounce()
                    }
                    feedback(true, w.en)
                    if (++found == group.size) later(1800) {
                        if (g + 1 < groups.size) round(groups, g + 1, errors)
                        else finishScreen(l, p, 1, words.size * 100 / (words.size + errors), "Xatolar: $errors")
                    }
                } else {
                    errors++
                    prev.second.background = shape(Color.WHITE, soft)
                    prev.second.shake()
                    t.shake()
                    Sfx.bad()
                }
            }
            val rights = group.shuffled()
            group.shuffled().forEachIndexed { i, w ->
                val row = LinearLayout(this)
                val r = rights[i]
                val a = option(w.uz) { tap(w, it, true) }
                val b = option(r.en) { tap(r, it, false) }
                a.textSize = 14f
                b.textSize = 15f
                row.addView(a, cell(MATCH))
                row.addView(b, cell(MATCH))
                col.addView(row, lp(6))
            }
            show(col)
        }
        round(words.chunked(5), 0, 0)
    }

    private fun showMemory(l: Lesson, p: Int, words: List<Word>) {
        val set = words.shuffled().take(5)
        val col = page("Xotira o'yini") { showPart(l, p) }
        col.addView(tv("Inglizcha va o'zbekcha juftini toping", 15f, muted), lp())
        val cards = set.flatMap { listOf(it to it.en, it to it.uz) }.shuffled()
        var open: Pair<Int, TextView>? = null
        var busy = false
        var moves = 0
        var found = 0
        val closed = { shape(Color.parseColor("#8B5CF6")) }
        var row = LinearLayout(this)
        cards.forEachIndexed { i, (w, text) ->
            if (i % 2 == 0) {
                row = LinearLayout(this)
                col.addView(row, lp(2))
            }
            val t = tv("❓", 14f, Color.WHITE, true, true)
            t.background = closed()
            t.setPadding(dp(8), 0, dp(8), 0)
            t.setOnClickListener {
                if (busy || open?.first == i || t.tag == true) return@setOnClickListener
                Sfx.pop()
                t.text = text
                t.setTextColor(ink)
                t.background = shape(Color.WHITE, Color.parseColor("#16A8FF"))
                val first = open
                if (first == null) {
                    open = i to t
                    return@setOnClickListener
                }
                open = null
                moves++
                val both = listOf(t, first.second)
                if (cards[first.first].first === w) {
                    found++
                    both.forEach {
                        it.tag = true
                        it.background = shape(Color.parseColor("#86EFAC"))
                        it.bounce()
                    }
                    feedback(true, w.en)
                    if (found == set.size) later(1800) {
                        finishScreen(l, p, 8, minOf(100, set.size * 160 / moves), "Urinishlar: $moves")
                    }
                } else {
                    busy = true
                    Sfx.bad()
                    later(1200) {
                        both.forEach {
                            it.text = "❓"
                            it.setTextColor(Color.WHITE)
                            it.background = closed()
                        }
                        busy = false
                    }
                }
            }
            row.addView(t, cell(dp(84)))
        }
        show(col)
    }

    private fun showBlitz(l: Lesson, p: Int, words: List<Word>) {
        var score = 0
        var errors = 0
        var truth = true
        var locked = false
        val col = page("Chaqmoq raund") { showPart(l, p) }
        val status = tv("", 18f, ink, true, true)
        val c = card("" to 24f, "" to 18f)
        val en = c.getChildAt(0) as TextView
        val uz = c.getChildAt(1) as TextView
        col.addView(status, lp())
        col.addView(c, lp(16))
        var left = 45
        fun status() {
            status.text = "⏱ $left   ✅ $score   ❌ $errors"
        }
        fun next() {
            locked = false
            val w = words.random()
            truth = Math.random() < 0.5
            en.text = w.en
            uz.text = if (truth) w.uz else words.filter { it.uz != w.uz }.random().uz
            c.background = shape(Color.WHITE, soft)
        }
        fun answer(yes: Boolean) {
            if (locked) return
            locked = true
            val ok = yes == truth
            if (ok) score++ else errors++
            if (ok) Sfx.good() else Sfx.bad()
            c.background = shape(Color.parseColor(if (ok) "#86EFAC" else "#FFC9CC"))
            status()
            later(600) { next() }
        }
        val row = LinearLayout(this)
        row.addView(button("✅ To'g'ri", "#16A34A") { answer(true) }, cell())
        row.addView(button("❌ Xato", "#DC2626") { answer(false) }, cell())
        col.addView(row, lp(20))
        show(col)
        status()
        next()
        timer = object : CountDownTimer(45000, 1000) {
            override fun onTick(ms: Long) {
                left = (ms / 1000).toInt()
                status()
            }

            override fun onFinish() {
                val total = score + errors
                val pct = if (total == 0) 0 else score * 100 / total * minOf(score, 10) / 10
                finishScreen(l, p, 9, pct, "To'g'ri: $score · Xato: $errors")
            }
        }.also { it.start() }
    }

    // ---------- Ovozni aniqlash ----------

    private fun listen() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(i, 80)
        } catch (e: Exception) {
            toast("Telefonda ovozni aniqlash topilmadi (Google ilovasi kerak)")
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 80 && resultCode == RESULT_OK) {
            Speech.best(data)?.let { onHeard?.invoke(it) }
        }
    }
}
