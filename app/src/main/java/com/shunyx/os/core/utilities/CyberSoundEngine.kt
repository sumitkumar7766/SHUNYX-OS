package com.shunyx.os.core.utilities

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Lightweight in-memory cyber key-press sound synthesizer using AudioTrack.
 * Generates short 14-24ms terminal click bursts with zero external audio assets.
 */
object CyberSoundEngine {
    private const val SAMPLE_RATE = 22_050
    private val soundScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val keyClickPcm: ShortArray by lazy {
        synthesizeClick(durationMs = 16, startFreqHz = 1450.0, endFreqHz = 820.0, amplitude = 0.22)
    }

    private val deleteClickPcm: ShortArray by lazy {
        synthesizeClick(durationMs = 14, startFreqHz = 720.0, endFreqHz = 420.0, amplitude = 0.20)
    }

    private val enterClickPcm: ShortArray by lazy {
        synthesizeClick(durationMs = 24, startFreqHz = 1100.0, endFreqHz = 1680.0, amplitude = 0.25)
    }

    fun playKeyPress() {
        playAsync(keyClickPcm)
    }

    fun playBackspace() {
        playAsync(deleteClickPcm)
    }

    fun playEnter() {
        playAsync(enterClickPcm)
    }

    private fun playAsync(pcm: ShortArray) {
        soundScope.launch {
            runCatching {
                val bufferBytes = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(bufferBytes)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                kotlinx.coroutines.delay(40L)
                track.stop()
                track.release()
            }
        }
    }

    private fun synthesizeClick(
        durationMs: Int,
        startFreqHz: Double,
        endFreqHz: Double,
        amplitude: Double
    ): ShortArray {
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(sampleCount)
        var phase = 0.0
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount
            val freq = startFreqHz + (endFreqHz - startFreqHz) * t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val envelope = exp(-6.5 * t)
            // Crisp cyber square-sine blend
            val wave = 0.65 * sin(phase) + 0.35 * if (sin(phase) >= 0) 1.0 else -1.0
            val sample = (wave * envelope * amplitude * Short.MAX_VALUE).toInt()
            out[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }
}
