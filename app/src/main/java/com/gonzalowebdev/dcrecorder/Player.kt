package com.gonzalowebdev.dcrecorder

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import java.io.File

data class QItem(
    val songId: String,
    val takeId: String,
    val title: String,
    val subtitle: String,
    val path: String,
    val durationMs: Long
)

/** Reproductor interno: cola de grabaciones propias, segundo plano, velocidad, aleatorio y repetición. */
object Player {
    private var app: Context? = null
    private val main = Handler(Looper.getMainLooper())
    private var mp: MediaPlayer? = null
    private var original: List<QItem> = emptyList()

    var queue by mutableStateOf<List<QItem>>(emptyList())
        private set
    var index by mutableIntStateOf(-1)
        private set
    var playing by mutableStateOf(false)
        private set
    var positionMs by mutableIntStateOf(0)
        private set
    var durationMs by mutableIntStateOf(0)
        private set
    var speed by mutableFloatStateOf(1f)
        private set
    var shuffle by mutableStateOf(false)
        private set
    /** 0 = sin repetir, 1 = repetir cola, 2 = repetir una. */
    var repeat by mutableIntStateOf(0)
        private set

    val current: QItem? get() = queue.getOrNull(index)

    private val tick = object : Runnable {
        override fun run() {
            val p = mp
            if (p != null && playing) {
                positionMs = p.currentPosition
                main.postDelayed(this, 250)
            }
        }
    }

    fun init(ctx: Context) {
        app = ctx.applicationContext
    }

    fun playQueue(items: List<QItem>, start: Int = 0, shuffled: Boolean = shuffle) {
        val ctx = app ?: return
        if (items.isEmpty()) {
            Toast.makeText(ctx, "No hay grabaciones para reproducir", Toast.LENGTH_SHORT).show()
            return
        }
        original = items
        shuffle = shuffled
        if (shuffled) {
            val first = items[start.coerceIn(0, items.lastIndex)]
            queue = listOf(first) + (items - first).shuffled()
            load(0, true)
        } else {
            queue = items
            load(start.coerceIn(0, items.lastIndex), true)
        }
    }

    private fun load(i: Int, autoStart: Boolean) {
        val ctx = app ?: return
        releasePlayer()
        val item = queue.getOrNull(i) ?: return
        val p = MediaPlayer()
        try {
            if (!File(item.path).exists()) throw IllegalStateException("missing")
            p.setDataSource(item.path)
            p.setWakeMode(ctx, PowerManager.PARTIAL_WAKE_LOCK)
            p.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            )
            p.prepare()
        } catch (e: Exception) {
            p.release()
            Toast.makeText(ctx, "No se pudo reproducir ${item.title}", Toast.LENGTH_SHORT).show()
            playing = false
            return
        }
        p.setOnCompletionListener { onComplete() }
        mp = p
        index = i
        durationMs = p.duration
        positionMs = 0
        if (autoStart) {
            p.start()
            applySpeed()
            playing = true
            main.removeCallbacks(tick)
            main.post(tick)
            startService()
        }
        notifyChange()
    }

    private fun onComplete() {
        when {
            repeat == 2 -> { mp?.seekTo(0); mp?.start(); applySpeed() }
            index < queue.lastIndex -> load(index + 1, true)
            repeat == 1 -> load(0, true)
            else -> {
                playing = false
                positionMs = 0
                stopService()
            }
        }
    }

    fun togglePlay() {
        val p = mp ?: return
        if (playing) {
            p.pause()
            playing = false
            stopService()
        } else {
            p.start()
            applySpeed()
            playing = true
            main.removeCallbacks(tick)
            main.post(tick)
            startService()
        }
    }

    fun pause() {
        val p = mp ?: return
        if (playing) {
            p.pause()
            playing = false
            stopService()
        }
    }

    fun next() {
        if (index < queue.lastIndex) load(index + 1, true)
        else if (repeat == 1 && queue.isNotEmpty()) load(0, true)
    }

    fun prev() {
        if (positionMs > 3000 || index <= 0) seekTo(0) else load(index - 1, true)
    }

    fun jump(i: Int) {
        if (i in queue.indices) load(i, true)
    }

    fun seekTo(ms: Int) {
        mp?.seekTo(ms)
        positionMs = ms
    }

    fun changeSpeed(s: Float) {
        speed = s
        if (playing) applySpeed()
    }

    fun toggleShuffle() {
        val cur = current ?: run { shuffle = !shuffle; return }
        shuffle = !shuffle
        if (shuffle) {
            queue = listOf(cur) + (queue - cur).shuffled()
            index = 0
        } else {
            queue = original
            index = original.indexOf(cur).coerceAtLeast(0)
        }
    }

    fun cycleRepeat() {
        repeat = (repeat + 1) % 3
    }

    fun stopAll() {
        releasePlayer()
        queue = emptyList()
        original = emptyList()
        index = -1
        playing = false
        positionMs = 0
        durationMs = 0
        stopService()
    }

    private fun applySpeed() {
        val p = mp ?: return
        try {
            p.playbackParams = p.playbackParams.setSpeed(speed)
        } catch (e: Exception) {
        }
    }

    private fun releasePlayer() {
        main.removeCallbacks(tick)
        mp?.release()
        mp = null
    }

    private fun startService() {
        val ctx = app ?: return
        try {
            ContextCompat.startForegroundService(ctx, Intent(ctx, PlaybackService::class.java))
        } catch (e: Exception) {
        }
    }

    private fun stopService() {
        val ctx = app ?: return
        ctx.stopService(Intent(ctx, PlaybackService::class.java))
    }

    private fun notifyChange() {
        val ctx = app ?: return
        val cur = current ?: return
        if (playing) {
            try {
                ctx.getSystemService(android.app.NotificationManager::class.java)
                    .notify(2, buildNotification(ctx, cur.title, cur.subtitle))
            } catch (e: Exception) {
            }
        }
    }
}
