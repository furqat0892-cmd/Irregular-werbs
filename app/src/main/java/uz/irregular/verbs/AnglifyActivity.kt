package uz.irregular.verbs

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.ClipDrawable
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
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
import android.view.animation.LinearInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar
import java.util.Locale

/** Dars yo'li: har dars 5 ta fe'l, o'rganish, mashq va o'yinlar. */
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
    private val lessons = Verbs.all.chunked(5)
    private val handler = Handler(Looper.getMainLooper())
    private val running = mutableListOf<() -> Unit>()
    private var sentences: Map<String, Sentence> = emptyMap()
    private var back: (() -> Unit)? = null
    private var tts: TextToSpeech? = null
    private var ttsOk = false
    private var speechCb: ((String) -> Unit)? = null

    private class Ex(val key: String, val icon: String, val name: String, val color: String)

    private val sections = listOf(
        "📚 O'rganish" to listOf(
            Ex("cards", "🃏", "Kartochkalar", "#8B5CF6"),
            Ex("match", "🔗", "Juftlash", "#6366F1"),
            Ex("word", "🎯", "So'zni tanlash", "#3B82F6"),
            Ex("trans", "🌍", "Tarjimani tanlash", "#0EA5E9"),
            Ex("forms", "🧩", "So'z yig'ish", "#06B6D4")
        ),
        "💪 Mashq" to listOf(
            Ex("listen", "🎧", "Tinglash", "#14B8A6"),
            Ex("build", "🏗", "Gap tuzing", "#10B981"),
            Ex("speak", "🎤", "Speaking", "#22C55E"),
            Ex("letters", "🔤", "Harflardan yozing", "#84CC16"),
            Ex("spy", "🕵️", "Josusni toping", "#64748B")
        ),
        "🎮 O'yinlar" to listOf(
            Ex("memory", "🧠", "Xotira o'yini", "#EC4899"),
            Ex("balloon", "🎈", "Sharlarni yoring", "#F43F5E"),
            Ex("blitz", "⚡", "Chaqmoq raund", "#F59E0B"),
            Ex("boss", "🐉", "Ajdaho jangi", "#EF4444")
        )
    )
    private val allEx = sections.flatMap { it.second }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        prefs = getSharedPreferences("anglify5", Context.MODE_PRIVATE)
        sentences = loadSentences()
        tts = TextToSpeech(this) { s ->
            if (s == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale.US) ?: TextToSpeech.LANG_NOT_SUPPORTED
                ttsOk = r >= TextToSpeech.LANG_AVAILABLE
                tts?.setSpeechRate(0.65f)
            }
        }
        showMap()
    }

    override fun onDestroy() {
        stopGames()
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

    /** Ekran almashganda taymer va animatsiyalarni to'xtatadi */
    private fun stopGames() {
        handler.removeCallbacksAndMessages(null)
        running.forEach { it() }
        running.clear()
    }

    private fun screen(v: View) {
        stopGames()
        setContentView(v)
    }

    private fun later(ms: Long, f: () -> Unit) = handler.postDelayed({ f() }, ms)

    /** To'g'ri/noto'g'ri tovushi, keyin kerakli so'zlarni o'qiydi */
    private fun feedback(ok: Boolean, speech: String = "") {
        if (ok) Sfx.good() else Sfx.bad()
        if (speech.isNotEmpty()) later(500) { say(speech) }
    }

    private fun spoken(v: Verb) = "${v.v1}, ${v.v2}, ${v.v3}"

    private fun day(back: Int = 0): String {
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -back)
        return "${c.get(Calendar.YEAR)}-${c.get(Calendar.DAY_OF_YEAR)}"
    }

    /** XP qo'shadi, ketma-ket kunlar va bugungi XP ni hisoblaydi */
    private fun addXp(n: Int) {
        val last = prefs.getString("day", "")
        val e = prefs.edit().putInt("xp", prefs.getInt("xp", 0) + n)
        if (last != day()) {
            e.putString("day", day())
            e.putInt("streak", if (last == day(1)) prefs.getInt("streak", 0) + 1 else 1)
            e.putInt("today", n)
        } else e.putInt("today", prefs.getInt("today", 0) + n)
        e.apply()
    }

    private fun streak() = prefs.getString("day", "").let { if (it == day() || it == day(1)) prefs.getInt("streak", 0) else 0 }

    private fun today() = if (prefs.getString("day", "") == day()) prefs.getInt("today", 0) else 0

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
        t.pressable()
        return t
    }

    private fun gradient(a: String, b: String, radius: Int = 24): GradientDrawable {
        val d = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor(a), Color.parseColor(b)))
        d.cornerRadius = dp(radius).toFloat()
        return d
    }

    private fun shade(c: Int) = Color.rgb(Color.red(c) * 3 / 4, Color.green(c) * 3 / 4, Color.blue(c) * 3 / 4)

    private fun hero(title: String, sub: String): LinearLayout {
        val h = vertical()
        h.background = gradient("#7C3AED", "#06B6D4")
        h.setPadding(dp(20), dp(18), dp(20), dp(18))
        h.addView(tv(title, 28f, Color.WHITE))
        h.addView(tv(sub, 15f, Color.WHITE), lp(6))
        return h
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
        s.background = Pattern(resources.displayMetrics.density)
        s.addView(col)
        return s
    }

    private fun show(col: LinearLayout) {
        val s = scroll(col)
        screen(s)
    }

    private fun progressRow(pct: Int): LinearLayout {
        val r = LinearLayout(this)
        r.gravity = Gravity.CENTER_VERTICAL
        val p = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        p.max = 100
        p.progress = pct
        val fill = ClipDrawable(gradient("#22C55E", "#06B6D4", 8), Gravity.START, ClipDrawable.HORIZONTAL)
        val bars = LayerDrawable(arrayOf(shape(Color.parseColor("#DDDAF0"), 8), fill))
        bars.setId(0, android.R.id.background)
        bars.setId(1, android.R.id.progress)
        p.progressDrawable = bars
        p.progress = 0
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

    private fun lessonPct(l: Int): Int = allEx.sumOf { maxOf(best(l, it.key), 0) } / allEx.size

    // ---------- Dars yo'li ----------

    private inner class Dashes(private val toRight: Boolean) : View(this@AnglifyActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A5B4FC")
            style = Paint.Style.STROKE
            strokeWidth = dp(7).toFloat()
            strokeCap = Paint.Cap.ROUND
            pathEffect = DashPathEffect(floatArrayOf(dp(4).toFloat(), dp(16).toFloat()), 0f)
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

    /** Dumaloq dars tugmasi: atrofida foiz halqasi */
    private inner class Node(private val pct: Int, private val icon: String, private val label: String, private val color: Int) :
        View(this@AnglifyActivity) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            val c = width / 2f
            val r = c - dp(8)
            p.style = Paint.Style.FILL
            p.color = shade(color)
            canvas.drawCircle(c, c + dp(5), r - dp(8), p)
            p.color = color
            canvas.drawCircle(c, c, r - dp(8), p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = dp(7).toFloat()
            p.strokeCap = Paint.Cap.ROUND
            p.color = line
            val oval = RectF(c - r, c - r, c + r, c + r)
            canvas.drawArc(oval, 0f, 360f, false, p)
            p.color = Color.parseColor("#FFB300")
            canvas.drawArc(oval, -90f, pct * 3.6f, false, p)
            p.style = Paint.Style.FILL
            p.textAlign = Paint.Align.CENTER
            p.color = Color.WHITE
            p.textSize = dp(30).toFloat()
            canvas.drawText(if (pct == 100) "👑" else icon, c, c, p)
            p.textSize = dp(15).toFloat()
            p.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(label, c, c + dp(24), p)
            p.textSize = dp(12).toFloat()
            canvas.drawText("$pct%", c, c + dp(40), p)
        }
    }

    private fun showMap() {
        val col = vertical()
        header("Dars yo'li", col) { finish() }
        val done = lessons.indices.count { lessonPct(it) == 100 }
        val top = hero("🔥 ${streak()} kun    ⭐ ${prefs.getInt("xp", 0)} XP", "👑 $done / ${lessons.size} dars · ${Verbs.all.size} ta fe'l")
        top.addView(tv("🎯 Bugungi maqsad: ${minOf(today(), 50)} / 50 XP", 14f, Color.WHITE), lp(12))
        top.addView(progressRow(minOf(100, today() * 2)), lp(6))
        col.addView(top, lp(0))
        col.addView(mascot(when {
            today() >= 50 -> "Bugungi maqsad bajarildi! Zo'rsiz! 🎉"
            today() > 0 -> "Yaxshi ketyapsiz, yana ${50 - today()} XP qoldi!"
            else -> "Salom! Bugun 5 ta fe'lni zabt etamizmi?"
        }), lp(14))
        val icons = listOf("🚀", "🌟", "🍀", "🔥", "💎", "🎨", "⚽", "🌈", "🦊", "🐬", "🍉")
        val palette = listOf("#8B5CF6", "#0EA5E9", "#10B981", "#F59E0B", "#EC4899")
        val current = lessons.indices.firstOrNull { lessonPct(it) < 100 } ?: -1
        var currentView: View? = null
        val worlds = listOf(
            Triple("🌳 Yashil o'rmon", "#16A34A", "#84CC16"),
            Triple("🌊 Moviy okean", "#0369A1", "#22D3EE"),
            Triple("🏜 Oltin sahro", "#D97706", "#FBBF24"),
            Triple("🏔 Muzli tog'", "#4F46E5", "#93C5FD"),
            Triple("🌋 Olov vodiysi", "#BE123C", "#FB923C"),
            Triple("🚀 Koinot", "#312E81", "#A855F7")
        )
        for (l in lessons.indices) {
            if (l % 4 == 0) {
                val (name, a, b) = worlds[(l / 4) % worlds.size]
                val banner = tv("$name\n${l + 1}–${minOf(l + 4, lessons.size)}-darslar", 18f, Color.WHITE, true, true)
                banner.background = gradient(a, b, 22)
                banner.setPadding(dp(12), dp(16), dp(12), dp(16))
                col.addView(banner, lp(22))
            }
            val left = l % 2 == 0
            if (l % 4 > 0) col.addView(Dashes(!left), lp(0, dp(46))) else col.addView(View(this), lp(0, dp(14)))
            val node = Node(lessonPct(l), icons[l % icons.size], "${l + 1}-dars", Color.parseColor(palette[l % palette.size]))
            node.setOnClickListener { showLesson(l) }
            val names = tv(lessons[l].joinToString("\n") { it.v1 }, 14f, muted)
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER_VERTICAL or (if (left) Gravity.START else Gravity.END)
            val np = LinearLayout.LayoutParams(dp(128), dp(134))
            val tp = LinearLayout.LayoutParams(WRAP, WRAP)
            tp.setMargins(dp(14), 0, dp(14), 0)
            if (left) {
                row.addView(node, np)
                row.addView(names, tp)
            } else {
                row.addView(names, tp)
                row.addView(node, np)
            }
            if (l == current) {
                val tip = tv("👇 Sizning darsingiz shu yerda", 13f, Color.WHITE, true, true)
                tip.background = gradient("#7C3AED", "#EC4899", 12)
                tip.setPadding(dp(12), dp(8), dp(12), dp(8))
                col.addView(tip, lp(4))
                currentView = tip
            }
            col.addView(row, lp())
            if (l == current) pulse(node)
        }
        show(col)
        val target = currentView ?: return
        val scroller = col.parent as ScrollView
        scroller.post { if (current > 1) scroller.scrollTo(0, target.top - dp(90)) }
    }

    private fun mascot(text: String): LinearLayout {
        val r = LinearLayout(this)
        r.gravity = Gravity.CENTER_VERTICAL
        val owl = tv("🦉", 46f)
        r.addView(owl, LinearLayout.LayoutParams(WRAP, WRAP))
        val bubble = tv(text, 15f)
        bubble.background = shape(Color.WHITE, 18, Color.parseColor("#C4B5FD"))
        bubble.setPadding(dp(14), dp(10), dp(14), dp(10))
        val p = LinearLayout.LayoutParams(0, WRAP, 1f)
        p.leftMargin = dp(10)
        r.addView(bubble, p)
        pulse(owl)
        return r
    }

    private fun pulse(v: View) {
        val a = ValueAnimator.ofFloat(1f, 1.08f)
        a.duration = 800
        a.repeatCount = ValueAnimator.INFINITE
        a.repeatMode = ValueAnimator.REVERSE
        a.addUpdateListener {
            v.scaleX = it.animatedValue as Float
            v.scaleY = it.animatedValue as Float
        }
        a.start()
        // screen() eski animatsiyalarni to'xtatgandan keyin ro'yxatga qo'shiladi
        v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(x: View) {}
            override fun onViewDetachedFromWindow(x: View) = a.cancel()
        })
    }

    private fun showLesson(l: Int) {
        val col = vertical()
        header("${l + 1}-dars", col) { showMap() }
        val hw = hero("Homework  ${lessonPct(l)}%", lessons[l].joinToString("  ·  ") { it.v1 })
        hw.addView(progressRow(lessonPct(l)), lp(10))
        col.addView(hw, lp(4))

        var order = 0
        for ((title, list) in sections) {
            col.addView(tv(title, 19f), lp(20))
            for (pair in list.chunked(2)) {
                val row = LinearLayout(this)
                for (ex in pair) {
                    val color = Color.parseColor(ex.color)
                    val b = best(l, ex.key)
                    val t = vertical()
                    t.background = raised(color, shade(color))
                    t.setPadding(dp(14), dp(12), dp(14), dp(17))
                    t.addView(tv(ex.icon, 30f, Color.WHITE))
                    t.addView(tv(ex.name, 15f, Color.WHITE), lp(4))
                    val stars = if (b >= 100) 3 else if (b >= 70) 2 else if (b >= 40) 1 else 0
                    t.addView(tv(if (b < 0) "Boshlash ▶" else "${"⭐".repeat(stars)}${"☆".repeat(3 - stars)}  $b%", 13f, Color.WHITE), lp(4))
                    t.pressable()
                    t.enter(order++ * 45L)
                    t.setOnClickListener { start(l, ex.key) }
                    val p = LinearLayout.LayoutParams(0, MATCH, 1f)
                    p.setMargins(dp(4), 0, dp(4), 0)
                    row.addView(t, p)
                }
                if (pair.size == 1) row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
                col.addView(row, lp(10))
            }
        }

        col.addView(tv("Fe'llar", 19f), lp(22))
        for (v in lessons[l]) {
            val c = card { say(spoken(v)) }
            c.addView(tv("🔊 ${forms(v)}", 17f))
            c.addView(tv(v.uz, 14f, muted, false), lp(4))
            col.addView(c, lp(10))
        }
        show(col)
    }

    private fun start(l: Int, key: String) {
        when (key) {
            "cards" -> showCards(l, 0)
            "match" -> showMatch(l)
            "memory" -> showMemory(l)
            "balloon" -> showBalloons(l)
            "blitz" -> showBlitz(l)
            "boss" -> showBoss(l)
            else -> startTasks(l, key)
        }
    }

    /** Mashq/o'yin oxiri: natijani saqlash, XP, konfetti */
    private fun finishScreen(l: Int, key: String, pct: Int, title: String, note: String) {
        save(l, key, pct)
        val xp = pct / 10
        addXp(xp)
        val col = vertical()
        header(allEx.first { it.key == key }.name, col) { showLesson(l) }
        col.addView(tv(if (pct >= 80) "🏆" else if (pct >= 50) "👍" else "💪", 84f, ink, true, true), lp(30))
        col.addView(tv(title, 30f, ink, true, true), lp(10))
        col.addView(tv(note, 17f, muted, true, true), lp(8))
        col.addView(tv("+$xp XP", 24f, Color.parseColor("#F59E0B"), true, true), lp(14))
        col.addView(button("Davom etish") { showLesson(l) }, lp(28))
        col.addView(option("🔁 Yana bir marta") { start(l, key) }, lp(12))
        val root = FrameLayout(this)
        root.addView(scroll(col))
        if (pct >= 80) root.addView(Confetti(this))
        screen(root)
        later(150) { if (pct >= 50) Sfx.win() else Sfx.bad() }
    }

    // ---------- Mashqlar umumiy qismi ----------

    /** Bitta topshiriq: verb + ekran chizuvchi. Xato qilinsa navbat oxiriga qaytadi. */
    private class Task(val verb: Verb, val draw: (LinearLayout, (Boolean, String) -> Unit) -> Unit) {
        var tries = 0
    }

    private fun run(l: Int, key: String, tasks: List<Task>) {
        val title = allEx.first { it.key == key }.name
        val queue = ArrayDeque(tasks)
        var firstTryOk = 0
        var solved = 0
        var combo = 0
        fun next() {
            if (queue.isEmpty()) {
                val pct = firstTryOk * 100 / tasks.size
                finishScreen(l, key, pct, if (pct == 100) "A'lo!" else "Mashq tugadi",
                    "Birinchi urinishda: $firstTryOk / ${tasks.size}  ($pct%)")
                return
            }
            val task = queue.first()
            val col = vertical()
            header(title, col) { showLesson(l) }
            col.addView(progressRow(solved * 100 / tasks.size), lp())
            if (combo >= 2) col.addView(tv("🔥 $combo ta ketma-ket!", 16f, Color.parseColor("#F97316")), lp(8))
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
                    combo++
                    if (task.tries == 1) firstTryOk++
                } else {
                    combo = 0
                    queue.addLast(task)
                    col.shake()
                }
                feedback(ok, spoken(task.verb))
                val tone = if (ok) greenDark else red
                sheet.setBackgroundColor(Color.parseColor(if (ok) "#DCFCE7" else "#FFE4E6"))
                sheet.addView(tv(if (ok) "🎉 To'g'ri!" else "😕 Xato", 28f, tone))
                if (correct.isNotEmpty()) sheet.addView(tv(correct, 16f), lp(4))
                sheet.addView(button("Davom etish", if (ok) greenDark else red, shade(if (ok) greenDark else red)) { next() }, lp(12))
                sheet.visibility = View.VISIBLE
                sheet.translationY = dp(200).toFloat()
                sheet.animate().translationY(0f).setDuration(220).start()
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .hideSoftInputFromWindow(col.windowToken, 0)
            }
            val root = vertical()
            root.addView(scroll(col), LinearLayout.LayoutParams(MATCH, 0, 1f))
            root.addView(sheet, lp())
            screen(root)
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

    /** Bo'laklardan yig'ish. Pastdagi so'zlar joyidan qimirlamaydi, tanlangani o'rnida bo'sh katak qoladi. */
    private fun tiles(col: LinearLayout, pieces: List<String>, answer: List<String>, done: (Boolean, String) -> Unit, correct: String) {
        val chosen = mutableListOf<Int>()
        val shuffled = pieces.shuffled()
        var locked = false
        val result = card()
        val pool = vertical()

        fun cells(into: LinearLayout): List<TextView> {
            var row = LinearLayout(this)
            return shuffled.indices.map { i ->
                if (i % 3 == 0) {
                    row = LinearLayout(this)
                    into.addView(row, lp())
                }
                val t = tv("", 16f, ink, true, true)
                t.maxLines = 2
                val p = LinearLayout.LayoutParams(0, dp(58), 1f)
                p.setMargins(dp(3), dp(3), dp(3), dp(3))
                row.addView(t, p)
                if (i == shuffled.lastIndex) repeat(2 - i % 3) {
                    val q = LinearLayout.LayoutParams(0, 1, 1f)
                    q.setMargins(dp(3), 0, dp(3), 0)
                    row.addView(View(this), q)
                }
                t
            }
        }

        // javob maydoni oldindan to'liq balandlikda, shuning uchun pastdagilar siljimaydi
        val slots = cells(result)
        val words = cells(pool)

        fun redraw() {
            words.forEachIndexed { i, t ->
                val used = i in chosen
                t.text = if (used) "" else shuffled[i]
                t.background = if (used) shape(Color.parseColor("#E4E2F5"), 16) else raised(Color.WHITE, line, 16)
            }
            slots.forEachIndexed { k, t ->
                val i = chosen.getOrNull(k)
                t.text = if (i == null) "" else shuffled[i]
                t.visibility = if (i == null) View.INVISIBLE else View.VISIBLE
                t.background = raised(Color.parseColor("#EDE9FE"), Color.parseColor("#A78BFA"), 16)
            }
        }
        words.forEachIndexed { i, t ->
            t.setOnClickListener {
                if (!locked && i !in chosen) {
                    Sfx.pop()
                    chosen.add(i)
                    redraw()
                    slots[chosen.size - 1].bounce()
                }
            }
        }
        slots.forEachIndexed { k, t ->
            t.setOnClickListener {
                if (!locked && k < chosen.size) {
                    chosen.removeAt(k)
                    redraw()
                }
            }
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

    // ---------- Kartochka va juftlash ----------

    private fun startTasks(l: Int, key: String) {
        val tasks = lessons[l].shuffled().map { v ->
            val s = sentences.getValue(v.v1)
            Task(v) { col, done ->
                val others = Verbs.all.filter { it.v1 != v.v1 && it.uz != v.uz }.shuffled().take(3)
                val answer = "${forms(v)}\n${v.uz}"
                when (key) {
                    "word" -> {
                        prompt(col, "🇺🇿 Inglizchasini tanlang", v.uz)
                        choice(col, others.map { forms(it) } + forms(v), forms(v), done, answer)
                    }
                    "trans" -> {
                        prompt(col, "🇬🇧 Tarjimasini tanlang", forms(v), spoken(v))
                        choice(col, others.map { it.uz } + v.uz, v.uz, done, answer)
                    }
                    "forms" -> {
                        prompt(col, "V1 → V2 → V3 tartibida yig'ing", v.uz)
                        val right = listOf(v.v1, v.v2, v.v3)
                        val extra = listOf(Pron.regular(v.v1), others[0].v2, others[1].v3).filter { x -> right.none { x in it.split("/") } }.take(2)
                        tiles(col, right + extra, right, done, answer)
                    }
                    "listen" -> listenTask(col, s, done)
                    "build" -> {
                        prompt(col, "🇺🇿 Ingliz tilida gap tuzing", s.uz)
                        val words = s.en.split(" ")
                        tiles(col, words, words, done, s.en)
                    }
                    "letters" -> lettersTask(col, v, done)
                    "spy" -> spyTask(col, v, done)
                    else -> speakTask(col, v, s, done)
                }
            }
        }
        run(l, key, tasks)
    }

    private fun lettersTask(col: LinearLayout, v: Verb, done: (Boolean, String) -> Unit) {
        val second = Math.random() < 0.5
        val word = (if (second) v.v2 else v.v3).substringBefore("/")
        prompt(col, "${if (second) "Past Simple (V2)" else "Past Participle (V3)"} ni harflardan yozing", "${v.v1}\n${v.uz}")
        val letters = word.map { it.toString() } + ('a'..'z').map { it.toString() }.filter { it !in word }.shuffled().take(2)
        val typed = tv("", 34f, blueDark, true, true)
        val used = mutableListOf<TextView>()
        col.addView(typed, lp(18))
        var locked = false
        var row = LinearLayout(this)
        letters.shuffled().forEachIndexed { i, ch ->
            if (i % 5 == 0) {
                row = LinearLayout(this)
                col.addView(row, lp(6))
            }
            val p = LinearLayout.LayoutParams(0, WRAP, 1f)
            p.setMargins(dp(3), 0, dp(3), 0)
            row.addView(option(ch) { t ->
                if (!locked) {
                    Sfx.pop()
                    typed.append(ch)
                    t.visibility = View.INVISIBLE
                    used.add(t)
                }
            }, p)
        }
        col.addView(option("⌫ O'chirish") {
            if (!locked && used.isNotEmpty()) {
                used.removeAt(used.lastIndex).visibility = View.VISIBLE
                typed.text = typed.text.dropLast(1)
            }
        }, lp(12))
        col.addView(button("Tekshirish") {
            if (typed.text.isEmpty()) toast("Harflarni bosing")
            else {
                locked = true
                done(typed.text.toString() == word, "${forms(v)}\n${v.uz}")
            }
        }, lp(10))
    }

    /** Uch shakldan bittasi soxta: shuni topish kerak */
    private fun spyTask(col: LinearLayout, v: Verb, done: (Boolean, String) -> Unit) {
        val shown = mutableListOf(v.v1, v.v2, v.v3)
        val spot = 1 + (Math.random() * 2).toInt()
        val real = (v.v2 + "/" + v.v3).split("/")
        var fake = Pron.regular(v.v1)
        if (fake in real) fake = v.v1 + v.v1.last() + "en"
        shown[spot] = fake
        prompt(col, "🕵️ Qaysi shakl soxta? Josusni toping", v.uz)
        shown.forEachIndexed { i, w ->
            col.addView(option("V${i + 1}:  $w") { t ->
                val ok = i == spot
                t.background = shape(if (ok) green else Color.parseColor("#FFC9CC"), 16)
                done(ok, "To'g'risi: ${forms(v)}")
            }, lp(10))
        }
    }

    private fun showCards(l: Int, i: Int) {
        val verbs = lessons[l]
        val v = verbs[i]
        val col = vertical()
        header("Kartochkalar  ${i + 1}/${verbs.size}", col) { showLesson(l) }
        val c = card()
        fun front() {
            c.removeAllViews()
            c.addView(tv("🇺🇿", 44f, ink, true, true))
            c.addView(tv(v.uz, 34f, ink, true, true), lp(30))
            c.addView(tv("Inglizchasini eslang, keyin kartani bosing 👆", 14f, muted, false, true), lp(30))
        }
        var flipped = false
        front()
        c.setOnClickListener {
            c.animate().scaleX(0f).setDuration(130).withEndAction {
                flipped = !flipped
                if (flipped) {
                    c.removeAllViews()
                    c.addView(tv("${v.v1}  ${Pron.br(v.v1, 1)}\n${v.v2}  ${Pron.br(v.v2, 2)}\n${v.v3}  ${Pron.br(v.v3, 3)}", 26f, blueDark, true, true))
                    sentences[v.v1]?.let { c.addView(tv("${it.en}\n${it.uz}", 15f, muted, false, true), lp(20)) }
                    say(spoken(v))
                } else front()
                c.animate().scaleX(1f).setDuration(130).start()
            }.start()
        }
        col.addView(c, lp(16, dp(300)))
        col.addView(button("🔊 Eshitish") { say(spoken(v)) }, lp(16))
        col.addView(button(if (i + 1 < verbs.size) "Keyingisi →" else "Tugatish") {
            if (i + 1 < verbs.size) showCards(l, i + 1)
            else finishScreen(l, "cards", 100, "Tanishib chiqdingiz!", "Endi mashqlarga o'ting")
        }, lp(10))
        show(col)
    }

    private fun showMatch(l: Int) {
        val verbs = lessons[l]
        val col = vertical()
        header("Juftlash", col) { showLesson(l) }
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
                Sfx.pop()
                return
            }
            picked = null
            if (prev.first == v) {
                for (x in listOf(prev.second, t)) {
                    x.background = shape(green, 16)
                    x.setOnClickListener(null)
                    x.bounce()
                }
                feedback(true, spoken(v))
                if (++found == verbs.size) later(2000) {
                    finishScreen(l, "match", verbs.size * 100 / (verbs.size + mistakes), "Hammasi topildi!", "Xatolar: $mistakes")
                }
            } else {
                mistakes++
                prev.second.background = raised(Color.WHITE, line, 16)
                prev.second.shake()
                t.shake()
                feedback(false)
            }
        }
        val rights = verbs.shuffled()
        verbs.shuffled().forEachIndexed { i, v ->
            val row = LinearLayout(this)
            val w = rights[i]
            val a = option(v.uz) { tap(v, it, true) }
            val b = option("${w.v1}\n${w.v2}\n${w.v3}") { tap(w, it, false) }
            val pa = LinearLayout.LayoutParams(0, MATCH, 1f)
            pa.rightMargin = dp(12)
            row.addView(a, pa)
            row.addView(b, LinearLayout.LayoutParams(0, WRAP, 1f))
            col.addView(row, lp(10))
        }
        show(col)
    }

    // ---------- O'yinlar ----------

    /** Yopiq kartalar: V1 ni uning V2 – V3 juftiga moslang */
    private fun showMemory(l: Int) {
        val verbs = lessons[l]
        val col = vertical()
        header("Xotira o'yini", col) { showLesson(l) }
        val info = tv("V1 va uning V2 – V3 juftini eslab toping", 15f, muted)
        col.addView(info, lp())
        val cards = verbs.flatMap { listOf(it to it.v1, it to "${it.v2}\n${it.v3}") }.shuffled()
        var open: Pair<Int, TextView>? = null
        var busy = false
        var moves = 0
        var found = 0
        val closed = { raised(Color.parseColor("#8B5CF6"), Color.parseColor("#6D28D9"), 16) }
        var row = LinearLayout(this)
        cards.forEachIndexed { i, (v, text) ->
            if (i % 2 == 0) {
                row = LinearLayout(this)
                col.addView(row, lp(8))
            }
            val t = tv("❓", 20f, Color.WHITE, true, true)
            t.background = closed()
            t.setOnClickListener {
                if (busy || open?.first == i || t.tag == true) return@setOnClickListener
                Sfx.pop()
                t.text = text
                t.setTextColor(ink)
                t.background = raised(Color.WHITE, blue, 16)
                val first = open
                if (first == null) {
                    open = i to t
                    return@setOnClickListener
                }
                open = null
                moves++
                val other = first.second
                if (cards[first.first].first == v) {
                    found++
                    for (x in listOf(t, other)) {
                        x.tag = true
                        x.background = shape(green, 16)
                        x.bounce()
                    }
                    info.text = "✅ ${forms(v)} · ${v.uz}"
                    feedback(true, spoken(v))
                    if (found == verbs.size) later(2000) {
                        finishScreen(l, "memory", minOf(100, verbs.size * 160 / maxOf(moves, 1)), "Ajoyib xotira!", "Urinishlar: $moves")
                    }
                } else {
                    busy = true
                    Sfx.bad()
                    later(1100) {
                        for (x in listOf(t, other)) {
                            x.text = "❓"
                            x.setTextColor(Color.WHITE)
                            x.background = closed()
                        }
                        busy = false
                    }
                }
            }
            val p = LinearLayout.LayoutParams(0, dp(78), 1f)
            p.setMargins(dp(4), 0, dp(4), 0)
            row.addView(t, p)
        }
        show(col)
    }

    /** Osmonga uchayotgan sharlar: to'g'ri shaklni yoring */
    private fun showBalloons(l: Int) {
        val targets = lessons[l].flatMap { listOf(it to 2, it to 3) }.shuffled()
        var i = 0
        var score = 0
        var lives = 3
        val root = vertical()
        root.setBackgroundColor(Color.parseColor("#DBF1FF"))
        root.setPadding(dp(18), dp(16), dp(18), 0)
        header("Sharlarni yoring", root) { showLesson(l) }
        val status = tv("", 16f)
        val question = tv("", 24f, ink, true, true)
        val sky = FrameLayout(this)
        root.addView(status, lp())
        root.addView(question, lp(8))
        root.addView(sky, LinearLayout.LayoutParams(MATCH, 0, 1f))
        screen(root)

        val anims = mutableListOf<ObjectAnimator>()
        fun clear() {
            anims.forEach { it.removeAllListeners(); it.cancel() }
            anims.clear()
            sky.removeAllViews()
        }
        running.add { clear() }

        fun wave() {
            clear()
            if (lives == 0 || i == targets.size) {
                finishScreen(l, "balloon", score * 100 / targets.size,
                    if (lives == 0) "Jonlar tugadi" else "Sharlar tugadi!", "Yorildi: $score / ${targets.size}")
                return
            }
            val (v, form) = targets[i]
            val right = if (form == 2) v.v2 else v.v3
            status.text = "${"❤️".repeat(lives)}    🎈 $score    ${i + 1}/${targets.size}"
            question.text = "${v.v1} (${v.uz}) → V$form ?"
            val wrong = (listOf(Pron.regular(v.v1)) + lessons[l].flatMap { listOf(it.v1, it.v2, it.v3) }.shuffled())
                .distinct().filter { x -> x != right && x !in right.split("/") && right !in x.split("/") }.take(2)
            var over = false
            fun end(ok: Boolean) {
                if (over) return
                over = true
                i++
                if (ok) score++ else lives--
                question.text = (if (ok) "✅ " else "❌ ") + forms(v)
                feedback(ok, spoken(v))
                anims.forEach { it.pause() }
                later(1900) { wave() }
            }
            val colors = listOf("#F43F5E", "#8B5CF6", "#F59E0B").shuffled()
            val h = sky.height.toFloat()
            val w = sky.width / 3
            (wrong + right).shuffled().forEachIndexed { k, word ->
                val b = tv(word, 17f, Color.WHITE, true, true)
                val d = GradientDrawable()
                d.shape = GradientDrawable.OVAL
                d.setColor(Color.parseColor(colors[k]))
                b.background = d
                val p = FrameLayout.LayoutParams(w - dp(8), dp(124))
                p.leftMargin = k * w + dp(4)
                sky.addView(b, p)
                b.translationY = h
                b.setOnClickListener {
                    if (over) return@setOnClickListener
                    Sfx.pop()
                    b.animate().scaleX(1.6f).scaleY(1.6f).alpha(0f).setDuration(180).start()
                    end(word == right)
                }
                val a = ObjectAnimator.ofFloat(b, "translationY", h, -dp(130).toFloat())
                a.duration = 7000L + k * 400
                a.startDelay = (Math.random() * 600).toLong()
                a.interpolator = LinearInterpolator()
                if (word == right) a.addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) = end(false)
                })
                anims.add(a)
                a.start()
            }
        }
        sky.post { wave() }
    }

    /** 45 soniya: shakllar to'g'ri yozilganmi? */
    private fun showBlitz(l: Int) {
        val verbs = lessons[l]
        var score = 0
        var errors = 0
        var combo = 0
        var truth = true
        var current = verbs[0]
        var locked = false
        val col = vertical()
        header("Chaqmoq raund", col) { showLesson(l) }
        val status = tv("", 18f, ink, true, true)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        bar.max = 450
        val c = card()
        val word = tv("", 28f, ink, true, true)
        val uz = tv("", 15f, muted, false, true)
        c.addView(word)
        c.addView(uz, lp(10))
        col.addView(status, lp())
        col.addView(bar, lp(8, dp(12)))
        col.addView(c, lp(20))

        fun ask() {
            locked = false
            current = verbs.random()
            truth = Math.random() < 0.5
            val shown = mutableListOf(current.v1, current.v2, current.v3)
            if (!truth) {
                val spot = 1 + (Math.random() * 2).toInt()
                val others = listOf(Pron.regular(current.v1), current.v1, current.v2, current.v3)
                val real = shown[spot].split("/")
                shown[spot] = others.filter { x -> x.split("/").none { it in real } }.random()
            }
            word.text = shown.joinToString("\n")
            uz.text = current.uz
            c.background = raised(Color.WHITE, line)
        }

        fun answer(yes: Boolean) {
            if (locked) return
            locked = true
            val ok = yes == truth
            if (ok) {
                combo++
                score++
            } else {
                combo = 0
                errors++
                c.shake()
            }
            feedback(ok)
            c.background = shape(if (ok) green else Color.parseColor("#FFC9CC"))
            status.text = "✅ $score   ❌ $errors" + if (combo >= 3) "   🔥 x$combo" else ""
            uz.text = "${forms(current)} · ${current.uz}"
            later(if (ok) 450L else 1500L) { ask() }
        }

        val row = LinearLayout(this)
        val p = LinearLayout.LayoutParams(0, dp(84), 1f)
        p.setMargins(dp(4), 0, dp(4), 0)
        row.addView(button("✅ To'g'ri", Color.parseColor("#22C55E"), Color.parseColor("#15803D")) { answer(true) }, p)
        row.addView(button("❌ Xato", red, shade(red)) { answer(false) }, p)
        col.addView(row, lp(24))
        status.text = "✅ 0   ❌ 0"
        show(col)
        ask()
        val timer = object : CountDownTimer(45000, 100) {
            override fun onTick(left: Long) {
                bar.progress = (left / 100).toInt()
            }

            override fun onFinish() {
                val total = score + errors
                val pct = if (total == 0) 0 else score * 100 / total * minOf(score, 10) / 10
                finishScreen(l, "blitz", pct, "Vaqt tugadi!", "To'g'ri: $score · Xato: $errors\n100% uchun: 10+ to'g'ri, xatosiz")
            }
        }
        running.add { timer.cancel() }
        timer.start()
    }

    /** Ajdaho jangi: har to'g'ri javob zarba, har xato bitta yurakni oladi */
    private fun showBoss(l: Int) {
        val verbs = lessons[l]
        val queue = ArrayDeque(verbs.flatMap { listOf(it to 2, it to 3) }.shuffled())
        val total = queue.size
        var lives = 3
        var hits = 0
        var mistakes = 0

        fun round() {
            val (v, form) = queue.first()
            val right = (if (form == 2) v.v2 else v.v3)
            val col = vertical()
            header("Ajdaho jangi", col) { showLesson(l) }
            val dragon = tv("🐉", 90f, ink, true, true)
            col.addView(dragon, lp())
            col.addView(progressRow((total - hits) * 100 / total), lp())
            col.addView(tv("Sizning joningiz: ${"❤️".repeat(lives)}", 17f, ink, true, true), lp(6))
            prompt(col, "${if (form == 2) "V2 (Past Simple)" else "V3 (Past Participle)"} ni yozib zarba bering", "${v.v1}\n${v.uz}")
            val input = EditText(this)
            input.hint = "Javob"
            input.setSingleLine(true)
            input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            input.setTextColor(ink)
            input.setHintTextColor(muted)
            input.background = shape(Color.WHITE, 16, line)
            input.setPadding(dp(16), dp(14), dp(16), dp(14))
            col.addView(input, lp(12))
            val note = tv("", 17f, ink, true, true)
            var locked = false
            col.addView(button("⚔️ Zarba!", Color.parseColor("#EF4444"), Color.parseColor("#B91C1C")) {
                val x = input.text.toString().trim().lowercase()
                if (locked) return@button
                if (x.isEmpty()) {
                    toast("Javobni yozing")
                    return@button
                }
                locked = true
                val ok = x == right || x in right.split("/")
                val task = queue.removeFirst()
                if (ok) {
                    hits++
                    dragon.text = "💥"
                    dragon.shake()
                    note.text = "✅ Zarba tegdi!"
                } else {
                    lives--
                    mistakes++
                    queue.addLast(task)
                    dragon.text = "🔥"
                    dragon.bounce()
                    note.text = "❌ ${forms(v)}"
                }
                feedback(ok, spoken(v))
                later(2000) {
                    if (lives == 0 || queue.isEmpty()) {
                        val pct = if (lives == 0) hits * 100 / total / 2 else total * 100 / (total + mistakes)
                        finishScreen(l, "boss", pct, if (lives == 0) "Ajdaho yutdi" else "Ajdaho yengildi! 🗡", "Zarbalar: $hits / $total")
                    } else round()
                }
            }, lp(12))
            col.addView(note, lp(10))
            show(col)
        }
        round()
    }

    // ---------- Tinglash, gap tuzish, speaking ----------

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
        words.any { Speech.near(w, it) } || homophones[w]?.split(" ")?.any { it in words } == true
    }

    private fun speakTask(col: LinearLayout, v: Verb, s: Sentence, done: (Boolean, String) -> Unit) {
        val three = v.v1.length % 2 == 0
        if (three) prompt(col, "Uch shaklini ayting: ${v.uz}", forms(v), "${v.v1}, ${v.v2}, ${v.v3}")
        else prompt(col, "Gapni ayting: ${s.uz}", s.en, s.en)
        val heard = tv("", 15f, muted, false, true)
        col.addView(button("🎤 Gapirish") {
            Speech.target = if (three) "${v.v1} ${v.v2} ${v.v3}".replace("/", " ") else s.en
            listen { text ->
                val words = text.lowercase().split(Regex("[^a-z']+")).toSet()
                val ok = if (three) listOf(v.v1, v.v2, v.v3).count { heardWord(words, it) } >= 2
                else Speech.score(s.en, text) >= 40 &&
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
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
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
            Speech.best(data)?.let { speechCb?.invoke(it) }
        }
    }
}
