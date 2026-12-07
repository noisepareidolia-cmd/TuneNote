package com.example.model

import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

data class NoteDefinition(
    val index: Int,
    val symbol: String,
    val solfegeUa: String,
    val solfegeEn: String,
    val isAccidental: Boolean
) {
    fun solfege(lang: AppLanguage): String = when (lang) {
        AppLanguage.UA -> solfegeUa
        AppLanguage.EN -> solfegeEn
    }
}

val CHROMATIC_NOTES: List<NoteDefinition> = listOf(
    NoteDefinition(0, "C", "До", "Do", false),
    NoteDefinition(1, "C#", "До#", "Do#", true),
    NoteDefinition(2, "D", "Ре", "Re", false),
    NoteDefinition(3, "D#", "Ре#", "Re#", true),
    NoteDefinition(4, "E", "Мі", "Mi", false),
    NoteDefinition(5, "F", "Фа", "Fa", false),
    NoteDefinition(6, "F#", "Фа#", "Fa#", true),
    NoteDefinition(7, "G", "Соль", "Sol", false),
    NoteDefinition(8, "G#", "Соль#", "Sol#", true),
    NoteDefinition(9, "A", "Ля", "La", false),
    NoteDefinition(10, "A#", "Ля#", "La#", true),
    NoteDefinition(11, "B", "Сі", "Si", false)
)

enum class OctaveBank(val label: String, val octaves: List<Int>) {
    LOW_VOCAL("2–5", listOf(2, 3, 4, 5)),
    HIGH_VOCAL("3–6", listOf(3, 4, 5, 6))
}

enum class SoundTimbre(private val labelUa: String, private val labelEn: String) {
    WARM_PIANO("Теплий", "Warm"),
    PURE_SINE("Чистий", "Pure"),
    ORGAN("Орган", "Organ");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.UA -> labelUa
        AppLanguage.EN -> labelEn
    }
}

enum class ToleranceLevel(val maxCents: Float) {
    STRICT(15f),
    NORMAL(25f),
    RELAXED(40f)
}

data class DetectedNote(
    val note: NoteDefinition,
    val octave: Int,
    val exactFreqHz: Double,
    val centsFromNearest: Double
)

data class ConcertPitchPreset(
    val hz: Int,
    private val labelUa: String,
    private val labelEn: String
) {
    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.UA -> labelUa
        AppLanguage.EN -> labelEn
    }
}

val CONCERT_PITCH_PRESETS: List<ConcertPitchPreset> = listOf(
    ConcertPitchPreset(415, "Бароко", "Baroque"),
    ConcertPitchPreset(432, "Верді", "Verdi"),
    ConcertPitchPreset(440, "Стандарт", "Standard"),
    ConcertPitchPreset(442, "Оркестр", "Orchestra"),
    ConcertPitchPreset(444, "Яскравий", "Bright")
)

object MusicTheory {
    const val MIN_REFERENCE_A4_HZ: Int = 415
    const val MAX_REFERENCE_A4_HZ: Int = 450
    const val DEFAULT_REFERENCE_A4_HZ: Int = 440
    const val REFERENCE_A4_HZ: Double = 440.0

    fun midiNumber(noteIndex: Int, octave: Int): Int {
        return (octave + 1) * 12 + noteIndex
    }

    fun frequencyHz(
        noteIndex: Int,
        octave: Int,
        referenceA4Hz: Double = REFERENCE_A4_HZ
    ): Double {
        val midi = midiNumber(noteIndex, octave)
        return referenceA4Hz * 2.0.pow((midi - 69) / 12.0)
    }

    fun noteLabelFromMidi(midi: Int): String {
        val idx = ((midi % 12) + 12) % 12
        val oct = (midi / 12) - 1
        return "${CHROMATIC_NOTES[idx].symbol}$oct"
    }

    fun neighborNoteLabel(noteIndex: Int, octave: Int, semitoneDelta: Int): String {
        return noteLabelFromMidi(midiNumber(noteIndex, octave) + semitoneDelta)
    }

    fun centsBetween(actualFreqHz: Double, targetFreqHz: Double): Double {
        if (actualFreqHz <= 0.0 || targetFreqHz <= 0.0) return 0.0
        return 1200.0 * log2(actualFreqHz / targetFreqHz)
    }

    fun nearestNote(
        freqHz: Double,
        referenceA4Hz: Double = REFERENCE_A4_HZ
    ): DetectedNote? {
        if (freqHz <= 15.0 || freqHz > 5000.0) return null
        val midiFloat = 69.0 + 12.0 * log2(freqHz / referenceA4Hz)
        val midiRounded = midiFloat.roundToInt()
        val noteIndex = ((midiRounded % 12) + 12) % 12
        val octave = (midiRounded / 12) - 1
        val exactFreq = referenceA4Hz * 2.0.pow((midiRounded - 69) / 12.0)
        val cents = (midiFloat - midiRounded) * 100.0
        return DetectedNote(
            note = CHROMATIC_NOTES[noteIndex],
            octave = octave,
            exactFreqHz = exactFreq,
            centsFromNearest = cents
        )
    }
}
