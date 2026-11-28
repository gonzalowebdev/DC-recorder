package com.gonzalowebdev.dcrecorder

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Graba PCM 16-bit mono en un WAV. Cada start() agrega al final del mismo archivo. */
class WavRecorder(private val file: File) {
    private var record: AudioRecord? = null
    private var thread: Thread? = null
    @Volatile private var running = false

    @SuppressLint("MissingPermission")
    fun start() {
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(
            MediaRecorder.AudioSource.MIC, RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 2
        )
        file.parentFile?.mkdirs()
        val raf = RandomAccessFile(file, "rw")
        if (raf.length() < HEADER) {
            raf.setLength(0)
            raf.write(ByteArray(HEADER))
        }
        raf.seek(raf.length())
        record = rec
        running = true
        rec.startRecording()
        thread = Thread {
            val buf = ByteArray(min)
            while (running) {
                val n = rec.read(buf, 0, buf.size)
                if (n > 0) raf.write(buf, 0, n)
            }
            writeHeader(raf)
            raf.close()
        }.also { it.start() }
    }

    /** Detiene la grabación y devuelve la duración total del archivo en ms. */
    fun stop(): Long {
        running = false
        record?.stop()
        thread?.join()
        record?.release()
        record = null
        thread = null
        return durationMs(file)
    }

    private fun writeHeader(raf: RandomAccessFile) {
        val dataLen = (raf.length() - HEADER).toInt()
        val b = ByteBuffer.allocate(HEADER).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()); b.putInt(36 + dataLen)
        b.put("WAVE".toByteArray()); b.put("fmt ".toByteArray())
        b.putInt(16); b.putShort(1); b.putShort(1)
        b.putInt(RATE); b.putInt(RATE * 2); b.putShort(2); b.putShort(16)
        b.put("data".toByteArray()); b.putInt(dataLen)
        raf.seek(0)
        raf.write(b.array())
    }

    companion object {
        const val RATE = 44100
        const val HEADER = 44
        fun durationMs(f: File): Long =
            if (f.exists() && f.length() > HEADER) (f.length() - HEADER) * 1000L / (RATE * 2) else 0L
    }
}
