package com.example.audio

import kotlin.math.sqrt

data class PitchReading(
    val freqHz: Float?,
    val confidence: Float,
    val rms: Float
)

/**
 * Pure Kotlin implementation of the YIN monophonic pitch detection algorithm
 * (de Cheveigné & Kawahara, 2002) with cumulative mean normalization and
 * parabolic interpolation for sub-sample frequency accuracy.
 */
class YinPitchDetector(
    private val sampleRate: Int = 44100,
    private val minFreqHz: Float = 55f,
    private val maxFreqHz: Float = 1500f,
    private val yinThreshold: Float = 0.16f,
    private val fallbackThreshold: Float = 0.32f,
    private val rmsGate: Float = 0.006f
) {
    private val minTau: Int = (sampleRate / maxFreqHz).toInt().coerceAtLeast(2)
    private val maxTauLimit: Int = (sampleRate / minFreqHz).toInt()

    fun detect(samples: FloatArray): PitchReading {
        val n = samples.size
        if (n < 64) return PitchReading(null, 0f, 0f)

        var sumSq = 0.0
        var mean = 0.0
        for (i in 0 until n) {
            mean += samples[i]
        }
        mean /= n

        for (i in 0 until n) {
            val centered = samples[i] - mean
            sumSq += centered * centered
        }
        val rms = sqrt(sumSq / n).toFloat()
        if (rms < rmsGate) {
            return PitchReading(freqHz = null, confidence = 0f, rms = rms)
        }

        val halfSize = n / 2
        val maxTau = minOf(maxTauLimit, halfSize - 1)
        if (maxTau <= minTau + 2) {
            return PitchReading(null, 0f, rms)
        }

        val diff = FloatArray(maxTau + 1)
        val cmndf = FloatArray(maxTau + 1)
        cmndf[0] = 1f

        var runningSum = 0.0
        for (tau in 1..maxTau) {
            var squaredDiff = 0.0
            for (j in 0 until halfSize) {
                val delta = (samples[j] - mean) - (samples[j + tau] - mean)
                squaredDiff += delta * delta
            }
            diff[tau] = squaredDiff.toFloat()
            runningSum += diff[tau]
            cmndf[tau] = if (runningSum > 1e-9) {
                (diff[tau] * tau / runningSum).toFloat()
            } else {
                1f
            }
        }

        var tauEstimate = -1
        var tau = minTau
        while (tau <= maxTau) {
            if (cmndf[tau] < yinThreshold) {
                while (tau + 1 <= maxTau && cmndf[tau + 1] < cmndf[tau]) {
                    tau++
                }
                tauEstimate = tau
                break
            }
            tau++
        }

        if (tauEstimate == -1) {
            var bestTau = minTau
            var bestVal = cmndf[minTau]
            for (t in (minTau + 1)..maxTau) {
                if (cmndf[t] < bestVal) {
                    bestVal = cmndf[t]
                    bestTau = t
                }
            }
            if (bestVal > fallbackThreshold) {
                return PitchReading(freqHz = null, confidence = 0f, rms = rms)
            }
            tauEstimate = bestTau
        }

        val betterTau = parabolicInterpolation(cmndf, tauEstimate, maxTau)
        if (betterTau <= 0f) return PitchReading(null, 0f, rms)

        val freqHz = sampleRate / betterTau
        if (freqHz < minFreqHz || freqHz > maxFreqHz) {
            return PitchReading(null, 0f, rms)
        }

        val confidence = (1f - cmndf[tauEstimate]).coerceIn(0f, 1f)
        return PitchReading(freqHz = freqHz, confidence = confidence, rms = rms)
    }

    private fun parabolicInterpolation(values: FloatArray, tau: Int, maxTau: Int): Float {
        if (tau <= 1 || tau >= maxTau) return tau.toFloat()
        val s0 = values[tau - 1]
        val s1 = values[tau]
        val s2 = values[tau + 1]
        val denominator = 2f * (2f * s1 - s2 - s0)
        if (kotlin.math.abs(denominator) < 1e-6f) return tau.toFloat()
        val adjustment = (s2 - s0) / denominator
        return (tau + adjustment.coerceIn(-1f, 1f))
    }
}
