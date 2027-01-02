package uz.irregular.verbs

import android.Manifest
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.BackgroundColorSpan
import android.text.style.ClickableSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.Locale

/** Hikoyalarni o'qituvchidek chiroyli o'qishni mashq qilish. */
class StoryActivity : Activity() {

    private class Line(val from: Int, val to: Int, val en: String, val uz: String) {
        val plain = en.replace("/ ", "")
    }

    private val ink = Color.parseColor("#2B0A4A")
    private val muted = Color.parseColor("#7A7194")
    private val soft = Color.parseColor("#D5D8EA")
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private class Story(val title: String, val text: String, val audio: String, val testKey: String, val words: List<Pair<String, String>>)

    private val stories = listOf(
        Story("⚾ Baseball Pig 🐷", "story.txt", "story.m4a", "test", listOf(
            "practices" to "prektisiz", "baseball" to "beysbol", "hitter" to "hiter", "famous" to "feymes",
            "direct flight" to "dayrekt flayt", "drives" to "drayvz", "Stadium" to "steydiom", "Yankees" to "yenkiz",
            "reject" to "rijekt", "manager" to "menejer", "amazing" to "emeyzing", "finally" to "faynali",
            "get a grip" to "get e grip", "newspaper" to "nyuzpeyper", "immediately" to "imiidiotli",
            "impressed" to "imprest", "hire" to "hayer", "raise" to "reyz", "million" to "milyon"
        )),
        Story("🐛 Starving Bug 🍔", "bug.txt", "bug.m4a", "test_bug", listOf(
            "starving" to "starving · juda och", "restaurant" to "restront · restoran",
            "hostess" to "houstis · mehmon kutib oluvchi", "waitress" to "veytris · ofitsiant ayol",
            "waitress'll" to "veytrisl · waitress will", "shortly" to "shortli · tez orada",
            "french fries" to "french frayz · kartoshka fri", "puts down" to "puts daun · qo'yadi",
            "waves his hands" to "veyvz hiz hendz · qo'l silkitadi", "attention" to "etenshn · e'tibor",
            "I'd like" to "ayd layk · men istayman", "vegetable" to "vejtebl · sabzavot",
            "that's it" to "dets it · shu, boshqa yo'q", "check on" to "chek on · xabar olmoq",
            "immediately" to "imiidiotli · darhol", "throws" to "θrouz · otadi",
            "outta" to "auta · out of", "upset" to "apset · xafa", "I'm full" to "aym ful · to'ydim",
            "at last" to "et last · nihoyat"
        )),
        Story("😈 Evil English Teacher", "evil.txt", "evil.m4a", "test_evil", listOf(
            "evil" to "iivl · juda yomon, yovuz", "as well as" to "ez vel ez · shuningdek",
            "as soon as" to "ez suun ez · ...shi bilanoq", "go ahead" to "gou ehed · qani, boshla",
            "in other words" to "in aðer vərdz · boshqacha aytganda", "hard" to "haard · qattiq",
            "miserable" to "mizerebl · g'amgin, baxtsiz", "hate" to "heyt · yomon ko'rmoq",
            "cell phone" to "sel foun · qo'l telefoni", "dials" to "dayelz · raqam teradi",
            "I'll be right there" to "ayl bi rayt ðer · hozir yetib boraman", "speeds" to "spiidz · tez haydaydi",
            "bursts" to "børsts · otilib kiradi", "bastard" to "basterd · ablah (qo'pol so'kish)",
            "beaten" to "biitn · yengilgan", "It's up to you" to "its ap tu yu · o'zing bilasan",
            "cheer" to "chiir · xursandlikdan qichqirmoq"
        ))
    )
    private var story = stories[0]
    private var lines: List<Line> = emptyList()
    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var recorder: MediaRecorder? = null
    private var mine: MediaPlayer? = null
    private var speed = 0.85f
    private var back: (() -> Unit)? = null
    private var onHeard: ((String) -> Unit)? = null

    private val recordFile get() = File(cacheDir, "men.m4a")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#F5F5FD")
        window.navigationBarColor = Color.parseColor("#F5F5FD")
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        prefs = getSharedPreferences("story", Context.MODE_PRIVATE)
        speed = prefs.getFloat("speed", 0.85f)
        tts = TextToSpeech(this) { st ->
            if (st == TextToSpeech.SUCCESS) {
                tts?.setLanguage(Locale.US)
                tts?.setSpeechRate(0.65f)
            }
        }
        showStories()
    }

    override fun onPause() {
        stopAll()
        super.onPause()
    }

    override fun onDestroy() {
        stopAll()
        player?.release()
        tts?.shutdown()
        player = null
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        val b = back
        if (b == null) super.onBackPressed() else b()
    }

    // ---------- Ovoz ----------

    private fun stopAll() {
        handler.removeCallbacksAndMessages(null)
        player?.let {
            it.setOnSeekCompleteListener(null)
            if (it.isPlaying) it.pause()
        }
        stopRecording()
        mine?.release()
        mine = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /** from..to oralig'ini tanlangan tezlikda chaladi (ovoz balandligi o'zgarmaydi) */
    private fun play(from: Int, to: Int, tick: (Int) -> Unit = {}, done: () -> Unit = {}) {
        val p = player ?: return
        handler.removeCallbacksAndMessages(null)
        if (p.isPlaying) p.pause()
        p.setOnSeekCompleteListener {
            it.setOnSeekCompleteListener(null)
            it.start()
            it.playbackParams = PlaybackParams().setSpeed(speed).setPitch(1f)
            val watch = object : Runnable {
                override fun run() {
                    if (it.currentPosition >= to || !it.isPlaying) {
                        if (it.isPlaying) it.pause()
                        done()
                    } else {
                        tick(it.currentPosition)
                        handler.postDelayed(this, 30)
                    }
                }
            }
            handler.postDelayed(watch, 60)
        }
        if (Build.VERSION.SDK_INT >= 26) p.seekTo(from.toLong(), MediaPlayer.SEEK_CLOSEST) else p.seekTo(from)
    }

    private fun play(l: Line, done: () -> Unit = {}) = play(l.from, l.to, {}, done)

    private fun startRecording(): Boolean {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 5)
            return false
        }
        return try {
            @Suppress("DEPRECATION")
            val r = MediaRecorder()
            recorder = r
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44100)
            r.setAudioEncodingBitRate(96000)
            r.setOutputFile(recordFile.absolutePath)
            r.prepare()
            r.start()
            true
        } catch (e: Exception) {
            stopRecording()
            toast("Mikrofon ishlamadi")
            false
        }
    }

    private fun stopRecording() {
        val r = recorder ?: return
        recorder = null
        try {
            r.stop()
        } catch (e: Exception) {
            recordFile.delete()
        }
        r.release()
    }

    private fun playMine(done: () -> Unit = {}) {
        if (!recordFile.exists()) {
            toast("Avval ovozingizni yozing")
            return
        }
        mine?.release()
        mine = MediaPlayer().apply {
            setDataSource(recordFile.absolutePath)
            setOnCompletionListener { done() }
            prepare()
            start()
        }
    }

    // ---------- Ko'rinish ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun shape(fill: Int, stroke: Int? = null): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(fill)
        d.cornerRadius = dp(18).toFloat()
        if (stroke != null) d.setStroke(dp(2), stroke)
        return d
    }

    private fun tv(s: String, size: Float, color: Int = ink, bold: Boolean = true): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        return t
    }

    private fun lp(top: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(MATCH, WRAP)
        p.topMargin = dp(top)
        return p
    }

    private fun vertical() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun button(label: String, color: String, click: (TextView) -> Unit): TextView {
        val t = tv(label, 17f, Color.WHITE)
        t.gravity = Gravity.CENTER
        t.background = shape(Color.parseColor(color))
        t.setPadding(dp(10), dp(15), dp(10), dp(15))
        t.setOnClickListener { click(t) }
        t.pressable()
        return t
    }

    private fun card(text: String, size: Float = 22f): Pair<LinearLayout, TextView> {
        val c = vertical()
        c.background = shape(Color.WHITE, soft)
        c.setPadding(dp(18), dp(18), dp(18), dp(18))
        val t = tv(text, size)
        c.addView(t)
        return c to t
    }

    private fun page(title: String, goBack: () -> Unit): LinearLayout {
        stopAll()
        back = goBack
        val col = vertical()
        col.setPadding(dp(18), dp(16), dp(18), dp(28))
        val h = tv("←  $title", 20f)
        h.setPadding(0, dp(6), 0, dp(10))
        h.setOnClickListener { goBack() }
        col.addView(h, lp())
        return col
    }

    private fun show(col: LinearLayout): ScrollView {
        val s = ScrollView(this)
        s.isFillViewport = true
        s.background = Pattern(resources.displayMetrics.density)
        s.addView(col)
        setContentView(s)
        return s
    }

    private fun speedRow(col: LinearLayout) {
        col.addView(tv("Tezlik", 13f, muted), lp(8))
        val row = LinearLayout(this)
        val buttons = mutableListOf<Pair<Float, TextView>>()
        fun paint() = buttons.forEach { (v, t) ->
            t.background = shape(if (v == speed) Color.parseColor("#7C3AED") else Color.WHITE, soft)
            t.setTextColor(if (v == speed) Color.WHITE else ink)
        }
        for ((v, name) in listOf(0.7f to "🐢\nSekin", 0.78f to "👌\nMos", 0.85f to "🚶\nO'rtacha", 1f to "🎙\nAsl")) {
            val t = tv(name, 13f)
            t.gravity = Gravity.CENTER
            t.setPadding(0, dp(10), 0, dp(10))
            t.setOnClickListener {
                speed = v
                prefs.edit().putFloat("speed", v).apply()
                paint()
            }
            buttons.add(v to t)
            val p = LinearLayout.LayoutParams(0, WRAP, 1f)
            p.setMargins(dp(3), 0, dp(3), 0)
            row.addView(t, p)
        }
        paint()
        col.addView(row, lp(6))
    }

    private fun stars(key: String): String {
        val b = prefs.getInt(key, -1)
        return if (b < 0) "" else "  ·  eng yaxshi $b%"
    }

    private fun open(st: Story) {
        stopAll()
        player?.release()
        story = st
        lines = assets.open(st.text).bufferedReader().readLines().mapNotNull {
            val p = it.split("|")
            if (p.size < 4) null else Line(p[0].toInt(), p[1].toInt(), p[2], p[3])
        }
        player = MediaPlayer().apply {
            assets.openFd(st.audio).use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            prepare()
        }
        showMenu()
    }

    private fun showStories() {
        val col = page("Chiroyli o'qish") { finish() }
        back = null
        col.addView(tv("Hikoyani tanlang", 15f, muted), lp())
        val colors = listOf("#7C3AED", "#059669", "#0284C7", "#D97706")
        stories.forEachIndexed { i, st ->
            col.addView(button(st.title, colors[i % colors.size]) { open(st) }, lp(14))
        }
        show(col)
    }

    private fun showMenu() {
        val col = page("Chiroyli o'qish") { showStories() }
        col.addView(tv(story.title, 28f), lp())
        col.addView(tv("${lines.size} ta gap · o'qituvchi ovozi bilan. Tartib bilan bajaring:", 14f, muted), lp(4))
        val items = listOf(
            Triple("1. 🗣 Qiyin so'zlar", "Avval talaffuzi qiyin so'zlarni o'rganing", "#D97706") to { showWords() },
            Triple("2. 🎧 Gapma-gap", "Eshiting, o'qing, yozib solishtiring", "#7C3AED") to { showRepeat(0) },
            Triple("3. 👥 Birga o'qish", "O'qituvchi bilan bir vaqtda o'qing", "#0284C7") to { showShadow() },
            Triple("4. 🎯 Talaffuz testi", "Telefon sizni qanchalik tushunishini tekshiring${stars(story.testKey)}", "#DC2626") to { showTest(0, mutableListOf()) },
            Triple("5. 🎙 To'liq o'qish", "Butun matnni yozib oling va eshiting", "#059669") to { showFull() }
        )
        for ((info, go) in items) {
            val (title, desc, color) = info
            val c = vertical()
            c.background = shape(Color.parseColor(color))
            c.setPadding(dp(18), dp(16), dp(18), dp(16))
            c.addView(tv(title, 19f, Color.WHITE))
            c.addView(tv(desc, 14f, Color.WHITE, false), lp(4))
            c.setOnClickListener { go() }
            c.pressable()
            col.addView(c, lp(12))
        }
        col.addView(button("⭐ Yodlayotgan so'zlarim (${marked("words_learn").size})", "#EA580C") { showMyWords() }, lp(12))
        val tips = card("✨ Chiroyli o'qish sirlari", 16f).first
        tips.addView(tv("• / belgisida nafas oling\n• Nuqtada ovozni pasaytiring\n• ! va qo'shtirnoq ichini his bilan o'qing\n• Shoshilmang: sekin va aniq o'qing", 14f, ink, false), lp(8))
        col.addView(tips, lp(16))
        show(col)
    }

    // ---------- Qiyin so'zlar ----------

    private var tts: TextToSpeech? = null

    private fun showWords() {
        val col = page("Qiyin so'zlar") { showMenu() }
        col.addView(tv("Bosib eshiting (telefon ovozi), keyin 3 marta takrorlang", 14f, muted, false), lp())
        for ((en, uz) in story.words) {
            val c = card("🔊 $en", 20f).first
            c.addView(tv(uz, 16f, Color.parseColor("#0A7BF5")), lp(4))
            c.setOnClickListener { tts?.speak(en, TextToSpeech.QUEUE_FLUSH, null, "w") }
            c.pressable()
            col.addView(c, lp(8))
        }
        show(col)
    }

    // ---------- 1. Tinglab takrorlash ----------

    private fun showRepeat(i: Int) {
        val l = lines[i]
        val col = page("Takrorlash  ${i + 1}/${lines.size}") { showMenu() }
        val (c, _) = card(l.en, 24f)
        c.addView(tv(l.uz, 15f, muted, false), lp(12))
        col.addView(c, lp(4))
        col.addView(tv("/ belgisida o'qituvchi to'xtaydi", 12f, muted, false), lp(6))
        speedRow(col)
        col.addView(button("🔊 O'qituvchi", "#7C3AED") {
            stopRecording()
            play(l)
        }, lp(14))
        recordFile.delete()
        col.addView(button("⏺ Ovozimni yozish", "#DC2626") { t ->
            if (recorder == null) {
                player?.let { if (it.isPlaying) it.pause() }
                if (startRecording()) t.text = "⏹ Yozishni to'xtatish"
            } else {
                stopRecording()
                t.text = "⏺ Ovozimni yozish"
            }
        }, lp(10))
        col.addView(button("⚖️ Solishtirish: o'qituvchi, keyin men", "#0284C7") {
            if (recorder != null) toast("Avval yozishni to'xtating")
            else if (!recordFile.exists()) toast("Avval ovozingizni yozing")
            else play(l) { playMine() }
        }, lp(10))
        val row = LinearLayout(this)
        val a = LinearLayout.LayoutParams(0, WRAP, 1f)
        a.rightMargin = dp(6)
        val b = LinearLayout.LayoutParams(0, WRAP, 1f)
        b.leftMargin = dp(6)
        row.addView(button("← Oldingi", "#64748B") { if (i > 0) showRepeat(i - 1) }, a)
        row.addView(button("Keyingi →", "#059669") { if (i + 1 < lines.size) showRepeat(i + 1) else showMenu() }, b)
        col.addView(row, lp(16))
        show(col)
        play(l)
    }

    // ---------- 2. Soya usuli ----------

    private fun showShadow() {
        val col = page("Soya usuli") { showMenu() }
        speedRow(col)
        val texts = mutableListOf<View>()
        val sentences = mutableListOf<Pair<TextView, String>>()
        var from = 0
        lateinit var scroller: ScrollView
        var current = -1
        fun light(k: Int) {
            if (k == current) return
            texts.getOrNull(current)?.background = shape(Color.WHITE, soft)
            current = k
            val t = texts[k]
            t.background = shape(Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"))
            scroller.smoothScrollTo(0, maxOf(0, t.top - dp(160)))
        }
        fun start(k: Int) {
            from = k
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            light(k)
            play(lines[k].from, lines.last().to, { ms ->
                val now = lines.indexOfLast { it.from <= ms }
                if (now >= from) light(now)
            }, { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) })
        }
        fun tapWord(word: String) {
            val playing = player?.isPlaying == true
            val at = current
            stopAll()
            wordCard(word) {
                for ((t, en) in sentences) paintWords(t, en) { tapWord(it) }
                if (playing && at >= 0) start(at)
            }
        }
        col.addView(button("▶ Boshidan o'qish", "#0284C7") { start(0) }, lp(12))
        col.addView(button("⏸ To'xtatish", "#64748B") { stopAll() }, lp(8))
        col.addView(tv("▶ — shu gapdan o'qiydi. Istalgan so'zni bossangiz, ma'nosi chiqadi", 13f, muted, false), lp(10))
        lines.forEachIndexed { k, l ->
            val row = LinearLayout(this)
            row.background = shape(Color.WHITE, soft)
            row.setPadding(dp(6), dp(6), dp(12), dp(6))
            val go = tv("▶", 16f, Color.parseColor("#0284C7"))
            go.setPadding(dp(8), dp(6), dp(12), dp(6))
            go.setOnClickListener { start(k) }
            row.addView(go)
            val t = tv(l.en, 17f)
            t.setPadding(0, dp(6), 0, dp(6))
            t.movementMethod = LinkMovementMethod.getInstance()
            t.highlightColor = Color.TRANSPARENT
            sentences.add(t to l.en)
            paintWords(t, l.en) { word -> tapWord(word) }
            row.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f))
            row.setOnClickListener { start(k) }
            texts.add(row)
            col.addView(row, lp(8))
        }
        scroller = show(col)
    }

    // ---------- Bosiladigan so'zlar ----------

    private val wordPattern = Regex("[A-Za-z0-9$]+(?:['’-][A-Za-z]+)*")

    /** so'z -> (o'qilishi, o'zbekcha) */
    private val glossary: Map<String, Pair<String, String>> by lazy {
        assets.open("glossary.txt").bufferedReader().readLines().mapNotNull {
            val p = it.split("|")
            if (p.size < 3) null else p[0] to (p[1] to p[2])
        }.toMap()
    }

    private fun marked(set: String): Set<String> = prefs.getStringSet(set, null) ?: emptySet()

    private fun mark(word: String, learn: Boolean) {
        val toLearn = HashSet(marked("words_learn"))
        val known = HashSet(marked("words_know"))
        toLearn.remove(word)
        known.remove(word)
        if (learn) toLearn.add(word) else known.add(word)
        prefs.edit().putStringSet("words_learn", toLearn).putStringSet("words_know", known).apply()
    }

    /** Har bir so'zni bosiladigan qiladi: o'rganilayotgani sariq, bilingani yashil */
    private fun paintWords(t: TextView, text: String, tap: (String) -> Unit) {
        val toLearn = marked("words_learn")
        val known = marked("words_know")
        val span = SpannableString(text)
        for (m in wordPattern.findAll(text)) {
            val word = m.value.lowercase().replace('’', '\'')
            val from = m.range.first
            val to = m.range.last + 1
            span.setSpan(object : ClickableSpan() {
                override fun onClick(widget: View) = tap(word)
                override fun updateDrawState(ds: TextPaint) {
                    ds.color = if (word in known) Color.parseColor("#047857") else ink
                    ds.isUnderlineText = false
                }
            }, from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (word in toLearn) span.setSpan(BackgroundColorSpan(Color.parseColor("#FDBA74")), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        t.text = span
    }

    private fun say(word: String) {
        tts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, "w")
    }

    private fun wordCard(word: String, closed: () -> Unit) {
        val info = glossary[word]
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val box = vertical()
        box.background = shape(Color.WHITE, soft)
        box.setPadding(dp(20), dp(18), dp(20), dp(18))
        val head = tv("🔊 $word", 26f)
        head.gravity = Gravity.CENTER
        head.setOnClickListener { say(word) }
        box.addView(head, lp())
        if (info != null) {
            val read = tv("[${info.first}]", 15f, muted, false)
            read.gravity = Gravity.CENTER
            box.addView(read, lp(4))
            val uz = tv(info.second, 19f, Color.parseColor("#0A7BF5"))
            uz.gravity = Gravity.CENTER
            box.addView(uz, lp(10))
        }
        val row = LinearLayout(this)
        val a = LinearLayout.LayoutParams(0, WRAP, 1f)
        a.rightMargin = dp(5)
        val b = LinearLayout.LayoutParams(0, WRAP, 1f)
        b.leftMargin = dp(5)
        row.addView(button("✅ Bilaman", "#059669") { mark(word, false); dialog.dismiss() }, a)
        row.addView(button("⭐ O'rganaman", "#D97706") { mark(word, true); dialog.dismiss() }, b)
        box.addView(row, lp(16))
        dialog.setContentView(box)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setOnDismissListener { closed() }
        dialog.show()
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.9f).toInt(), WRAP)
        say(word)
    }

    private fun showMyWords() {
        val col = page("Yodlayotgan so'zlarim") { showMenu() }
        val list = marked("words_learn").sorted()
        col.addView(tv(if (list.isEmpty()) "Hozircha bo'sh. «Birga o'qish»da so'zni bosib, ⭐ O'rganaman ni tanlang."
            else "So'zni bosing: eshitasiz. «Bilaman» desangiz ro'yxatdan chiqadi.", 14f, muted, false), lp())
        for (word in list) {
            val c = card("🔊 $word", 20f).first
            glossary[word]?.let { c.addView(tv("${it.first} · ${it.second}", 15f, Color.parseColor("#0A7BF5")), lp(4)) }
            c.setOnClickListener { wordCard(word) { showMyWords() } }
            c.pressable()
            col.addView(c, lp(8))
        }
        show(col)
    }

    // ---------- Talaffuz testi va to'liq o'qish ----------

    private val numbers = listOf(
        "thirty nine" to "39", "forty seven" to "47", "twenty eight" to "28", "nineteen" to "19", "fifteen" to "15",
        "twenty" to "20", "thirty" to "30", "three" to "3", "one" to "1"
    )

    private fun words(s: String): List<String> = numbers.fold(s.lowercase().replace("-", " ")) { text, (word, digit) ->
        text.replace(Regex("\\b$word\\b"), digit)
    }
        .replace("outta", "out of").replace("waitress'll", "waitress will")
        .replace("milk shake", "milkshake").replace("mc donald", "mcdonald")
        .replace("five hundred forty", "540").replace("five hundred and forty", "540")
        .replace(Regex("\\$(\\d+)( million)?")) { "${it.groupValues[1]}${it.groupValues[2]} dollars" }
        .replace("dollars dollars", "dollars")
        .replace("every day", "everyday").replace("home runs", "homeruns")
        .replace(Regex("\\bten\\b"), "10").replace(Regex("\\btwo\\b"), "2").replace(Regex("\\bfive\\b"), "5")
        .replace("'", "")
        .split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

    /** Aytilgan so'zlar necha foiz to'g'ri va tartibda (eng uzun umumiy ketma-ketlik) */
    private fun match(want: List<String>, got: List<String>): Int {
        val t = Array(want.size + 1) { IntArray(got.size + 1) }
        for (i in want.indices) for (j in got.indices) {
            t[i + 1][j + 1] = if (Speech.near(want[i], got[j])) t[i][j] + 1 else maxOf(t[i][j + 1], t[i + 1][j])
        }
        return t[want.size][got.size] * 100 / maxOf(1, maxOf(want.size, got.size))
    }

    private fun showTest(i: Int, scores: MutableList<Int>) {
        val col = page("Talaffuz testi  ${i + 1}/${lines.size}") { showMenu() }
        if (i == lines.size) {
            val pct = scores.sum() / maxOf(1, scores.size)
            finishScreen(story.testKey, pct, if (pct >= 80) "Juda aniq o'qidingiz!" else "Yana mashq qiling", "O'rtacha aniqlik: $pct%")
            return
        }
        val l = lines[i]
        col.addView(card(l.en, 24f).first, lp(4))
        var best = 0
        val result = tv("", 16f, muted)
        col.addView(button("🎤 O'qib berish", "#DC2626") {
            player?.let { if (it.isPlaying) it.pause() }
            onHeard = { heard ->
                val pct = match(words(l.plain), words(heard))
                best = maxOf(best, pct)
                result.text = "Aniqlik: $pct%\nEshitildi: $heard"
                if (pct >= 45) Sfx.good() else Sfx.bad()
            }
            Speech.target = l.plain
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            try {
                @Suppress("DEPRECATION")
                startActivityForResult(intent, 79)
            } catch (e: Exception) {
                toast("Telefonda ovozni aniqlash topilmadi (Google ilovasi kerak)")
            }
        }, lp(14))
        col.addView(result, lp(10))
        col.addView(button("🔊 O'qituvchini eshitish", "#7C3AED") { play(l) }, lp(10))
        col.addView(button("Keyingi →", "#059669") {
            scores.add(best)
            showTest(i + 1, scores)
        }, lp(10))
        show(col)
    }

    private fun showFull() {
        val col = page("To'liq o'qish") { showMenu() }
        speedRow(col)
        val record = button("⏺ O'qishni yozib olish", "#DC2626") { t ->
            if (recorder == null) {
                stopAll()
                if (startRecording()) {
                    t.text = "⏹ Tugatdim"
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            } else {
                stopAll()
                t.text = "⏺ Qaytadan yozish"
            }
        }
        col.addView(record, lp(12))
        col.addView(button("▶ O'zimni eshitish", "#059669") {
            if (recorder != null) toast("Avval yozishni tugating") else playMine()
        }, lp(8))
        col.addView(button("🔊 O'qituvchini eshitish", "#7C3AED") {
            if (recorder != null) toast("Avval yozishni tugating")
            else play(lines.first().from, lines.last().to)
        }, lp(8))
        col.addView(card(lines.joinToString("\n\n") { it.en }, 19f).first, lp(16))
        recordFile.delete()
        show(col)
    }

    private fun finishScreen(key: String, pct: Int, title: String, note: String) {
        if (pct > prefs.getInt(key, -1)) prefs.edit().putInt(key, pct).apply()
        val col = page("Natija") { showMenu() }
        col.addView(tv(if (pct >= 80) "🏆" else "💪", 80f), lp(30))
        col.addView(tv(title, 28f), lp(10))
        col.addView(tv(note, 17f, muted), lp(8))
        col.addView(button("Davom etish", "#7C3AED") { showMenu() }, lp(28))
        val root = FrameLayout(this)
        root.background = Pattern(resources.displayMetrics.density)
        root.addView(col)
        if (pct >= 80) {
            root.addView(Confetti(this))
            Sfx.win()
        }
        setContentView(root)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 79 && resultCode == RESULT_OK) {
            Speech.best(data)?.let { onHeard?.invoke(it) }
        }
    }
}
