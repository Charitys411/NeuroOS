package com.neuroos.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.PhoneCallback
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neuroos.shared.resources.*
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import kotlin.time.Duration.Companion.seconds

enum class AppView(val label: String, val kidsIcon: DrawableResource) {
    Home("Home", Res.drawable.neuro_kids_home),
    Overview("Overview", Res.drawable.neuro_kids_home),
    Launcher("Apps", Res.drawable.neuro_kids_apps),
    Dashboard("Data", Res.drawable.neuro_kids_trophy),
    Planner("Plan", Res.drawable.neuro_kids_plan),
    Stickers("Rewards", Res.drawable.neuro_kids_rewards),
    Routines("Routines", Res.drawable.neuro_kids_routines),
    Talk("Talk", Res.drawable.neuro_kids_talk),
    Finances("Money", Res.drawable.neuro_kids_rewards),
    Focus("Focus", Res.drawable.neuro_kids_focus),
    Sensory("Sensory", Res.drawable.neuro_kids_sensory),
    Themes("Themes", Res.drawable.neuro_kids_home),
    GuardianCall("Support", Res.drawable.neuro_kids_support),
    GuardianAI("Insights", Res.drawable.neuro_kids_support),
    MemorySetup("Brain", Res.drawable.neuro_kids_home),
    Profile("Profile", Res.drawable.neuro_kids_profile),
    Reflection("Reflect", Res.drawable.neuro_kids_sleep),
    About("About", Res.drawable.neuro_logo_primary)
}

@Composable
fun NeuroOsApp(
    storage: NeuroStoragePort,
    sensoryController: NeuroSensoryPort,
    speechManager: NeuroSpeechPort,
    billingManager: NeuroBillingPort,
    testerAccess: NeuroTesterAccessPort,
    uiSlots: NeuroPlatformUiSlots,
    homeSignal: Int = 0,
    incomingTesterCode: String? = null,
    onTesterCodeHandled: () -> Unit = {},
    onBackActionReady: ((() -> Boolean) -> Unit)? = null,
    initialView: AppView = AppView.Home,
    initialPlannerTab: Int = 0
) {
    DisposableEffect(Unit) {
        onDispose {
            speechManager.shutdown()
        }
    }

    val billingPremium by billingManager.isPremium.collectAsState()
    var testerPass by remember { mutableStateOf(testerAccess.parse(storage.loadTesterCode().orEmpty())) }
    val testerActive = testerPass?.isActive == true

    fun premiumNow(): Boolean =
        billingManager.pilotMode || (testerPass?.isActive == true) ||
            (billingPremium ?: storage.loadBillingPremium())

    var profile by remember {
        val loaded = storage.loadProfile().copy(isPremium = premiumNow())
        val sharedTokens = storage.loadSharedSparkTokens()
        val synced = if (sharedTokens != null && sharedTokens >= 0) loaded.copy(tokens = sharedTokens) else loaded
        mutableStateOf(synced)
    }
    var rewardTickets by remember { mutableStateOf(storage.loadRewardTickets()) }
    var lastPickyRevision by remember { mutableStateOf(storage.pickyStorageRevision()) }

    LaunchedEffect(Unit) {
        if (storage.loadSharedSparkTokens() == null) {
            storage.saveSharedSparkTokens(profile.tokens)
        }
    }

    // Live sync Spark Tokens earned in standalone P.I.C.K.Y. Planner <-> NeuroOS
    LaunchedEffect(storage) {
        while (true) {
            delay(2500L)
            val rev = storage.pickyStorageRevision()
            val shared = storage.loadSharedSparkTokens()
            if (rev > 0L && rev != lastPickyRevision) {
                lastPickyRevision = rev
                if (shared != null && shared != profile.tokens) {
                    val synced = profile.copy(tokens = shared)
                    profile = synced
                    storage.saveProfile(synced)
                }
            }
        }
    }

    LaunchedEffect(billingPremium, testerActive) {
        billingPremium?.let { storage.saveBillingPremium(it) }
        val premium = premiumNow()
        if (premium != profile.isPremium) {
            profile = profile.copy(isPremium = premium)
            storage.saveProfile(profile)
        }
    }

    fun redeemTesterCode(input: String): String {
        val pass = testerAccess.parse(input) ?: return "That code isn't valid. Please check it and try again."
        if (!pass.isActive) return "That tester code expired on ${pass.expiresOnLabel}."
        storage.saveTesterCode(pass.code)
        testerPass = pass
        return "Tester access active until ${pass.expiresOnLabel}. Thank you for testing NeuroOS!"
    }

    LaunchedEffect(incomingTesterCode) {
        val code = incomingTesterCode ?: return@LaunchedEffect
        uiSlots.showMessage(redeemTesterCode(code))
        onTesterCodeHandled()
    }

    val testerStatus = testerPass?.let { pass ->
        if (pass.isActive) "Registered tester (${pass.testerId}) • Premium free until ${pass.expiresOnLabel}"
        else "Tester access ended ${pass.expiresOnLabel}"
    }

    var view by remember { mutableStateOf(initialView) }
    var plannerInitialTab by remember { mutableIntStateOf(initialPlannerTab) }
    var selectedTaskId by remember { mutableStateOf(NeuroRepository.tasks.first().id) }
    val selectedTask = NeuroRepository.tasks.first { it.id == selectedTaskId }
    var session by remember { mutableStateOf(createFocusSession(selectedTask)) }
    var energyLogs by remember { mutableStateOf(storage.loadEnergyLogs()) }
    var showPaywall by remember { mutableStateOf(false) }

    // SensoryShield reactive state (drives system controls on Android AND real in-app filter/dimmer on Desktop/Web)
    var dndEnabled by remember { mutableStateOf(sensoryController.isDndActive()) }
    var grayscaleEnabled by remember { mutableStateOf(sensoryController.isGrayscaleEnabled()) }
    var brightnessLevel by remember { mutableIntStateOf(sensoryController.brightnessLevel()) }

    fun updateProfile(nextProfile: NeuroProfile) {
        profile = nextProfile
        storage.saveProfile(nextProfile)
        storage.saveSharedSparkTokens(nextProfile.tokens)
        val rev = storage.pickyStorageRevision()
        if (rev > 0L) lastPickyRevision = rev
    }

    fun speak(text: String) {
        if (profile.speechEnabled && !dndEnabled) {
            speechManager.speak(text)
        }
    }

    fun buySticker(sticker: Sticker) {
        if (profile.tokens >= 50 && !profile.stickers.contains(sticker.id)) {
            updateProfile(
                profile.copy(
                    tokens = profile.tokens - 50,
                    stickers = profile.stickers + sticker.id
                )
            )
            speak("You got a new sticker: ${sticker.name}!")
        }
    }

    fun redeemReward(title: String, cost: Int) {
        if (profile.tokens < cost) {
            speak("You need ${cost - profile.tokens} more tokens for $title")
            return
        }
        updateProfile(profile.copy(tokens = (profile.tokens - cost).coerceAtLeast(0)))
        val ticket = RewardFulfillmentTicket(
            id = "rt_${currentTimeMillis()}",
            rewardTitle = title,
            tokenCost = cost,
            status = "pending",
            redeemedAtMillis = currentTimeMillis()
        )
        val next = listOf(ticket) + rewardTickets
        rewardTickets = next
        storage.saveRewardTickets(next)
        speak("Redeemed $title for $cost tokens! Ticket created for parent fulfillment.")
    }

    fun fulfillRewardTicket(ticketId: String, note: String) {
        val next = rewardTickets.map {
            if (it.id == ticketId) it.copy(
                status = "fulfilled",
                fulfilledAtMillis = currentTimeMillis(),
                parentNote = note
            ) else it
        }
        rewardTickets = next
        storage.saveRewardTickets(next)
        speak("Reward ticket marked fulfilled!")
    }

    LaunchedEffect(session.status) {
        when (session.status) {
            SessionStatus.Transitioning -> speak("Transition period starting. Take a deep breath.")
            SessionStatus.Active -> speak("Focus session started. Let's work on ${session.taskTitle}.")
            SessionStatus.Complete -> speak("Great job! Session complete. You've earned tokens!")
            else -> Unit
        }
    }

    LaunchedEffect(session.transitionSeconds) {
        if (session.status == SessionStatus.Transitioning && session.transitionSeconds == 5) {
            speak("Five seconds left. Ready to begin?")
        }
    }

    fun selectTask(task: StudyTask) {
        selectedTaskId = task.id
        session = createFocusSession(task)
    }

    fun logEnergy(level: Int) {
        val nextLogs = (energyLogs + EnergyEntry(level)).takeLast(500)
        energyLogs = nextLogs
        storage.saveEnergyLogs(nextLogs)
    }

    fun logUsage(packageName: String) {
        val (day, hour) = currentDayOfWeekAndHour()
        val existing = profile.usageLogs.find { it.packageName == packageName && it.dayOfWeek == day && it.hourOfDay == hour }
        val nextLogs = if (existing != null) {
            profile.usageLogs.map { if (it == existing) it.copy(count = it.count + 1) else it }
        } else {
            profile.usageLogs + UsageLog(packageName, day, hour)
        }
        updateProfile(profile.copy(usageLogs = nextLogs))
    }

    fun completeStep() {
        if (session.activeStepIndex < session.totalSteps) {
            session = reduceSession(session, SessionAction.CompleteStep)
            updateProfile(profile.copy(tokens = profile.tokens + 10))
        }
    }

    LaunchedEffect(session.status, session.remainingSeconds, session.transitionSeconds) {
        if ((session.status == SessionStatus.Active && session.remainingSeconds > 0) ||
            (session.status == SessionStatus.Transitioning && session.transitionSeconds > 0)
        ) {
            delay(1.seconds)
            session = reduceSession(session, SessionAction.Tick())
        }
    }

    LaunchedEffect(homeSignal) {
        if (homeSignal > 0) {
            showPaywall = false
            view = AppView.Home
        }
    }

    SideEffect {
        onBackActionReady?.invoke {
            when {
                showPaywall -> {
                    showPaywall = false
                    true
                }
                view != AppView.Home -> {
                    view = AppView.Home
                    true
                }
                else -> false
            }
        }
    }

    val grayscaleModifier = if (!sensoryController.supportsSystemControls && grayscaleEnabled) {
        Modifier.drawWithContent {
            val matrix = ColorMatrix().apply { setToSaturation(0f) }
            val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(matrix) }
            drawIntoCanvas { canvas ->
                canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), paint)
                drawContent()
                canvas.restore()
            }
        }
    } else Modifier

    MaterialTheme(colorScheme = colorSchemeFor(profile, isSystemInDarkTheme())) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(grayscaleModifier)
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding()
        ) {
            if (showPaywall) {
                PaywallScreen(
                    onSubscribeMonthly = {
                        billingManager.launchMonthlyPurchase()
                        showPaywall = false
                    },
                    onBuyLifetime = {
                        billingManager.launchLifetimePurchase()
                        showPaywall = false
                    },
                    onRestore = {
                        billingManager.restorePurchases()
                        showPaywall = false
                    },
                    testerStatus = testerStatus,
                    onRedeemTesterCode = { code ->
                        redeemTesterCode(code).also {
                            if (testerPass?.isActive == true) showPaywall = false
                        }
                    },
                    onClose = { showPaywall = false }
                )
            } else if (profile.themeMode == AppThemeMode.Kids && (view == AppView.Home || view == AppView.Dashboard)) {
                KidsDashboard(
                    profile = profile,
                    onViewChange = { view = it },
                    onStartSession = {
                        session = reduceSession(createFocusSession(selectedTask), SessionAction.StartTransition())
                        view = AppView.Focus
                    },
                    onLogEnergy = ::logEnergy,
                    onProfileChange = ::updateProfile
                )
            } else if (profile.themeMode == AppThemeMode.Adult && (view == AppView.Home || view == AppView.Dashboard)) {
                AdultDashboard(
                    profile = profile,
                    onViewChange = { view = it },
                    onStartSession = {
                        session = reduceSession(createFocusSession(selectedTask), SessionAction.StartTransition())
                        view = AppView.Focus
                    },
                    energyLogs = energyLogs,
                    onLogEnergy = ::logEnergy,
                    onProfileChange = ::updateProfile
                )
            } else {
                Row(Modifier.fillMaxSize()) {
                    NeuroNavigationRail(
                        current = view,
                        onSelect = { view = it },
                        profile = profile
                    )

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (profile.sensoryProfile.id == "calm" && profile.themeMode != AppThemeMode.Kids) {
                            val bgRes = when (view) {
                                AppView.Home -> Res.drawable.bg_neuro_circuit_01
                                AppView.Overview, AppView.Dashboard -> Res.drawable.bg_neuro_circuit_02
                                AppView.Focus -> Res.drawable.bg_neuro_circuit_03
                                else -> null
                            }
                            CyberBackgroundPattern(
                                modifier = Modifier.matchParentSize(),
                                backgroundPainter = bgRes?.let { painterResource(it) }
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TopBar(view = view, profile = profile, session = session)

                            Box(modifier = Modifier.weight(1f)) {
                                when (view) {
                                    AppView.Overview -> OverviewScreen()
                                    AppView.Home -> HomeScreen(
                                        selectedTask = selectedTask,
                                        onStart = {
                                            session = reduceSession(createFocusSession(selectedTask), SessionAction.StartTransition())
                                            view = AppView.Focus
                                        },
                                        onSelectTask = ::selectTask,
                                        speak = ::speak,
                                        profile = profile,
                                        onNavigate = { view = it },
                                        onOpenPickyPlanner = {
                                            plannerInitialTab = 1
                                            view = AppView.Planner
                                        }
                                    )

                                    AppView.Launcher -> uiSlots.appLauncherSlot(session, profile) { logUsage(it) }

                                    AppView.Dashboard -> DashboardScreen(
                                        energyLogs = energyLogs,
                                        onLogEnergy = ::logEnergy,
                                        speak = ::speak
                                    )

                                    AppView.Planner -> PlannerScreen(
                                        storage = storage,
                                        speak = ::speak,
                                        isPremium = profile.isPremium,
                                        onGoPremium = { showPaywall = true },
                                        onVoiceConfigChanged = speechManager::configureVoice,
                                        onEarnSparkTokens = { delta ->
                                            updateProfile(profile.copy(tokens = profile.tokens + delta))
                                        },
                                        initialTab = plannerInitialTab
                                    )

                                    AppView.Stickers -> StickerBookScreen(
                                        profile = profile,
                                        rewardTickets = rewardTickets,
                                        onBuySticker = ::buySticker,
                                        onRedeemReward = ::redeemReward,
                                        onFulfillTicket = ::fulfillRewardTicket,
                                        speak = ::speak
                                    )

                                    AppView.Routines -> RoutineBoardScreen(
                                        onEarnTokens = { updateProfile(profile.copy(tokens = profile.tokens + 10)) },
                                        speak = ::speak,
                                        isPremium = profile.isPremium,
                                        onGoPremium = { showPaywall = true }
                                    )

                                    AppView.Talk -> CommunicationBoardScreen(
                                        profile = profile,
                                        speak = ::speak,
                                        isPremium = profile.isPremium,
                                        onGoPremium = { showPaywall = true }
                                    )

                                    AppView.Finances -> FinanceScreen(speak = ::speak)

                                    AppView.Focus -> FocusScreen(
                                        task = selectedTask,
                                        session = session,
                                        onStartOrResume = {
                                            session = reduceSession(
                                                session,
                                                if (session.status == SessionStatus.Ready) SessionAction.Start() else SessionAction.Resume
                                            )
                                        },
                                        onPause = { session = reduceSession(session, SessionAction.Pause) },
                                        onCompleteStep = { completeStep() },
                                        onCompleteSession = {
                                            session = reduceSession(session, SessionAction.CompleteSession())
                                            view = AppView.Reflection
                                        },
                                        onOpenSensory = { view = AppView.Sensory },
                                        onReflect = { view = AppView.Reflection },
                                        onGameReward = { updateProfile(profile.copy(tokens = profile.tokens + 50)) },
                                        speak = ::speak
                                    )

                                    AppView.Sensory -> SensoryScreen(
                                        profile = profile,
                                        onProfileChange = ::updateProfile,
                                        controller = sensoryController,
                                        dndEnabled = dndEnabled,
                                        grayscaleEnabled = grayscaleEnabled,
                                        brightnessLevel = brightnessLevel,
                                        onDndChange = {
                                            dndEnabled = it
                                            sensoryController.setDoNotDisturb(it)
                                        },
                                        onGrayscaleChange = {
                                            grayscaleEnabled = it
                                            sensoryController.setGrayscale(it)
                                        },
                                        onBrightnessChange = {
                                            brightnessLevel = it
                                            sensoryController.setBrightness(it)
                                        }
                                    )

                                    AppView.Themes -> ThemeMatrixScreen(profile = profile, onProfileChange = ::updateProfile)

                                    AppView.GuardianCall -> {
                                        if (profile.isPremium) uiSlots.guardianCallSlot { view = AppView.Home }
                                        else showPaywall = true
                                    }

                                    AppView.GuardianAI -> {
                                        if (profile.isPremium) GuardianAiScreen(profile = profile, energyLogs = energyLogs, isPremium = true, onGoPremium = {})
                                        else showPaywall = true
                                    }

                                    AppView.MemorySetup -> MemoryNeedsScreen(
                                        profile = profile,
                                        onUpdateNeed = { id, enabled ->
                                            val nextNeeds = profile.memoryNeeds.map {
                                                if (it.id == id) it.copy(enabled = enabled) else it
                                            }
                                            updateProfile(profile.copy(memoryNeeds = nextNeeds))
                                        }
                                    )

                                    AppView.Profile -> ProfileScreen(
                                        profile = profile,
                                        onProfileChange = ::updateProfile,
                                        testerStatus = testerStatus,
                                        onRedeemTesterCode = ::redeemTesterCode,
                                        storage = storage,
                                        onReloadFromBackup = {
                                            profile = storage.loadProfile().copy(isPremium = premiumNow())
                                            energyLogs = storage.loadEnergyLogs()
                                        }
                                    )

                                    AppView.Reflection -> ReflectionScreen(
                                        session = session,
                                        onSave = {
                                            session = reduceSession(session, SessionAction.Reflect(it))
                                        }
                                    )

                                    AppView.About -> AboutScreen(bannerSlot = uiSlots.missionBannerSlot)
                                }
                            }
                        }
                    }
                }
            }

            // In-app Visual Comfort Dimmer overlay for Desktop & Web (when system brightness API isn't available)
            if (!sensoryController.supportsSystemControls && brightnessLevel < 100) {
                val dimAlpha = ((100 - brightnessLevel) / 100f * 0.65f).coerceIn(0f, 0.65f)
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimAlpha))
                )
            }
        }
    }
}

@Composable
private fun NeuroNavigationRail(current: AppView, onSelect: (AppView) -> Unit, profile: NeuroProfile) {
    val isKids = profile.themeMode == AppThemeMode.Kids
    val containerColor = if (isKids) Color(0xFF0A192F) else Color(0xFF050811)

    NavigationRail(
        modifier = Modifier
            .fillMaxHeight()
            .width(if (isKids) 110.dp else 96.dp),
        containerColor = containerColor,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .testTag("nav_rail_column"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))

            Image(
                painter = painterResource(Res.drawable.neuro_logo_n_standalone),
                contentDescription = "NeuroOS Branding",
                modifier = Modifier
                    .size(if (isKids) 64.dp else 52.dp)
                    .padding(4.dp)
            )

            Spacer(Modifier.height(24.dp))

            val displayedItems = if (isKids) {
                listOf(
                    AppView.Home, AppView.Talk, AppView.Routines, AppView.Launcher,
                    AppView.Stickers, AppView.Planner, AppView.Focus, AppView.Sensory,
                    AppView.GuardianCall, AppView.GuardianAI, AppView.Reflection, AppView.Profile
                )
            } else {
                AppView.entries
            }

            displayedItems.forEach { item ->
                val isSelected = current == item
                NavigationRailItem(
                    selected = isSelected,
                    onClick = { onSelect(item) },
                    modifier = Modifier
                        .heightIn(min = if (isKids) 84.dp else 72.dp)
                        .testTag("nav_${item.name}")
                        .semantics { contentDescription = item.label },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    ),
                    icon = {
                        val iconColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

                        Box(
                            modifier = Modifier
                                .size(if (isKids) 56.dp else 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .then(
                                    if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                                    else Modifier.border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isKids) {
                                Image(
                                    painter = painterResource(item.kidsIcon),
                                    contentDescription = null,
                                    modifier = Modifier.size(38.dp)
                                )
                            } else {
                                val vector = when (item) {
                                    AppView.Home -> Icons.Default.RocketLaunch
                                    AppView.Overview -> Icons.Default.Dashboard
                                    AppView.Launcher -> Icons.Default.Apps
                                    AppView.Dashboard -> Icons.Default.Analytics
                                    AppView.Planner -> Icons.AutoMirrored.Filled.EventNote
                                    AppView.Stickers -> Icons.Default.Stars
                                    AppView.Routines -> Icons.Default.History
                                    AppView.Talk -> Icons.AutoMirrored.Filled.Chat
                                    AppView.Finances -> Icons.Default.AccountBalanceWallet
                                    AppView.Focus -> Icons.Default.FilterCenterFocus
                                    AppView.Sensory -> Icons.Default.Tune
                                    AppView.Themes -> Icons.Default.Palette
                                    AppView.GuardianCall -> Icons.AutoMirrored.Filled.PhoneCallback
                                    AppView.GuardianAI -> Icons.Default.AutoAwesome
                                    AppView.MemorySetup -> Icons.Default.SettingsSuggest
                                    AppView.Profile -> Icons.Default.Person
                                    AppView.Reflection -> Icons.Default.AutoGraph
                                    AppView.About -> Icons.AutoMirrored.Filled.Help
                                }
                                Icon(
                                    imageVector = vector,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = iconColor
                                )
                            }
                        }
                    },
                    label = {
                        Text(
                            text = if (isKids) item.label.take(8) else item.label,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = if (isKids) 12.sp else 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    },
                    alwaysShowLabel = true
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun TopBar(view: AppView, profile: NeuroProfile, session: FocusSession) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(Res.drawable.neuro_logo_n_standalone),
            contentDescription = "Logo",
            modifier = Modifier.size(44.dp)
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            val segmentLabel = when (profile.themeMode) {
                AppThemeMode.Kids -> "KIDS EXPLORER"
                AppThemeMode.Teens -> "TEEN VELOCITY"
                AppThemeMode.Work -> "EXECUTIVE WORK"
                else -> profile.studentSegment.uppercase()
            }
            Text(
                text = "NeuroOS • $segmentLabel",
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
            Text(
                text = when (view) {
                    AppView.Overview -> "Overview"
                    AppView.Home -> "Today"
                    AppView.Launcher -> "Toolbox"
                    AppView.Dashboard -> "NeuroStats"
                    AppView.Planner -> "NeuroPlanner"
                    AppView.Stickers -> "Reward Shop"
                    AppView.Routines -> "Daily Routines"
                    AppView.Talk -> "Talk Board"
                    AppView.Finances -> "Executive Finance"
                    AppView.Focus -> "FocusFrame"
                    AppView.Sensory -> "SensoryShield"
                    AppView.Themes -> "ThemeMatrix"
                    AppView.GuardianCall -> "Guardian Link"
                    AppView.GuardianAI -> "AI Guardian"
                    AppView.MemorySetup -> "External Brain"
                    AppView.Profile -> "NeuroProfile"
                    AppView.Reflection -> "Reflection"
                    AppView.About -> "Our Mission"
                },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(profile.sensoryProfile.label)
                StatusPill(session.status.name.lowercase())

                Spacer(Modifier.weight(1f))

                Surface(
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("✧", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Black)
                        Spacer(Modifier.width(4.dp))
                        Text(profile.tokens.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
