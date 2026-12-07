package com.example.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.InkBlack
import com.example.ui.theme.InkHatch
import com.example.ui.theme.PaperCream
import com.example.ui.theme.PaperLine
import kotlin.math.sin
import kotlin.random.Random

/**
 * Draws a warm ruled notebook paper background with subtly organic hand-ruled lines.
 */
fun Modifier.notebookPaperBackground(
    paperColor: Color = PaperCream,
    lineColor: Color = PaperLine,
    lineSpacing: Dp = 26.dp
): Modifier = this.drawBehind {
    drawRect(color = paperColor)
    val spacingPx = lineSpacing.toPx()
    if (spacingPx > 0f) {
        var y = spacingPx
        var rowIdx = 0
        while (y < size.height) {
            val tilt = ((rowIdx % 5) - 2) * 0.35.dp.toPx()
            val midWave = sin(rowIdx * 1.3f) * 0.5.dp.toPx()
            val linePath = Path().apply {
                moveTo(0f, y - tilt)
                quadraticTo(
                    size.width * 0.5f,
                    y + midWave,
                    size.width,
                    y + tilt
                )
            }
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 1.dp.toPx())
            )
            y += spacingPx
            rowIdx++
        }
    }
}

/**
 * Draws a hand-sketched wobbled box with organic corners, subtle pen tremor,
 * corner overhangs, optional diagonal hatch shading, and a second loose sketch stroke.
 */
fun Modifier.sketchyBox(
    fillColor: Color = Color.Transparent,
    borderColor: Color = InkBlack,
    borderWidth: Dp = 1.8.dp,
    hatched: Boolean = false,
    hatchColor: Color = InkHatch.copy(alpha = 0.30f),
    doubleStroke: Boolean = true,
    overhang: Dp = 2.2.dp,
    wobble: Dp = 1.25.dp,
    seed: Int = 0
): Modifier = this.drawWithContent {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) {
        drawContent()
        return@drawWithContent
    }

    val boxSeed = seed * 7919 + w.toInt() * 31 + h.toInt() * 17
    val wobblePx = wobble.toPx()
    val overhangPx = overhang.toPx()

    // Organic slightly-imperfect shape for background fill & hatching
    val fillPath = buildWobbledClosedPath(
        w = w,
        h = h,
        wobblePx = wobblePx * 0.85f,
        seed = boxSeed
    )

    if (fillColor != Color.Transparent) {
        drawPath(path = fillPath, color = fillColor)
    }

    if (hatched) {
        clipPath(fillPath) {
            drawSketchyHatch(
                w = w,
                h = h,
                color = hatchColor,
                seed = boxSeed + 101
            )
        }
    }

    drawContent()

    if (borderWidth > 0.dp) {
        val strokePx = borderWidth.toPx()
        // Primary hand-inked stroke with overhanging corners
        drawHandDrawnRectPass(
            w = w,
            h = h,
            color = borderColor,
            strokeWidth = strokePx,
            wobblePx = wobblePx,
            overhangPx = overhangPx,
            seed = boxSeed
        )

        // Secondary loose sketch pass (like a quick second pen outline)
        if (doubleStroke) {
            drawHandDrawnRectPass(
                w = w,
                h = h,
                color = borderColor.copy(alpha = 0.72f),
                strokeWidth = (strokePx * 0.48f).coerceAtLeast(0.9.dp.toPx()),
                wobblePx = wobblePx * 1.2f,
                overhangPx = overhangPx * 1.25f,
                seed = boxSeed + 4099
            )
        }
    }
}

/**
 * Applies only hand-drawn diagonal hatch shading behind content.
 */
fun Modifier.sketchyHatch(
    fillColor: Color = Color.Transparent,
    hatchColor: Color = InkHatch.copy(alpha = 0.28f),
    seed: Int = 0
): Modifier = this.drawBehind {
    if (fillColor != Color.Transparent) {
        drawRect(color = fillColor)
    }
    drawSketchyHatch(
        w = size.width,
        h = size.height,
        color = hatchColor,
        seed = seed + size.width.toInt() * 13
    )
}

private fun DrawScope.drawSketchyHatch(
    w: Float,
    h: Float,
    color: Color,
    seed: Int
) {
    val rng = Random(seed)
    val baseStep = 6.5.dp.toPx()
    val strokeW = 1.dp.toPx()
    var x = -h
    while (x < w + h) {
        val jitter1 = (rng.nextFloat() - 0.5f) * 1.4.dp.toPx()
        val jitter2 = (rng.nextFloat() - 0.5f) * 1.4.dp.toPx()
        val midY = h * 0.5f + (rng.nextFloat() - 0.5f) * 2.dp.toPx()
        val path = Path().apply {
            moveTo(x + jitter1, h)
            quadraticTo(x + h * 0.5f + jitter2, midY, x + h + jitter2, 0f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )
        x += baseStep + (rng.nextFloat() - 0.5f) * 1.2.dp.toPx()
    }
}

private fun buildWobbledClosedPath(
    w: Float,
    h: Float,
    wobblePx: Float,
    seed: Int
): Path {
    val rng = Random(seed)
    fun j() = (rng.nextFloat() - 0.5f) * 2f * wobblePx

    val tl = Offset(j() * 0.5f, j() * 0.5f)
    val tr = Offset(w + j() * 0.5f, j() * 0.5f)
    val br = Offset(w + j() * 0.5f, h + j() * 0.5f)
    val bl = Offset(j() * 0.5f, h + j() * 0.5f)

    return Path().apply {
        moveTo(tl.x, tl.y)
        quadraticTo(w * 0.5f, j(), tr.x, tr.y)
        quadraticTo(w + j(), h * 0.5f, br.x, br.y)
        quadraticTo(w * 0.5f, h + j(), bl.x, bl.y)
        quadraticTo(j(), h * 0.5f, tl.x, tl.y)
        close()
    }
}

private fun DrawScope.drawHandDrawnRectPass(
    w: Float,
    h: Float,
    color: Color,
    strokeWidth: Float,
    wobblePx: Float,
    overhangPx: Float,
    seed: Int
) {
    val rng = Random(seed)
    fun j(scale: Float = 1f) = (rng.nextFloat() - 0.5f) * 2f * wobblePx * scale
    fun oh() = overhangPx * (0.5f + rng.nextFloat() * 0.7f)

    val strokeStyle = Stroke(
        width = strokeWidth,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )

    // Top edge
    drawWobbledEdge(
        start = Offset(-oh(), j(0.7f)),
        end = Offset(w + oh(), j(0.7f)),
        ctrlOffset = Offset(0f, j(1.1f)),
        color = color,
        style = strokeStyle
    )
    // Bottom edge
    drawWobbledEdge(
        start = Offset(-oh(), h + j(0.7f)),
        end = Offset(w + oh(), h + j(0.7f)),
        ctrlOffset = Offset(0f, j(1.1f)),
        color = color,
        style = strokeStyle
    )
    // Left edge
    drawWobbledEdge(
        start = Offset(j(0.7f), -oh()),
        end = Offset(j(0.7f), h + oh()),
        ctrlOffset = Offset(j(1.1f), 0f),
        color = color,
        style = strokeStyle
    )
    // Right edge
    drawWobbledEdge(
        start = Offset(w + j(0.7f), -oh()),
        end = Offset(w + j(0.7f), h + oh()),
        ctrlOffset = Offset(j(1.1f), 0f),
        color = color,
        style = strokeStyle
    )
}

private fun DrawScope.drawWobbledEdge(
    start: Offset,
    end: Offset,
    ctrlOffset: Offset,
    color: Color,
    style: Stroke
) {
    val mid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f)
    val path = Path().apply {
        moveTo(start.x, start.y)
        quadraticTo(mid.x + ctrlOffset.x, mid.y + ctrlOffset.y, end.x, end.y)
    }
    drawPath(path = path, color = color, style = style)
}

fun DrawScope.drawSketchyLine(
    start: Offset,
    end: Offset,
    color: Color,
    strokeWidth: Float,
    wobblePx: Float,
    seed: Int
) {
    val rng = Random(seed)
    val mid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f)
    val dx = (rng.nextFloat() - 0.5f) * 2f * wobblePx
    val dy = (rng.nextFloat() - 0.5f) * 2f * wobblePx
    val path = Path().apply {
        moveTo(start.x, start.y)
        quadraticTo(mid.x + dx, mid.y + dy, end.x, end.y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
    )
}
