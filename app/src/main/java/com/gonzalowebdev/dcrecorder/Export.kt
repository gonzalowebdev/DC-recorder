package com.gonzalowebdev.dcrecorder

import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.core.content.FileProvider
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

fun safeName(s: String, fallback: String): String =
    s.replace(Regex("[^\\p{L}\\p{N} _.-]"), "").trim().ifBlank { fallback }

fun cacheShareFile(ctx: Context, name: String): File =
    File(File(ctx.cacheDir, "share").apply { mkdirs() }, name)

fun shareFile(ctx: Context, f: File, mime: String, title: String) {
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun shareText(ctx: Context, subject: String, text: String, title: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    ctx.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun songText(s: Song): String = buildString {
    appendLine(s.title.ifBlank { "Sin título" })
    if (s.album.isNotBlank()) appendLine("Álbum: ${s.album}")
    if (s.capo.isNotBlank()) appendLine("Capo: ${s.capo}")
    if (s.tempo.isNotBlank()) appendLine("Tempo: ${s.tempo} bpm")
    if (s.chords.isNotBlank()) { appendLine(); appendLine("Acordes:"); appendLine(s.chords) }
    if (s.lyrics.isNotBlank()) { appendLine(); appendLine("Letra:"); appendLine(s.lyrics) }
    if (s.notes.isNotBlank()) { appendLine(); appendLine("Anotaciones:"); appendLine(s.notes) }
}.trim()

/** ZIP con una carpeta por canción: letra y acordes + todas las tomas en WAV. */
fun exportZip(store: Store, songs: List<Song>, out: File) {
    ZipOutputStream(BufferedOutputStream(FileOutputStream(out))).use { zip ->
        val used = HashSet<String>()
        songs.forEach { s ->
            val base = safeName(s.title, "Sin título")
            var folder = base
            var n = 2
            while (!used.add(folder)) { folder = "$base ($n)"; n++ }
            zip.putNextEntry(ZipEntry("$folder/letra_y_acordes.txt"))
            zip.write(songText(s).toByteArray())
            zip.closeEntry()
            s.withAudio.forEachIndexed { i, t ->
                val f = store.audioFile(t.id)
                if (!f.exists()) return@forEachIndexed
                zip.putNextEntry(ZipEntry("$folder/${i + 1} - ${safeName(t.name, "Toma")}.wav"))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }
}

/** Codifica un WAV (PCM 16-bit mono 44,1 kHz) a M4A/AAC 128 kbps. */
fun wavToM4a(wav: File, out: File) {
    val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, WavRecorder.RATE, 1).apply {
        setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
        setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
        setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
    }
    val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
    codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
    codec.start()
    out.delete()
    val muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    var track = -1
    var muxing = false
    try {
        RandomAccessFile(wav, "r").use { input ->
            input.seek(WavRecorder.HEADER.toLong())
            val info = MediaCodec.BufferInfo()
            val buf = ByteArray(8192)
            var sentEos = false
            var pts = 0L
            loop@ while (true) {
                if (!sentEos) {
                    val ii = codec.dequeueInputBuffer(10_000)
                    if (ii >= 0) {
                        val ib = codec.getInputBuffer(ii)!!
                        ib.clear()
                        val n = input.read(buf, 0, minOf(buf.size, ib.remaining()))
                        if (n <= 0) {
                            codec.queueInputBuffer(ii, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sentEos = true
                        } else {
                            ib.put(buf, 0, n)
                            codec.queueInputBuffer(ii, 0, n, pts, 0)
                            pts += (n / 2) * 1_000_000L / WavRecorder.RATE
                        }
                    }
                }
                val oi = codec.dequeueOutputBuffer(info, 10_000)
                if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    track = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    muxing = true
                } else if (oi >= 0) {
                    val ob = codec.getOutputBuffer(oi)!!
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                    if (info.size > 0 && muxing) {
                        ob.position(info.offset)
                        ob.limit(info.offset + info.size)
                        muxer.writeSampleData(track, ob, info)
                    }
                    codec.releaseOutputBuffer(oi, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break@loop
                }
            }
        }
    } finally {
        runCatching { codec.stop() }
        codec.release()
        runCatching { if (muxing) muxer.stop() }
        muxer.release()
    }
}
