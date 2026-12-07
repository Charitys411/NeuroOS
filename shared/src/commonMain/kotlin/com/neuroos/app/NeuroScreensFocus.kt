package com.neuroos.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neuroos.shared.resources.Res
import com.neuroos.shared.resources.neuro_feature_graphic
import org.jetbrains.compose.resources.painterResource
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun FocusScreen(
    task: StudyTask,
    session: FocusSession,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onCompleteStep: () -> Unit,
    onCompleteSession: () -> Unit,
    onOpenSensory: () -> Unit,
    onReflect: () -> Unit,
    onGameReward: () -> Unit,
    speak: (String) -> Unit
) {
    if (session.status == SessionStatus.Transitioning) {
        TransitionScreen(
            session = session,
            onSkip = onStartOrResume,
            onGameReward = onGameReward,
            speak = speak
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        Card(
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth().clickable { speak("Time remaining: ${formatRemainingTime(session.remainingSeconds)}") }
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val progress = if (session.durationSeconds == 0) 0f else session.remainingSeconds.toFloat() / session.durationSeconds.toFloat()
                Text("TimeAnchor", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .size(220.dp)
                            .semantics { contentDescription = "${formatRemainingTime(session.remainingSeconds)} remaining" },
                        strokeWidth = 12.dp
                    )
                    Text(
                        formatRemainingTime(session.remainingSeconds),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Black
                    )
                }
                Text(
                    session.transitionWarning ?: "Transition support ready",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (session.status) {
                        SessionStatus.Active -> OutlinedButton(onClick = onPause) { Text("Pause") }
                        SessionStatus.Ready -> Button(onClick = onStartOrResume) { Text("Start") }
                        SessionStatus.Paused -> Button(onClick = onStartOrResume) { Text("Resume") }
                        SessionStatus.Complete -> Text(
                            "Session complete",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        SessionStatus.Transitioning -> Unit
                    }
                    OutlinedButton(
                        onClick = onCompleteSession,
                        enabled = session.status != SessionStatus.Complete
                    ) { Text("End") }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("FocusFrame", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text(currentStep(task, session), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                Text(task.title, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LinearProgressLabel(progress = sessionProgress(task, session))

                task.steps.forEachIndexed { index, step ->
                    StepRow(
                        index = index,
                        step = step,
                        complete = session.completedStepIndexes.contains(index),
                        current = index == session.activeStepIndex
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onCompleteStep,
                        enabled = session.status != SessionStatus.Complete && session.activeStepIndex < task.steps.size,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Complete current step")
                    }
                    OutlinedButton(onClick = onOpenSensory) { Text("Sensory") }
                    OutlinedButton(onClick = onReflect) { Text("Reflect") }
                }
            }
        }

        // Collapsible Brain Spark Arcade — play any of the 5 calm sensory mini-games anytime for +50 Tokens!
        var showArcade by remember { mutableStateOf(false) }
        var lastArcadeRewardMsg by remember { mutableStateOf<String?>(null) }
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.30f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("⚡ Brain Spark Arcade", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black)
                        Text(
                            "5 calm executive-function warm-up games • Earn +50 Spark Tokens per win!",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showArcade = !showArcade },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (showArcade) "Hide Arcade" else "Play Mini-Games")
                    }
                }

                lastArcadeRewardMsg?.let { msg ->
                    StatusPill(msg)
                }

                if (showArcade) {
                    SparkMiniGame(
                        onComplete = {
                            onGameReward()
                            lastArcadeRewardMsg = "✨ Brain Sparked! +50 Spark Tokens added!"
                            speak("Awesome job! You earned 50 Spark Tokens!")
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TransitionScreen(session: FocusSession, onSkip: () -> Unit, onGameReward: () -> Unit, speak: (String) -> Unit) {
    var showGame by remember { mutableStateOf(false) }
    var gameCompleted by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().clickable { speak("Transition Period. Take a deep breath.") },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                if (showGame) "Executive Spark Game" else "Transition Period",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )

            if (!showGame) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { session.transitionSeconds / 60f },
                        modifier = Modifier.size(160.dp),
                        strokeWidth = 8.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        formatRemainingTime(session.transitionSeconds),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black
                    )
                }

                Text(
                    "Take a deep breath. Gather your tools for ${session.taskTitle}.",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge
                )

                if (!gameCompleted) {
                    Button(
                        onClick = { showGame = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Text("Play 10s Spark ⚡")
                    }
                } else {
                    StatusPill("Brain Sparked! +50 Tokens")
                }

                OutlinedButton(onClick = onSkip) {
                    Text("Ready now")
                }
            } else {
                SparkMiniGame(
                    onComplete = {
                        showGame = false
                        gameCompleted = true
                        onGameReward()
                    }
                )
            }
        }
    }
}

@Composable
fun SparkMiniGame(onComplete: () -> Unit) {
    var activeGameTab by remember { mutableIntStateOf(0) }
    var wonBanner by remember { mutableStateOf<String?>(null) }

    // 1. Spark Tap state
    var taps by remember { mutableIntStateOf(0) }
    val targetTaps = 8
    var sparkPosition by remember { mutableStateOf(0.5f to 0.5f) }

    // 2. Breath Bubbles state
    var poppedBubbles by remember { mutableIntStateOf(0) }
    val bubbleCoords = remember {
        listOf(0.24f to 0.30f, 0.72f to 0.28f, 0.48f to 0.56f, 0.28f to 0.74f, 0.70f to 0.70f)
    }

    // 3. Pattern Spark state (bounds-safe!)
    val targetPattern = remember { listOf("Cyan ⚡", "Purple 🔮", "Gold 🌟", "Mint 🌿") }
    var patternIndex by remember { mutableIntStateOf(0) }
    var patternHint by remember { mutableStateOf("Tap the glowing sequence in order!") }

    // 4. Cozy Match state (3 pairs = 6 cards)
    val matchDeck = remember { listOf("🦋", "🌙", "🍓", "🦋", "🌙", "🍓") }
    var flippedIndices by remember { mutableStateOf<List<Int>>(emptyList()) }
    var matchedEmojis by remember { mutableStateOf<Set<String>>(emptySet()) }
    var matchFeedback by remember { mutableStateOf("Find all 3 cozy pairs — no timer pressure!") }

    // 5. Color Sort state (Warm vs Cool executive-function sorter)
    val sortItems = remember {
        listOf(
            "☀️ Sun" to true,
            "🌊 Wave" to false,
            "🍓 Berry" to true,
            "🌿 Leaf" to false,
            "🔥 Ember" to true,
            "❄️ Snow" to false
        )
    }
    var sortIndex by remember { mutableIntStateOf(0) }
    var sortHint by remember { mutableStateOf("Sort each icon into Warm or Cool!") }

    fun resetAllRounds() {
        taps = 0
        sparkPosition = 0.5f to 0.5f
        poppedBubbles = 0
        patternIndex = 0
        patternHint = "Tap the glowing sequence in order!"
        flippedIndices = emptyList()
        matchedEmojis = emptySet()
        matchFeedback = "Find all 3 cozy pairs — no timer pressure!"
        sortIndex = 0
        sortHint = "Sort each icon into Warm or Cool!"
    }

    fun triggerWin(label: String) {
        wonBanner = "🎉 $label complete! +50 Tokens!"
        resetAllRounds()
        onComplete()
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().padding(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                0 to "⚡ Spark Tap",
                1 to "🫧 Breath Bubbles",
                2 to "🧩 Pattern",
                3 to "🃏 Cozy Match",
                4 to "🎨 Color Sort"
            ).forEach { (idx, label) ->
                FilterChip(
                    selected = activeGameTab == idx,
                    onClick = {
                        activeGameTab = idx
                        wonBanner = null
                    },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
        }

        wonBanner?.let { msg ->
            StatusPill(msg)
        }

        when (activeGameTab) {
            0 -> {
                Text("Tap the Spark $targetTaps times ($taps / $targetTaps)", fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = ((sparkPosition.first - 0.5f) * 130.dp.toPx()).roundToInt(),
                                    y = ((sparkPosition.second - 0.5f) * 130.dp.toPx()).roundToInt()
                                )
                            }
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .clickable {
                                val next = taps + 1
                                if (next >= targetTaps) {
                                    triggerWin("Spark Tap")
                                } else {
                                    taps = next
                                    sparkPosition = (0.15f + Random.nextFloat() * 0.70f) to (0.15f + Random.nextFloat() * 0.70f)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Spark",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { (taps.toFloat() / targetTaps).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                )
            }

            1 -> {
                val cue = if (poppedBubbles % 2 == 0) "Inhale gently… then pop a bubble" else "Exhale slowly… pop the next bubble"
                Text(cue, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .border(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val coord = bubbleCoords[poppedBubbles.coerceIn(0, bubbleCoords.lastIndex)]
                    Surface(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = ((coord.first - 0.5f) * 130.dp.toPx()).roundToInt(),
                                    y = ((coord.second - 0.5f) * 130.dp.toPx()).roundToInt()
                                )
                            }
                            .size(66.dp)
                            .clickable {
                                val next = poppedBubbles + 1
                                if (next >= bubbleCoords.size) {
                                    triggerWin("Breath Bubbles")
                                } else {
                                    poppedBubbles = next
                                }
                            },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f),
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.secondary)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("🫧", fontSize = 32.sp)
                        }
                    }
                }
                Text("Calm Bubbles Popped: $poppedBubbles / ${bubbleCoords.size}", style = MaterialTheme.typography.labelSmall)
            }

            2 -> {
                val safeIdx = patternIndex.coerceIn(0, targetPattern.lastIndex)
                Text("Next: ${targetPattern[safeIdx]} (${patternIndex}/${targetPattern.size})", fontWeight = FontWeight.Bold)
                Text(patternHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)
                ) {
                    targetPattern.forEachIndexed { idx, name ->
                        val alreadyDone = idx < patternIndex
                        Button(
                            onClick = {
                                if (idx == safeIdx) {
                                    val next = patternIndex + 1
                                    if (next >= targetPattern.size) {
                                        triggerWin("Pattern Spark")
                                    } else {
                                        patternIndex = next
                                        patternHint = "Nice! Keep going →"
                                    }
                                } else {
                                    patternIndex = 0
                                    patternHint = "Gentle reset — try starting with ${targetPattern.first()}!"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when (idx) {
                                    0 -> Color(0xFF00E5FF)
                                    1 -> Color(0xFFA855F7)
                                    2 -> Color(0xFFFFD700)
                                    else -> Color(0xFF4ADE80)
                                }.copy(alpha = if (alreadyDone) 0.45f else 1f)
                            )
                        ) {
                            Text(if (alreadyDone) "✓ $name" else name, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            3 -> {
                Text(matchFeedback, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(0..2, 3..5).forEach { range ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            range.forEach { idx ->
                                val emoji = matchDeck[idx]
                                val isMatched = emoji in matchedEmojis
                                val isFlipped = idx in flippedIndices || isMatched
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isMatched) MaterialTheme.colorScheme.primaryContainer
                                    else if (isFlipped) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (isMatched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.size(72.dp).clickable {
                                        if (isMatched || idx in flippedIndices) return@clickable
                                        val nextFlips = if (flippedIndices.size >= 2) listOf(idx) else flippedIndices + idx
                                        if (nextFlips.size == 2) {
                                            val firstEmoji = matchDeck[nextFlips[0]]
                                            val secondEmoji = matchDeck[nextFlips[1]]
                                            if (firstEmoji == secondEmoji) {
                                                val nextMatched = matchedEmojis + firstEmoji
                                                matchedEmojis = nextMatched
                                                flippedIndices = emptyList()
                                                if (nextMatched.size >= 3) {
                                                    triggerWin("Cozy Match")
                                                } else {
                                                    matchFeedback = "✨ Matched $firstEmoji! (${nextMatched.size}/3)"
                                                }
                                            } else {
                                                flippedIndices = nextFlips
                                                matchFeedback = "Not a match — tap another card to try again!"
                                            }
                                        } else {
                                            flippedIndices = nextFlips
                                        }
                                    }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(if (isFlipped) emoji else "✦", fontSize = 28.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            4 -> {
                val safeSortIdx = sortIndex.coerceIn(0, sortItems.lastIndex)
                val (itemLabel, isWarm) = sortItems[safeSortIdx]
                Text(sortHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Text(
                        itemLabel,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            if (isWarm) {
                                val next = sortIndex + 1
                                if (next >= sortItems.size) triggerWin("Color Sort")
                                else {
                                    sortIndex = next
                                    sortHint = "✓ Warm! (${next}/${sortItems.size})"
                                }
                            } else {
                                sortHint = "Hint: $itemLabel feels Cool — try Cool 🌊!"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B), contentColor = Color.Black)
                    ) {
                        Text("☀️ Warm", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            if (!isWarm) {
                                val next = sortIndex + 1
                                if (next >= sortItems.size) triggerWin("Color Sort")
                                else {
                                    sortIndex = next
                                    sortHint = "✓ Cool! (${next}/${sortItems.size})"
                                }
                            } else {
                                sortHint = "Hint: $itemLabel feels Warm — try Warm ☀️!"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color.Black)
                    ) {
                        Text("🌊 Cool", fontWeight = FontWeight.Bold)
                    }
                }
                LinearProgressIndicator(
                    progress = { (sortIndex.toFloat() / sortItems.size).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                )
            }
        }
    }
}

@Composable
private fun LinearProgressLabel(progress: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
        Text("${(progress * 100).roundToInt()}% of steps complete", fontSize = 12.sp)
    }
}

@Composable
private fun StepRow(index: Int, step: String, complete: Boolean, current: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (complete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = (index + 1).toString(),
                color = if (complete) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.Black
            )
        }
        Text(
            text = step,
            color = if (complete) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
fun SensoryScreen(
    profile: NeuroProfile,
    onProfileChange: (NeuroProfile) -> Unit,
    controller: NeuroSensoryPort,
    dndEnabled: Boolean,
    grayscaleEnabled: Boolean,
    brightnessLevel: Int,
    onDndChange: (Boolean) -> Unit,
    onGrayscaleChange: (Boolean) -> Unit,
    onBrightnessChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle("Visual profile")
        VisualProfiles.all.forEach { visualProfile ->
            ElevatedButton(
                onClick = { onProfileChange(profile.copy(sensoryProfile = visualProfile)) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.elevatedButtonColors(
                    containerColor = if (profile.sensoryProfile.id == visualProfile.id) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                )
            ) {
                Text(visualProfile.label, fontWeight = FontWeight.Bold)
            }
        }

        SectionTitle(if (controller.supportsSystemControls) "System-Wide Protection" else "SensoryShield™ In-App Protection")

        SettingSwitch(
            title = if (controller.supportsSystemControls) "Do Not Disturb" else "Quiet Focus Mode (Mute Cues)",
            checked = dndEnabled,
            onCheckedChange = onDndChange
        )

        SettingSwitch(
            title = "Grayscale Mode",
            checked = grayscaleEnabled,
            onCheckedChange = onGrayscaleChange
        )

        Card(shape = RoundedCornerShape(8.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (controller.supportsSystemControls) "Screen Brightness" else "Visual Comfort Dimmer ($brightnessLevel%)",
                    fontWeight = FontWeight.Bold
                )
                Slider(
                    value = brightnessLevel.toFloat(),
                    onValueChange = { onBrightnessChange(it.roundToInt()) },
                    valueRange = 20f..100f
                )
            }
        }

        SectionTitle("Layout & Motion")

        SettingSwitch(
            title = "Speech Support (Read Aloud)",
            checked = profile.speechEnabled,
            onCheckedChange = { onProfileChange(profile.copy(speechEnabled = it)) }
        )

        SectionTitle("Auditory Sanctuary")
        listOf("None", "Lo-fi", "Rain", "White Noise").forEach { sound ->
            ElevatedButton(
                onClick = { onProfileChange(profile.copy(audioSupportId = sound.lowercase())) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.elevatedButtonColors(
                    containerColor = if (profile.audioSupportId == sound.lowercase()) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                )
            ) {
                Text(sound, fontWeight = FontWeight.Bold)
            }
        }

        SettingSwitch(
            title = "Reduced movement",
            checked = profile.sensoryProfile.motion != "standard",
            onCheckedChange = { checked ->
                onProfileChange(
                    profile.copy(
                        sensoryProfile = profile.sensoryProfile.copy(motion = if (checked) "minimal" else "standard")
                    )
                )
            }
        )

        SettingSwitch(
            title = "Comfort spacing",
            checked = profile.sensoryProfile.readingComfort != "standard",
            onCheckedChange = { checked ->
                onProfileChange(
                    profile.copy(
                        sensoryProfile = profile.sensoryProfile.copy(readingComfort = if (checked) "wideSpacing" else "standard")
                    )
                )
            }
        )

        Card(shape = RoundedCornerShape(8.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Notification intensity", fontWeight = FontWeight.Bold)
                Slider(
                    value = profile.sensoryProfile.notificationIntensity.toFloat(),
                    onValueChange = {
                        onProfileChange(
                            profile.copy(
                                sensoryProfile = profile.sensoryProfile.copy(notificationIntensity = it.roundToInt())
                            )
                        )
                    },
                    valueRange = 0f..4f,
                    steps = 3
                )
                Text(profile.sensoryProfile.notificationIntensity.toString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun ThemeMatrixScreen(profile: NeuroProfile, onProfileChange: (NeuroProfile) -> Unit) {
    val selectedTheme = FirstEditionThemes.find(profile.launcherThemeId)
    val ageOptions = listOf(
        "not-set" to "Skip",
        "6-9" to "6–9",
        "10-13" to "10–13",
        "14-17" to "14–17",
        "18-24" to "18–24",
        "25-plus" to "25+"
    )

    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "FIRST EDITION",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
                Text("Choose your flow", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text(
                    "Any theme can be used at any age and changed later.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(selectedTheme.name)
        }

        OutlinedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Optional age guidance", fontWeight = FontWeight.Black)
                Text(
                    "Used only to suggest a starting theme. This selection stays on this device.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ageOptions.forEach { (id, label) ->
                        FilterChip(
                            selected = profile.ageGuidanceId == id,
                            onClick = {
                                val recommendation = FirstEditionThemes.recommend(id)
                                onProfileChange(profile.copy(ageGuidanceId = id, launcherThemeId = recommendation.id))
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        SectionTitle("Theme matrix")
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            maxItemsInEachRow = 2,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FirstEditionThemes.all.forEach { theme ->
                val isPurchased = profile.purchasedThemeIds.contains(theme.id)
                ThemeMatrixCard(
                    theme = theme,
                    selected = theme.id == profile.launcherThemeId,
                    isPurchased = isPurchased,
                    onSelect = {
                        if (isPurchased) {
                            onProfileChange(profile.copy(launcherThemeId = theme.id))
                        }
                    },
                    onBuy = {
                        if (profile.tokens >= theme.priceTokens) {
                            onProfileChange(profile.copy(
                                tokens = profile.tokens - theme.priceTokens,
                                purchasedThemeIds = profile.purchasedThemeIds + theme.id,
                                launcherThemeId = theme.id
                            ))
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = colorFromHex(selectedTheme.backgroundHex)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${selectedTheme.name} preview", fontWeight = FontWeight.Black, fontSize = 20.sp)
                Text(selectedTheme.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaletteDot(selectedTheme.backgroundHex)
                    PaletteDot(selectedTheme.primaryHex)
                    PaletteDot(selectedTheme.accentHex)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    repeat(selectedTheme.gridColumns.coerceAtMost(5)) {
                        Box(
                            Modifier
                                .weight(1f)
                                .height(if (profile.launcherIconScale == "large") 58.dp else 46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colorFromHex(selectedTheme.primaryHex).copy(alpha = 0.16f))
                        )
                    }
                }
            }
        }

        SectionTitle("Quick refinements")
        Text("These controls override the selected theme without changing its identity.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = profile.launcherIconScale == "standard",
                onClick = { onProfileChange(profile.copy(launcherIconScale = "standard")) },
                label = { Text("Standard icons") }
            )
            FilterChip(
                selected = profile.launcherIconScale == "large",
                onClick = { onProfileChange(profile.copy(launcherIconScale = "large")) },
                label = { Text("Large icons") }
            )
        }
        SettingSwitch(
            title = "Reduce launcher motion",
            checked = profile.launcherReducedMotion,
            onCheckedChange = { onProfileChange(profile.copy(launcherReducedMotion = it)) }
        )
        Text(
            "Contrast and reading comfort remain available in SensoryShield.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun ThemeMatrixCard(
    theme: LauncherTheme,
    selected: Boolean,
    isPurchased: Boolean,
    onSelect: () -> Unit,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        modifier = modifier
            .widthIn(min = 160.dp)
            .clickable(onClick = if (isPurchased) onSelect else onBuy),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (isPurchased) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colorFromHex(theme.backgroundHex))
                    .padding(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.86f)))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(theme.gridColumns.coerceAtMost(5)) {
                            val iconEmoji = when (theme.iconStyle) {
                                "nature" -> "🌿"
                                "space" -> "🪐"
                                "playful" -> "🎈"
                                "minimal" -> "▫️"
                                else -> ""
                            }
                            Box(
                                Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(8.dp)).background(colorFromHex(theme.primaryHex).copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (iconEmoji.isNotEmpty()) {
                                    Text(iconEmoji, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }

                if (!isPurchased) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                        Text("🔒", fontSize = 24.sp)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(theme.name, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                if (selected) {
                    Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black)
                } else if (!isPurchased) {
                    Text("${theme.priceTokens} ✧", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            Text("Suggested: ${theme.suggestedAges}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PaletteDot(theme.backgroundHex)
                PaletteDot(theme.primaryHex)
                PaletteDot(theme.accentHex)
            }
            Text(theme.description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 3)

            if (!isPurchased) {
                Button(
                    onClick = onBuy,
                    modifier = Modifier.fillMaxWidth().height(32.dp),
                    contentPadding = PaddingValues(0.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                ) {
                    Text("Unlock", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PaletteDot(hex: String) {
    Box(
        Modifier
            .size(14.dp)
            .clip(CircleShape)
            .background(colorFromHex(hex))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
    )
}

@Composable
fun ProfileScreen(
    profile: NeuroProfile,
    onProfileChange: (NeuroProfile) -> Unit,
    testerStatus: String? = null,
    onRedeemTesterCode: (String) -> String = { "" },
    storage: NeuroStoragePort? = null,
    onReloadFromBackup: () -> Unit = {}
) {
    val options = listOf(
        "task-initiation" to "Task initiation",
        "time-awareness" to "Time awareness",
        "reading-support" to "Reading support",
        "transition-support" to "Transition support"
    )
    var backupText by remember { mutableStateOf("") }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        TesterCodeCard(testerStatus = testerStatus, onRedeem = onRedeemTesterCode)

        SectionTitle("App Mode")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = profile.themeMode == mode,
                    onClick = { onProfileChange(profile.copy(themeMode = mode)) },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(mode.name)
                            if (mode == AppThemeMode.Kids && !profile.isPremium) Text("✨", fontSize = 10.sp)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SectionTitle("User Segment")
        val segments = listOf("College", "Professional", "High School", "Adaptive")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            segments.forEach { seg ->
                FilterChip(
                    selected = profile.studentSegment.equals(seg, ignoreCase = true),
                    onClick = { onProfileChange(profile.copy(studentSegment = seg)) },
                    label = { Text(seg, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SectionTitle("Focus needs")
        options.forEach { (value, label) ->
            FilterChip(
                selected = profile.focusNeeds.contains(value),
                onClick = {
                    val next = if (profile.focusNeeds.contains(value)) {
                        profile.focusNeeds - value
                    } else {
                        profile.focusNeeds + value
                    }
                    onProfileChange(profile.copy(focusNeeds = next))
                },
                label = { Text(label) },
                modifier = Modifier.height(52.dp)
            )
        }

        SectionTitle("Time support")
        listOf("light", "guided", "high").forEach { level ->
            ElevatedButton(
                onClick = { onProfileChange(profile.copy(timeSupportLevel = level)) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.elevatedButtonColors(
                    containerColor = if (profile.timeSupportLevel == level) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                )
            ) {
                Text(level, fontWeight = FontWeight.Bold)
            }
        }

        SectionTitle("Focus settings")
        SettingSwitch(
            title = "Filter distracting apps in Focus",
            checked = profile.filterAppsInFocus,
            onCheckedChange = { onProfileChange(profile.copy(filterAppsInFocus = it)) }
        )

        SettingSwitch(
            title = "Enable Text-to-Speech (Phonics)",
            checked = profile.speechEnabled,
            onCheckedChange = { onProfileChange(profile.copy(speechEnabled = it)) }
        )

        Text(
            text = "100% Offline-First: NeuroOS saves all progress locally on this device.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        if (storage != null) {
            OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Offline Backup & Restore", fontWeight = FontWeight.Black)
                    Text(
                        "Export your profile & tokens as text to move between devices with zero cloud account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                backupText = storage.exportBackupText()
                                backupStatus = if (backupText.isNotBlank()) "Backup ready below — copy & save anywhere." else "Export not supported on this build."
                            }
                        ) { Text("Export Backup") }
                        Button(
                            onClick = {
                                val ok = storage.importBackupText(backupText)
                                backupStatus = if (ok) {
                                    onReloadFromBackup()
                                    "Backup restored cleanly!"
                                } else {
                                    "Could not read that backup text."
                                }
                            },
                            enabled = backupText.isNotBlank()
                        ) { Text("Import Backup") }
                    }
                    if (backupText.isNotEmpty() || backupStatus != null) {
                        OutlinedTextField(
                            value = backupText,
                            onValueChange = { backupText = it },
                            label = { Text("Backup data") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 4
                        )
                    }
                    backupStatus?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        OutlinedCard(shape = RoundedCornerShape(8.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CalmAI Companion", fontWeight = FontWeight.Black)
                Text(
                    "The personal neuro-assistant is currently being calibrated for your profile. Stay tuned for V1.1!",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ReflectionScreen(session: FocusSession, onSave: (Reflection) -> Unit) {
    var easeScore by remember(session.id) { mutableFloatStateOf(session.reflection?.easeScore?.toFloat() ?: 3f) }
    var note by remember(session.id) { mutableStateOf(session.reflection?.note ?: "") }
    val checklist = userTestingChecklist()

    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        Card(shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Session reflection", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                Text("Ease score: ${easeScore.roundToInt()}", fontWeight = FontWeight.Bold)
                Slider(
                    value = easeScore,
                    onValueChange = { easeScore = it },
                    valueRange = 1f..5f,
                    steps = 3
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("What helped or got in the way?") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
                Button(
                    onClick = {
                        onSave(
                            Reflection(
                                easeScore = easeScore.roundToInt(),
                                note = note
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save reflection", fontWeight = FontWeight.Bold)
                }
            }
        }

        SectionTitle("User-test checks")
        checklist.forEach {
            OutlinedCard(shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                Text(it, modifier = Modifier.padding(14.dp))
            }
        }
    }
}

@Composable
fun PaywallScreen(
    onSubscribeMonthly: () -> Unit,
    onBuyLifetime: () -> Unit,
    onRestore: () -> Unit = {},
    onClose: () -> Unit,
    testerStatus: String? = null,
    onRedeemTesterCode: (String) -> String = { "" }
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("✨", fontSize = 64.sp)
            Text(
                text = "Unlock Everything",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Choose the plan that fits your life. No limits, pure focus.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(32.dp))

            PremiumFeatureRow("Full Kids Adventure Mode", "Every island and dopamine mini-game.")
            PremiumFeatureRow("All AI Insights", "Predictive data to prevent burnout.")
            PremiumFeatureRow("Complete Planner", "The full Energy-Aware weekly stack.")
            PremiumFeatureRow("Priority Guardian Link", "Priority video and screen sharing.")

            Spacer(Modifier.height(48.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onSubscribeMonthly,
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Monthly: $1.99 / month", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onBuyLifetime,
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Text("Lifetime: $15.00 (One-time)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }

            TextButton(onClick = onRestore) {
                Text("Already a premium member? Restore", style = MaterialTheme.typography.labelSmall)
            }

            Spacer(Modifier.height(16.dp))
            TesterCodeCard(testerStatus = testerStatus, onRedeem = onRedeemTesterCode)
        }

        IconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
        ) {
            Text("✕", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun TesterCodeCard(testerStatus: String?, onRedeem: (String) -> String) {
    var code by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Tester access", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(
                testerStatus ?: "Signed up to test NeuroOS? Paste your tester code (or tap the link in your email).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = code,
                onValueChange = { code = it; message = null },
                placeholder = { Text("NEURO1…", fontSize = 14.sp) },
                modifier = Modifier.fillMaxWidth().testTag("tester_code_field"),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )
            Button(
                onClick = { message = onRedeem(code); if (message?.startsWith("Tester access active") == true) code = "" },
                enabled = code.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) { Text("Redeem tester code", fontWeight = FontWeight.Bold) }
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        }
    }
}

@Composable
fun PremiumFeatureRow(title: String, desc: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("✅", color = MaterialTheme.colorScheme.primary)
        Column {
            Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun GuardianAiScreen(profile: NeuroProfile, energyLogs: List<EnergyEntry>, isPremium: Boolean, onGoPremium: () -> Unit) {
    val insights = remember(profile.tokens, energyLogs.size) {
        listOf(
            GuardianAiInsight(
                "Focus Pattern Detected",
                "Your child is earning 40% more tokens between 10 AM and 11 AM.",
                "Consider scheduling the hardest IEP tasks during this high-dopamine window.",
                "happy"
            ),
            GuardianAiInsight(
                "Energy Dip Warning",
                "Energy logs show a consistent drop after lunch (around 1:30 PM).",
                "Switch to low-stimulus activities or the 'Sensory Sanctuary' to prevent afternoon meltdowns.",
                "caution"
            ),
            GuardianAiInsight(
                "Social-Emotional Goal",
                "The 'Talk Board' was used 5 times today for 'Water' and 'Help'.",
                "Great progress in self-advocacy! Reward this with a special Dinosaur sticker tonight.",
                "happy"
            )
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle("AI Companion Insights")
        Text(
            "Neuro OS AI analyzes focus patterns, energy logs, and talk board usage 100% locally on your device to help you provide targeted support.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        insights.forEachIndexed { index, insight ->
            val isLocked = index > 0 && !isPremium
            AiInsightCard(insight, isLocked, onGoPremium)
        }

        OutlinedButton(
            onClick = { if (isPremium) { /* local report */ } else onGoPremium() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Generate Full Weekly IEP Progress Report" + if (!isPremium) " 🔒" else "")
        }
    }
}

@Composable
fun AiInsightCard(insight: GuardianAiInsight, isLocked: Boolean = false, onGoPremium: () -> Unit = {}) {
    val bgColor = when {
        isLocked -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
        insight.emotion == "happy" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
        insight.emotion == "caution" -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.2f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    }

    Card(
        modifier = Modifier.fillMaxWidth().clickable { if (isLocked) onGoPremium() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Box {
            Image(
                painter = painterResource(Res.drawable.neuro_feature_graphic),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().alpha(0.1f),
                contentScale = ContentScale.Crop
            )

            if (isLocked) {
                Column(Modifier.padding(20.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🔒 Premium Insight", fontWeight = FontWeight.Bold)
                    Text("Unlock predictive patterns with NeuroOS Premium", style = MaterialTheme.typography.labelSmall)
                }
            } else {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (insight.emotion == "happy") "✨" else "🔍", fontSize = 20.sp)
                        Text(insight.title, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(insight.summary, style = MaterialTheme.typography.bodyMedium)
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.Gray.copy(alpha = 0.2f)))
                    Text("AI Suggestion:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.Gray)
                    Text(insight.suggestion, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic)
                }
            }
        }
    }
}

/** Lightweight 100% offline animated neural-circuit graphic used on Desktop & Web (no MP4 needed). */
@Composable
fun AnimatedNeuroBanner(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "neuroBanner")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF070B18)),
        border = BorderStroke(1.dp, primary.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth().height(200.dp)
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = 0.16f), secondary.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = size.width * 0.55f
                    )
                )
                val nodes = List(8) { idx ->
                    val angle = idx * 0.785398f + pulse * 0.25f
                    val rx = size.width * 0.34f
                    val ry = size.height * 0.32f
                    Offset(cx + cos(angle) * rx, cy + sin(angle) * ry)
                }
                nodes.forEachIndexed { idx, a ->
                    val b = nodes[(idx + 1) % nodes.size]
                    val c = nodes[(idx + 3) % nodes.size]
                    drawLine(primary.copy(alpha = 0.35f), a, b, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(secondary.copy(alpha = 0.2f), a, c, strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(color = if (idx % 2 == 0) primary else tertiary, radius = 5.dp.toPx(), center = a)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NeuroOS", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = Color.White)
                Text("Offline-First Adaptive Operating System", style = MaterialTheme.typography.labelMedium, color = primary)
            }
        }
    }
}

@Composable
fun AboutScreen(bannerSlot: @Composable () -> Unit = { AnimatedNeuroBanner() }) {
    Column(verticalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle("The NeuroOS Mission")

        bannerSlot()

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.1f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("🦖 From the Founder", fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "“NeuroOS was built out of pure lived experience. It's just me—a solo neurodivergent founder—working alongside my own kids, niece, and nephew to design and test an operating system that truly meets the real-world needs of our community, one click at a time.\n\nMy dream is for NeuroOS to start on mobile, but eventually grow into a full computer operating system that redefines adaptive technology for everyone.”",
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = 24.sp
                )
            }
        }

        SectionTitle("Product Pillars")

        val pillars = listOf(
            "🛡️ SensoryShield™" to "A one-tap 'Emergency Sanctuary' that instantly activates grayscale, therapeutic brightness, and strict 'Dopamine-Free' filtering.",
            "🔍 Guardian AI™" to "Predictive analytics that identifies 'Dopamine Windows' and warns of 'Energy Dips' to preempt meltdowns.",
            "🔋 Energy-Aware Planner" to "The first scheduling tool that tracks 'Mental Battery Cost' instead of just hours.",
            "🏝️ Kids Adventure Mode" to "An immersive, child-safe environment locked behind a 'Parent Gate' that gamifies daily hygiene and focus goals.",
            "📞 Guardian Link™" to "Real-time video and screen-sharing support, allowing parents to 'Body Double' or assist from anywhere."
        )

        pillars.forEach { (title, desc) ->
            OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        SectionTitle("Investment Highlights")
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BulletPoint("Massive Market", "1 in 36 children diagnosed with ASD; 10% with ADHD.")
                BulletPoint("Privacy-First", "Safe-haven brand with local-only and peer-to-peer data.")
                BulletPoint("Scalability", "Built on Kotlin/Compose for Cross-Platform deployment.")
                BulletPoint("Freemium Model", "$1.99/mo or $15.00 Lifetime Unlock options.")
            }
        }

        Spacer(Modifier.height(40.dp))
    }
}
