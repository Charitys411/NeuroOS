package com.neuroos.app.planner

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Graphics2D
import java.awt.Image as AwtImage
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDropEvent
import java.awt.image.BufferedImage
import java.io.File
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import org.apache.pdfbox.text.PDFTextStripper
import org.jetbrains.skia.Image as SkiaImage

private object DesktopPickyMediaDirs {
    val root: File = File(System.getProperty("user.home"), ".pickyplanner")
    val covers: File = File(root, "covers")
    val packs: File = File(root, "packs")

    fun ensure() {
        if (!covers.exists()) covers.mkdirs()
        if (!packs.exists()) packs.mkdirs()
    }
}

private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()
private val supportedImageExts = setOf("png", "jpg", "jpeg", "webp")

@Volatile
private var activeImageDropCallback: ((String) -> Unit)? = null

private fun preferredPicturesDir(): File {
    val home = File(System.getProperty("user.home"))
    return listOf(
        File(home, "OneDrive/Pictures"),
        File(home, "Pictures"),
        File(home, "Downloads"),
        home
    ).firstOrNull { it.exists() && it.isDirectory } ?: home
}

private fun preferredDownloadsDir(): File {
    val home = File(System.getProperty("user.home"))
    return listOf(
        File(home, "Downloads"),
        File(home, "OneDrive/Pictures"),
        File(home, "Pictures"),
        home
    ).firstOrNull { it.exists() && it.isDirectory } ?: home
}

/**
 * Opens the modern Windows 11 native File Explorer picker (with photo thumbnails, Quick Access & OneDrive)
 * instead of Java AWT's legacy Windows 98 FileDialog box. Falls back cleanly on non-Windows OSes.
 */
private fun openModernNativeFileDialog(
    title: String,
    filterSpec: String,
    initialDir: File,
    multiSelect: Boolean
): List<File> {
    val isWindows = System.getProperty("os.name").orEmpty().lowercase().contains("win")
    if (isWindows) {
        val safeTitle = title.replace("'", "''")
        val safeFilter = filterSpec.replace("'", "''")
        val safeDir = initialDir.absolutePath.replace("'", "''")
        val psScript = buildString {
            append("Add-Type -AssemblyName System.Windows.Forms; ")
            append("\$d = New-Object System.Windows.Forms.OpenFileDialog; ")
            append("\$d.AutoUpgradeEnabled = \$true; ")
            append("\$d.Title = '$safeTitle'; ")
            append("\$d.Filter = '$safeFilter'; ")
            append("\$d.InitialDirectory = '$safeDir'; ")
            append("\$d.Multiselect = ${if (multiSelect) "\$true" else "\$false"}; ")
            append("\$owner = New-Object System.Windows.Forms.Form; \$owner.TopMost = \$true; ")
            append("if (\$d.ShowDialog(\$owner) -eq [System.Windows.Forms.DialogResult]::OK) { ")
            append("  \$d.FileNames | ForEach-Object { Write-Output \$_ } ")
            append("}; \$owner.Dispose()")
        }
        val nativeResult = runCatching {
            val pb = ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-NonInteractive",
                "-STA",
                "-WindowStyle", "Hidden",
                "-Command", psScript
            )
            pb.redirectErrorStream(false)
            val proc = pb.start()
            val lines = proc.inputStream.bufferedReader(Charsets.UTF_8).readLines()
            val exit = proc.waitFor()
            if (exit == 0) {
                lines.map { it.trim() }.filter { it.isNotEmpty() }.map { File(it) }.filter { it.exists() && it.isFile }
            } else {
                null
            }
        }.getOrNull()
        if (nativeResult != null) return nativeResult
    }

    // Fallback for macOS / Linux or restricted environments
    val ownerFrame = Frame.getFrames().firstOrNull { it.isVisible }
    val dialog = FileDialog(ownerFrame, title, FileDialog.LOAD)
    dialog.directory = initialDir.absolutePath
    dialog.isMultipleMode = multiSelect
    dialog.isVisible = true
    return dialog.files?.filter { it.exists() && it.isFile }.orEmpty()
}

actual fun pickyPlatformSupportsFileImport(): Boolean = true

actual fun pickyImportCoverFromFilePath(path: String): Pair<String, PickyExtractedPalette>? {
    return runCatching {
        DesktopPickyMediaDirs.ensure()
        val src = File(path)
        if (!src.exists() || !src.isFile) return null
        val ext = src.extension.lowercase().ifBlank { "png" }
        if (ext !in supportedImageExts) return null

        // If already inside ~/.pickyplanner/covers/, reuse directly without duplicating
        val dst = if (src.parentFile?.canonicalPath == DesktopPickyMediaDirs.covers.canonicalPath) {
            src
        } else {
            val target = File(DesktopPickyMediaDirs.covers, "cover_${System.currentTimeMillis()}.$ext")
            src.copyTo(target, overwrite = true)
            target
        }

        val palette = extractPaletteOffline(dst)
        bitmapCache.remove(dst.absolutePath)
        dst.absolutePath to palette
    }.getOrNull()
}

actual fun pickyPickAndImportCoverImage(): Pair<String, PickyExtractedPalette>? {
    return runCatching {
        val chosen = openModernNativeFileDialog(
            title = "Choose Cover Art Photo",
            filterSpec = "Images (*.png;*.jpg;*.jpeg;*.webp)|*.png;*.jpg;*.jpeg;*.webp|All Files (*.*)|*.*",
            initialDir = preferredPicturesDir(),
            multiSelect = false
        ).firstOrNull() ?: return null
        pickyImportCoverFromFilePath(chosen.absolutePath)
    }.getOrNull()
}

actual fun pickyPasteCoverImageFromClipboard(): Pair<String, PickyExtractedPalette>? {
    return runCatching {
        DesktopPickyMediaDirs.ensure()
        val clipboard = Toolkit.getDefaultToolkit().systemClipboard
        val transferable = clipboard.getContents(null) ?: return null

        // 1. User copied an image directly (right-click Copy Image in browser/Canva/Photos/Snipping Tool)
        if (transferable.isDataFlavorSupported(DataFlavor.imageFlavor)) {
            val awtImg = transferable.getTransferData(DataFlavor.imageFlavor) as? AwtImage ?: return null
            val buffered = if (awtImg is BufferedImage) {
                awtImg
            } else {
                val w = awtImg.getWidth(null).coerceAtLeast(1)
                val h = awtImg.getHeight(null).coerceAtLeast(1)
                BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB).also { bi ->
                    val g: Graphics2D = bi.createGraphics()
                    g.drawImage(awtImg, 0, 0, null)
                    g.dispose()
                }
            }
            val dst = File(DesktopPickyMediaDirs.covers, "cover_clip_${System.currentTimeMillis()}.png")
            ImageIO.write(buffered, "png", dst)
            val palette = extractPaletteOffline(dst)
            bitmapCache.remove(dst.absolutePath)
            return dst.absolutePath to palette
        }

        // 2. User pressed Ctrl+C on an image file in File Explorer
        if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
            @Suppress("UNCHECKED_CAST")
            val files = transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<File>
            val imgFile = files?.firstOrNull { it.isFile && it.extension.lowercase() in supportedImageExts }
            if (imgFile != null) {
                return pickyImportCoverFromFilePath(imgFile.absolutePath)
            }
        }
        null
    }.getOrNull()
}

actual fun pickyListQuickCoverSuggestions(): List<PickyQuickImageItem> {
    return runCatching {
        DesktopPickyMediaDirs.ensure()
        val home = File(System.getProperty("user.home"))
        val out = mutableListOf<PickyQuickImageItem>()
        val seen = HashSet<String>()

        fun cleanLabel(file: File): String = file.nameWithoutExtension
            .removePrefix("cover_clip_")
            .removePrefix("cover_")
            .removePrefix("vecteezy_")
            .replace(Regex("_\\d+(_\\d+)?$"), "")
            .replace('-', ' ')
            .replace('_', ' ')
            .trim()
            .split(Regex("\\s+"))
            .take(3)
            .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
            .ifBlank { "My Photo" }

        fun scanDir(dir: File, group: String, limit: Int) {
            if (!dir.exists() || !dir.isDirectory) return
            dir.listFiles { f ->
                f.isFile &&
                    !f.name.startsWith(".") &&
                    f.extension.lowercase() in supportedImageExts &&
                    f.length() in 1_024L..20_000_000L
            }
                ?.sortedByDescending { it.lastModified() }
                ?.take(limit)
                ?.forEach { file ->
                    if (seen.add(file.absolutePath)) {
                        out.add(PickyQuickImageItem(file.absolutePath, cleanLabel(file), group))
                    }
                }
        }

        scanDir(DesktopPickyMediaDirs.covers, "Saved Covers", 12)
        scanDir(File(home, "OneDrive/Pictures"), "Pictures", 12)
        scanDir(File(home, "Pictures"), "Pictures", 12)
        scanDir(File(home, "Downloads"), "Downloads", 12)
        out
    }.getOrDefault(emptyList())
}

actual fun pickyRegisterWindowImageDropHandler(onImageFileDropped: (String) -> Unit) {
    activeImageDropCallback = onImageFileDropped
    SwingUtilities.invokeLater {
        runCatching {
            val frames = Frame.getFrames().filter { it.isVisible }
            frames.forEach { frame ->
                frame.dropTarget = DropTarget(frame, DnDConstants.ACTION_COPY, object : DropTargetAdapter() {
                    override fun drop(dtde: DropTargetDropEvent) {
                        runCatching {
                            dtde.acceptDrop(DnDConstants.ACTION_COPY)
                            val transferable = dtde.transferable
                            if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                                @Suppress("UNCHECKED_CAST")
                                val files = transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<File>
                                val img = files?.firstOrNull { it.isFile && it.extension.lowercase() in supportedImageExts }
                                if (img != null) {
                                    activeImageDropCallback?.invoke(img.absolutePath)
                                    dtde.dropComplete(true)
                                    return
                                }
                            }
                            dtde.dropComplete(false)
                        }
                    }
                }, true)
            }
        }
    }
}

actual fun pickyClearWindowImageDropHandler() {
    activeImageDropCallback = null
}

actual fun pickyExtractPaletteFromImagePath(path: String): PickyExtractedPalette? {
    val file = File(path)
    if (!file.exists()) return null
    return runCatching { extractPaletteOffline(file) }.getOrNull()
}

actual fun pickyLoadLocalImageBitmap(path: String): ImageBitmap? {
    if (path.isBlank()) return null
    bitmapCache[path]?.let { return it }
    val file = File(path)
    if (!file.exists() || !file.isFile) return null
    return runCatching {
        val bytes = file.readBytes()
        val bitmap = SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
        if (bitmapCache.size > 64) {
            val firstKey = bitmapCache.keys.firstOrNull()
            if (firstKey != null) bitmapCache.remove(firstKey)
        }
        bitmapCache[path] = bitmap
        bitmap
    }.getOrNull()
}

actual fun pickyPickAndImportPackZipOrImage(): PickyImportedPack? {
    return runCatching {
        DesktopPickyMediaDirs.ensure()
        val chosenFiles = openModernNativeFileDialog(
            title = "Import Sticker / Theme Pack(s) (.zip, .png, .jpg)",
            filterSpec = "Sticker Packs & Images (*.zip;*.png;*.jpg;*.jpeg)|*.zip;*.png;*.jpg;*.jpeg|All Files (*.*)|*.*",
            initialDir = preferredDownloadsDir(),
            multiSelect = true
        )
        if (chosenFiles.isEmpty()) return null

        val first = chosenFiles.first()
        val rawBase = first.nameWithoutExtension
            .removePrefix("vecteezy_")
            .replace(Regex("_\\d+(_\\d+)?$"), "")
            .replace('-', ' ')
            .replace('_', ' ')
            .replace(Regex("[^A-Za-z0-9 ]"), "")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
            .ifBlank { "Imported Pack" }

        val displayTitle = if (chosenFiles.size > 1) "$rawBase (+${chosenFiles.size - 1} more)" else rawBase
        val packId = rawBase.lowercase().replace(Regex("\\s+"), "_").take(32) + "_" + (System.currentTimeMillis() % 100000)
        val packDir = File(DesktopPickyMediaDirs.packs, packId)
        packDir.mkdirs()

        var sawVecteezy = false
        chosenFiles.forEach { src ->
            val lower = src.name.lowercase()
            if (lower.contains("vecteezy")) sawVecteezy = true
            if (lower.endsWith(".zip")) {
                val canonicalRoot = packDir.canonicalPath
                ZipInputStream(src.inputStream().buffered()).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val entryName = entry.name.replace('\\', '/')
                            val simpleName = entryName.substringAfterLast('/')
                            if (simpleName.lowercase().contains("vecteezy")) sawVecteezy = true
                            val isHidden = entryName.contains("__MACOSX") || simpleName.startsWith(".")
                            val ext = simpleName.substringAfterLast('.', "").lowercase()
                            val allowed = ext in setOf("png", "jpg", "jpeg", "webp", "txt", "md", "json", "pdf")
                            if (!isHidden && allowed && simpleName.isNotBlank()) {
                                val target = File(packDir, simpleName)
                                if (target.canonicalPath.startsWith(canonicalRoot)) {
                                    target.parentFile?.mkdirs()
                                    target.outputStream().buffered().use { out -> zis.copyTo(out) }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } else {
                val dst = File(packDir, src.name)
                src.copyTo(dst, overwrite = true)
            }
        }

        File(packDir, ".picky_pack_name.txt").writeText(displayTitle, Charsets.UTF_8)
        if (sawVecteezy && !File(packDir, "credits.txt").exists()) {
            File(packDir, "credits.txt").writeText(
                "Graphics by Vecteezy.com (Free License — Attribution Required; personal local import only)",
                Charsets.UTF_8
            )
        }

        scanPackDirectory(packDir)
    }.getOrNull()
}

actual fun pickyListImportedPacks(): List<PickyImportedPack> {
    return runCatching {
        DesktopPickyMediaDirs.ensure()
        DesktopPickyMediaDirs.packs
            .listFiles { f -> f.isDirectory }
            ?.sortedByDescending { it.lastModified() }
            ?.mapNotNull { scanPackDirectory(it) }
            ?: emptyList()
    }.getOrDefault(emptyList())
}

private fun scanPackDirectory(dir: File): PickyImportedPack? {
    val allFiles = dir.walkTopDown().filter { it.isFile }.toList()
    val imageExts = setOf("png", "jpg", "jpeg", "webp")
    val images = allFiles
        .filter { it.extension.lowercase() in imageExts && !it.name.startsWith(".") }
        .sortedBy { it.name.lowercase() }
    if (images.isEmpty()) return null

    val coverPaths = mutableListOf<String>()
    val stickerPaths = mutableListOf<String>()
    images.forEach { img ->
        val lower = img.path.lowercase()
        if (lower.contains("cover") || lower.contains("banner") || lower.contains("wallpaper") || lower.contains("background")) {
            coverPaths.add(img.absolutePath)
        } else {
            stickerPaths.add(img.absolutePath)
        }
    }
    // Make sure all images are browseable in the pack grid even if they are banners/wallpapers
    val allBrowseable = (stickerPaths + coverPaths).distinct()

    val nameFile = File(dir, ".picky_pack_name.txt")
    val displayName = if (nameFile.exists()) {
        nameFile.readText(Charsets.UTF_8).trim().ifBlank { dir.name }
    } else {
        dir.name.replace('_', ' ')
    }

    // Automatically detect artist credit / license text from bundled credits.txt, license.txt, readme.txt, or Vecteezy PDF
    val creditFile = allFiles.firstOrNull { f ->
        val n = f.name.lowercase()
        (n.contains("credit") || n.contains("license") || n.contains("attribution") || n.contains("readme")) &&
            f.extension.lowercase() in setOf("txt", "md")
    }
    val hasVecteezyPdf = allFiles.any { it.name.lowercase().contains("vecteezy") && it.extension.lowercase() == "pdf" }
    val rawCredit = creditFile?.runCatching { readText(Charsets.UTF_8).trim() }?.getOrNull().orEmpty()
    val firstLine = rawCredit.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
    val authorCredit = when {
        firstLine.isNotEmpty() -> firstLine.take(140)
        hasVecteezyPdf || displayName.lowercase().contains("vecteezy") ->
            "Graphics by Vecteezy.com (Attribution Required — see Vecteezy-License-Information.pdf)"
        else -> "User-imported local pack (${dir.name})"
    }
    val licenseNote = if (rawCredit.length > firstLine.length + 2) {
        rawCredit.take(260)
    } else {
        "Stored locally on your device (~/.pickyplanner/packs/). Please include creator credit if required by the pack's license."
    }

    return PickyImportedPack(
        id = dir.name,
        name = displayName,
        authorCredit = authorCredit,
        licenseNote = licenseNote,
        stickerPaths = allBrowseable,
        coverPaths = coverPaths
    )
}

actual fun pickyPickAndImportBankCsv(): List<PickyBudgetEntry>? {
    return runCatching {
        val file = openModernNativeFileDialog(
            title = "Import Bank / Card Statement (.csv)",
            filterSpec = "CSV Statements (*.csv)|*.csv|All Files (*.*)|*.*",
            initialDir = preferredDownloadsDir(),
            multiSelect = false
        ).firstOrNull() ?: return null

        parseBankCsvLines(file.readLines(Charsets.UTF_8))
    }.getOrNull()
}

internal fun parseBankCsvLines(lines: List<String>): List<PickyBudgetEntry> {
    if (lines.isEmpty()) return emptyList()
    val result = mutableListOf<PickyBudgetEntry>()
    val now = System.currentTimeMillis()

    fun splitCsvRow(line: String): List<String> {
        val cols = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    cols.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        cols.add(sb.toString().trim())
        return cols
    }

    val header = splitCsvRow(lines.first()).map { it.lowercase() }
    val hasHeader = header.any { it.contains("amount") || it.contains("desc") || it.contains("date") || it.contains("debit") || it.contains("memo") }
    val startIdx = if (hasHeader) 1 else 0

    val dateCol = header.indexOfFirst { it.contains("date") }.takeIf { hasHeader && it >= 0 } ?: 0
    val descCol = header.indexOfFirst { it.contains("desc") || it.contains("name") || it.contains("merchant") || it.contains("memo") || it.contains("payee") }
        .takeIf { hasHeader && it >= 0 } ?: 1
    val amountCol = header.indexOfFirst { it == "amount" || it.contains("amount") }.takeIf { hasHeader && it >= 0 }
    val debitCol = header.indexOfFirst { it.contains("debit") || it.contains("withdraw") || it.contains("charge") }.takeIf { hasHeader && it >= 0 }
    val creditCol = header.indexOfFirst { it.contains("credit") || it.contains("deposit") }.takeIf { hasHeader && it >= 0 }

    for (i in startIdx until lines.size) {
        val raw = lines[i].trim()
        if (raw.isEmpty()) continue
        val cols = splitCsvRow(raw)
        if (cols.size < 2) continue

        val dueDate = cols.getOrNull(dateCol).orEmpty().take(16)
        val title = cols.getOrNull(descCol)?.ifBlank { "Bank Entry" } ?: "Bank Entry"

        fun parseMoney(s: String?): Double? {
            if (s.isNullOrBlank()) return null
            val clean = s.replace("$", "").replace(",", "").replace(" ", "").trim()
            val negParen = clean.startsWith("(") && clean.endsWith(")")
            val numStr = if (negParen) clean.substring(1, clean.length - 1) else clean
            val v = numStr.toDoubleOrNull() ?: return null
            return if (negParen) -abs(v) else v
        }

        var amt: Double? = null
        var isIncome = false
        if (amountCol != null && amountCol < cols.size) {
            val v = parseMoney(cols[amountCol])
            if (v != null && abs(v) > 0.001) {
                isIncome = v > 0
                amt = abs(v)
            }
        } else if (debitCol != null || creditCol != null) {
            val credit = creditCol?.let { cols.getOrNull(it) }?.let(::parseMoney)
            val debit = debitCol?.let { cols.getOrNull(it) }?.let(::parseMoney)
            if (credit != null && abs(credit) > 0.001) {
                isIncome = true
                amt = abs(credit)
            } else if (debit != null && abs(debit) > 0.001) {
                isIncome = false
                amt = abs(debit)
            }
        } else {
            // Fallback: last numeric column
            val fallbackVal = cols.asReversed().firstNotNullOfOrNull(::parseMoney)
            if (fallbackVal != null && abs(fallbackVal) > 0.001) {
                isIncome = fallbackVal > 0
                amt = abs(fallbackVal)
            }
        }

        if (amt != null) {
            result.add(
                PickyBudgetEntry(
                    id = "csv_${now}_$i",
                    title = title.take(60),
                    amount = amt,
                    isIncome = isIncome,
                    dueDate = dueDate,
                    paid = true
                )
            )
        }
    }
    return result.take(100)
}

actual fun pickyOpenExternalUrl(url: String): Boolean {
    val clean = url.trim()
    if (clean.isEmpty()) return false
    val normalized = if (clean.startsWith("http://", true) || clean.startsWith("https://", true)) {
        clean
    } else {
        "https://$clean"
    }
    return runCatching {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(URI(normalized))
            true
        } else {
            false
        }
    }.getOrDefault(false)
}

/**
 * Pure-JVM offline quantized color palette extractor.
 * Samples pixels across the uploaded cover image, finds distinct dominant & vibrant hues,
 * and builds an accent, soft pastel highlight, deep spine shade, and desk backdrop color.
 */
private fun extractPaletteOffline(file: File): PickyExtractedPalette {
    val img: BufferedImage = ImageIO.read(file)
        ?: return PickyExtractedPalette(
            accentHex = 0xFF7A9E7EL,
            lightHex = 0xFFE8F0E9L,
            darkHex = 0xFF2F4838L,
            deskHex = 0xFFEDE5D9L,
            swatchesHex = listOf(0xFF7A9E7EL, 0xFFE8F0E9L, 0xFF5B7E62L, 0xFFD9C6A5L)
        )

    // Quantize RGB into 16x16x16 buckets (4 bits per channel) for instant, deterministic color clustering
    val counts = HashMap<Int, Int>()
    val rSum = HashMap<Int, Long>()
    val gSum = HashMap<Int, Long>()
    val bSum = HashMap<Int, Long>()

    val stepX = max(1, img.width / 80)
    val stepY = max(1, img.height / 80)
    var y = 0
    while (y < img.height) {
        var x = 0
        while (x < img.width) {
            val argb = img.getRGB(x, y)
            val a = (argb ushr 24) and 0xFF
            if (a >= 128) {
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
                counts[key] = (counts[key] ?: 0) + 1
                rSum[key] = (rSum[key] ?: 0L) + r
                gSum[key] = (gSum[key] ?: 0L) + g
                bSum[key] = (bSum[key] ?: 0L) + b
            }
            x += stepX
        }
        y += stepY
    }

    data class Bucket(val r: Int, val g: Int, val b: Int, val count: Int, val sat: Float, val lum: Float)

    val buckets = counts.entries.map { (key, cnt) ->
        val r = (rSum[key]!! / cnt).toInt().coerceIn(0, 255)
        val g = (gSum[key]!! / cnt).toInt().coerceIn(0, 255)
        val b = (bSum[key]!! / cnt).toInt().coerceIn(0, 255)
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val sat = if (mx == 0) 0f else (mx - mn).toFloat() / mx.toFloat()
        val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        Bucket(r, g, b, cnt, sat, lum)
    }

    fun dist(a: Bucket, b: Bucket): Int = abs(a.r - b.r) + abs(a.g - b.g) + abs(a.b - b.b)
    fun toHex(r: Int, g: Int, b: Int): Long =
        (0xFFL shl 24) or ((r.coerceIn(0, 255).toLong()) shl 16) or ((g.coerceIn(0, 255).toLong()) shl 8) or b.coerceIn(0, 255).toLong()

    // Pick 5 visually distinct swatches prioritized by frequency + gentle saturation
    val ranked = buckets.sortedByDescending { it.count * (1.0f + it.sat * 2.2f) }
    val distinct = mutableListOf<Bucket>()
    for (b in ranked) {
        if (distinct.none { dist(it, b) < 75 }) {
            distinct.add(b)
            if (distinct.size >= 5) break
        }
    }
    if (distinct.isEmpty()) {
        return PickyExtractedPalette(
            accentHex = 0xFF7A9E7EL,
            lightHex = 0xFFE8F0E9L,
            darkHex = 0xFF2F4838L,
            deskHex = 0xFFEDE5D9L,
            swatchesHex = listOf(0xFF7A9E7EL, 0xFFE8F0E9L, 0xFF5B7E62L, 0xFFD9C6A5L)
        )
    }

    // Choose a readable mid-tone vibrant accent (not pure white, not pitch black)
    val accentBucket = distinct
        .filter { it.lum in 0.18f..0.76f }
        .maxByOrNull { it.sat * 1.8f + (it.count.toFloat() / (distinct.first().count.coerceAtLeast(1))) }
        ?: distinct.first()

    // Ensure accent isn't too pale to read on light paper
    val accentR = if (accentBucket.lum > 0.72f) (accentBucket.r * 0.68f).roundToInt() else accentBucket.r
    val accentG = if (accentBucket.lum > 0.72f) (accentBucket.g * 0.68f).roundToInt() else accentBucket.g
    val accentB = if (accentBucket.lum > 0.72f) (accentBucket.b * 0.68f).roundToInt() else accentBucket.b

    val accentHex = toHex(accentR, accentG, accentB)
    val lightHex = toHex(
        (accentR + (255 - accentR) * 0.80f).roundToInt(),
        (accentG + (255 - accentG) * 0.80f).roundToInt(),
        (accentB + (255 - accentB) * 0.80f).roundToInt()
    )
    val darkHex = toHex((accentR * 0.45f).roundToInt(), (accentG * 0.45f).roundToInt(), (accentB * 0.45f).roundToInt())
    val deskBucket = distinct.last()
    val deskHex = toHex(
        (deskBucket.r + (245 - deskBucket.r) * 0.65f).roundToInt(),
        (deskBucket.g + (240 - deskBucket.g) * 0.65f).roundToInt(),
        (deskBucket.b + (232 - deskBucket.b) * 0.65f).roundToInt()
    )
    val swatches = distinct.map { toHex(it.r, it.g, it.b) }
    return PickyExtractedPalette(
        accentHex = accentHex,
        lightHex = lightHex,
        darkHex = darkHex,
        deskHex = deskHex,
        swatchesHex = swatches
    )
}

private val supportedSmartDocExts = setOf("pdf", "txt", "md", "csv", "html", "htm")

actual fun pickyPlatformSupportsDocImport(): Boolean = true

actual fun pickyPickAndReadDocument(): PickyRawDocument? {
    val picked = openModernNativeFileDialog(
        title = "Choose a PDF, Letter, or Text Document",
        filterSpec = "Documents (*.pdf;*.txt;*.md;*.html;*.csv)|*.pdf;*.txt;*.md;*.html;*.htm;*.csv|PDF Files (*.pdf)|*.pdf|Text Files (*.txt;*.md)|*.txt;*.md|All Files (*.*)|*.*",
        initialDir = preferredDownloadsDir(),
        multiSelect = false
    ).firstOrNull() ?: return null
    return pickyReadDocumentFromPath(picked.absolutePath)
}

actual fun pickyReadDocumentFromPath(path: String): PickyRawDocument? {
    return runCatching {
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        val ext = file.extension.lowercase()
        when (ext) {
            "pdf" -> {
                PDDocument.load(file).use { doc ->
                    val stripper = PDFTextStripper()
                    val text = stripper.getText(doc).orEmpty()
                    val links = mutableListOf<Pair<String, String>>()
                    val seenUrls = mutableSetOf<String>()
                    for (page in doc.pages) {
                        for (ann in page.annotations.orEmpty()) {
                            if (ann is PDAnnotationLink) {
                                val action = ann.action
                                if (action is PDActionURI) {
                                    val uri = action.uri?.trim().orEmpty()
                                    if (uri.isNotEmpty() && seenUrls.add(uri.lowercase())) {
                                        val label = ann.contents?.trim()?.takeIf { it.isNotBlank() }
                                            ?: uri.removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore("/")
                                        links += label to uri
                                    }
                                }
                            }
                        }
                    }
                    PickyRawDocument(
                        sourceName = file.name,
                        sourcePath = file.absolutePath,
                        plainText = text,
                        embeddedLinks = links
                    )
                }
            }
            "html", "htm" -> {
                val raw = file.readText(Charsets.UTF_8)
                val links = Regex("""<a\s+[^>]*href\s*=\s*["']([^"']+)["'][^>]*>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .findAll(raw)
                    .mapNotNull { m ->
                        val href = m.groupValues[1].trim()
                        val label = m.groupValues[2].replace(Regex("<[^>]+>"), "").trim()
                        if (href.startsWith("http", ignoreCase = true)) {
                            (label.ifBlank { href }) to href
                        } else null
                    }
                    .distinctBy { it.second.lowercase() }
                    .toList()
                val plain = raw
                    .replace(Regex("(?is)<(script|style)[^>]*>.*?</(script|style)>"), " ")
                    .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                    .replace(Regex("</(p|div|li|tr|h[1-6])>", RegexOption.IGNORE_CASE), "\n")
                    .replace(Regex("<[^>]+>"), " ")
                    .replace("&nbsp;", " ")
                    .replace("&amp;", "&")
                    .replace("&quot;", "\"")
                    .replace("&#39;", "'")
                PickyRawDocument(
                    sourceName = file.name,
                    sourcePath = file.absolutePath,
                    plainText = plain,
                    embeddedLinks = links
                )
            }
            else -> {
                val text = file.readText(Charsets.UTF_8)
                PickyRawDocument(
                    sourceName = file.name,
                    sourcePath = file.absolutePath,
                    plainText = text,
                    embeddedLinks = emptyList()
                )
            }
        }
    }.getOrNull()
}

actual fun pickyPickWatchInboxFolder(): String? {
    val isWindows = System.getProperty("os.name").orEmpty().lowercase().contains("win")
    if (isWindows) {
        val defaultDir = File(preferredDownloadsDir(), "PICKY-Inbox").apply { mkdirs() }
        val safeDir = defaultDir.absolutePath.replace("'", "''")
        val psScript = buildString {
            append("Add-Type -AssemblyName System.Windows.Forms; ")
            append("\$d = New-Object System.Windows.Forms.FolderBrowserDialog; ")
            append("\$d.Description = 'Choose your optional P.I.C.K.Y. Smart Doc Inbox folder (new PDFs saved here will offer a 1-tap Interactive Report)'; ")
            append("\$d.UseDescriptionForTitle = \$true; ")
            append("\$d.SelectedPath = '$safeDir'; ")
            append("\$owner = New-Object System.Windows.Forms.Form; \$owner.TopMost = \$true; ")
            append("if (\$d.ShowDialog(\$owner) -eq [System.Windows.Forms.DialogResult]::OK) { Write-Output \$d.SelectedPath }; ")
            append("\$owner.Dispose()")
        }
        val picked = runCatching {
            val pb = ProcessBuilder(
                "powershell.exe", "-NoProfile", "-NonInteractive", "-STA", "-WindowStyle", "Hidden", "-Command", psScript
            )
            val proc = pb.start()
            val out = proc.inputStream.bufferedReader(Charsets.UTF_8).readText().trim()
            if (proc.waitFor() == 0 && out.isNotBlank()) out else null
        }.getOrNull()
        if (!picked.isNullOrBlank()) return picked
    }
    return File(DesktopPickyMediaDirs.root, "inbox").apply { mkdirs() }.absolutePath
}

actual fun pickyListUnprocessedInboxDocs(folderPath: String, processedPaths: Set<String>): List<String> {
    if (folderPath.isBlank()) return emptyList()
    return runCatching {
        val dir = File(folderPath)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        dir.listFiles()
            ?.asSequence()
            ?.filter { it.isFile && it.extension.lowercase() in supportedSmartDocExts && it.length() in 1L..25_000_000L }
            ?.sortedByDescending { it.lastModified() }
            ?.map { it.absolutePath }
            ?.filter { it !in processedPaths }
            ?.take(8)
            ?.toList()
            ?: emptyList()
    }.getOrDefault(emptyList())
}
