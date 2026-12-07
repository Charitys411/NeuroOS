package com.neuroos.app.planner

import androidx.compose.ui.graphics.ImageBitmap

actual fun pickyPlatformSupportsFileImport(): Boolean = false

actual fun pickyPickAndImportCoverImage(): Pair<String, PickyExtractedPalette>? = null

actual fun pickyPasteCoverImageFromClipboard(): Pair<String, PickyExtractedPalette>? = null

actual fun pickyImportCoverFromFilePath(path: String): Pair<String, PickyExtractedPalette>? = null

actual fun pickyListQuickCoverSuggestions(): List<PickyQuickImageItem> = emptyList()

actual fun pickyRegisterWindowImageDropHandler(onImageFileDropped: (String) -> Unit) {}

actual fun pickyClearWindowImageDropHandler() {}

actual fun pickyExtractPaletteFromImagePath(path: String): PickyExtractedPalette? = null

actual fun pickyLoadLocalImageBitmap(path: String): ImageBitmap? = null

actual fun pickyPickAndImportPackZipOrImage(): PickyImportedPack? = null

actual fun pickyListImportedPacks(): List<PickyImportedPack> = emptyList()

object PickyAndroidUrlBridge {
    @Volatile
    var urlOpener: ((String) -> Boolean)? = null
}

actual fun pickyPickAndImportBankCsv(): List<PickyBudgetEntry>? = null

actual fun pickyOpenExternalUrl(url: String): Boolean {
    val clean = url.trim()
    if (clean.isEmpty()) return false
    val normalized = if (clean.startsWith("http://", true) || clean.startsWith("https://", true) || clean.startsWith("mailto:", true) || clean.startsWith("tel:", true)) {
        clean
    } else {
        "https://$clean"
    }
    return PickyAndroidUrlBridge.urlOpener?.invoke(normalized) ?: false
}

actual fun pickyPlatformSupportsDocImport(): Boolean = false

actual fun pickyPickAndReadDocument(): PickyRawDocument? = null

actual fun pickyReadDocumentFromPath(path: String): PickyRawDocument? = null

actual fun pickyPickWatchInboxFolder(): String? = null

actual fun pickyListUnprocessedInboxDocs(folderPath: String, processedPaths: Set<String>): List<String> = emptyList()
