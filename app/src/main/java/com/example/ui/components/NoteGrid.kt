package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.CHROMATIC_NOTES
import com.example.model.MusicTheory
import com.example.model.NoteDefinition
import com.example.ui.TunerViewModel
import com.example.ui.theme.InkBlack
import com.example.ui.theme.InkHitGreen
import com.example.ui.theme.InkHitGreenBg
import com.example.ui.theme.InkMuted
import com.example.ui.theme.PaperCream
import com.example.ui.theme.PaperWarm
import java.util.Locale

@Composable
fun NoteGrid(
    noteOctaves: Map<Int, Int>,
    availableOctaves: List<Int>,
    selectedNoteIndex: Int,
    referenceA4Hz: Int,
    language: AppLanguage,
    isPlayingTone: Boolean,
    hitNoteKeys: Set<String>,
    onSelectNote: (Int) -> Unit,
    onSelectOctave: (noteIndex: Int, octave: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 560.dp) 4 else 3
        val rows = CHROMATIC_NOTES.chunked(columns)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            rows.forEach { rowNotes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowNotes.forEach { note ->
                        val activeOctave = noteOctaves[note.index] ?: availableOctaves[1]
                        val isSelected = note.index == selectedNoteIndex
                        val isMastered = hitNoteKeys.contains(
                            TunerViewModel.noteKey(note.index, activeOctave)
                        )
                        NotePadCard(
                            note = note,
                            activeOctave = activeOctave,
                            availableOctaves = availableOctaves,
                            referenceA4Hz = referenceA4Hz,
                            language = language,
                            isSelected = isSelected,
                            isPlaying = isSelected && isPlayingTone,
                            isMastered = isMastered,
                            hitNoteKeys = hitNoteKeys,
                            onTapNote = { onSelectNote(note.index) },
                            onTapOctave = { oct -> onSelectOctave(note.index, oct) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowNotes.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun NotePadCard(
    note: NoteDefinition,
    activeOctave: Int,
    availableOctaves: List<Int>,
    referenceA4Hz: Int,
    language: AppLanguage,
    isSelected: Boolean,
    isPlaying: Boolean,
    isMastered: Boolean,
    hitNoteKeys: Set<String>,
    onTapNote: () -> Unit,
    onTapOctave: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = AppStrings.forLanguage(language)
    val freqHz = MusicTheory.frequencyHz(note.index, activeOctave, referenceA4Hz.toDouble())
    val freqText = String.format(Locale.US, "%.1f %s", freqHz, strings.hzUnit)
    val solfegeText = note.solfege(language)

    val topFill = when {
        isSelected -> InkBlack
        isMastered -> InkHitGreenBg
        note.isAccidental -> PaperWarm
        else -> PaperCream
    }
    val topTextColor = if (isSelected) PaperCream else InkBlack
    val subTextColor = if (isSelected) PaperCream.copy(alpha = 0.78f) else InkMuted

    Column(
        modifier = modifier
            .sketchyBox(
                fillColor = PaperCream,
                borderColor = InkBlack,
                borderWidth = if (isSelected) 2.2.dp else 1.6.dp,
                doubleStroke = true,
                overhang = 2.dp,
                wobble = 1.2.dp,
                seed = note.index + 11
            )
    ) {
        // Upper clickable note area
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .background(topFill)
                .then(
                    if (!isSelected && note.isAccidental) {
                        Modifier.sketchyHatch(
                            fillColor = PaperWarm,
                            seed = note.index + 37
                        )
                    } else {
                        Modifier
                    }
                )
                .clickable(onClick = onTapNote)
                .testTag("note_card_${note.index}")
                .semantics {
                    contentDescription = strings.cdNote(note.symbol, activeOctave, solfegeText, freqText)
                }
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = note.symbol,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = topTextColor,
                        maxLines = 1
                    )
                    Text(
                        text = activeOctave.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = subTextColor,
                        modifier = Modifier.padding(start = 1.dp, bottom = 2.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isMastered) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = strings.cdNoteHit,
                            tint = if (isSelected) InkHitGreenBg else InkHitGreen,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    if (isPlaying) {
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = strings.cdNotePlaying,
                            tint = PaperCream,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = solfegeText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = subTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = freqText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = subTextColor,
                    maxLines = 1
                )
            }
        }

        // Divider hand-drawn ink line
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .drawBehind {
                    drawSketchyLine(
                        start = Offset(0f, size.height * 0.5f),
                        end = Offset(size.width, size.height * 0.5f),
                        color = InkBlack,
                        strokeWidth = 1.5.dp.toPx(),
                        wobblePx = 0.8.dp.toPx(),
                        seed = note.index + 73
                    )
                }
        )

        // 4 Octave selectors per note
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PaperCream)
        ) {
            availableOctaves.forEachIndexed { idx, octave ->
                val octSelected = octave == activeOctave
                val octMastered = hitNoteKeys.contains(TunerViewModel.noteKey(note.index, octave))
                val cellBg = when {
                    octSelected -> InkBlack
                    octMastered -> InkHitGreenBg
                    else -> PaperCream
                }
                val cellFg = when {
                    octSelected -> PaperCream
                    octMastered -> InkHitGreen
                    else -> InkBlack
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 30.dp)
                        .background(cellBg)
                        .drawBehind {
                            if (idx > 0) {
                                drawSketchyLine(
                                    start = Offset(0f, 0f),
                                    end = Offset(0f, size.height),
                                    color = InkBlack,
                                    strokeWidth = 1.1.dp.toPx(),
                                    wobblePx = 0.7.dp.toPx(),
                                    seed = note.index * 10 + idx
                                )
                            }
                        }
                        .clickable { onTapOctave(octave) }
                        .testTag("note_${note.index}_oct_$octave")
                        .semantics {
                            contentDescription = strings.cdOctave(octave, note.symbol)
                        }
                ) {
                    Text(
                        text = octave.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = cellFg
                    )
                }
            }
        }
    }
}
