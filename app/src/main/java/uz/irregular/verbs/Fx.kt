package uz.irregular.verbs

import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Ovoz effektlari: fayl kerak emas, tovush kodning o'zida yasaladi. */
object Sfx {
    private const val RATE = 22050
    private val main = Handler(Looper.getMainLooper())

    private val good by lazy { tone(listOf(784 to 90, 1047 to 90, 1319 to 180), false) }
    private val bad by lazy { tone(listOf(220 to 160, 165 to 260), true) }
    private val pop by lazy { tone(listOf(660 to 45, 990 to 45), false) }
    private val win by lazy { tone(listOf(523 to 110, 659 to 110, 784 to 110, 1047 to 340), false) }

    fun good() = play(good)
    fun bad() = play(bad)
    fun pop() = play(pop)
    fun win() = play(win)

    private fun tone(notes: List<Pair<Int, Int>>, buzz: Boolean): ShortArray {
        val out = ArrayList<Short>()
        for ((hz, ms) in notes) {
            val n = RATE * ms / 1000
            for (i in 0 until n) {
                var s = sin(2 * PI * hz * i / RATE)
                if (buzz) s = 0.6 * s + 0.25 * sin(2 * PI * hz * 3 * i / RATE)
                val fade = min(1.0, min(i, n - i) / 200.0)
                out.add((s * fade * 12000).toInt().toShort())
            }
        }
        return out.toShortArray()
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
