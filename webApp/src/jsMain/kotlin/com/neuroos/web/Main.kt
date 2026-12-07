package com.neuroos.web

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeViewport
import com.neuroos.app.*
import com.neuroos.app.planner.PickyPlannerHost
import kotlinx.browser.document
import kotlinx.browser.window
import org.jetbrains.skiko.wasm.onWasmReady

private fun queryParam(search: String, key: String): String? {
    val trimmed = search.removePrefix("?")
    if (trimmed.isBlank()) return null
    return trimmed.split("&")
        .mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq <= 0) null
            else part.substring(0, eq).lowercase() to part.substring(eq + 1)
        }
        .firstOrNull { it.first == key.lowercase() }
        ?.second
}

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    onWasmReady {
        val root = document.getElementById("neuroos-root") ?: document.body ?: return@onWasmReady
        document.getElementById("neuroos-loading")?.remove()

        ComposeViewport(root) {
            val storage = remember { WebStorage() }
            val sensoryController = remember { WebSensoryController(storage) }
            val speechManager = remember { WebSpeechManager() }

            // Support optional `?code=NEURO1...` and `?open=picky` / `?open=picky-only` query params
            val search = remember { window.location.search }
            val incomingCode = remember(search) { queryParam(search, "code") }
            val openTarget = remember(search) {
                (queryParam(search, "open") ?: queryParam(search, "view") ?: queryParam(search, "tab"))?.lowercase()
            }
            val openPickyOnly = openTarget == "picky-only" || openTarget == "picky-standalone"
            val openPickyTab = openTarget == "picky" || openTarget == "planner"

            LaunchedEffect(openTarget) {
                document.title = if (openPickyOnly || openPickyTab) {
                    "P.I.C.K.Y. Planner — NeuroOS"
                } else {
                    "NeuroOS — Adaptive Focus OS"
                }
            }

            if (openPickyOnly) {
                val profile = remember { storage.loadProfile() }
                MaterialTheme(colorScheme = colorSchemeFor(profile, isSystemInDarkTheme())) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        PickyPlannerHost(
                            storage = storage,
                            speak = { text -> speechManager.speak(text) },
                            standaloneMode = true,
                            onVoiceConfigChanged = speechManager::configureVoice
                        )
                    }
                }
            } else {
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
                    incomingTesterCode = incomingCode,
                    initialView = if (openPickyTab) AppView.Planner else AppView.Home,
                    initialPlannerTab = if (openPickyTab) 1 else 0
                )
            }
        }
    }
}
