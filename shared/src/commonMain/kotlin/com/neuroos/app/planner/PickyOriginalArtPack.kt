package com.neuroos.app.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 100% Original Public-Safe Art Pack for P.I.C.K.Y. Planner (Charity's 411 World).
 * Includes:
 * 1) 6 Procedural Studio Desk Surfaces (Warm Oak, Blush Terrazzo, Sage Botanical Linen,
 *    Starry Cosmos, Cozy Kraft, Signature Studio Dot)
 * 2) 10 Original Illustrated Vector Cover Artworks (Botanical, Ocean, Blossom, Celestial,
 *    Sunrise, Minimal, Lo-Fi Study, Honeycomb, Y2K Sparkle, Autumn Bookshop)
 * 3) 24 Original Die-Cut Vector Planner Stickers (Essentials, Cozy & Café, Pacing & Self-Care, Seasonal)
 *
 * Pure Compose Canvas code — 100% owned IP, zero external licensing restrictions,
 * ~0 KB APK bloat, and razor-sharp at any resolution on Android, Desktop, and Web.
 */

// =========================================================================
// 1. ORIGINAL STUDIO DESK SURFACES
// =========================================================================

@Composable
internal fun PickyOriginalDeskSurface(
    deskTheme: PickyDeskTheme,
    accentMain: Color,
    accentLight: Color,
    activeCover: PickyMoodCover?,
    darkMode: Boolean,
    calmMode: Boolean,
    modifier: Modifier = Modifier
) {
    val coverStart = activeCover?.let { Color(it.startHex) } ?: accentMain
    val coverEnd = activeCover?.let { Color(it.endHex) } ?: accentLight

    Canvas(modifier = modifier.fillMaxSize()) {
        when (deskTheme.id) {
            "warm-oak" -> {
                val baseTop = if (darkMode) Color(0xFF2B2018) else Color(0xFFDAB68C)
                val baseMid = if (darkMode) Color(0xFF231912) else Color(0xFFC99E70)
                val baseBot = if (darkMode) Color(0xFF1A120D) else Color(0xFFB58657)
                drawRect(Brush.verticalGradient(listOf(baseTop, baseMid, baseBot)))

                // Wood plank horizontal seams & gentle grain bands
                val plankH = 84.dp.toPx()
                val grainColor = if (darkMode) Color(0xFF3E2D20).copy(alpha = 0.40f) else Color(0xFF8C5D32).copy(alpha = 0.14f)
                val seamColor = if (darkMode) Color.Black.copy(alpha = 0.35f) else Color(0xFF6B4220).copy(alpha = 0.18f)
                var y = 0f
                var plankIdx = 0
                while (y < size.height) {
                    // Flowing subtle wood grain curves inside each plank
                    for (g in 1..4) {
                        val gy = y + plankH * (g / 5f)
                        val wave = Path().apply {
                            moveTo(0f, gy)
                            val amp = if ((plankIdx + g) % 2 == 0) 4.dp.toPx() else -3.dp.toPx()
                            cubicTo(
                                size.width * 0.30f, gy + amp,
                                size.width * 0.68f, gy - amp,
                                size.width, gy + amp * 0.4f
                            )
                        }
                        drawPath(wave, grainColor, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
                    }
                    drawLine(seamColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.2.dp.toPx())
                    y += plankH
                    plankIdx++
                }
                // Warm overhead desk lamp glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFF1C7).copy(alpha = if (darkMode) 0.14f else 0.32f), Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.12f),
                        radius = size.maxDimension * 0.58f
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.12f),
                    radius = size.maxDimension * 0.58f
                )
            }

            "pastel-terrazzo" -> {
                val baseTop = if (darkMode) Color(0xFF1F1D24) else Color(0xFFF9F3EC)
                val baseBot = if (darkMode) Color(0xFF17151C) else Color(0xFFF1E6DC)
                drawRect(Brush.linearGradient(listOf(baseTop, baseBot)))

                val chipColors = if (darkMode) {
                    listOf(
                        Color(0xFFD99BA6).copy(alpha = 0.25f),
                        Color(0xFF8AB094).copy(alpha = 0.24f),
                        Color(0xFFE0B879).copy(alpha = 0.22f),
                        Color(0xFFA799C9).copy(alpha = 0.22f),
                        Color(0xFFC98B72).copy(alpha = 0.24f)
                    )
                } else {
                    listOf(
                        Color(0xFFE7A9B3).copy(alpha = 0.50f),
                        Color(0xFF9AC0A2).copy(alpha = 0.48f),
                        Color(0xFFF0CB8B).copy(alpha = 0.52f),
                        Color(0xFFC3B5E0).copy(alpha = 0.46f),
                        Color(0xFFDF9B7E).copy(alpha = 0.46f)
                    )
                }
                val cell = 78.dp.toPx()
                var row = 0
                var y = 18.dp.toPx()
                while (y < size.height + cell) {
                    var col = 0
                    var x = if (row % 2 == 0) 20.dp.toPx() else 52.dp.toPx()
                    while (x < size.width + cell) {
                        val hash = (row * 31 + col * 17)
                        val color = chipColors[hash.mod(chipColors.size)]
                        val r = (7f + (hash.mod(7)) * 1.6f).dp.toPx()
                        val ox = ((hash * 13).mod(24) - 12).dp.toPx()
                        val oy = ((hash * 7).mod(22) - 11).dp.toPx()
                        val chip = Path().apply {
                            moveTo(x + ox - r * 0.9f, y + oy - r * 0.3f)
                            lineTo(x + ox + r * 0.2f, y + oy - r * 0.85f)
                            lineTo(x + ox + r * 0.95f, y + oy + r * 0.15f)
                            lineTo(x + ox + r * 0.1f, y + oy + r * 0.8f)
                            lineTo(x + ox - r * 0.75f, y + oy + r * 0.45f)
                            close()
                        }
                        drawPath(chip, color)
                        x += cell
                        col++
                    }
                    y += cell * 0.88f
                    row++
                }
            }

            "sage-botanical" -> {
                val top = if (darkMode) Color(0xFF14201B) else Color(0xFFE7EFE6)
                val mid = if (darkMode) Color(0xFF192821) else Color(0xFFDCE7DA)
                val bot = if (darkMode) Color(0xFF101A15) else Color(0xFFCFDDCF)
                drawRect(Brush.linearGradient(listOf(top, mid, bot)))

                // Subtle woven linen grid
                val weaveColor = if (darkMode) Color.White.copy(alpha = 0.03f) else Color(0xFF45634A).copy(alpha = 0.055f)
                val step = 16.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(weaveColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.8.dp.toPx())
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(weaveColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.8.dp.toPx())
                    y += step
                }

                // Delicate botanical eucalyptus sprigs in corners
                val leafColor = if (darkMode) Color(0xFF7CB084).copy(alpha = 0.18f) else Color(0xFF5D8563).copy(alpha = 0.20f)
                val stemColor = if (darkMode) Color(0xFF9AC9A1).copy(alpha = 0.22f) else Color(0xFF486B4D).copy(alpha = 0.26f)
                drawBotanicalSprig(
                    start = Offset(-10.dp.toPx(), size.height * 0.35f),
                    end = Offset(size.width * 0.24f, size.height * 0.06f),
                    stemColor = stemColor,
                    leafColor = leafColor
                )
                drawBotanicalSprig(
                    start = Offset(size.width + 10.dp.toPx(), size.height * 0.68f),
                    end = Offset(size.width * 0.76f, size.height * 0.94f),
                    stemColor = stemColor,
                    leafColor = leafColor
                )
            }

            "starry-cosmos" -> {
                val top = Color(0xFF0E1029)
                val mid = Color(0xFF1C1742)
                val bot = Color(0xFF2C1B4E)
                drawRect(Brush.linearGradient(listOf(top, mid, bot)))

                // Soft nebula glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF7C5CE0).copy(alpha = 0.26f), Color.Transparent),
                        center = Offset(size.width * 0.20f, size.height * 0.24f),
                        radius = size.maxDimension * 0.45f
                    ),
                    center = Offset(size.width * 0.20f, size.height * 0.24f),
                    radius = size.maxDimension * 0.45f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFE07CB8).copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.84f, size.height * 0.78f),
                        radius = size.maxDimension * 0.42f
                    ),
                    center = Offset(size.width * 0.84f, size.height * 0.78f),
                    radius = size.maxDimension * 0.42f
                )

                // Crisp scattered stars & 4-point sparkles
                val starStep = 74.dp.toPx()
                var r = 0
                var y = 26.dp.toPx()
                while (y < size.height) {
                    var c = 0
                    var x = 24.dp.toPx()
                    while (x < size.width) {
                        val h = (r * 37 + c * 23)
                        val sx = x + ((h * 11).mod(38) - 19).dp.toPx()
                        val sy = y + ((h * 17).mod(34) - 17).dp.toPx()
                        if (h % 5 == 0) {
                            drawFourPointStar(Offset(sx, sy), 5.5.dp.toPx(), Color(0xFFFFE599).copy(alpha = 0.65f))
                        } else {
                            val rad = (1.1f + (h % 3) * 0.65f).dp.toPx()
                            drawCircle(Color.White.copy(alpha = 0.45f), rad, Offset(sx, sy))
                        }
                        x += starStep
                        c++
                    }
                    y += starStep * 0.9f
                    r++
                }
            }

            "cozy-kraft" -> {
                val top = if (darkMode) Color(0xFF28221B) else Color(0xFFE6D5BD)
                val mid = if (darkMode) Color(0xFF211B15) else Color(0xFFDCC6A8)
                val bot = if (darkMode) Color(0xFF19140F) else Color(0xFFD1B795)
                drawRect(Brush.verticalGradient(listOf(top, mid, bot)))

                // Soft gingham / craft-table checkered overlay
                val band = 42.dp.toPx()
                val bandColor = if (darkMode) Color(0xFF3A3024).copy(alpha = 0.22f) else Color(0xFF9E7B56).copy(alpha = 0.085f)
                var x = 0f
                var idx = 0
                while (x < size.width) {
                    if (idx % 2 == 0) drawRect(bandColor, Offset(x, 0f), Size(band, size.height))
                    x += band
                    idx++
                }
                var y = 0f
                var rIdx = 0
                while (y < size.height) {
                    if (rIdx % 2 == 0) drawRect(bandColor, Offset(0f, y), Size(size.width, band))
                    y += band
                    rIdx++
                }
            }

            else -> {
                // Signature Studio Dot Mat (harmonized with active cover + accent)
                val topBg = when {
                    darkMode -> lerp(Color(0xFF0E131B), coverEnd, 0.24f)
                    calmMode -> lerp(Color(0xFFECE6DC), coverStart, 0.22f)
                    else -> lerp(Color(0xFFF3EEE6), coverStart, 0.30f)
                }
                val midBg = when {
                    darkMode -> lerp(Color(0xFF141B26), accentMain, 0.18f)
                    calmMode -> lerp(Color(0xFFE7DFD3), accentLight, 0.35f)
                    else -> lerp(Color(0xFFEDE5D9), accentLight, 0.42f)
                }
                val bottomBg = when {
                    darkMode -> lerp(Color(0xFF0B0F17), coverStart, 0.18f)
                    calmMode -> lerp(Color(0xFFDFD5C6), coverEnd, 0.22f)
                    else -> lerp(Color(0xFFE3D8C8), coverEnd, 0.32f)
                }
                drawRect(Brush.linearGradient(listOf(topBg, midBg, bottomBg)))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(coverStart.copy(alpha = if (darkMode) 0.16f else 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.20f),
                        radius = size.maxDimension * 0.48f
                    ),
                    center = Offset(size.width * 0.16f, size.height * 0.20f),
                    radius = size.maxDimension * 0.48f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(coverEnd.copy(alpha = if (darkMode) 0.14f else 0.20f), Color.Transparent),
                        center = Offset(size.width * 0.86f, size.height * 0.80f),
                        radius = size.maxDimension * 0.52f
                    ),
                    center = Offset(size.width * 0.86f, size.height * 0.80f),
                    radius = size.maxDimension * 0.52f
                )
                val dotColor = if (darkMode) Color.White.copy(alpha = 0.045f) else Color(0xFF3E3A34).copy(alpha = 0.055f)
                val step = 30.dp.toPx()
                if (step > 8f) {
                    var x = step * 0.5f
                    while (x < size.width) {
                        var y = step * 0.5f
                        while (y < size.height) {
                            drawCircle(color = dotColor, radius = 1.25.dp.toPx(), center = Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }
            }
        }
    }
}

// =========================================================================
// 2. ORIGINAL ILLUSTRATED VECTOR COVER ARTWORKS
// =========================================================================

@Composable
internal fun PickyOriginalCoverArtwork(
    cover: PickyMoodCover,
    modifier: Modifier = Modifier
) {
    val startColor = Color(cover.startHex)
    val endColor = Color(cover.endHex)

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(Brush.linearGradient(listOf(startColor, endColor)))

        when (cover.artStyle) {
            "botanical" -> {
                // Soft sun halo + rolling meadow hills + eucalyptus sprigs
                drawCircle(
                    color = Color(0xFFFFF8E1).copy(alpha = 0.42f),
                    radius = size.minDimension * 0.34f,
                    center = Offset(size.width * 0.78f, size.height * 0.26f)
                )
                val hill1 = Path().apply {
                    moveTo(0f, size.height * 0.72f)
                    quadraticTo(size.width * 0.30f, size.height * 0.50f, size.width * 0.65f, size.height * 0.72f)
                    quadraticTo(size.width * 0.85f, size.height * 0.84f, size.width, size.height * 0.66f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(hill1, Color(0xFF2F5E45).copy(alpha = 0.28f))
                val hill2 = Path().apply {
                    moveTo(0f, size.height * 0.84f)
                    quadraticTo(size.width * 0.45f, size.height * 0.66f, size.width, size.height * 0.86f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(hill2, Color(0xFF1F4230).copy(alpha = 0.34f))
                drawBotanicalSprig(
                    start = Offset(size.width * 0.08f, size.height * 0.96f),
                    end = Offset(size.width * 0.28f, size.height * 0.22f),
                    stemColor = Color.White.copy(alpha = 0.55f),
                    leafColor = Color.White.copy(alpha = 0.34f)
                )
            }

            "ocean" -> {
                // Warm coastal sun + 3 layered wave crests
                drawCircle(
                    color = Color(0xFFFFF5D6).copy(alpha = 0.45f),
                    radius = size.minDimension * 0.28f,
                    center = Offset(size.width * 0.82f, size.height * 0.28f)
                )
                val waveAlphas = listOf(0.22f, 0.32f, 0.42f)
                val waveHeights = listOf(0.56f, 0.70f, 0.83f)
                waveHeights.forEachIndexed { idx, hf ->
                    val yBase = size.height * hf
                    val amp = size.height * 0.07f
                    val path = Path().apply {
                        moveTo(0f, yBase)
                        cubicTo(size.width * 0.25f, yBase - amp, size.width * 0.50f, yBase + amp, size.width * 0.75f, yBase - amp * 0.6f)
                        quadraticTo(size.width * 0.90f, yBase - amp * 0.2f, size.width, yBase + amp * 0.4f)
                        lineTo(size.width, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                    drawPath(path, Color.White.copy(alpha = waveAlphas[idx]))
                }
            }

            "blossom" -> {
                // Floating sakura / blossom flowers & drifting petals
                val centers = listOf(
                    Offset(size.width * 0.16f, size.height * 0.28f) to size.minDimension * 0.14f,
                    Offset(size.width * 0.84f, size.height * 0.34f) to size.minDimension * 0.18f,
                    Offset(size.width * 0.72f, size.height * 0.78f) to size.minDimension * 0.12f,
                    Offset(size.width * 0.28f, size.height * 0.80f) to size.minDimension * 0.10f
                )
                centers.forEach { (center, rad) ->
                    for (i in 0 until 5) {
                        val angle = (i * 72.0) * PI / 180.0
                        val px = center.x + (cos(angle) * rad * 0.65f).toFloat()
                        val py = center.y + (sin(angle) * rad * 0.65f).toFloat()
                        drawCircle(Color.White.copy(alpha = 0.36f), rad * 0.52f, Offset(px, py))
                    }
                    drawCircle(Color(0xFFFFF3B0).copy(alpha = 0.75f), rad * 0.26f, center)
                }
            }

            "celestial" -> {
                // Crescent moon + golden constellation + twinkling 4-point stars
                val moonC = Offset(size.width * 0.82f, size.height * 0.34f)
                val moonR = size.minDimension * 0.22f
                drawCircle(Color(0xFFFFF0B8), moonR, moonC)
                drawCircle(endColor, moonR * 0.88f, Offset(moonC.x + moonR * 0.36f, moonC.y - moonR * 0.12f))

                val pts = listOf(
                    Offset(size.width * 0.12f, size.height * 0.28f),
                    Offset(size.width * 0.26f, size.height * 0.54f),
                    Offset(size.width * 0.44f, size.height * 0.38f),
                    Offset(size.width * 0.60f, size.height * 0.68f)
                )
                for (i in 0 until pts.lastIndex) {
                    drawLine(Color.White.copy(alpha = 0.26f), pts[i], pts[i + 1], strokeWidth = 1.2.dp.toPx())
                }
                pts.forEach { pt ->
                    drawFourPointStar(pt, 5.5.dp.toPx(), Color(0xFFFFE599).copy(alpha = 0.9f))
                }
                drawFourPointStar(Offset(size.width * 0.68f, size.height * 0.22f), 4.dp.toPx(), Color.White.copy(alpha = 0.8f))
            }

            "sunrise" -> {
                // Radiating warm sunbeams & arched horizon
                val sunCenter = Offset(size.width * 0.50f, size.height * 0.88f)
                for (i in 0..8) {
                    val angle = (-165 + i * 19.0) * PI / 180.0
                    val end = Offset(
                        sunCenter.x + (cos(angle) * size.maxDimension).toFloat(),
                        sunCenter.y + (sin(angle) * size.maxDimension).toFloat()
                    )
                    drawLine(Color.White.copy(alpha = 0.16f), sunCenter, end, strokeWidth = 10.dp.toPx())
                }
                drawCircle(Color(0xFFFFF5C2).copy(alpha = 0.65f), size.minDimension * 0.34f, sunCenter)
                drawCircle(Color.White.copy(alpha = 0.38f), size.minDimension * 0.46f, sunCenter, style = Stroke(2.dp.toPx()))
            }

            "lofi" -> {
                // Cozy moonlit study window + desk lamp glow + steaming mug silhouette
                val winLeft = size.width * 0.66f
                val winTop = size.height * 0.14f
                val winW = size.width * 0.26f
                val winH = size.height * 0.64f
                drawRoundRect(
                    color = Color(0xFF1B1F3B).copy(alpha = 0.78f),
                    topLeft = Offset(winLeft, winTop),
                    size = Size(winW, winH),
                    cornerRadius = CornerRadius(10.dp.toPx())
                )
                drawCircle(Color(0xFFFFE6A7), winW * 0.16f, Offset(winLeft + winW * 0.68f, winTop + winH * 0.28f))
                drawFourPointStar(Offset(winLeft + winW * 0.28f, winTop + winH * 0.24f), 3.5.dp.toPx(), Color.White)
                // Window mullions
                drawLine(Color(0xFFE6C8A0).copy(alpha = 0.65f), Offset(winLeft + winW / 2f, winTop), Offset(winLeft + winW / 2f, winTop + winH), 2.dp.toPx())
                drawLine(Color(0xFFE6C8A0).copy(alpha = 0.65f), Offset(winLeft, winTop + winH / 2f), Offset(winLeft + winW, winTop + winH / 2f), 2.dp.toPx())
                // Warm desk lamp cone
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFDDA1).copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(size.width * 0.22f, size.height * 0.75f),
                        radius = size.minDimension * 0.75f
                    ),
                    center = Offset(size.width * 0.22f, size.height * 0.75f),
                    radius = size.minDimension * 0.75f
                )
            }

            "honeycomb" -> {
                // Geometric golden honeycomb cells
                val r = 18.dp.toPx()
                val hexW = r * 1.732f
                val hexH = r * 1.5f
                var row = 0
                var cy = r
                while (cy < size.height + r) {
                    var cx = if (row % 2 == 0) r else r + hexW * 0.5f
                    while (cx < size.width + r) {
                        val hex = Path().apply {
                            for (i in 0 until 6) {
                                val a = (60.0 * i - 30.0) * PI / 180.0
                                val px = cx + (r * 0.90f * cos(a)).toFloat()
                                val py = cy + (r * 0.90f * sin(a)).toFloat()
                                if (i == 0) moveTo(px, py) else lineTo(px, py)
                            }
                            close()
                        }
                        if ((row + (cx / hexW).toInt()) % 4 == 0) {
                            drawPath(hex, Color.White.copy(alpha = 0.18f))
                        }
                        drawPath(hex, Color.White.copy(alpha = 0.28f), style = Stroke(1.3.dp.toPx()))
                        cx += hexW
                    }
                    cy += hexH
                    row++
                }
            }

            "y2k" -> {
                // Iridescent retro perspective grid + chrome Y2K sparkles
                val gridColor = Color.White.copy(alpha = 0.24f)
                val step = 20.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, size.height * 0.52f), Offset(x, size.height), 1.dp.toPx())
                    x += step
                }
                var y = size.height * 0.52f
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                    y += step * 0.75f
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFC1E3).copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(size.width * 0.76f, size.height * 0.30f),
                        radius = size.minDimension * 0.45f
                    ),
                    center = Offset(size.width * 0.76f, size.height * 0.30f),
                    radius = size.minDimension * 0.45f
                )
                drawFourPointStar(Offset(size.width * 0.76f, size.height * 0.28f), 11.dp.toPx(), Color.White.copy(alpha = 0.92f))
                drawFourPointStar(Offset(size.width * 0.87f, size.height * 0.46f), 6.dp.toPx(), Color(0xFFFFF59D))
                drawFourPointStar(Offset(size.width * 0.16f, size.height * 0.26f), 7.dp.toPx(), Color.White.copy(alpha = 0.82f))
            }

            "autumn" -> {
                // Cozy arched gold frame + floating autumn leaves
                drawRoundRect(
                    color = Color(0xFFFFE0A3).copy(alpha = 0.42f),
                    topLeft = Offset(10.dp.toPx(), 10.dp.toPx()),
                    size = Size(size.width - 20.dp.toPx(), size.height - 20.dp.toPx()),
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style = Stroke(1.5.dp.toPx())
                )
                val leaves = listOf(
                    Triple(Offset(size.width * 0.18f, size.height * 0.32f), 14.dp.toPx(), -22f),
                    Triple(Offset(size.width * 0.82f, size.height * 0.28f), 18.dp.toPx(), 28f),
                    Triple(Offset(size.width * 0.74f, size.height * 0.74f), 15.dp.toPx(), -35f)
                )
                leaves.forEach { (pos, sz, deg) ->
                    rotate(deg, pos) {
                        val leaf = Path().apply {
                            moveTo(pos.x, pos.y - sz)
                            quadraticTo(pos.x + sz * 0.85f, pos.y, pos.x, pos.y + sz)
                            quadraticTo(pos.x - sz * 0.85f, pos.y, pos.x, pos.y - sz)
                            close()
                        }
                        drawPath(leaf, Color(0xFFFFDF9E).copy(alpha = 0.42f))
                        drawLine(Color.White.copy(alpha = 0.55f), Offset(pos.x, pos.y - sz * 0.7f), Offset(pos.x, pos.y + sz * 1.15f), 1.4.dp.toPx())
                    }
                }
            }

            else -> {
                // Minimal Architectural Foil Arches
                val archColor = Color.White.copy(alpha = 0.35f)
                drawRoundRect(
                    color = archColor,
                    topLeft = Offset(size.width * 0.62f, size.height * 0.12f),
                    size = Size(size.width * 0.30f, size.height * 0.76f),
                    cornerRadius = CornerRadius(80.dp.toPx()),
                    style = Stroke(1.8.dp.toPx())
                )
                drawCircle(archColor, size.minDimension * 0.18f, Offset(size.width * 0.77f, size.height * 0.42f))
            }
        }
    }
}

// =========================================================================
// 3. ORIGINAL DIE-CUT VECTOR PLANNER STICKERS (24 Designs)
// =========================================================================

@Composable
internal fun PickyOriginalVectorSticker(
    sticker: PickyVectorStickerDef,
    modifier: Modifier = Modifier,
    withDieCutBacking: Boolean = true,
    harmonizeAccent: Color? = null
) {
    val basePrimary = Color(sticker.primaryHex)
    val baseSecondary = Color(sticker.secondaryHex)
    val baseAccent = Color(sticker.accentHex)

    // When AIO Sticker Harmony is enabled, gently harmonize the vector sticker's tones
    // with the active planner palette so every sticker looks custom-designed for the spread!
    val primary = if (harmonizeAccent != null) lerp(basePrimary, harmonizeAccent, 0.58f) else basePrimary
    val secondary = if (harmonizeAccent != null) lerp(baseSecondary, lerp(harmonizeAccent, Color.White, 0.65f), 0.52f) else baseSecondary
    val accent = if (harmonizeAccent != null) lerp(baseAccent, lerp(harmonizeAccent, Color(0xFF1F242D), 0.35f), 0.48f) else baseAccent

    if (withDieCutBacking) {
        Surface(
            color = Color.White.copy(alpha = 0.94f),
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 3.dp,
            border = BorderStroke(1.5.dp, primary.copy(alpha = 0.38f)),
            modifier = modifier
        ) {
            Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
                VectorStickerCanvas(sticker.id, primary, secondary, accent, Modifier.fillMaxSize())
            }
        }
    } else {
        VectorStickerCanvas(sticker.id, primary, secondary, accent, modifier)
    }
}

@Composable
private fun VectorStickerCanvas(
    id: String,
    primary: Color,
    secondary: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = size.minDimension * 0.42f

        when (id) {
            "vec_ribbon_priority" -> {
                val ribbon = Path().apply {
                    moveTo(w * 0.10f, h * 0.24f)
                    lineTo(w * 0.90f, h * 0.24f)
                    lineTo(w * 0.78f, h * 0.50f)
                    lineTo(w * 0.90f, h * 0.76f)
                    lineTo(w * 0.10f, h * 0.76f)
                    lineTo(w * 0.20f, h * 0.50f)
                    close()
                }
                drawPath(ribbon, primary)
                drawPath(ribbon, accent, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
                drawFourPointStar(Offset(cx, cy), r * 0.32f, secondary)
            }

            "vec_sticky_tab" -> {
                drawRoundRect(secondary, Offset(w * 0.12f, h * 0.16f), Size(w * 0.76f, h * 0.68f), CornerRadius(8.dp.toPx()))
                drawRect(primary, Offset(w * 0.12f, h * 0.16f), Size(w * 0.76f, h * 0.18f))
                drawLine(accent.copy(alpha = 0.6f), Offset(w * 0.24f, h * 0.50f), Offset(w * 0.74f, h * 0.50f), 2.5.dp.toPx(), cap = StrokeCap.Round)
                drawLine(accent.copy(alpha = 0.45f), Offset(w * 0.24f, h * 0.66f), Offset(w * 0.62f, h * 0.66f), 2.5.dp.toPx(), cap = StrokeCap.Round)
            }

            "vec_binder_clip" -> {
                // Wire handles
                drawCircle(accent, r * 0.34f, Offset(cx, h * 0.26f), style = Stroke(2.4.dp.toPx()))
                val clipBody = Path().apply {
                    moveTo(w * 0.24f, h * 0.36f)
                    lineTo(w * 0.76f, h * 0.36f)
                    lineTo(w * 0.86f, h * 0.84f)
                    lineTo(w * 0.14f, h * 0.84f)
                    close()
                }
                drawPath(clipBody, primary)
                drawLine(secondary, Offset(w * 0.22f, h * 0.72f), Offset(w * 0.78f, h * 0.72f), 3.dp.toPx(), cap = StrokeCap.Round)
            }

            "vec_check_burst" -> {
                val petals = 10
                for (i in 0 until petals) {
                    val a = (i * (360.0 / petals)) * PI / 180.0
                    drawCircle(secondary, r * 0.36f, Offset(cx + (cos(a) * r * 0.62f).toFloat(), cy + (sin(a) * r * 0.62f).toFloat()))
                }
                drawCircle(primary, r * 0.78f, Offset(cx, cy))
                val check = Path().apply {
                    moveTo(cx - r * 0.34f, cy + r * 0.02f)
                    lineTo(cx - r * 0.08f, cy + r * 0.28f)
                    lineTo(cx + r * 0.36f, cy - r * 0.26f)
                }
                drawPath(check, Color.White, style = Stroke(3.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            "vec_pin_tack" -> {
                drawLine(accent, Offset(cx, h * 0.56f), Offset(cx, h * 0.90f), 2.8.dp.toPx(), cap = StrokeCap.Round)
                drawOval(secondary, Offset(w * 0.22f, h * 0.44f), Size(w * 0.56f, h * 0.20f))
                drawCircle(primary, r * 0.52f, Offset(cx, h * 0.34f))
                drawCircle(Color.White.copy(alpha = 0.55f), r * 0.16f, Offset(cx - r * 0.18f, h * 0.26f))
            }

            "vec_sparkle_cluster" -> {
                drawFourPointStar(Offset(cx - r * 0.20f, cy - r * 0.10f), r * 0.66f, primary)
                drawFourPointStar(Offset(cx + r * 0.52f, cy - r * 0.42f), r * 0.34f, secondary)
                drawFourPointStar(Offset(cx + r * 0.42f, cy + r * 0.46f), r * 0.42f, accent)
            }

            "vec_matcha_cup" -> {
                // Steam curls
                for (dx in listOf(-r * 0.25f, r * 0.12f)) {
                    val steam = Path().apply {
                        moveTo(cx + dx, h * 0.32f)
                        quadraticTo(cx + dx - 4.dp.toPx(), h * 0.22f, cx + dx + 2.dp.toPx(), h * 0.14f)
                    }
                    drawPath(steam, accent.copy(alpha = 0.65f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                }
                // Handle
                drawCircle(primary, r * 0.30f, Offset(w * 0.74f, h * 0.60f), style = Stroke(3.2.dp.toPx()))
                // Mug body
                drawRoundRect(primary, Offset(w * 0.22f, h * 0.38f), Size(w * 0.50f, h * 0.46f), CornerRadius(10.dp.toPx()))
                drawOval(secondary, Offset(w * 0.24f, h * 0.34f), Size(w * 0.46f, h * 0.14f))
                drawCircle(Color.White.copy(alpha = 0.85f), r * 0.16f, Offset(w * 0.47f, h * 0.62f))
            }

            "vec_potted_plant" -> {
                // 3 lush leaves
                val leafOffsets = listOf(-28f to Offset(cx - r * 0.32f, h * 0.34f), 0f to Offset(cx, h * 0.26f), 28f to Offset(cx + r * 0.32f, h * 0.34f))
                leafOffsets.forEach { (deg, pos) ->
                    rotate(deg, pos) {
                        drawOval(primary, Offset(pos.x - r * 0.24f, pos.y - r * 0.40f), Size(r * 0.48f, r * 0.82f))
                    }
                }
                // Terracotta pot
                val pot = Path().apply {
                    moveTo(w * 0.26f, h * 0.56f)
                    lineTo(w * 0.74f, h * 0.56f)
                    lineTo(w * 0.66f, h * 0.88f)
                    lineTo(w * 0.34f, h * 0.88f)
                    close()
                }
                drawPath(pot, secondary)
                drawRoundRect(accent, Offset(w * 0.22f, h * 0.50f), Size(w * 0.56f, h * 0.10f), CornerRadius(4.dp.toPx()))
            }

            "vec_open_book" -> {
                drawRoundRect(primary, Offset(w * 0.10f, h * 0.24f), Size(w * 0.80f, h * 0.56f), CornerRadius(8.dp.toPx()))
                drawRoundRect(secondary, Offset(w * 0.14f, h * 0.28f), Size(w * 0.34f, h * 0.48f), CornerRadius(4.dp.toPx()))
                drawRoundRect(secondary, Offset(w * 0.52f, h * 0.28f), Size(w * 0.34f, h * 0.48f), CornerRadius(4.dp.toPx()))
                // Bookmark ribbon
                val bm = Path().apply {
                    moveTo(w * 0.62f, h * 0.24f)
                    lineTo(w * 0.72f, h * 0.24f)
                    lineTo(w * 0.72f, h * 0.54f)
                    lineTo(w * 0.67f, h * 0.46f)
                    lineTo(w * 0.62f, h * 0.54f)
                    close()
                }
                drawPath(bm, accent)
            }

            "vec_candle_glow" -> {
                // Flame glow
                drawCircle(secondary.copy(alpha = 0.38f), r * 0.44f, Offset(cx, h * 0.28f))
                val flame = Path().apply {
                    moveTo(cx, h * 0.12f)
                    quadraticTo(cx + r * 0.26f, h * 0.30f, cx, h * 0.38f)
                    quadraticTo(cx - r * 0.26f, h * 0.30f, cx, h * 0.12f)
                    close()
                }
                drawPath(flame, accent)
                // Jar body
                drawRoundRect(primary, Offset(w * 0.26f, h * 0.42f), Size(w * 0.48f, h * 0.46f), CornerRadius(8.dp.toPx()))
                drawRoundRect(Color.White.copy(alpha = 0.82f), Offset(w * 0.34f, h * 0.56f), Size(w * 0.32f, h * 0.20f), CornerRadius(4.dp.toPx()))
            }

            "vec_headphones" -> {
                drawArc(
                    color = primary,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.18f, h * 0.18f),
                    size = Size(w * 0.64f, h * 0.62f),
                    style = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawRoundRect(secondary, Offset(w * 0.12f, h * 0.46f), Size(w * 0.20f, h * 0.36f), CornerRadius(8.dp.toPx()))
                drawRoundRect(secondary, Offset(w * 0.68f, h * 0.46f), Size(w * 0.20f, h * 0.36f), CornerRadius(8.dp.toPx()))
                drawRoundRect(accent, Offset(w * 0.18f, h * 0.52f), Size(w * 0.08f, h * 0.24f), CornerRadius(4.dp.toPx()))
                drawRoundRect(accent, Offset(w * 0.74f, h * 0.52f), Size(w * 0.08f, h * 0.24f), CornerRadius(4.dp.toPx()))
            }

            "vec_cloud_rainbow" -> {
                val bands = listOf(primary to 0.78f, secondary to 0.58f, accent to 0.38f)
                bands.forEach { (col, frac) ->
                    val sz = size.minDimension * frac
                    drawArc(
                        color = col,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(cx - sz / 2f, h * 0.66f - sz / 2f),
                        size = Size(sz, sz),
                        style = Stroke(4.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                // Puffy clouds
                drawCircle(Color(0xFFF4F7FA), r * 0.28f, Offset(w * 0.24f, h * 0.68f))
                drawCircle(Color(0xFFF4F7FA), r * 0.22f, Offset(w * 0.34f, h * 0.72f))
                drawCircle(Color(0xFFF4F7FA), r * 0.28f, Offset(w * 0.76f, h * 0.68f))
                drawCircle(Color(0xFFF4F7FA), r * 0.22f, Offset(w * 0.66f, h * 0.72f))
            }

            "vec_battery_recharge" -> {
                drawRoundRect(primary, Offset(w * 0.14f, h * 0.28f), Size(w * 0.66f, h * 0.44f), CornerRadius(8.dp.toPx()), style = Stroke(3.dp.toPx()))
                drawRoundRect(primary, Offset(w * 0.80f, h * 0.40f), Size(w * 0.08f, h * 0.20f), CornerRadius(3.dp.toPx()))
                drawRoundRect(secondary, Offset(w * 0.20f, h * 0.34f), Size(w * 0.38f, h * 0.32f), CornerRadius(5.dp.toPx()))
                drawFourPointStar(Offset(w * 0.39f, cy), r * 0.22f, accent)
            }

            "vec_brain_bloom" -> {
                // Sprouting lightbulb / different-thinking emblem
                drawCircle(secondary, r * 0.68f, Offset(cx, h * 0.46f))
                drawRoundRect(accent, Offset(cx - r * 0.26f, h * 0.72f), Size(r * 0.52f, r * 0.32f), CornerRadius(4.dp.toPx()))
                // Little sprout leaves inside
                drawLine(primary, Offset(cx, h * 0.58f), Offset(cx, h * 0.34f), 2.4.dp.toPx(), cap = StrokeCap.Round)
                rotate(-32f, Offset(cx - r * 0.20f, h * 0.38f)) {
                    drawOval(primary, Offset(cx - r * 0.34f, h * 0.30f), Size(r * 0.26f, r * 0.16f))
                }
                rotate(32f, Offset(cx + r * 0.20f, h * 0.38f)) {
                    drawOval(primary, Offset(cx + r * 0.08f, h * 0.30f), Size(r * 0.26f, r * 0.16f))
                }
            }

            "vec_water_drop" -> {
                val drop = Path().apply {
                    moveTo(cx, h * 0.12f)
                    cubicTo(w * 0.86f, h * 0.48f, w * 0.86f, h * 0.88f, cx, h * 0.88f)
                    cubicTo(w * 0.14f, h * 0.88f, w * 0.14f, h * 0.48f, cx, h * 0.12f)
                    close()
                }
                drawPath(drop, Brush.verticalGradient(listOf(secondary, primary)))
                drawCircle(Color.White.copy(alpha = 0.68f), r * 0.16f, Offset(cx - r * 0.24f, h * 0.52f))
                drawArc(
                    color = accent,
                    startAngle = 20f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.24f, h * 0.60f),
                    size = Size(r * 0.48f, r * 0.28f),
                    style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            "vec_sun_gentle" -> {
                for (i in 0 until 8) {
                    val a = (i * 45.0) * PI / 180.0
                    val p1 = Offset(cx + (cos(a) * r * 0.66f).toFloat(), cy + (sin(a) * r * 0.66f).toFloat())
                    val p2 = Offset(cx + (cos(a) * r * 0.98f).toFloat(), cy + (sin(a) * r * 0.98f).toFloat())
                    drawLine(secondary, p1, p2, 3.2.dp.toPx(), cap = StrokeCap.Round)
                }
                drawCircle(primary, r * 0.56f, Offset(cx, cy))
                drawCircle(accent, r * 0.07f, Offset(cx - r * 0.18f, cy - r * 0.06f))
                drawCircle(accent, r * 0.07f, Offset(cx + r * 0.18f, cy - r * 0.06f))
                drawArc(
                    color = accent,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.20f, cy - r * 0.02f),
                    size = Size(r * 0.40f, r * 0.26f),
                    style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            "vec_moon_rest" -> {
                drawCircle(primary, r * 0.72f, Offset(cx - r * 0.08f, cy))
                drawCircle(Color.White, r * 0.60f, Offset(cx + r * 0.26f, cy - r * 0.12f))
                drawFourPointStar(Offset(cx + r * 0.44f, cy - r * 0.34f), r * 0.24f, secondary)
                drawFourPointStar(Offset(cx + r * 0.56f, cy + r * 0.14f), r * 0.18f, accent)
            }

            "vec_heart_shield" -> {
                val shield = Path().apply {
                    moveTo(cx, h * 0.12f)
                    lineTo(w * 0.84f, h * 0.26f)
                    quadraticTo(w * 0.84f, h * 0.68f, cx, h * 0.88f)
                    quadraticTo(w * 0.16f, h * 0.68f, w * 0.16f, h * 0.26f)
                    close()
                }
                drawPath(shield, secondary)
                drawPath(shield, primary, style = Stroke(2.6.dp.toPx(), join = StrokeJoin.Round))
                // Heart center
                drawCircle(accent, r * 0.22f, Offset(cx - r * 0.16f, cy - r * 0.06f))
                drawCircle(accent, r * 0.22f, Offset(cx + r * 0.16f, cy - r * 0.06f))
                val hTri = Path().apply {
                    moveTo(cx - r * 0.36f, cy + r * 0.02f)
                    lineTo(cx + r * 0.36f, cy + r * 0.02f)
                    lineTo(cx, cy + r * 0.42f)
                    close()
                }
                drawPath(hTri, accent)
            }

            "vec_daisy_flower" -> {
                for (i in 0 until 8) {
                    val deg = i * 45f
                    rotate(deg, Offset(cx, cy)) {
                        drawOval(secondary, Offset(cx - r * 0.18f, cy - r * 0.92f), Size(r * 0.36f, r * 0.62f))
                        drawOval(primary.copy(alpha = 0.35f), Offset(cx - r * 0.18f, cy - r * 0.92f), Size(r * 0.36f, r * 0.62f), style = Stroke(1.2.dp.toPx()))
                    }
                }
                drawCircle(accent, r * 0.36f, Offset(cx, cy))
            }

            "vec_lucky_clover" -> {
                val offsets = listOf(
                    Offset(cx, cy - r * 0.38f),
                    Offset(cx + r * 0.38f, cy),
                    Offset(cx, cy + r * 0.38f),
                    Offset(cx - r * 0.38f, cy)
                )
                offsets.forEach { pos ->
                    drawCircle(primary, r * 0.34f, pos)
                }
                drawCircle(secondary, r * 0.16f, Offset(cx, cy))
                drawLine(accent, Offset(cx, cy + r * 0.40f), Offset(cx + r * 0.22f, h * 0.90f), 3.dp.toPx(), cap = StrokeCap.Round)
            }

            "vec_butterfly" -> {
                drawCircle(primary, r * 0.40f, Offset(cx - r * 0.36f, cy - r * 0.18f))
                drawCircle(primary, r * 0.40f, Offset(cx + r * 0.36f, cy - r * 0.18f))
                drawCircle(secondary, r * 0.30f, Offset(cx - r * 0.28f, cy + r * 0.28f))
                drawCircle(secondary, r * 0.30f, Offset(cx + r * 0.28f, cy + r * 0.28f))
                drawRoundRect(accent, Offset(cx - r * 0.10f, cy - r * 0.44f), Size(r * 0.20f, r * 0.92f), CornerRadius(6.dp.toPx()))
            }

            "vec_maple_leaf" -> {
                val leaf = Path().apply {
                    moveTo(cx, h * 0.12f)
                    lineTo(w * 0.62f, h * 0.34f)
                    lineTo(w * 0.86f, h * 0.38f)
                    lineTo(w * 0.68f, h * 0.56f)
                    lineTo(w * 0.74f, h * 0.74f)
                    lineTo(cx, h * 0.66f)
                    lineTo(w * 0.26f, h * 0.74f)
                    lineTo(w * 0.32f, h * 0.56f)
                    lineTo(w * 0.14f, h * 0.38f)
                    lineTo(w * 0.38f, h * 0.34f)
                    close()
                }
                drawPath(leaf, Brush.verticalGradient(listOf(secondary, primary)))
                drawLine(accent, Offset(cx, h * 0.30f), Offset(cx, h * 0.90f), 2.6.dp.toPx(), cap = StrokeCap.Round)
            }

            "vec_snowflake" -> {
                for (i in 0 until 6) {
                    val deg = i * 60f
                    rotate(deg, Offset(cx, cy)) {
                        drawLine(primary, Offset(cx, cy), Offset(cx, cy - r * 0.90f), 2.8.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(secondary, Offset(cx, cy - r * 0.52f), Offset(cx - r * 0.24f, cy - r * 0.72f), 2.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(secondary, Offset(cx, cy - r * 0.52f), Offset(cx + r * 0.24f, cy - r * 0.72f), 2.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
                drawCircle(accent, r * 0.18f, Offset(cx, cy))
            }

            else -> {
                // Shooting Star Comet
                val tail = Path().apply {
                    moveTo(w * 0.12f, h * 0.76f)
                    quadraticTo(w * 0.42f, h * 0.56f, w * 0.62f, h * 0.36f)
                }
                drawPath(tail, secondary, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
                drawPath(tail, accent, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
                drawFourPointStar(Offset(w * 0.68f, h * 0.32f), r * 0.52f, primary)
            }
        }
    }
}

private fun DrawScope.drawFourPointStar(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.32f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawBotanicalSprig(
    start: Offset,
    end: Offset,
    stemColor: Color,
    leafColor: Color
) {
    val ctrl = Offset((start.x + end.x) * 0.5f + 16.dp.toPx(), (start.y + end.y) * 0.5f - 12.dp.toPx())
    val stem = Path().apply {
        moveTo(start.x, start.y)
        quadraticTo(ctrl.x, ctrl.y, end.x, end.y)
    }
    drawPath(stem, stemColor, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))

    for (i in 1..5) {
        val t = i / 6f
        val omt = 1f - t
        val bx = omt * omt * start.x + 2 * omt * t * ctrl.x + t * t * end.x
        val by = omt * omt * start.y + 2 * omt * t * ctrl.y + t * t * end.y
        val leafR = (10f + (5 - i) * 1.6f).dp.toPx()
        drawCircle(leafColor, leafR * 0.55f, Offset(bx - leafR * 0.72f, by - leafR * 0.30f))
        drawCircle(leafColor, leafR * 0.55f, Offset(bx + leafR * 0.72f, by + leafR * 0.25f))
    }
}
