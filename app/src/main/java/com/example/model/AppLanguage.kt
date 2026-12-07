package com.example.model

import java.util.Locale

enum class AppLanguage(val code: String) {
    UA("UA"),
    EN("EN");

    companion object {
        fun defaultForSystem(): AppLanguage {
            val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
            return if (lang == "en") EN else UA
        }
    }
}

data class LocalizedStrings(
    val hzUnit: String,
    val centsUnit: String,
    val notesHitLabel: (Int) -> String,
    val toneLabel: String,
    val playNote: String,
    val stop: String,
    val hold: String,
    val holdOn: String,
    val allOctaves: String,
    val micTunerTitle: (Int) -> String,
    val micPermissionHint: String,
    val enableMicButton: String,
    val noteHitVerdict: (String) -> String,
    val onPitchVerdict: (String) -> String,
    val tooLowVerdict: (Int, Int) -> String,
    val tooHighVerdict: (Int, Int) -> String,
    val micPaused: String,
    val listenAndSing: String,
    val singCenteredHint: (String) -> String,
    val enableMicShort: String,
    val micUnavailable: String,
    val micInitFailed: String,
    val micNoPermission: String,
    val tuningDialogTitle: String,
    val tuningRangeLabel: String,
    val customTuningLabel: String,
    val done: String,
    val cdNote: (String, Int, String, String) -> String,
    val cdOctave: (Int, String) -> String,
    val cdNoteHit: String,
    val cdNotePlaying: String,
    val cdMicEnable: String,
    val cdMicDisable: String,
    val cdPlayNote: String,
    val cdStopNote: String,
    val cdHoldMode: String,
    val cdA4Decrease: String,
    val cdA4Increase: String,
    val cdA4Pick: String
)

object AppStrings {
    private val ua = LocalizedStrings(
        hzUnit = "Гц",
        centsUnit = "ц",
        notesHitLabel = { count -> "Взято нот: $count" },
        toneLabel = "Тембр",
        playNote = "Грати ноту",
        stop = "Стоп",
        hold = "Тримати",
        holdOn = "Тримати: ВКЛ",
        allOctaves = "Усі октави:",
        micTunerTitle = { hz -> "МІКРОФОННИЙ ТЮНЕР • A4 = $hz Гц" },
        micPermissionHint = "Дозвольте мікрофон, щоб бачити стрілку тюнера і графік влучання в ноту.",
        enableMicButton = "УВІМКНУТИ МІКРОФОН",
        noteHitVerdict = { label -> "НОТУ $label ВЗЯТО!" },
        onPitchVerdict = { c -> "ПО ЦЕНТРУ! ($c ц) — тримайте..." },
        tooLowVerdict = { cents, octDiff ->
            val oct = if (octDiff < 0) " • нижче на ${kotlin.math.abs(octDiff)} окт." else ""
            "НЕДОТЯГ — СПІВАЙТЕ ВИЩЕ ($cents ц)$oct"
        },
        tooHighVerdict = { cents, octDiff ->
            val oct = if (octDiff > 0) " • вище на $octDiff окт." else ""
            "ПЕРЕТЯГ — СПІВАЙТЕ НИЖЧЕ (+$cents ц)$oct"
        },
        micPaused = "Мікрофон на паузі",
        listenAndSing = "Слухайте еталон і співайте...",
        singCenteredHint = { label -> "Заспівайте $label — лінія має йти по центру" },
        enableMicShort = "Увімкніть мікрофон",
        micUnavailable = "Мікрофон недоступний на цьому пристрої",
        micInitFailed = "Не вдалося запустити запис із мікрофона",
        micNoPermission = "Немає доступу до мікрофона",
        tuningDialogTitle = "Стрій ноти Ля (A4)",
        tuningRangeLabel = "415–450 Гц",
        customTuningLabel = "Свій стрій",
        done = "Готово",
        cdNote = { sym, oct, solfege, freq -> "Нота $sym$oct ($solfege), $freq" },
        cdOctave = { oct, sym -> "Октава $oct для ноти $sym" },
        cdNoteHit = "Ноту взято",
        cdNotePlaying = "Звучить нота",
        cdMicEnable = "Увімкнути мікрофон",
        cdMicDisable = "Вимкнути мікрофон",
        cdPlayNote = "Відтворити ноту",
        cdStopNote = "Зупинити звук",
        cdHoldMode = "Режим утримання звуку",
        cdA4Decrease = "Зменшити частоту Ля на 1 Гц",
        cdA4Increase = "Збільшити частоту Ля на 1 Гц",
        cdA4Pick = "Обрати стрій Ля від 415 до 450 Гц"
    )

    private val en = LocalizedStrings(
        hzUnit = "Hz",
        centsUnit = "¢",
        notesHitLabel = { count -> "Notes hit: $count" },
        toneLabel = "Tone",
        playNote = "Play note",
        stop = "Stop",
        hold = "Hold",
        holdOn = "Hold: ON",
        allOctaves = "All octaves:",
        micTunerTitle = { hz -> "MIC TUNER • A4 = $hz Hz" },
        micPermissionHint = "Allow microphone access to see the tuner needle and live pitch graph.",
        enableMicButton = "ENABLE MICROPHONE",
        noteHitVerdict = { label -> "NOTE $label HIT!" },
        onPitchVerdict = { c -> "ON PITCH! ($c¢) — hold..." },
        tooLowVerdict = { cents, octDiff ->
            val oct = if (octDiff < 0) " • ${kotlin.math.abs(octDiff)} oct. lower" else ""
            "FLAT — SING HIGHER ($cents¢)$oct"
        },
        tooHighVerdict = { cents, octDiff ->
            val oct = if (octDiff > 0) " • $octDiff oct. higher" else ""
            "SHARP — SING LOWER (+$cents¢)$oct"
        },
        micPaused = "Microphone paused",
        listenAndSing = "Listen to the tone and sing...",
        singCenteredHint = { label -> "Sing $label — keep the line centered" },
        enableMicShort = "Enable microphone",
        micUnavailable = "Microphone is unavailable on this device",
        micInitFailed = "Failed to start microphone recording",
        micNoPermission = "No microphone permission",
        tuningDialogTitle = "A4 Concert Pitch",
        tuningRangeLabel = "415–450 Hz",
        customTuningLabel = "Custom",
        done = "Done",
        cdNote = { sym, oct, solfege, freq -> "Note $sym$oct ($solfege), $freq" },
        cdOctave = { oct, sym -> "Octave $oct for note $sym" },
        cdNoteHit = "Note hit",
        cdNotePlaying = "Playing note",
        cdMicEnable = "Enable microphone",
        cdMicDisable = "Disable microphone",
        cdPlayNote = "Play note",
        cdStopNote = "Stop tone",
        cdHoldMode = "Hold tone mode",
        cdA4Decrease = "Decrease A4 frequency by 1 Hz",
        cdA4Increase = "Increase A4 frequency by 1 Hz",
        cdA4Pick = "Select A4 tuning from 415 to 450 Hz"
    )

    fun forLanguage(language: AppLanguage): LocalizedStrings = when (language) {
        AppLanguage.UA -> ua
        AppLanguage.EN -> en
    }
}
