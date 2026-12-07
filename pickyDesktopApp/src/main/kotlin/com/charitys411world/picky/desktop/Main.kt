package com.charitys411world.picky.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.neuroos.app.planner.PickyPlannerHost
import java.awt.Dimension
import javax.imageio.ImageIO

private val PickyDesktopScheme = lightColorScheme(
    primary = Color(0xFF7A9E7E),
    onPrimary = Color.White,
    secondary = Color(0xFF5D8362),
    onSecondary = Color.White,
    background = Color(0xFFF3EFE8),
    onBackground = Color(0xFF222831),
    surface = Color(0xFFFAF7F2),
    onSurface = Color(0xFF222831),
    surfaceVariant = Color(0xFFE8F0E9),
    onSurfaceVariant = Color(0xFF5A6577),
    outline = Color(0xFFB5D1B8)
)

private fun loadWindowIconPainter() = runCatching {
    val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("picky_icon.png")
    stream?.use { ImageIO.read(it)?.toPainter() }
}.getOrNull()

fun main() = application {
    // Open maximized across the full monitor immediately; F11 or the top-right pill toggles true full-screen takeover.
    val windowState = rememberWindowState(
        placement = WindowPlacement.Maximized,
        size = DpSize(1440.dp, 900.dp)
    )
    val tts = remember { PickyDesktopTts() }
    val windowIcon = remember { loadWindowIconPainter() }

    fun toggleFullScreen() {
        windowState.placement = if (windowState.placement == WindowPlacement.Fullscreen) {
            WindowPlacement.Maximized
        } else {
            WindowPlacement.Fullscreen
        }
    }

    Window(
        onCloseRequest = {
            tts.shutdown()
            exitApplication()
        },
        state = windowState,
        title = "P.I.C.K.Y. Planner — Personalize It. Change It. Keep it You.",
        icon = windowIcon,
        onKeyEvent = { event ->
            if (event.type == KeyEventType.KeyDown) {
                when (event.key) {
                    Key.F11 -> {
                        toggleFullScreen()
                        true
                    }
                    Key.Escape -> {
                        if (windowState.placement == WindowPlacement.Fullscreen) {
                            windowState.placement = WindowPlacement.Maximized
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            } else {
                false
            }
        }
    ) {
        window.minimumSize = Dimension(880, 620)

        val storage = remember { PickyDesktopStorage() }
        var voiceEnabled by remember { mutableStateOf(storage.loadVoiceEnabled()) }
        val isFullScreen = windowState.placement == WindowPlacement.Fullscreen

        fun speakIfEnabled(text: String) {
            if (voiceEnabled) tts.speak(text)
        }

        MaterialTheme(colorScheme = PickyDesktopScheme) {
            Box(modifier = Modifier.fillMaxSize()) {
                PickyPlannerHost(
                    storage = storage,
                    speak = ::speakIfEnabled,
                    standaloneMode = true,
                    onExportBackup = { raw -> storage.exportToFileDialog(window, raw) },
                    onImportBackup = { storage.importFromFileDialog(window) },
                    onVoiceConfigChanged = { id, spd -> tts.configure(id, spd) },
                    customVoiceFolderHint = tts.customVoiceFolderPath(),
                    windowOverlayActions = {
                        Surface(
                            color = if (voiceEnabled) Color(0xFF7A9E7E) else Color(0xFFFAF7F2).copy(alpha = 0.86f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF7A9E7E).copy(alpha = 0.45f)),
                            modifier = Modifier.clickable {
                                voiceEnabled = !voiceEnabled
                                storage.saveVoiceEnabled(voiceEnabled)
                                if (!voiceEnabled) tts.stop() else tts.speak("Voice guidance on")
                            }
                        ) {
                            Text(
                                if (voiceEnabled) "🔊" else "🔇",
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }

                        Surface(
                            color = Color(0xFFFAF7F2).copy(alpha = 0.88f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF7A9E7E).copy(alpha = 0.45f)),
                            modifier = Modifier.clickable { toggleFullScreen() }
                        ) {
                            Text(
                                if (isFullScreen) "🗗 Exit Full" else "⛶ Full Screen",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF222831),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                )
            }
        }
    }
}
