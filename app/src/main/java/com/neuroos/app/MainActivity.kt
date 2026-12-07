package com.neuroos.app

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.neuroos.app.planner.PickyAndroidUrlBridge
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    // Incremented whenever the device Home button is pressed while NeuroOS is the launcher.
    private val homePresses = mutableIntStateOf(0)
    // Tester code delivered by a tapped `neuroos://redeem?code=...` link.
    private val pendingTesterCode = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureTesterLink(intent)
        setContent {
            NeuroOsPrototypeApp(
                homeSignal = homePresses.intValue,
                incomingTesterCode = pendingTesterCode.value,
                onTesterCodeHandled = { pendingTesterCode.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            homePresses.intValue++
        }
        captureTesterLink(intent)
    }

    private fun captureTesterLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "neuroos" && data.host == "redeem") {
            pendingTesterCode.value = data.getQueryParameter("code")
        }
    }
}

private class AndroidBillingPort(
    private val billingManager: BillingManager,
    private val activityProvider: () -> Activity?
) : NeuroBillingPort {
    override val isPremium: StateFlow<Boolean?> = billingManager.isPremium
    override val pilotMode: Boolean = BuildConfig.PILOT_MODE

    override fun launchMonthlyPurchase() {
        activityProvider()?.let { billingManager.launchPurchaseFlow(it, isLifetime = false) }
    }

    override fun launchLifetimePurchase() {
        activityProvider()?.let { billingManager.launchPurchaseFlow(it, isLifetime = true) }
    }

    override fun restorePurchases() {
        billingManager.restorePurchases()
    }
}

private object AndroidTesterAccessPort : NeuroTesterAccessPort {
    override fun parse(input: String): TesterPassInfo? {
        val pass = TesterAccess.parse(input) ?: return null
        return TesterPassInfo(
            testerId = pass.testerId,
            expiresOnLabel = pass.expiresOn.toString(),
            code = pass.code,
            isActive = TesterAccess.isActive(pass)
        )
    }
}

@Composable
fun NeuroOsPrototypeApp(
    homeSignal: Int = 0,
    incomingTesterCode: String? = null,
    onTesterCodeHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val storage = remember { NeuroStorage(context) }
    val sensoryController = remember { SensoryController(context) }
    val speechManager = remember { SpeechManager(context) }
    val billingManager = remember { BillingManager(context) }
    val billingPort = remember(billingManager) {
        AndroidBillingPort(billingManager) { context as? Activity }
    }

    var sharedBackAction by remember { mutableStateOf<(() -> Boolean)?>(null) }

    // Back: close the paywall, or return to Home. On Home itself Back is consumed so the
    // launcher never exits or flickers when a child presses it repeatedly.
    BackHandler {
        sharedBackAction?.invoke()
    }

    val openUrl: (String) -> Boolean = remember(context) {
        { rawUrl ->
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) {
                false
            } else {
                val normalized = if (
                    trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("https://", ignoreCase = true) ||
                    trimmed.startsWith("mailto:", ignoreCase = true) ||
                    trimmed.startsWith("tel:", ignoreCase = true)
                ) trimmed else "https://$trimmed"
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
            }
        }
    }

    SideEffect {
        PickyAndroidUrlBridge.urlOpener = openUrl
    }

    val uiSlots = remember(context, openUrl) {
        NeuroPlatformUiSlots(
            appLauncherSlot = { session, profile, onLaunchTracked ->
                LauncherScreen(
                    session = session,
                    profile = profile,
                    onLaunchApp = onLaunchTracked
                )
            },
            guardianCallSlot = { onClose ->
                GuardianCallScreen(onClose = onClose)
            },
            missionBannerSlot = {
                RawVideoCard(rawResId = R.raw.neuro_bg_loop)
            },
            showMessage = { message ->
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            },
            openExternalUrl = openUrl,
            platformLabel = "NeuroOS Android"
        )
    }

    NeuroOsApp(
        storage = storage,
        sensoryController = sensoryController,
        speechManager = speechManager,
        billingManager = billingPort,
        testerAccess = AndroidTesterAccessPort,
        uiSlots = uiSlots,
        homeSignal = homeSignal,
        incomingTesterCode = incomingTesterCode,
        onTesterCodeHandled = onTesterCodeHandled,
        onBackActionReady = { sharedBackAction = it }
    )
}

@Composable
fun LauncherScreen(session: FocusSession, profile: NeuroProfile, onLaunchApp: (String) -> Unit) {
    val context = LocalContext.current
    val storage = remember { NeuroStorage(context) }

    // Refresh the app list whenever an app is installed, removed or updated.
    var packageChangeCount by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                packageChangeCount++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            context, receiver, filter, ContextCompat.RECEIVER_EXPORTED
        )
        onDispose { context.unregisterReceiver(receiver) }
    }

    // Load apps off the main thread so opening the Apps screen never freezes the UI.
    val allApps by produceState(initialValue = emptyList(), packageChangeCount) {
        value = withContext(Dispatchers.IO) {
            getInstalledApps(context).filter { it.packageName != context.packageName }
        }
    }
    var searchQuery by remember { mutableStateOf("") }
    var showManageDialog by remember { mutableStateOf(false) }
    var disabledPackages by remember { mutableStateOf(storage.loadHiddenApps()) }
    fun setHidden(packageName: String, hidden: Boolean) {
        disabledPackages = if (hidden) disabledPackages + packageName else disabledPackages - packageName
        storage.saveHiddenApps(disabledPackages)
    }

    val filteredApps = remember(allApps, searchQuery, session.status, profile.filterAppsInFocus, disabledPackages) {
        val baseList = if (profile.filterAppsInFocus && session.status == SessionStatus.Active) {
            allApps.filter { !isDistracting(it) }
        } else {
            allApps
        }.filter { !disabledPackages.contains(it.packageName) }

        if (searchQuery.isBlank()) {
            baseList
        } else {
            baseList.filter { it.label.toString().contains(searchQuery, ignoreCase = true) }
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                SectionTitle(if (session.status == SessionStatus.Active) "Focus Tools" else "Launcher Apps")
                Text("${filteredApps.size} apps available", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (session.status == SessionStatus.Active && profile.filterAppsInFocus) {
                    StatusPill("Filtering Active")
                }

                Button(
                    onClick = { showManageDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("⚙️ Add/Remove Apps", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search installed tools...", fontSize = 14.sp) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            singleLine = true
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 88.dp),
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(filteredApps, key = { it.packageName }) { app ->
                AppIconItem(app) {
                    onLaunchApp(app.packageName)
                    launchApp(context, app.packageName)
                }
            }
        }

        if (showManageDialog) {
            Dialog(onDismissRequest = { showManageDialog = false }) {
                Card(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp).padding(16.dp),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Manage Launcher Apps", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                            IconButton(onClick = { showManageDialog = false }) { Text("✕", fontWeight = FontWeight.Bold) }
                        }
                        Text("Toggle which installed apps appear on your NeuroOS launcher.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            allApps.forEach { app ->
                                val isHidden = disabledPackages.contains(app.packageName)
                                Row(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                        setHidden(app.packageName, !isHidden)
                                    }.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        val iconBitmap = remember(app.packageName) { app.icon.toBitmap().asImageBitmap() }
                                        Image(
                                            bitmap = iconBitmap,
                                            contentDescription = null,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Text(app.label.toString(), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                    Switch(
                                        checked = !isHidden,
                                        onCheckedChange = { allowed -> setHidden(app.packageName, !allowed) }
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { showManageDialog = false },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save & Apply", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppIconItem(app: AppInfo, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(80.dp)
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val iconBitmap = remember(app.packageName) { app.icon.toBitmap().asImageBitmap() }
        Image(
            bitmap = iconBitmap,
            contentDescription = app.label.toString(),
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
        )

        Text(
            text = app.label.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun GuardianCallScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraController = remember { LifecycleCameraController(context) }
    var isScreenSharing by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
    }

    val projectionManager = remember { context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager }
    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            isScreenSharing = true
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🏠", fontSize = 120.sp)
            Text("Guardian is here", color = Color.White, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            StatusPill("Standard Link")
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .size(120.dp, 180.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .border(2.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
        ) {
            if (isScreenSharing) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.AutoMirrored.Filled.ScreenShare, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                    Text("Sharing", color = Color.White, fontSize = 10.sp)
                }
            } else if (!hasCameraPermission) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA) }
                        .padding(8.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("📷", fontSize = 28.sp)
                    Text("Tap to turn on camera", color = Color.White, fontSize = 11.sp, textAlign = TextAlign.Center)
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            controller = cameraController
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    update = {
                        cameraController.bindToLifecycle(lifecycleOwner)
                    }
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 64.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(64.dp).background(MaterialTheme.colorScheme.error, CircleShape)
            ) {
                Text("📞", fontSize = 24.sp, color = MaterialTheme.colorScheme.onError)
            }

            IconButton(
                onClick = {
                    if (isScreenSharing) isScreenSharing = false
                    else screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
                },
                modifier = Modifier.size(64.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), CircleShape)
            ) {
                Icon(Icons.AutoMirrored.Filled.ScreenShare, contentDescription = "Share Screen", tint = MaterialTheme.colorScheme.onSurface)
            }

            IconButton(
                onClick = {
                    cameraController.cameraSelector =
                        if (cameraController.cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA)
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        else CameraSelector.DEFAULT_BACK_CAMERA
                },
                modifier = Modifier.size(64.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), CircleShape)
            ) {
                Icon(Icons.Default.FlipCameraAndroid, contentDescription = "Flip Camera", tint = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
fun RawVideoCard(
    rawResId: Int,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth().height(220.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        val uri = "android.resource://${ctx.packageName}/$rawResId".toUri()
                        setVideoURI(uri)
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            mp.setVolume(0f, 0f)
                            start()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp))
            )
        }
    }
}
