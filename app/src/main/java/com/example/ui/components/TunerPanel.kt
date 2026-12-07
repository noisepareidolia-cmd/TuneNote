package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.MicError
import com.example.model.AppStrings
import com.example.model.LocalizedStrings
import com.example.ui.PitchVerdict
import com.example.ui.TunerUiState
import com.example.ui.theme.InkBlack
import com.example.ui.theme.InkHitGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PaperCream
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val TunerDialBg = Color(0xFF23292F)
private val TunerGridBg = Color(0xFF1C2228)
private val TunerGridLine = Color(0xFF333D47)
private val TunerCenterBand = Color(0xFF2D4A3E)
private val TunerTickLight = Color(0xFF8E9BA8)
private val TunerGreen = Color(0xFF56D364)
private val TunerRed = Color(0xFFFF5252)
private val TunerAmber = Color(0xFFFFB74D)

@Composable
fun TunerPanel(
    state: TunerUiState,
    onRequestMicPermission: () -> Unit,
    onToggleMic: () -> Unit,
    onOpenTuningPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = AppStrings.forLanguage(state.language)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .sketchyBox(
                fillColor = TunerDialBg,
                borderColor = InkBlack,
                borderWidth = 2.4.dp,
                doubleStroke = true,
                overhang = 2.dp
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        if (!state.hasMicPermission) {
            MicPermissionPrompt(
                referenceA4Hz = state.referenceA4Hz,
                strings = strings,
                onRequestMicPermission = onRequestMicPermission
            )
            return@Column
        }

        // Top Bar: A4 = XXX Hz/Гц | Target Note & Freq | Sung Note & Mic Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "A4 = ${state.referenceA4Hz} ${strings.hzUnit}",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color(0xFFD5DCE2),
                modifier = Modifier
                    .clickable(onClick = onOpenTuningPicker)
                    .padding(vertical = 4.dp)
            )

            val sungDisplay = if (state.detectedFreqHz != null && state.detectedNote != null) {
                val dn = state.detectedNote
                "${dn.note.symbol}${dn.octave}: ${String.format(Locale.US, "%.0f", state.detectedFreqHz)} ${strings.hzUnit}"
            } else {
                "${state.selectedNoteLabel}: ${String.format(Locale.US, "%.1f", state.targetFreqHz)} ${strings.hzUnit}"
            }
            Text(
                text = sungDisplay,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = when (state.verdict) {
                    PitchVerdict.ON_PITCH, PitchVerdict.HIT_CONFIRMED -> TunerGreen
                    PitchVerdict.TOO_LOW -> TunerAmber
                    PitchVerdict.TOO_HIGH -> TunerRed
                    else -> Color(0xFF8AB4F8)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Mic Toggle + Live Voice Bars
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .background(
                        color = if (state.isMicListening) Color(0xFF2F3840) else Color(0xFF181C20),
                        shape = RoundedCornerShape(4.dp)
                    )
                    .border(1.dp, Color(0xFF53606D), RoundedCornerShape(4.dp))
                    .clickable(onClick = onToggleMic)
                    .testTag("toggle_mic_button")
                    .semantics {
                        contentDescription = if (state.isMicListening) {
                            strings.cdMicDisable
                        } else {
                            strings.cdMicEnable
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (state.isMicListening) Icons.Filled.Mic else Icons.Filled.MicOff,
                    contentDescription = null,
                    tint = if (state.isMicListening) TunerGreen else TunerRed,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                VoiceLevelBars(
                    level = if (state.isMicListening) state.voiceLevel else 0f,
                    activeColor = TunerGreen
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Semicircular Arc Needle Dial (-50 .. 0 .. +50 cents)
        ArcNeedleDial(
            cents = state.centsFromTarget,
            toleranceCents = state.tolerance.maxCents,
            verdict = state.verdict,
            leftNeighbor = state.leftNeighborLabel,
            rightNeighbor = state.rightNeighborLabel,
            centsUnit = strings.centsUnit
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Live Scrolling Pitch Trajectory Diagram (+40 .. 0 .. -40 cents)
        PitchTrajectoryDiagram(
            history = state.pitchHistory,
            toleranceCents = state.tolerance.maxCents,
            targetNoteLabel = state.selectedNoteLabel
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Verdict & Hold Progress Strip
        VerdictStrip(state = state, strings = strings)
    }
}

@Composable
private fun MicPermissionPrompt(
    referenceA4Hz: Int,
    strings: LocalizedStrings,
    onRequestMicPermission: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = strings.micTunerTitle(referenceA4Hz),
            style = MaterialTheme.typography.titleMedium,
            color = PaperCream
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = strings.micPermissionHint,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFB5C0CA)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .sketchyBox(
                    fillColor = TunerGreen,
                    borderColor = PaperCream,
                    borderWidth = 1.6.dp,
                    doubleStroke = false
                )
                .clickable(onClick = onRequestMicPermission)
                .testTag("request_mic_button")
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Mic,
                contentDescription = null,
                tint = InkBlack,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = strings.enableMicButton,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                color = InkBlack
            )
        }
    }
}

@Composable
private fun VoiceLevelBars(level: Float, activeColor: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(14.dp)
    ) {
        val thresholds = listOf(0.08f, 0.22f, 0.42f, 0.68f)
        thresholds.forEachIndexed { idx, threshold ->
            val lit = level >= threshold
            val barHeight = (4 + idx * 3).dp
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(barHeight)
                    .background(if (lit) activeColor else Color(0xFF47525C))
            )
        }
    }
}

@Composable
private fun ArcNeedleDial(
    cents: Float?,
    toleranceCents: Float,
    verdict: PitchVerdict,
    leftNeighbor: String,
    rightNeighbor: String,
    centsUnit: String
) {
    val maxRange = 50f
    val clampedCents = (cents ?: 0f).coerceIn(-maxRange, maxRange)
    val animatedCents by animateFloatAsState(
        targetValue = clampedCents,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "arc_needle_cents"
    )
    val textMeasurer = rememberTextMeasurer()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(114.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivotX = size.width / 2f
            val pivotY = size.height * 0.98f
            val outerRadius = minOf(size.width * 0.46f, size.height * 0.80f)
            val innerSectorRadius = outerRadius * 0.42f

            val startDeg = -148f // -50 cents (in Compose: 0 deg = right, -90 deg = straight up)
            val endDeg = -32f    // +50 cents
            val totalSweep = endDeg - startDeg // 116 deg

            fun centsToDeg(c: Float): Float {
                val norm = (c / maxRange).coerceIn(-1f, 1f)
                return -90f + norm * (totalSweep / 2f)
            }

            // Center target green sector wedge
            val tolStart = centsToDeg(-toleranceCents)
            val tolEnd = centsToDeg(toleranceCents)
            drawArc(
                color = TunerCenterBand.copy(alpha = 0.85f),
                startAngle = tolStart,
                sweepAngle = tolEnd - tolStart,
                useCenter = true,
                topLeft = Offset(pivotX - outerRadius * 0.90f, pivotY - outerRadius * 0.90f),
                size = Size(outerRadius * 1.80f, outerRadius * 1.80f)
            )

            // Main arc base
            drawArc(
                color = TunerTickLight.copy(alpha = 0.4f),
                startAngle = startDeg,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = Offset(pivotX - outerRadius, pivotY - outerRadius),
                size = Size(outerRadius * 2f, outerRadius * 2f),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Tick marks every 2 cents (-50..50)
            for (c in -50..50 step 2) {
                val deg = centsToDeg(c.toFloat())
                val rad = deg * (PI / 180.0)
                val isMajor = c % 10 == 0
                val isMid = c % 5 == 0
                val inTarget = abs(c) <= toleranceCents

                val tickLen = when {
                    c == 0 -> 14.dp.toPx()
                    isMajor -> 11.dp.toPx()
                    isMid -> 8.dp.toPx()
                    else -> 5.dp.toPx()
                }
                val rOuter = outerRadius
                val rInner = outerRadius - tickLen
                val tickColor = when {
                    inTarget -> TunerGreen
                    isMajor -> Color(0xFFCFD8E0)
                    else -> TunerTickLight.copy(alpha = 0.6f)
                }

                drawLine(
                    color = tickColor,
                    start = Offset(
                        pivotX + (rInner * cos(rad)).toFloat(),
                        pivotY + (rInner * sin(rad)).toFloat()
                    ),
                    end = Offset(
                        pivotX + (rOuter * cos(rad)).toFloat(),
                        pivotY + (rOuter * sin(rad)).toFloat()
                    ),
                    strokeWidth = if (c == 0) 2.5.dp.toPx() else if (isMajor) 1.6.dp.toPx() else 1.dp.toPx()
                )

                if (isMajor) {
                    val label = c.toString()
                    val labelStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = if (c == 0) FontWeight.Bold else FontWeight.Normal,
                        color = if (inTarget) TunerGreen else Color(0xFFB5C0CA)
                    )
                    val measured = textMeasurer.measure(label, labelStyle)
                    val rLabel = outerRadius + 11.dp.toPx()
                    val lx = pivotX + (rLabel * cos(rad)).toFloat() - measured.size.width / 2f
                    val ly = pivotY + (rLabel * sin(rad)).toFloat() - measured.size.height / 2f
                    drawText(measured, topLeft = Offset(lx, ly))
                }
            }

            // Left & right neighbor note labels at -50 and +50
            val neighborStyle = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFA7B4C0)
            )
            val leftMeasured = textMeasurer.measure(leftNeighbor, neighborStyle)
            val rightMeasured = textMeasurer.measure(rightNeighbor, neighborStyle)
            val leftRad = startDeg * (PI / 180.0)
            val rightRad = endDeg * (PI / 180.0)
            drawText(
                leftMeasured,
                topLeft = Offset(
                    (pivotX + ((outerRadius - 18.dp.toPx()) * cos(leftRad)).toFloat() - leftMeasured.size.width / 2f)
                        .coerceAtLeast(2.dp.toPx()),
                    pivotY + ((outerRadius - 18.dp.toPx()) * sin(leftRad)).toFloat() + 6.dp.toPx()
                )
            )
            drawText(
                rightMeasured,
                topLeft = Offset(
                    (pivotX + ((outerRadius - 18.dp.toPx()) * cos(rightRad)).toFloat() - rightMeasured.size.width / 2f)
                        .coerceAtMost(size.width - rightMeasured.size.width - 2.dp.toPx()),
                    pivotY + ((outerRadius - 18.dp.toPx()) * sin(rightRad)).toFloat() + 6.dp.toPx()
                )
            )

            // Needle
            if (cents != null) {
                val needleDeg = centsToDeg(animatedCents)
                val needleRad = needleDeg * (PI / 180.0)
                val needleLen = outerRadius - 6.dp.toPx()
                val needleColor = when (verdict) {
                    PitchVerdict.ON_PITCH, PitchVerdict.HIT_CONFIRMED -> TunerGreen
                    PitchVerdict.TOO_LOW, PitchVerdict.TOO_HIGH -> TunerRed
                    else -> Color(0xFFB5C0CA)
                }
                drawLine(
                    color = needleColor,
                    start = Offset(
                        pivotX + (innerSectorRadius * 0.25f * cos(needleRad)).toFloat(),
                        pivotY + (innerSectorRadius * 0.25f * sin(needleRad)).toFloat()
                    ),
                    end = Offset(
                        pivotX + (needleLen * cos(needleRad)).toFloat(),
                        pivotY + (needleLen * sin(needleRad)).toFloat()
                    ),
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Boxed numeric cents readout badge (like "-39¢" in the reference tuner)
        val centsInt = cents?.roundToInt()
        val centsText = when {
            centsInt == null -> "— $centsUnit"
            centsInt > 0 -> "+$centsInt $centsUnit"
            else -> "$centsInt $centsUnit"
        }
        val badgeColor = when (verdict) {
            PitchVerdict.ON_PITCH, PitchVerdict.HIT_CONFIRMED -> TunerGreen
            PitchVerdict.TOO_LOW -> TunerAmber
            PitchVerdict.TOO_HIGH -> TunerRed
            else -> Color(0xFF9FB2C5)
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp, bottom = 10.dp)
                .background(Color(0xFF1F2A33), RoundedCornerShape(4.dp))
                .border(1.2.dp, badgeColor.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = centsText,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                color = badgeColor
            )
        }
    }
}

@Composable
private fun PitchTrajectoryDiagram(
    history: List<Float?>,
    toleranceCents: Float,
    targetNoteLabel: String
) {
    val maxChartCents = 45f
    val textMeasurer = rememberTextMeasurer()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(78.dp)
            .background(TunerGridBg, RoundedCornerShape(4.dp))
            .border(1.dp, Color(0xFF3A4550), RoundedCornerShape(4.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 26.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
        ) {
            fun centsToY(c: Float): Float {
                val clamped = c.coerceIn(-maxChartCents, maxChartCents)
                val norm = (maxChartCents - clamped) / (2f * maxChartCents) // +45 -> 0f (top), -45 -> 1f (bottom)
                return norm * size.height
            }

            // Shaded center corridor (±toleranceCents around 0)
            val bandTop = centsToY(toleranceCents.coerceAtMost(maxChartCents))
            val bandBottom = centsToY(-toleranceCents.coerceAtMost(maxChartCents))
            drawRect(
                color = TunerCenterBand.copy(alpha = 0.55f),
                topLeft = Offset(0f, bandTop),
                size = Size(size.width, (bandBottom - bandTop).coerceAtLeast(2f))
            )

            // Horizontal cent grid lines (+40, +30, +20, +10, 0, -10, -20, -30, -40)
            val labelStyle = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 8.sp,
                color = Color(0xFF8C9BA8)
            )
            for (c in -40..40 step 10) {
                val y = centsToY(c.toFloat())
                val isZero = c == 0
                drawLine(
                    color = if (isZero) TunerGreen.copy(alpha = 0.7f) else TunerGridLine,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = if (isZero) 1.4.dp.toPx() else 0.7.dp.toPx()
                )
                if (c % 20 == 0 || c == 0) {
                    val lbl = if (c > 0) "+$c" else "$c"
                    val m = textMeasurer.measure(lbl, labelStyle)
                    drawText(
                        m,
                        topLeft = Offset(
                            -m.size.width - 4.dp.toPx(),
                            (y - m.size.height / 2f).coerceIn(0f, size.height - m.size.height)
                        )
                    )
                }
            }

            // Vertical time grid lines
            val vCols = 8
            for (i in 1 until vCols) {
                val x = size.width * (i.toFloat() / vCols)
                drawLine(
                    color = TunerGridLine.copy(alpha = 0.55f),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 0.6.dp.toPx()
                )
            }

            // Target note marker inside left center corridor
            val targetTag = textMeasurer.measure(
                targetNoteLabel,
                TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = TunerGreen.copy(alpha = 0.85f)
                )
            )
            drawText(
                targetTag,
                topLeft = Offset(4.dp.toPx(), (centsToY(0f) - targetTag.size.height / 2f))
            )

            // Live pitch line trajectory
            if (history.isNotEmpty()) {
                val capacity = 96
                val xStep = size.width / (capacity - 1).toFloat()
                val startIndexOffset = (capacity - history.size).coerceAtLeast(0)

                val segmentPath = Path()
                var hasOpenSegment = false
                var lastPoint: Offset? = null
                var lastCents: Float? = null

                history.forEachIndexed { idx, value ->
                    val x = (startIndexOffset + idx) * xStep
                    if (value != null) {
                        val y = centsToY(value)
                        if (!hasOpenSegment) {
                            segmentPath.moveTo(x, y)
                            hasOpenSegment = true
                        } else {
                            segmentPath.lineTo(x, y)
                        }
                        lastPoint = Offset(x, y)
                        lastCents = value
                    } else if (hasOpenSegment) {
                        drawPath(
                            path = segmentPath,
                            color = Color.White,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                        segmentPath.reset()
                        hasOpenSegment = false
                    }
                }

                if (hasOpenSegment) {
                    drawPath(
                        path = segmentPath,
                        color = Color.White,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Current live dot at the tip of the trajectory
                if (lastPoint != null && lastCents != null) {
                    val dotColor = if (abs(lastCents!!) <= toleranceCents) TunerGreen else TunerRed
                    drawCircle(
                        color = dotColor,
                        radius = 4.dp.toPx(),
                        center = lastPoint!!
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 4.dp.toPx(),
                        center = lastPoint!!,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun VerdictStrip(
    state: TunerUiState,
    strings: LocalizedStrings
) {
    val centsRounded = state.centsFromTarget?.roundToInt()
    val bannerBg = when (state.verdict) {
        PitchVerdict.HIT_CONFIRMED -> InkHitGreen
        PitchVerdict.ON_PITCH -> Color(0xFF234232)
        PitchVerdict.TOO_LOW -> Color(0xFF3E301F)
        PitchVerdict.TOO_HIGH -> Color(0xFF422224)
        else -> Color(0xFF1A1F24)
    }
    val bannerTextColor = when (state.verdict) {
        PitchVerdict.HIT_CONFIRMED -> PaperCream
        PitchVerdict.ON_PITCH -> TunerGreen
        PitchVerdict.TOO_LOW -> TunerAmber
        PitchVerdict.TOO_HIGH -> TunerRed
        else -> Color(0xFFCFD8E0)
    }

    val message = when (state.verdict) {
        PitchVerdict.HIT_CONFIRMED -> strings.noteHitVerdict(state.selectedNoteLabel)
        PitchVerdict.ON_PITCH -> {
            val sign = if ((centsRounded ?: 0) > 0) "+" else ""
            strings.onPitchVerdict("$sign${centsRounded ?: 0}")
        }
        PitchVerdict.TOO_LOW -> strings.tooLowVerdict(centsRounded ?: 0, state.octaveDiffFromTarget)
        PitchVerdict.TOO_HIGH -> strings.tooHighVerdict(centsRounded ?: 0, state.octaveDiffFromTarget)
        PitchVerdict.MIC_PAUSED -> when (state.micError) {
            MicError.UNAVAILABLE -> strings.micUnavailable
            MicError.INIT_FAILED -> strings.micInitFailed
            MicError.NO_PERMISSION -> strings.micNoPermission
            null -> strings.micPaused
        }
        PitchVerdict.SILENT -> {
            if (!state.holdTone && state.isPlayingTone) {
                strings.listenAndSing
            } else {
                strings.singCenteredHint(state.selectedNoteLabel)
            }
        }
        PitchVerdict.NO_MIC -> strings.enableMicShort
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bannerBg, RoundedCornerShape(4.dp))
            .border(1.dp, bannerTextColor.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
            .testTag("tuner_verdict_banner")
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            when (state.verdict) {
                PitchVerdict.HIT_CONFIRMED, PitchVerdict.ON_PITCH -> {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = bannerTextColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                PitchVerdict.TOO_LOW -> {
                    Icon(
                        imageVector = Icons.Filled.ArrowUpward,
                        contentDescription = null,
                        tint = bannerTextColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                PitchVerdict.TOO_HIGH -> {
                    Icon(
                        imageVector = Icons.Filled.ArrowDownward,
                        contentDescription = null,
                        tint = bannerTextColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                else -> Unit
            }
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = bannerTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (state.inTuneHoldProgress > 0.02f && state.verdict != PitchVerdict.HIT_CONFIRMED) {
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color(0xFF18221C))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(state.inTuneHoldProgress.coerceIn(0f, 1f))
                        .height(4.dp)
                        .background(TunerGreen)
                )
            }
        }
    }
}
