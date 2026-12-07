package com.neuroos.app.planner

import com.neuroos.app.currentTimeMillis

data class PickyDocTaskCandidate(
    val id: String,
    val title: String,
    val dateKey: String? = null,
    val dayKey: String = "Mon",
    val timeSlot: String = "",
    val priority: String = "Medium",
    val linkUrl: String = "",
    val isOptionalLead: Boolean = false
)

data class PickyDocBillCandidate(
    val id: String,
    val title: String,
    val amount: Double,
    val dueDate: String = "",
    val payUrl: String = ""
)

data class PickyDocContactCandidate(
    val id: String,
    val name: String,
    val organization: String = "",
    val phone: String = "",
    val email: String = "",
    val url: String = "",
    val referenceNumber: String = "",
    val category: String = "General",
    val notes: String = ""
)

data class PickySmartDocReport(
    val title: String,
    val sourceName: String,
    val sourcePath: String? = null,
    val referenceNumbers: List<String> = emptyList(),
    val suggestedTasks: List<PickyDocTaskCandidate> = emptyList(),
    val optionalLeads: List<PickyDocTaskCandidate> = emptyList(),
    val suggestedBills: List<PickyDocBillCandidate> = emptyList(),
    val suggestedContacts: List<PickyDocContactCandidate> = emptyList(),
    val links: List<Pair<String, String>> = emptyList(),
    val helpfulTips: List<String> = emptyList(),
    val summaryPoints: List<String> = emptyList()
)

data class PickyDocApplySummary(
    val tasksAdded: Int,
    val tasksUpdated: Int,
    val billsAdded: Int,
    val billsUpdated: Int,
    val contactsAdded: Int,
    val contactsUpdated: Int,
    val savedNote: Boolean
) {
    fun humanReadable(): String {
        val parts = mutableListOf<String>()
        if (tasksAdded > 0) parts += "+$tasksAdded task${if (tasksAdded == 1) "" else "s"}"
        if (tasksUpdated > 0) parts += "$tasksUpdated task${if (tasksUpdated == 1) "" else "s"} updated"
        if (billsAdded > 0) parts += "+$billsAdded bill${if (billsAdded == 1) "" else "s"}"
        if (billsUpdated > 0) parts += "$billsUpdated bill${if (billsUpdated == 1) "" else "s"} updated"
        if (contactsAdded > 0) parts += "+$contactsAdded contact${if (contactsAdded == 1) "" else "s"}"
        if (contactsUpdated > 0) parts += "$contactsUpdated contact${if (contactsUpdated == 1) "" else "s"} updated"
        if (savedNote) parts += "1 pinned summary"
        return if (parts.isEmpty()) "Document record saved." else "Applied: ${parts.joinToString(" • ")}"
    }
}

/**
 * 100% Local, Offline-First Interactive Document Engine for P.I.C.K.Y. Planner.
 * Turns PDFs, confirmation letters, bills, school notices, or pasted emails into
 * Adobe-style interactive cards that proactively populate Tasks, Calendar, Bills,
 * Contacts, and Links with smart deduplication and zero cloud uploads.
 */
object PickySmartDocEngine {

    private val urlRegex = Regex("""(?i)\b((?:https?://|www\.)[^\s<>()\[\]"'`,;]+)""")
    private val emailRegex = Regex("""(?i)\b([A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,})\b""")
    private val phoneRegex = Regex("""(?<!\d)(?:\+?1[-.\s]?)?(?:\(\d{3}\)|\d{3})[-.\s]?\d{3}[-.\s]?\d{4}(?!\d)""")
    private val moneyRegex = Regex("""\$\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{2})?|[0-9]+(?:\.[0-9]{2})?)""")
    private val timeRegex = Regex("""(?i)\b((?:1[0-2]|0?[1-9])(?::[0-5][0-9])?\s*(?:AM|PM))\b""")
    private val refRegex = Regex(
        """(?i)\b((?:confirmation|case|application|account|reference|claim|member|order|ticket|client)\s*(?:#|no\.?|number|id)?\s*[:#-]?\s*[A-Z0-9][A-Z0-9-]{3,22})\b"""
    )

    private val monthNameToIndex = mapOf(
        "january" to 0, "jan" to 0,
        "february" to 1, "feb" to 1,
        "march" to 2, "mar" to 2,
        "april" to 3, "apr" to 3,
        "may" to 4,
        "june" to 5, "jun" to 5,
        "july" to 6, "jul" to 6,
        "august" to 7, "aug" to 7,
        "september" to 8, "sep" to 8, "sept" to 8,
        "october" to 9, "oct" to 9,
        "november" to 10, "nov" to 10,
        "december" to 11, "dec" to 11
    )

    private val namedDateRegex = Regex(
        """(?i)\b(January|Jan|February|Feb|March|Mar|April|Apr|May|June|Jun|July|Jul|August|Aug|September|Sept|Sep|October|Oct|November|Nov|December|Dec)\.?\s+([0-3]?\d)(?:st|nd|rd|th)?(?:,?\s*(\d{4}))?\b"""
    )
    private val numericDateRegex = Regex("""\b(1[0-2]|0?[1-9])/([0-3]?\d)(?:/(\d{2,4}))?\b""")
    private val isoDateRegex = Regex("""\b(\d{4})-(1[0-2]|0[1-9])-(3[01]|[12]\d|0[1-9])\b""")

    private val actionKeywords = listOf(
        "interview", "appointment", "submit", "upload", "complete", "bring", "call ",
        "renew", "verify", "register", "schedule", "sign ", "follow up", "track status",
        "opt in", "deadline", "due ", "pay ", "confirm", "send ", "prepare", "check-in",
        "check in", "reminder", "required", "must ", "need to", "please ", "next step"
    )

    private val optionalLeadKeywords = listOf(
        "you may qualify", "might be eligible", "may be eligible", "other programs",
        "learn how to apply", "optional", "additional programs", "if you are interested",
        "free and reduced", "earned income tax credit", "apple health", "leads to check"
    )

    private val tipKeywords = listOf(
        "tip:", "helpful tip", "before your interview", "remember to", "keep this",
        "good to know", "note:", "save this confirmation", "have ready"
    )

    private val billKeywords = listOf(
        "amount due", "total due", "balance due", "payment due", "minimum payment",
        "bill", "invoice", "statement", "monthly payment", "autopay", "pay by", "tuition", "copay"
    )

    fun sampleConfirmationDocument(): PickyRawDocument = PickyRawDocument(
        sourceName = "Confirmation-MyWABenefits-Sample.pdf",
        sourcePath = null,
        plainText = """
            MyWABenefits Application Confirmation Record
            Confirmation Number: EAP-2026-48192
            Case ID: WA-774109
            Organization: Washington Connection / DSHS Support
            Support Phone: (877) 501-2233
            Email: support@washingtonconnection.org
            Portal: https://www.washingtonconnection.org

            What to do next:
            - Complete your phone interview appointment on December 15, 2026 at 10:30 AM.
            - Upload proof of residency and ID before December 18, 2026 at https://www.washingtonconnection.org/upload
            - Opt in for text or email reminders so you never miss renewal deadlines.
            - Track status of your application online at https://www.washingtonconnection.org/status

            Helpful tips before your interview:
            - Keep this confirmation number handy when you call or log in.
            - Have your pay stubs, utility bill, and household details nearby before your interview.

            Other programs and services — You may qualify for more than you applied for:
            - Free and Reduced Price School Meal Programs: Learn how to apply at https://ospi.k12.wa.us/meals
            - Washington Apple Health coverage details: https://www.wahealthplanfinder.org
            - Earned Income Tax Credit details: https://www.irs.gov/eitc
        """.trimIndent(),
        embeddedLinks = listOf(
            "MyWABenefits Portal" to "https://www.washingtonconnection.org",
            "Track Status" to "https://www.washingtonconnection.org/status"
        )
    )

    fun analyze(raw: PickyRawDocument): PickySmartDocReport {
        val lines = raw.plainText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lines()
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }

        val title = detectTitle(lines, raw.sourceName)
        val referenceNumbers = detectReferenceNumbers(raw.plainText)
        val links = detectLinks(raw.plainText, raw.embeddedLinks)
        val primaryUrl = links.firstOrNull()?.second.orEmpty()

        val contacts = detectContacts(lines, title, referenceNumbers.firstOrNull().orEmpty(), primaryUrl)
        val bills = detectBills(lines, title, primaryUrl)
        val (tasks, leads, tips) = detectTasksLeadsAndTips(lines, links, primaryUrl)

        val summaryPoints = buildList {
            if (referenceNumbers.isNotEmpty()) add("Reference: ${referenceNumbers.joinToString(", ")}")
            if (tasks.isNotEmpty()) add("${tasks.size} action step${if (tasks.size == 1) "" else "s"} detected")
            if (bills.isNotEmpty()) add("${bills.size} payment/bill item${if (bills.size == 1) "" else "s"} detected")
            if (contacts.isNotEmpty()) add("${contacts.size} contact/portal entry extracted")
            if (links.isNotEmpty()) add("${links.size} clickable link${if (links.size == 1) "" else "s"} captured")
            if (isEmpty() && lines.isNotEmpty()) add(lines.first().take(120))
        }

        return PickySmartDocReport(
            title = title,
            sourceName = raw.sourceName,
            sourcePath = raw.sourcePath,
            referenceNumbers = referenceNumbers,
            suggestedTasks = tasks,
            optionalLeads = leads,
            suggestedBills = bills,
            suggestedContacts = contacts,
            links = links,
            helpfulTips = tips,
            summaryPoints = summaryPoints
        )
    }

    fun applyReportToState(
        state: PickyPlannerState,
        report: PickySmartDocReport,
        selectedTaskIds: Set<String>,
        selectedBillIds: Set<String>,
        selectedContactIds: Set<String>,
        saveSummaryNote: Boolean = true,
        nowMillis: Long = currentTimeMillis()
    ): Pair<PickyPlannerState, PickyDocApplySummary> {
        val allTaskCandidates = report.suggestedTasks + report.optionalLeads
        val chosenTasks = allTaskCandidates.filter { it.id in selectedTaskIds }
        val chosenBills = report.suggestedBills.filter { it.id in selectedBillIds }
        val chosenContacts = report.suggestedContacts.filter { it.id in selectedContactIds }

        // 1. Merge tasks (dedupe / update-in-place by normalized title + dateKey)
        val nextTasks = state.tasks.toMutableList()
        var tasksAdded = 0
        var tasksUpdated = 0
        chosenTasks.forEachIndexed { idx, cand ->
            val key = norm(cand.title)
            val existingIdx = nextTasks.indexOfFirst {
                norm(it.title) == key && (it.dateKey == cand.dateKey || cand.dateKey == null)
            }
            if (existingIdx >= 0) {
                val cur = nextTasks[existingIdx]
                val updated = cur.copy(
                    timeSlot = cand.timeSlot.ifBlank { cur.timeSlot },
                    dateKey = cand.dateKey ?: cur.dateKey,
                    linkUrl = cand.linkUrl.ifBlank { cur.linkUrl },
                    priority = if (cand.priority == "High") "High" else cur.priority
                )
                if (updated != cur) {
                    nextTasks[existingIdx] = updated
                    tasksUpdated++
                }
            } else {
                nextTasks += PickyTask(
                    id = "doc_t_${nowMillis}_$idx",
                    title = cand.title,
                    dayKey = cand.dayKey,
                    priority = cand.priority,
                    timeSlot = cand.timeSlot,
                    energyCost = if (cand.priority == "High") 3 else 2,
                    done = false,
                    dateKey = cand.dateKey,
                    linkUrl = cand.linkUrl
                )
                tasksAdded++
            }
        }

        // 2. Merge bills (dedupe / update-in-place by normalized title)
        val nextBudget = state.budget.toMutableList()
        var billsAdded = 0
        var billsUpdated = 0
        chosenBills.forEachIndexed { idx, cand ->
            val key = norm(cand.title)
            val existingIdx = nextBudget.indexOfFirst { !it.isIncome && norm(it.title) == key }
            if (existingIdx >= 0) {
                val cur = nextBudget[existingIdx]
                nextBudget[existingIdx] = cur.copy(
                    amount = cand.amount,
                    dueDate = cand.dueDate.ifBlank { cur.dueDate },
                    payUrl = cand.payUrl.ifBlank { cur.payUrl }
                )
                billsUpdated++
            } else {
                nextBudget += PickyBudgetEntry(
                    id = "doc_b_${nowMillis}_$idx",
                    title = cand.title,
                    amount = cand.amount,
                    isIncome = false,
                    dueDate = cand.dueDate,
                    paid = false,
                    payUrl = cand.payUrl
                )
                billsAdded++
            }
        }

        // 3. Merge contacts (update-in-place if matching email, phone, or org+name)
        val nextContacts = state.contacts.toMutableList()
        var contactsAdded = 0
        var contactsUpdated = 0
        chosenContacts.forEachIndexed { idx, cand ->
            val existingIdx = nextContacts.indexOfFirst { c ->
                (cand.email.isNotBlank() && c.email.equals(cand.email, ignoreCase = true)) ||
                    (cand.phone.isNotBlank() && digitsOnly(c.phone) == digitsOnly(cand.phone) && digitsOnly(cand.phone).length >= 7) ||
                    (cand.referenceNumber.isNotBlank() && c.referenceNumber.equals(cand.referenceNumber, ignoreCase = true)) ||
                    (norm(c.name) == norm(cand.name) && norm(c.organization) == norm(cand.organization))
            }
            if (existingIdx >= 0) {
                val cur = nextContacts[existingIdx]
                nextContacts[existingIdx] = cur.copy(
                    organization = cand.organization.ifBlank { cur.organization },
                    phone = cand.phone.ifBlank { cur.phone },
                    email = cand.email.ifBlank { cur.email },
                    url = cand.url.ifBlank { cur.url },
                    referenceNumber = cand.referenceNumber.ifBlank { cur.referenceNumber },
                    notes = cand.notes.ifBlank { cur.notes }
                )
                contactsUpdated++
            } else {
                nextContacts += PickyContactLink(
                    id = "doc_c_${nowMillis}_$idx",
                    name = cand.name,
                    organization = cand.organization,
                    phone = cand.phone,
                    email = cand.email,
                    url = cand.url,
                    referenceNumber = cand.referenceNumber,
                    category = cand.category,
                    notes = cand.notes
                )
                contactsAdded++
            }
        }

        // 4. Save Pinned Summary Note (optional, deduplicated by title)
        val nextNotes = state.notes.toMutableList()
        var savedNote = false
        if (saveSummaryNote) {
            val noteTitle = "📄 ${report.title.take(44)}"
            val noteBody = buildString {
                if (report.referenceNumbers.isNotEmpty()) {
                    appendLine("Ref: ${report.referenceNumbers.joinToString(" • ")}")
                }
                if (chosenTasks.isNotEmpty()) {
                    appendLine("Next Steps:")
                    chosenTasks.take(5).forEach { t ->
                        val whenPart = listOfNotNull(t.dateKey, t.timeSlot.takeIf { it.isNotBlank() }).joinToString(" ")
                        appendLine("• ${t.title}${if (whenPart.isNotBlank()) " ($whenPart)" else ""}")
                    }
                }
                if (report.helpfulTips.isNotEmpty()) {
                    appendLine("Tips:")
                    report.helpfulTips.take(3).forEach { appendLine("• $it") }
                }
                if (report.links.isNotEmpty()) {
                    appendLine("Links:")
                    report.links.take(4).forEach { (lbl, url) -> appendLine("• $lbl: $url") }
                }
            }.trim()
            if (noteBody.isNotBlank()) {
                val existingNoteIdx = nextNotes.indexOfFirst { norm(it.title) == norm(noteTitle) }
                val noteObj = PickyNote(
                    id = if (existingNoteIdx >= 0) nextNotes[existingNoteIdx].id else "doc_n_$nowMillis",
                    title = noteTitle,
                    body = noteBody,
                    colorId = "sky",
                    category = "Documents",
                    pinned = true
                )
                if (existingNoteIdx >= 0) nextNotes[existingNoteIdx] = noteObj else nextNotes.add(0, noteObj)
                savedNote = true
            }
        }

        // 5. Save Interactive Report Record
        val record = PickyDocSummaryRecord(
            id = "doc_r_$nowMillis",
            title = report.title,
            sourceName = report.sourceName,
            importedAtMillis = nowMillis,
            referenceNumbers = report.referenceNumbers,
            summaryPoints = (report.summaryPoints + report.helpfulTips.take(3)).distinct(),
            links = report.links.take(8)
        )
        val nextReports = (listOf(record) + state.docReports.filterNot { norm(it.title) == norm(record.title) && it.sourceName == record.sourceName })
            .take(25)

        val nextProcessed = if (!report.sourcePath.isNullOrBlank()) {
            state.processedInboxDocs + report.sourcePath
        } else {
            state.processedInboxDocs
        }

        val updatedState = state.copy(
            tasks = nextTasks,
            budget = nextBudget,
            contacts = nextContacts,
            notes = nextNotes,
            docReports = nextReports,
            processedInboxDocs = nextProcessed
        )

        return updatedState to PickyDocApplySummary(
            tasksAdded = tasksAdded,
            tasksUpdated = tasksUpdated,
            billsAdded = billsAdded,
            billsUpdated = billsUpdated,
            contactsAdded = contactsAdded,
            contactsUpdated = contactsUpdated,
            savedNote = savedNote
        )
    }

    private fun detectTitle(lines: List<String>, sourceName: String): String {
        val cleanLine = lines.firstOrNull { line ->
            line.length in 5..90 &&
                !line.startsWith("http", ignoreCase = true) &&
                !line.startsWith("page ", ignoreCase = true)
        }
        return cleanLine?.trim('-', '•', '*', ' ')?.take(72)
            ?: sourceName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').ifBlank { "Imported Document" }
    }

    private fun detectReferenceNumbers(text: String): List<String> =
        refRegex.findAll(text)
            .map { it.groupValues[1].replace(Regex("\\s+"), " ").trim() }
            .distinctBy { it.lowercase() }
            .take(5)
            .toList()

    private fun detectLinks(text: String, embedded: List<Pair<String, String>>): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        val seen = mutableSetOf<String>()

        fun addLink(rawLabel: String, rawUrl: String) {
            val cleanedUrl = rawUrl.trim().trimEnd('.', ',', ';', ')', ']')
            if (cleanedUrl.isBlank()) return
            val normalized = if (cleanedUrl.startsWith("http://", true) || cleanedUrl.startsWith("https://", true)) {
                cleanedUrl
            } else {
                "https://$cleanedUrl"
            }
            if (seen.add(normalized.lowercase())) {
                val host = normalized.removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore("/")
                val label = rawLabel.trim().takeIf { it.isNotBlank() && !it.startsWith("http", true) } ?: host
                result += label.take(36) to normalized
            }
        }

        embedded.forEach { (lbl, url) -> addLink(lbl, url) }
        urlRegex.findAll(text).forEach { m ->
            val u = m.groupValues[1]
            addLink("", u)
        }
        return result.take(12)
    }

    private fun detectContacts(
        lines: List<String>,
        docTitle: String,
        primaryRef: String,
        primaryUrl: String
    ): List<PickyDocContactCandidate> {
        val phones = mutableListOf<String>()
        val emails = mutableListOf<String>()
        var orgName = ""

        lines.forEach { line ->
            if (orgName.isEmpty()) {
                val orgMatch = Regex("""(?i)^(?:organization|provider|agency|school|clinic|company|from|office)\s*:\s*(.+)$""").find(line)
                if (orgMatch != null) orgName = orgMatch.groupValues[1].trim().take(54)
            }
            phoneRegex.findAll(line).forEach { m ->
                val p = m.value.trim()
                if (phones.none { digitsOnly(it) == digitsOnly(p) }) phones += p
            }
            emailRegex.findAll(line).forEach { m ->
                val e = m.groupValues[1].trim()
                if (emails.none { it.equals(e, ignoreCase = true) }) emails += e
            }
        }

        if (phones.isEmpty() && emails.isEmpty() && primaryRef.isBlank() && primaryUrl.isBlank()) {
            return emptyList()
        }

        val lowerAll = lines.joinToString(" ").lowercase()
        val category = when {
            "benefit" in lowerAll || "dshs" in lowerAll || "snap" in lowerAll || "medicaid" in lowerAll -> "Benefits"
            "school" in lowerAll || "teacher" in lowerAll || "iep" in lowerAll || "campus" in lowerAll -> "School"
            "doctor" in lowerAll || "clinic" in lowerAll || "patient" in lowerAll || "pharmacy" in lowerAll -> "Health"
            "invoice" in lowerAll || "utility" in lowerAll || "electric" in lowerAll || "bank" in lowerAll -> "Bills"
            else -> "General"
        }

        val results = mutableListOf<PickyDocContactCandidate>()
        results += PickyDocContactCandidate(
            id = "cand_c_0",
            name = orgName.ifBlank { docTitle.take(42) },
            organization = orgName.ifBlank { docTitle.take(42) },
            phone = phones.firstOrNull().orEmpty(),
            email = emails.firstOrNull().orEmpty(),
            url = primaryUrl,
            referenceNumber = primaryRef,
            category = category,
            notes = if (phones.size > 1) "Alt phone: ${phones[1]}" else ""
        )

        // Add additional distinct emails as extra contacts if present
        emails.drop(1).take(2).forEachIndexed { idx, extraEmail ->
            results += PickyDocContactCandidate(
                id = "cand_c_${idx + 1}",
                name = extraEmail.substringBefore('@').replace('.', ' ').replaceFirstChar { it.uppercase() },
                organization = orgName.ifBlank { docTitle.take(36) },
                phone = phones.getOrNull(idx + 1).orEmpty(),
                email = extraEmail,
                url = primaryUrl,
                referenceNumber = primaryRef,
                category = category
            )
        }
        return results
    }

    private fun detectBills(lines: List<String>, docTitle: String, primaryUrl: String): List<PickyDocBillCandidate> {
        val bills = mutableListOf<PickyDocBillCandidate>()
        val seen = mutableSetOf<String>()
        lines.forEach { line ->
            val lower = line.lowercase()
            if (billKeywords.any { it in lower }) {
                val moneyMatch = moneyRegex.find(line) ?: return@forEach
                val amount = moneyMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return@forEach
                if (amount <= 0.0 || amount > 100_000.0) return@forEach
                val parsedDate = extractDateLabel(line)
                val lineUrl = urlRegex.find(line)?.groupValues?.get(1)?.let(::normalizeUrl) ?: primaryUrl
                val rawLabel = line.replace(moneyRegex, "").replace(urlRegex, "").trim(':', '-', '•', ' ')
                val billTitle = rawLabel.takeIf { it.length in 3..46 } ?: "$docTitle Payment"
                val key = "${norm(billTitle)}|$amount"
                if (seen.add(key)) {
                    bills += PickyDocBillCandidate(
                        id = "cand_b_${bills.size}",
                        title = billTitle,
                        amount = amount,
                        dueDate = parsedDate,
                        payUrl = lineUrl
                    )
                }
            }
        }
        return bills.take(6)
    }

    private fun detectTasksLeadsAndTips(
        lines: List<String>,
        links: List<Pair<String, String>>,
        primaryUrl: String
    ): Triple<List<PickyDocTaskCandidate>, List<PickyDocTaskCandidate>, List<String>> {
        val tasks = mutableListOf<PickyDocTaskCandidate>()
        val leads = mutableListOf<PickyDocTaskCandidate>()
        val tips = mutableListOf<String>()
        val seenTitles = mutableSetOf<String>()

        var inOptionalSection = false
        var inTipsSection = false

        lines.forEach { rawLine ->
            val line = rawLine.trimStart('-', '•', '*', '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', '.', ')', ' ')
            if (line.length < 6) return@forEach
            val lower = line.lowercase()

            // Section context switches
            if ("other programs" in lower || "you may qualify" in lower || "might be eligible" in lower) {
                inOptionalSection = true
                inTipsSection = false
                if (line.length < 75 && !line.contains("http")) return@forEach
            } else if ("helpful tips" in lower || "tips before" in lower) {
                inTipsSection = true
                inOptionalSection = false
                if (line.length < 55) return@forEach
            } else if ("what to do next" in lower || "next steps" in lower || "action required" in lower) {
                inOptionalSection = false
                inTipsSection = false
                if (line.length < 40) return@forEach
            }

            // Skip pure metadata rows (Phone:, Email:, Confirmation Number:)
            if (Regex("""(?i)^(?:confirmation|case|account|organization|phone|support phone|email|portal|date|address)\s*(?:#|id|number)?\s*:""").containsMatchIn(line)) {
                return@forEach
            }

            val lineUrl = urlRegex.find(line)?.groupValues?.get(1)?.let(::normalizeUrl)
                ?: links.firstOrNull { (lbl, _) -> lbl.length >= 4 && lbl.lowercase() in lower }?.second
                ?: ""

            val cleanedTitle = line
                .replace(urlRegex, "")
                .replace(Regex("""\s+at\s*$""", RegexOption.IGNORE_CASE), "")
                .trim(' ', ':', '-', '•', '.')
                .take(92)
            if (cleanedTitle.length < 6) return@forEach

            if (inTipsSection || tipKeywords.any { it in lower }) {
                if (tips.none { norm(it) == norm(cleanedTitle) }) {
                    tips += cleanedTitle
                }
                return@forEach
            }

            val parsedDate = extractDateKeyAndDay(line)
            val parsedTime = timeRegex.find(line)?.groupValues?.get(1)?.uppercase().orEmpty()
            val isOptional = inOptionalSection || optionalLeadKeywords.any { it in lower }
            val isAction = actionKeywords.any { it in lower } || parsedDate != null || rawLine.startsWith("-") || rawLine.startsWith("•")

            if (isOptional) {
                if (seenTitles.add("lead:${norm(cleanedTitle)}")) {
                    leads += PickyDocTaskCandidate(
                        id = "cand_l_${leads.size}",
                        title = cleanedTitle,
                        dateKey = parsedDate?.first,
                        dayKey = parsedDate?.second ?: "Mon",
                        timeSlot = parsedTime,
                        priority = "Low",
                        linkUrl = lineUrl.ifBlank { primaryUrl },
                        isOptionalLead = true
                    )
                }
            } else if (isAction) {
                if (seenTitles.add("task:${norm(cleanedTitle)}")) {
                    val priority = when {
                        "interview" in lower || "appointment" in lower || "deadline" in lower || "required" in lower || "urgent" in lower || "before " in lower -> "High"
                        parsedDate != null -> "High"
                        else -> "Medium"
                    }
                    tasks += PickyDocTaskCandidate(
                        id = "cand_t_${tasks.size}",
                        title = cleanedTitle,
                        dateKey = parsedDate?.first,
                        dayKey = parsedDate?.second ?: "Mon",
                        timeSlot = parsedTime,
                        priority = priority,
                        linkUrl = lineUrl.ifBlank { if ("track" in lower || "portal" in lower || "online" in lower || "upload" in lower) primaryUrl else "" },
                        isOptionalLead = false
                    )
                }
            }
        }

        return Triple(tasks.take(10), leads.take(8), tips.take(6))
    }

    private fun extractDateKeyAndDay(line: String): Pair<String, String>? {
        isoDateRegex.find(line)?.let { m ->
            val monthIdx = (m.groupValues[2].toIntOrNull() ?: return null) - 1
            val day = m.groupValues[3].toIntOrNull() ?: return null
            if (monthIdx in 0..11) {
                val safeDay = day.coerceIn(1, PickyCalendar2026.daysInMonth(monthIdx))
                return PickyCalendar2026.dateKey(monthIdx, safeDay) to PickyCalendar2026.weekdayShort(monthIdx, safeDay)
            }
        }
        namedDateRegex.find(line)?.let { m ->
            val monthIdx = monthNameToIndex[m.groupValues[1].lowercase()] ?: return null
            val day = m.groupValues[2].toIntOrNull() ?: return null
            if (day in 1..31) {
                val safeDay = day.coerceIn(1, PickyCalendar2026.daysInMonth(monthIdx))
                return PickyCalendar2026.dateKey(monthIdx, safeDay) to PickyCalendar2026.weekdayShort(monthIdx, safeDay)
            }
        }
        numericDateRegex.find(line)?.let { m ->
            val monthIdx = (m.groupValues[1].toIntOrNull() ?: return null) - 1
            val day = m.groupValues[2].toIntOrNull() ?: return null
            if (monthIdx in 0..11 && day in 1..31) {
                val safeDay = day.coerceIn(1, PickyCalendar2026.daysInMonth(monthIdx))
                return PickyCalendar2026.dateKey(monthIdx, safeDay) to PickyCalendar2026.weekdayShort(monthIdx, safeDay)
            }
        }
        return null
    }

    private fun extractDateLabel(line: String): String {
        namedDateRegex.find(line)?.let { return it.value.trim() }
        numericDateRegex.find(line)?.let { return it.value.trim() }
        isoDateRegex.find(line)?.let { return it.value.trim() }
        return ""
    }

    private fun normalizeUrl(raw: String): String {
        val cleaned = raw.trim().trimEnd('.', ',', ';', ')', ']')
        return if (cleaned.startsWith("http://", true) || cleaned.startsWith("https://", true)) cleaned else "https://$cleaned"
    }

    private fun norm(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun digitsOnly(s: String): String = s.filter { it.isDigit() }
}
