package com.gonzalowebdev.dcrecorder

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import java.io.File
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Metrónomo con tic sonoro opcional; el callback se entrega siempre en el hilo principal. */
class Metronome(context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val pool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()
    private val hi: Int
    private val lo: Int
    @Volatile private var running = false
    private var thread: Thread? = null

    init {
        hi = pool.load(clickFile(context, "click_hi.wav", 1600.0).absolutePath, 1)
        lo = pool.load(clickFile(context, "click_lo.wav", 1000.0).absolutePath, 1)
    }

    private fun clickFile(ctx: Context, name: String, freq: Double): File {
        val f = File(ctx.cacheDir, name)
        if (!f.exists()) {
            val n = (WavRecorder.RATE * 0.04).toInt()
            val pcm = ByteArray(n * 2)
            for (i in 0 until n) {
                val env = exp(-i / (n / 6.0))
                val v = (sin(2 * PI * freq * i / WavRecorder.RATE) * env * 0.9 * 32767).toInt()
                pcm[2 * i] = (v and 0xFF).toByte()
                pcm[2 * i + 1] = ((v shr 8) and 0xFF).toByte()
            }
            writeWav(f, pcm)
        }
        return f
    }

    /** onBeat(índice absoluto desde 0, tiempo dentro del compás). */
    fun start(bpm: Int, beatsPerBar: Int, sound: Boolean, onBeat: (Int, Int) -> Unit) {
        stop()
        running = true
        thread = Thread {
            val beatNs = 60_000_000_000L / bpm
            var next = System.nanoTime()
            var i = 0
            while (running) {
                val wait = next - System.nanoTime()
                if (wait > 0) {
                    try {
                        Thread.sleep(wait / 1_000_000, (wait % 1_000_000).toInt())
                    } catch (e: InterruptedException) {
                        break
                    }
                }
                if (!running) break
                val inBar = i % beatsPerBar
                if (sound) pool.play(if (inBar == 0) hi else lo, 1f, 1f, 1, 0, 1f)
                val idx = i
                main.post { if (running) onBeat(idx, inBar) }
                i++
                next += beatNs
            }
        }.also { it.start() }
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
    }

    fun release() {
        stop()
        pool.release()
    }
}
