package com.neuroos.desktop

import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.neuroos.app.*
import com.neuroos.shared.resources.Res
import com.neuroos.shared.resources.neuro_logo_n_standalone
import org.jetbrains.compose.resources.painterResource

fun main() = application {
    val windowState = rememberWindowState(size = DpSize(1200.dp, 820.dp))
    var backHandler: (() -> Boolean)? = null

    Window(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "NeuroOS — Adaptive Focus OS (Offline Desktop)",
        icon = painterResource(Res.drawable.neuro_logo_n_standalone),
        onKeyEvent = { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                backHandler?.invoke() ?: false
            } else {
                false
            }
        }
    ) {
        window.minimumSize = java.awt.Dimension(780, 580)

        val storage = remember { DesktopStorage() }
        val sensoryController = remember { DesktopSensoryController(storage) }
        val speechManager = remember { DesktopSpeechManager() }

        val uiSlots = remember(storage) {
            NeuroPlatformUiSlots(
                appLauncherSlot = { session, profile, onLaunchTracked ->
                    FocusShortcutsLauncher(
                        session = session,
                        profile = profile,
                        storage = storage,
                        openExternalUrl = ::openDesktopExternalUrl,
                        onLaunchTracked = onLaunchTracked
                    )
                },
                guardianCallSlot = { onClose ->
                    OfflineGuardianSupportScreen(onClose = onClose)
                },
                missionBannerSlot = {
                    AnimatedNeuroBanner()
                },
                openExternalUrl = ::openDesktopExternalUrl,
                platformLabel = "NeuroOS Desktop"
            )
        }

        NeuroOsApp(
            storage = storage,
            sensoryController = sensoryController,
            speechManager = speechManager,
            billingManager = NoOpBillingPort,
            testerAccess = DesktopTesterAccess,
            uiSlots = uiSlots,
            onBackActionReady = { handler -> backHandler = handler }
        )
    }
}
