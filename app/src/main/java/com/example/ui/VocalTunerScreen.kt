package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.ui.components.NoteGrid
import com.example.ui.components.TunerPanel
import com.example.ui.components.notebookPaperBackground
import com.example.ui.components.sketchyBox
import com.example.ui.theme.CaveatFontFamily
import com.example.ui.theme.InkBlack
import com.example.ui.theme.InkHitGreen
import com.example.ui.theme.InkMuted
import com.example.ui.theme.PaperCream
import com.example.ui.theme.PaperWarm
import java.util.Locale

@Composable
fun VocalTunerScreen(
    viewModel: TunerViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showTuningDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMicPermissionStatus(granted)
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onMicPermissionStatus(granted)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    viewModel.onMicPermissionStatus(granted)
                    if (granted) viewModel.resumeMicIfPermitted()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.pauseAudioOnBackground()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showTuningDialog) {
        ConcertPitchDialog(
            currentHz = state.referenceA4Hz,
            language = state.language,
            onSelectHz = viewModel::setReferenceA4Hz,
            onDismiss = { showTuningDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .notebookPaperBackground()
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // Top Header & Transport Controls (inspired by reference drum machine top bar)
        TopControlPanel(
            state = state,
            onTogglePlayStop = viewModel::togglePlayStop,
            onToggleHold = viewModel::toggleHoldTone,
            onCycleTimbre = viewModel::cycleTimbre,
            onStepReferenceHz = { delta -> viewModel.setReferenceA4Hz(state.referenceA4Hz + delta) },
            onOpenTuningPicker = { showTuningDialog = true },
            onSelectLanguage = viewModel::setLanguage
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Scrollable 12-note grid (fits on screen on standard phones, scrolls safely on smaller/landscape viewports)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            NoteGrid(
                noteOctaves = state.noteOctaves,
                availableOctaves = state.octaveBank.octaves,
                selectedNoteIndex = state.selectedNoteIndex,
                referenceA4Hz = state.referenceA4Hz,
                language = state.language,
                isPlayingTone = state.isPlayingTone,
                hitNoteKeys = state.hitNoteKeys,
                onSelectNote = viewModel::selectAndPlayNote,
                onSelectOctave = viewModel::setNoteOctave,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Bottom Pinned Live Microphone Tuner
        TunerPanel(
            state = state,
            onRequestMicPermission = {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onToggleMic = viewModel::toggleMic,
            onOpenTuningPicker = { showTuningDialog = true }
        )
    }
}

@Composable
private fun TopControlPanel(
    state: TunerUiState,
    onTogglePlayStop: () -> Unit,
    onToggleHold: () -> Unit,
    onCycleTimbre: () -> Unit,
    onStepReferenceHz: (Int) -> Unit,
    onOpenTuningPicker: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    val strings = AppStrings.forLanguage(state.language)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Very Top App Title Strip: TuneNote + UA|EN switcher + A4 tuning control
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .drawBehind {
                            drawCircle(
                                color = InkBlack,
                                style = Stroke(width = 1.8.dp.toPx())
                            )
                        }
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "TuneNote",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = CaveatFontFamily,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 28.sp
                    ),
                    color = InkBlack,
                    modifier = Modifier.testTag("app_title_text")
                )
                Spacer(modifier = Modifier.width(8.dp))
                LanguageSwitcher(
                    current = state.language,
                    onSelect = onSelectLanguage
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Quick -1 Hz button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .sketchyBox(
                            fillColor = PaperWarm,
                            borderColor = InkBlack,
                            borderWidth = 1.4.dp,
                            doubleStroke = true,
                            overhang = 1.8.dp,
                            wobble = 1.1.dp,
                            seed = 101
                        )
                        .clickable { onStepReferenceHz(-1) }
                        .testTag("a4_minus_button")
                        .semantics { contentDescription = strings.cdA4Decrease }
                ) {
                    Text(
                        text = "−",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkBlack
                    )
                }

                // Interactive A4 = XXX Hz/Гц selector button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 26.dp)
                        .sketchyBox(
                            fillColor = if (state.referenceA4Hz == 440) PaperCream else InkBlack,
                            borderColor = InkBlack,
                            borderWidth = 1.5.dp,
                            doubleStroke = true,
                            overhang = 1.8.dp,
                            wobble = 1.1.dp,
                            seed = 102
                        )
                        .clickable(onClick = onOpenTuningPicker)
                        .testTag("a4_tuning_button")
                        .semantics { contentDescription = strings.cdA4Pick }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "A4=${state.referenceA4Hz}${strings.hzUnit} ▾",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (state.referenceA4Hz == 440) InkBlack else PaperCream
                    )
                }

                // Quick +1 Hz button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .sketchyBox(
                            fillColor = PaperWarm,
                            borderColor = InkBlack,
                            borderWidth = 1.4.dp,
                            doubleStroke = true,
                            overhang = 1.8.dp,
                            wobble = 1.1.dp,
                            seed = 103
                        )
                        .clickable { onStepReferenceHz(+1) }
                        .testTag("a4_plus_button")
                        .semantics { contentDescription = strings.cdA4Increase }
                ) {
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkBlack
                    )
                }
            }
        }

        // Row 1: Active Note readout + Timbre chip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = state.selectedNoteLabel,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = InkBlack
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "${state.selectedNoteSolfege(state.language)} • ${
                            String.format(Locale.US, "%.1f %s", state.targetFreqHz, strings.hzUnit)
                        }",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = InkBlack
                    )
                    Text(
                        text = strings.notesHitLabel(state.hitNoteKeys.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.hitNoteKeys.isNotEmpty()) InkHitGreen else InkMuted
                    )
                }
            }

            // Timbre chip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .sketchyBox(
                        fillColor = PaperCream,
                        borderColor = InkBlack,
                        borderWidth = 1.5.dp,
                        doubleStroke = true,
                        overhang = 1.8.dp,
                        wobble = 1.1.dp,
                        seed = 104
                    )
                    .clickable(onClick = onCycleTimbre)
                    .testTag("timbre_button")
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = strings.toneLabel,
                    tint = InkBlack,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = state.timbre.label(state.language),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                    color = InkBlack
                )
            }
        }

        // Row 2: Two tactile transport buttons (Play/Stop + Hold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Play / Stop
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .sketchyBox(
                        fillColor = InkBlack,
                        borderColor = InkBlack,
                        borderWidth = 2.dp,
                        doubleStroke = true,
                        overhang = 2.2.dp,
                        wobble = 1.3.dp,
                        seed = 201
                    )
                    .clickable(onClick = onTogglePlayStop)
                    .testTag("play_stop_button")
                    .semantics {
                        contentDescription = if (state.isPlayingTone) strings.cdStopNote else strings.cdPlayNote
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = if (state.isPlayingTone) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = PaperCream,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.isPlayingTone) strings.stop else strings.playNote,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    color = PaperCream
                )
            }

            // Hold toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .sketchyBox(
                        fillColor = if (state.holdTone) InkBlack else PaperCream,
                        borderColor = InkBlack,
                        borderWidth = 2.dp,
                        hatched = !state.holdTone,
                        doubleStroke = true,
                        overhang = 2.2.dp,
                        wobble = 1.3.dp,
                        seed = 202
                    )
                    .clickable(onClick = onToggleHold)
                    .testTag("hold_toggle_button")
                    .semantics {
                        contentDescription = strings.cdHoldMode
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = if (state.holdTone) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription = null,
                    tint = if (state.holdTone) PaperCream else InkBlack,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.holdTone) strings.holdOn else strings.hold,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    color = if (state.holdTone) PaperCream else InkBlack
                )
            }
        }
    }
}

@Composable
private fun LanguageSwitcher(
    current: AppLanguage,
    onSelect: (AppLanguage) -> Unit
) {
    Row(
        modifier = Modifier
            .sketchyBox(
                fillColor = PaperCream,
                borderColor = InkBlack,
                borderWidth = 1.4.dp,
                doubleStroke = true,
                overhang = 1.5.dp,
                wobble = 0.9.dp,
                seed = 77
            )
    ) {
        AppLanguage.entries.forEach { lang ->
            val selected = lang == current
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .heightIn(min = 26.dp)
                    .background(if (selected) InkBlack else PaperCream)
                    .clickable { onSelect(lang) }
                    .testTag("lang_${lang.code.lowercase()}")
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = lang.code,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (selected) PaperCream else InkBlack
                )
            }
        }
    }
}

@Composable
private fun ConcertPitchDialog(
    currentHz: Int,
    language: AppLanguage,
    onSelectHz: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = AppStrings.forLanguage(language)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sketchyBox(
                    fillColor = PaperCream,
                    borderColor = InkBlack,
                    borderWidth = 2.4.dp,
                    doubleStroke = true,
                    overhang = 2.dp
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.tuningDialogTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                    color = InkBlack
                )
                Text(
                    text = strings.tuningRangeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted
                )
            }

            // Big readout + -/+ controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .sketchyBox(
                            fillColor = PaperWarm,
                            borderColor = InkBlack,
                            borderWidth = 1.8.dp
                        )
                        .clickable { onSelectHz(currentHz - 1) }
                        .testTag("dialog_a4_minus")
                ) {
                    Text(
                        text = "−",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkBlack
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$currentHz ${strings.hzUnit}",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = InkBlack
                    )
                    val presetName = com.example.model.CONCERT_PITCH_PRESETS
                        .firstOrNull { it.hz == currentHz }?.label(language) ?: strings.customTuningLabel
                    Text(
                        text = presetName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (currentHz == 440) InkHitGreen else InkMuted
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .sketchyBox(
                            fillColor = PaperWarm,
                            borderColor = InkBlack,
                            borderWidth = 1.8.dp
                        )
                        .clickable { onSelectHz(currentHz + 1) }
                        .testTag("dialog_a4_plus")
                ) {
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkBlack
                    )
                }
            }

            // Smooth 415..450 Hz slider
            Slider(
                value = currentHz.toFloat(),
                onValueChange = { onSelectHz(it.toInt()) },
                valueRange = 415f..450f,
                steps = 34,
                colors = SliderDefaults.colors(
                    thumbColor = InkBlack,
                    activeTrackColor = InkBlack,
                    inactiveTrackColor = PaperWarm
                ),
                modifier = Modifier.testTag("a4_slider")
            )

            // Quick presets row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                com.example.model.CONCERT_PITCH_PRESETS.forEach { preset ->
                    val selected = preset.hz == currentHz
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .sketchyBox(
                                fillColor = if (selected) InkBlack else PaperWarm,
                                borderColor = InkBlack,
                                borderWidth = 1.5.dp,
                                doubleStroke = false
                            )
                            .clickable { onSelectHz(preset.hz) }
                            .testTag("preset_${preset.hz}")
                            .padding(vertical = 6.dp, horizontal = 2.dp)
                    ) {
                        Text(
                            text = preset.hz.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = if (selected) PaperCream else InkBlack
                        )
                        Text(
                            text = preset.label(language),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = if (selected) PaperCream.copy(alpha = 0.8f) else InkMuted,
                            maxLines = 1
                        )
                    }
                }
            }

            // Close button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .sketchyBox(
                        fillColor = InkBlack,
                        borderColor = InkBlack,
                        borderWidth = 2.dp
                    )
                    .clickable(onClick = onDismiss)
                    .testTag("dialog_a4_done")
            ) {
                Text(
                    text = strings.done,
                    style = MaterialTheme.typography.titleMedium,
                    color = PaperCream
                )
            }
        }
    }
}
