package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.SoundscapeType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Procedural real-time soundscape synthesizer built on Android AudioTrack.
 * Automatically unlocks on user interaction and adapts smoothly to mute/volume/soundscape changes.
 */
class SoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var synthJob: Job? = null
    private var audioTrack: AudioTrack? = null

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    @Volatile
    private var currentSoundscape: SoundscapeType = SoundscapeType.NONE

    @Volatile
    private var masterVolume: Float = 0.7f

    @Volatile
    private var muted: Boolean = false

    fun unlock() {
        if (!_unlocked.value) {
            _unlocked.value = true
        }
        ensureRunningIfNeeded()
    }

    fun updateAudioState(soundscape: SoundscapeType, volume: Float, isMuted: Boolean) {
        currentSoundscape = soundscape
        masterVolume = volume.coerceIn(0f, 1f)
        muted = isMuted
        if (soundscape == SoundscapeType.NONE || isMuted || volume <= 0.001f) {
            stopSynth()
        } else {
            ensureRunningIfNeeded()
        }
    }

    private fun ensureRunningIfNeeded() {
        if (!_unlocked.value) return
        if (currentSoundscape == SoundscapeType.NONE || muted || masterVolume <= 0.001f) return
        if (synthJob?.isActive == true) return

        synthJob = scope.launch {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            audioTrack = track
            runCatching { track.play() }

            val chunkSize = 1024
            val buffer = ShortArray(chunkSize)
            var t = 0.0
            val dt = 1.0 / sampleRate
            var smoothVol = 0.0

            try {
                while (isActive) {
                    val mode = currentSoundscape
                    val targetVol = if (muted || mode == SoundscapeType.NONE) 0.0 else masterVolume.toDouble()
                    if (targetVol <= 0.001 && smoothVol <= 0.001) {
                        delay(50)
                        continue
                    }

                    for (i in 0 until chunkSize) {
                        smoothVol += (targetVol - smoothVol) * 0.0025
                        val sample = when (mode) {
                            SoundscapeType.NONE -> 0.0
                            SoundscapeType.AMBIENT_HUM -> {
                                // Warm low-frequency resonant pad with gentle breathing LFO
                                val lfo = 0.65 + 0.35 * sin(2.0 * PI * 0.14 * t)
                                val base = sin(2.0 * PI * 55.0 * t) * 0.50
                                val fifth = sin(2.0 * PI * 82.41 * t + 0.4) * 0.28
                                val octave = sin(2.0 * PI * 110.0 * t + 0.8) * 0.18
                                (base + fifth + octave) * lfo * 0.35
                            }
                            SoundscapeType.CYBER_PULSE -> {
                                // Subtle pulsing synth bass + calm harmonic shimmer
                                val pulseEnv = 0.45 + 0.55 * (0.5 + 0.5 * sin(2.0 * PI * 1.35 * t))
                                val sub = sin(2.0 * PI * 65.41 * t) * 0.45 * pulseEnv
                                val stepHz = when (((t * 1.35).toInt()) % 4) {
                                    0 -> 196.0
                                    1 -> 246.94
                                    2 -> 293.66
                                    else -> 220.0
                                }
                                val arp = sin(2.0 * PI * stepHz * t) * 0.20 * pulseEnv
                                (sub + arp) * 0.32
                            }
                            SoundscapeType.DEEP_SPACE -> {
                                // Cosmic evolving drone with slow detuned harmonic drift
                                val drift1 = sin(2.0 * PI * 0.07 * t)
                                val drift2 = sin(2.0 * PI * 0.11 * t + 1.2)
                                val sub = sin(2.0 * PI * (48.99 + 0.25 * drift1) * t) * 0.45
                                val pad = sin(2.0 * PI * (146.83 + 0.4 * drift2) * t) * 0.24
                                val shimmer = sin(2.0 * PI * 293.66 * t) * (0.08 + 0.06 * drift1)
                                (sub + pad + shimmer) * 0.34
                            }
                        }

                        val pcm = (sample * smoothVol * Short.MAX_VALUE)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                        buffer[i] = pcm
                        t += dt
                    }
                    track.write(buffer, 0, chunkSize)
                }
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.release()
                }
                if (audioTrack === track) {
                    audioTrack = null
                }
            }
        }
    }

    private fun stopSynth() {
        synthJob?.cancel()
        synthJob = null
    }

    fun release() {
        stopSynth()
        scope.cancel()
    }
}
