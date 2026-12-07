package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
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
import kotlin.math.abs
import kotlin.math.log2

enum class MicError {
    UNAVAILABLE,
    INIT_FAILED,
    NO_PERMISSION
}

data class MicPitchFrame(
    val isListening: Boolean = false,
    val freqHz: Float? = null,
    val confidence: Float = 0f,
    val voiceLevel: Float = 0f,
    val error: MicError? = null
)

class MicrophonePitchEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var captureJob: Job? = null

    private val _frame = MutableStateFlow(MicPitchFrame())
    val frame: StateFlow<MicPitchFrame> = _frame.asStateFlow()

    private val sampleRate = 44100
    private val windowSize = 4096
    private val hopSize = 1024
    private val detector = YinPitchDetector(sampleRate = sampleRate)

    @SuppressLint("MissingPermission")
    fun start() {
        if (captureJob?.isActive == true) return

        captureJob = scope.launch {
            val minBufBytes = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBufBytes <= 0) {
                _frame.value = MicPitchFrame(
                    isListening = false,
                    error = MicError.UNAVAILABLE
                )
                return@launch
            }

            val bufferSizeBytes = maxOf(minBufBytes * 2, windowSize * 2)
            val recorder = createAudioRecord(bufferSizeBytes)
            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder?.release()
                _frame.value = MicPitchFrame(
                    isListening = false,
                    error = MicError.INIT_FAILED
                )
                return@launch
            }

            val hopBuffer = ShortArray(hopSize)
            val analysisWindow = FloatArray(windowSize)
            var smoothedFreq: Float? = null
            var silentFrames = 0
            val recentFreqs = ArrayDeque<Float>(5)

            try {
                recorder.startRecording()
                _frame.value = MicPitchFrame(isListening = true)

                while (isActive) {
                    val read = recorder.read(hopBuffer, 0, hopSize)
                    if (read <= 0) continue

                    // Shift ring buffer left by `read` and append new normalized samples
                    val shift = minOf(read, windowSize)
                    if (shift < windowSize) {
                        System.arraycopy(analysisWindow, shift, analysisWindow, 0, windowSize - shift)
                    }
                    val startDst = windowSize - shift
                    val srcOffset = read - shift
                    for (i in 0 until shift) {
                        analysisWindow[startDst + i] = hopBuffer[srcOffset + i] / 32768f
                    }

                    val reading = detector.detect(analysisWindow)
                    val level = (reading.rms * 6.5f).coerceIn(0f, 1f)

                    if (reading.freqHz != null) {
                        silentFrames = 0
                        recentFreqs.addLast(reading.freqHz)
                        if (recentFreqs.size > 3) recentFreqs.removeFirst()

                        val medianFreq = if (recentFreqs.size == 3) {
                            recentFreqs.sorted()[1]
                        } else {
                            reading.freqHz
                        }

                        val prev = smoothedFreq
                        smoothedFreq = if (prev == null) {
                            medianFreq
                        } else {
                            val semitoneDiff = abs(12.0 * log2((medianFreq / prev).toDouble()))
                            if (semitoneDiff < 0.8) {
                                // Smooth slight vibrato/jitter
                                prev * 0.60f + medianFreq * 0.40f
                            } else {
                                // Snap quickly when jumping to another note
                                medianFreq
                            }
                        }

                        _frame.value = MicPitchFrame(
                            isListening = true,
                            freqHz = smoothedFreq,
                            confidence = reading.confidence,
                            voiceLevel = level
                        )
                    } else {
                        silentFrames++
                        if (silentFrames >= 4) {
                            smoothedFreq = null
                            recentFreqs.clear()
                        }
                        _frame.value = MicPitchFrame(
                            isListening = true,
                            freqHz = if (silentFrames >= 4) null else smoothedFreq,
                            confidence = if (silentFrames >= 4) 0f else _frame.value.confidence * 0.5f,
                            voiceLevel = level
                        )
                    }
                }
            } catch (e: SecurityException) {
                _frame.value = MicPitchFrame(
                    isListening = false,
                    error = MicError.NO_PERMISSION
                )
            } finally {
                runCatching {
                    if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        recorder.stop()
                    }
                    recorder.release()
                }
                _frame.value = MicPitchFrame(isListening = false)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(bufferSizeBytes: Int): AudioRecord? {
        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        for (source in sources) {
            val candidate = runCatching {
                AudioRecord(
                    source,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSizeBytes
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            candidate?.release()
        }
        return null
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        _frame.value = MicPitchFrame(isListening = false)
    }

    fun release() {
        stop()
        scope.cancel()
    }
}
