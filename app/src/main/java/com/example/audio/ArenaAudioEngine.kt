package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Self-contained real-time audio synthesizer for entrance music, crowd roars,
 * wrestling bell rings, punch/slam impacts, and referee pin counts.
 */
class ArenaAudioEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var entranceJob: Job? = null

    @Volatile
    var isMuted: Boolean = false

    private val sampleRate = 22050

    fun playImpact(heavy: Boolean) {
        if (isMuted) return
        scope.launch {
            val dur = if (heavy) 0.28f else 0.14f
            val n = (sampleRate * dur).toInt()
            val pcm = ShortArray(n)
            val baseFreq = if (heavy) 95f else 155f
            for (i in 0 until n) {
                val t = i.toFloat() / sampleRate
                val env = exp(-t * (if (heavy) 11f else 20f))
                val thump = sin(2.0 * PI * (baseFreq * exp(-t * 6f)) * t).toFloat()
                val slap = (Random.nextFloat() * 2f - 1f) * 0.45f * exp(-t * 28f)
                val sample = ((thump * 0.8f + slap) * env).coerceIn(-1f, 1f)
                pcm[i] = (sample * 24000f).toInt().toShort()
            }
            playBuffer(pcm)
        }
    }

    fun playBell(rings: Int = 1) {
        if (isMuted) return
        scope.launch {
            val single = (sampleRate * 0.36f).toInt()
            val pcm = ShortArray(single * rings)
            for (r in 0 until rings) {
                val offset = r * single
                for (i in 0 until single) {
                    val t = i.toFloat() / sampleRate
                    val env = exp(-t * 6.5f)
                    val s = (sin(2 * PI * 1180.0 * t) * 0.55 +
                        sin(2 * PI * 1770.0 * t) * 0.3 +
                        sin(2 * PI * 2360.0 * t) * 0.15).toFloat() * env
                    pcm[offset + i] = (s.coerceIn(-1f, 1f) * 18000f).toInt().toShort()
                }
            }
            playBuffer(pcm)
        }
    }

    fun playCrowdRoar(durationSec: Float = 0.9f) {
        if (isMuted) return
        scope.launch {
            val n = (sampleRate * durationSec).toInt()
            val pcm = ShortArray(n)
            var lp = 0f
            for (i in 0 until n) {
                val t = i.toFloat() / sampleRate
                val env = sin((t / durationSec) * PI).toFloat()
                val noise = Random.nextFloat() * 2f - 1f
                lp = lp * 0.85f + noise * 0.15f
                val s = (lp * env * 1.4f).coerceIn(-1f, 1f)
                pcm[i] = (s * 14000f).toInt().toShort()
            }
            playBuffer(pcm)
        }
    }

    fun playCountBeep(count: Int) {
        if (isMuted) return
        scope.launch {
            val n = (sampleRate * 0.16f).toInt()
            val pcm = ShortArray(n)
            val freq = 440.0 + count * 110.0
            for (i in 0 until n) {
                val t = i.toFloat() / sampleRate
                val env = exp(-t * 14f)
                val s = sin(2 * PI * freq * t).toFloat() * env
                pcm[i] = (s * 18000f).toInt().toShort()
            }
            playBuffer(pcm)
        }
    }

    fun startEntranceTheme(isLegendChampion: Boolean) {
        entranceJob?.cancel()
        if (isMuted) return
        entranceJob = scope.launch {
            // Synthesize energetic arena entrance brass/bass riff loop
            val notes = if (isLegendChampion) {
                doubleArrayOf(146.83, 146.83, 220.0, 196.0, 174.61, 220.0, 293.66, 261.63)
            } else {
                doubleArrayOf(130.81, 155.56, 174.61, 196.0, 155.56, 196.0, 233.08, 261.63)
            }
            val beatSamples = (sampleRate * 0.28f).toInt()
            val total = beatSamples * notes.size
            val pcm = ShortArray(total)
            for (b in notes.indices) {
                val f = notes[b]
                for (i in 0 until beatSamples) {
                    val t = i.toFloat() / sampleRate
                    val env = exp(-t * 5.2f)
                    val bass = sin(2 * PI * f * t) * 0.55 +
                        sin(2 * PI * (f * 2.0) * t) * 0.30 +
                        sin(2 * PI * (f * 3.0) * t) * 0.15
                    val kick = if (i < sampleRate * 0.08f) sin(2 * PI * (90.0 * exp(-t * 16f)) * t) * 0.6f else 0.0
                    val sample = ((bass * env + kick) * 0.55).coerceIn(-1.0, 1.0)
                    pcm[b * beatSamples + i] = (sample * 15000f).toInt().toShort()
                }
            }
            while (isActive && !isMuted) {
                playBuffer(pcm)
            }
        }
    }

    fun stopEntranceTheme() {
        entranceJob?.cancel()
        entranceJob = null
    }

    private fun playBuffer(pcm: ShortArray) {
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(pcm.size * 2)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            val durationMs = (pcm.size * 1000L) / sampleRate
            Thread.sleep(durationMs.coerceAtLeast(30L) + 20L)
            track.stop()
            track.release()
        } catch (_: Throwable) {
            // Audio device unavailable in headless test environments — fail silently
        }
    }
}
