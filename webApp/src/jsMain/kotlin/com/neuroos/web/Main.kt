package com.neuroos.web

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.neuroos.app.*
import kotlinx.browser.document
import kotlinx.browser.window
import org.jetbrains.skiko.wasm.onWasmReady

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    onWasmReady {
        val root = document.getElementById("neuroos-root") ?: document.body ?: return@onWasmReady
        document.getElementById("neuroos-loading")?.remove()

        ComposeViewport(root) {
            val storage = remember { WebStorage() }
            val sensoryController = remember { WebSensoryController(storage) }
            val speechManager = remember { WebSpeechManager() }

            // Support optional `?code=NEURO1...` URL query parameter for testers
            val incomingCode = remember {
                val search = window.location.search
                if (search.contains("code=")) {
                    search.substringAfter("code=").substringBefore("&")
                } else null
            }

            LaunchedEffect(Unit) {
                // Keep page title crisp inside itch.io / standalone browser tab
                document.title = "NeuroOS — Adaptive Focus OS"
            }

            val uiSlots = remember(storage) {
                NeuroPlatformUiSlots(
                    appLauncherSlot = { session, profile, onLaunchTracked ->
                        FocusShortcutsLauncher(
                            session = session,
                            profile = profile,
                            storage = storage,
                            openExternalUrl = ::openWebExternalUrl,
                            onLaunchTracked = onLaunchTracked
                        )
                    },
                    guardianCallSlot = { onClose ->
                        OfflineGuardianSupportScreen(onClose = onClose)
                    },
                    missionBannerSlot = {
                        AnimatedNeuroBanner()
                    },
                    showMessage = { message ->
                        runCatching { window.alert(message) }
                    },
                    openExternalUrl = ::openWebExternalUrl,
                    platformLabel = "NeuroOS Web"
                )
            }

            NeuroOsApp(
                storage = storage,
                sensoryController = sensoryController,
                speechManager = speechManager,
                billingManager = NoOpBillingPort,
                testerAccess = WebTesterAccess,
                uiSlots = uiSlots,
                incomingTesterCode = incomingCode
            )
        }
    }
}
