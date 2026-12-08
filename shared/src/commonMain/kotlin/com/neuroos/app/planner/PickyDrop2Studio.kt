package com.neuroos.app.planner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.neuroos.app.currentTimeMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.neuroos.shared.resources.Res
import com.neuroos.shared.resources.picky_char_caret
import com.neuroos.shared.resources.picky_char_ivo_vale
import com.neuroos.shared.resources.picky_char_kit_doyle
import com.neuroos.shared.resources.picky_char_leela_das
import com.neuroos.shared.resources.picky_char_luz_ramos
import com.neuroos.shared.resources.picky_char_micah_bell
import com.neuroos.shared.resources.picky_char_mina_park
import com.neuroos.shared.resources.picky_char_nico_reyes
import com.neuroos.shared.resources.picky_char_ren_park
import com.neuroos.shared.resources.picky_cover_411_world
import com.neuroos.shared.resources.picky_cover_after_school_kaiju
import com.neuroos.shared.resources.picky_cover_botanical_expedition
import com.neuroos.shared.resources.picky_cover_last_token
import com.neuroos.shared.resources.picky_cover_lost_signal
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * In-planner clipboard item copied from the Collections / Sticker Book tab
 * so users can paste PNG stickers, Charity's 411 characters, or Washi Tape onto any page.
 */
data class PickyCopiedDecor(
    val kind: String, // "emoji", "bundled", "vector", "file", "washi"
    val value: String,
    val label: String
)

enum class PickyDrawTool(val emoji: String, val label: String) {
    Pen("✏️", "Pen"),
    Highlighter("🖍️", "Highlight")
}

internal fun pickyBundledDrawable(key: String?): DrawableResource? = when (key) {
    "picky_char_caret" -> Res.drawable.picky_char_caret
    "picky_char_ivo_vale" -> Res.drawable.picky_char_ivo_vale
    "picky_char_kit_doyle" -> Res.drawable.picky_char_kit_doyle
    "picky_char_leela_das" -> Res.drawable.picky_char_leela_das
    "picky_char_luz_ramos" -> Res.drawable.picky_char_luz_ramos
    "picky_char_micah_bell" -> Res.drawable.picky_char_micah_bell
    "picky_char_mina_park" -> Res.drawable.picky_char_mina_park
    "picky_char_nico_reyes" -> Res.drawable.picky_char_nico_reyes
    "picky_char_ren_park" -> Res.drawable.picky_char_ren_park
    "picky_cover_411_world" -> Res.drawable.picky_cover_411_world
    "picky_cover_after_school_kaiju" -> Res.drawable.picky_cover_after_school_kaiju
    "picky_cover_lost_signal" -> Res.drawable.picky_cover_lost_signal
    "picky_cover_last_token" -> Res.drawable.picky_cover_last_token
    "picky_cover_botanical_expedition" -> Res.drawable.picky_cover_botanical_expedition
    else -> null
}

internal fun pickyHexLabel(hex: Long): String {
    val rgb = (hex and 0xFFFFFFL).toString(16).uppercase().padStart(6, '0')
    return "#$rgb"
}

/**
 * Renders the chosen paper background pattern: Dot Grid, Ruled Lined Paper, Graph Grid, or Blank.
 */
@Composable
internal fun PickyPagePaperPattern(
    paperStyle: String,
    lineColor: Color,
    marginColor: Color = Color(0xFFE07A7A).copy(alpha = 0.22f)
) {
    if (paperStyle == "blank") return
    Canvas(modifier = Modifier.fillMaxSize()) {
        when (paperStyle) {
            "lined" -> {
                val spacing = 26.dp.toPx()
                var y = spacing
                while (y < size.height) {
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    y += spacing
                }
                // Classic subtle notebook vertical margin line
                val marginX = 32.dp.toPx()
                if (size.width > marginX * 4f) {
                    drawLine(marginColor, Offset(marginX, 0f), Offset(marginX, size.height), strokeWidth = 1.2.dp.toPx())
                }
            }
            "grid" -> {
                val step = 22.dp.toPx()
                var x = step
                while (x < size.width) {
                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.9.dp.toPx())
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.9.dp.toPx())
                    y += step
                }
            }
            else -> {
                val step = 22.dp.toPx()
                if (step > 4f) {
                    var x = step * 0.6f
                    while (x < size.width) {
                        var y = step * 0.6f
                        while (y < size.height) {
                            drawCircle(color = lineColor, radius = 1.15.dp.toPx(), center = Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }
            }
        }
    }
}

/**
 * Translucent patterned Washi Tape graphic rendered natively in Compose Canvas.
 */
@Composable
internal fun PickyWashiTapeGraphic(
    washi: PickyWashiDef,
    modifier: Modifier = Modifier,
    harmonizeAccent: Color? = null
) {
    val basePrimary = Color(washi.primaryHex)
    val baseSecondary = Color(washi.secondaryHex)
    val primary = (if (harmonizeAccent != null) lerp(basePrimary, harmonizeAccent, 0.55f) else basePrimary).copy(alpha = 0.84f)
    val secondary = (if (harmonizeAccent != null) lerp(baseSecondary, lerp(harmonizeAccent, Color.White, 0.72f), 0.55f) else baseSecondary).copy(alpha = 0.88f)
    Canvas(modifier = modifier.clip(RoundedCornerShape(4.dp))) {
        drawRect(color = secondary)
        when (washi.pattern) {
            "stripes" -> {
                val step = 12.dp.toPx()
                var x = -size.height
                while (x < size.width + size.height) {
                    drawLine(
                        color = primary,
                        start = Offset(x, size.height),
                        end = Offset(x + size.height, 0f),
                        strokeWidth = 5.dp.toPx()
                    )
                    x += step
                }
            }
            "dots" -> {
                val step = 13.dp.toPx()
                var y = step * 0.5f
                var row = 0
                while (y < size.height) {
                    var x = if (row % 2 == 0) step * 0.5f else step
                    while (x < size.width) {
                        drawCircle(color = primary, radius = 2.8.dp.toPx(), center = Offset(x, y))
                        x += step
                    }
                    y += step * 0.85f
                    row++
                }
            }
            "grid" -> {
                val step = 10.dp.toPx()
                var x = step * 0.5f
                while (x < size.width) {
                    drawLine(primary, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.6.dp.toPx())
                    x += step
                }
                var y = step * 0.5f
                while (y < size.height) {
                    drawLine(primary, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.6.dp.toPx())
                    y += step
                }
            }
            "waves" -> {
                val step = 16.dp.toPx()
                val path = Path()
                var y = size.height * 0.35f
                repeat(2) {
                    path.reset()
                    path.moveTo(0f, y)
                    var x = 0f
                    while (x < size.width + step) {
                        path.quadraticTo(x + step * 0.25f, y - 5.dp.toPx(), x + step * 0.5f, y)
                        path.quadraticTo(x + step * 0.75f, y + 5.dp.toPx(), x + step, y)
                        x += step
                    }
                    drawPath(path, color = primary, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
                    y += size.height * 0.32f
                }
            }
            else -> {
                // Stars / Sparkle dots
                val step = 18.dp.toPx()
                var x = step * 0.5f
                var idx = 0
                while (x < size.width) {
                    val cy = if (idx % 2 == 0) size.height * 0.35f else size.height * 0.65f
                    val r = 4.dp.toPx()
                    drawLine(primary, Offset(x - r, cy), Offset(x + r, cy), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(primary, Offset(x, cy - r), Offset(x, cy + r), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    x += step
                    idx++
                }
            }
        }
        // Subtle torn-paper tape edge highlights
        drawLine(Color.White.copy(alpha = 0.55f), Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
        drawLine(Color.Black.copy(alpha = 0.12f), Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
    }
}

/**
 * Compact creative studio bar above the open notebook spread:
 * Paper Style switcher, Pen/Highlighter drawing controls, and 1-tap Paste from Sticker Clipboard.
 */
@Composable
internal fun PickyStudioToolbar(
    state: PickyPlannerState,
    activePageKey: String,
    drawTool: PickyDrawTool?,
    activeInkHex: Long,
    copiedDecor: PickyCopiedDecor?,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onSelectDrawTool: (PickyDrawTool?) -> Unit,
    onSelectInkHex: (Long) -> Unit,
    onPasteCopiedDecor: () -> Unit,
    onOpenCollections: () -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    val pageStrokeCount = remember(state.inkStrokes, activePageKey) {
        state.inkStrokes.count { it.pageKey == activePageKey }
    }
    val pageStickerCount = remember(state.pageStickers, activePageKey) {
        state.pageStickers.count { it.pageKey == activePageKey }
    }

    Surface(
        color = cardBg.copy(alpha = 0.90f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Paper Style switcher
            Text("Paper:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = inkMuted)
            PickyDefaults.paperStyles.forEach { (id, label) ->
                val selected = state.paperStyle == id
                Surface(
                    color = if (selected) accentMain else accentMain.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable {
                        onUpdateState(state.copy(paperStyle = id))
                    }
                ) {
                    Text(
                        label,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Color.White else inkPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Box(Modifier.width(1.dp).height(18.dp).background(accentMain.copy(alpha = 0.25f)))

            // Pen / Highlighter toggles
            PickyDrawTool.entries.forEach { tool ->
                val active = drawTool == tool
                Surface(
                    color = if (active) accentMain else accentMain.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(8.dp),
                    border = if (active) BorderStroke(1.5.dp, Color.White.copy(alpha = 0.7f)) else null,
                    modifier = Modifier.clickable {
                        val next = if (active) null else tool
                        onSelectDrawTool(next)
                        if (next != null) speak("${next.label} drawing mode on")
                    }
                ) {
                    Text(
                        "${tool.emoji} ${tool.label}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) Color.White else inkPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (drawTool != null) {
                PickyDefaults.inkColors.forEach { (hex, _) ->
                    val chosen = activeInkHex == hex
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(if (chosen) 2.5.dp else 1.dp, if (chosen) inkPrimary else Color.White, CircleShape)
                            .clickable { onSelectInkHex(hex) }
                    )
                }
            }

            if (pageStrokeCount > 0) {
                Surface(
                    color = accentMain.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable {
                        val lastIdx = state.inkStrokes.indexOfLast { it.pageKey == activePageKey }
                        if (lastIdx >= 0) {
                            val next = state.inkStrokes.toMutableList().apply { removeAt(lastIdx) }
                            onUpdateState(state.copy(inkStrokes = next))
                        }
                    }
                ) {
                    Text("↩ Undo", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = inkPrimary, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
                }
                Surface(
                    color = Color(0xFFC62828).copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable {
                        onUpdateState(state.copy(inkStrokes = state.inkStrokes.filterNot { it.pageKey == activePageKey }))
                    }
                ) {
                    Text("🧹 Clear Ink", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC62828), modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
                }
            }

            Box(Modifier.width(1.dp).height(18.dp).background(accentMain.copy(alpha = 0.25f)))

            // Sticker Clipboard Paste Button
            if (copiedDecor != null) {
                Surface(
                    color = accentMain,
                    shape = RoundedCornerShape(8.dp),
                    shadowElevation = 3.dp,
                    modifier = Modifier.clickable(onClick = onPasteCopiedDecor)
                ) {
                    Text(
                        "📌 Paste \"${copiedDecor.label}\"",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                color = accentMain.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.clickable(onClick = onOpenCollections)
            ) {
                Text(
                    "🎨 Stickers${if (pageStickerCount > 0) " ($pageStickerCount)" else ""}",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentMain,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Interactive transparent overlay over an open planner page supporting:
 * 1) Freehand Pen & Highlighter drawing strokes (normalized coordinates)
 * 2) Draggable, resizable, rotatable on-page Stickers, Charity's 411 PNGs, Imported ZIP PNGs, and Washi Tape!
 */
@Composable
internal fun PickyDecorAndInkOverlay(
    state: PickyPlannerState,
    pageKey: String,
    drawTool: PickyDrawTool?,
    activeInkHex: Long,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    onUpdateState: (PickyPlannerState) -> Unit,
    modifier: Modifier = Modifier
) {
    var boxSize by remember { mutableStateOf(IntSize(1, 1)) }
    var selectedStickerId by remember(pageKey) { mutableStateOf<String?>(null) }
    val livePoints = remember { mutableStateListOf<Pair<Float, Float>>() }
    val currentState by rememberUpdatedState(state)
    val currentInkHex by rememberUpdatedState(activeInkHex)
    val currentDrawTool by rememberUpdatedState(drawTool)

    val pageStrokes = remember(state.inkStrokes, pageKey) {
        state.inkStrokes.filter { it.pageKey == pageKey }
    }
    val pageStickers = remember(state.pageStickers, pageKey) {
        state.pageStickers.filter { it.pageKey == pageKey }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it }
    ) {
        // 1. Saved + Live Ink Layer
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (drawTool != null) {
                        Modifier.pointerInput(pageKey, drawTool) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    selectedStickerId = null
                                    livePoints.clear()
                                    val w = boxSize.width.coerceAtLeast(1).toFloat()
                                    val h = boxSize.height.coerceAtLeast(1).toFloat()
                                    livePoints.add((offset.x / w).coerceIn(0f, 1f) to (offset.y / h).coerceIn(0f, 1f))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val w = boxSize.width.coerceAtLeast(1).toFloat()
                                    val h = boxSize.height.coerceAtLeast(1).toFloat()
                                    val nx = (change.position.x / w).coerceIn(0f, 1f)
                                    val ny = (change.position.y / h).coerceIn(0f, 1f)
                                    val last = livePoints.lastOrNull()
                                    if (last == null || (nx - last.first) * (nx - last.first) + (ny - last.second) * (ny - last.second) > 0.00004f) {
                                        livePoints.add(nx to ny)
                                    }
                                },
                                onDragEnd = {
                                    if (livePoints.size >= 2) {
                                        val tool = currentDrawTool
                                        val stroke = PickyInkStroke(
                                            id = "ink_${currentTimeMillis()}",
                                            pageKey = pageKey,
                                            colorHex = currentInkHex,
                                            strokeWidth = if (tool == PickyDrawTool.Highlighter) 16f else 3.8f,
                                            isHighlighter = tool == PickyDrawTool.Highlighter,
                                            points = livePoints.toList()
                                        )
                                        onUpdateState(currentState.copy(inkStrokes = currentState.inkStrokes + stroke))
                                    }
                                    livePoints.clear()
                                },
                                onDragCancel = { livePoints.clear() }
                            )
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            fun drawNormalizedStroke(pts: List<Pair<Float, Float>>, colorHex: Long, widthDp: Float, highlighter: Boolean) {
                if (pts.size < 2) return
                val path = Path()
                path.moveTo(pts.first().first * size.width, pts.first().second * size.height)
                for (i in 1 until pts.size) {
                    path.lineTo(pts[i].first * size.width, pts[i].second * size.height)
                }
                drawPath(
                    path = path,
                    color = Color(colorHex).copy(alpha = if (highlighter) 0.34f else 0.90f),
                    style = Stroke(
                        width = widthDp.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            pageStrokes.forEach { s ->
                drawNormalizedStroke(s.points, s.colorHex, s.strokeWidth, s.isHighlighter)
            }
            if (livePoints.size >= 2) {
                drawNormalizedStroke(
                    livePoints,
                    currentInkHex,
                    if (currentDrawTool == PickyDrawTool.Highlighter) 16f else 3.8f,
                    currentDrawTool == PickyDrawTool.Highlighter
                )
            }
        }

        // 2. Interactive Placed Stickers & Washi Tape Layer
        pageStickers.forEach { st ->
            key(st.id) {
                var dragOffsetX by remember(st.id, st.xFrac) { mutableStateOf(0f) }
                var dragOffsetY by remember(st.id, st.yFrac) { mutableStateOf(0f) }
                val isSelected = selectedStickerId == st.id
                val baseX = (st.xFrac * boxSize.width).roundToInt()
                val baseY = (st.yFrac * boxSize.height).roundToInt()

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (baseX + dragOffsetX.roundToInt()).coerceIn(0, (boxSize.width - 40).coerceAtLeast(0)),
                                y = (baseY + dragOffsetY.roundToInt()).coerceIn(0, (boxSize.height - 40).coerceAtLeast(0))
                            )
                        }
                        .then(
                            if (drawTool == null) {
                                Modifier
                                    .clickable {
                                        selectedStickerId = if (isSelected) null else st.id
                                    }
                                    .pointerInput(st.id, boxSize) {
                                        detectDragGestures(
                                            onDragStart = { selectedStickerId = st.id },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetX += dragAmount.x
                                                dragOffsetY += dragAmount.y
                                            },
                                            onDragEnd = {
                                                val w = boxSize.width.coerceAtLeast(1).toFloat()
                                                val h = boxSize.height.coerceAtLeast(1).toFloat()
                                                val nextX = ((baseX + dragOffsetX) / w).coerceIn(0.02f, 0.90f)
                                                val nextY = ((baseY + dragOffsetY) / h).coerceIn(0.02f, 0.90f)
                                                dragOffsetX = 0f
                                                dragOffsetY = 0f
                                                onUpdateState(
                                                    currentState.copy(
                                                        pageStickers = currentState.pageStickers.map {
                                                            if (it.id == st.id) it.copy(xFrac = nextX, yFrac = nextY) else it
                                                        }
                                                    )
                                                )
                                            },
                                            onDragCancel = {
                                                dragOffsetX = 0f
                                                dragOffsetY = 0f
                                            }
                                        )
                                    }
                            } else {
                                Modifier
                            }
                        )
                ) {
                    val rot = st.rotationDeg
                    val sc = st.scale.coerceIn(0.55f, 2.2f)
                    Box(
                        modifier = Modifier
                            .rotate(rot)
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .border(1.5.dp, accentMain, RoundedCornerShape(10.dp))
                                        .padding(3.dp)
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        val stickerHarmony = if (state.harmonyStickers) accentMain else null
                        when (st.kind) {
                            "washi" -> {
                                val washi = PickyDefaults.findWashi(st.value)
                                PickyWashiTapeGraphic(
                                    washi = washi,
                                    harmonizeAccent = stickerHarmony,
                                    modifier = Modifier
                                        .width((136f * sc).dp)
                                        .height((26f * sc).dp)
                                )
                            }
                            "vector" -> {
                                val vec = PickyDefaults.findVectorSticker(st.value)
                                PickyOriginalVectorSticker(
                                    sticker = vec,
                                    harmonizeAccent = stickerHarmony,
                                    modifier = Modifier.size((74f * sc).dp)
                                )
                            }
                            "bundled" -> {
                                val res = pickyBundledDrawable(st.value)
                                if (res != null) {
                                    val ch = PickyDefaults.charity411Stickers.find { it.drawableKey == st.value }
                                    val frameBg = ch?.let {
                                        Brush.verticalGradient(listOf(Color(it.startHex).copy(alpha = 0.35f), Color.White))
                                    } ?: Brush.verticalGradient(listOf(Color.White, Color.White))
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        shadowElevation = 4.dp,
                                        border = BorderStroke(2.5.dp, Color.White),
                                        color = Color.White
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width((84f * sc).dp)
                                                .height((106f * sc).dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(frameBg)
                                                .padding(3.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Image(
                                                painter = painterResource(res),
                                                contentDescription = st.label,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                            }
                            "file" -> {
                                val bmp = remember(st.value) { pickyLoadLocalImageBitmap(st.value) }
                                if (bmp != null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        shadowElevation = 3.dp,
                                        border = BorderStroke(2.dp, Color.White.copy(alpha = 0.9f)),
                                        color = Color.Transparent
                                    ) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = st.label,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size((84f * sc).dp)
                                        )
                                    }
                                }
                            }
                            else -> {
                                Surface(
                                    color = Color.White.copy(alpha = 0.85f),
                                    shape = CircleShape,
                                    shadowElevation = 3.dp,
                                    border = BorderStroke(1.5.dp, accentMain.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = st.value,
                                        fontSize = (28f * sc).sp,
                                        modifier = Modifier.padding(6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Floating Inspector Pill for Currently Selected On-Page Sticker
        val activeSelected = pageStickers.find { it.id == selectedStickerId }
        if (activeSelected != null && drawTool == null) {
            Surface(
                color = cardBg,
                shape = RoundedCornerShape(50),
                shadowElevation = 8.dp,
                border = BorderStroke(1.5.dp, accentMain),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        activeSelected.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentMain,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 110.dp)
                    )
                    Text("−", fontSize = 14.sp, fontWeight = FontWeight.Black, color = inkPrimary, modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            onUpdateState(state.copy(pageStickers = state.pageStickers.map {
                                if (it.id == activeSelected.id) it.copy(scale = (it.scale - 0.15f).coerceAtLeast(0.55f)) else it
                            }))
                        }.padding(horizontal = 6.dp, vertical = 2.dp))
                    Text("+", fontSize = 14.sp, fontWeight = FontWeight.Black, color = inkPrimary, modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            onUpdateState(state.copy(pageStickers = state.pageStickers.map {
                                if (it.id == activeSelected.id) it.copy(scale = (it.scale + 0.15f).coerceAtMost(2.2f)) else it
                            }))
                        }.padding(horizontal = 6.dp, vertical = 2.dp))
                    Text("↺", fontSize = 13.sp, color = inkPrimary, modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            onUpdateState(state.copy(pageStickers = state.pageStickers.map {
                                if (it.id == activeSelected.id) it.copy(rotationDeg = (it.rotationDeg - 15f).coerceIn(-180f, 180f)) else it
                            }))
                        }.padding(horizontal = 5.dp, vertical = 2.dp))
                    Text("↻", fontSize = 13.sp, color = inkPrimary, modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            onUpdateState(state.copy(pageStickers = state.pageStickers.map {
                                if (it.id == activeSelected.id) it.copy(rotationDeg = (it.rotationDeg + 15f).coerceIn(-180f, 180f)) else it
                            }))
                        }.padding(horizontal = 5.dp, vertical = 2.dp))
                    Text("📋", fontSize = 12.sp, modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            val dupe = activeSelected.copy(
                                id = "ps_${currentTimeMillis()}",
                                xFrac = (activeSelected.xFrac + 0.06f).coerceAtMost(0.86f),
                                yFrac = (activeSelected.yFrac + 0.06f).coerceAtMost(0.84f)
                            )
                            onUpdateState(state.copy(pageStickers = state.pageStickers + dupe))
                            selectedStickerId = dupe.id
                        }.padding(horizontal = 5.dp, vertical = 2.dp))
                    Text("✕", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC62828), modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            onUpdateState(state.copy(pageStickers = state.pageStickers.filterNot { it.id == activeSelected.id }))
                            selectedStickerId = null
                        }.padding(horizontal = 6.dp, vertical = 2.dp))
                    Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentMain, modifier = Modifier
                        .clip(CircleShape)
                        .clickable { selectedStickerId = null }
                        .padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
        }
    }
}

/**
 * Tactile animated Mood Check-In row with spring bounce, calm-mode-safe glow,
 * and instant tailored Neurodivergent Micro-Suggestion card!
 */
@Composable
internal fun PickyAnimatedMoodStrip(
    activeMood: String?,
    calmMode: Boolean,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onSelectMood: (emoji: String, label: String) -> Unit,
    onNavigateSectionName: ((String) -> Unit)? = null
) {
    val suggestion = PickyDefaults.moodSuggestionFor(activeMood)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PickyDefaults.moodOptions.forEach { (emoji, label) ->
                val chosen = activeMood == emoji
                val targetScale = when {
                    chosen && calmMode -> 1.12f
                    chosen -> 1.24f
                    else -> 1.0f
                }
                val animScale by animateFloatAsState(
                    targetValue = targetScale,
                    animationSpec = spring(
                        dampingRatio = if (calmMode) Spring.DampingRatioNoBouncy else Spring.DampingRatioMediumBouncy,
                        stiffness = if (calmMode) Spring.StiffnessLow else Spring.StiffnessMedium
                    ),
                    label = "moodScale"
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .scale(animScale)
                        .clip(CircleShape)
                        .background(
                            if (chosen) accentMain.copy(alpha = if (calmMode) 0.18f else 0.28f)
                            else Color.Transparent
                        )
                        .border(
                            width = if (chosen) 2.2.dp else 1.dp,
                            color = if (chosen) accentMain else accentMain.copy(alpha = 0.20f),
                            shape = CircleShape
                        )
                        .clickable { onSelectMood(emoji, label) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(emoji, fontSize = 19.sp)
                }
            }
        }

        AnimatedVisibility(visible = suggestion != null) {
            if (suggestion != null) {
                Surface(
                    color = accentMain.copy(alpha = 0.11f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accentMain.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(suggestion.emoji, fontSize = 20.sp)
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Gentle Idea for ${suggestion.label}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentMain
                            )
                            Text(
                                suggestion.message,
                                fontSize = 11.5.sp,
                                color = inkPrimary
                            )
                        }
                        if (onNavigateSectionName != null) {
                            Surface(
                                color = accentMain,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable { onNavigateSectionName(suggestion.targetSection) }
                            ) {
                                Text(
                                    suggestion.actionLabel,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Custom Cover Art Uploader + Automatic Offline Color Palette Extractor + Free/Pro Cover Gallery.
 * Used both on the Closed Cover's Personalize panel and inside Style & Covers.
 */
@Composable
internal fun PickyCoverArtUploaderSection(
    state: PickyPlannerState,
    access: PickyPlannerAccess,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    compactOnCover: Boolean,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var showStudioModal by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    if (showStudioModal) {
        PickyCoverArtStudioDialog(
            state = state,
            access = access,
            accentMain = accentMain,
            cardBg = cardBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onDismiss = { showStudioModal = false },
            onUpdateState = onUpdateState,
            speak = speak
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Effortless Cover Studio + 1-Click Paste from Clipboard
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { showStudioModal = true },
                colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                modifier = Modifier.weight(1f)
            ) {
                Text("🖼️ Cover Art Studio", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            if (pickyPlatformSupportsFileImport()) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val pasted = withContext(Dispatchers.Default) { pickyPasteCoverImageFromClipboard() }
                            if (pasted != null) {
                                val (savedPath, palette) = pasted
                                onUpdateState(
                                    state.copy(
                                        customCoverImagePath = savedPath,
                                        customAccentHex = palette.accentHex,
                                        customPaletteHexes = palette.swatchesHex
                                    )
                                )
                                statusMsg = "✓ Pasted cover image & extracted color palette!"
                                speak("Cover image pasted and color palette applied")
                            } else {
                                statusMsg = "Copy any image first (right-click Copy Image), then tap Paste!"
                            }
                        }
                    }
                ) {
                    Text("📋 Paste", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = inkPrimary)
                }
            }
            if (state.customCoverImagePath != null) {
                OutlinedButton(
                    onClick = {
                        onUpdateState(
                            state.copy(
                                customCoverImagePath = null,
                                customAccentHex = null,
                                customPaletteHexes = emptyList()
                            )
                        )
                        statusMsg = "Cleared custom cover art"
                    }
                ) {
                    Text("✕ Clear", fontSize = 11.sp, color = inkPrimary)
                }
            }
        }

        // Extracted Color Palette Swatches (tap any swatch to set it as active planner accent!)
        if (state.customPaletteHexes.isNotEmpty()) {
            Surface(
                color = accentMain.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("🎨 Extracted Cover Palette (tap any swatch to apply)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = inkPrimary)
                        if (state.customAccentHex != null) {
                            Text(
                                "Reset Accent",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentMain,
                                modifier = Modifier.clickable { onUpdateState(state.copy(customAccentHex = null)) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.customPaletteHexes.forEach { hex ->
                            val selected = state.customAccentHex == hex
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable {
                                    onUpdateState(state.copy(customAccentHex = hex))
                                    statusMsg = "Applied extracted swatch ${pickyHexLabel(hex)}"
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(if (selected) 2.5.dp else 1.dp, if (selected) inkPrimary else Color.White, CircleShape)
                                )
                                Text(pickyHexLabel(hex), fontSize = 9.sp, color = inkMuted)
                            }
                        }
                    }
                }
            }
        }

        if (statusMsg != null) {
            Text(statusMsg!!, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentMain)
        }

        // Free & Pro Built-in Cover Gallery (including Charity's 411 World Featured Art!)
        if (!compactOnCover) {
            Text("Free & Pro Cover Gallery", fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 14.sp)
            PickyDefaults.moodCovers.forEach { cover ->
                val selected = state.activeCoverId == cover.id && state.customCoverImagePath == null
                val canUse = !cover.isPro || access.isActive()

                Surface(
                    color = cardBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) accentMain else accentMain.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (canUse) {
                            onUpdateState(
                                state.copy(
                                    activeCoverId = cover.id,
                                    customCoverImagePath = null,
                                    customAccentHex = cover.paletteHexes.firstOrNull(),
                                    customPaletteHexes = cover.paletteHexes
                                )
                            )
                            speak("${cover.name}. ${cover.quote}")
                        } else {
                            statusMsg = "🔒 ${cover.name} is a Pro cover — start trial or enter a pass to unlock!"
                        }
                    }
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (cover.isCharacterPortrait) 114.dp else 94.dp)
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            PickyCoverBannerGraphic(
                                cover = cover,
                                modifier = Modifier.fillMaxSize(),
                                showCharacterOffsetRight = true
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.54f), Color.Black.copy(alpha = 0.10f))))
                            )
                            Row(
                                modifier = Modifier.fillMaxSize().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(cover.icon, fontSize = 24.sp)
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(cover.name, fontWeight = FontWeight.Black, color = Color.White, fontSize = 14.sp)
                                        Surface(
                                            color = if (cover.isPro) Color(0xFFFFD54F) else Color(0xFF81C784),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                if (cover.isPro) "✦ PRO" else "FREE",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color(0xFF1B1F23),
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(cover.quote, color = Color.White.copy(alpha = 0.94f), fontSize = 11.sp, fontStyle = FontStyle.Italic, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Art: ${cover.credit}", color = Color.White.copy(alpha = 0.78f), fontSize = 9.5.sp)
                                }
                                if (selected) {
                                    Text("✓", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                                }
                            }
                        }

                        // Palette preview dots + 1-tap apply cover's palette
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Palette:", fontSize = 10.sp, color = inkMuted)
                                cover.paletteHexes.forEach { hex ->
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Color(hex))
                                            .border(1.dp, Color.Gray.copy(alpha = 0.3f), CircleShape)
                                    )
                                }
                            }
                            if (canUse) {
                                Text(
                                    "🎨 Apply Palette",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentMain,
                                    modifier = Modifier.clickable {
                                        val primaryHex = cover.paletteHexes.firstOrNull() ?: cover.endHex
                                        onUpdateState(
                                            state.copy(
                                                activeCoverId = cover.id,
                                                customCoverImagePath = null,
                                                customAccentHex = primaryHex,
                                                customPaletteHexes = cover.paletteHexes
                                            )
                                        )
                                        statusMsg = "Applied ${cover.name} palette!"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full Digital Sticker Book & Collections Tab (Drop 2):
 * - Charity's 411 World PNG Character Stickers (Copy to Paste on any page or Place Now!)
 * - Washi Tape Strips
 * - Imported .zip / PNG Sticker & Theme Packs (with auto artist credits!)
 * - Classic Emoji Stickers
 * - Per-Month Custom Themes (Jan–Dec)
 */
@Composable
internal fun PickyCollectionsAndStickersTab(
    state: PickyPlannerState,
    activePageKey: String,
    copiedDecor: PickyCopiedDecor?,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onCopyDecor: (PickyCopiedDecor) -> Unit,
    onPlaceOnPage: (PickyCopiedDecor) -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    var activeBookTab by remember { mutableStateOf("411") }
    var vectorCat by remember { mutableStateOf("Essentials") }
    var emojiCat by remember { mutableStateOf(PickyDefaults.stickerCatalog.keys.first()) }
    var importedPacks by remember { mutableStateOf(pickyListImportedPacks()) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }

    // Clipboard Banner
    Surface(
        color = if (copiedDecor != null) accentMain.copy(alpha = 0.14f) else cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (copiedDecor != null) "📋 Copied Sticker Ready: ${copiedDecor.label}" else "✨ Sticker Book & Collections",
                fontWeight = FontWeight.Bold,
                color = if (copiedDecor != null) accentMain else inkPrimary,
                fontSize = 14.sp
            )
            Text(
                if (copiedDecor != null) {
                    "Flip to Monthly, Weekly, Daily, or Notes and tap the glowing \"📌 Paste\" button on the top bar — then drag, resize, or rotate right on the page!"
                } else {
                    "Copy any Charity's 411 character PNG, Original Vector Sticker, Washi Tape, or imported .zip graphic and paste it onto any planner page!"
                },
                fontSize = 11.5.sp,
                color = inkMuted
            )
            if (feedbackMsg != null) {
                Text(feedbackMsg!!, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentMain)
            }
        }
    }

    // Collection Sheet Tabs
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(
            "411" to "✨ Charity's 411 Cast",
            "vector" to "🌟 Original Stickers",
            "washi" to "🎞️ Washi Tape",
            "packs" to "📦 Imported .zip Packs",
            "emoji" to "🎨 Emoji Stickers",
            "months" to "🗓️ Monthly Themes"
        ).forEach { (id, label) ->
            FilterChip(
                selected = activeBookTab == id,
                onClick = { activeBookTab = id },
                label = { Text(label, fontSize = 11.sp) }
            )
        }
    }

    when (activeBookTab) {
        "vector" -> {
            Text(
                "24 Original Die-Cut Vector Stickers • Built-In for All Public Releases (100% Original IP)",
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                color = inkMuted
            )
            val categories = remember { PickyDefaults.vectorStickers.map { it.category }.distinct() }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = vectorCat == cat,
                        onClick = { vectorCat = cat },
                        label = { Text(cat, fontSize = 11.sp) }
                    )
                }
            }
            val list = PickyDefaults.vectorStickers.filter { it.category == vectorCat }
            list.chunked(3).forEach { rowItems ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowItems.forEach { vec ->
                        val decor = PickyCopiedDecor("vector", vec.id, vec.name)
                        val isCopied = copiedDecor == decor
                        Surface(
                            color = cardBg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(if (isCopied) 2.dp else 1.dp, if (isCopied) accentMain else accentMain.copy(alpha = 0.25f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PickyOriginalVectorSticker(
                                    sticker = vec,
                                    harmonizeAccent = if (state.harmonyStickers) accentMain else null,
                                    modifier = Modifier.size(64.dp)
                                )
                                Text(
                                    vec.name,
                                    fontWeight = FontWeight.Bold,
                                    color = inkPrimary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = {
                                            onCopyDecor(decor)
                                            feedbackMsg = "📋 Copied ${vec.name}! Open any page & tap Paste."
                                            speak("Copied ${vec.name} sticker")
                                        },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                        modifier = Modifier.weight(1f).height(28.dp)
                                    ) { Text("📋 Copy", fontSize = 9.5.sp) }
                                    Button(
                                        onClick = {
                                            onPlaceOnPage(decor)
                                            feedbackMsg = "📌 Pinned ${vec.name} onto this page!"
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                        modifier = Modifier.weight(1f).height(28.dp)
                                    ) { Text("📌 Pin", fontSize = 9.5.sp) }
                                }
                            }
                        }
                    }
                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        "411" -> {
            Text(
                "One Character Per Card • Full-Height Portraits with Extracted Cohesive Palettes (100% Original IP)",
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                color = inkMuted
            )
            PickyDefaults.charity411Stickers.chunked(2).forEach { rowItems ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEach { ch ->
                        val res = pickyBundledDrawable(ch.drawableKey)
                        val decor = PickyCopiedDecor("bundled", ch.drawableKey, ch.name)
                        val isCopied = copiedDecor == decor
                        val charBrush = Brush.verticalGradient(
                            listOf(Color(ch.startHex).copy(alpha = 0.34f), Color(ch.endHex).copy(alpha = 0.22f))
                        )
                        Surface(
                            color = cardBg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(if (isCopied) 2.dp else 1.dp, if (isCopied) accentMain else Color(ch.accentHex).copy(alpha = 0.38f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (res != null) {
                                    // Full-height portrait framing (ContentScale.Fit) so heads are NEVER cut off!
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(166.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(charBrush)
                                            .border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                                            .padding(6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(res),
                                            contentDescription = ch.name,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Text(ch.name, fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 13.sp)
                                Text(ch.world, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(ch.accentHex))
                                Text(ch.tagline, fontSize = 10.sp, color = inkMuted, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)

                                // Extracted character color swatches (tap any swatch to apply!)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ch.paletteHexes.forEach { hex ->
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(Color(hex))
                                                .border(1.dp, Color.White, CircleShape)
                                                .clickable {
                                                    onUpdateState(
                                                        state.copy(
                                                            customAccentHex = hex,
                                                            customPaletteHexes = ch.paletteHexes
                                                        )
                                                    )
                                                    feedbackMsg = "🎨 Applied ${ch.name}'s swatch ${pickyHexLabel(hex)}!"
                                                }
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = {
                                            onCopyDecor(decor)
                                            feedbackMsg = "📋 Copied ${ch.name}! Open any page & tap Paste."
                                            speak("Copied ${ch.name} sticker")
                                        },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                        modifier = Modifier.weight(1f).height(30.dp)
                                    ) { Text("📋 Copy", fontSize = 10.sp) }
                                    Button(
                                        onClick = {
                                            onPlaceOnPage(decor)
                                            feedbackMsg = "📌 Pinned ${ch.name} onto this page!"
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                        modifier = Modifier.weight(1f).height(30.dp)
                                    ) { Text("📌 Pin", fontSize = 10.sp) }
                                }
                                OutlinedButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                activeCoverId = ch.coverId,
                                                customCoverImagePath = null,
                                                customAccentHex = ch.accentHex,
                                                customPaletteHexes = ch.paletteHexes
                                            )
                                        )
                                        feedbackMsg = "✨ Applied ${ch.name} as Cover + Cohesive AIO Theme!"
                                        speak("Applied ${ch.name} cover and theme")
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.fillMaxWidth().height(30.dp)
                                ) {
                                    Text("🎨 Set as Cover + Theme", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(ch.accentHex))
                                }
                            }
                        }
                    }
                    if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        "washi" -> {
            Text("Translucent decorative Washi Tape strips — automatically harmonizes with your theme when Sticker Harmony is ON!", fontSize = 11.5.sp, color = inkMuted)
            PickyDefaults.washiTapes.forEach { w ->
                val decor = PickyCopiedDecor("washi", w.id, w.name)
                Surface(
                    color = cardBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accentMain.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PickyWashiTapeGraphic(
                            washi = w,
                            harmonizeAccent = if (state.harmonyStickers) accentMain else null,
                            modifier = Modifier.width(120.dp).height(26.dp)
                        )
                        Text(w.name, fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = {
                                onCopyDecor(decor)
                                feedbackMsg = "📋 Copied ${w.name} tape! Tap Paste on any page."
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) { Text("📋 Copy", fontSize = 10.5.sp) }
                        Button(
                            onClick = {
                                onPlaceOnPage(decor)
                                feedbackMsg = "📌 Added ${w.name} tape to page!"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) { Text("📌 Pin", fontSize = 10.5.sp) }
                    }
                }
            }
        }

        "packs" -> {
            Surface(
                color = cardBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("📦 Import .zip Sticker / Theme Pack (or PNG)", fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 14.sp)
                    Text(
                        "Pick any downloaded .zip archive (such as Vecteezy graphics or your own PNG art folders zipped up). P.I.C.K.Y. unzips it automatically, keeps artist credits from credits.txt / license.txt, and makes every PNG copy-and-paste ready!",
                        fontSize = 11.5.sp,
                        color = inkMuted
                    )
                    if (pickyPlatformSupportsFileImport()) {
                        val packScope = rememberCoroutineScope()
                        var isPickingPack by remember { mutableStateOf(false) }
                        Button(
                            enabled = !isPickingPack,
                            onClick = {
                                isPickingPack = true
                                packScope.launch {
                                    val pack = withContext(Dispatchers.Default) { pickyPickAndImportPackZipOrImage() }
                                    if (pack != null) {
                                        importedPacks = withContext(Dispatchers.Default) { pickyListImportedPacks() }
                                        feedbackMsg = "✓ Imported \"${pack.name}\" (${pack.stickerPaths.size} graphics)!"
                                        speak("Imported pack ${pack.name}")
                                    }
                                    isPickingPack = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White)
                        ) {
                            Text(
                                if (isPickingPack) "Opening Downloads…" else "📦 Choose .zip or PNG File…",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        Text("Tip: .zip pack importing is available on Windows Desktop — your bundled Charity's 411 World pack works on all devices!", fontSize = 11.sp, color = accentMain)
                    }
                }
            }

            if (importedPacks.isEmpty()) {
                Surface(color = cardBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("No custom .zip packs imported yet. Tap \"Choose .zip or PNG File…\" above to import your first pack!", color = inkMuted, fontSize = 12.sp, modifier = Modifier.padding(14.dp))
                }
            } else {
                importedPacks.forEach { pack ->
                    Surface(
                        color = cardBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("📁 ${pack.name} (${pack.stickerPaths.size} graphics)", fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 14.sp)
                            Text("Credit: ${pack.authorCredit}", fontSize = 10.5.sp, color = accentMain, fontStyle = FontStyle.Italic)
                            pack.stickerPaths.take(24).chunked(3).forEach { rowPaths ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowPaths.forEach { path ->
                                        val bmp = remember(path) { pickyLoadLocalImageBitmap(path) }
                                        val cleanLabel = path.substringAfterLast('\\')
                                            .substringAfterLast('/')
                                            .substringBeforeLast('.')
                                            .removePrefix("vecteezy_")
                                            .replace(Regex("_\\d+(_\\d+)?$"), "")
                                            .replace('-', ' ')
                                            .replace('_', ' ')
                                            .trim()
                                            .split(Regex("\\s+"))
                                            .take(4)
                                            .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
                                            .ifBlank { "Sticker" }
                                        val decor = PickyCopiedDecor("file", path, cleanLabel)
                                        Surface(
                                            color = accentMain.copy(alpha = 0.07f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.22f)),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                Modifier.padding(6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (bmp != null) {
                                                    Image(
                                                        bitmap = bmp,
                                                        contentDescription = cleanLabel,
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp))
                                                    )
                                                }
                                                Text(cleanLabel, fontSize = 9.5.sp, color = inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(
                                                        "📋 Copy",
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = accentMain,
                                                        modifier = Modifier.clickable {
                                                            onCopyDecor(decor)
                                                            feedbackMsg = "📋 Copied $cleanLabel!"
                                                        }
                                                    )
                                                    Text("•", fontSize = 9.5.sp, color = inkMuted)
                                                    Text(
                                                        "Cover",
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = inkPrimary,
                                                        modifier = Modifier.clickable {
                                                            val pal = pickyExtractPaletteFromImagePath(path)
                                                            onUpdateState(
                                                                state.copy(
                                                                    customCoverImagePath = path,
                                                                    customAccentHex = pal?.accentHex ?: state.customAccentHex,
                                                                    customPaletteHexes = pal?.swatchesHex ?: state.customPaletteHexes
                                                                )
                                                            )
                                                            feedbackMsg = "🖼️ Applied $cleanLabel as Cover Art + extracted palette!"
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    repeat(3 - rowPaths.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }

        "emoji" -> {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PickyDefaults.stickerCatalog.keys.forEach { cat ->
                    FilterChip(selected = emojiCat == cat, onClick = { emojiCat = cat }, label = { Text(cat, fontSize = 11.sp) })
                }
            }
            val list = PickyDefaults.stickerCatalog[emojiCat].orEmpty()
            list.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { st ->
                        val decor = PickyCopiedDecor("emoji", st.emoji, st.label)
                        Surface(
                            color = cardBg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.25f)),
                            modifier = Modifier.weight(1f).clickable {
                                onCopyDecor(decor)
                                onUpdateState(state.copy(placedStickers = (state.placedStickers + PickyPlacedSticker("ps_${currentTimeMillis()}", st.emoji, st.label, state.accentColorId)).takeLast(12)))
                                feedbackMsg = "📋 Copied ${st.emoji} ${st.label}! Tap Paste on any page."
                                speak("${st.label} sticker copied")
                            }
                        ) {
                            Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(st.emoji, fontSize = 26.sp)
                                Text(st.label, fontSize = 10.sp, color = inkMuted)
                            }
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        "months" -> {
            Text(
                "Give each month (Jan–Dec) its own custom cover banner & mood theme! When you click a month tab, your spread shifts into that month's theme.",
                fontSize = 11.5.sp,
                color = inkMuted
            )
            PickyDefaults.monthTabs.forEach { m ->
                val assignedId = state.monthThemesByMonth[m.index]
                val assignedCover = PickyDefaults.findCover(assignedId)
                Surface(
                    color = cardBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accentMain.copy(alpha = 0.24f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(color = Color(m.bgHex), shape = RoundedCornerShape(6.dp)) {
                                    Text(m.shortName, fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color(m.textHex), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                }
                                Text(m.fullName, fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 13.sp)
                            }
                            Text(
                                assignedCover?.let { "${it.icon} ${it.name}" } ?: "Default Theme",
                                fontSize = 11.sp,
                                color = accentMain,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = assignedId == null,
                                onClick = {
                                    onUpdateState(
                                        state.copy(
                                            selectedMonthIndex = m.index,
                                            monthThemesByMonth = state.monthThemesByMonth - m.index
                                        )
                                    )
                                    feedbackMsg = "🗓️ ${m.fullName} reset to Default Planner Theme"
                                },
                                label = { Text("Default", fontSize = 10.sp) }
                            )
                            PickyDefaults.moodCovers.forEach { cov ->
                                FilterChip(
                                    selected = assignedId == cov.id,
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                selectedMonthIndex = m.index,
                                                monthThemesByMonth = state.monthThemesByMonth + (m.index to cov.id)
                                            )
                                        )
                                        feedbackMsg = "🗓️ ${m.fullName} theme set to ${cov.name}!"
                                        speak("${m.fullName} theme set to ${cov.name}")
                                    },
                                    label = { Text("${cov.icon} ${cov.name.substringBefore(" •")}", fontSize = 10.sp) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Visual Studio Desk Theme Picker (6 original procedural surfaces: Signature Studio, Warm Oak,
 * Blush Terrazzo, Sage Linen, Cozy Kraft, and Starry Cosmos).
 */
@Composable
internal fun PickyDeskThemePickerSection(
    state: PickyPlannerState,
    access: PickyPlannerAccess,
    accentMain: Color,
    accentLight: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    var deskMsg by remember { mutableStateOf<String?>(null) }
    val activeCover = PickyDefaults.findCover(state.activeCoverId)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Choose the desk surface beneath your notebook — 100% original built-in art for all public versions.",
            fontSize = 11.5.sp,
            color = inkMuted
        )
        PickyDefaults.deskThemes.chunked(2).forEach { rowItems ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { desk ->
                    val selected = state.deskThemeId == desk.id
                    val canUse = !desk.isPro || access.isActive()
                    Surface(
                        color = cardBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            if (selected) 2.5.dp else 1.dp,
                            if (selected) accentMain else accentMain.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.weight(1f).clickable {
                            if (canUse) {
                                onUpdateState(state.copy(deskThemeId = desk.id))
                                deskMsg = "✓ Desk surface switched to ${desk.name}"
                                speak("${desk.name} desk theme")
                            } else {
                                deskMsg = "🔒 ${desk.name} is a Pro desk theme — start trial or enter a pass!"
                            }
                        }
                    ) {
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                            ) {
                                PickyOriginalDeskSurface(
                                    deskTheme = desk,
                                    accentMain = accentMain,
                                    accentLight = accentLight,
                                    activeCover = activeCover,
                                    darkMode = state.darkMode,
                                    calmMode = state.calmMode,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    color = if (desk.isPro) Color(0xFFFFD54F) else Color(0xFF81C784),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
                                ) {
                                    Text(
                                        if (desk.isPro) "✦ PRO" else "FREE",
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF1B1F23),
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                if (selected) {
                                    Surface(
                                        color = accentMain,
                                        shape = CircleShape,
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp).size(20.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("✓", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                            Text("${desk.emoji} ${desk.name}", fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(desk.subtitle, fontSize = 10.sp, color = inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (deskMsg != null) {
            Text(deskMsg!!, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentMain)
        }
    }
}

/**
 * Effortless In-App Cover Art Studio Modal:
 * 1) 1-Click Paste Image from Clipboard (copy from web/Canva/Pinterest/Photos -> Paste!)
 * 2) Drag & Drop any photo right onto the app window
 * 3) Visual Quick-Pick Gallery (Built-In Covers, Recent Pictures & Downloads, and Imported Packs)
 * 4) Modern native Windows 11 Pictures browser fallback (never blocks UI or shows legacy Win98 box)
 */
@Composable
internal fun PickyCoverArtStudioDialog(
    state: PickyPlannerState,
    access: PickyPlannerAccess,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onDismiss: () -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf("characters") }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var isBrowsing by remember { mutableStateOf(false) }
    var quickPhotos by remember { mutableStateOf<List<PickyQuickImageItem>>(emptyList()) }
    var importedPacks by remember { mutableStateOf<List<PickyImportedPack>>(emptyList()) }
    var loadedLocal by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (pickyPlatformSupportsFileImport()) {
            val (photos, packs) = withContext(Dispatchers.Default) {
                pickyListQuickCoverSuggestions() to pickyListImportedPacks()
            }
            quickPhotos = photos
            importedPacks = packs
        }
        loadedLocal = true
    }

    fun applyImportedPair(savedPath: String, palette: PickyExtractedPalette, label: String) {
        onUpdateState(
            state.copy(
                customCoverImagePath = savedPath,
                customAccentHex = palette.accentHex,
                customPaletteHexes = palette.swatchesHex
            )
        )
        statusMsg = "✓ Applied \"$label\" & extracted matching colors!"
        speak("Applied cover art and extracted color palette")
    }

    var showIconPicker by remember { mutableStateOf(false) }

    if (showIconPicker) {
        PickyCoverIconPickerDialog(
            state = state,
            activeCover = PickyDefaults.findCover(state.activeCoverId),
            accentMain = accentMain,
            cardBg = cardBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onDismiss = { showIconPicker = false },
            onUpdateState = onUpdateState,
            speak = speak
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            val dialogW = (maxWidth * 0.96f).coerceAtMost(760.dp)
            val dialogH = (maxHeight * 0.92f).coerceAtMost(660.dp)
            val isTightHeight = dialogH < 560.dp
            val isNarrowDialog = dialogW < 520.dp
            val charCovers = remember { PickyDefaults.moodCovers.filter { it.isCharacterPortrait } }
            val sceneCovers = remember { PickyDefaults.moodCovers.filterNot { it.isCharacterPortrait } }

            Surface(
                color = cardBg,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 18.dp,
                border = BorderStroke(1.5.dp, accentMain.copy(alpha = 0.45f)),
                modifier = Modifier.width(dialogW).height(dialogH)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Slim Header Row + Done button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "🖼️ Cover Art & AIO Studio",
                                fontWeight = FontWeight.Black,
                                fontSize = if (isNarrowDialog) 15.sp else 17.sp,
                                color = inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!isTightHeight) {
                                Text(
                                    "Pick a character, swap your icon, paste or drag & drop — cohesive colors auto-apply!",
                                    fontSize = 10.5.sp,
                                    color = inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = accentMain.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.4f)),
                                modifier = Modifier.clickable { showIconPicker = true }
                            ) {
                                Text(
                                    "✨ Swap Icon",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentMain,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                color = accentMain,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.clickable(onClick = onDismiss)
                            ) {
                                Text(
                                    "Done ✓",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Slim Single-Row Quick Upload / Paste / Clear + Swatches Strip
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (pickyPlatformSupportsFileImport()) {
                            Surface(
                                color = accentMain,
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        val pasted = withContext(Dispatchers.Default) { pickyPasteCoverImageFromClipboard() }
                                        if (pasted != null) {
                                            applyImportedPair(pasted.first, pasted.second, "Pasted Photo")
                                            quickPhotos = withContext(Dispatchers.Default) { pickyListQuickCoverSuggestions() }
                                        } else {
                                            statusMsg = "Tip: Copy any image (web, Canva, Photos), then tap Paste!"
                                        }
                                    }
                                }
                            ) {
                                Text(
                                    "📋 Paste Image",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                color = accentMain.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.35f)),
                                modifier = Modifier.clickable(enabled = !isBrowsing) {
                                    isBrowsing = true
                                    scope.launch {
                                        val picked = withContext(Dispatchers.Default) { pickyPickAndImportCoverImage() }
                                        isBrowsing = false
                                        if (picked != null) {
                                            applyImportedPair(picked.first, picked.second, "My Photo")
                                            quickPhotos = withContext(Dispatchers.Default) { pickyListQuickCoverSuggestions() }
                                        }
                                    }
                                }
                            ) {
                                Text(
                                    if (isBrowsing) "Opening…" else "📂 Browse Pictures",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = inkPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (state.customCoverImagePath != null) {
                            Surface(
                                color = Color(0xFFE53935).copy(alpha = 0.12f),
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, Color(0xFFE53935).copy(alpha = 0.35f)),
                                modifier = Modifier.clickable {
                                    onUpdateState(
                                        state.copy(
                                            customCoverImagePath = null,
                                            customAccentHex = null,
                                            customPaletteHexes = emptyList()
                                        )
                                    )
                                    statusMsg = "Switched back to built-in cover"
                                }
                            ) {
                                Text(
                                    "✕ Clear Photo",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFE53935),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (state.customPaletteHexes.isNotEmpty()) {
                            Box(Modifier.width(1.dp).height(18.dp).background(accentMain.copy(alpha = 0.25f)))
                            Text("🎨", fontSize = 11.sp)
                            state.customPaletteHexes.forEach { hex ->
                                val chosen = state.customAccentHex == hex
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(if (chosen) 2.2.dp else 1.dp, if (chosen) inkPrimary else Color.White, CircleShape)
                                        .clickable {
                                            onUpdateState(state.copy(customAccentHex = hex))
                                            statusMsg = "Applied swatch ${pickyHexLabel(hex)}"
                                        }
                                )
                            }
                        }
                    }

                    // Ultra-Compact AIO Harmony Toggle Strip
                    PickyAioHarmonyControlBar(
                        state = state,
                        accentMain = accentMain,
                        inkPrimary = inkPrimary,
                        inkMuted = inkMuted,
                        compact = true,
                        onUpdateState = onUpdateState
                    )

                    if (statusMsg != null) {
                        Text(statusMsg!!, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = accentMain, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    // Slim Pill Category Tabs (Zero-bloat, separates Characters & Covers for instant fit!)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val tabs = buildList {
                            add("characters" to "✨ Characters (${charCovers.size})")
                            add("covers" to "🎨 Covers (${sceneCovers.size})")
                            if (pickyPlatformSupportsFileImport()) add("photos" to "📸 Photos (${quickPhotos.size})")
                            if (importedPacks.isNotEmpty()) add("packs" to "📦 Packs (${importedPacks.size})")
                        }
                        tabs.forEach { (id, label) ->
                            val selected = activeTab == id
                            Surface(
                                color = if (selected) accentMain else accentMain.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) accentMain else accentMain.copy(alpha = 0.28f)),
                                modifier = Modifier.clickable { activeTab = id }
                            ) {
                                Text(
                                    label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (selected) Color.White else inkPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    // Fit-to-Screen Visual Content Area
                    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        val gridAreaH = maxHeight
                        when (activeTab) {
                            "characters" -> {
                                // 3x3 Single-Character Grid sized dynamically to fit cleanly with ZERO cut-off heads!
                                val rows = charCovers.chunked(3)
                                val rowH = ((gridAreaH - 16.dp) / rows.size.coerceAtLeast(1)).coerceAtLeast(108.dp)
                                val needsScroll = rowH * rows.size + 16.dp > gridAreaH + 2.dp
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(if (needsScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rows.forEach { rowCovers ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().height(rowH),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            rowCovers.forEach { cover ->
                                                val selected = state.activeCoverId == cover.id && state.customCoverImagePath == null
                                                val canUse = !cover.isPro || access.isActive()
                                                Surface(
                                                    color = cardBg,
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(
                                                        if (selected) 2.5.dp else 1.dp,
                                                        if (selected) accentMain else accentMain.copy(alpha = 0.25f)
                                                    ),
                                                    modifier = Modifier.weight(1f).fillMaxHeight().clickable {
                                                        if (canUse) {
                                                            onUpdateState(
                                                                state.copy(
                                                                    activeCoverId = cover.id,
                                                                    customCoverImagePath = null,
                                                                    customAccentHex = cover.paletteHexes.firstOrNull(),
                                                                    customPaletteHexes = cover.paletteHexes
                                                                )
                                                            )
                                                            statusMsg = "✓ Applied ${cover.name} & cohesive palette!"
                                                            speak(cover.name)
                                                        } else {
                                                            statusMsg = "🔒 ${cover.name} is a Pro cover — start trial or unlock!"
                                                        }
                                                    }
                                                ) {
                                                    Column(
                                                        Modifier.fillMaxSize().padding(5.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .weight(1f)
                                                                .clip(RoundedCornerShape(8.dp))
                                                        ) {
                                                            PickyCoverBannerGraphic(cover = cover, modifier = Modifier.fillMaxSize())
                                                            Surface(
                                                                color = if (cover.isPro) Color(0xFFFFD54F) else Color(0xFF81C784),
                                                                shape = RoundedCornerShape(5.dp),
                                                                modifier = Modifier.align(Alignment.TopEnd).padding(3.dp)
                                                            ) {
                                                                Text(
                                                                    if (cover.isPro) "PRO" else "FREE",
                                                                    fontSize = 7.5.sp,
                                                                    fontWeight = FontWeight.Black,
                                                                    color = Color(0xFF1B1F23),
                                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                                )
                                                            }
                                                        }
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                cover.name.substringBefore(" •"),
                                                                fontWeight = FontWeight.Bold,
                                                                color = inkPrimary,
                                                                fontSize = 10.5.sp,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                cover.paletteHexes.take(3).forEach { hex ->
                                                                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(hex)))
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            repeat(3 - rowCovers.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }

                            "covers" -> {
                                val cols = if (isNarrowDialog) 2 else 3
                                Column(
                                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    sceneCovers.chunked(cols).forEach { rowCovers ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            rowCovers.forEach { cover ->
                                                val selected = state.activeCoverId == cover.id && state.customCoverImagePath == null
                                                val canUse = !cover.isPro || access.isActive()
                                                Surface(
                                                    color = cardBg,
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(
                                                        if (selected) 2.5.dp else 1.dp,
                                                        if (selected) accentMain else accentMain.copy(alpha = 0.25f)
                                                    ),
                                                    modifier = Modifier.weight(1f).clickable {
                                                        if (canUse) {
                                                            onUpdateState(
                                                                state.copy(
                                                                    activeCoverId = cover.id,
                                                                    customCoverImagePath = null,
                                                                    customAccentHex = cover.paletteHexes.firstOrNull(),
                                                                    customPaletteHexes = cover.paletteHexes
                                                                )
                                                            )
                                                            statusMsg = "✓ Applied ${cover.name} cover & matching colors!"
                                                            speak(cover.name)
                                                        } else {
                                                            statusMsg = "🔒 ${cover.name} is a Pro cover — start trial or unlock!"
                                                        }
                                                    }
                                                ) {
                                                    Column(Modifier.padding(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(74.dp)
                                                                .clip(RoundedCornerShape(8.dp))
                                                        ) {
                                                            PickyCoverBannerGraphic(cover = cover, modifier = Modifier.fillMaxSize())
                                                            Surface(
                                                                color = if (cover.isPro) Color(0xFFFFD54F) else Color(0xFF81C784),
                                                                shape = RoundedCornerShape(5.dp),
                                                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                                                            ) {
                                                                Text(
                                                                    if (cover.isPro) "PRO" else "FREE",
                                                                    fontSize = 7.5.sp,
                                                                    fontWeight = FontWeight.Black,
                                                                    color = Color(0xFF1B1F23),
                                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                                )
                                                            }
                                                        }
                                                        Text(
                                                            "${cover.icon} ${cover.name}",
                                                            fontWeight = FontWeight.Bold,
                                                            color = inkPrimary,
                                                            fontSize = 10.5.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                            repeat(cols - rowCovers.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }

                            "photos" -> {
                                Column(
                                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!loadedLocal) {
                                        Text("Finding your recent photos…", color = inkMuted, fontSize = 12.sp)
                                    } else if (quickPhotos.isEmpty()) {
                                        Surface(
                                            color = accentMain.copy(alpha = 0.08f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                "No recent images found in Pictures or Downloads yet. Tap \"📋 Paste Image\", drag a photo onto the window, or tap \"📂 Browse Pictures\" above!",
                                                color = inkMuted,
                                                fontSize = 11.5.sp,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    } else {
                                        val groups = quickPhotos.groupBy { it.sourceGroup }
                                        groups.forEach { (groupName, items) ->
                                            Text(groupName, fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 11.5.sp)
                                            items.chunked(3).forEach { rowItems ->
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    rowItems.forEach { item ->
                                                        val bmp = remember(item.path) { pickyLoadLocalImageBitmap(item.path) }
                                                        val isCurrent = state.customCoverImagePath == item.path
                                                        Surface(
                                                            color = accentMain.copy(alpha = 0.06f),
                                                            shape = RoundedCornerShape(10.dp),
                                                            border = BorderStroke(
                                                                if (isCurrent) 2.5.dp else 1.dp,
                                                                if (isCurrent) accentMain else accentMain.copy(alpha = 0.24f)
                                                            ),
                                                            modifier = Modifier.weight(1f).clickable {
                                                                scope.launch {
                                                                    val imported = withContext(Dispatchers.Default) {
                                                                        pickyImportCoverFromFilePath(item.path)
                                                                    }
                                                                    if (imported != null) {
                                                                        applyImportedPair(imported.first, imported.second, item.label)
                                                                    }
                                                                }
                                                            }
                                                        ) {
                                                            Column(
                                                                Modifier.padding(5.dp),
                                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                                            ) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .height(78.dp)
                                                                        .clip(RoundedCornerShape(7.dp))
                                                                        .background(accentMain.copy(alpha = 0.12f)),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    if (bmp != null) {
                                                                        Image(
                                                                            bitmap = bmp,
                                                                            contentDescription = item.label,
                                                                            contentScale = ContentScale.Crop,
                                                                            alignment = Alignment.TopCenter,
                                                                            modifier = Modifier.fillMaxSize()
                                                                        )
                                                                    } else {
                                                                        Text("🖼️", fontSize = 20.sp)
                                                                    }
                                                                }
                                                                Text(
                                                                    item.label,
                                                                    fontSize = 9.5.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = inkPrimary,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                    }
                                                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            else -> {
                                Column(
                                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    importedPacks.forEach { pack ->
                                        Text("📁 ${pack.name}", fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 11.5.sp)
                                        pack.stickerPaths.take(12).chunked(3).forEach { rowPaths ->
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                rowPaths.forEach { path ->
                                                    val bmp = remember(path) { pickyLoadLocalImageBitmap(path) }
                                                    val label = path.substringAfterLast('\\').substringAfterLast('/').substringBeforeLast('.')
                                                        .removePrefix("vecteezy_").replace(Regex("_\\d+(_\\d+)?$"), "")
                                                        .replace('-', ' ').replace('_', ' ').trim().take(22).ifBlank { "Graphic" }
                                                    Surface(
                                                        color = accentMain.copy(alpha = 0.06f),
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.24f)),
                                                        modifier = Modifier.weight(1f).clickable {
                                                            scope.launch {
                                                                val pal = withContext(Dispatchers.Default) { pickyExtractPaletteFromImagePath(path) }
                                                                if (pal != null) {
                                                                    applyImportedPair(path, pal, label)
                                                                }
                                                            }
                                                        }
                                                    ) {
                                                        Column(Modifier.padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                            if (bmp != null) {
                                                                Image(
                                                                    bitmap = bmp,
                                                                    contentDescription = label,
                                                                    contentScale = ContentScale.Crop,
                                                                    alignment = Alignment.TopCenter,
                                                                    modifier = Modifier.fillMaxWidth().height(74.dp).clip(RoundedCornerShape(7.dp))
                                                                )
                                                            }
                                                            Text(label, fontSize = 9.5.sp, color = inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        }
                                                    }
                                                }
                                                repeat(3 - rowPaths.size) { Spacer(Modifier.weight(1f)) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Head-safe Cover Banner renderer:
 * - Single-character portraits use ContentScale.Fit over their own extracted gradient + soft halo
 *   so heads and full bodies are NEVER cropped!
 * - Wide group illustrations use Alignment.TopCenter so heads at the top are NEVER cut off!
 * - Illustrated vector covers render PickyOriginalCoverArtwork.
 */
@Composable
internal fun PickyCoverBannerGraphic(
    cover: PickyMoodCover,
    modifier: Modifier = Modifier,
    showCharacterOffsetRight: Boolean = false
) {
    val res = pickyBundledDrawable(cover.drawableKey)
    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(Color(cover.startHex), Color(cover.endHex)))
        )
    ) {
        when {
            res != null && cover.isCharacterPortrait -> {
                // Soft luminous halo behind the single character portrait
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = if (showCharacterOffsetRight) size.width * 0.80f else size.width * 0.50f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.24f),
                        radius = size.minDimension * 0.48f,
                        center = Offset(cx, size.height * 0.52f)
                    )
                }
                Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = if (showCharacterOffsetRight) Alignment.CenterEnd else Alignment.Center
                ) {
                    Image(
                        painter = painterResource(res),
                        contentDescription = cover.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxHeight()
                    )
                }
            }
            res != null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(res),
                        contentDescription = cover.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            else -> {
                PickyOriginalCoverArtwork(cover = cover, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

/**
 * Renders the Cover Medallion icon — supports both swapped emojis (e.g. 🍓 -> 🦋)
 * and any of the 24 Original Die-Cut Vector Stickers ("vec:<id>").
 */
@Composable
internal fun PickyCoverIconContent(
    iconValue: String,
    harmonizeAccent: Color?,
    emojiSizeSp: Float = 30f,
    vectorSizeDp: Float = 44f
) {
    if (iconValue.startsWith("vec:")) {
        val vec = PickyDefaults.findVectorSticker(iconValue.removePrefix("vec:"))
        PickyOriginalVectorSticker(
            sticker = vec,
            withDieCutBacking = false,
            harmonizeAccent = harmonizeAccent,
            modifier = Modifier.size(vectorSizeDp.dp)
        )
    } else {
        Text(iconValue, fontSize = emojiSizeSp.sp)
    }
}

/**
 * Interactive Cover Icon Customizer Modal:
 * Click right on the cover's icon (like 🍓 or 🌊) to swap it for any Emoji or Original Vector Sticker,
 * preview & apply its cohesive aesthetic color palette across the whole planner, and Save!
 */
@Composable
internal fun PickyCoverIconPickerDialog(
    state: PickyPlannerState,
    activeCover: PickyMoodCover?,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onDismiss: () -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    val initialIcon = state.customCoverIcon ?: activeCover?.icon ?: "🌿"
    var selectedIcon by remember { mutableStateOf(initialIcon) }
    var applyCohesivePalette by remember { mutableStateOf(true) }
    var selectedAccentHex by remember { mutableStateOf(state.customAccentHex) }
    var selectedPaletteHexes by remember { mutableStateOf(state.customPaletteHexes) }
    var activeTab by remember { mutableStateOf("icons") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            val dialogW = (maxWidth * 0.95f).coerceAtMost(560.dp)
            val dialogH = (maxHeight * 0.90f).coerceAtMost(590.dp)
            val previewAccent = selectedAccentHex?.let { Color(it) } ?: accentMain

            Surface(
                color = cardBg,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 18.dp,
                border = BorderStroke(1.5.dp, previewAccent.copy(alpha = 0.5f)),
                modifier = Modifier.width(dialogW).height(dialogH)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Slim Preview Header + Auto-Theme Pill
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(previewAccent.copy(alpha = 0.22f))
                                    .border(2.dp, previewAccent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                PickyCoverIconContent(
                                    iconValue = selectedIcon,
                                    harmonizeAccent = null,
                                    emojiSizeSp = 22f,
                                    vectorSizeDp = 30f
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text("✨ Customize Cover Icon", fontWeight = FontWeight.Black, fontSize = 15.5.sp, color = inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Swap icon & auto-apply its cohesive colors", fontSize = 10.5.sp, color = inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Surface(
                            color = if (applyCohesivePalette) previewAccent else accentMain.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, previewAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.clickable { applyCohesivePalette = !applyCohesivePalette }
                        ) {
                            Text(
                                if (applyCohesivePalette) "🎨 Auto Colors ✓" else "🎨 Auto Colors",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (applyCohesivePalette) Color.White else inkPrimary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Slim Tab + Live Palette Swatches Row (combined onto 1 row for zero wasted height!)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            "icons" to "🍓 Icons (${PickyDefaults.coverIconOptions.size})",
                            "vectors" to "🌟 Vectors (${PickyDefaults.vectorStickers.size})"
                        ).forEach { (id, label) ->
                            val selected = activeTab == id
                            Surface(
                                color = if (selected) previewAccent else previewAccent.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, previewAccent.copy(alpha = 0.3f)),
                                modifier = Modifier.clickable { activeTab = id }
                            ) {
                                Text(
                                    label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else inkPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (selectedPaletteHexes.isNotEmpty() && applyCohesivePalette) {
                            Box(Modifier.width(1.dp).height(18.dp).background(accentMain.copy(alpha = 0.25f)))
                            selectedPaletteHexes.forEach { hex ->
                                val isChosen = selectedAccentHex == hex
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(if (isChosen) 2.2.dp else 1.dp, if (isChosen) inkPrimary else Color.White, CircleShape)
                                        .clickable { selectedAccentHex = hex }
                                )
                            }
                        }
                    }

                    // 4x4 Grid sized to fit cleanly without scrolling for all 16 Aesthetic Icons!
                    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        val gridH = maxHeight
                        if (activeTab == "icons") {
                            val rows = PickyDefaults.coverIconOptions.chunked(4)
                            val rowH = ((gridH - 18.dp) / rows.size.coerceAtLeast(1)).coerceAtLeast(62.dp)
                            val needsScroll = rowH * rows.size + 18.dp > gridH + 2.dp
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (needsScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rows.forEach { row ->
                                    Row(Modifier.fillMaxWidth().height(rowH), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        row.forEach { opt ->
                                            val chosen = selectedIcon == opt.icon
                                            Surface(
                                                color = Color(opt.startHex).copy(alpha = if (chosen) 0.38f else 0.16f),
                                                shape = RoundedCornerShape(11.dp),
                                                border = BorderStroke(
                                                    if (chosen) 2.2.dp else 1.dp,
                                                    if (chosen) Color(opt.accentHex) else Color(opt.accentHex).copy(alpha = 0.30f)
                                                ),
                                                modifier = Modifier.weight(1f).fillMaxHeight().clickable {
                                                    selectedIcon = opt.icon
                                                    selectedAccentHex = opt.accentHex
                                                    selectedPaletteHexes = opt.paletteHexes
                                                }
                                            ) {
                                                Column(
                                                    Modifier.fillMaxSize().padding(3.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Text(opt.icon, fontSize = if (rowH < 72.dp) 20.sp else 23.sp)
                                                    Text(opt.label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        opt.paletteHexes.take(3).forEach { hex ->
                                                            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(hex)))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PickyDefaults.vectorStickers.chunked(4).forEach { row ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        row.forEach { vec ->
                                            val key = "vec:${vec.id}"
                                            val chosen = selectedIcon == key
                                            Surface(
                                                color = Color(vec.secondaryHex).copy(alpha = if (chosen) 0.45f else 0.20f),
                                                shape = RoundedCornerShape(11.dp),
                                                border = BorderStroke(
                                                    if (chosen) 2.2.dp else 1.dp,
                                                    if (chosen) Color(vec.primaryHex) else Color(vec.primaryHex).copy(alpha = 0.30f)
                                                ),
                                                modifier = Modifier.weight(1f).clickable {
                                                    selectedIcon = key
                                                    selectedAccentHex = vec.primaryHex
                                                    selectedPaletteHexes = listOf(vec.primaryHex, vec.secondaryHex, vec.accentHex)
                                                }
                                            ) {
                                                Column(
                                                    Modifier.padding(5.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    PickyOriginalVectorSticker(sticker = vec, withDieCutBacking = false, modifier = Modifier.size(34.dp))
                                                    Text(vec.name, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }

                    // Slim Bottom Action Bar
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = accentMain.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.clickable {
                                    onUpdateState(state.copy(customCoverIcon = null))
                                    speak("Cover icon reset to default")
                                    onDismiss()
                                }
                            ) {
                                Text("↺ Reset", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = inkPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                            }
                            Surface(
                                color = Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.clickable(onClick = onDismiss)
                            ) {
                                Text("Cancel", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = inkMuted, modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp))
                            }
                        }
                        Surface(
                            color = previewAccent,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable {
                                val nextState = if (applyCohesivePalette && selectedAccentHex != null) {
                                    state.copy(
                                        customCoverIcon = selectedIcon,
                                        customAccentHex = selectedAccentHex,
                                        customPaletteHexes = selectedPaletteHexes.ifEmpty { state.customPaletteHexes }
                                    )
                                } else {
                                    state.copy(customCoverIcon = selectedIcon)
                                }
                                onUpdateState(nextState)
                                speak("Saved custom cover icon and theme")
                                onDismiss()
                            }
                        ) {
                            Text(
                                "💾 Save Cover Icon",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * All-In-One (AIO) Aesthetic Harmony Control Bar:
 * Lets users decide with 1 tap whether their active cover / character / icon palette
 * automatically flows across Pages, Widgets, Stickers & Washi, and Desk & Tabs!
 */
@Composable
internal fun PickyAioHarmonyControlBar(
    state: PickyPlannerState,
    accentMain: Color,
    inkPrimary: Color,
    inkMuted: Color,
    compact: Boolean = false,
    onUpdateState: (PickyPlannerState) -> Unit
) {
    val allOn = state.harmonyPages && state.harmonyWidgets && state.harmonyStickers && state.harmonyDesk
    Surface(
        color = accentMain.copy(alpha = 0.08f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.26f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Surface(
                    color = if (allOn) accentMain else accentMain.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable {
                        val next = !allOn
                        onUpdateState(
                            state.copy(
                                harmonyPages = next,
                                harmonyWidgets = next,
                                harmonyStickers = next,
                                harmonyDesk = next
                            )
                        )
                    }
                ) {
                    Text(
                        if (allOn) "✦ AIO All" else "AIO Off",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (allOn) Color.White else accentMain,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                listOf(
                    Triple("📄 Pages", state.harmonyPages) { s: PickyPlannerState -> s.copy(harmonyPages = !s.harmonyPages) },
                    Triple("🧩 Widgets", state.harmonyWidgets) { s: PickyPlannerState -> s.copy(harmonyWidgets = !s.harmonyWidgets) },
                    Triple("🎨 Stickers", state.harmonyStickers) { s: PickyPlannerState -> s.copy(harmonyStickers = !s.harmonyStickers) },
                    Triple("🪵 Desk", state.harmonyDesk) { s: PickyPlannerState -> s.copy(harmonyDesk = !s.harmonyDesk) }
                ).forEach { (label, active, toggle) ->
                    Surface(
                        color = if (active) accentMain.copy(alpha = 0.22f) else Color.Transparent,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (active) accentMain else accentMain.copy(alpha = 0.25f)),
                        modifier = Modifier.clickable { onUpdateState(toggle(state)) }
                    ) {
                        Text(
                            if (active) "$label ✓" else label,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) accentMain else inkMuted,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        } else {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("✨ AIO Aesthetic Harmony", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = inkPrimary)
                        Text(
                            "Apply your active cover, character, or icon palette automatically across your whole planner for zero guesswork!",
                            fontSize = 11.sp,
                            color = inkMuted
                        )
                    }
                    Surface(
                        color = if (allOn) accentMain else accentMain.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable {
                            val next = !allOn
                            onUpdateState(
                                state.copy(
                                    harmonyPages = next,
                                    harmonyWidgets = next,
                                    harmonyStickers = next,
                                    harmonyDesk = next
                                )
                            )
                        }
                    ) {
                        Text(
                            if (allOn) "✦ AIO All On" else "Turn All On",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (allOn) Color.White else accentMain,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = state.harmonyPages,
                        onClick = { onUpdateState(state.copy(harmonyPages = !state.harmonyPages)) },
                        label = { Text("📄 Pages", fontSize = 10.5.sp) }
                    )
                    FilterChip(
                        selected = state.harmonyWidgets,
                        onClick = { onUpdateState(state.copy(harmonyWidgets = !state.harmonyWidgets)) },
                        label = { Text("🧩 Widgets", fontSize = 10.5.sp) }
                    )
                    FilterChip(
                        selected = state.harmonyStickers,
                        onClick = { onUpdateState(state.copy(harmonyStickers = !state.harmonyStickers)) },
                        label = { Text("🎨 Stickers & Washi", fontSize = 10.5.sp) }
                    )
                    FilterChip(
                        selected = state.harmonyDesk,
                        onClick = { onUpdateState(state.copy(harmonyDesk = !state.harmonyDesk)) },
                        label = { Text("🪵 Desk", fontSize = 10.5.sp) }
                    )
                }
            }
        }
    }
}

/**
 * Credits & Artist Attribution drawer card inside Style & Covers so every creator
 * (Charity's 411 World, LibriVox public-domain voices, and any imported .zip packs) receives proper credit.
 */
@Composable
internal fun PickyCreditsAndAttributionCard(
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color
) {
    val packs = remember { pickyListImportedPacks() }
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("💛 Credits & Artist Attributions", fontWeight = FontWeight.Bold, color = inkPrimary)
            Text("• Charity's 411 World / Different Thinking Characters & Covers — Original Art by Charity's 411 World.", fontSize = 11.5.sp, color = inkPrimary)
            Text("• Built-In Desk Themes, Vector Covers, Washi Tapes & 24 Die-Cut Stickers — Original Public Art Pack created for P.I.C.K.Y. Planner.", fontSize = 11.5.sp, color = inkPrimary)
            Text("• Offline Natural Voices (Kristin & John) — Public Domain LibriVox datasets via Piper (MIT License).", fontSize = 11.5.sp, color = inkMuted)
            if (packs.isNotEmpty()) {
                HorizontalDivider(color = accentMain.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 2.dp))
                Text("Imported Local Packs:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentMain)
                packs.forEach { p ->
                    Text("• ${p.name}: ${p.authorCredit}", fontSize = 11.sp, color = inkMuted)
                }
            }
        }
    }
}
