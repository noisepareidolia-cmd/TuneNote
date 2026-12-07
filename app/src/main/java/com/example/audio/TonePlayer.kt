package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.SoundTimbre
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class TonePlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val sampleRate = 44100

    fun playNote(
        freqHz: Double,
        timbre: SoundTimbre,
        holdForever: Boolean,
        durationMs: Long = 1600L
    ) {
        stop()
        playJob = scope.launch {
            _isPlaying.value = true
            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = AudioTrack.Builder()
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
                .setBufferSizeInBytes(minBufBytes * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            try {
                track.play()
                val chunkSamples = 1024
                val pcm = ShortArray(chunkSamples)
                val attackSamples = (sampleRate * 0.020).toInt()
                val releaseSamples = (sampleRate * 0.080).toInt()
                val totalSamples = if (holdForever) Long.MAX_VALUE else (sampleRate * durationMs / 1000L)
                var sampleIndex = 0L
                val omega = 2.0 * PI * freqHz / sampleRate

                while (isActive && sampleIndex < totalSamples) {
                    val count = minOf(chunkSamples.toLong(), totalSamples - sampleIndex).toInt()
                    for (i in 0 until count) {
                        val idx = sampleIndex + i
                        val phase = omega * idx

                        val rawWave = when (timbre) {
                            SoundTimbre.PURE_SINE -> sin(phase)
                            SoundTimbre.WARM_PIANO -> {
                                val decay = if (holdForever) 1.0 else exp(-idx / (sampleRate * 1.15))
                                val f1 = sin(phase)
                                val f2 = 0.35 * sin(2.0 * phase) * exp(-idx / (sampleRate * 0.65))
                                val f3 = 0.14 * sin(3.0 * phase) * exp(-idx / (sampleRate * 0.40))
                                val f4 = 0.05 * sin(4.0 * phase) * exp(-idx / (sampleRate * 0.25))
                                (f1 + f2 + f3 + f4) * 0.72 * (0.35 + 0.65 * decay)
                            }
                            SoundTimbre.ORGAN -> {
                                (0.65 * sin(phase) + 0.25 * sin(2.0 * phase) + 0.12 * sin(3.0 * phase)) * 0.75
                            }
                        }

                        val attackGain = if (idx < attackSamples) {
                            idx.toDouble() / attackSamples
                        } else {
                            1.0
                        }

                        val releaseGain = if (!holdForever && (totalSamples - idx) < releaseSamples) {
                            (totalSamples - idx).toDouble() / releaseSamples
                        } else {
                            1.0
                        }

                        val sample = (rawWave * attackGain * releaseGain * 0.55 * Short.MAX_VALUE)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcm[i] = sample.toShort()
                    }
                    track.write(pcm, 0, count)
                    sampleIndex += count
                }
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.stop()
                    track.release()
                }
                _isPlaying.value = false
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        _isPlaying.value = false
    }

    fun release() {
        stop()
        scope.cancel()
    }
}
