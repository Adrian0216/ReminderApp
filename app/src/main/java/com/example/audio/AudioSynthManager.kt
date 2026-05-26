package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.math.PI

class AudioSynthManager {
    private var activeTrack: AudioTrack? = null

    fun playTone(toneName: String) {
        stopTone()
        if (toneName == "no_sound" || toneName == "Silent / No Sound") {
            return
        }
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val sampleRate = 44100
                val durationSec = 2.0
                val numSamples = (sampleRate * durationSec).toInt()
                val samples = FloatArray(numSamples)

                when (toneName) {
                    "calm_bell", "Bells of Calm" -> {
                        val freqs = doubleArrayOf(523.25, 659.25, 783.99, 1046.50) // C5 major
                        val decays = doubleArrayOf(1.0, 0.7, 0.5, 0.3)
                        for (i in 0 until numSamples) {
                            val t = i.toDouble() / sampleRate
                            val envelope = Math.exp(-2.5 * t)
                            var sample = 0.0
                            for (fIdx in freqs.indices) {
                                sample += sin(2.0 * PI * freqs[fIdx] * t) * decays[fIdx]
                            }
                            samples[i] = (sample * 0.22 * envelope).toFloat()
                        }
                    }
                    "digital_pulse", "Digital Pulse" -> {
                        for (i in 0 until numSamples) {
                            val t = i.toDouble() / sampleRate
                            val pulseIdx = (t * 7.5).toInt() 
                            val pulseOn = (pulseIdx % 2 == 0)
                            if (pulseOn) {
                                val freq = 987.77 // B5
                                val value = sin(2.0 * PI * freq * t)
                                val squareValue = if (value >= 0) 0.15f else -0.15f
                                samples[i] = squareValue * (1.0f - (t / durationSec).toFloat())
                            } else {
                                samples[i] = 0f
                            }
                        }
                    }
                    "scifi_alarm", "Siren Alarm" -> {
                        for (i in 0 until numSamples) {
                            val t = i.toDouble() / sampleRate
                            val freqScale = 0.5 + 0.5 * sin(2.0 * PI * 3.0 * t) 
                            val currentFreq = 500.0 + 1000.0 * freqScale
                            val sample = sin(2.0 * PI * currentFreq * t)
                            samples[i] = (sample * 0.18f * (1.0f - (t / durationSec).toFloat())).toFloat()
                        }
                    }
                    "happy_chimes", "Retro Chimes" -> {
                        val noteTimes = doubleArrayOf(0.0, 0.15, 0.30, 0.45, 0.60)
                        val noteFreqs = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 1046.50)
                        for (i in 0 until numSamples) {
                            val t = i.toDouble() / sampleRate
                            var sample = 0.0
                            for (nIdx in noteTimes.indices) {
                                val onset = noteTimes[nIdx]
                                if (t >= onset) {
                                    val noteT = t - onset
                                    val envelope = Math.exp(-5.0 * noteT)
                                    sample += sin(2.0 * PI * noteFreqs[nIdx] * noteT) * envelope
                                }
                            }
                            samples[i] = (sample * 0.18f).toFloat()
                        }
                    }
                    else -> {
                        // Standard basic beep
                        for (i in 0 until numSamples) {
                            val t = i.toDouble() / sampleRate
                            samples[i] = (sin(2.0 * PI * 587.33 * t) * 0.2f * Math.exp(-3.5 * t)).toFloat()
                        }
                    }
                }

                val bufferSize = numSamples * 4
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, numSamples, AudioTrack.WRITE_BLOCKING)
                activeTrack = track
                track.play()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun stopTone() {
        try {
            activeTrack?.let {
                if (it.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    it.stop()
                }
                it.release()
            }
            activeTrack = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
