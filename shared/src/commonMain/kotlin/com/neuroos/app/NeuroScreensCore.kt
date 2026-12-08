package com.neuroos.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.neuroos.app.planner.PickyPlannerHost

@Composable
fun PlannerScreen(
    storage: NeuroStoragePort,
    speak: (String) -> Unit,
    isPremium: Boolean,
    onGoPremium: () -> Unit,
    onVoiceConfigChanged: ((voiceId: String, speed: Float) -> Unit)? = null,
    onEarnSparkTokens: ((Int) -> Unit)? = null,
    initialTab: Int = 0
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) } // 0 = NeuroPlanner, 1 = P.I.C.K.Y. Planner
    val pickyAccess = remember(selectedTab) { storage.loadPickyAccess() }
    val pickyBadge = when {
        pickyAccess.isUnlocked -> "Unlocked"
        pickyAccess.isActive() -> "${pickyAccess.remainingTrialDays()}d left"
        pickyAccess.isTrialExpired() -> "Unlock"
        else -> "14d Trial"
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Sleek centered switcher between NeuroOS Energy Planner and P.I.C.K.Y. Planner
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val isNeuro = selectedTab == 0
                Surface(
                    color = if (isNeuro) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isNeuro) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedTab = 0 }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            "📅 NeuroPlanner",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isNeuro) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                val isPicky = selectedTab == 1
                val sageAccent = Color(0xFF7A9E7E)
                Surface(
                    color = if (isPicky) sageAccent else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isPicky) sageAccent else sageAccent.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            selectedTab = 1
                            speak("P.I.C.K.Y. Planner")
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                    ) {
                        Text(
                            "🌿 P.I.C.K.Y.",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isPicky) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            color = if (isPicky) Color.White.copy(alpha = 0.22f) else sageAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                pickyBadge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isPicky) Color.White else sageAccent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        if (selectedTab == 1) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Color(0xFF7A9E7E).copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            ) {
                PickyPlannerHost(
                    storage = storage,
                    speak = speak,
                    onVoiceConfigChanged = onVoiceConfigChanged,
                    onEarnSparkTokens = onEarnSparkTokens
                )
            }
        } else {
            val items = NeuroRepository.weeklyPlanner
            val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri")

            Column(
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
            ) {
                // Slim 1-tap banner to open the standalone P.I.C.K.Y. Planner notebook add-on
                Surface(
                    color = Color(0xFF7A9E7E).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFF7A9E7E).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedTab = 1
                            speak("Opening P.I.C.K.Y. Planner")
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("🌿", fontSize = 22.sp)
                        Column(Modifier.weight(1f)) {
                            Text(
                                "P.I.C.K.Y. Planner Add-On ($pickyBadge)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Personalize It. Change It. Keep it You. — Mood covers, trackers, notes & stickers.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "Open →",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF5D8362)
                        )
                    }
                }

                SectionTitle("Energy-Aware Weekly Plan")

                days.forEachIndexed { index, day ->
                    val isLocked = index > 1 && !isPremium
                    val dayItems = items.filter { it.day == day }
                    val totalEnergy = dayItems.sumOf { it.energyCost }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.alpha(if (isLocked) 0.4f else 1f)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(day, modifier = Modifier.clickable { if (!isLocked) speak(day) }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (isLocked) Text("🔒", fontSize = 12.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Day Energy:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("🔋" + "⚡".repeat(totalEnergy), fontSize = 12.sp)
                            }
                        }

                        if (isLocked) {
                            Card(
                                modifier = Modifier.fillMaxWidth().height(80.dp).clickable(onClick = onGoPremium),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Unlock Full Week with Premium", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            dayItems.forEach { item ->
                                PlannerCard(item, speak)
                            }

                            if (dayItems.isEmpty()) {
                                Text(
                                    text = "No tasks scheduled.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlannerCard(item: PlannerItem, speak: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { speak(item.title) },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(
                        when (item.energyCost) {
                            in 1..2 -> Color(0xFF46E6A5)
                            3 -> Color(0xFFFFD54F)
                            else -> Color(0xFFFF647C)
                        }
                    )
            )

            Column(Modifier.weight(1f)) {
                Text(item.title, fontWeight = FontWeight.Bold)
                Text("Cost: ${item.energyCost} energy units", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            }

            if (item.completed) {
                Text("✅", fontSize = 20.sp)
            }
        }
    }
}

@Composable
fun CommunicationBoardScreen(profile: NeuroProfile, speak: (String) -> Unit, isPremium: Boolean, onGoPremium: () -> Unit) {
    val cards = NeuroRepository.getTalkCards(profile.themeMode)

    val categoryTitle = when (profile.themeMode) {
        AppThemeMode.Kids -> "Pediatric Tactile Talk Board (Ages 4-13)"
        AppThemeMode.Teens -> "Teen Expressive Communication"
        AppThemeMode.Work -> "Executive Non-Verbal & Focus Nudges"
        else -> "Tactile Communication Board (AAC)"
    }

    Column(verticalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle(categoryTitle)
        Text(
            text = "Tap any picture card to hear the word, phonics, and vocal sound!",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            cards.forEachIndexed { index, card ->
                val isLocked = index >= 6 && !isPremium
                CommunicationItem(card, speak, isLocked, onGoPremium)
            }
        }
    }
}

@Composable
fun CommunicationItem(card: TalkCard, speak: (String) -> Unit, isLocked: Boolean, onGoPremium: () -> Unit) {
    Card(
        modifier = Modifier
            .size(135.dp)
            .clickable {
                if (isLocked) onGoPremium()
                else speak("${card.phonics}... ${card.word}!")
            },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isLocked) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isLocked) 0.dp else 4.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
    ) {
        Column(
            Modifier.fillMaxSize().padding(10.dp).alpha(if (isLocked) 0.4f else 1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isLocked) {
                Text("🔒", fontSize = 40.sp)
                Text("Premium", style = MaterialTheme.typography.labelSmall)
            } else {
                Text(card.emoji, fontSize = 52.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = card.word,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun RoutineBoardScreen(onEarnTokens: () -> Unit, speak: (String) -> Unit, isPremium: Boolean, onGoPremium: () -> Unit) {
    val boards = listOf(RoutineRepository.pottyTraining, RoutineRepository.morningSpark)
    var activeBoard by remember { mutableStateOf(boards.first()) }
    var completedSteps by remember { mutableStateOf(setOf<String>()) }

    Column(verticalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle("Velcro Routine Board")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            boards.forEachIndexed { index, board ->
                val isBoardLocked = index > 0 && !isPremium
                FilterChip(
                    selected = activeBoard.id == board.id,
                    onClick = {
                        if (isBoardLocked) onGoPremium()
                        else {
                            activeBoard = board
                            completedSteps = emptySet()
                        }
                    },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(board.title)
                            if (isBoardLocked) Text("🔒", fontSize = 10.sp)
                        }
                    }
                )
            }
        }

        activeBoard.steps.forEach { step ->
            val isDone = completedSteps.contains(step.id)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 80.dp)
                    .clickable {
                        if (!isDone) {
                            completedSteps += step.id
                            onEarnTokens()
                            speak("Good job! You finished ${step.title}")
                        }
                    },
                colors = CardDefaults.cardColors(
                    containerColor = if (isDone) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(2.dp, if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    Modifier.fillMaxSize().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(step.icon, fontSize = 32.sp)
                    Text(
                        step.title,
                        Modifier.weight(1f),
                        fontWeight = FontWeight.Bold,
                        color = if (isDone) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    )
                    if (isDone) Text("✅", fontSize = 24.sp)
                    else Text("🔘", fontSize = 24.sp, modifier = Modifier.alpha(0.3f))
                }
            }
        }
    }
}

@Composable
fun StickerBookScreen(
    profile: NeuroProfile,
    rewardTickets: List<RewardFulfillmentTicket> = emptyList(),
    onBuySticker: (Sticker) -> Unit,
    onRedeemReward: (title: String, cost: Int) -> Unit = { _, _ -> },
    onFulfillTicket: (ticketId: String, note: String) -> Unit = { _, _ -> },
    speak: (String) -> Unit
) {
    var recentClaimMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        val rewardTitle = when (profile.themeMode) {
            AppThemeMode.Teens -> "Teen Velocity Rewards & Gaming Passes"
            AppThemeMode.Work -> "Executive Wellness & Productivity Rewards"
            AppThemeMode.Kids -> "Kids Adventure Rewards & Token Shop"
            else -> if (profile.studentSegment.equals("college", ignoreCase = true)) "Campus Focus Rewards & Social Passes" else "NeuroOS Universal Rewards"
        }

        SectionTitle(rewardTitle)

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Unified NeuroOS + P.I.C.K.Y. Spark Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("✧ ${profile.tokens} Tokens", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                    Text("Earn tokens in Focus, Routines, Mini-Games, or P.I.C.K.Y. Planner!", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                ) {
                    Text("⚡ Synced", modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        recentClaimMsg?.let { msg ->
            StatusPill(msg)
        }

        SectionTitle("Redeemable Focus Earnings")

        val populationRewards = when (profile.themeMode) {
            AppThemeMode.Teens -> listOf(
                "🎮 100 V-Bucks / Gaming Pass" to 150,
                "🎧 1-Month Spotify / Music" to 200,
                "⚡ Guilt-Free 1-Hour Gaming Pass" to 100,
                "🎨 Cyber Anime Sticker Pack" to 50
            )
            AppThemeMode.Work -> listOf(
                "📵 Guilt-Free Unplugged Evening (No Email)" to 150,
                "☕ Espresso / Starbucks Reward ($5)" to 200,
                "🧘 15-Min Executive Wellness Break" to 75,
                "🌱 $5 Donation to Neurodivergent Advocacy" to 250
            )
            AppThemeMode.Kids -> listOf(
                "🪙 10 Robux / Roblox Pass" to 100,
                "🦖 Dinosaur & Space Sticker Pack" to 50,
                "🎈 Unlock 'Bubble Sensory Pop' Game" to 75,
                "🧸 Parent Toy Goal" to 300
            )
            else -> listOf(
                "🧋 Campus Boba / Coffee Pass ($5)" to 150,
                "🍔 DoorDash Snack Pass" to 250,
                "🎉 Guilt-Free Social Outing Pass" to 100,
                "🎓 Academic Focus Streak Badge" to 50
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            populationRewards.forEach { (rewardLabel, cost) ->
                val canAfford = profile.tokens >= cost
                OutlinedCard(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (canAfford) {
                            onRedeemReward(rewardLabel, cost)
                            recentClaimMsg = "🎟️ Ticket created for $rewardLabel (-$cost ✧)!"
                        } else {
                            speak("You need ${cost - profile.tokens} more tokens for $rewardLabel")
                        }
                    }
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(rewardLabel, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("Cost: $cost Tokens • Creates fulfillment ticket", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = {
                                onRedeemReward(rewardLabel, cost)
                                recentClaimMsg = "🎟️ Ticket created for $rewardLabel (-$cost ✧)!"
                            },
                            enabled = canAfford,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (canAfford) "Claim" else "Need $cost ✧", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (rewardTickets.isNotEmpty()) {
            SectionTitle("🎟️ Claimed Reward Fulfillment Tickets (${rewardTickets.count { it.status == "pending" }} pending)")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rewardTickets.forEach { ticket ->
                    val isPending = ticket.status == "pending"
                    OutlinedCard(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isPending) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(ticket.rewardTitle, fontWeight = FontWeight.Bold)
                                Text(
                                    if (isPending) {
                                        if (profile.themeMode == AppThemeMode.Kids) "🕒 Show Parent to Redeem! (-${ticket.tokenCost} ✧)"
                                        else "🕒 Pending Parent Fulfillment (-${ticket.tokenCost} ✧)"
                                    } else {
                                        "✅ Fulfilled${if (ticket.parentNote.isNotBlank()) " • ${ticket.parentNote}" else ""}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPending) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isPending && profile.themeMode != AppThemeMode.Kids) {
                                Button(
                                    onClick = { onFulfillTicket(ticket.id, "Redeemed by parent") },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("✓ Mark Fulfilled", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        SectionTitle("Sticker Collection")
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NeuroRepository.stickerCatalog.forEach { sticker ->
                val owned = profile.stickers.contains(sticker.id)
                Card(
                    modifier = Modifier
                        .size(100.dp)
                        .clickable {
                            if (!owned) onBuySticker(sticker)
                            else speak("You already have ${sticker.name}")
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = if (owned) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    ),
                    border = if (!owned) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
                ) {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(sticker.emoji, fontSize = 40.sp, modifier = Modifier.alpha(if (owned) 1f else 0.3f))
                        Text(sticker.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                        if (owned) Text("OWNED", fontSize = 8.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
fun FinanceScreen(speak: (String) -> Unit) {
    val items = NeuroRepository.adultFinances
    val totalIncome = items.asSequence().filter { it.type == "income" }.sumOf { it.amount }
    val totalBills = items.asSequence().filter { it.type == "bill" }.sumOf { it.amount }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle("Executive Finance Tracker")

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("In Flow", "$$totalIncome", Modifier.weight(1f))
            StatCard("Out Flow", "$$totalBills", Modifier.weight(1f))
        }

        SectionTitle("Upcoming Bills")
        items.filter { it.type == "bill" }.forEach { bill ->
            OutlinedCard(Modifier.fillMaxWidth().clickable { speak("${bill.title} due ${bill.dueDate ?: "soon"}") }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(bill.title, fontWeight = FontWeight.Bold)
                        Text("Due: ${bill.dueDate ?: "Monthly"}", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        text = "$$${bill.amount}",
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun DashboardScreen(energyLogs: List<EnergyEntry>, onLogEnergy: (Int) -> Unit, speak: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle("Neuro-Battery")
        EnergyChart(energyLogs)
        EnergyLogger(onLogEnergy)

        SectionTitle("Focus Recovery")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Daily Focus", "${energyLogs.size * 25}m", Modifier.weight(1f).clickable { speak("Your daily focus time is ${energyLogs.size * 25} minutes") })
            StatCard("Avg Ease", "4.2", Modifier.weight(1f).clickable { speak("Your average ease score is 4.2") })
        }

        SectionTitle("Recent Insights")
        InsightCard("Energy peaks at 10 AM", "Schedule high-energy tasks then.", speak)
    }
}

@Composable
fun EnergyLogger(onLogEnergy: (Int) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("How is your energy right now?", fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                (1..5).forEach { level ->
                    OutlinedButton(
                        onClick = { onLogEnergy(level) },
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(level.toString(), fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun EnergyChart(logs: List<EnergyEntry>) {
    val displayLogs = logs.takeLast(7).ifEmpty {
        listOf(EnergyEntry(2), EnergyEntry(3), EnergyEntry(2))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box(Modifier.padding(20.dp), contentAlignment = Alignment.BottomStart) {
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                displayLogs.forEach { entry ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(entry.level / 5f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    )
                }
            }
        }
    }
}

@Composable
fun InsightCard(title: String, description: String, speak: (String) -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth().clickable { speak("$title. $description") }) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun MemoryNeedsScreen(profile: NeuroProfile, onUpdateNeed: (String, Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle("Configure your External Brain")
        Text(
            "Which of these do you struggle to remember? I'll proactively suggest them for you.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        profile.memoryNeeds.forEach { need ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (need.enabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    else MaterialTheme.colorScheme.surface
                )
            ) {
                Row(
                    Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(need.icon, fontSize = 32.sp)
                    Column(Modifier.weight(1f)) {
                        Text(need.title, fontWeight = FontWeight.Black)
                        Text(need.description, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    Switch(checked = need.enabled, onCheckedChange = { onUpdateNeed(need.id, it) })
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    selectedTask: StudyTask,
    onStart: () -> Unit,
    onSelectTask: (StudyTask) -> Unit,
    speak: (String) -> Unit,
    profile: NeuroProfile,
    onNavigate: (AppView) -> Unit,
    onOpenPickyPlanner: (() -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        if (onOpenPickyPlanner != null) {
            Surface(
                color = Color(0xFF7A9E7E).copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFF7A9E7E).copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        speak("Opening P.I.C.K.Y. Planner")
                        onOpenPickyPlanner()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("🌿", fontSize = 24.sp)
                    Column(Modifier.weight(1f)) {
                        Text(
                            "P.I.C.K.Y. Planner",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "2-page notebook spreads, trackers, Smart PDF Intake & shared Spark Tokens",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = Color(0xFF7A9E7E),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            "Open →",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        val activeNeed = profile.memoryNeeds.find { it.enabled }
        if (activeNeed != null) {
            Card(
                modifier = Modifier.fillMaxWidth().clickable { speak("Don't forget your ${activeNeed.title}") },
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f))
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(activeNeed.icon, fontSize = 24.sp)
                    Column(Modifier.weight(1f)) {
                        Text("External Brain Suggestion", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                        Text(activeNeed.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(
                        "Check",
                        modifier = Modifier.clickable {
                            if (activeNeed.id == "mn1") onNavigate(AppView.Finances)
                            if (activeNeed.id == "mn2") onNavigate(AppView.Planner)
                        },
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(8.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier.fillMaxWidth().clickable { speak("Your current priority is ${selectedTask.title}") }
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Current priority", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                Text(selectedTask.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                Text("Next step: ${selectedTask.steps.first()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(
                    onClick = onStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .semantics { contentDescription = "Start study session for ${selectedTask.title}" },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Start study session", fontWeight = FontWeight.Bold)
                }
            }
        }

        SectionTitle("Daily Flow")
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NeuroRepository.getSchedule(profile.themeMode, profile.studentSegment).forEach { block ->
                    FlowBlock(block, speak)
                }
            }
        }

        val currentClasses = NeuroRepository.getClasses(profile.themeMode, profile.studentSegment)
        val sectionHeader = when (profile.themeMode) {
            AppThemeMode.Kids -> "Learning Islands"
            AppThemeMode.Teens -> "High School Subjects"
            AppThemeMode.Work -> "Executive Projects"
            else -> "Classes & Subjects"
        }
        SectionTitle(sectionHeader)
        currentClasses.forEach { studyClass ->
            ClassRow(studyClass, speak)
        }

        val currentTasks = NeuroRepository.getTasks(profile.themeMode, profile.studentSegment)
        SectionTitle("Focus Tasks")
        currentTasks.forEach { task ->
            TaskRow(
                task = task,
                selected = task.id == selectedTask.id,
                onSelect = { onSelectTask(task) },
                speak = speak
            )
        }
    }
}

@Composable
private fun FlowBlock(block: ScheduleBlock, speak: (String) -> Unit) {
    val color = when (block.type) {
        "work", "sensory" -> MaterialTheme.colorScheme.primary
        "break" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { speak("At ${block.time}, ${block.title}") }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            block.time,
            modifier = Modifier.width(70.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            block.title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = if (block.type == "work") FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun ClassRow(studyClass: StudyClass, speak: (String) -> Unit) {
    OutlinedCard(
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth().clickable { speak("Class: ${studyClass.title}. Next block: ${studyClass.nextBlock}") }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colorFromHex(studyClass.accentHex))
            )
            Column(Modifier.weight(1f)) {
                Text(studyClass.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(studyClass.priority, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(studyClass.nextBlock, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TaskRow(task: StudyTask, selected: Boolean, onSelect: () -> Unit, speak: (String) -> Unit) {
    OutlinedButton(
        onClick = {
            onSelect()
            speak("Selected task: ${task.title}")
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 80.dp)
            .then(
                if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                else Modifier
            ),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(16.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
    ) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
            Text(task.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text("${task.course} - ${task.estimateMinutes} min - ${task.energy} energy", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(task.due, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}
