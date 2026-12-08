package com.neuroos.app.planner

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neuroos.app.NeuroStoragePort
import com.neuroos.app.currentTimeMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToLong

private enum class PickySection(val emoji: String, val label: String) {
    Home("🏠", "Home"),
    Monthly("🗓️", "Monthly"),
    Weekly("📅", "Weekly"),
    Daily("☀️", "Daily"),
    Todos("📋", "To-Do's"),
    Goals("🎯", "Goals"),
    Trackers("📊", "Trackers"),
    Notes("📝", "Notes"),
    Stickers("🎨", "Stickers"),
    Style("⚙️", "Style")
}

private enum class PickyTrackerTab(val emoji: String, val label: String) {
    SelfCare("🌿", "Self-Care"),
    Mood("😊", "Mood"),
    Reading("📚", "Reading"),
    Budget("💰", "Budget"),
    Habits("✅", "Habits")
}

private fun formatMoney(amount: Double): String {
    val neg = amount < 0
    val totalCents = abs((amount * 100.0).roundToLong())
    val dollars = totalCents / 100
    val cents = (totalCents % 100).toString().padStart(2, '0')
    return "${if (neg) "-" else ""}$$dollars.$cents"
}

@Composable
fun PickyPlannerHost(
    storage: NeuroStoragePort,
    speak: (String) -> Unit,
    standaloneMode: Boolean = false,
    onExportBackup: ((String) -> String?)? = null,
    onImportBackup: (() -> String?)? = null,
    onVoiceConfigChanged: ((voiceId: String, speed: Float) -> Unit)? = null,
    onEarnSparkTokens: ((Int) -> Unit)? = null,
    customVoiceFolderHint: String? = null,
    windowOverlayActions: (@Composable RowScope.() -> Unit)? = null
) {
    var access by remember { mutableStateOf(storage.loadPickyAccess()) }
    var state by remember { mutableStateOf(PickyPlannerCodec.decodeState(storage.loadPickyStateRaw())) }
    var sharedTokens by remember {
        mutableStateOf(storage.loadSharedSparkTokens() ?: (450 + state.sparkTokensEarned))
    }
    var lastKnownRevision by remember { mutableStateOf(storage.pickyStorageRevision()) }
    var isCoverOpen by remember { mutableStateOf(false) }
    var currentSection by remember { mutableStateOf(PickySection.Home) }
    var activeTrackerTab by remember { mutableStateOf(PickyTrackerTab.SelfCare) }
    var showSmartDocDialog by remember { mutableStateOf(false) }
    var pendingSmartDoc by remember { mutableStateOf<PickyRawDocument?>(null) }
    var pendingInboxDocPath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.voiceId, state.voiceSpeed) {
        onVoiceConfigChanged?.invoke(state.voiceId, state.voiceSpeed)
    }

    // Automatic zero-account live sync across NeuroOS Desktop <-> Standalone P.I.C.K.Y. Planner
    LaunchedEffect(storage) {
        while (true) {
            delay(2000L)
            val rev = storage.pickyStorageRevision()
            if (rev > 0L && rev != lastKnownRevision) {
                lastKnownRevision = rev
                access = storage.loadPickyAccess()
                state = PickyPlannerCodec.decodeState(storage.loadPickyStateRaw())
                storage.loadSharedSparkTokens()?.let { sharedTokens = it }
            }
        }
    }

    // Opt-in local Desktop Inbox Folder watcher (only runs when user opts in & chooses a folder)
    LaunchedEffect(state.smartDocIntakeEnabled, state.smartDocInboxFolder, state.processedInboxDocs) {
        if (!state.smartDocIntakeEnabled || state.smartDocInboxFolder.isBlank() || !pickyPlatformSupportsDocImport()) {
            pendingInboxDocPath = null
            return@LaunchedEffect
        }
        while (true) {
            pendingInboxDocPath = pickyListUnprocessedInboxDocs(
                folderPath = state.smartDocInboxFolder,
                processedPaths = state.processedInboxDocs
            ).firstOrNull()
            delay(4000L)
        }
    }

    fun updateAccess(next: PickyPlannerAccess) {
        access = next
        storage.savePickyAccess(next)
        val rev = storage.pickyStorageRevision()
        if (rev > 0L) lastKnownRevision = rev
    }

    fun updateState(next: PickyPlannerState) {
        state = next
        storage.savePickyStateRaw(PickyPlannerCodec.encodeState(next))
        val rev = storage.pickyStorageRevision()
        if (rev > 0L) lastKnownRevision = rev
    }

    fun awardSparkTokens(delta: Int, baseState: PickyPlannerState) {
        if (delta <= 0) {
            updateState(baseState)
            return
        }
        val nextTokens = sharedTokens + delta
        sharedTokens = nextTokens
        storage.saveSharedSparkTokens(nextTokens)
        updateState(baseState.copy(sparkTokensEarned = baseState.sparkTokensEarned + delta))
        onEarnSparkTokens?.invoke(delta)
    }

    fun openDocIntake(doc: PickyRawDocument?) {
        pendingSmartDoc = doc
        showSmartDocDialog = true
    }

    val accent = PickyDefaults.findAccent(state.accentColorId)
    val monthOverrideCover = if (isCoverOpen) PickyDefaults.findCover(state.monthThemesByMonth[state.selectedMonthIndex]) else null
    val activeCover = monthOverrideCover ?: PickyDefaults.findCover(state.activeCoverId)
    val resolvedAccentHex = PickyDefaults.effectiveAccentHexForMonth(
        state = state,
        monthIndex = state.selectedMonthIndex,
        includeMonthOverride = isCoverOpen
    )
    val rawAccentMain = Color(resolvedAccentHex)
    val rawAccentLight = if (monthOverrideCover != null || state.customAccentHex != null) {
        lerp(rawAccentMain, Color.White, 0.80f)
    } else {
        Color(accent.lightHex)
    }
    val basePaperBg = when {
        state.darkMode -> Color(0xFF171D26)
        state.calmMode -> Color(0xFFF3EFE8)
        else -> Color(0xFFFAF7F2)
    }
    val rawPaperBg = if (state.harmonyPages) {
        if (state.darkMode) lerp(basePaperBg, rawAccentMain, 0.09f)
        else lerp(basePaperBg, rawAccentLight, if (state.calmMode) 0.16f else 0.26f)
    } else {
        basePaperBg
    }
    val baseCardBg = when {
        state.darkMode -> Color(0xFF212936)
        state.calmMode -> Color(0xFFF8F5EF)
        else -> Color(0xFFFFFFFF)
    }
    val rawCardBg = if (state.harmonyWidgets) {
        if (state.darkMode) lerp(baseCardBg, rawAccentMain, 0.12f)
        else lerp(baseCardBg, rawAccentLight, 0.15f)
    } else {
        baseCardBg
    }

    // Seamless animated theme transitions whenever cover, character, icon, or palette changes!
    val animDuration = if (state.calmMode) 520 else 360
    val accentMain by animateColorAsState(rawAccentMain, tween(animDuration), label = "accentMain")
    val accentLight by animateColorAsState(rawAccentLight, tween(animDuration), label = "accentLight")
    val paperBg by animateColorAsState(rawPaperBg, tween(animDuration), label = "paperBg")
    val cardBg by animateColorAsState(rawCardBg, tween(animDuration), label = "cardBg")
    val inkPrimary = if (state.darkMode) Color(0xFFF1F5F9) else Color(0xFF222831)
    val inkMuted = if (state.darkMode) Color(0xFFA0AEC0) else Color(0xFF5A6577)

    // Dedicated MaterialTheme synced to P.I.C.K.Y.'s light/dark paper mode so OutlinedTextField,
    // FilterChip, and Buttons always render with crisp high-contrast text (even inside dark NeuroOS).
    val pickyColorScheme = if (state.darkMode) {
        darkColorScheme(
            primary = accentMain,
            onPrimary = Color.White,
            secondary = accentLight,
            onSecondary = Color(0xFF171D26),
            background = paperBg,
            onBackground = inkPrimary,
            surface = paperBg,
            onSurface = inkPrimary,
            surfaceVariant = cardBg,
            onSurfaceVariant = inkMuted,
            outline = accentMain.copy(alpha = 0.55f),
            outlineVariant = accentMain.copy(alpha = 0.25f)
        )
    } else {
        lightColorScheme(
            primary = accentMain,
            onPrimary = Color.White,
            secondary = accentMain,
            onSecondary = Color.White,
            secondaryContainer = accentLight,
            onSecondaryContainer = inkPrimary,
            background = paperBg,
            onBackground = inkPrimary,
            surface = paperBg,
            onSurface = inkPrimary,
            surfaceVariant = cardBg,
            onSurfaceVariant = inkMuted,
            outline = accentMain.copy(alpha = 0.50f),
            outlineVariant = accentMain.copy(alpha = 0.25f)
        )
    }

    MaterialTheme(colorScheme = pickyColorScheme) {
        PickyDeskBackdrop(
            deskTheme = PickyDefaults.findDeskTheme(state.deskThemeId),
            accentMain = if (state.harmonyDesk) accentMain else Color(0xFF7A9E7E),
            accentLight = if (state.harmonyDesk) accentLight else Color(0xFFE8F0E9),
            activeCover = if (state.harmonyDesk) activeCover else null,
            darkMode = state.darkMode,
            calmMode = state.calmMode,
            modifier = Modifier.fillMaxSize()
        ) {
            if (!isCoverOpen || !access.isActive()) {
                PickyNotebookCover(
                    state = state,
                    access = access,
                    activeCover = activeCover,
                    accentMain = accentMain,
                    paperBg = paperBg,
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    standaloneMode = standaloneMode,
                    onUpdateState = ::updateState,
                    onStartTrial = {
                        val started = access.copy(trialStartedAtMillis = currentTimeMillis())
                        updateAccess(started)
                        isCoverOpen = true
                        speak("Welcome to P.I.C.K.Y. Planner! Your 14-day free trial has started.")
                    },
                    onOpenPlanner = {
                        isCoverOpen = true
                        speak("Opening P.I.C.K.Y. Planner")
                    },
                    onUnlockWithCode = { code ->
                        if (PickyUnlockCodes.isValid(code)) {
                            updateAccess(access.copy(isUnlocked = true, unlockCode = code.trim().uppercase()))
                            isCoverOpen = true
                            speak("P.I.C.K.Y. Planner unlocked!")
                            true
                        } else {
                            false
                        }
                    },
                    windowOverlayActions = windowOverlayActions,
                    speak = speak
                )
            } else {
                PickyNotebookWorkspace(
                    state = state,
                    access = access,
                    sharedTokens = sharedTokens,
                    pendingInboxDocPath = pendingInboxDocPath,
                    currentSection = currentSection,
                    activeTrackerTab = activeTrackerTab,
                    accentMain = accentMain,
                    accentLight = accentLight,
                    paperBg = paperBg,
                    cardBg = cardBg,
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    standaloneMode = standaloneMode,
                    onSelectSection = { currentSection = it },
                    onSelectTrackerTab = { activeTrackerTab = it },
                    onCloseCover = { isCoverOpen = false },
                    onUpdateState = ::updateState,
                    onUpdateAccess = ::updateAccess,
                    onAwardSparkTokens = ::awardSparkTokens,
                    onOpenDocIntake = ::openDocIntake,
                    onReviewInboxDoc = { path ->
                        val loaded = pickyReadDocumentFromPath(path)
                        if (loaded != null) {
                            openDocIntake(loaded)
                        } else {
                            updateState(state.copy(processedInboxDocs = state.processedInboxDocs + path))
                            pendingInboxDocPath = null
                        }
                    },
                    onDismissInboxDoc = { path ->
                        updateState(state.copy(processedInboxDocs = state.processedInboxDocs + path))
                        pendingInboxDocPath = null
                    },
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                    customVoiceFolderHint = customVoiceFolderHint,
                    windowOverlayActions = windowOverlayActions,
                    speak = speak
                )
            }

            if (showSmartDocDialog) {
                PickySmartDocIntakeDialog(
                    state = state,
                    initialDocument = pendingSmartDoc,
                    accentMain = accentMain,
                    paperBg = paperBg,
                    cardBg = cardBg,
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    onUpdateState = { next ->
                        val docPath = pendingSmartDoc?.sourcePath
                        val finalState = if (!docPath.isNullOrBlank()) {
                            next.copy(processedInboxDocs = next.processedInboxDocs + docPath)
                        } else {
                            next
                        }
                        if (!docPath.isNullOrBlank() && pendingInboxDocPath == docPath) {
                            pendingInboxDocPath = null
                        }
                        updateState(finalState)
                    },
                    onDismiss = {
                        showSmartDocDialog = false
                        pendingSmartDoc = null
                    },
                    speak = speak
                )
            }
        }
    }
}

/**
 * Full-bleed aesthetic studio desk backdrop powered by the user's chosen original Desk Theme
 * (Signature Studio, Warm Oak, Blush Terrazzo, Sage Linen, Cozy Kraft, or Starry Cosmos).
 */
@Composable
private fun PickyDeskBackdrop(
    deskTheme: PickyDeskTheme,
    accentMain: Color,
    accentLight: Color,
    activeCover: PickyMoodCover?,
    darkMode: Boolean,
    calmMode: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier) {
        PickyOriginalDeskSurface(
            deskTheme = deskTheme,
            accentMain = accentMain,
            accentLight = accentLight,
            activeCover = activeCover,
            darkMode = darkMode,
            calmMode = calmMode,
            modifier = Modifier.fillMaxSize()
        )
        content()
    }
}

@Composable
private fun PickyNotebookCover(
    state: PickyPlannerState,
    access: PickyPlannerAccess,
    activeCover: PickyMoodCover?,
    accentMain: Color,
    paperBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    standaloneMode: Boolean,
    onUpdateState: (PickyPlannerState) -> Unit,
    onStartTrial: () -> Unit,
    onOpenPlanner: () -> Unit,
    onUnlockWithCode: (String) -> Boolean,
    windowOverlayActions: (@Composable RowScope.() -> Unit)?,
    speak: (String) -> Unit
) {
    var showCodeBox by remember { mutableStateOf(false) }
    var showPersonalizeBox by remember { mutableStateOf(false) }
    var showCoverStudio by remember { mutableStateOf(false) }
    var showIconPicker by remember { mutableStateOf(false) }
    var codeInput by remember { mutableStateOf("") }
    var codeError by remember { mutableStateOf<String?>(null) }

    val latestState by rememberUpdatedState(state)
    val latestOnUpdate by rememberUpdatedState(onUpdateState)
    val latestSpeak by rememberUpdatedState(speak)

    // Enable effortless Drag & Drop of any photo directly onto the P.I.C.K.Y. window
    DisposableEffect(Unit) {
        if (pickyPlatformSupportsFileImport()) {
            pickyRegisterWindowImageDropHandler { droppedPath ->
                val imported = pickyImportCoverFromFilePath(droppedPath)
                if (imported != null) {
                    val (savedPath, palette) = imported
                    latestOnUpdate(
                        latestState.copy(
                            customCoverImagePath = savedPath,
                            customAccentHex = palette.accentHex,
                            customPaletteHexes = palette.swatchesHex
                        )
                    )
                    latestSpeak("Cover art updated and color palette extracted")
                }
            }
        }
        onDispose {
            if (pickyPlatformSupportsFileImport()) {
                pickyClearWindowImageDropHandler()
            }
        }
    }

    if (showCoverStudio) {
        PickyCoverArtStudioDialog(
            state = state,
            access = access,
            accentMain = accentMain,
            cardBg = paperBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onDismiss = { showCoverStudio = false },
            onUpdateState = onUpdateState,
            speak = speak
        )
    }

    if (showIconPicker) {
        PickyCoverIconPickerDialog(
            state = state,
            activeCover = activeCover,
            accentMain = accentMain,
            cardBg = paperBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onDismiss = { showIconPicker = false },
            onUpdateState = onUpdateState,
            speak = speak
        )
    }

    val now = currentTimeMillis()
    val remaining = access.remainingTrialDays(now)
    val isActive = access.isActive(now)
    val isExpired = access.isTrialExpired(now)

    val coverGradientStart = activeCover?.let { Color(it.startHex) } ?: accentMain
    val coverGradientEnd = activeCover?.let { Color(it.endHex) } ?: lerp(accentMain, Color(0xFF2B3A2E), 0.35f)
    val deskInk = if (state.darkMode) Color(0xFFE2E8F0) else Color(0xFF2E343B)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenW = maxWidth
        val screenH = maxHeight
        val isWideDesk = screenW >= 880.dp
        val isCompactHeight = screenH < 760.dp
        val isVeryShort = screenH < 640.dp
        var personalizeTab by remember { mutableStateOf("text") }
        var portraitDockTab by remember { mutableStateOf("covers") }

        val uploadedCoverBmp = remember(state.customCoverImagePath) {
            state.customCoverImagePath?.let { pickyLoadLocalImageBitmap(it) }
        }
        val effectiveCoverIcon = state.customCoverIcon ?: activeCover?.icon ?: "🌿"

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (isWideDesk) 20.dp else 10.dp,
                    vertical = if (isCompactHeight) 6.dp else 12.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // =========================================================================
            // TOP DESK BAR — Unique, Clean Action Placement (Zero Bottom-Bar Crowding!)
            // =========================================================================
            Row(
                modifier = Modifier.widthIn(max = 1140.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = paperBg.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, accentMain.copy(alpha = 0.3f)),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val activeDesk = PickyDefaults.findDeskTheme(state.deskThemeId)
                        Text(activeDesk.emoji, fontSize = 13.sp)
                        Text(
                            text = if (isWideDesk && standaloneMode) {
                                "Charity's 411 World • ${activeDesk.name} • ${activeCover?.name ?: "Signature"}"
                            } else {
                                "${activeCover?.name?.substringBefore(" •") ?: "P.I.C.K.Y."} • ${activeDesk.name}"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                // Sleek Top-Right Quick Action Pills (Cover Art, Swap Icon, Customize Mode, Light/Dark, Window Actions)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (showCoverStudio) accentMain else paperBg.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.38f)),
                        modifier = Modifier.clickable { showCoverStudio = true }
                    ) {
                        Text(
                            if (isWideDesk) "🖼️ Cover Art" else "🖼️ Art",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (showCoverStudio) Color.White else inkPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = if (showIconPicker) accentMain else paperBg.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.38f)),
                        modifier = Modifier.clickable { showIconPicker = true }
                    ) {
                        Text(
                            if (isWideDesk) "✨ Icon" else "✨",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (showIconPicker) Color.White else inkPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = if (showPersonalizeBox) accentMain else paperBg.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, accentMain.copy(alpha = if (showPersonalizeBox) 0.9f else 0.38f)),
                        modifier = Modifier.clickable { showPersonalizeBox = !showPersonalizeBox }
                    ) {
                        Text(
                            if (showPersonalizeBox) "✓ Done" else if (isWideDesk) "✏️ Customize" else "✏️ Edit",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (showPersonalizeBox) Color.White else inkPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = paperBg.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.38f)),
                        modifier = Modifier.clickable { onUpdateState(state.copy(darkMode = !state.darkMode)) }
                    ) {
                        Text(
                            if (state.darkMode) "☀️" else "🌙",
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    if (windowOverlayActions != null) {
                        windowOverlayActions()
                    }
                }
            }

            // =========================================================================
            // CENTERSTAGE — ALWAYS SIZED TO FIT VIEWPORT (ZERO VERTICAL SCROLL!)
            //   - Normal Mode: Floating Left Stationery Rail (wide) + Perfectly Scaled Closed Notebook
            //   - Customize Mode (Wide): Side-by-Side Live Notebook + 3-Tab Customizer Card
            //   - Customize Mode (Portrait/Narrow): Top Live Mini-Cover + Bottom 3-Tab Customizer Card
            // =========================================================================
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = if (isCompactHeight) 4.dp else 8.dp),
                contentAlignment = Alignment.Center
            ) {
                val centerW = maxWidth
                val centerH = maxHeight

                if (showPersonalizeBox && !isWideDesk) {
                    // -----------------------------------------------------------------
                    // PORTRAIT / VERTICAL CUSTOMIZATION MODE — ZERO VERTICAL SCROLLING!
                    // Top: Live Mini-Cover Preview | Bottom: Compact 3-Tab Customizer
                    // -----------------------------------------------------------------
                    val miniCoverH = (centerH * 0.30f).coerceIn(106.dp, 156.dp)
                    Column(
                        modifier = Modifier.fillMaxSize().widthIn(max = 560.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Live Horizontal Mini-Cover Preview
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = paperBg.copy(alpha = 0.94f),
                            shadowElevation = 10.dp,
                            border = BorderStroke(1.8.dp, coverGradientEnd.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth().height(miniCoverH)
                        ) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                // Mini Spiral Spine
                                Column(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .fillMaxHeight()
                                        .background(Brush.verticalGradient(listOf(coverGradientStart, coverGradientEnd)))
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    repeat(5) {
                                        Box(
                                            Modifier
                                                .width(12.dp)
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(Color.White.copy(alpha = 0.85f))
                                        )
                                    }
                                }

                                // Mini Cover Art / Clickable Icon Preview
                                Box(
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .width(miniCoverH * 0.85f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.5.dp, accentMain.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (uploadedCoverBmp != null || activeCover?.drawableKey != null) showCoverStudio = true
                                            else showIconPicker = true
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        uploadedCoverBmp != null -> Image(
                                            bitmap = uploadedCoverBmp,
                                            contentDescription = "Custom Cover Art",
                                            contentScale = ContentScale.Crop,
                                            alignment = Alignment.TopCenter,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        activeCover != null && activeCover.drawableKey != null -> PickyCoverBannerGraphic(
                                            cover = activeCover,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        activeCover != null -> {
                                            PickyOriginalCoverArtwork(cover = activeCover, modifier = Modifier.fillMaxSize())
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.30f))
                                                    .border(1.5.dp, Color.White, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                PickyCoverIconContent(
                                                    iconValue = effectiveCoverIcon,
                                                    harmonizeAccent = if (state.harmonyStickers) accentMain else null,
                                                    emojiSizeSp = 22f,
                                                    vectorSizeDp = 30f
                                                )
                                            }
                                        }
                                        else -> PickyCoverIconContent(
                                            iconValue = effectiveCoverIcon,
                                            harmonizeAccent = if (state.harmonyStickers) accentMain else null,
                                            emojiSizeSp = 24f,
                                            vectorSizeDp = 34f
                                        )
                                    }
                                }

                                // Live Bookplate, Title, Subtitle + Open Button
                                Column(
                                    modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 10.dp, top = 8.dp, bottom = 8.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        if (state.ownerName.isNotBlank()) {
                                            Text(
                                                "✦ Belongs to ${state.ownerName.trim()}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = accentMain,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            state.coverTitle.ifBlank { "P.I.C.K.Y." },
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Black,
                                            color = inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            state.coverSubtitle.ifBlank { "Personalize It. Change It. Keep it You." },
                                            fontSize = 10.5.sp,
                                            fontStyle = FontStyle.Italic,
                                            color = inkMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            color = accentMain.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.clickable { showIconPicker = true }
                                        ) {
                                            Text("✨ Icon", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accentMain, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                        }
                                        if (isActive) {
                                            Surface(
                                                color = accentMain,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.clickable(onClick = onOpenPlanner)
                                            ) {
                                                Text("Open →", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Compact Zero-Scroll 3-Tab Customizer Card
                        PickyCoverCustomizerPanel(
                            state = state,
                            activeTab = personalizeTab,
                            accentMain = accentMain,
                            paperBg = paperBg,
                            inkPrimary = inkPrimary,
                            inkMuted = inkMuted,
                            isActive = isActive,
                            onSelectTab = { personalizeTab = it },
                            onOpenCoverStudio = { showCoverStudio = true },
                            onOpenIconPicker = { showIconPicker = true },
                            onDone = { showPersonalizeBox = false },
                            onUpdateState = onUpdateState,
                            speak = speak,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                    }
                } else {
                    // -----------------------------------------------------------------
                    // WIDE / NORMAL CLOSED NOTEBOOK (with Left Floating Swatch Rail on Wide
                    // OR Side-by-Side Live Customizer Panel when Customize Mode is Active!)
                    // -----------------------------------------------------------------
                    // Keep a crisp, vertical hardcover notebook proportion (~0.75 aspect ratio) so it never looks squished/stretched on wide monitors
                    val idealBookW = (centerH * 0.76f).coerceIn(340.dp, 450.dp)
                    val notebookW = when {
                        showPersonalizeBox && isWideDesk -> minOf(idealBookW, (centerW * 0.46f).coerceIn(340.dp, 440.dp))
                        isWideDesk -> minOf(idealBookW, (centerW * 0.56f).coerceIn(360.dp, 450.dp))
                        else -> centerW.coerceAtMost(440.dp)
                    }
                    val bannerH: Dp = when {
                        activeCover?.isCharacterPortrait == true -> (centerH * 0.27f).coerceIn(96.dp, 188.dp)
                        uploadedCoverBmp != null || activeCover?.drawableKey != null -> (centerH * 0.24f).coerceIn(88.dp, 166.dp)
                        else -> (centerH * 0.21f).coerceIn(76.dp, 134.dp)
                    }
                    val coverTitleSp = when {
                        centerH < 460.dp -> 22.sp
                        centerH < 560.dp -> 26.sp
                        isWideDesk && !showPersonalizeBox -> 34.sp
                        else -> 28.sp
                    }
                    val showQuote = centerH >= 500.dp
                    val showFeatureChips = centerH >= 540.dp && !showCodeBox
                    val compactPlatePadV = if (centerH < 540.dp) 10.dp else if (centerH < 640.dp) 14.dp else 20.dp
                    val compactSpacing = if (centerH < 540.dp) 5.dp else if (centerH < 640.dp) 7.dp else 10.dp

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(if (isWideDesk) 18.dp else 8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // UNIQUE PLACEMENT: Floating Left Stationery Clip Rail (Colors + Desk Surfaces) on Wide Desk!
                        if (isWideDesk && !showPersonalizeBox && centerW >= 780.dp) {
                            Surface(
                                color = paperBg.copy(alpha = 0.80f),
                                shape = RoundedCornerShape(24.dp),
                                shadowElevation = 8.dp,
                                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.32f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Text("🎨", fontSize = 11.sp)
                                    PickyDefaults.accentColors.forEach { ac ->
                                        val selected = state.accentColorId == ac.id && state.customAccentHex == null
                                        Box(
                                            modifier = Modifier
                                                .size(if (selected) 22.dp else 19.dp)
                                                .clip(CircleShape)
                                                .background(Color(ac.mainHex))
                                                .border(if (selected) 2.2.dp else 1.dp, if (selected) inkPrimary else Color.White.copy(alpha = 0.8f), CircleShape)
                                                .clickable {
                                                    onUpdateState(state.copy(accentColorId = ac.id, customAccentHex = null))
                                                    speak("${ac.name} theme")
                                                }
                                        )
                                    }
                                    HorizontalDivider(modifier = Modifier.width(20.dp), color = accentMain.copy(alpha = 0.3f))
                                    Text("🪵", fontSize = 11.sp)
                                    PickyDefaults.deskThemes.forEach { desk ->
                                        val selected = state.deskThemeId == desk.id
                                        val unlocked = !desk.isPro || isActive
                                        Surface(
                                            color = if (selected) Color(desk.previewEndHex) else Color(desk.previewStartHex).copy(alpha = 0.72f),
                                            shape = CircleShape,
                                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) inkPrimary else Color.White.copy(alpha = 0.75f)),
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clickable {
                                                    if (unlocked) {
                                                        onUpdateState(state.copy(deskThemeId = desk.id))
                                                        speak("${desk.name} desk")
                                                    } else {
                                                        speak("Start trial or unlock to use ${desk.name}")
                                                    }
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(if (unlocked) desk.emoji else "🔒", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Closed Spiral Notebook + 12 Protruding Month Tabs (Sized to Fit Viewport Height!)
                        Row(
                            modifier = Modifier
                                .width(notebookW)
                                .heightIn(max = centerH)
                                .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .shadow(
                                        elevation = 22.dp,
                                        shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 22.dp, bottomEnd = 22.dp),
                                        ambientColor = Color.Black.copy(alpha = 0.35f),
                                        spotColor = Color.Black.copy(alpha = 0.45f)
                                    )
                                    .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 22.dp, bottomEnd = 22.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                lerp(paperBg, coverGradientStart, if (state.darkMode) 0.16f else 0.18f),
                                                paperBg,
                                                lerp(paperBg, coverGradientEnd, if (state.darkMode) 0.22f else 0.14f)
                                            )
                                        )
                                    )
                                    .border(
                                        BorderStroke(2.dp, coverGradientEnd.copy(alpha = 0.55f)),
                                        RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 22.dp, bottomEnd = 22.dp)
                                    )
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                                    // Metallic Twin-Wire Spiral Spine
                                    Column(
                                        modifier = Modifier
                                            .width(if (isWideDesk) 40.dp else 32.dp)
                                            .fillMaxHeight()
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        lerp(coverGradientEnd, Color.Black, 0.25f),
                                                        coverGradientStart.copy(alpha = 0.92f),
                                                        coverGradientEnd.copy(alpha = 0.82f)
                                                    )
                                                )
                                            )
                                            .padding(vertical = 14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        repeat(9) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(if (isWideDesk) 18.dp else 14.dp)
                                                        .height(6.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(
                                                            Brush.verticalGradient(
                                                                listOf(Color(0xFFF8FAFC), Color(0xFFB8C0CC), Color(0xFF64748B))
                                                            )
                                                        )
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xFF1E293B).copy(alpha = 0.55f))
                                                        .border(1.2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                                )
                                            }
                                        }
                                    }

                                    // Embossed Hardcover Front Plate
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(if (isCompactHeight) 10.dp else 14.dp)
                                    ) {
                                        // Subtle elastic closure strap along the right side of the closed cover
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .width(10.dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(accentMain.copy(alpha = 0.22f))
                                        )

                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(16.dp),
                                            color = paperBg.copy(alpha = 0.90f),
                                            border = BorderStroke(1.5.dp, accentMain.copy(alpha = 0.45f))
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = if (isWideDesk) 20.dp else 14.dp, vertical = compactPlatePadV),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(compactSpacing)
                                            ) {
                                                // Status Pill
                                                Surface(
                                                    color = accentMain.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(50),
                                                    border = BorderStroke(1.dp, accentMain.copy(alpha = 0.5f))
                                                ) {
                                                    val statusText = when {
                                                        access.isUnlocked -> "✦ UNLOCKED • ALL-IN-ONE EDITION"
                                                        isActive -> "✦ 14-DAY FREE TRIAL • $remaining DAYS LEFT"
                                                        isExpired -> "🔒 TRIAL ENDED • ENTER PASS TO UNLOCK"
                                                        else -> "✦ 14-DAY FREE TRIAL • 100% OFFLINE"
                                                    }
                                                    Text(
                                                        text = statusText,
                                                        color = accentMain,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        letterSpacing = 0.6.sp,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                                    )
                                                }

                                                // Uploaded Custom Cover Art OR Head-Safe Single-Character / Group Cover OR Clickable Icon Cover
                                                when {
                                                    uploadedCoverBmp != null -> {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(bannerH)
                                                                .clip(RoundedCornerShape(13.dp))
                                                                .border(2.dp, accentMain.copy(alpha = 0.5f), RoundedCornerShape(13.dp))
                                                                .clickable { showCoverStudio = true }
                                                        ) {
                                                            Image(
                                                                bitmap = uploadedCoverBmp,
                                                                contentDescription = "Custom Cover Art",
                                                                contentScale = ContentScale.Crop,
                                                                alignment = Alignment.TopCenter,
                                                                modifier = Modifier.fillMaxSize()
                                                            )
                                                            Surface(
                                                                color = Color.Black.copy(alpha = 0.48f),
                                                                shape = RoundedCornerShape(8.dp),
                                                                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                                                            ) {
                                                                Text("✎ Change Art", fontSize = 9.sp, color = Color.White, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                                                            }
                                                        }
                                                    }
                                                    activeCover != null && activeCover.drawableKey != null -> {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(bannerH)
                                                                .clip(RoundedCornerShape(13.dp))
                                                                .border(2.dp, accentMain.copy(alpha = 0.5f), RoundedCornerShape(13.dp))
                                                                .clickable { showCoverStudio = true }
                                                        ) {
                                                            PickyCoverBannerGraphic(
                                                                cover = activeCover,
                                                                modifier = Modifier.fillMaxSize()
                                                            )
                                                            Surface(
                                                                color = Color.Black.copy(alpha = 0.50f),
                                                                shape = RoundedCornerShape(8.dp),
                                                                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                                                            ) {
                                                                Text(
                                                                    activeCover.credit,
                                                                    fontSize = 9.sp,
                                                                    color = Color.White,
                                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                    activeCover != null -> {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(bannerH)
                                                                .clip(RoundedCornerShape(13.dp))
                                                                .border(2.dp, accentMain.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            PickyOriginalCoverArtwork(cover = activeCover, modifier = Modifier.fillMaxSize())
                                                            val medalDp = (bannerH * 0.58f).coerceIn(52.dp, 70.dp)
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(medalDp)
                                                                        .shadow(5.dp, CircleShape)
                                                                        .clip(CircleShape)
                                                                        .background(Color.White.copy(alpha = 0.28f))
                                                                        .border(2.dp, Color.White.copy(alpha = 0.90f), CircleShape)
                                                                        .clickable { showIconPicker = true },
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    PickyCoverIconContent(
                                                                        iconValue = effectiveCoverIcon,
                                                                        harmonizeAccent = if (state.harmonyStickers) accentMain else null,
                                                                        emojiSizeSp = if (medalDp < 60.dp) 24f else 30f,
                                                                        vectorSizeDp = if (medalDp < 60.dp) 36f else 44f
                                                                    )
                                                                }
                                                                Surface(
                                                                    color = accentMain,
                                                                    shape = CircleShape,
                                                                    border = BorderStroke(1.5.dp, Color.White),
                                                                    modifier = Modifier
                                                                        .align(Alignment.BottomEnd)
                                                                        .size(20.dp)
                                                                        .clickable { showIconPicker = true }
                                                                ) {
                                                                    Box(contentAlignment = Alignment.Center) {
                                                                        Text("✎", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                                                    }
                                                                }
                                                            }
                                                            Surface(
                                                                color = Color.Black.copy(alpha = 0.36f),
                                                                shape = RoundedCornerShape(8.dp),
                                                                modifier = Modifier
                                                                    .align(Alignment.BottomEnd)
                                                                    .padding(5.dp)
                                                                    .clickable { showIconPicker = true }
                                                            ) {
                                                                Text(
                                                                    "Tap icon ✨",
                                                                    fontSize = 8.5.sp,
                                                                    color = Color.White,
                                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                    else -> {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(68.dp)
                                                                .shadow(6.dp, CircleShape)
                                                                .clip(CircleShape)
                                                                .background(Brush.linearGradient(listOf(coverGradientStart, coverGradientEnd)))
                                                                .border(2.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                                                                .clickable { showIconPicker = true },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            PickyCoverIconContent(
                                                                iconValue = effectiveCoverIcon,
                                                                harmonizeAccent = if (state.harmonyStickers) accentMain else null,
                                                                emojiSizeSp = 30f,
                                                                vectorSizeDp = 42f
                                                            )
                                                        }
                                                    }
                                                }

                                                if (state.ownerName.isNotBlank()) {
                                                    Surface(
                                                        color = accentMain.copy(alpha = 0.14f),
                                                        shape = RoundedCornerShape(50),
                                                        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.4f))
                                                    ) {
                                                        Text(
                                                            text = "✦ Belongs to ${state.ownerName.trim()}",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = accentMain,
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }

                                                Text(
                                                    text = state.coverTitle.ifBlank { "P.I.C.K.Y." },
                                                    fontSize = coverTitleSp,
                                                    fontWeight = FontWeight.Black,
                                                    color = inkPrimary,
                                                    letterSpacing = 2.4.sp,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "2026 ALL-IN-ONE PLANNER",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = accentMain,
                                                    letterSpacing = 1.8.sp
                                                )
                                                Text(
                                                    text = state.coverSubtitle.ifBlank { "Personalize It. Change It. Keep it You." },
                                                    fontSize = 13.sp,
                                                    fontStyle = FontStyle.Italic,
                                                    color = inkMuted,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )

                                                if (showQuote && activeCover != null) {
                                                    Surface(
                                                        color = coverGradientStart.copy(alpha = 0.16f),
                                                        shape = RoundedCornerShape(9.dp)
                                                    ) {
                                                        Text(
                                                            text = "“${activeCover.quote}”",
                                                            fontSize = 11.sp,
                                                            fontStyle = FontStyle.Italic,
                                                            color = inkPrimary.copy(alpha = 0.88f),
                                                            textAlign = TextAlign.Center,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }

                                                if (showFeatureChips) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                                                    ) {
                                                        listOf("Calendar", "To-Do's", "Goals", "Trackers", "Notes", "Stickers").forEach { chip ->
                                                            Surface(
                                                                color = accentMain.copy(alpha = 0.13f),
                                                                shape = RoundedCornerShape(8.dp),
                                                                border = BorderStroke(0.8.dp, accentMain.copy(alpha = 0.25f))
                                                            ) {
                                                                Text(
                                                                    "• $chip",
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = inkPrimary,
                                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                val ctaH = if (isVeryShort) 42.dp else 46.dp
                                                when {
                                                    isActive -> {
                                                        Button(
                                                            onClick = onOpenPlanner,
                                                            colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                                                            shape = RoundedCornerShape(13.dp),
                                                            modifier = Modifier.fillMaxWidth().height(ctaH)
                                                        ) {
                                                            Text("Open My Planner →", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                                        }
                                                    }
                                                    !access.hasStartedTrial() -> {
                                                        Button(
                                                            onClick = onStartTrial,
                                                            colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                                                            shape = RoundedCornerShape(13.dp),
                                                            modifier = Modifier.fillMaxWidth().height(ctaH)
                                                        ) {
                                                            Text("Start 14-Day Free Trial →", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                                        }
                                                    }
                                                    else -> {
                                                        Button(
                                                            onClick = { showCodeBox = !showCodeBox },
                                                            colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                                                            shape = RoundedCornerShape(13.dp),
                                                            modifier = Modifier.fillMaxWidth().height(ctaH)
                                                        ) {
                                                            Text("Unlock P.I.C.K.Y. Planner", fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }

                                                if (!access.isUnlocked && !showCodeBox) {
                                                    Text(
                                                        "Have a P.I.C.K.Y. Unlock / Pilot Pass?",
                                                        color = accentMain,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.clickable { showCodeBox = true }
                                                    )
                                                }

                                                if (showCodeBox && !access.isUnlocked) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        OutlinedTextField(
                                                            value = codeInput,
                                                            onValueChange = {
                                                                codeInput = it
                                                                codeError = null
                                                            },
                                                            placeholder = { Text("PICKY-PILOT-2026", fontSize = 11.sp) },
                                                            singleLine = true,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Button(
                                                            onClick = {
                                                                if (!onUnlockWithCode(codeInput)) {
                                                                    codeError = "Invalid pass"
                                                                }
                                                            },
                                                            colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White)
                                                        ) {
                                                            Text("Apply", fontSize = 11.sp)
                                                        }
                                                    }
                                                    if (codeError != null) {
                                                        Text(codeError!!, color = Color(0xFFE53935), fontSize = 11.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Protruding 12 Pastel Month Tabs sticking out from the right edge of the closed planner
                            Column(
                                modifier = Modifier
                                    .width(if (isWideDesk) 36.dp else 28.dp)
                                    .fillMaxHeight()
                                    .padding(vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                PickyDefaults.monthTabs.forEach { tab ->
                                    val isSelected = tab.index == state.selectedMonthIndex
                                    val tabTheme = PickyDefaults.findCover(state.monthThemesByMonth[tab.index])
                                    val tabBgColor = tabTheme?.let { Color(it.paletteHexes.firstOrNull() ?: it.startHex) } ?: Color(tab.bgHex)
                                    val tabLum = 0.299f * tabBgColor.red + 0.587f * tabBgColor.green + 0.114f * tabBgColor.blue
                                    val tabTextColor = if (tabTheme != null) {
                                        if (tabLum > 0.62f) Color(0xFF1F2937) else Color.White
                                    } else {
                                        Color(tab.textHex)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .shadow(if (isSelected) 4.dp else 1.dp, RoundedCornerShape(topEnd = 7.dp, bottomEnd = 7.dp))
                                            .clip(RoundedCornerShape(topEnd = 7.dp, bottomEnd = 7.dp))
                                            .background(
                                                if (tabTheme != null) {
                                                    Brush.horizontalGradient(listOf(Color(tabTheme.startHex), Color(tabTheme.endHex)))
                                                } else {
                                                    Brush.horizontalGradient(listOf(tabBgColor, tabBgColor))
                                                }
                                            )
                                            .clickable {
                                                onUpdateState(state.copy(selectedMonthIndex = tab.index))
                                                if (isActive) onOpenPlanner()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            tab.shortName,
                                            fontSize = 8.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                            color = tabTextColor
                                        )
                                    }
                                }
                            }
                        }

                        // WIDE SIDE-BY-SIDE CUSTOMIZATION PANEL (Zero Vertical Scroll!)
                        if (showPersonalizeBox && isWideDesk) {
                            PickyCoverCustomizerPanel(
                                state = state,
                                activeTab = personalizeTab,
                                accentMain = accentMain,
                                paperBg = paperBg,
                                inkPrimary = inkPrimary,
                                inkMuted = inkMuted,
                                isActive = isActive,
                                onSelectTab = { personalizeTab = it },
                                onOpenCoverStudio = { showCoverStudio = true },
                                onOpenIconPicker = { showIconPicker = true },
                                onDone = { showPersonalizeBox = false },
                                onUpdateState = onUpdateState,
                                speak = speak,
                                modifier = Modifier
                                    .width((centerW * 0.44f).coerceIn(340.dp, 460.dp))
                                    .heightIn(max = centerH)
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // BOTTOM COMPACT DOCK — CLEAN, UNCLUTTERED, FITS 100% ON EVERY SCREEN
            // =========================================================================
            if (!showPersonalizeBox) {
                Surface(
                    color = paperBg.copy(alpha = 0.84f),
                    shape = RoundedCornerShape(50),
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, accentMain.copy(alpha = 0.35f)),
                    modifier = Modifier.widthIn(max = screenW - 16.dp)
                ) {
                    if (isWideDesk) {
                        // Wide Desktop: Clean Cover & Character Quick-Switcher Bar (Colors & Desks live in Left Stationery Rail!)
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text("Covers:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = deskInk.copy(alpha = 0.82f))
                            PickyDefaults.moodCovers.filterNot { it.isCharacterPortrait }.forEach { cover ->
                                val selected = state.activeCoverId == cover.id && state.customCoverImagePath == null
                                val unlocked = !cover.isPro || isActive
                                Surface(
                                    color = if (selected) Color(cover.startHex) else Color.Transparent,
                                    shape = CircleShape,
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Color.White else accentMain.copy(alpha = 0.3f)),
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clickable {
                                            if (unlocked) {
                                                onUpdateState(
                                                    state.copy(
                                                        activeCoverId = cover.id,
                                                        customCoverImagePath = null,
                                                        customAccentHex = cover.paletteHexes.firstOrNull(),
                                                        customPaletteHexes = cover.paletteHexes
                                                    )
                                                )
                                                speak(cover.name)
                                            } else {
                                                speak("Start trial or unlock to use ${cover.name}")
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(if (unlocked) cover.icon else "🔒", fontSize = 12.sp)
                                    }
                                }
                            }
                            Box(Modifier.width(1.dp).height(16.dp).background(accentMain.copy(alpha = 0.3f)))
                            Surface(
                                color = accentMain.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.clickable { showCoverStudio = true }
                            ) {
                                Text(
                                    "✨ 411 Cast & Photos →",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentMain,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    } else {
                        // Portrait / Narrow: Clean Segmented 1-Row Quick Dock ([✨ | 🎨 | 🪵] + matching swatches!)
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("covers" to "✨", "colors" to "🎨", "desks" to "🪵").forEach { (id, icon) ->
                                val active = portraitDockTab == id
                                Surface(
                                    color = if (active) accentMain else accentMain.copy(alpha = 0.12f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(26.dp).clickable { portraitDockTab = id }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(icon, fontSize = 11.sp)
                                    }
                                }
                            }
                            Box(Modifier.width(1.dp).height(16.dp).background(accentMain.copy(alpha = 0.3f)))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                when (portraitDockTab) {
                                    "colors" -> {
                                        PickyDefaults.accentColors.forEach { ac ->
                                            val selected = state.accentColorId == ac.id && state.customAccentHex == null
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(ac.mainHex))
                                                    .border(if (selected) 2.2.dp else 1.dp, if (selected) inkPrimary else Color.White, CircleShape)
                                                    .clickable {
                                                        onUpdateState(state.copy(accentColorId = ac.id, customAccentHex = null))
                                                        speak("${ac.name} theme")
                                                    }
                                            )
                                        }
                                    }
                                    "desks" -> {
                                        PickyDefaults.deskThemes.forEach { desk ->
                                            val selected = state.deskThemeId == desk.id
                                            val unlocked = !desk.isPro || isActive
                                            Surface(
                                                color = if (selected) Color(desk.previewEndHex) else Color(desk.previewStartHex).copy(alpha = 0.72f),
                                                shape = CircleShape,
                                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) inkPrimary else Color.White),
                                                modifier = Modifier.size(25.dp).clickable {
                                                    if (unlocked) {
                                                        onUpdateState(state.copy(deskThemeId = desk.id))
                                                        speak("${desk.name} desk")
                                                    }
                                                }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(if (unlocked) desk.emoji else "🔒", fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                    else -> {
                                        PickyDefaults.moodCovers.filterNot { it.isCharacterPortrait }.forEach { cover ->
                                            val selected = state.activeCoverId == cover.id && state.customCoverImagePath == null
                                            val unlocked = !cover.isPro || isActive
                                            Surface(
                                                color = if (selected) Color(cover.startHex) else Color.Transparent,
                                                shape = CircleShape,
                                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Color.White else accentMain.copy(alpha = 0.3f)),
                                                modifier = Modifier.size(25.dp).clickable {
                                                    if (unlocked) {
                                                        onUpdateState(
                                                            state.copy(
                                                                activeCoverId = cover.id,
                                                                customCoverImagePath = null,
                                                                customAccentHex = cover.paletteHexes.firstOrNull(),
                                                                customPaletteHexes = cover.paletteHexes
                                                            )
                                                        )
                                                        speak(cover.name)
                                                    }
                                                }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(if (unlocked) cover.icon else "🔒", fontSize = 11.5.sp)
                                                }
                                            }
                                        }
                                        Surface(
                                            color = accentMain.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.clickable { showCoverStudio = true }
                                        ) {
                                            Text("+ Cast", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accentMain, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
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
 * Zero-Scroll 3-Tab Cover & AIO Customizer Panel:
 * Adapts smoothly as a Side-by-Side card on Landscape/Desktop OR a Split Bottom Panel in Portrait/Vertical mode!
 * Every tab fits cleanly without requiring up-and-down scrolling.
 */
@Composable
private fun PickyCoverCustomizerPanel(
    state: PickyPlannerState,
    activeTab: String,
    accentMain: Color,
    paperBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    isActive: Boolean,
    onSelectTab: (String) -> Unit,
    onOpenCoverStudio: () -> Unit,
    onOpenIconPicker: () -> Unit,
    onDone: () -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var statusTip by remember { mutableStateOf<String?>(null) }

    Surface(
        color = paperBg.copy(alpha = 0.95f),
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 12.dp,
        border = BorderStroke(1.5.dp, accentMain.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header + 3 Zero-Scroll Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(
                        "text" to "✏️ Text",
                        "colors" to "🎨 Colors & AIO",
                        "art" to "🖼️ Art & Desk"
                    ).forEach { (id, label) ->
                        val selected = activeTab == id
                        Surface(
                            color = if (selected) accentMain else accentMain.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable { onSelectTab(id) }
                        ) {
                            Text(
                                label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else inkPrimary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Surface(
                    color = accentMain,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.clickable(onClick = onDone)
                ) {
                    Text(
                        "Done ✓",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (statusTip != null) {
                Text(statusTip!!, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = accentMain, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            when (activeTab) {
                "text" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = state.ownerName,
                            onValueChange = { onUpdateState(state.copy(ownerName = it)) },
                            label = { Text("Your Name (Bookplate)", fontSize = 11.sp) },
                            placeholder = { Text("e.g. Charity", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = state.coverTitle,
                            onValueChange = { onUpdateState(state.copy(coverTitle = it)) },
                            label = { Text("Cover Title", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = state.coverSubtitle,
                            onValueChange = { onUpdateState(state.copy(coverSubtitle = it)) },
                            label = { Text("Subtitle / Motto", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                "colors" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // AIO Aesthetic Harmony Bar (Pages, Widgets, Stickers, Desk)
                        PickyAioHarmonyControlBar(
                            state = state,
                            accentMain = accentMain,
                            inkPrimary = inkPrimary,
                            inkMuted = inkMuted,
                            compact = true,
                            onUpdateState = onUpdateState
                        )

                        // Preset Accent Colors
                        Text("Base Planner Theme", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = inkMuted)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PickyDefaults.accentColors.forEach { ac ->
                                val selected = state.accentColorId == ac.id && state.customAccentHex == null
                                Surface(
                                    color = Color(ac.mainHex).copy(alpha = if (selected) 0.25f else 0.10f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Color(ac.mainHex) else Color(ac.mainHex).copy(alpha = 0.35f)),
                                    modifier = Modifier.clickable {
                                        onUpdateState(state.copy(accentColorId = ac.id, customAccentHex = null))
                                        speak("${ac.name} theme")
                                    }
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(Modifier.size(14.dp).clip(CircleShape).background(Color(ac.mainHex)))
                                        Text(ac.name, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = inkPrimary)
                                    }
                                }
                            }
                        }

                        // Extracted Custom Swatches (if active cover/image has palette swatches)
                        if (state.customPaletteHexes.isNotEmpty()) {
                            Text("Extracted Cover Swatches (tap to customize)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = inkMuted)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                state.customPaletteHexes.forEach { hex ->
                                    val chosen = state.customAccentHex == hex
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color(hex))
                                            .border(if (chosen) 2.5.dp else 1.dp, if (chosen) inkPrimary else Color.White, CircleShape)
                                            .clickable {
                                                onUpdateState(state.copy(customAccentHex = hex))
                                                statusTip = "Applied swatch ${pickyHexLabel(hex)}"
                                            }
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Quick Art & Icon Buttons
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = accentMain,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).clickable(onClick = onOpenCoverStudio)
                            ) {
                                Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text("🖼️ Cover & Cast Studio", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                            Surface(
                                color = accentMain.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.4f)),
                                modifier = Modifier.weight(1f).clickable(onClick = onOpenIconPicker)
                            ) {
                                Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text("✨ Swap Cover Icon", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentMain)
                                }
                            }
                        }

                        if (pickyPlatformSupportsFileImport()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    color = accentMain.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).clickable {
                                        scope.launch {
                                            val pasted = withContext(Dispatchers.Default) { pickyPasteCoverImageFromClipboard() }
                                            if (pasted != null) {
                                                onUpdateState(
                                                    state.copy(
                                                        customCoverImagePath = pasted.first,
                                                        customAccentHex = pasted.second.accentHex,
                                                        customPaletteHexes = pasted.second.swatchesHex
                                                    )
                                                )
                                                statusTip = "✓ Pasted photo & extracted palette!"
                                            } else {
                                                statusTip = "Copy an image first, then tap Paste!"
                                            }
                                        }
                                    }
                                ) {
                                    Box(Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                        Text("📋 Paste Copied Photo", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = inkPrimary)
                                    }
                                }
                                Surface(
                                    color = accentMain.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).clickable {
                                        scope.launch {
                                            val picked = withContext(Dispatchers.Default) { pickyPickAndImportCoverImage() }
                                            if (picked != null) {
                                                onUpdateState(
                                                    state.copy(
                                                        customCoverImagePath = picked.first,
                                                        customAccentHex = picked.second.accentHex,
                                                        customPaletteHexes = picked.second.swatchesHex
                                                    )
                                                )
                                                statusTip = "✓ Applied photo & extracted palette!"
                                            }
                                        }
                                    }
                                ) {
                                    Box(Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                        Text("📂 Browse Pictures", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = inkPrimary)
                                    }
                                }
                            }
                        }

                        // Desk Surface Selector
                        Text("Desk Surface", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = inkMuted)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PickyDefaults.deskThemes.forEach { desk ->
                                val selected = state.deskThemeId == desk.id
                                val unlocked = !desk.isPro || isActive
                                Surface(
                                    color = if (selected) Color(desk.previewEndHex) else Color(desk.previewStartHex).copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) inkPrimary else accentMain.copy(alpha = 0.25f)),
                                    modifier = Modifier.clickable {
                                        if (unlocked) {
                                            onUpdateState(state.copy(deskThemeId = desk.id))
                                            speak("${desk.name} desk")
                                        } else {
                                            statusTip = "🔒 ${desk.name} unlocks with Pro/Trial"
                                        }
                                    }
                                ) {
                                    Text(
                                        "${if (unlocked) desk.emoji else "🔒"} ${desk.name}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else inkPrimary,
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
}

@Composable
private fun PickyNotebookWorkspace(
    state: PickyPlannerState,
    access: PickyPlannerAccess,
    sharedTokens: Int,
    pendingInboxDocPath: String?,
    currentSection: PickySection,
    activeTrackerTab: PickyTrackerTab,
    accentMain: Color,
    accentLight: Color,
    paperBg: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    standaloneMode: Boolean,
    onSelectSection: (PickySection) -> Unit,
    onSelectTrackerTab: (PickyTrackerTab) -> Unit,
    onCloseCover: () -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    onUpdateAccess: (PickyPlannerAccess) -> Unit,
    onAwardSparkTokens: (Int, PickyPlannerState) -> Unit,
    onOpenDocIntake: (PickyRawDocument?) -> Unit,
    onReviewInboxDoc: (String) -> Unit,
    onDismissInboxDoc: (String) -> Unit,
    onExportBackup: ((String) -> String?)?,
    onImportBackup: (() -> String?)?,
    customVoiceFolderHint: String?,
    windowOverlayActions: (@Composable RowScope.() -> Unit)?,
    speak: (String) -> Unit
) {
    val effectiveCoverId = state.monthThemesByMonth[state.selectedMonthIndex] ?: state.activeCoverId
    val activeCover = PickyDefaults.findCover(effectiveCoverId)
    val selectedMonth = PickyDefaults.monthTabs.getOrElse(state.selectedMonthIndex) { PickyDefaults.monthTabs.first() }
    var selectedDayOfMonth by remember { mutableStateOf(6) }
    var selectedWeekIndex by remember(state.selectedMonthIndex) { mutableStateOf(0) }
    var drawTool by remember { mutableStateOf<PickyDrawTool?>(null) }
    var activeInkHex by remember { mutableStateOf(PickyDefaults.inkColors.first().first) }
    var copiedDecor by remember { mutableStateOf<PickyCopiedDecor?>(null) }

    val visibleSections = remember(state.tabOrder, state.hiddenTabs) {
        val byName = PickySection.entries.associateBy { it.name }
        PickyDefaults.visibleTabNames(state.tabOrder, state.hiddenTabs).mapNotNull { byName[it] }
    }
    LaunchedEffect(visibleSections, currentSection) {
        if (currentSection !in visibleSections) {
            onSelectSection(PickySection.Home)
        }
    }

    val clampedDay = selectedDayOfMonth.coerceIn(1, PickyCalendar2026.daysInMonth(selectedMonth.index))
    val activePageKey = when (currentSection) {
        PickySection.Monthly -> "monthly_2026_${selectedMonth.index}"
        PickySection.Weekly -> "weekly_${PickyCalendar2026.weekKey(selectedMonth.index, selectedWeekIndex)}"
        PickySection.Daily -> "daily_${PickyCalendar2026.dateKey(selectedMonth.index, clampedDay)}"
        PickySection.Notes -> "notes_board"
        else -> "section_${currentSection.name}_${selectedMonth.index}"
    }

    fun placeDecorOnActivePage(decor: PickyCopiedDecor) {
        val existingOnPage = state.pageStickers.count { it.pageKey == activePageKey }
        val offsetStep = (existingOnPage % 5) * 0.06f
        val placed = PickyPageSticker(
            id = "pgs_${currentTimeMillis()}",
            pageKey = activePageKey,
            kind = decor.kind,
            value = decor.value,
            label = decor.label,
            xFrac = (0.64f - offsetStep).coerceIn(0.10f, 0.80f),
            yFrac = (0.14f + offsetStep).coerceIn(0.10f, 0.76f),
            scale = 1.0f,
            rotationDeg = if (decor.kind == "washi") -4f else 0f
        )
        onUpdateState(state.copy(pageStickers = state.pageStickers + placed))
        speak("Pasted ${decor.label}")
    }

    fun openDailyFor(day: Int) {
        selectedDayOfMonth = day.coerceIn(1, PickyCalendar2026.daysInMonth(selectedMonth.index))
        onSelectSection(PickySection.Daily)
    }

    fun stepDayBy(delta: Int) {
        val (nextMonth, nextDay) = PickyCalendar2026.stepDay(selectedMonth.index, clampedDay, delta)
        if (nextMonth != state.selectedMonthIndex) {
            onUpdateState(state.copy(selectedMonthIndex = nextMonth))
        }
        selectedDayOfMonth = nextDay
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideSpread = maxWidth >= 860.dp

        if (isWideSpread) {
            // =========================================================================
            // IMMERSIVE FULL-MONITOR 2-PAGE OPEN-BOOK SPREAD (Desktop / Tablet / Web)
            // =========================================================================
            val binderCoverColor = lerp(accentMain, if (state.darkMode) Color(0xFF0B111A) else Color(0xFF3E4A40), 0.36f)
            val pageDotColor = if (state.darkMode) Color.White.copy(alpha = 0.045f) else accentMain.copy(alpha = 0.12f)
            val isFullTwoPageSheet = currentSection == PickySection.Monthly ||
                currentSection == PickySection.Weekly ||
                currentSection == PickySection.Daily

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 1280.dp)
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 12.dp)
            ) {
                // Top Protruding Binder Divider Tabs + Utility Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 52.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        visibleSections.forEach { sec ->
                            val active = sec == currentSection
                            Surface(
                                color = if (active) paperBg else lerp(accentLight, paperBg, if (state.darkMode) 0.1f else 0.45f).copy(alpha = if (state.darkMode) 0.25f else 0.92f),
                                shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                                shadowElevation = if (active) 4.dp else 1.dp,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) accentMain.copy(alpha = 0.55f) else accentMain.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.clickable {
                                    onSelectSection(sec)
                                    speak(sec.label)
                                }
                            ) {
                                Text(
                                    text = "${sec.emoji} ${sec.label}",
                                    color = if (active) accentMain else inkPrimary.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    modifier = Modifier.padding(
                                        horizontal = 13.dp,
                                        vertical = if (active) 9.dp else 7.dp
                                    )
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(10.dp))

                    // Compact floating status + Spark Tokens + Opt-in Doc + Cover + Window pills
                    Row(
                        modifier = Modifier.padding(bottom = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = paperBg.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.45f))
                        ) {
                            Text(
                                "✧ $sharedTokens",
                                color = accentMain,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        if (state.smartDocIntakeEnabled) {
                            Surface(
                                color = accentMain.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.45f)),
                                modifier = Modifier.clickable { onOpenDocIntake(null) }
                            ) {
                                Text(
                                    "📄 Doc",
                                    color = accentMain,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                        val badgeLabel = if (access.isUnlocked) "✦ Unlocked" else "${access.remainingTrialDays()}d trial"
                        Surface(
                            color = paperBg.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.4f))
                        ) {
                            Text(
                                badgeLabel,
                                color = accentMain,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            color = accentMain,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable(onClick = onCloseCover)
                        ) {
                            Text(
                                "📕 Close Cover",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                            )
                        }
                        if (windowOverlayActions != null) {
                            windowOverlayActions()
                        }
                    }
                }

                // Opt-in Inbox Folder pending document banner (only appears when user opted in & a new file arrives)
                if (pendingInboxDocPath != null) {
                    Box(modifier = Modifier.fillMaxWidth().padding(end = 48.dp, bottom = 4.dp)) {
                        PickyInboxPendingBanner(
                            pendingDocPath = pendingInboxDocPath,
                            accentMain = accentMain,
                            inkPrimary = inkPrimary,
                            inkMuted = inkMuted,
                            onReview = { onReviewInboxDoc(pendingInboxDocPath) },
                            onDismiss = { onDismissInboxDoc(pendingInboxDocPath) }
                        )
                    }
                }

                // Creative Studio Bar: Paper Style, Pen/Highlighter Drawing, and 1-tap Sticker Paste
                Box(modifier = Modifier.fillMaxWidth().padding(end = 48.dp)) {
                    PickyStudioToolbar(
                        state = state,
                        activePageKey = activePageKey,
                        drawTool = drawTool,
                        activeInkHex = activeInkHex,
                        copiedDecor = copiedDecor,
                        accentMain = accentMain,
                        cardBg = cardBg,
                        inkPrimary = inkPrimary,
                        inkMuted = inkMuted,
                        onSelectDrawTool = { drawTool = it },
                        onSelectInkHex = { activeInkHex = it },
                        onPasteCopiedDecor = { copiedDecor?.let(::placeDecorOnActivePage) },
                        onOpenCollections = {
                            drawTool = null
                            onSelectSection(PickySection.Stickers)
                        },
                        onUpdateState = onUpdateState,
                        speak = speak
                    )
                }

                // Live Sheet Customizer Toolbar when Weekly Spread is open
                if (currentSection == PickySection.Weekly) {
                    Box(modifier = Modifier.fillMaxWidth().padding(end = 48.dp)) {
                        PickyWeeklyCustomizerBar(
                            state = state,
                            monthTab = selectedMonth,
                            weekIndex = selectedWeekIndex,
                            accentMain = accentMain,
                            cardBg = cardBg,
                            inkPrimary = inkPrimary,
                            inkMuted = inkMuted,
                            onChangeWeek = { selectedWeekIndex = it },
                            onUpdateState = onUpdateState
                        )
                    }
                }

                // Main Open Hardcover Book Spread + Right-Edge Vertical Month Tabs
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    // Hardcover Leather/Linen Open Binder Frame
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .shadow(
                                elevation = 20.dp,
                                shape = RoundedCornerShape(18.dp),
                                ambientColor = Color.Black.copy(alpha = 0.35f),
                                spotColor = Color.Black.copy(alpha = 0.42f)
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .background(binderCoverColor)
                            .padding(8.dp)
                    ) {
                        // Two Side-by-Side Paper Pages + Center Spiral Spine
                        Row(modifier = Modifier.fillMaxSize()) {
                            // LEFT PAGE: Full Left Half of Monthly/Weekly/Daily Spread OR Companion Dashboard
                            Box(
                                modifier = Modifier
                                    .weight(if (isFullTwoPageSheet) 1.0f else 0.88f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
                                    .background(paperBg)
                            ) {
                                PickyPagePaperPattern(paperStyle = state.paperStyle, lineColor = pageDotColor)

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(start = 20.dp, end = 22.dp, top = 18.dp, bottom = 18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    when (currentSection) {
                                        PickySection.Monthly -> PickyMonthlyLeftSpread(
                                            state = state,
                                            monthTab = selectedMonth,
                                            selectedDay = clampedDay,
                                            accentMain = accentMain,
                                            accentLight = accentLight,
                                            cardBg = cardBg,
                                            inkPrimary = inkPrimary,
                                            inkMuted = inkMuted,
                                            onSelectDay = { selectedDayOfMonth = it },
                                            onOpenDaily = ::openDailyFor,
                                            onUpdateState = onUpdateState,
                                            speak = speak
                                        )
                                        PickySection.Weekly -> PickyWeeklyLeftSpread(
                                            state = state,
                                            monthTab = selectedMonth,
                                            weekIndex = selectedWeekIndex,
                                            accentMain = accentMain,
                                            accentLight = accentLight,
                                            cardBg = cardBg,
                                            inkPrimary = inkPrimary,
                                            inkMuted = inkMuted,
                                            onOpenDaily = ::openDailyFor,
                                            onUpdateState = onUpdateState,
                                            speak = speak
                                        )
                                        PickySection.Daily -> PickyDailyLeftSpread(
                                            state = state,
                                            monthTab = selectedMonth,
                                            selectedDay = clampedDay,
                                            accentMain = accentMain,
                                            cardBg = cardBg,
                                            inkPrimary = inkPrimary,
                                            inkMuted = inkMuted,
                                            onStepDay = ::stepDayBy,
                                            onUpdateState = onUpdateState
                                        )
                                        else -> PickySpreadLeftCompanionPage(
                                            state = state,
                                            selectedMonth = selectedMonth,
                                            selectedDay = clampedDay,
                                            activeCover = activeCover,
                                            accentMain = accentMain,
                                            accentLight = accentLight,
                                            cardBg = cardBg,
                                            inkPrimary = inkPrimary,
                                            inkMuted = inkMuted,
                                            onSelectDay = { selectedDayOfMonth = it },
                                            onOpenDaily = ::openDailyFor,
                                            onSelectSection = onSelectSection,
                                            onUpdateState = onUpdateState,
                                            onAwardSparkTokens = onAwardSparkTokens,
                                            speak = speak
                                        )
                                    }
                                }

                                // Soft inner spine crease shadow on right edge of left page
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .width(22.dp)
                                        .fillMaxHeight()
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color.Transparent, Color.Black.copy(alpha = if (state.darkMode) 0.32f else 0.11f))
                                            )
                                        )
                                )
                            }

                            // CENTER METALLIC TWIN-WIRE SPIRAL BINDING
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .fillMaxHeight()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.22f),
                                                binderCoverColor,
                                                Color.Black.copy(alpha = 0.22f)
                                            )
                                        )
                                    )
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(vertical = 22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    repeat(14) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF1E293B).copy(alpha = 0.65f))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFF64748B))
                                                        )
                                                    )
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF1E293B).copy(alpha = 0.65f))
                                            )
                                        }
                                    }
                                }
                            }

                            // RIGHT PAGE: Full Right Half of Monthly/Weekly/Daily Spread OR Active Section Workspace
                            Box(
                                modifier = Modifier
                                    .weight(if (isFullTwoPageSheet) 1.08f else 1.26f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
                                    .background(paperBg)
                            ) {
                                PickyPagePaperPattern(paperStyle = state.paperStyle, lineColor = pageDotColor)

                                // Soft inner spine crease shadow on left edge of right page
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .width(22.dp)
                                        .fillMaxHeight()
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color.Black.copy(alpha = if (state.darkMode) 0.32f else 0.11f), Color.Transparent)
                                            )
                                        )
                                )

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(start = 26.dp, end = 22.dp, top = 18.dp, bottom = 22.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    // Crisp Page Running Header
                                    val wdShortHeader = PickyCalendar2026.weekdayShort(selectedMonth.index, clampedDay)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(currentSection.emoji, fontSize = 20.sp)
                                            Text(
                                                text = "${currentSection.label} • $wdShortHeader, ${selectedMonth.fullName} $clampedDay, 2026",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Black,
                                                color = inkPrimary
                                            )
                                        }
                                        val monthThemeBadge = PickyDefaults.findCover(state.monthThemesByMonth[selectedMonth.index])
                                        if (monthThemeBadge != null) {
                                            Surface(
                                                color = accentMain.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(50),
                                                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.35f)),
                                                modifier = Modifier.clickable { onSelectSection(PickySection.Monthly) }
                                            ) {
                                                Text(
                                                    text = "${monthThemeBadge.icon} ${monthThemeBadge.name}",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accentMain,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "P.I.C.K.Y. Planner",
                                                fontSize = 11.sp,
                                                fontStyle = FontStyle.Italic,
                                                color = inkMuted
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = accentMain.copy(alpha = 0.22f))

                                    when (currentSection) {
                                        PickySection.Monthly -> PickyMonthlyRightSpread(
                                            state = state,
                                            monthTab = selectedMonth,
                                            selectedDay = clampedDay,
                                            accentMain = accentMain,
                                            accentLight = accentLight,
                                            cardBg = cardBg,
                                            inkPrimary = inkPrimary,
                                            inkMuted = inkMuted,
                                            onSelectDay = { selectedDayOfMonth = it },
                                            onOpenDaily = ::openDailyFor
                                        )
                                        PickySection.Weekly -> PickyWeeklyRightSpread(
                                            state = state,
                                            monthTab = selectedMonth,
                                            weekIndex = selectedWeekIndex,
                                            accentMain = accentMain,
                                            cardBg = cardBg,
                                            inkPrimary = inkPrimary,
                                            inkMuted = inkMuted,
                                            onOpenDaily = ::openDailyFor,
                                            onUpdateState = onUpdateState,
                                            speak = speak
                                        )
                                        PickySection.Daily -> PickyDailyRightSpread(
                                            state = state,
                                            monthTab = selectedMonth,
                                            selectedDay = clampedDay,
                                            accentMain = accentMain,
                                            accentLight = accentLight,
                                            cardBg = cardBg,
                                            inkPrimary = inkPrimary,
                                            inkMuted = inkMuted,
                                            onUpdateState = onUpdateState,
                                            speak = speak
                                        )
                                        else -> PickyActiveSectionContent(
                                            currentSection = currentSection,
                                            state = state,
                                            access = access,
                                            selectedMonth = selectedMonth,
                                            selectedDay = clampedDay,
                                            selectedWeekIndex = selectedWeekIndex,
                                            activeTrackerTab = activeTrackerTab,
                                            accentMain = accentMain,
                                            accentLight = accentLight,
                                            cardBg = cardBg,
                                            inkPrimary = inkPrimary,
                                            inkMuted = inkMuted,
                                            standaloneMode = standaloneMode,
                                            onSelectDay = { selectedDayOfMonth = it },
                                            onChangeWeek = { selectedWeekIndex = it },
                                            onOpenDaily = ::openDailyFor,
                                            onStepDay = ::stepDayBy,
                                            onSelectSection = onSelectSection,
                                            onSelectTrackerTab = onSelectTrackerTab,
                                            onUpdateState = onUpdateState,
                                            onUpdateAccess = onUpdateAccess,
                                            onAwardSparkTokens = onAwardSparkTokens,
                                            onOpenDocIntake = onOpenDocIntake,
                                            onExportBackup = onExportBackup,
                                            onImportBackup = onImportBackup,
                                            customVoiceFolderHint = customVoiceFolderHint,
                                            activePageKey = activePageKey,
                                            copiedDecor = copiedDecor,
                                            onCopyDecor = { copiedDecor = it },
                                            onPlaceDecorOnPage = ::placeDecorOnActivePage,
                                            speak = speak
                                        )
                                    }
                                }

                                // Interactive On-Page Draggable Stickers, Washi Tape & Freehand Ink Overlay
                                PickyDecorAndInkOverlay(
                                    state = state,
                                    pageKey = activePageKey,
                                    drawTool = drawTool,
                                    activeInkHex = activeInkHex,
                                    accentMain = accentMain,
                                    cardBg = cardBg,
                                    inkPrimary = inkPrimary,
                                    onUpdateState = onUpdateState
                                )
                            }
                        }
                    }

                    // RIGHT-EDGE PROTRUDING 12 PASTEL MONTH TABS (Jan–Dec)
                    Column(
                        modifier = Modifier
                            .width(46.dp)
                            .fillMaxHeight()
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        PickyDefaults.monthTabs.forEach { m ->
                            val selected = m.index == state.selectedMonthIndex
                            val tabTheme = PickyDefaults.findCover(state.monthThemesByMonth[m.index])
                            val tabPrimary = tabTheme?.let { Color(it.paletteHexes.firstOrNull() ?: it.startHex) } ?: Color(m.bgHex)
                            val tabLum = 0.299f * tabPrimary.red + 0.587f * tabPrimary.green + 0.114f * tabPrimary.blue
                            val tabTextColor = if (tabTheme != null) {
                                if (tabLum > 0.62f) Color(0xFF1F2937) else Color.White
                            } else {
                                Color(m.textHex)
                            }
                            val tabAlpha = if (selected) 1f else 0.84f
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(end = if (selected) 0.dp else 5.dp)
                                    .shadow(if (selected) 5.dp else 1.dp, RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                                    .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                                    .background(
                                        if (tabTheme != null) {
                                            Brush.horizontalGradient(
                                                listOf(Color(tabTheme.startHex).copy(alpha = tabAlpha), Color(tabTheme.endHex).copy(alpha = tabAlpha))
                                            )
                                        } else {
                                            Brush.horizontalGradient(
                                                listOf(Color(m.bgHex).copy(alpha = tabAlpha), Color(m.bgHex).copy(alpha = tabAlpha))
                                            )
                                        }
                                    )
                                    .border(
                                        width = if (selected) 2.dp else if (tabTheme != null) 1.dp else 0.dp,
                                        color = if (selected) tabTextColor else if (tabTheme != null) Color.White.copy(alpha = 0.45f) else Color.Transparent,
                                        shape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp)
                                    )
                                    .clickable {
                                        onUpdateState(state.copy(selectedMonthIndex = m.index))
                                        selectedDayOfMonth = 1
                                        speak(if (tabTheme != null) "${m.fullName}, ${tabTheme.name} theme" else m.fullName)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = m.shortName,
                                    color = tabTextColor,
                                    fontSize = if (selected) 11.sp else 10.sp,
                                    fontWeight = if (selected) FontWeight.Black else FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            }
        } else {
            // =========================================================================
            // COMPACT SINGLE-PAGE MODE (Portrait Phones & Narrow Windows — Slim Chrome!)
            // =========================================================================
            var showCompactTools by remember { mutableStateOf(false) }
            val toolsVisible = showCompactTools || drawTool != null || copiedDecor != null

            Surface(
                modifier = Modifier.fillMaxSize().padding(4.dp),
                shape = RoundedCornerShape(16.dp),
                color = paperBg,
                border = BorderStroke(1.5.dp, accentMain.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    val bannerBrush = if (activeCover != null) {
                        Brush.horizontalGradient(listOf(Color(activeCover.startHex), Color(activeCover.endHex)))
                    } else {
                        Brush.horizontalGradient(listOf(accentMain, accentMain.copy(alpha = 0.78f)))
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bannerBrush)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                PickyCoverIconContent(
                                    iconValue = state.customCoverIcon ?: activeCover?.icon ?: "🌿",
                                    harmonizeAccent = null,
                                    emojiSizeSp = 17f,
                                    vectorSizeDp = 22f
                                )
                                val brandPrefix = state.ownerName.trim().takeIf { it.isNotEmpty() }
                                    ?: state.coverTitle.ifBlank { "P.I.C.K.Y." }
                                Text(
                                    text = "$brandPrefix • ${selectedMonth.shortName}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.24f),
                                    shape = RoundedCornerShape(9.dp)
                                ) {
                                    Text(
                                        "✧ $sharedTokens",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                                if (state.smartDocIntakeEnabled) {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.24f),
                                        shape = RoundedCornerShape(9.dp),
                                        modifier = Modifier.clickable { onOpenDocIntake(null) }
                                    ) {
                                        Text(
                                            "📄",
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Surface(
                                    color = if (toolsVisible) Color.White else Color.Black.copy(alpha = 0.24f),
                                    shape = RoundedCornerShape(9.dp),
                                    modifier = Modifier.clickable { showCompactTools = !showCompactTools }
                                ) {
                                    Text(
                                        "🎨 Tools",
                                        color = if (toolsVisible) accentMain else Color.White,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = Color.White.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(9.dp),
                                    modifier = Modifier.clickable(onClick = onCloseCover)
                                ) {
                                    Text(
                                        "📕 Cover",
                                        color = Color.White,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Slim Pastel Month Tabs Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (state.darkMode) Color(0xFF121720) else Color(0xFFF0EBE3))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PickyDefaults.monthTabs.forEach { m ->
                            val selected = m.index == state.selectedMonthIndex
                            val tabTheme = PickyDefaults.findCover(state.monthThemesByMonth[m.index])
                            val tabColor = tabTheme?.let { Color(it.paletteHexes.firstOrNull() ?: it.startHex) } ?: Color(m.bgHex)
                            val tabLum = 0.299f * tabColor.red + 0.587f * tabColor.green + 0.114f * tabColor.blue
                            val tabTextColor = if (tabTheme != null) {
                                if (tabLum > 0.62f) Color(0xFF1F2937) else Color.White
                            } else {
                                Color(m.textHex)
                            }
                            Surface(
                                color = tabColor.copy(alpha = if (selected) 1f else 0.72f),
                                shape = RoundedCornerShape(7.dp),
                                border = if (selected) BorderStroke(1.5.dp, tabTextColor) else null,
                                modifier = Modifier.clickable {
                                    onUpdateState(state.copy(selectedMonthIndex = m.index))
                                    selectedDayOfMonth = 1
                                }
                            ) {
                                Text(
                                    text = if (tabTheme != null) "${tabTheme.icon} ${m.shortName}" else m.shortName,
                                    color = tabTextColor,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Slim Section Navigation Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        visibleSections.forEach { sec ->
                            val active = sec == currentSection
                            Surface(
                                color = if (active) accentMain else cardBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (active) accentMain else accentMain.copy(alpha = 0.3f)),
                                modifier = Modifier.clickable { onSelectSection(sec) }
                            ) {
                                Text(
                                    text = "${sec.emoji} ${sec.label}",
                                    color = if (active) Color.White else inkPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = accentMain.copy(alpha = 0.2f))

                    if (toolsVisible) {
                        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp)) {
                            PickyStudioToolbar(
                                state = state,
                                activePageKey = activePageKey,
                                drawTool = drawTool,
                                activeInkHex = activeInkHex,
                                copiedDecor = copiedDecor,
                                accentMain = accentMain,
                                cardBg = cardBg,
                                inkPrimary = inkPrimary,
                                inkMuted = inkMuted,
                                onSelectDrawTool = { drawTool = it },
                                onSelectInkHex = { activeInkHex = it },
                                onPasteCopiedDecor = { copiedDecor?.let(::placeDecorOnActivePage) },
                                onOpenCollections = {
                                    drawTool = null
                                    onSelectSection(PickySection.Stickers)
                                },
                                onUpdateState = onUpdateState,
                                speak = speak
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        PickyPagePaperPattern(
                            paperStyle = state.paperStyle,
                            lineColor = if (state.darkMode) Color.White.copy(alpha = 0.045f) else accentMain.copy(alpha = 0.12f)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (pendingInboxDocPath != null) {
                                PickyInboxPendingBanner(
                                    pendingDocPath = pendingInboxDocPath,
                                    accentMain = accentMain,
                                    inkPrimary = inkPrimary,
                                    inkMuted = inkMuted,
                                    onReview = { onReviewInboxDoc(pendingInboxDocPath) },
                                    onDismiss = { onDismissInboxDoc(pendingInboxDocPath) }
                                )
                            }
                            PickyActiveSectionContent(
                                currentSection = currentSection,
                                state = state,
                                access = access,
                                selectedMonth = selectedMonth,
                                selectedDay = clampedDay,
                                selectedWeekIndex = selectedWeekIndex,
                                activeTrackerTab = activeTrackerTab,
                                accentMain = accentMain,
                                accentLight = accentLight,
                                cardBg = cardBg,
                                inkPrimary = inkPrimary,
                                inkMuted = inkMuted,
                                standaloneMode = standaloneMode,
                                onSelectDay = { selectedDayOfMonth = it },
                                onChangeWeek = { selectedWeekIndex = it },
                                onOpenDaily = ::openDailyFor,
                                onStepDay = ::stepDayBy,
                                onSelectSection = onSelectSection,
                                onSelectTrackerTab = onSelectTrackerTab,
                                onUpdateState = onUpdateState,
                                onUpdateAccess = onUpdateAccess,
                                onAwardSparkTokens = onAwardSparkTokens,
                                onOpenDocIntake = onOpenDocIntake,
                                onExportBackup = onExportBackup,
                                onImportBackup = onImportBackup,
                                customVoiceFolderHint = customVoiceFolderHint,
                                activePageKey = activePageKey,
                                copiedDecor = copiedDecor,
                                onCopyDecor = { copiedDecor = it },
                                onPlaceDecorOnPage = ::placeDecorOnActivePage,
                                speak = speak
                            )
                        }
                        PickyDecorAndInkOverlay(
                            state = state,
                            pageKey = activePageKey,
                            drawTool = drawTool,
                            activeInkHex = activeInkHex,
                            accentMain = accentMain,
                            cardBg = cardBg,
                            inkPrimary = inkPrimary,
                            onUpdateState = onUpdateState
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickyPaperDotGrid(dotColor: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val spacing = 22.dp.toPx()
        if (spacing > 6f) {
            var x = spacing
            while (x < size.width - spacing * 0.5f) {
                var y = spacing
                while (y < size.height - spacing * 0.5f) {
                    drawCircle(color = dotColor, radius = 1.dp.toPx(), center = Offset(x, y))
                    y += spacing
                }
                x += spacing
            }
        }
    }
}

@Composable
private fun PickySpreadLeftCompanionPage(
    state: PickyPlannerState,
    selectedMonth: PickyMonthTab,
    selectedDay: Int,
    activeCover: PickyMoodCover?,
    accentMain: Color,
    accentLight: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onSelectDay: (Int) -> Unit,
    onOpenDaily: (Int) -> Unit,
    onSelectSection: (PickySection) -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    onAwardSparkTokens: (Int, PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    val bannerBrush = if (activeCover != null) {
        Brush.horizontalGradient(listOf(Color(activeCover.startHex), Color(activeCover.endHex)))
    } else {
        Brush.horizontalGradient(listOf(accentMain, accentMain.copy(alpha = 0.78f)))
    }

    // 1. Mood Cover Affirmation Header Banner (Head-Safe Character / Original Artwork Backdrop)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable {
                if (activeCover != null) speak(activeCover.quote)
            }
    ) {
        if (activeCover != null) {
            PickyCoverBannerGraphic(
                cover = activeCover,
                showCharacterOffsetRight = true,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.50f), Color.Black.copy(alpha = 0.10f))))
            )
        } else {
            Box(modifier = Modifier.matchParentSize().background(bannerBrush))
        }
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickyCoverIconContent(
                    iconValue = state.customCoverIcon ?: activeCover?.icon ?: "🌿",
                    harmonizeAccent = if (state.harmonyStickers) accentMain else null,
                    emojiSizeSp = 22f,
                    vectorSizeDp = 28f
                )
                Text(
                    text = if (state.ownerName.isNotBlank()) {
                        "${state.ownerName.trim()} • ${selectedMonth.fullName} 2026"
                    } else {
                        "${selectedMonth.fullName} 2026"
                    },
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp
                )
            }
            Text(
                text = activeCover?.quote ?: "Personalize It. Change It. Keep it You.",
                color = Color.White.copy(alpha = 0.94f),
                fontSize = 12.sp,
                fontStyle = FontStyle.Italic
            )
        }
    }

    // 2. Interactive 2026 Monthly Calendar Card (exact 2026 weekday math!)
    val daysInMonth = PickyCalendar2026.daysInMonth(selectedMonth.index)
    val startWeekday = PickyCalendar2026.startWeekday(selectedMonth.index)
    val clampedSelectedDay = selectedDay.coerceIn(1, daysInMonth)

    Surface(
        color = cardBg.copy(alpha = 0.92f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("📅 ${selectedMonth.fullName} Calendar", fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = Color(selectedMonth.bgHex),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            "${selectedMonth.shortName} $clampedSelectedDay",
                            color = Color(selectedMonth.textHex),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = accentMain,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable { onOpenDaily(clampedSelectedDay) }
                    ) {
                        Text(
                            "☀️ Daily",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Weekday Header
            Row(Modifier.fillMaxWidth()) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEach { wd ->
                    Text(
                        text = wd,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = inkMuted
                    )
                }
            }

            // Calendar Grid (up to 6 rows)
            val totalCells = startWeekday + daysInMonth
            val rows = (totalCells + 6) / 7
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (c in 0 until 7) {
                        val dayNum = r * 7 + c - startWeekday + 1
                        if (dayNum in 1..daysInMonth) {
                            val isSelected = dayNum == clampedSelectedDay
                            val hasEvents = tasksForDate(state, selectedMonth.index, dayNum).isNotEmpty()
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) accentMain else Color.Transparent)
                                    .clickable { onSelectDay(dayNum) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$dayNum",
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium,
                                        color = if (isSelected) Color.White else inkPrimary
                                    )
                                    if (hasEvents && !isSelected) {
                                        Box(
                                            Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(accentMain)
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f).height(30.dp))
                        }
                    }
                }
            }
        }
    }

    // 3. Today's Animated 1-Tap Mood Check-In + Tailored Neurodivergent Micro-Suggestion!
    val activeDayKey = PickyCalendar2026.weekdayShort(selectedMonth.index, clampedSelectedDay)
    val activeDateKey = PickyCalendar2026.dateKey(selectedMonth.index, clampedSelectedDay)
    val activeMood = moodForDate(state, selectedMonth.index, clampedSelectedDay)
    Surface(
        color = cardBg.copy(alpha = 0.92f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("✨ Today's Vibe ($activeDayKey, ${selectedMonth.shortName} $clampedSelectedDay)", fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 13.sp)
                Text(activeMood ?: "Tap to log", fontSize = 13.sp, color = inkMuted)
            }
            PickyAnimatedMoodStrip(
                activeMood = activeMood,
                calmMode = state.calmMode,
                accentMain = accentMain,
                cardBg = cardBg,
                inkPrimary = inkPrimary,
                inkMuted = inkMuted,
                onSelectMood = { emoji, label ->
                    val nextByDate = state.moodsByDate.toMutableMap().apply { put(activeDateKey, emoji) }
                    val nextByDay = state.moodsByDay.toMutableMap().apply { put(activeDayKey, emoji) }
                    onUpdateState(state.copy(moodsByDate = nextByDate, moodsByDay = nextByDay))
                    speak("Feeling $label")
                },
                onNavigateSectionName = { targetName ->
                    val target = PickySection.entries.find { it.name == targetName }
                    if (target != null) onSelectSection(target)
                }
            )
        }
    }

    // 4. Quick Daily Priorities (interactive checkboxes right on left page!)
    val dayTasks = tasksForDate(state, selectedMonth.index, clampedSelectedDay).ifEmpty { state.tasks.take(4) }
    Surface(
        color = cardBg.copy(alpha = 0.92f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("📌 Top Priorities", fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 13.sp)
                Text(
                    "Manage →",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentMain,
                    modifier = Modifier.clickable { onSelectSection(PickySection.Todos) }
                )
            }
            if (dayTasks.isEmpty()) {
                Text("Add a gentle priority in To-Do's or Daily!", color = inkMuted, fontSize = 12.sp)
            } else {
                dayTasks.take(4).forEach { task ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (state.darkMode) Color(0xFF1A222E) else accentLight.copy(alpha = 0.42f))
                            .clickable {
                                val nextDone = !task.done
                                val nextState = state.copy(tasks = state.tasks.map { if (it.id == task.id) it.copy(done = nextDone) else it })
                                if (nextDone) {
                                    onAwardSparkTokens(10, nextState)
                                    speak("Completed ${task.title}, plus 10 Spark Tokens")
                                } else {
                                    onUpdateState(nextState)
                                    speak(task.title)
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(if (task.done) "✅" else "⬜", fontSize = 14.sp)
                        Text(
                            text = task.title,
                            color = inkPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f)
                        )
                        if (task.linkUrl.isNotBlank()) {
                            Text(
                                text = "🔗",
                                fontSize = 12.sp,
                                modifier = Modifier.clickable { pickyOpenExternalUrl(task.linkUrl) }
                            )
                        }
                    }
                }
            }
        }
    }

    // 5. Placed Stickers Strip
    if (state.placedStickers.isNotEmpty()) {
        Surface(
            color = cardBg.copy(alpha = 0.92f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.22f)),
            modifier = Modifier.fillMaxWidth().clickable { onSelectSection(PickySection.Stickers) }
        ) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("🎨", fontSize = 15.sp)
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.placedStickers.forEach { s ->
                        Text(s.emoji, fontSize = 19.sp)
                    }
                }
                Text("Stickers →", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentMain)
            }
        }
    }
}

@Composable
private fun PickyActiveSectionContent(
    currentSection: PickySection,
    state: PickyPlannerState,
    access: PickyPlannerAccess,
    selectedMonth: PickyMonthTab,
    selectedDay: Int,
    selectedWeekIndex: Int,
    activeTrackerTab: PickyTrackerTab,
    accentMain: Color,
    accentLight: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    standaloneMode: Boolean,
    onSelectDay: (Int) -> Unit,
    onChangeWeek: (Int) -> Unit,
    onOpenDaily: (Int) -> Unit,
    onStepDay: (Int) -> Unit,
    onSelectSection: (PickySection) -> Unit,
    onSelectTrackerTab: (PickyTrackerTab) -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    onUpdateAccess: (PickyPlannerAccess) -> Unit,
    onAwardSparkTokens: (Int, PickyPlannerState) -> Unit,
    onOpenDocIntake: (PickyRawDocument?) -> Unit,
    onExportBackup: ((String) -> String?)?,
    onImportBackup: (() -> String?)?,
    customVoiceFolderHint: String?,
    activePageKey: String,
    copiedDecor: PickyCopiedDecor?,
    onCopyDecor: (PickyCopiedDecor) -> Unit,
    onPlaceDecorOnPage: (PickyCopiedDecor) -> Unit,
    speak: (String) -> Unit
) {
    when (currentSection) {
        PickySection.Home -> PickyHomeTab(
            state = state,
            accentMain = accentMain,
            accentLight = accentLight,
            cardBg = cardBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onNavigate = onSelectSection,
            onUpdateState = onUpdateState,
            onOpenDocIntake = onOpenDocIntake,
            onToggleTask = { id ->
                val target = state.tasks.find { it.id == id }
                val nextDone = !(target?.done ?: false)
                val nextState = state.copy(tasks = state.tasks.map { if (it.id == id) it.copy(done = nextDone) else it })
                if (nextDone) onAwardSparkTokens(10, nextState) else onUpdateState(nextState)
            },
            speak = speak
        )
        PickySection.Monthly -> PickyMonthlyCompactSpread(
            state = state,
            monthTab = selectedMonth,
            selectedDay = selectedDay,
            accentMain = accentMain,
            accentLight = accentLight,
            cardBg = cardBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onSelectDay = onSelectDay,
            onOpenDaily = onOpenDaily,
            onUpdateState = onUpdateState,
            speak = speak
        )
        PickySection.Weekly -> PickyWeeklyCompactSpread(
            state = state,
            monthTab = selectedMonth,
            weekIndex = selectedWeekIndex,
            accentMain = accentMain,
            accentLight = accentLight,
            cardBg = cardBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onChangeWeek = onChangeWeek,
            onOpenDaily = onOpenDaily,
            onUpdateState = onUpdateState,
            speak = speak
        )
        PickySection.Daily -> PickyDailyCompactSpread(
            state = state,
            monthTab = selectedMonth,
            selectedDay = selectedDay,
            accentMain = accentMain,
            accentLight = accentLight,
            cardBg = cardBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onStepDay = onStepDay,
            onUpdateState = onUpdateState,
            speak = speak
        )
        PickySection.Todos -> PickyTodosTab(
            state = state,
            accentMain = accentMain,
            cardBg = cardBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onUpdateState = onUpdateState,
            onAwardSparkTokens = onAwardSparkTokens,
            speak = speak
        )
        PickySection.Goals -> PickyGoalsTab(
            state = state,
            accentMain = accentMain,
            cardBg = cardBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onUpdateState = onUpdateState,
            speak = speak
        )
        PickySection.Trackers -> PickyTrackersTab(
            state = state,
            activeTab = activeTrackerTab,
            onSelectTab = onSelectTrackerTab,
            accentMain = accentMain,
            cardBg = cardBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onUpdateState = onUpdateState,
            onAwardSparkTokens = onAwardSparkTokens,
            speak = speak
        )
        PickySection.Notes -> PickyNotesTab(
            state = state,
            accentMain = accentMain,
            cardBg = cardBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onUpdateState = onUpdateState,
            onOpenDocIntake = onOpenDocIntake,
            speak = speak
        )
        PickySection.Stickers -> PickyCollectionsAndStickersTab(
            state = state,
            activePageKey = activePageKey,
            copiedDecor = copiedDecor,
            accentMain = accentMain,
            cardBg = cardBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onCopyDecor = onCopyDecor,
            onPlaceOnPage = onPlaceDecorOnPage,
            onUpdateState = onUpdateState,
            speak = speak
        )
        PickySection.Style -> PickyStyleTab(
            state = state,
            access = access,
            accentMain = accentMain,
            accentLight = accentLight,
            cardBg = cardBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            standaloneMode = standaloneMode,
            onUpdateState = onUpdateState,
            onUpdateAccess = onUpdateAccess,
            onOpenDocIntake = onOpenDocIntake,
            onExportBackup = onExportBackup,
            onImportBackup = onImportBackup,
            customVoiceFolderHint = customVoiceFolderHint,
            speak = speak
        )
    }
}

@Composable
private fun PickyHomeTab(
    state: PickyPlannerState,
    accentMain: Color,
    accentLight: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onNavigate: (PickySection) -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    onOpenDocIntake: (PickyRawDocument?) -> Unit,
    onToggleTask: (String) -> Unit,
    speak: (String) -> Unit
) {
    val doneTasks = state.tasks.count { it.done }
    val doneCare = state.selfCare.count { it.done }
    val avgGoal = if (state.goals.isEmpty()) 0 else state.goals.sumOf { it.progress } / state.goals.size
    val totalHabitsChecked = state.habits.sumOf { h -> h.days.count { it } }

    Text(
        "Welcome back to your notebook 🌿",
        fontSize = 22.sp,
        fontWeight = FontWeight.Black,
        color = inkPrimary,
        modifier = Modifier.clickable { speak("Welcome back to your P.I.C.K.Y. Planner notebook") }
    )
    Text(
        "Personalize It. Change It. Keep it You. Jump right into any interactive planner sheet below.",
        fontSize = 13.sp,
        color = inkMuted
    )

    // Quick-Jump Interactive Spread Cards (Monthly / Weekly / Daily)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple(PickySection.Monthly, "🗓️", "Monthly\nCalendar"),
            Triple(PickySection.Weekly, "📅", "Weekly\nBlocks"),
            Triple(PickySection.Daily, "☀️", "Daily\nTime-Blocks")
        ).forEach { (sec, emoji, label) ->
            Surface(
                color = if (state.darkMode) cardBg else accentLight.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, accentMain.copy(alpha = 0.42f)),
                modifier = Modifier.weight(1f).clickable {
                    onNavigate(sec)
                    speak("Opening ${sec.label} spread")
                }
            ) {
                Column(
                    Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(emoji, fontSize = 22.sp)
                    Text(
                        label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        textAlign = TextAlign.Center,
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }

    // Opt-in Smart Document / Interactive PDF Strip (compact & non-intrusive)
    if (state.smartDocIntakeEnabled) {
        Surface(
            color = accentMain.copy(alpha = 0.11f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("📄", fontSize = 20.sp)
                Column(Modifier.weight(1f)) {
                    Text("Smart Document Intake", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = inkPrimary)
                    Text("Turn PDFs, emails, or forms into tasks, contacts & links.", fontSize = 10.5.sp, color = inkMuted)
                }
                Surface(
                    color = accentMain,
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.clickable { onOpenDocIntake(null) }
                ) {
                    Text(
                        if (pickyPlatformSupportsDocImport()) "Import PDF" else "Paste Doc",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    } else {
        Surface(
            color = cardBg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.22f)),
            modifier = Modifier.fillMaxWidth().clickable {
                onUpdateState(state.copy(smartDocIntakeEnabled = true))
                onOpenDocIntake(PickySmartDocEngine.sampleConfirmationDocument())
            }
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "✨ Optional Add-On: Turn PDFs & emails into tasks, contacts & links",
                    fontSize = 11.sp,
                    color = inkMuted,
                    modifier = Modifier.weight(1f)
                )
                Text("Opt In →", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentMain)
            }
        }
    }

    // 4 Stat Cards (2x2)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PickyStatCard("📋", "To-Do's", "$doneTasks / ${state.tasks.size}", accentMain, cardBg, inkMuted, Modifier.weight(1f)) {
            onNavigate(PickySection.Todos)
        }
        PickyStatCard("🎯", "Goals Avg", "$avgGoal%", accentMain, cardBg, inkMuted, Modifier.weight(1f)) {
            onNavigate(PickySection.Goals)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PickyStatCard("🌿", "Self-Care", "$doneCare / ${state.selfCare.size}", accentMain, cardBg, inkMuted, Modifier.weight(1f)) {
            onNavigate(PickySection.Trackers)
        }
        PickyStatCard("✅", "Habits", "$totalHabitsChecked checks", accentMain, cardBg, inkMuted, Modifier.weight(1f)) {
            onNavigate(PickySection.Trackers)
        }
    }

    // Today's Quick To-Do Preview
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Today's Gentle Priorities", fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 15.sp)
                TextButton(onClick = { onNavigate(PickySection.Todos) }) {
                    Text("All To-Do's →", color = accentMain, fontSize = 12.sp)
                }
            }
            if (state.tasks.isEmpty()) {
                Text("No tasks yet — add one gentle step in To-Do's!", color = inkMuted, fontSize = 13.sp)
            } else {
                state.tasks.take(4).forEach { task ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (state.darkMode) Color(0xFF1A222E) else accentLight.copy(alpha = 0.45f))
                            .clickable {
                                onToggleTask(task.id)
                                speak(if (!task.done) "Completed ${task.title}" else task.title)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(if (task.done) "✅" else "⬜", fontSize = 16.sp)
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                color = inkPrimary,
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None
                            )
                            Text(
                                text = "${task.dayKey} • ${task.priority} • 🔋${task.energyCost}",
                                color = inkMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }

    // Placed Stickers Preview Strip
    if (state.placedStickers.isNotEmpty()) {
        Surface(
            color = cardBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth().clickable { onNavigate(PickySection.Stickers) }
        ) {
            Row(
                Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("🎨 Notebook Stickers:", fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 13.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.placedStickers.forEach { s ->
                        Text(s.emoji, fontSize = 20.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PickyStatCard(
    emoji: String,
    label: String,
    value: String,
    accentMain: Color,
    cardBg: Color,
    inkMuted: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.3f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(emoji, fontSize = 20.sp)
            Text(value, fontWeight = FontWeight.Black, fontSize = 20.sp, color = accentMain)
            Text(label, fontSize = 12.sp, color = inkMuted, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun PickyTodosTab(
    state: PickyPlannerState,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onUpdateState: (PickyPlannerState) -> Unit,
    onAwardSparkTokens: (Int, PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var dayKey by remember { mutableStateOf("Mon") }
    var priority by remember { mutableStateOf("Medium") }
    var timeSlot by remember { mutableStateOf("") }
    var linkUrl by remember { mutableStateOf("") }
    var energy by remember { mutableStateOf(2) }

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Add a To-Do (+10 ✧ Spark Tokens when checked off!)", fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 15.sp)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PickyDefaults.daysOfWeek.forEach { d ->
                    FilterChip(
                        selected = dayKey == d,
                        onClick = { dayKey = d },
                        label = { Text(d, fontSize = 11.sp) }
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("Low", "Medium", "High").forEach { p ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = { Text(p, fontSize = 11.sp) }
                    )
                }
                Spacer(Modifier.weight(1f))
                Text("🔋$energy", color = inkPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                    energy = if (energy >= 4) 1 else energy + 1
                })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = timeSlot,
                    onValueChange = { timeSlot = it },
                    label = { Text("Time (opt.)") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
                OutlinedTextField(
                    value = linkUrl,
                    onValueChange = { linkUrl = it },
                    label = { Text("Link URL (opt.)") },
                    placeholder = { Text("https://...") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
                Button(
                    onClick = {
                        val clean = title.trim()
                        if (clean.isNotEmpty()) {
                            val item = PickyTask(
                                id = "t_${currentTimeMillis()}",
                                title = clean,
                                dayKey = dayKey,
                                priority = priority,
                                timeSlot = timeSlot.trim(),
                                energyCost = energy,
                                linkUrl = linkUrl.trim()
                            )
                            onUpdateState(state.copy(tasks = listOf(item) + state.tasks))
                            speak("Added $clean")
                            title = ""
                            timeSlot = ""
                            linkUrl = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White)
                ) {
                    Text("Add +")
                }
            }
        }
    }

    state.tasks.forEach { task ->
        Surface(
            color = cardBg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    if (task.done) "✅" else "⬜",
                    fontSize = 20.sp,
                    modifier = Modifier.clickable {
                        val nextDone = !task.done
                        val nextState = state.copy(tasks = state.tasks.map { if (it.id == task.id) it.copy(done = nextDone) else it })
                        if (nextDone) {
                            onAwardSparkTokens(10, nextState)
                            speak("Checked off ${task.title}, plus 10 Spark Tokens")
                        } else {
                            onUpdateState(nextState)
                            speak(task.title)
                        }
                    }
                )
                Column(Modifier.weight(1f).clickable { speak(task.title) }) {
                    Text(
                        task.title,
                        color = inkPrimary,
                        fontWeight = FontWeight.Bold,
                        textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None
                    )
                    val meta = buildString {
                        append(task.dateKey ?: task.dayKey)
                        if (task.timeSlot.isNotBlank()) append(" • ${task.timeSlot}")
                        append(" • ${task.priority} • 🔋${task.energyCost}")
                    }
                    Text(meta, color = inkMuted, fontSize = 11.sp)
                }
                if (task.linkUrl.isNotBlank()) {
                    Surface(
                        color = accentMain.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable { pickyOpenExternalUrl(task.linkUrl) }
                    ) {
                        Text(
                            "🔗 Open",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentMain,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                TextButton(onClick = {
                    onUpdateState(state.copy(tasks = state.tasks.filterNot { it.id == task.id }))
                }) {
                    Text("✕", color = inkMuted)
                }
            }
        }
    }
}

@Composable
private fun PickyGoalsTab(
    state: PickyPlannerState,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Personal") }

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("New Goal", fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 16.sp)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("What gentle goal are you working toward?") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("Personal", "School", "Wellness", "Creative").forEach { c ->
                    FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, fontSize = 11.sp) })
                }
            }
            Button(
                onClick = {
                    val clean = title.trim()
                    if (clean.isNotEmpty()) {
                        onUpdateState(state.copy(goals = listOf(PickyGoal("g_${currentTimeMillis()}", clean, category, 0)) + state.goals))
                        speak("Added goal $clean")
                        title = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White)
            ) {
                Text("Add Goal +")
            }
        }
    }

    state.goals.forEach { g ->
        var newMilestone by remember(g.id) { mutableStateOf("") }
        val completedMilestones = g.milestones.count { it.done }

        fun updateGoalMilestones(nextMilestones: List<PickyCheckItem>) {
            val nextProgress = if (nextMilestones.isEmpty()) {
                g.progress
            } else {
                (nextMilestones.count { it.done } * 100) / nextMilestones.size
            }
            onUpdateState(
                state.copy(
                    goals = state.goals.map {
                        if (it.id == g.id) it.copy(milestones = nextMilestones, progress = nextProgress) else it
                    }
                )
            )
            if (nextMilestones.isNotEmpty() && nextProgress == 100 && g.progress < 100) {
                speak("Goal completed! ${g.title}")
            }
        }

        Surface(
            color = cardBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(g.title, fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 15.sp)
                        val progressLabel = if (g.milestones.isNotEmpty()) {
                            "${g.category} • $completedMilestones/${g.milestones.size} steps (${g.progress}%)"
                        } else {
                            "${g.category} • ${g.progress}% complete"
                        }
                        Text(progressLabel, color = inkMuted, fontSize = 12.sp)
                    }
                    TextButton(onClick = {
                        onUpdateState(state.copy(goals = state.goals.filterNot { it.id == g.id }))
                    }) { Text("✕", color = inkMuted) }
                }
                LinearProgressIndicator(
                    progress = { g.progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = accentMain,
                    trackColor = accentMain.copy(alpha = 0.2f)
                )

                // Interactive Checkable Milestones
                if (g.milestones.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        g.milestones.forEach { ms ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val updated = g.milestones.map {
                                            if (it.id == ms.id) it.copy(done = !it.done) else it
                                        }
                                        updateGoalMilestones(updated)
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = ms.done,
                                    onCheckedChange = { checked ->
                                        val updated = g.milestones.map {
                                            if (it.id == ms.id) it.copy(done = checked) else it
                                        }
                                        updateGoalMilestones(updated)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = accentMain)
                                )
                                Text(
                                    text = ms.text,
                                    color = if (ms.done) inkMuted else inkPrimary,
                                    fontSize = 13.sp,
                                    textDecoration = if (ms.done) TextDecoration.LineThrough else TextDecoration.None,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        updateGoalMilestones(g.milestones.filterNot { it.id == ms.id })
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("✕", fontSize = 11.sp, color = inkMuted)
                                }
                            }
                        }
                    }
                }

                // Inline "+ Add milestone" input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newMilestone,
                        onValueChange = { newMilestone = it },
                        placeholder = { Text("Add a bite-sized milestone step…", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val clean = newMilestone.trim()
                            if (clean.isNotEmpty()) {
                                val nextItem = PickyCheckItem("ms_${currentTimeMillis()}", clean, false)
                                updateGoalMilestones(g.milestones + nextItem)
                                newMilestone = ""
                            }
                        }
                    ) {
                        Text("+ Step", fontSize = 12.sp, color = accentMain, fontWeight = FontWeight.Bold)
                    }
                }

                // Manual nudge buttons when no milestones are attached yet
                if (g.milestones.isEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            val next = (g.progress - 10).coerceAtLeast(0)
                            onUpdateState(state.copy(goals = state.goals.map { if (it.id == g.id) it.copy(progress = next) else it }))
                        }) { Text("-10%") }
                        Button(
                            onClick = {
                                val next = (g.progress + 10).coerceAtMost(100)
                                onUpdateState(state.copy(goals = state.goals.map { if (it.id == g.id) it.copy(progress = next) else it }))
                                if (next == 100) speak("Goal completed! ${g.title}")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White)
                        ) { Text("+10%") }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickyTrackersTab(
    state: PickyPlannerState,
    activeTab: PickyTrackerTab,
    onSelectTab: (PickyTrackerTab) -> Unit,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onUpdateState: (PickyPlannerState) -> Unit,
    onAwardSparkTokens: (Int, PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PickyTrackerTab.entries.forEach { t ->
            FilterChip(
                selected = activeTab == t,
                onClick = { onSelectTab(t) },
                label = { Text("${t.emoji} ${t.label}", fontSize = 12.sp) }
            )
        }
    }

    when (activeTab) {
        PickyTrackerTab.SelfCare -> {
            var newCare by remember { mutableStateOf("") }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newCare,
                    onValueChange = { newCare = it },
                    label = { Text("Add self-care step (+5 ✧)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val c = newCare.trim()
                        if (c.isNotEmpty()) {
                            onUpdateState(state.copy(selfCare = state.selfCare + PickySelfCareItem("sc_${currentTimeMillis()}", c, false)))
                            newCare = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White)
                ) { Text("Add") }
            }
            state.selfCare.forEach { item ->
                Surface(
                    color = cardBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accentMain.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth().clickable {
                        val nextDone = !item.done
                        val nextState = state.copy(selfCare = state.selfCare.map { if (it.id == item.id) it.copy(done = nextDone) else it })
                        if (nextDone) onAwardSparkTokens(5, nextState) else onUpdateState(nextState)
                        speak(if (nextDone) "${item.text}, plus 5 Spark Tokens" else item.text)
                    }
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (item.done) "✅" else "⬜", fontSize = 18.sp)
                        Text(
                            item.text,
                            color = inkPrimary,
                            fontWeight = FontWeight.Medium,
                            textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None
                        )
                    }
                }
            }
        }

        PickyTrackerTab.Mood -> {
            var selectedDay by remember { mutableStateOf("Mon") }
            Text("Tap a day, then tap how your brain & body feel for a tailored suggestion:", color = inkMuted, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickyDefaults.daysOfWeek.forEach { d ->
                    val mood = state.moodsByDay[d] ?: "·"
                    Surface(
                        color = if (selectedDay == d) accentMain else cardBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.35f)),
                        modifier = Modifier.clickable { selectedDay = d }
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(d, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (selectedDay == d) Color.White else inkPrimary)
                            Text(mood, fontSize = 20.sp)
                        }
                    }
                }
            }
            Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("$selectedDay Check-In", fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 13.sp)
                    PickyAnimatedMoodStrip(
                        activeMood = state.moodsByDay[selectedDay],
                        calmMode = state.calmMode,
                        accentMain = accentMain,
                        cardBg = cardBg,
                        inkPrimary = inkPrimary,
                        inkMuted = inkMuted,
                        onSelectMood = { emoji, label ->
                            onUpdateState(state.copy(moodsByDay = state.moodsByDay + (selectedDay to emoji)))
                            speak("$selectedDay mood set to $label")
                        }
                    )
                }
            }
        }

        PickyTrackerTab.Reading -> {
            var bTitle by remember { mutableStateOf("") }
            var bAuthor by remember { mutableStateOf("") }
            Surface(color = cardBg, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.25f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = bTitle, onValueChange = { bTitle = it }, label = { Text("Book title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = bAuthor, onValueChange = { bAuthor = it }, label = { Text("Author") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(
                            onClick = {
                                if (bTitle.isNotBlank()) {
                                    onUpdateState(state.copy(readingLog = listOf(PickyBookItem("bk_${currentTimeMillis()}", bTitle.trim(), bAuthor.trim().ifEmpty { "Unknown" }, 0, "📘")) + state.readingLog))
                                    bTitle = ""; bAuthor = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White)
                        ) { Text("Add") }
                    }
                }
            }
            state.readingLog.forEach { book ->
                Surface(color = cardBg, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.25f)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(book.emoji, fontSize = 24.sp)
                            Column(Modifier.weight(1f)) {
                                Text(book.title, fontWeight = FontWeight.Bold, color = inkPrimary)
                                Text("${book.author} • ${book.progress}%", fontSize = 12.sp, color = inkMuted)
                            }
                            OutlinedButton(onClick = {
                                val next = (book.progress + 10).coerceAtMost(100)
                                onUpdateState(state.copy(readingLog = state.readingLog.map { if (it.id == book.id) it.copy(progress = next) else it }))
                            }) { Text("+10%") }
                        }
                        LinearProgressIndicator(
                            progress = { book.progress / 100f },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = accentMain,
                            trackColor = accentMain.copy(alpha = 0.2f)
                        )
                    }
                }
            }
        }

        PickyTrackerTab.Budget -> {
            val income = state.budget.filter { it.isIncome }.sumOf { it.amount }
            val expenses = state.budget.filter { !it.isIncome }.sumOf { it.amount }
            val net = income - expenses
            var label by remember { mutableStateOf("") }
            var amountStr by remember { mutableStateOf("") }
            var dueDate by remember { mutableStateOf("") }
            var payUrl by remember { mutableStateOf("") }
            var isIncome by remember { mutableStateOf(false) }
            var csvMsg by remember { mutableStateOf<String?>(null) }

            Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.3f)), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column { Text("Income", fontSize = 11.sp, color = inkMuted); Text(formatMoney(income), fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32)) }
                    Column { Text("Bills / Expenses", fontSize = 11.sp, color = inkMuted); Text(formatMoney(expenses), fontWeight = FontWeight.Bold, color = Color(0xFFC62828)) }
                    Column { Text("Balance", fontSize = 11.sp, color = inkMuted); Text(formatMoney(net), fontWeight = FontWeight.Black, color = accentMain) }
                }
            }

            Surface(color = cardBg, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.25f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !isIncome, onClick = { isIncome = false }, label = { Text("🧾 Bill / Expense") })
                            FilterChip(selected = isIncome, onClick = { isIncome = true }, label = { Text("💚 Income") })
                        }
                        if (pickyPlatformSupportsFileImport()) {
                            OutlinedButton(
                                onClick = {
                                    val imported = pickyPickAndImportBankCsv()
                                    if (!imported.isNullOrEmpty()) {
                                        onUpdateState(state.copy(budget = imported + state.budget))
                                        csvMsg = "✓ Imported ${imported.size} entries offline from bank CSV!"
                                        speak("Imported ${imported.size} bank entries")
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("📥 Import Bank CSV", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentMain) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Bill / Item") }, singleLine = true, modifier = Modifier.weight(1.3f))
                        OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("$") }, singleLine = true, modifier = Modifier.weight(0.7f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Due Date (opt.)") }, placeholder = { Text("e.g. Dec 15") }, singleLine = true, modifier = Modifier.weight(0.8f))
                        OutlinedTextField(value = payUrl, onValueChange = { payUrl = it }, label = { Text("Bank / Bill Pay Link (opt.)") }, placeholder = { Text("https://...") }, singleLine = true, modifier = Modifier.weight(1.2f))
                        Button(
                            onClick = {
                                val amt = amountStr.toDoubleOrNull()
                                if (label.isNotBlank() && amt != null && amt > 0) {
                                    val entry = PickyBudgetEntry(
                                        id = "bg_${currentTimeMillis()}",
                                        title = label.trim(),
                                        amount = amt,
                                        isIncome = isIncome,
                                        dueDate = dueDate.trim(),
                                        paid = false,
                                        payUrl = payUrl.trim()
                                    )
                                    onUpdateState(state.copy(budget = listOf(entry) + state.budget))
                                    label = ""; amountStr = ""; dueDate = ""; payUrl = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White)
                        ) { Text("Add") }
                    }
                    Text(
                        "🔒 100% Private & Offline: Add your bank or utility payment URL for 1-click bill flow, or import your bank's .csv statement directly — no bank passwords ever stored.",
                        fontSize = 10.5.sp,
                        color = inkMuted
                    )
                    if (csvMsg != null) Text(csvMsg!!, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentMain)
                }
            }

            state.budget.forEach { entry ->
                Surface(color = cardBg, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.22f)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!entry.isIncome) {
                                Checkbox(
                                    checked = entry.paid,
                                    onCheckedChange = { checked ->
                                        onUpdateState(state.copy(budget = state.budget.map {
                                            if (it.id == entry.id) it.copy(paid = checked) else it
                                        }))
                                        if (checked) speak("Marked ${entry.title} as paid")
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = accentMain)
                                )
                            } else {
                                Text("💚", fontSize = 16.sp)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    entry.title,
                                    color = if (entry.paid && !entry.isIncome) inkMuted else inkPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (entry.paid && !entry.isIncome) TextDecoration.LineThrough else TextDecoration.None
                                )
                                if (entry.dueDate.isNotBlank()) {
                                    Text("Due: ${entry.dueDate}", fontSize = 10.5.sp, color = inkMuted)
                                }
                            }
                            if (entry.payUrl.isNotBlank()) {
                                Surface(
                                    color = accentMain.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.clickable {
                                        pickyOpenExternalUrl(entry.payUrl)
                                    }
                                ) {
                                    Text(
                                        "💳 Pay Portal ↗",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accentMain,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                "${if (entry.isIncome) "+" else "-"}${formatMoney(entry.amount)}",
                                fontWeight = FontWeight.Bold,
                                color = if (entry.isIncome) Color(0xFF2E7D32) else Color(0xFFC62828)
                            )
                            TextButton(
                                onClick = { onUpdateState(state.copy(budget = state.budget.filterNot { it.id == entry.id })) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("✕", color = inkMuted)
                            }
                        }
                    }
                }
            }
        }

        PickyTrackerTab.Habits -> {
            var newHabit by remember { mutableStateOf("") }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = newHabit, onValueChange = { newHabit = it }, label = { Text("New weekly habit") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        if (newHabit.isNotBlank()) {
                            onUpdateState(state.copy(habits = state.habits + PickyHabitItem("hb_${currentTimeMillis()}", newHabit.trim())))
                            newHabit = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White)
                ) { Text("Add") }
            }
            state.habits.forEach { habit ->
                Surface(color = cardBg, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.25f)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(habit.name, fontWeight = FontWeight.Bold, color = inkPrimary)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            PickyDefaults.daysOfWeek.forEachIndexed { idx, d ->
                                val checked = habit.days.getOrElse(idx) { false }
                                Surface(
                                    color = if (checked) accentMain else accentMain.copy(alpha = 0.12f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(36.dp).clickable {
                                        val nextChecked = !checked
                                        val updatedDays = habit.days.toMutableList().apply { this[idx] = nextChecked }
                                        val nextState = state.copy(habits = state.habits.map { if (it.id == habit.id) it.copy(days = updatedDays) else it })
                                        if (nextChecked) onAwardSparkTokens(5, nextState) else onUpdateState(nextState)
                                    }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            if (checked) "✓" else d.take(1),
                                            color = if (checked) Color.White else inkPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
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

@Composable
private fun PickyNotesTab(
    state: PickyPlannerState,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onUpdateState: (PickyPlannerState) -> Unit,
    onOpenDocIntake: (PickyRawDocument?) -> Unit,
    speak: (String) -> Unit
) {
    var notesSubTab by remember { mutableStateOf(0) } // 0 = Sticky Notes, 1 = Contacts & Docs Vault

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = notesSubTab == 0,
            onClick = { notesSubTab = 0 },
            label = { Text("📝 Sticky Notes (${state.notes.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        )
        FilterChip(
            selected = notesSubTab == 1,
            onClick = { notesSubTab = 1 },
            label = {
                Text(
                    "📞 Contacts & Docs (${state.contacts.size + state.docReports.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        )
    }

    if (notesSubTab == 1) {
        PickyContactsAndDocsVault(
            state = state,
            accentMain = accentMain,
            cardBg = cardBg,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            onUpdateState = onUpdateState,
            onOpenDocIntake = onOpenDocIntake,
            speak = speak
        )
        return
    }

    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var colorId by remember { mutableStateOf("butter") }
    var newCategory by remember { mutableStateOf("Personal") }
    var activeFilter by remember { mutableStateOf("All") }
    var editingNoteId by remember { mutableStateOf<String?>(null) }

    // Composer Card
    Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.3f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("📝 New Sticky Note", fontWeight = FontWeight.Bold, color = inkPrimary)
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Note title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Brain dump, bill reminder, or idea…") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PickyDefaults.noteCategories.forEach { cat ->
                    FilterChip(
                        selected = newCategory == cat,
                        onClick = { newCategory = cat },
                        label = { Text(cat, fontSize = 11.sp) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PickyDefaults.noteColors.forEach { (id, hex) ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(if (colorId == id) 2.5.dp else 1.dp, if (colorId == id) accentMain else Color.Gray.copy(alpha = 0.4f), CircleShape)
                            .clickable { colorId = id }
                    )
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        if (title.isNotBlank() || body.isNotBlank()) {
                            val created = PickyNote(
                                id = "nt_${currentTimeMillis()}",
                                title = title.trim().ifEmpty { "Quick Note" },
                                body = body.trim(),
                                colorId = colorId,
                                category = newCategory,
                                pinned = false
                            )
                            onUpdateState(state.copy(notes = listOf(created) + state.notes))
                            title = ""; body = ""
                            speak("Sticky note added")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White)
                ) { Text("Stick It +") }
            }
        }
    }

    // Category Filter Bar
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        (listOf("All") + PickyDefaults.noteCategories).forEach { cat ->
            val count = if (cat == "All") state.notes.size else state.notes.count { it.category == cat }
            FilterChip(
                selected = activeFilter == cat,
                onClick = { activeFilter = cat },
                label = { Text("$cat ($count)", fontSize = 11.sp) }
            )
        }
    }

    val visibleNotes = remember(state.notes, activeFilter) {
        state.notes
            .filter { activeFilter == "All" || it.category == activeFilter }
            .sortedByDescending { it.pinned }
    }

    if (visibleNotes.isEmpty()) {
        Surface(
            color = cardBg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.22f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "No sticky notes in $activeFilter yet — jot something above and tap Stick It +!",
                color = inkMuted,
                fontSize = 13.sp,
                modifier = Modifier.padding(14.dp)
            )
        }
    } else {
        // Adaptive 2-Column Sticky-Note Canvas (1 column on narrow screens, 2 columns on desktop/tablet spreads)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columnCount = if (maxWidth >= 420.dp) 2 else 1
            val rows = visibleNotes.chunked(columnCount)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowNotes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        rowNotes.forEach { n ->
                            val isEditing = editingNoteId == n.id
                            val bgHex = PickyDefaults.noteColors.find { it.first == n.colorId }?.second ?: 0xFFFFF6D6L
                            val noteSurfaceColor = if (state.darkMode) {
                                lerp(cardBg, Color(bgHex), 0.14f)
                            } else {
                                Color(bgHex)
                            }
                            Surface(
                                color = noteSurfaceColor,
                                shape = RoundedCornerShape(14.dp),
                                shadowElevation = if (n.pinned) 5.dp else 2.dp,
                                border = BorderStroke(
                                    width = if (n.pinned) 2.dp else 1.dp,
                                    color = if (n.pinned) accentMain else accentMain.copy(alpha = 0.30f)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isEditing) {
                                    var editTitle by remember(n.id) { mutableStateOf(n.title) }
                                    var editBody by remember(n.id) { mutableStateOf(n.body) }
                                    var editCat by remember(n.id) { mutableStateOf(n.category) }
                                    var editColor by remember(n.id) { mutableStateOf(n.colorId) }

                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = editTitle,
                                            onValueChange = { editTitle = it },
                                            label = { Text("Title") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = editBody,
                                            onValueChange = { editBody = it },
                                            label = { Text("Note") },
                                            minLines = 2,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            PickyDefaults.noteCategories.forEach { cat ->
                                                FilterChip(
                                                    selected = editCat == cat,
                                                    onClick = { editCat = cat },
                                                    label = { Text(cat, fontSize = 10.sp) }
                                                )
                                            }
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            PickyDefaults.noteColors.forEach { (id, hex) ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(hex))
                                                        .border(
                                                            if (editColor == id) 2.dp else 1.dp,
                                                            if (editColor == id) accentMain else Color.Gray.copy(alpha = 0.4f),
                                                            CircleShape
                                                        )
                                                        .clickable { editColor = id }
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    onUpdateState(
                                                        state.copy(
                                                            notes = state.notes.map {
                                                                if (it.id == n.id) it.copy(
                                                                    title = editTitle.trim().ifEmpty { "Quick Note" },
                                                                    body = editBody.trim(),
                                                                    category = editCat,
                                                                    colorId = editColor
                                                                ) else it
                                                            }
                                                        )
                                                    )
                                                    editingNoteId = null
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                            ) { Text("Save ✓", fontSize = 11.sp) }
                                            OutlinedButton(
                                                onClick = { editingNoteId = null },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) { Text("Cancel", fontSize = 11.sp) }
                                        }
                                    }
                                } else {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = accentMain.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = if (n.pinned) "📌 ${n.category}" else n.category,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accentMain,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = if (n.pinned) "📌" else "📍",
                                                    fontSize = 13.sp,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .clickable {
                                                            onUpdateState(
                                                                state.copy(
                                                                    notes = state.notes.map {
                                                                        if (it.id == n.id) it.copy(pinned = !it.pinned) else it
                                                                    }
                                                                )
                                                            )
                                                        }
                                                        .padding(4.dp)
                                                )
                                                Text(
                                                    text = "🔊",
                                                    fontSize = 13.sp,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .clickable { speak("${n.title}. ${n.body}") }
                                                        .padding(4.dp)
                                                )
                                                Text(
                                                    text = "✏️",
                                                    fontSize = 13.sp,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .clickable { editingNoteId = n.id }
                                                        .padding(4.dp)
                                                )
                                                Text(
                                                    text = "✕",
                                                    fontSize = 12.sp,
                                                    color = inkMuted,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .clickable {
                                                            onUpdateState(state.copy(notes = state.notes.filterNot { it.id == n.id }))
                                                        }
                                                        .padding(4.dp)
                                                )
                                            }
                                        }
                                        Text(n.title, fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 14.sp)
                                        if (n.body.isNotBlank()) {
                                            Text(n.body, color = inkPrimary.copy(alpha = 0.88f), fontSize = 12.5.sp)
                                        }
                                    }
                                }
                            }
                        }
                        if (rowNotes.size < columnCount) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickyStickersTab(
    state: PickyPlannerState,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    var activeCat by remember { mutableStateOf("School") }

    // My Sticker Board
    Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.3f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("My Notebook Sticker Board (${state.placedStickers.size})", fontWeight = FontWeight.Bold, color = inkPrimary)
                if (state.placedStickers.isNotEmpty()) {
                    TextButton(onClick = { onUpdateState(state.copy(placedStickers = emptyList())) }) {
                        Text("Clear", color = inkMuted, fontSize = 12.sp)
                    }
                }
            }
            if (state.placedStickers.isEmpty()) {
                Text("Tap any sticker below to add it to your notebook!", color = inkMuted, fontSize = 12.sp)
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.placedStickers.forEach { st ->
                        Surface(
                            color = accentMain.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clickable {
                                onUpdateState(state.copy(placedStickers = state.placedStickers.filterNot { it.id == st.id }))
                            }
                        ) {
                            Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(st.emoji, fontSize = 26.sp)
                                Text(st.label, fontSize = 10.sp, color = inkPrimary)
                            }
                        }
                    }
                }
            }
        }
    }

    // Category tabs
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PickyDefaults.stickerCatalog.keys.forEach { cat ->
            FilterChip(selected = activeCat == cat, onClick = { activeCat = cat }, label = { Text(cat, fontSize = 11.sp) })
        }
    }

    val stickers = PickyDefaults.stickerCatalog[activeCat].orEmpty()
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        stickers.forEach { st ->
            Surface(
                color = cardBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.3f)),
                modifier = Modifier.width(84.dp).clickable {
                    val placed = PickyPlacedSticker("ps_${currentTimeMillis()}_${st.label}", st.emoji, st.label, state.accentColorId)
                    onUpdateState(state.copy(placedStickers = state.placedStickers + placed))
                    speak("Added ${st.label} sticker")
                }
            ) {
                Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(st.emoji, fontSize = 28.sp)
                    Text(st.label, fontSize = 11.sp, color = inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun PickyStyleTab(
    state: PickyPlannerState,
    access: PickyPlannerAccess,
    accentMain: Color,
    accentLight: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    standaloneMode: Boolean,
    onUpdateState: (PickyPlannerState) -> Unit,
    onUpdateAccess: (PickyPlannerAccess) -> Unit,
    onOpenDocIntake: (PickyRawDocument?) -> Unit,
    onExportBackup: ((String) -> String?)?,
    onImportBackup: (() -> String?)?,
    customVoiceFolderHint: String?,
    speak: (String) -> Unit
) {
    var passInput by remember { mutableStateOf("") }
    var passMsg by remember { mutableStateOf<String?>(null) }
    var backupMsg by remember { mutableStateOf<String?>(null) }
    var showBackupText by remember { mutableStateOf(false) }
    var pasteBackupText by remember { mutableStateOf("") }

    // Optional Added Features (Opt-In Smart Document & Interactive PDF Intake — Drop 4)
    PickySmartDocOptInCard(
        state = state,
        accentMain = accentMain,
        cardBg = cardBg,
        inkPrimary = inkPrimary,
        inkMuted = inkMuted,
        onUpdateState = onUpdateState,
        onOpenDocIntake = onOpenDocIntake,
        speak = speak
    )

    // Personalize Cover & Bookplate (Drop 3)
    Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.30f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("📖 Personalize Cover & Bookplate", fontWeight = FontWeight.Bold, color = inkPrimary)
                    Text("Make the front cover and header uniquely yours", fontSize = 11.sp, color = inkMuted)
                }
                TextButton(onClick = {
                    onUpdateState(
                        state.copy(
                            ownerName = "",
                            coverTitle = "P.I.C.K.Y.",
                            coverSubtitle = "Personalize It. Change It. Keep it You."
                        )
                    )
                    speak("Cover text reset to default")
                }) {
                    Text("↺ Reset", fontSize = 11.sp, color = accentMain, fontWeight = FontWeight.Bold)
                }
            }
            OutlinedTextField(
                value = state.ownerName,
                onValueChange = { onUpdateState(state.copy(ownerName = it)) },
                label = { Text("Your Name (Shown on Cover Bookplate & Header)") },
                placeholder = { Text("e.g. Charity") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.coverTitle,
                onValueChange = { onUpdateState(state.copy(coverTitle = it)) },
                label = { Text("Cover Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.coverSubtitle,
                onValueChange = { onUpdateState(state.copy(coverSubtitle = it)) },
                label = { Text("Cover Subtitle / Motto") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    // Customize Binder Tabs: Show / Hide & Reorder (Drop 3)
    val orderedTabNames = remember(state.tabOrder) { PickyDefaults.normalizedTabOrder(state.tabOrder) }
    val sectionsByName = remember { PickySection.entries.associateBy { it.name } }
    Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.30f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("📑 Customize Binder Tabs", fontWeight = FontWeight.Bold, color = inkPrimary)
                    Text("Reorder or hide tabs you don't need right now (Home & Style stay pinned)", fontSize = 11.sp, color = inkMuted)
                }
                TextButton(onClick = {
                    onUpdateState(state.copy(tabOrder = PickyDefaults.defaultTabOrder, hiddenTabs = emptySet()))
                    speak("Binder tabs reset to default order")
                }) {
                    Text("↺ Reset Default", fontSize = 11.sp, color = accentMain, fontWeight = FontWeight.Bold)
                }
            }

            orderedTabNames.forEachIndexed { idx, tabName ->
                val sec = sectionsByName[tabName] ?: return@forEachIndexed
                val isPinned = tabName in PickyDefaults.pinnedTabs
                val isVisible = isPinned || tabName !in state.hiddenTabs
                Surface(
                    color = if (isVisible) accentMain.copy(alpha = 0.08f) else Color.Transparent,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accentMain.copy(alpha = if (isVisible) 0.25f else 0.14f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(sec.emoji, fontSize = 16.sp)
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = sec.label,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (isVisible) inkPrimary else inkMuted
                            )
                            if (isPinned) {
                                Text("Always visible", fontSize = 10.sp, color = accentMain)
                            }
                        }
                        // Move Up / Down
                        OutlinedButton(
                            onClick = {
                                if (idx > 0) {
                                    val mutable = orderedTabNames.toMutableList()
                                    val item = mutable.removeAt(idx)
                                    mutable.add(idx - 1, item)
                                    onUpdateState(state.copy(tabOrder = mutable))
                                }
                            },
                            enabled = idx > 0,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) { Text("▲", fontSize = 10.sp) }
                        OutlinedButton(
                            onClick = {
                                if (idx < orderedTabNames.lastIndex) {
                                    val mutable = orderedTabNames.toMutableList()
                                    val item = mutable.removeAt(idx)
                                    mutable.add(idx + 1, item)
                                    onUpdateState(state.copy(tabOrder = mutable))
                                }
                            },
                            enabled = idx < orderedTabNames.lastIndex,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) { Text("▼", fontSize = 10.sp) }
                        Switch(
                            checked = isVisible,
                            enabled = !isPinned,
                            onCheckedChange = { show ->
                                if (!isPinned) {
                                    val nextHidden = if (show) state.hiddenTabs - tabName else state.hiddenTabs + tabName
                                    onUpdateState(state.copy(hiddenTabs = nextHidden))
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Accent Colors
    Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Notebook Accent Color", fontWeight = FontWeight.Bold, color = inkPrimary)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PickyDefaults.accentColors.forEach { ac ->
                    val selected = state.accentColorId == ac.id && state.customAccentHex == null
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable {
                            onUpdateState(state.copy(accentColorId = ac.id, customAccentHex = null))
                            speak("${ac.name} accent selected")
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(ac.mainHex))
                                .border(if (selected) 3.dp else 1.dp, if (selected) inkPrimary else Color.Transparent, CircleShape)
                        )
                        Text(ac.name.substringBefore(" "), fontSize = 10.sp, color = inkMuted)
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Dark Notebook Pages", color = inkPrimary, fontWeight = FontWeight.Medium)
                Switch(checked = state.darkMode, onCheckedChange = { onUpdateState(state.copy(darkMode = it)) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Soft Low-Glare Paper", color = inkPrimary, fontWeight = FontWeight.Medium)
                Switch(checked = state.calmMode, onCheckedChange = { onUpdateState(state.copy(calmMode = it)) })
            }

            PickyAioHarmonyControlBar(
                state = state,
                accentMain = accentMain,
                inkPrimary = inkPrimary,
                inkMuted = inkMuted,
                compact = false,
                onUpdateState = onUpdateState
            )
        }
    }

    // Studio Desk Surface Theme Picker (6 Original Built-In Desk Surfaces)
    Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("🪵 Studio Desk Theme", fontWeight = FontWeight.Bold, color = inkPrimary)
            PickyDeskThemePickerSection(
                state = state,
                access = access,
                accentMain = accentMain,
                accentLight = accentLight,
                cardBg = cardBg,
                inkPrimary = inkPrimary,
                inkMuted = inkMuted,
                onUpdateState = onUpdateState,
                speak = speak
            )
        }
    }

    // Cover Art Uploader + Auto Color Palette Extractor + Free & Pro Cover Gallery (Drop 2)
    Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("🖼️ Cover Art, Auto Color Palette & Gallery", fontWeight = FontWeight.Bold, color = inkPrimary)
            PickyCoverArtUploaderSection(
                state = state,
                access = access,
                accentMain = accentMain,
                cardBg = cardBg,
                inkPrimary = inkPrimary,
                inkMuted = inkMuted,
                compactOnCover = false,
                onUpdateState = onUpdateState,
                speak = speak
            )
        }
    }

    // Voice & Natural Audio Guidance (100% Offline, Commercial-Safe Public Domain Neural Voices + Custom .wav)
    Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.30f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("🎙️ Voice & Audio Style", fontWeight = FontWeight.Bold, color = inkPrimary)
                    Text("Warm human-sounding offline voices — zero cloud or robotic SAPI default", fontSize = 11.sp, color = inkMuted)
                }
                Button(
                    onClick = {
                        speak("Welcome back to your P.I.C.K.Y. Planner! Personalize it, change it, keep it you.")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("🔊 Preview", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            PickyDefaults.voiceOptions.forEach { opt ->
                val selected = state.voiceId == opt.id
                Surface(
                    color = if (selected) accentMain.copy(alpha = 0.16f) else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accentMain else accentMain.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth().clickable {
                        onUpdateState(state.copy(voiceId = opt.id))
                        speak("Voice set to ${opt.name}")
                    }
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(opt.emoji, fontSize = 18.sp)
                        Column(Modifier.weight(1f)) {
                            Text(opt.name, fontWeight = FontWeight.Bold, color = inkPrimary, fontSize = 13.sp)
                            Text(opt.subtitle, fontSize = 11.sp, color = inkMuted)
                        }
                        if (selected) {
                            Text("✓", color = accentMain, fontWeight = FontWeight.Black, fontSize = 16.sp)
                        }
                    }
                }
            }

            // Speaking Speed Selector
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pace:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = inkPrimary)
                PickyDefaults.voiceSpeeds.forEach { (spd, label) ->
                    val chosen = abs(state.voiceSpeed - spd) < 0.04f
                    FilterChip(
                        selected = chosen,
                        onClick = {
                            onUpdateState(state.copy(voiceSpeed = spd))
                            speak("Voice pace set to $label")
                        },
                        label = { Text(label, fontSize = 11.sp) }
                    )
                }
            }

            // Custom Voice Pack Instructions when "My Recorded Voice" is chosen
            if (state.voiceId == "my_voice") {
                Surface(
                    color = accentMain.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accentMain.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("💛 How to use your own real voice:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = accentMain)
                        Text(
                            text = buildString {
                                append("Drop short .wav clips into ")
                                append(customVoiceFolderHint ?: "~/.pickyplanner/my_voice/")
                                append(" (for example: welcome_back.wav, opening_picky.wav, goal_completed.wav). ")
                                append("Any custom tasks you type will seamlessly use Kristin's warm neural voice as a fallback!")
                            },
                            fontSize = 11.sp,
                            color = inkPrimary
                        )
                    }
                }
            }
        }
    }

    // Portable Notebook Backup & Transfer (works across Standalone Desktop, Android, Web & NeuroOS)
    Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.3f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Notebook Backup & Device Transfer (.picky)", fontWeight = FontWeight.Bold, color = inkPrimary)
            Text(
                text = "Your planner stays 100% offline on this device. On Windows desktop, Standalone P.I.C.K.Y. Planner and NeuroOS Desktop automatically share your live notebook (~/.pickyplanner/notebook.properties) with zero account required. Export a .picky file anytime to move between Windows, Android, or Web.",
                fontSize = 12.sp,
                color = inkMuted
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onExportBackup != null) {
                    Button(
                        onClick = {
                            val raw = PickyPlannerCodec.encodeState(state)
                            val result = onExportBackup(raw)
                            if (result != null) {
                                backupMsg = result
                                speak("Notebook backup saved")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                        modifier = Modifier.weight(1f)
                    ) { Text("💾 Save .picky File", fontSize = 12.sp) }
                }
                if (onImportBackup != null) {
                    OutlinedButton(
                        onClick = {
                            val imported = onImportBackup()
                            if (!imported.isNullOrBlank()) {
                                val decoded = PickyPlannerCodec.decodeState(imported)
                                onUpdateState(decoded)
                                backupMsg = "✓ Notebook restored from backup file!"
                                speak("Notebook restored")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("📂 Load .picky File", fontSize = 12.sp, color = inkPrimary) }
                }
            }

            TextButton(onClick = { showBackupText = !showBackupText }) {
                Text(
                    if (showBackupText) "Hide Manual Text Transfer" else "Copy / Paste Backup Text (Cross-Device)",
                    color = accentMain,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (showBackupText) {
                val currentEncoded = remember(state) { PickyPlannerCodec.encodeState(state) }
                OutlinedTextField(
                    value = currentEncoded,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Current Notebook Backup Text (Select All & Copy)") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pasteBackupText,
                    onValueChange = { pasteBackupText = it },
                    label = { Text("Paste Backup Text Here to Restore") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (pasteBackupText.isNotBlank()) {
                            onUpdateState(PickyPlannerCodec.decodeState(pasteBackupText))
                            pasteBackupText = ""
                            backupMsg = "✓ Notebook restored from pasted backup!"
                            speak("Notebook restored")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White)
                ) { Text("Restore Pasted Backup") }
            }

            if (backupMsg != null) {
                Text(backupMsg!!, color = accentMain, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    // Independent Trial / Unlock Card
    Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, accentMain.copy(alpha = 0.35f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (standaloneMode) "P.I.C.K.Y. Planner License & Trial" else "P.I.C.K.Y. Planner Add-On Access",
                fontWeight = FontWeight.Bold,
                color = inkPrimary
            )
            Text(
                text = if (access.isUnlocked) {
                    if (standaloneMode) {
                        "✦ Permanently unlocked (${access.unlockCode ?: "Standalone License"}). Thank you for supporting Charity's 411 World!"
                    } else {
                        "✦ Permanently unlocked (${access.unlockCode ?: "Add-On License"}). Separate from NeuroOS core."
                    }
                } else {
                    if (standaloneMode) {
                        "14-Day Free Trial active (${access.remainingTrialDays()} days remaining). Enter your unlock pass below anytime for permanent offline access."
                    } else {
                        "14-Day Free Trial active (${access.remainingTrialDays()} days remaining). P.I.C.K.Y. Planner is an independent add-on (${PickyPlannerProducts.MONTHLY} / ${PickyPlannerProducts.LIFETIME}) kept separate from NeuroOS core."
                    }
                },
                fontSize = 12.sp,
                color = inkMuted
            )
            if (!access.isUnlocked) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = passInput,
                        onValueChange = { passInput = it; passMsg = null },
                        label = { Text("Unlock / Pilot Pass") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (PickyUnlockCodes.isValid(passInput)) {
                                onUpdateAccess(access.copy(isUnlocked = true, unlockCode = passInput.trim().uppercase()))
                                passMsg = "Unlocked!"
                            } else {
                                passMsg = "Try PICKY-PILOT-2026"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White)
                    ) { Text("Unlock") }
                }
                if (passMsg != null) Text(passMsg!!, color = accentMain, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    // Artist Credits & Attributions (Drop 2)
    PickyCreditsAndAttributionCard(
        accentMain = accentMain,
        cardBg = cardBg,
        inkPrimary = inkPrimary,
        inkMuted = inkMuted
    )
}
