package com.example

import com.example.audio.YinPitchDetector
import com.example.model.CHROMATIC_NOTES
import com.example.model.MusicTheory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class PitchDetectorTest {

    private fun generateSineFrame(
        freqHz: Double,
        sampleRate: Int = 44100,
        size: Int = 4096,
        amplitude: Float = 0.4f
    ): FloatArray {
        return FloatArray(size) { i ->
            (amplitude * sin(2.0 * PI * freqHz * i / sampleRate)).toFloat()
        }
    }

    @Test
    fun `chromatic notes cover all 12 semitones and frequencies match A440`() {
        assertEquals(12, CHROMATIC_NOTES.size)
        assertEquals(440.0, MusicTheory.frequencyHz(9, 4), 0.001)
        assertEquals(261.6255, MusicTheory.frequencyHz(0, 4), 0.01)
        assertEquals(65.406, MusicTheory.frequencyHz(0, 2), 0.01)
        assertEquals(987.767, MusicTheory.frequencyHz(11, 5), 0.01)
    }

    @Test
    fun `yin detector accurately detects notes across 4 vocal octaves`() {
        val detector = YinPitchDetector(sampleRate = 44100)
        val testTargets = listOf(
            0 to 2,  // C2 ~65.41 Hz
            4 to 3,  // E3 ~164.81 Hz
            9 to 4,  // A4 440.0 Hz
            7 to 5   // G5 ~783.99 Hz
        )

        for ((noteIdx, octave) in testTargets) {
            val expectedFreq = MusicTheory.frequencyHz(noteIdx, octave)
            val frame = generateSineFrame(expectedFreq)
            val reading = detector.detect(frame)

            assertNotNull("Expected pitch for $noteIdx/$octave", reading.freqHz)
            val centsError = abs(MusicTheory.centsBetween(reading.freqHz!!.toDouble(), expectedFreq))
            assertTrue(
                "Cents error too high for $expectedFreq Hz: $centsError cents",
                centsError < 3.0
            )
            assertTrue("Confidence should be high", reading.confidence > 0.85f)
        }
    }

    @Test
    fun `yin detector rejects silence`() {
        val detector = YinPitchDetector(sampleRate = 44100)
        val silent = FloatArray(4096) { 0f }
        val reading = detector.detect(silent)
        assertNull(reading.freqHz)
    }

    @Test
    fun `nearestNote identifies pitch and cents offset`() {
        val detected = MusicTheory.nearestNote(442.5)
        assertNotNull(detected)
        assertEquals("A", detected!!.note.symbol)
        assertEquals(4, detected.octave)
        assertTrue(detected.centsFromNearest in 8.0..12.0)
    }

    @Test
    fun `custom concert pitch scales all notes across 415 to 450 Hz`() {
        assertEquals(415.0, MusicTheory.frequencyHz(9, 4, 415.0), 0.001)
        assertEquals(432.0, MusicTheory.frequencyHz(9, 4, 432.0), 0.001)
        assertEquals(450.0, MusicTheory.frequencyHz(9, 4, 450.0), 0.001)

        val c4At432 = MusicTheory.frequencyHz(0, 4, 432.0)
        assertEquals(256.868, c4At432, 0.01)

        val detectedAt415 = MusicTheory.nearestNote(415.0, 415.0)
        assertNotNull(detectedAt415)
        assertEquals("A", detectedAt415!!.note.symbol)
        assertEquals(4, detectedAt415.octave)
        assertEquals(0.0, detectedAt415.centsFromNearest, 0.01)
    }
}
