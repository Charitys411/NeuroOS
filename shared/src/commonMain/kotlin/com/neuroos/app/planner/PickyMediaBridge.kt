package com.neuroos.app.planner

import androidx.compose.ui.graphics.ImageBitmap

/**
 * Extracted harmonious color palette from an uploaded cover art image (100% offline).
 */
data class PickyExtractedPalette(
    val accentHex: Long,
    val lightHex: Long,
    val darkHex: Long,
    val deskHex: Long,
    val swatchesHex: List<Long>
)

/**
 * A user-imported sticker / cover / theme pack unzipped locally into ~/.pickyplanner/packs/<id>/.
 * Automatically captures artist attribution from credits.txt / license.txt / readme.txt when present.
 */
data class PickyImportedPack(
    val id: String,
    val name: String,
    val authorCredit: String,
    val licenseNote: String,
    val stickerPaths: List<String>,
    val coverPaths: List<String>
)

/**
 * Quick visual thumbnail candidate discovered locally (Saved Covers, Pictures, Downloads)
 * so users can pick their own cover art in 1 click without hunting through folders.
 */
data class PickyQuickImageItem(
    val path: String,
    val label: String,
    val sourceGroup: String // "Saved Covers", "Pictures", "Downloads"
)

expect fun pickyPlatformSupportsFileImport(): Boolean

expect fun pickyPickAndImportCoverImage(): Pair<String, PickyExtractedPalette>?

expect fun pickyPasteCoverImageFromClipboard(): Pair<String, PickyExtractedPalette>?

expect fun pickyImportCoverFromFilePath(path: String): Pair<String, PickyExtractedPalette>?

expect fun pickyListQuickCoverSuggestions(): List<PickyQuickImageItem>

expect fun pickyRegisterWindowImageDropHandler(onImageFileDropped: (String) -> Unit)

expect fun pickyClearWindowImageDropHandler()

expect fun pickyExtractPaletteFromImagePath(path: String): PickyExtractedPalette?

expect fun pickyLoadLocalImageBitmap(path: String): ImageBitmap?

expect fun pickyPickAndImportPackZipOrImage(): PickyImportedPack?

expect fun pickyListImportedPacks(): List<PickyImportedPack>

expect fun pickyPickAndImportBankCsv(): List<PickyBudgetEntry>?

expect fun pickyOpenExternalUrl(url: String): Boolean

/**
 * Extracted text + embedded hyperlinks from a local PDF, TXT, MD, or pasted document
 * for P.I.C.K.Y.'s opt-in Interactive Document Report (100% offline/local).
 */
data class PickyRawDocument(
    val sourceName: String,
    val sourcePath: String? = null,
    val plainText: String,
    val embeddedLinks: List<Pair<String, String>> = emptyList()
)

expect fun pickyPlatformSupportsDocImport(): Boolean

expect fun pickyPickAndReadDocument(): PickyRawDocument?

expect fun pickyReadDocumentFromPath(path: String): PickyRawDocument?

expect fun pickyPickWatchInboxFolder(): String?

expect fun pickyListUnprocessedInboxDocs(folderPath: String, processedPaths: Set<String>): List<String>
