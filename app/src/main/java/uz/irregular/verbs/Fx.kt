package uz.irregular.verbs

import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import android.graphics.Paint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Ovoz effektlari: fayl kerak emas, tovush kodning o'zida yasaladi. */
object Sfx {
    private const val RATE = 22050
    private val main = Handler(Looper.getMainLooper())

    // Yumshoq, qo'ng'iroqchadek ovozlar: (chastota, boshlanish ms)
    private val good by lazy { chime(listOf(523 to 0, 659 to 90, 784 to 180), 520, 0.22) }
    private val bad by lazy { chime(listOf(392 to 0, 330 to 150), 450, 0.16) }
    private val pop by lazy { chime(listOf(880 to 0), 70, 0.10) }
    private val win by lazy { chime(listOf(523 to 0, 659 to 120, 784 to 240, 1047 to 360), 900, 0.18) }

    fun good() = play(good)
    fun bad() = play(bad)
    fun pop() = play(pop)
    fun win() = play(win)

    /** Har bir nota ohista boshlanib, asta so'nadi */
    private fun chime(notes: List<Pair<Int, Int>>, totalMs: Int, volume: Double): ShortArray {
        val mix = DoubleArray(RATE * totalMs / 1000)
        for ((hz, startMs) in notes) {
            val from = RATE * startMs / 1000
            val len = mix.size - from
            for (i in 0 until len) {
                val t = i.toDouble() / RATE
                val attack = min(1.0, i / (RATE * 0.012))
                val release = min(1.0, (len - i) / (RATE * 0.03))
                val wave = sin(2 * PI * hz * t) + 0.15 * sin(4 * PI * hz * t)
                mix[from + i] += wave * attack * release * exp(-t * 7)
            }
        }
        return ShortArray(mix.size) { (mix[it] * volume * 32767).coerceIn(-32767.0, 32767.0).toInt().toShort() }
    }

    private fun play(data: ShortArray) {
        try {
            val t = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(data.size * 2)
                .build()
            t.write(data, 0, data.size)
            t.play()
            main.postDelayed({ t.release() }, data.size * 1000L / RATE + 200)
        } catch (e: Exception) {
            // ovoz chiqmasa ham mashq davom etadi
        }
    }
}

/** Javob noto'g'ri bo'lganda silkinish */
fun View.shake() {
    ObjectAnimator.ofFloat(this, "translationX", 0f, -24f, 24f, -18f, 18f, -8f, 8f, 0f)
        .setDuration(420).start()
}

/** To'g'ri javobda sakrash */
fun View.bounce() {
    animate().scaleX(1.08f).scaleY(1.08f).setDuration(110).withEndAction {
        animate().scaleX(1f).scaleY(1f).setDuration(140).start()
    }.start()
}

/** Yutuq ekrani uchun konfetti */
class Confetti(context: Context) : View(context) {
    private val colors = listOf("#FF5C8A", "#FFD23F", "#3BCEAC", "#16A8FF", "#8B5CF6").map { Color.parseColor(it) }
    private val bits = List(90) { floatArrayOf(Random.nextFloat(), Random.nextFloat(), 0.25f + Random.nextFloat(), Random.nextFloat()) }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val start = SystemClock.uptimeMillis()

    override fun onDraw(canvas: Canvas) {
        val t = (SystemClock.uptimeMillis() - start) / 1000f
        if (t > 4f) return
        val d = resources.displayMetrics.density
        bits.forEachIndexed { i, b ->
            val x = b[0] * width + sin(t * 4 + b[3] * 7) * 14 * d
            val y = -b[1] * height * 0.6f + t * b[2] * height * 0.7f
            paint.color = colors[i % colors.size]
            canvas.drawRect(x, y, x + 8 * d, y + 13 * d, paint)
        }
        postInvalidateOnAnimation()
    }
}

/** Bosilganda tugma biroz botadi */
fun View.pressable() {
    setOnTouchListener { v, e ->
        when (e.action) {
            MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(70).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
        }
        false
    }
}

/** Pastdan sirg'alib chiqish */
fun View.enter(delay: Long) {
    alpha = 0f
    translationY = 60f
    animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(260).start()
}

/** Orqa fon: och rangli shakllar naqshi */
class Pattern(private val d: Float) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val colors = listOf("#C4B5FD", "#7DD3FC", "#F9A8D4", "#86EFAC").map { Color.parseColor(it) }

    override fun draw(canvas: Canvas) {
        canvas.drawColor(Color.parseColor("#F5F5FD"))
        val step = 74 * d
        val r = 9 * d
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3 * d
        var row = 0
        var y = step / 2
        while (y < bounds.height()) {
            var x = if (row % 2 == 0) step / 2 else step
            var col = 0
            while (x < bounds.width()) {
                paint.color = colors[(row + col) % colors.size]
                paint.alpha = 70
                when ((row * 3 + col) % 3) {
                    0 -> canvas.drawCircle(x, y, r, paint)
                    1 -> canvas.drawRect(x - r, y - r, x + r, y + r, paint)
                    else -> {
                        canvas.drawLine(x - r, y - r, x + r, y + r, paint)
                        canvas.drawLine(x - r, y + r, x + r, y - r, paint)
                    }
                }
                x += step
                col++
            }
            y += step
            row++
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}
