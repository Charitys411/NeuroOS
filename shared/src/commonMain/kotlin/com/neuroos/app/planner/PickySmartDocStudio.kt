package com.neuroos.app.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.neuroos.app.currentTimeMillis

/**
 * Opt-In Smart Document & Interactive PDF Intake Card (shown in Style & optional Home strip)
 * so busy parents, students, and users can choose to turn on Adobe-style Interactive Reports
 * and optional local Inbox Folder watching without cluttering the planner for users who don't want it.
 */
@Composable
internal fun PickySmartDocOptInCard(
    state: PickyPlannerState,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onUpdateState: (PickyPlannerState) -> Unit,
    onOpenDocIntake: (PickyRawDocument?) -> Unit,
    speak: (String) -> Unit
) {
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, accentMain.copy(alpha = if (state.smartDocIntakeEnabled) 0.55f else 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "📄 Smart Document & Interactive PDF Intake (Opt-In)",
                        fontWeight = FontWeight.Black,
                        fontSize = 13.5.sp,
                        color = inkPrimary
                    )
                    Text(
                        "Turn confirmation PDFs, bills, school notices, or emails into interactive cards & 1-tap update Tasks, Calendar, Bills, Contacts & Links — 100% private & offline.",
                        fontSize = 11.sp,
                        color = inkMuted
                    )
                }
                Switch(
                    checked = state.smartDocIntakeEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateState(state.copy(smartDocIntakeEnabled = enabled))
                        speak(if (enabled) "Smart Document Intake enabled" else "Smart Document Intake turned off")
                    }
                )
            }

            if (state.smartDocIntakeEnabled) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onOpenDocIntake(null) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            if (pickyPlatformSupportsDocImport()) "📂 Import PDF / Paste Doc" else "📋 Paste Email / Doc",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { onOpenDocIntake(PickySmartDocEngine.sampleConfirmationDocument()) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text("✨ Try Sample Report", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (pickyPlatformSupportsDocImport()) {
                        OutlinedButton(
                            onClick = {
                                val folder = pickyPickWatchInboxFolder()
                                if (!folder.isNullOrBlank()) {
                                    onUpdateState(state.copy(smartDocInboxFolder = folder))
                                    speak("Inbox folder set")
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                if (state.smartDocInboxFolder.isBlank()) "📥 Watch Inbox Folder" else "📥 Change Inbox Folder",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (state.smartDocInboxFolder.isNotBlank()) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "📥 Watching: ${state.smartDocInboxFolder}",
                            fontSize = 10.5.sp,
                            color = accentMain,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "Stop",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = inkMuted,
                            modifier = Modifier.clickable {
                                onUpdateState(state.copy(smartDocInboxFolder = ""))
                            }.padding(start = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Calm non-intrusive banner shown when an opt-in Desktop Inbox Folder receives a new PDF/text doc.
 */
@Composable
internal fun PickyInboxPendingBanner(
    pendingDocPath: String,
    accentMain: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onReview: () -> Unit,
    onDismiss: () -> Unit
) {
    val fileName = pendingDocPath.substringAfterLast('\\').substringAfterLast('/')
    Surface(
        color = accentMain.copy(alpha = 0.13f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.2.dp, accentMain.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("📄", fontSize = 18.sp)
            Column(Modifier.weight(1f)) {
                Text(
                    "New document in Inbox: $fileName",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Review Interactive Report to 1-tap update tasks, contacts & links.",
                    fontSize = 10.5.sp,
                    color = inkMuted
                )
            }
            Surface(
                color = accentMain,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.clickable(onClick = onReview)
            ) {
                Text(
                    "Review →",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Text(
                "✕",
                fontSize = 13.sp,
                color = inkMuted,
                modifier = Modifier.clickable(onClick = onDismiss).padding(4.dp)
            )
        }
    }
}

/**
 * Adobe-style Interactive Document Report Dialog:
 * Import a PDF/TXT file (Desktop) or paste any confirmation email/letter (all platforms),
 * inspect extracted Record, What To Do Next, Contacts & Links, Bills, and Helpful Tips,
 * and 1-tap apply selected updates into P.I.C.K.Y. Planner with smart deduplication.
 */
@Composable
internal fun PickySmartDocIntakeDialog(
    state: PickyPlannerState,
    initialDocument: PickyRawDocument?,
    accentMain: Color,
    paperBg: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onUpdateState: (PickyPlannerState) -> Unit,
    onDismiss: () -> Unit,
    speak: (String) -> Unit
) {
    var pasteTitle by remember { mutableStateOf(initialDocument?.sourceName ?: "") }
    var pasteBody by remember { mutableStateOf(initialDocument?.plainText ?: "") }
    var activeReport by remember(initialDocument) {
        mutableStateOf(initialDocument?.let { PickySmartDocEngine.analyze(it) })
    }
    var activeSection by remember { mutableStateOf("next") } // "next", "record", "contacts", "bills"
    var selectedTasks by remember(activeReport) {
        mutableStateOf(activeReport?.suggestedTasks?.map { it.id }?.toSet() ?: emptySet())
    }
    var selectedBills by remember(activeReport) {
        mutableStateOf(activeReport?.suggestedBills?.map { it.id }?.toSet() ?: emptySet())
    }
    var selectedContacts by remember(activeReport) {
        mutableStateOf(activeReport?.suggestedContacts?.map { it.id }?.toSet() ?: emptySet())
    }
    var savePinnedSummary by remember { mutableStateOf(true) }
    var tipsExpanded by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = paperBg,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.5.dp, accentMain.copy(alpha = 0.55f)),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight * 0.94f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "📄 Interactive Document Report",
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp,
                                color = inkPrimary
                            )
                            Text(
                                "100% local & private — extracts tasks, appointments, contacts, bills & clickable links.",
                                fontSize = 11.sp,
                                color = inkMuted
                            )
                        }
                        Surface(
                            color = accentMain.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable(onClick = onDismiss)
                        ) {
                            Text(
                                "✕ Close",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentMain,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Action strip: Pick PDF / Sample / Paste Text
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (pickyPlatformSupportsDocImport()) {
                            Button(
                                onClick = {
                                    val doc = pickyPickAndReadDocument()
                                    if (doc != null) {
                                        pasteTitle = doc.sourceName
                                        pasteBody = doc.plainText
                                        activeReport = PickySmartDocEngine.analyze(doc)
                                        statusMessage = "✓ Loaded ${doc.sourceName}"
                                        speak("Interactive report ready for ${doc.sourceName}")
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("📂 Choose PDF / File", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val sample = PickySmartDocEngine.sampleConfirmationDocument()
                                pasteTitle = sample.sourceName
                                pasteBody = sample.plainText
                                activeReport = PickySmartDocEngine.analyze(sample)
                                statusMessage = "✨ Loaded sample confirmation document"
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text("✨ Sample Confirmation", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (activeReport != null) {
                            OutlinedButton(
                                onClick = { activeReport = null },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text("✏️ Edit / Paste Text", fontSize = 11.sp)
                            }
                        }
                    }

                    statusMessage?.let { msg ->
                        Text(msg, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accentMain)
                    }

                    // Main Content Body
                    if (activeReport == null) {
                        Column(
                            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = pasteTitle,
                                onValueChange = { pasteTitle = it },
                                label = { Text("Document Name (optional, e.g. School Form or Benefits Confirmation)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = pasteBody,
                                onValueChange = { pasteBody = it },
                                label = { Text("Paste email, confirmation letter, bill, or appointment details here") },
                                minLines = 6,
                                maxLines = 10,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    val raw = PickyRawDocument(
                                        sourceName = pasteTitle.ifBlank { "Pasted Document" },
                                        plainText = pasteBody
                                    )
                                    activeReport = PickySmartDocEngine.analyze(raw)
                                    statusMessage = "✓ Interactive report generated!"
                                },
                                enabled = pasteBody.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("✨ Build Interactive Report", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        val report = activeReport!!

                        // Adobe-style top section navigation tabs
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple("next", "✅ What To Do Next", report.suggestedTasks.size + report.optionalLeads.size),
                                Triple("record", "📋 Record & Tips", report.referenceNumbers.size + report.helpfulTips.size),
                                Triple("contacts", "📞 Contacts & Links", report.suggestedContacts.size + report.links.size),
                                Triple("bills", "💳 Bills", report.suggestedBills.size)
                            ).forEach { (id, label, count) ->
                                val chosen = activeSection == id
                                Surface(
                                    color = if (chosen) accentMain else accentMain.copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, if (chosen) accentMain else accentMain.copy(alpha = 0.28f)),
                                    modifier = Modifier.clickable { activeSection = id }
                                ) {
                                    Text(
                                        "$label ($count)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (chosen) Color.White else inkPrimary,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        // Scrollable Interactive Report Body
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Document Title Banner
                            Surface(
                                color = accentMain.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.30f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(report.title, fontWeight = FontWeight.Black, fontSize = 15.sp, color = inkPrimary)
                                    if (report.referenceNumbers.isNotEmpty()) {
                                        Row(
                                            Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            report.referenceNumbers.forEach { ref ->
                                                Surface(color = cardBg, shape = RoundedCornerShape(6.dp)) {
                                                    Text(
                                                        "🔖 $ref",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = accentMain,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            when (activeSection) {
                                "next" -> {
                                    if (report.suggestedTasks.isEmpty() && report.optionalLeads.isEmpty()) {
                                        Text(
                                            "No explicit action tasks detected in this document. You can still save its summary, contacts, and links!",
                                            fontSize = 12.sp,
                                            color = inkMuted
                                        )
                                    }
                                    report.suggestedTasks.forEach { task ->
                                        val checked = task.id in selectedTasks
                                        Surface(
                                            color = cardBg,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, if (checked) accentMain else accentMain.copy(alpha = 0.22f)),
                                            modifier = Modifier.fillMaxWidth().clickable {
                                                selectedTasks = if (checked) selectedTasks - task.id else selectedTasks + task.id
                                            }
                                        ) {
                                            Row(
                                                Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Checkbox(
                                                    checked = checked,
                                                    onCheckedChange = { on ->
                                                        selectedTasks = if (on) selectedTasks + task.id else selectedTasks - task.id
                                                    }
                                                )
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(task.title, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = inkPrimary)
                                                    val meta = buildList {
                                                        task.dateKey?.let { add("📅 $it") }
                                                        if (task.timeSlot.isNotBlank()) add("⏰ ${task.timeSlot}")
                                                        add("Priority: ${task.priority}")
                                                    }.joinToString(" • ")
                                                    Text(meta, fontSize = 10.5.sp, color = inkMuted)
                                                }
                                                if (task.linkUrl.isNotBlank()) {
                                                    Surface(
                                                        color = accentMain.copy(alpha = 0.14f),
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
                                            }
                                        }
                                    }

                                    if (report.optionalLeads.isNotEmpty()) {
                                        Text(
                                            "✨ Other Programs & Optional Leads (unchecked by default — opt in to add)",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accentMain
                                        )
                                        report.optionalLeads.forEach { lead ->
                                            val checked = lead.id in selectedTasks
                                            Surface(
                                                color = cardBg,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, if (checked) accentMain else accentMain.copy(alpha = 0.18f)),
                                                modifier = Modifier.fillMaxWidth().clickable {
                                                    selectedTasks = if (checked) selectedTasks - lead.id else selectedTasks + lead.id
                                                }
                                            ) {
                                                Row(
                                                    Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Checkbox(
                                                        checked = checked,
                                                        onCheckedChange = { on ->
                                                            selectedTasks = if (on) selectedTasks + lead.id else selectedTasks - lead.id
                                                        }
                                                    )
                                                    Column(Modifier.weight(1f)) {
                                                        Text(lead.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = inkPrimary)
                                                        Text("Optional lead • Won't clutter your tasks unless checked", fontSize = 10.sp, color = inkMuted)
                                                    }
                                                    if (lead.linkUrl.isNotBlank()) {
                                                        Surface(
                                                            color = accentMain.copy(alpha = 0.14f),
                                                            shape = RoundedCornerShape(8.dp),
                                                            modifier = Modifier.clickable { pickyOpenExternalUrl(lead.linkUrl) }
                                                        ) {
                                                            Text(
                                                                "🔗 Learn more",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = accentMain,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                "record" -> {
                                    report.summaryPoints.forEach { pt ->
                                        Text("• $pt", fontSize = 12.sp, color = inkPrimary)
                                    }
                                    if (report.helpfulTips.isNotEmpty()) {
                                        Surface(
                                            color = cardBg,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.26f)),
                                            modifier = Modifier.fillMaxWidth().clickable { tipsExpanded = !tipsExpanded }
                                        ) {
                                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    "${if (tipsExpanded) "▾" else "+"} Helpful Tips (${report.helpfulTips.size})",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = accentMain
                                                )
                                                if (tipsExpanded) {
                                                    report.helpfulTips.forEach { tip ->
                                                        Text("• $tip", fontSize = 12.sp, color = inkPrimary)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                "contacts" -> {
                                    report.suggestedContacts.forEach { c ->
                                        val checked = c.id in selectedContacts
                                        Surface(
                                            color = cardBg,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, if (checked) accentMain else accentMain.copy(alpha = 0.22f)),
                                            modifier = Modifier.fillMaxWidth().clickable {
                                                selectedContacts = if (checked) selectedContacts - c.id else selectedContacts + c.id
                                            }
                                        ) {
                                            Row(
                                                Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Checkbox(
                                                    checked = checked,
                                                    onCheckedChange = { on ->
                                                        selectedContacts = if (on) selectedContacts + c.id else selectedContacts - c.id
                                                    }
                                                )
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text("${c.name} (${c.category})", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = inkPrimary)
                                                    if (c.phone.isNotBlank()) Text("📞 ${c.phone}", fontSize = 11.sp, color = inkMuted)
                                                    if (c.email.isNotBlank()) Text("✉️ ${c.email}", fontSize = 11.sp, color = inkMuted)
                                                    if (c.referenceNumber.isNotBlank()) Text("🔖 ${c.referenceNumber}", fontSize = 11.sp, color = accentMain)
                                                }
                                            }
                                        }
                                    }
                                    if (report.links.isNotEmpty()) {
                                        Text("🔗 Clickable Document Links", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = accentMain)
                                        report.links.forEach { (label, url) ->
                                            Surface(
                                                color = cardBg,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.24f)),
                                                modifier = Modifier.fillMaxWidth().clickable { pickyOpenExternalUrl(url) }
                                            ) {
                                                Row(
                                                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(Modifier.weight(1f)) {
                                                        Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = inkPrimary)
                                                        Text(url, fontSize = 10.sp, color = inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                    Text("Open ↗", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentMain)
                                                }
                                            }
                                        }
                                    }
                                }

                                "bills" -> {
                                    if (report.suggestedBills.isEmpty()) {
                                        Text("No bills or dollar amounts detected in this document.", fontSize = 12.sp, color = inkMuted)
                                    }
                                    report.suggestedBills.forEach { b ->
                                        val checked = b.id in selectedBills
                                        Surface(
                                            color = cardBg,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, if (checked) accentMain else accentMain.copy(alpha = 0.22f)),
                                            modifier = Modifier.fillMaxWidth().clickable {
                                                selectedBills = if (checked) selectedBills - b.id else selectedBills + b.id
                                            }
                                        ) {
                                            Row(
                                                Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Checkbox(
                                                    checked = checked,
                                                    onCheckedChange = { on ->
                                                        selectedBills = if (on) selectedBills + b.id else selectedBills - b.id
                                                    }
                                                )
                                                Column(Modifier.weight(1f)) {
                                                    Text(b.title, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = inkPrimary)
                                                    Text(
                                                        "$${b.amount}${if (b.dueDate.isNotBlank()) " • Due ${b.dueDate}" else ""}",
                                                        fontSize = 11.sp,
                                                        color = accentMain
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom Apply Bar
                        HorizontalDivider(color = accentMain.copy(alpha = 0.22f))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { savePinnedSummary = !savePinnedSummary }
                            ) {
                                Checkbox(checked = savePinnedSummary, onCheckedChange = { savePinnedSummary = it })
                                Text("Save pinned summary note", fontSize = 11.sp, color = inkPrimary)
                            }
                            Button(
                                onClick = {
                                    val (updated, summary) = PickySmartDocEngine.applyReportToState(
                                        state = state.copy(smartDocIntakeEnabled = true),
                                        report = report,
                                        selectedTaskIds = selectedTasks,
                                        selectedBillIds = selectedBills,
                                        selectedContactIds = selectedContacts,
                                        saveSummaryNote = savePinnedSummary
                                    )
                                    onUpdateState(updated)
                                    speak(summary.humanReadable())
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White)
                            ) {
                                val totalPicked = selectedTasks.size + selectedBills.size + selectedContacts.size
                                Text(
                                    "✨ Apply to Planner ($totalPicked)",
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

/**
 * Contacts, Case Numbers & Important Links Vault + Saved Interactive Document Reports
 * (accessible inside the Notes section as clean sub-tabs without adding extra top-bar tabs).
 */
@Composable
internal fun PickyContactsAndDocsVault(
    state: PickyPlannerState,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onUpdateState: (PickyPlannerState) -> Unit,
    onOpenDocIntake: (PickyRawDocument?) -> Unit,
    speak: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var showAddForm by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var newEmail by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }
    var newRef by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📞 Contacts, Case #s & Portal Links", fontWeight = FontWeight.Black, fontSize = 14.sp, color = inkPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = accentMain.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { showAddForm = !showAddForm }
                ) {
                    Text(
                        if (showAddForm) "✕ Cancel" else "+ Add Contact",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentMain,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    color = accentMain,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { onOpenDocIntake(null) }
                ) {
                    Text(
                        "📄 Import Doc",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (showAddForm) {
            Surface(
                color = cardBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Name / Organization (e.g. Dr. Patel or MyWABenefits)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newPhone,
                            onValueChange = { newPhone = it },
                            label = { Text("Phone") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newRef,
                            onValueChange = { newRef = it },
                            label = { Text("Case / Acct #") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newEmail,
                            onValueChange = { newEmail = it },
                            label = { Text("Email") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newUrl,
                            onValueChange = { newUrl = it },
                            label = { Text("Portal Link (https://...)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            if (newName.isNotBlank()) {
                                val created = PickyContactLink(
                                    id = "ct_${currentTimeMillis()}",
                                    name = newName.trim(),
                                    organization = newName.trim(),
                                    phone = newPhone.trim(),
                                    email = newEmail.trim(),
                                    url = newUrl.trim(),
                                    referenceNumber = newRef.trim()
                                )
                                onUpdateState(state.copy(contacts = listOf(created) + state.contacts))
                                newName = ""; newPhone = ""; newEmail = ""; newUrl = ""; newRef = ""
                                showAddForm = false
                                speak("Contact saved")
                            }
                        },
                        enabled = newName.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save Contact", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (state.contacts.size > 2) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search contacts, case #s, or links...", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        val filtered = remember(state.contacts, search) {
            val q = search.trim().lowercase()
            if (q.isEmpty()) state.contacts
            else state.contacts.filter {
                q in it.name.lowercase() || q in it.organization.lowercase() ||
                    q in it.phone.lowercase() || q in it.email.lowercase() ||
                    q in it.referenceNumber.lowercase() || q in it.url.lowercase()
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                color = cardBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.20f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("No saved contacts or portal links yet.", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = inkPrimary)
                    Text(
                        "Import any confirmation PDF or tap '+ Add Contact' to keep important phone numbers, case IDs, and portal links in one calm place.",
                        fontSize = 11.sp,
                        color = inkMuted
                    )
                }
            }
        } else {
            filtered.forEach { c ->
                Surface(
                    color = cardBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accentMain.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(c.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = inkPrimary, modifier = Modifier.weight(1f))
                            Text(
                                "✕",
                                fontSize = 12.sp,
                                color = inkMuted,
                                modifier = Modifier.clickable {
                                    onUpdateState(state.copy(contacts = state.contacts.filterNot { it.id == c.id }))
                                }.padding(4.dp)
                            )
                        }
                        if (c.referenceNumber.isNotBlank()) {
                            Text("🔖 ${c.referenceNumber}", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = accentMain)
                        }
                        if (c.phone.isNotBlank()) Text("📞 ${c.phone}", fontSize = 11.5.sp, color = inkPrimary)
                        if (c.email.isNotBlank()) Text("✉️ ${c.email}", fontSize = 11.5.sp, color = inkPrimary)
                        if (c.url.isNotBlank()) {
                            Surface(
                                color = accentMain.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.padding(top = 3.dp).clickable { pickyOpenExternalUrl(c.url) }
                            ) {
                                Text(
                                    "🔗 Open Portal (${c.url.removePrefix("https://").removePrefix("http://").take(32)})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentMain,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.docReports.isNotEmpty()) {
            HorizontalDivider(color = accentMain.copy(alpha = 0.20f))
            Text("📄 Saved Interactive Document Reports (${state.docReports.size})", fontWeight = FontWeight.Black, fontSize = 13.5.sp, color = inkPrimary)
            state.docReports.forEach { rec ->
                Surface(
                    color = cardBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accentMain.copy(alpha = 0.24f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(rec.title, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = inkPrimary, modifier = Modifier.weight(1f))
                            Text(rec.sourceName, fontSize = 10.sp, fontStyle = FontStyle.Italic, color = inkMuted)
                        }
                        if (rec.referenceNumbers.isNotEmpty()) {
                            Text("🔖 ${rec.referenceNumbers.joinToString(" • ")}", fontSize = 11.sp, color = accentMain, fontWeight = FontWeight.SemiBold)
                        }
                        rec.summaryPoints.take(3).forEach { pt ->
                            Text("• $pt", fontSize = 11.sp, color = inkMuted)
                        }
                        if (rec.links.isNotEmpty()) {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rec.links.take(4).forEach { (lbl, url) ->
                                    Surface(
                                        color = accentMain.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.clickable { pickyOpenExternalUrl(url) }
                                    ) {
                                        Text(
                                            "🔗 $lbl",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accentMain,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
