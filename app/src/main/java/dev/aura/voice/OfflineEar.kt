package dev.aura.voice

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import kotlin.math.abs

class OfflineEar(context: Context) : AutoCloseable {
    private external fun open(path: String): Long
    private external fun decode(handle: Long, audio: ShortArray, translate: Boolean): ByteArray
    private external fun close(handle: Long)
    private val handle: Long
    init {
        System.loadLibrary("aura_voice")
        val model = File(context.noBackupFilesDir, "whisper-tiny-q5.bin")
        synchronized(OfflineEar::class.java) {
            if (model.length() != 32152673L) {
                val temp = File(model.parentFile, "whisper.partial")
                context.assets.open("tiny.bin").use { src -> temp.outputStream().use { src.copyTo(it) } }
                check(temp.length() == 32152673L && temp.renameTo(model))
            }
        }
        handle = open(model.path)
        check(handle != 0L) { "Offline voice model could not load." }
    }

    suspend fun listen(translate: Boolean, waitSeconds: Int = 10): String {
        val minimum = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val mic = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, maxOf(minimum, 8192))
        val audio = ShortArray(16000 * 12)
        val frame = ShortArray(480)
        var used = 0
        var quiet = 0
        var voiced = 0
        var elapsed = 0
        try {
            mic.startRecording()
            while (used + frame.size <= audio.size) {
                currentCoroutineContext().ensureActive()
                val n = mic.read(frame,0,frame.size)
                check(n > 0) { "Microphone unavailable." }
                elapsed += n
                var energy = 0
                for (i in 0 until n) energy += abs(frame[i].toInt())
                if (energy / n > 180) { voiced += n; quiet = 0 } else quiet += n
                if (voiced > 0) { frame.copyInto(audio,used,0,n); used += n }
                if ((voiced > 0 && quiet > 12800) || (voiced == 0 && elapsed >= waitSeconds * 16000)) break
            }
        } finally { mic.release() }
        return if (voiced < 2400) "" else transcribe(audio.copyOf(used), translate)
    }

    fun transcribe(samples: ShortArray, translate: Boolean): String =
        decode(handle, samples, translate).decodeToString().trim()

    override fun close() = close(handle)
}
