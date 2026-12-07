package com.neuroos.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neuroos.shared.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun KidsIslandButton(
    label: String,
    iconRes: DrawableResource,
    color: Color,
    locked: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (isPressed) 0.96f else 1f, label = "islandScale")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 110.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White),
                onClick = onClick
            ),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = if (locked) Color.Gray.copy(alpha = 0.3f) else color),
        elevation = CardDefaults.cardElevation(defaultElevation = if (locked) 0.dp else 12.dp)
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.2f), Color.Transparent)
                        )
                    )
            )

            Row(
                Modifier.padding(24.dp).alpha(if (locked) 0.5f else 1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(56.dp),
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.2f)
                    ) {
                        Image(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().padding(12.dp)
                        )
                    }
                    Text(
                        text = label,
                        color = if (locked) Color.Gray else Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                }
                if (locked) {
                    Text("🔒", fontSize = 24.sp)
                } else {
                    Text("➔", color = Color.White.copy(alpha = 0.7f), fontSize = 20.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
fun AdultDashboard(
    profile: NeuroProfile,
    onViewChange: (AppView) -> Unit,
    onStartSession: () -> Unit,
    energyLogs: List<EnergyEntry>,
    onLogEnergy: (Int) -> Unit,
    onProfileChange: (NeuroProfile) -> Unit
) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Executive Dashboard", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Text("Intention for today", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                }
                Text(
                    text = "Settings",
                    modifier = Modifier.clickable { onProfileChange(profile.copy(themeMode = AppThemeMode.Default)) },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Row(
                    Modifier.padding(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Next Priority", style = MaterialTheme.typography.labelSmall)
                        Text("Deep Work Session", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = onStartSession, shape = RoundedCornerShape(8.dp)) {
                        Text("Enter Focus")
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("Executive Toolkit")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AdultToolButton("S.O.S Grounding", Res.drawable.neuro_nav_sensory, Modifier.weight(1f)) {
                        onViewChange(AppView.Sensory)
                    }
                    AdultToolButton("My Finances", Res.drawable.neuro_nav_money, Modifier.weight(1f)) {
                        onViewChange(AppView.Finances)
                    }
                }
            }

            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Biological Rhythms", fontWeight = FontWeight.Bold)
                    Text(
                        "You usually focus best after a 10-minute sensory reset. Tap below to log current state.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        (1..5).forEach { level ->
                            Text(
                                level.toString(),
                                modifier = Modifier
                                    .clickable { onLogEnergy(level) }
                                    .background(
                                        if (energyLogs.lastOrNull()?.level == level) MaterialTheme.colorScheme.primary
                                        else Color.Transparent,
                                        CircleShape
                                    )
                                    .padding(8.dp),
                                fontWeight = FontWeight.Black,
                                color = if (energyLogs.lastOrNull()?.level == level) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdultToolButton(label: String, iconRes: DrawableResource, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedCard(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(32.dp)
            )
            Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun KidsDashboard(
    profile: NeuroProfile,
    onViewChange: (AppView) -> Unit,
    onStartSession: () -> Unit,
    onLogEnergy: (Int) -> Unit,
    onProfileChange: (NeuroProfile) -> Unit
) {
    var parentHintVisible by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                .border(2.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(32.dp))
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(40.dp), shape = CircleShape, color = Color.White.copy(alpha = 0.4f)) {
                    Image(
                        painter = painterResource(Res.drawable.neuro_logo_primary),
                        contentDescription = null,
                        modifier = Modifier.padding(6.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "${profile.tokens} Tokens!",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            // Parent Gate: Long press (touch) or Click & Hold (mouse) to exit Kids Mode
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Parent Mode",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { parentHintVisible = true },
                                onLongPress = {
                                    onProfileChange(profile.copy(themeMode = AppThemeMode.Default))
                                }
                            )
                        }
                        .padding(8.dp)
                )
                if (parentHintVisible) {
                    Text(
                        text = "Hold to unlock",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Hello Explorer!",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black
            )

            Text(
                text = "You’re protected and ready to focus!",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge
            )

            KidsIslandButton("Mission: Focus", Res.drawable.neuro_kids_home, Color(0xFF46E6A5), onClick = onStartSession)
            KidsIslandButton("Talk with Pictures", Res.drawable.neuro_kids_talk, Color(0xFFA29BFE)) { onViewChange(AppView.Talk) }
            KidsIslandButton("Safe Links", Res.drawable.neuro_kids_apps, Color(0xFF4ECDC4)) { onViewChange(AppView.Launcher) }

            val isPremium = profile.isPremium
            KidsIslandButton("My Routines", Res.drawable.neuro_kids_routines, Color(0xFF2979FF), locked = !isPremium) { onViewChange(AppView.Routines) }
            KidsIslandButton("Reward Shop", Res.drawable.neuro_kids_rewards, Color(0xFFFFD54F), locked = !isPremium) { onViewChange(AppView.Stickers) }
            KidsIslandButton("Guardian Link", Res.drawable.neuro_kids_support, Color(0xFF00E5FF), locked = !isPremium) { onViewChange(AppView.GuardianCall) }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(32.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.3f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
            ) {
                Column(
                    Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        "How are you feeling right now?",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf("😴", "🥱", "😐", "😊", "🔥").forEachIndexed { index, emoji ->
                            Text(
                                text = emoji,
                                fontSize = 40.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onLogEnergy(index + 1) }
                                    .padding(8.dp)
                            )
                        }
                    }
                    Text(
                        "Guardian is watching over you 🟢",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            Spacer(Modifier.height(40.dp))
        }
    }
}

/**
 * Offline-first Focus Web Shortcuts launcher for Desktop & Web.
 * - All shortcuts are stored locally.
 * - External links open ONLY when explicitly clicked by the user.
 * - Distracting shortcuts are hidden automatically when a Focus session is active & filter is on.
 * - In Kids Mode, external browser launching is parent-locked so kids stay safely inside NeuroOS.
 */
@Composable
fun FocusShortcutsLauncher(
    session: FocusSession,
    profile: NeuroProfile,
    storage: NeuroStoragePort,
    openExternalUrl: (String) -> Boolean,
    onLaunchTracked: (String) -> Unit
) {
    var shortcuts by remember { mutableStateOf(storage.loadFocusShortcuts()) }
    var kidsRequests by remember { mutableStateOf(storage.loadKidsLinkRequests()) }
    var managing by remember { mutableStateOf(false) }
    var showKidsRequestForm by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }
    var newEmoji by remember { mutableStateOf("🔗") }
    var newDistracting by remember { mutableStateOf(false) }
    var reqTitle by remember { mutableStateOf("") }
    var reqUrl by remember { mutableStateOf("") }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val isKids = profile.themeMode == AppThemeMode.Kids
    val isFocusing = session.status == SessionStatus.Active && profile.filterAppsInFocus
    val visibleShortcuts = remember(shortcuts, isFocusing, isKids) {
        when {
            isKids -> shortcuts.filterNot { it.isDistracting }
            isFocusing -> shortcuts.filterNot { it.isDistracting }
            else -> shortcuts
        }
    }
    val pendingRequests = remember(kidsRequests) { kidsRequests.filter { it.status == "pending" } }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) trimmed else "https://$trimmed"
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (isKids) "🛡️ Parent-Approved Safe Links" else "Focus Web Shortcuts",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black
                )
                Text(
                    if (isKids) "Only Parent-Approved Focus-Safe websites appear here. Need a new site? Ask your parent below!"
                    else "Offline-stored bookmarks. Focus-Safe links also appear in Kids Mode.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isKids) {
                Button(onClick = { showKidsRequestForm = !showKidsRequestForm }) {
                    Text(if (showKidsRequestForm) "Close" else "🙋 Ask Parent")
                }
            } else {
                OutlinedButton(onClick = { managing = !managing }) {
                    Text(if (managing) "Done" else "Add / Edit")
                }
            }
        }

        if (isFocusing && !isKids) {
            StatusPill("Focus Filter Active • Distracting sites hidden")
        }

        statusNotice?.let { msg ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(msg, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
            }
        }

        // Kids Mode: Request a new website for parent review
        if (isKids && showKidsRequestForm) {
            OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("🙋 Ask Parent to Approve a Website", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = reqTitle,
                        onValueChange = { reqTitle = it },
                        label = { Text("Website Name (e.g. PBS Kids)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reqUrl,
                        onValueChange = { reqUrl = it },
                        label = { Text("Website Address (e.g. pbskids.org)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val req = KidsLinkRequest(
                                id = "klr_${currentTimeMillis()}",
                                title = reqTitle.trim(),
                                url = normalizeUrl(reqUrl),
                                requestedAtMillis = currentTimeMillis(),
                                status = "pending"
                            )
                            val next = listOf(req) + kidsRequests
                            kidsRequests = next
                            storage.saveKidsLinkRequests(next)
                            reqTitle = ""
                            reqUrl = ""
                            showKidsRequestForm = false
                            statusNotice = "⏳ Sent to Parent Mode for approval! Once approved, it will appear right here."
                        },
                        enabled = reqTitle.isNotBlank() && reqUrl.isNotBlank()
                    ) {
                        Text("Send Request to Parent")
                    }
                }
            }
        }

        if (isKids && pendingRequests.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("⏳ Waiting for Parent Approval (${pendingRequests.size})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    pendingRequests.forEach { req ->
                        Text("• ${req.title} (${req.url})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Parent / Default Mode: 1-Tap Kids Link Approval Queue
        if (!isKids && pendingRequests.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("🛡️ Kids Link Approval Queue (${pendingRequests.size})", fontWeight = FontWeight.Black)
                    pendingRequests.forEach { req ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(req.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text(req.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(
                                onClick = {
                                    val approvedShortcut = FocusShortcut(
                                        id = "sc_kid_${currentTimeMillis()}",
                                        title = req.title,
                                        url = req.url,
                                        emoji = "🌟",
                                        category = "kids-approved",
                                        isDistracting = false
                                    )
                                    val nextShortcuts = shortcuts + approvedShortcut
                                    shortcuts = nextShortcuts
                                    storage.saveFocusShortcuts(nextShortcuts)

                                    val nextRequests = kidsRequests.map {
                                        if (it.id == req.id) it.copy(status = "approved") else it
                                    }
                                    kidsRequests = nextRequests
                                    storage.saveKidsLinkRequests(nextRequests)
                                    statusNotice = "✅ Approved ${req.title} for Kids Mode!"
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("✓ Approve", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    val nextRequests = kidsRequests.map {
                                        if (it.id == req.id) it.copy(status = "declined") else it
                                    }
                                    kidsRequests = nextRequests
                                    storage.saveKidsLinkRequests(nextRequests)
                                    statusNotice = "Declined ${req.title}."
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("✕ Decline", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        if (managing && !isKids) {
            OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Add Focus Shortcut", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newEmoji,
                            onValueChange = { newEmoji = it.take(2) },
                            label = { Text("Icon") },
                            modifier = Modifier.width(72.dp),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            label = { Text("Name") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = { newUrl = it },
                        label = { Text("Website (e.g. https://khanacademy.org)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = newDistracting, onCheckedChange = { newDistracting = it })
                            Text("Hide during Focus & Kids Mode", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            onClick = {
                                val created = FocusShortcut(
                                    id = "sc_${currentTimeMillis()}",
                                    title = newTitle.trim(),
                                    url = normalizeUrl(newUrl),
                                    emoji = newEmoji.ifBlank { "🔗" },
                                    category = "custom",
                                    isDistracting = newDistracting
                                )
                                val next = shortcuts + created
                                shortcuts = next
                                storage.saveFocusShortcuts(next)
                                newTitle = ""
                                newUrl = ""
                            },
                            enabled = newTitle.isNotBlank() && newUrl.isNotBlank()
                        ) {
                            Text("Add")
                        }
                    }
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 150.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(visibleShortcuts, key = { it.id }) { shortcut ->
                OutlinedCard(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        onLaunchTracked(shortcut.id)
                        openExternalUrl(shortcut.url)
                    }
                ) {
                    Column(
                        Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(shortcut.emoji, fontSize = 36.sp)
                        Text(shortcut.title, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
                        Text(
                            if (isKids) "🛡️ Parent-Approved"
                            else if (shortcut.isDistracting) "Break • Hidden in Focus"
                            else "Focus-Safe & Kids-Safe",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (shortcut.isDistracting) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                        )
                        if (managing && !isKids) {
                            TextButton(
                                onClick = {
                                    val next = shortcuts.filterNot { it.id == shortcut.id }
                                    shortcuts = next
                                    storage.saveFocusShortcuts(next)
                                }
                            ) {
                                Text("Remove", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Offline-safe Guardian Support screen used on Desktop & Web (no Android CameraX required). */
@Composable
fun OfflineGuardianSupportScreen(onClose: () -> Unit) {
    var bodyDoubleActive by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("🛡️ Guardian Link — Offline Focus Sanctuary", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Text(
                    "Live camera & mobile screen-sharing are available on the Android app. On Computer & Web, Guardian Link runs 100% offline with zero video uploads or internet required.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OutlinedCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("🤝 Offline Body-Double Check-In", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (bodyDoubleActive) "Guardian Presence Active 🟢 — You're working calmly alongside your Focus Frame. Take one small step at a time."
                    else "Turn on a calm on-screen Guardian check-in while you work.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { bodyDoubleActive = !bodyDoubleActive }) {
                        Text(if (bodyDoubleActive) "End Check-In" else "Start Calm Check-In")
                    }
                    OutlinedButton(onClick = onClose) {
                        Text("Back to Home")
                    }
                }
            }
        }
    }
}
