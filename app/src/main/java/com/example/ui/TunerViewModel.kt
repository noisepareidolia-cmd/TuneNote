package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.MicError
import com.example.audio.MicrophonePitchEngine
import com.example.audio.TonePlayer
import com.example.model.AppLanguage
import com.example.model.CHROMATIC_NOTES
import com.example.model.DetectedNote
import com.example.model.MusicTheory
import com.example.model.OctaveBank
import com.example.model.SoundTimbre
import com.example.model.ToleranceLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PitchVerdict {
    NO_MIC,
    MIC_PAUSED,
    SILENT,
    TOO_LOW,
    TOO_HIGH,
    ON_PITCH,
    HIT_CONFIRMED
}

data class TunerUiState(
    val noteOctaves: Map<Int, Int> = CHROMATIC_NOTES.associate { it.index to 4 },
    val octaveBank: OctaveBank = OctaveBank.LOW_VOCAL,
    val selectedNoteIndex: Int = 9, // Default A4 (440 Hz)
    val holdTone: Boolean = false,
    val isPlayingTone: Boolean = false,
    val timbre: SoundTimbre = SoundTimbre.WARM_PIANO,
    val tolerance: ToleranceLevel = ToleranceLevel.NORMAL,
    val hasMicPermission: Boolean = false,
    val isMicListening: Boolean = false,
    val micError: MicError? = null,
    val detectedFreqHz: Float? = null,
    val detectedNote: DetectedNote? = null,
    val centsFromTarget: Float? = null,
    val octaveDiffFromTarget: Int = 0,
    val voiceLevel: Float = 0f,
    val inTuneHoldProgress: Float = 0f,
    val verdict: PitchVerdict = PitchVerdict.NO_MIC,
    val hitNoteKeys: Set<String> = emptySet(),
    val pitchHistory: List<Float?> = emptyList(),
    val referenceA4Hz: Int = MusicTheory.DEFAULT_REFERENCE_A4_HZ,
    val language: AppLanguage = AppLanguage.defaultForSystem()
) {
    val selectedOctave: Int
        get() = noteOctaves[selectedNoteIndex] ?: octaveBank.octaves[1]

    val targetFreqHz: Double
        get() = MusicTheory.frequencyHz(
            selectedNoteIndex,
            selectedOctave,
            referenceA4Hz.toDouble()
        )

    val selectedNoteLabel: String
        get() = "${CHROMATIC_NOTES[selectedNoteIndex].symbol}$selectedOctave"

    fun selectedNoteSolfege(lang: AppLanguage = language): String =
        CHROMATIC_NOTES[selectedNoteIndex].solfege(lang)

    val leftNeighborLabel: String
        get() = MusicTheory.neighborNoteLabel(selectedNoteIndex, selectedOctave, -1)

    val rightNeighborLabel: String
        get() = MusicTheory.neighborNoteLabel(selectedNoteIndex, selectedOctave, +1)
}

class TunerViewModel : ViewModel() {
    private val tonePlayer = TonePlayer()
    private val micEngine = MicrophonePitchEngine()

    private val _uiState = MutableStateFlow(TunerUiState())
    val uiState: StateFlow<TunerUiState> = _uiState.asStateFlow()

    private var inTuneAccumulatedMs = 0L
    private var lastFrameTimestampMs = 0L
    private var hitLatchRemainingMs = 0L
    private val requiredHoldMs = 380L
    private val maxHistoryPoints = 96
    private val historyBuffer = ArrayDeque<Float?>(maxHistoryPoints)

    init {
        viewModelScope.launch {
            combine(tonePlayer.isPlaying, micEngine.frame) { playing, micFrame ->
                playing to micFrame
            }.collect { (playing, micFrame) ->
                val now = System.currentTimeMillis()
                val dt = if (lastFrameTimestampMs == 0L) 23L else (now - lastFrameTimestampMs).coerceIn(1L, 120L)
                lastFrameTimestampMs = now

                _uiState.update { current ->
                    val freq = micFrame.freqHz
                    val targetFreq = current.targetFreqHz
                    val detected = freq?.let {
                        MusicTheory.nearestNote(it.toDouble(), current.referenceA4Hz.toDouble())
                    }
                    val cents = freq?.let { MusicTheory.centsBetween(it.toDouble(), targetFreq).toFloat() }
                    val octaveDiff = if (cents != null) {
                        (cents / 1200f).roundToInt()
                    } else {
                        0
                    }

                    val ignoreSpeakerEcho = !current.holdTone && playing
                    val effectiveCents = if (ignoreSpeakerEcho) null else cents

                    if (micFrame.isListening) {
                        historyBuffer.addLast(effectiveCents)
                        while (historyBuffer.size > maxHistoryPoints) {
                            historyBuffer.removeFirst()
                        }
                    }

                    val inTuneNow = effectiveCents != null &&
                        abs(effectiveCents) <= current.tolerance.maxCents

                    if (inTuneNow) {
                        inTuneAccumulatedMs = (inTuneAccumulatedMs + dt).coerceAtMost(requiredHoldMs)
                        if (inTuneAccumulatedMs >= requiredHoldMs) {
                            hitLatchRemainingMs = 1300L
                        }
                    } else {
                        inTuneAccumulatedMs = (inTuneAccumulatedMs - dt * 2).coerceAtLeast(0L)
                        if (hitLatchRemainingMs > 0L) {
                            hitLatchRemainingMs = (hitLatchRemainingMs - dt).coerceAtLeast(0L)
                        }
                    }

                    val holdProgress = (inTuneAccumulatedMs.toFloat() / requiredHoldMs.toFloat()).coerceIn(0f, 1f)
                    val isHit = hitLatchRemainingMs > 0L || holdProgress >= 1f

                    val updatedHits = if (holdProgress >= 1f) {
                        current.hitNoteKeys + noteKey(current.selectedNoteIndex, current.selectedOctave)
                    } else {
                        current.hitNoteKeys
                    }

                    val verdict = when {
                        !current.hasMicPermission -> PitchVerdict.NO_MIC
                        !micFrame.isListening -> PitchVerdict.MIC_PAUSED
                        isHit && (inTuneNow || effectiveCents == null) -> PitchVerdict.HIT_CONFIRMED
                        effectiveCents == null -> PitchVerdict.SILENT
                        inTuneNow -> PitchVerdict.ON_PITCH
                        effectiveCents < 0f -> PitchVerdict.TOO_LOW
                        else -> PitchVerdict.TOO_HIGH
                    }

                    current.copy(
                        isPlayingTone = playing,
                        isMicListening = micFrame.isListening,
                        micError = micFrame.error,
                        detectedFreqHz = if (ignoreSpeakerEcho) null else freq,
                        detectedNote = if (ignoreSpeakerEcho) null else detected,
                        centsFromTarget = effectiveCents,
                        octaveDiffFromTarget = octaveDiff,
                        voiceLevel = micFrame.voiceLevel,
                        inTuneHoldProgress = holdProgress,
                        verdict = verdict,
                        hitNoteKeys = updatedHits,
                        pitchHistory = historyBuffer.toList()
                    )
                }
            }
        }
    }

    fun selectAndPlayNote(noteIndex: Int) {
        val current = _uiState.value
        val wasSameAndHolding = current.holdTone && current.isPlayingTone && current.selectedNoteIndex == noteIndex
        resetHitTracking()
        _uiState.update { it.copy(selectedNoteIndex = noteIndex, pitchHistory = emptyList()) }

        if (wasSameAndHolding) {
            tonePlayer.stop()
        } else {
            playCurrentSelected()
        }
    }

    fun setNoteOctave(noteIndex: Int, octave: Int) {
        resetHitTracking()
        _uiState.update { state ->
            state.copy(
                selectedNoteIndex = noteIndex,
                noteOctaves = state.noteOctaves.toMutableMap().apply {
                    put(noteIndex, octave)
                },
                pitchHistory = emptyList()
            )
        }
        playCurrentSelected()
    }

    fun setAllNotesOctave(octave: Int) {
        resetHitTracking()
        _uiState.update { state ->
            state.copy(
                noteOctaves = CHROMATIC_NOTES.associate { it.index to octave },
                pitchHistory = emptyList()
            )
        }
        playCurrentSelected()
    }

    fun toggleOctaveBank() {
        resetHitTracking()
        _uiState.update { state ->
            val nextBank = if (state.octaveBank == OctaveBank.LOW_VOCAL) {
                OctaveBank.HIGH_VOCAL
            } else {
                OctaveBank.LOW_VOCAL
            }
            val minOct = nextBank.octaves.first()
            val maxOct = nextBank.octaves.last()
            val clamped = state.noteOctaves.mapValues { (_, oct) ->
                oct.coerceIn(minOct, maxOct)
            }
            state.copy(octaveBank = nextBank, noteOctaves = clamped, pitchHistory = emptyList())
        }
        playCurrentSelected()
    }

    fun togglePlayStop() {
        if (_uiState.value.isPlayingTone) {
            tonePlayer.stop()
        } else {
            playCurrentSelected()
        }
    }

    fun toggleHoldTone() {
        val nextHold = !_uiState.value.holdTone
        _uiState.update { it.copy(holdTone = nextHold) }
        if (!nextHold && _uiState.value.isPlayingTone) {
            tonePlayer.stop()
        }
    }

    fun cycleTimbre() {
        val all = SoundTimbre.entries
        val next = all[(_uiState.value.timbre.ordinal + 1) % all.size]
        _uiState.update { it.copy(timbre = next) }
        if (_uiState.value.isPlayingTone) {
            playCurrentSelected()
        }
    }

    fun cycleTolerance() {
        val all = ToleranceLevel.entries
        val next = all[(_uiState.value.tolerance.ordinal + 1) % all.size]
        _uiState.update { it.copy(tolerance = next) }
    }

    fun setReferenceA4Hz(hz: Int) {
        val clamped = hz.coerceIn(
            MusicTheory.MIN_REFERENCE_A4_HZ,
            MusicTheory.MAX_REFERENCE_A4_HZ
        )
        if (clamped == _uiState.value.referenceA4Hz) return
        resetHitTracking()
        _uiState.update { it.copy(referenceA4Hz = clamped, pitchHistory = emptyList()) }
        if (_uiState.value.isPlayingTone) {
            playCurrentSelected()
        }
    }

    fun setLanguage(language: AppLanguage) {
        _uiState.update { it.copy(language = language) }
    }

    fun onMicPermissionStatus(granted: Boolean) {
        _uiState.update { it.copy(hasMicPermission = granted) }
        if (granted) {
            micEngine.start()
        } else {
            micEngine.stop()
        }
    }

    fun toggleMic() {
        if (!_uiState.value.hasMicPermission) return
        if (_uiState.value.isMicListening) {
            micEngine.stop()
        } else {
            micEngine.start()
        }
    }

    fun pauseAudioOnBackground() {
        tonePlayer.stop()
        micEngine.stop()
    }

    fun resumeMicIfPermitted() {
        if (_uiState.value.hasMicPermission && !_uiState.value.isMicListening) {
            micEngine.start()
        }
    }

    private fun playCurrentSelected() {
        val state = _uiState.value
        tonePlayer.playNote(
            freqHz = state.targetFreqHz,
            timbre = state.timbre,
            holdForever = state.holdTone
        )
    }

    private fun resetHitTracking() {
        inTuneAccumulatedMs = 0L
        hitLatchRemainingMs = 0L
        historyBuffer.clear()
    }

    override fun onCleared() {
        super.onCleared()
        tonePlayer.release()
        micEngine.release()
    }

    companion object {
        fun noteKey(noteIndex: Int, octave: Int): String = "${noteIndex}_$octave"
    }
}
