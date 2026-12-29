package com.example.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.example.R
import com.example.ZorvexApplication
import com.example.auth.UserProfileRepository
import com.example.auth.authStateFlow
import com.example.auth.signOutWithCredentialManager
import com.example.core.NavRoute
import com.example.data.preferences.ZorvexSettingsState
import com.example.ui.CloudProfileUiState
import com.example.ui.IntegrationsSecurityViewModel
import com.example.ui.UserAccountViewModel
import com.example.ui.VisionDocumentsViewModel
import com.example.ui.ZorvexViewModel
import com.example.ui.components.ConfirmationActionDialog
import com.example.ui.components.FloatingAssistantSheet
import com.example.ui.components.RgbEdgeLightingOverlay
import com.example.ui.components.ZorvexTopBar
import com.example.ui.screens.AppPluginsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.CameraVisionScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CreativeStudioScreen
import com.example.ui.screens.DeviceControlScreen
import com.example.ui.screens.DocumentsScreen
import com.example.ui.screens.EditingStudioScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PcCompanionScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SecurityCenterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartHomeScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.ElectricCyan
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@Composable
fun ZorvexAppGate(
    widthSizeClass: WindowWidthSizeClass,
    auth: FirebaseAuth = Firebase.auth
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { })
    } else {
        val uid = user.uid
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val credentialManager = remember(context) { CredentialManager.create(context) }

        key(uid) {
            val mainViewModel: ZorvexViewModel = viewModel(key = "main_$uid")
            val visionDocsViewModel: VisionDocumentsViewModel = viewModel(key = "vision_$uid")
            val integrationsViewModel: IntegrationsSecurityViewModel = viewModel(key = "integrations_$uid")
            val userAccountViewModel: UserAccountViewModel = viewModel(
                key = "account_$uid",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) as ZorvexApplication
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        UserAccountViewModel(
                            repository = UserProfileRepository(db, auth),
                            preferences = app.container.preferences,
                            currentUserId = uid
                        )
                    }
                }
            )

            LaunchedEffect(uid) {
                userAccountViewModel.syncOnSignIn(user)
            }

            val cloudProfileState by userAccountViewModel.cloudProfileState.collectAsStateWithLifecycle()
            val syncMessage by userAccountViewModel.syncMessage.collectAsStateWithLifecycle()
            val gateSettings by mainViewModel.settings.collectAsStateWithLifecycle()
            val gatePerms by mainViewModel.permissions.collectAsStateWithLifecycle()
            var splashDone by rememberSaveable(uid) { mutableStateOf(false) }

            when {
                !splashDone -> SplashScreen(onSplashComplete = { splashDone = true })
                !gateSettings.onboardingCompleted -> OnboardingScreen(
                    permissions = gatePerms,
                    onRefreshPermissions = { mainViewModel.refreshTelemetry() },
                    onOpenOverlaySettings = { mainViewModel.container.permissionManager.openOverlaySettings() },
                    onComplete = { mainViewModel.setOnboardingCompleted(true) }
                )
                else -> ZorvexRootApp(
                    widthSizeClass = widthSizeClass,
                    mainViewModel = mainViewModel,
                    visionDocsViewModel = visionDocsViewModel,
                    integrationsViewModel = integrationsViewModel,
                    userEmail = user.email.orEmpty(),
                    userPhotoUrl = user.photoUrl?.toString(),
                    cloudProfileState = cloudProfileState,
                    syncMessage = syncMessage,
                    onSaveProfileCloud = { name, role, instructions, currentSettings ->
                        userAccountViewModel.pushProfileUpdate(
                            displayName = name,
                            userRole = role,
                            personality = currentSettings.personality,
                            language = currentSettings.language,
                            customInstructions = instructions
                        )
                    },
                    onSyncSettingsCloud = { updatedSettings ->
                        userAccountViewModel.syncSettingsSnapshot(updatedSettings)
                    },
                    onSignOut = {
                        signOutWithCredentialManager(
                            credentialManager = credentialManager,
                            scope = scope,
                            onBeforeSignOut = {
                                mainViewModel.setBackgroundMode(false)
                                mainViewModel.closeFloatingAssistant()
                            }
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun ZorvexRootApp(
    widthSizeClass: WindowWidthSizeClass,
    mainViewModel: ZorvexViewModel = viewModel(),
    visionDocsViewModel: VisionDocumentsViewModel = viewModel(),
    integrationsViewModel: IntegrationsSecurityViewModel = viewModel(),
    userEmail: String = "",
    userPhotoUrl: String? = null,
    cloudProfileState: CloudProfileUiState = CloudProfileUiState.Loading,
    syncMessage: String? = null,
    onSaveProfileCloud: (String, String, String, ZorvexSettingsState) -> Unit = { _, _, _, _ -> },
    onSyncSettingsCloud: (ZorvexSettingsState) -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRouteName = backStack?.destination?.route ?: NavRoute.HOME.route
    val currentNav = NavRoute.entries.find { it.route == currentRouteName } ?: NavRoute.HOME

    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val assistantState by mainViewModel.assistantState.collectAsStateWithLifecycle()
    val floatingVisible by mainViewModel.floatingVisible.collectAsStateWithLifecycle()
    val floatingTranscript by mainViewModel.floatingTranscript.collectAsStateWithLifecycle()
    val floatingResponse by mainViewModel.floatingResponse.collectAsStateWithLifecycle()
    val pendingConfirmation by mainViewModel.pendingConfirmation.collectAsStateWithLifecycle()

    val wakeStatus by mainViewModel.wakeWordStatus.collectAsStateWithLifecycle()
    val wakeLastHeard by mainViewModel.wakeLastHeard.collectAsStateWithLifecycle()
    val backgroundRunning by mainViewModel.backgroundServiceRunning.collectAsStateWithLifecycle()

    val isListening by mainViewModel.isVoiceListening.collectAsStateWithLifecycle()
    val isSpeaking by mainViewModel.isVoiceSpeaking.collectAsStateWithLifecycle()
    val voiceAmplitude by mainViewModel.voiceAmplitude.collectAsStateWithLifecycle()
    val voicePartial by mainViewModel.voicePartial.collectAsStateWithLifecycle()
    val liveState by mainViewModel.liveConnectionState.collectAsStateWithLifecycle()

    val sessions by mainViewModel.chatSessions.collectAsStateWithLifecycle()
    val activeSessionId by mainViewModel.activeSessionId.collectAsStateWithLifecycle()
    val messages by mainViewModel.activeMessages.collectAsStateWithLifecycle()
    val chatSendState by mainViewModel.chatSendState.collectAsStateWithLifecycle()

    val battery by mainViewModel.battery.collectAsStateWithLifecycle()
    val network by mainViewModel.network.collectAsStateWithLifecycle()
    val permissions by mainViewModel.permissions.collectAsStateWithLifecycle()
    val volumes by mainViewModel.volumes.collectAsStateWithLifecycle()
    val brightness by mainViewModel.brightnessPercent.collectAsStateWithLifecycle()
    val flashlightOn by mainViewModel.flashlightOn.collectAsStateWithLifecycle()
    val dndEnabled by mainViewModel.dndEnabled.collectAsStateWithLifecycle()
    val bluetoothStatus by mainViewModel.bluetoothStatus.collectAsStateWithLifecycle()
    val locationStatus by mainViewModel.locationStatus.collectAsStateWithLifecycle()
    val installedApps by mainViewModel.installedApps.collectAsStateWithLifecycle()
    val deviceStatusMessage by mainViewModel.deviceStatusMessage.collectAsStateWithLifecycle()
    val hardwareSummary by mainViewModel.hardwareSummary.collectAsStateWithLifecycle()
    var pendingEditorMediaUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val routines by mainViewModel.routines.collectAsStateWithLifecycle()
    val routineLogs by mainViewModel.routineLogs.collectAsStateWithLifecycle()

    val selectedBitmap by visionDocsViewModel.selectedBitmap.collectAsStateWithLifecycle()
    val capturedScreenshot by visionDocsViewModel.capturedScreenshot.collectAsStateWithLifecycle()
    val visionState by visionDocsViewModel.visionState.collectAsStateWithLifecycle()
    val documents by visionDocsViewModel.documents.collectAsStateWithLifecycle()
    val selectedDocument by visionDocsViewModel.selectedDocument.collectAsStateWithLifecycle()
    val docState by visionDocsViewModel.docState.collectAsStateWithLifecycle()

    val notifications by integrationsViewModel.notifications.collectAsStateWithLifecycle()
    val notifSummary by integrationsViewModel.notifSummary.collectAsStateWithLifecycle()
    val memories by integrationsViewModel.memories.collectAsStateWithLifecycle()
    val smartHomeIntegration by integrationsViewModel.smartHomeIntegration.collectAsStateWithLifecycle()
    val smartHomeDevices by integrationsViewModel.smartHomeDevices.collectAsStateWithLifecycle()
    val pcCompanions by integrationsViewModel.pcCompanions.collectAsStateWithLifecycle()
    val securityAudits by integrationsViewModel.securityAudits.collectAsStateWithLifecycle()
    val integrationTaskState by integrationsViewModel.taskState.collectAsStateWithLifecycle()

    fun navigateTo(route: NavRoute) {
        scope.launch { drawerState.close() }
        navController.navigate(route.route) {
            launchSingleTop = true
            restoreState = true
        }
    }

    val primaryRoutes = NavRoute.entries.filter { it.isPrimaryNav }
    val useRail = widthSizeClass != WindowWidthSizeClass.Compact

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.widthIn(max = 300.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_zorvex_avatar_1798455583548)
                    } else null
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(
                            model = userPhotoUrl ?: R.drawable.img_zorvex_avatar_1798455583548,
                            contentDescription = "ZORVEX emblem",
                            placeholder = previewPainter ?: painterResource(R.drawable.img_zorvex_avatar_1798455583548),
                            error = painterResource(R.drawable.img_zorvex_avatar_1798455583548),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("ZORVEX AI", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                            Text(
                                text = userEmail.ifBlank { "Beyond Intelligence." },
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))

                    NavRoute.entries.forEach { route ->
                        NavigationDrawerItem(
                            selected = currentNav == route,
                            onClick = { navigateTo(route) },
                            icon = { Icon(iconForRoute(route), contentDescription = null) },
                            label = { Text(route.title) },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = ElectricCyan.copy(alpha = 0.16f),
                                selectedIconColor = ElectricCyan,
                                selectedTextColor = ElectricCyan
                            ),
                            modifier = Modifier.testTag("drawer_nav_${route.route}")
                        )
                    }
                }
            }
        }
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                ZorvexTopBar(
                    title = currentNav.title,
                    subtitle = "${assistantState.label} • ${settings.language.code.uppercase()}",
                    micMuted = settings.micMuted,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onToggleMute = { mainViewModel.toggleMicMute() },
                    onOpenFloating = { mainViewModel.launchFloatingAssistant() }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        primaryRoutes.forEach { route ->
                            NavigationBarItem(
                                selected = currentNav == route,
                                onClick = { navigateTo(route) },
                                icon = { Icon(iconForRoute(route), contentDescription = route.title) },
                                label = { Text(route.title, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ElectricCyan.copy(alpha = 0.18f)
                                ),
                                modifier = Modifier.testTag("bottom_nav_${route.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            primaryRoutes.forEach { route ->
                                NavigationRailItem(
                                    selected = currentNav == route,
                                    onClick = { navigateTo(route) },
                                    icon = { Icon(iconForRoute(route), contentDescription = route.title) },
                                    label = { Text(route.title) }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = NavRoute.HOME.route,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(NavRoute.HOME.route) {
                                HomeDashboardScreen(
                                    settings = settings,
                                    assistantState = assistantState,
                                    amplitude = voiceAmplitude,
                                    battery = battery,
                                    network = network,
                                    permissions = permissions,
                                    flashlightOn = flashlightOn,
                                    dndEnabled = dndEnabled,
                                    wakeStatus = wakeStatus,
                                    backgroundRunning = backgroundRunning,
                                    sessions = sessions,
                                    routines = routines,
                                    smartHomeDevices = smartHomeDevices,
                                    pcCompanions = pcCompanions,
                                    onStartVoice = { mainViewModel.startStandardVoiceTurn() },
                                    onQuickCommand = { mainViewModel.sendChatMessage(it, speakReply = true) },
                                    onToggleMute = { mainViewModel.toggleMicMute() },
                                    onToggleFlashlight = { mainViewModel.toggleFlashlight() },
                                    onToggleDnd = { mainViewModel.toggleDnd(!dndEnabled) },
                                    onToggleBackgroundMode = { mainViewModel.setBackgroundMode(it) },
                                    onOpenFloating = { mainViewModel.launchFloatingAssistant() },
                                    onRunRoutine = { mainViewModel.runRoutine(it) },
                                    onOpenSession = { mainViewModel.selectSession(it) },
                                    onNavigate = { navigateTo(it) },
                                    onRefreshTelemetry = { mainViewModel.refreshTelemetry() }
                                )
                            }

                            composable(NavRoute.CHAT.route) {
                                ChatScreen(
                                    settings = settings,
                                    sessions = sessions,
                                    activeSessionId = activeSessionId,
                                    messages = messages,
                                    sendState = chatSendState,
                                    micGranted = permissions.microphoneGranted,
                                    onSelectSession = { mainViewModel.selectSession(it) },
                                    onNewSession = { mainViewModel.createNewSession() },
                                    onDeleteSession = { mainViewModel.deleteSession(it) },
                                    onSendMessage = { mainViewModel.sendChatMessage(it) },
                                    onVoiceInput = { mainViewModel.startStandardVoiceTurn() },
                                    onSelectLanguage = { mainViewModel.setLanguage(it) }
                                )
                            }

                            composable(NavRoute.VOICE.route) {
                                VoiceAssistantScreen(
                                    settings = settings,
                                    assistantState = assistantState,
                                    amplitude = voiceAmplitude,
                                    partialTranscript = voicePartial,
                                    floatingResponse = floatingResponse,
                                    isListening = isListening,
                                    isSpeaking = isSpeaking,
                                    liveState = liveState,
                                    wakeStatus = wakeStatus,
                                    wakeLastHeard = wakeLastHeard,
                                    backgroundRunning = backgroundRunning,
                                    permissions = permissions,
                                    onStartStandardVoice = { mainViewModel.startStandardVoiceTurn() },
                                    onStopVoice = { mainViewModel.stopVoiceTurn() },
                                    onToggleGeminiLive = { mainViewModel.toggleGeminiLive() },
                                    onToggleBackgroundMode = { mainViewModel.setBackgroundMode(it) },
                                    onToggleSilentBackground = { mainViewModel.setSilentBackground(it) },
                                    onToggleMute = { mainViewModel.toggleMicMute() },
                                    onOpenFloating = { mainViewModel.launchFloatingAssistant() },
                                    onOpenOverlaySettings = { mainViewModel.container.permissionManager.openOverlaySettings() },
                                    onRefreshPermissions = { mainViewModel.refreshTelemetry() }
                                )
                            }

                            composable(NavRoute.DEVICE_CONTROL.route) {
                                DeviceControlScreen(
                                    battery = battery,
                                    network = network,
                                    permissions = permissions,
                                    volumes = volumes,
                                    brightnessPercent = brightness,
                                    flashlightOn = flashlightOn,
                                    dndEnabled = dndEnabled,
                                    bluetoothStatus = bluetoothStatus,
                                    locationStatus = locationStatus,
                                    installedApps = installedApps,
                                    statusMessage = deviceStatusMessage,
                                    onLoadApps = { mainViewModel.loadInstalledApps() },
                                    onToggleFlashlight = { mainViewModel.toggleFlashlight() },
                                    onSetVolume = { s, p -> mainViewModel.setStreamVolume(s, p) },
                                    onSetBrightness = { mainViewModel.setBrightness(it) },
                                    onOpenWriteSettings = { mainViewModel.container.permissionManager.openWriteSettings() },
                                    onOpenWifiSettings = { mainViewModel.container.deviceControlEngine.openWifiSettings() },
                                    onOpenBluetoothSettings = { mainViewModel.container.deviceControlEngine.openBluetoothSettings() },
                                    onToggleDnd = { mainViewModel.toggleDnd(it) },
                                    onOpenDndSettings = { mainViewModel.container.permissionManager.openDndPolicySettings() },
                                    onFetchLocation = { mainViewModel.fetchCurrentLocation() },
                                    onLaunchApp = { mainViewModel.launchApp(it) },
                                    onCreateAlarm = { h, m, l -> mainViewModel.createAlarm(h, m, l) },
                                    onScheduleReminder = { t, mins -> mainViewModel.scheduleReminder(t, mins) },
                                    onRequestDialer = { mainViewModel.requestDialerWithConfirmation(it) },
                                    onRequestSms = { n, b -> mainViewModel.requestSmsWithConfirmation(n, b) },
                                    onRefresh = { mainViewModel.refreshTelemetry() },
                                    hardwareSummary = hardwareSummary,
                                    onOpenLocationSettings = { mainViewModel.openLocationSettings() },
                                    onLaunchCamera = { mainViewModel.launchSystemCamera() },
                                    onShareText = { mainViewModel.shareText(it) }
                                )
                            }

                            composable(NavRoute.AUTOMATION.route) {
                                AutomationScreen(
                                    routines = routines,
                                    logs = routineLogs,
                                    onSaveRoutine = { id, n, d, tt, tv, steps ->
                                        mainViewModel.saveRoutine(id, n, d, tt, tv, steps)
                                    },
                                    onToggleRoutine = { r, e -> mainViewModel.toggleRoutine(r, e) },
                                    onRunRoutine = { mainViewModel.runRoutine(it) },
                                    onDeleteRoutine = { mainViewModel.deleteRoutine(it) },
                                    onClearLogs = { mainViewModel.clearRoutineLogs() }
                                )
                            }

                            composable(NavRoute.CREATIVE_STUDIO.route) {
                                CreativeStudioScreen(
                                    settings = settings,
                                    onOpenInEditor = { uri ->
                                        pendingEditorMediaUri = uri
                                        navigateTo(NavRoute.EDITING_STUDIO)
                                    }
                                )
                            }

                            composable(NavRoute.EDITING_STUDIO.route) {
                                EditingStudioScreen(
                                    settings = settings,
                                    initialMediaUri = pendingEditorMediaUri,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(NavRoute.TOOLS_HUB.route) {
                                ToolsHubScreen(settings = settings)
                            }

                            composable(NavRoute.PLUGINS.route) {
                                AppPluginsScreen(
                                    settings = settings,
                                    onToggleYoutubePlugin = { mainViewModel.setYoutubePluginEnabled(it) },
                                    onToggleYoutubeConfirmLaunch = { mainViewModel.setYoutubeConfirmLaunch(it) }
                                )
                            }

                            composable(NavRoute.VISION.route) {
                                CameraVisionScreen(
                                    cameraPermissionGranted = permissions.cameraGranted,
                                    selectedBitmap = selectedBitmap,
                                    capturedScreenshot = capturedScreenshot,
                                    visionState = visionState,
                                    visionRepository = mainViewModel.container.visionRepository,
                                    onBitmapSelected = { visionDocsViewModel.setBitmap(it) },
                                    onUriSelected = { visionDocsViewModel.loadImageFromUri(it) },
                                    onAnalyze = { visionDocsViewModel.analyzeCurrentImage(it) },
                                    onRefreshPermissions = { mainViewModel.refreshTelemetry() }
                                )
                            }

                            composable(NavRoute.DOCUMENTS.route) {
                                DocumentsScreen(
                                    documents = documents,
                                    selectedDocument = selectedDocument,
                                    docState = docState,
                                    onImportUri = { visionDocsViewModel.importDocument(it) },
                                    onSelectDocument = { visionDocsViewModel.selectDocument(it) },
                                    onAskQuestion = { visionDocsViewModel.askDocumentQuestion(it) },
                                    onDeleteDocument = { visionDocsViewModel.deleteDocument(it) }
                                )
                            }

                            composable(NavRoute.NOTIFICATIONS.route) {
                                NotificationsScreen(
                                    listenerGranted = permissions.notificationListenerGranted,
                                    settings = settings,
                                    notifications = notifications,
                                    summaryText = notifSummary,
                                    taskState = integrationTaskState,
                                    onOpenListenerSettings = { mainViewModel.container.permissionManager.openNotificationListenerSettings() },
                                    onSummarize = { integrationsViewModel.summarizeNotifications() },
                                    onClearHistory = { integrationsViewModel.clearNotifications() },
                                    onToggleSpeakAloud = { mainViewModel.setSpeakNotifications(it) },
                                    onToggleAppFilter = { integrationsViewModel.togglePackageFilter(it) }
                                )
                            }

                            composable(NavRoute.MEMORY.route) {
                                MemoryScreen(
                                    settings = settings,
                                    memories = memories,
                                    onSaveMemory = { id, cat, t, c -> integrationsViewModel.saveMemory(id, cat, t, c) },
                                    onDeleteMemory = { integrationsViewModel.deleteMemory(it) },
                                    onClearAllMemories = { integrationsViewModel.clearAllMemories() },
                                    onClearConversations = { mainViewModel.clearAllConversations() },
                                    onToggleMemoryEnabled = { mainViewModel.setMemoryEnabled(it) },
                                    onToggleTempMode = { mainViewModel.setTemporaryChat(it) }
                                )
                            }

                            composable(NavRoute.SMART_HOME.route) {
                                SmartHomeScreen(
                                    integration = smartHomeIntegration,
                                    devices = smartHomeDevices,
                                    taskState = integrationTaskState,
                                    onConnect = { n, u, t -> integrationsViewModel.connectHomeAssistant(n, u, t) },
                                    onRefresh = { integrationsViewModel.refreshSmartHome() },
                                    onControlDevice = { d, on -> integrationsViewModel.controlSmartHomeDevice(d, on) },
                                    onDisconnect = { integrationsViewModel.disconnectSmartHome() }
                                )
                            }

                            composable(NavRoute.PC_COMPANION.route) {
                                PcCompanionScreen(
                                    companions = pcCompanions,
                                    taskState = integrationTaskState,
                                    onGeneratePairingCode = { integrationsViewModel.generatePairingCode() },
                                    onPairPc = { n, h, p, c -> integrationsViewModel.pairPc(n, h, p, c) },
                                    onPingPc = { integrationsViewModel.pingPc(it) },
                                    onSendText = { comp, txt -> integrationsViewModel.sendPcText(comp, txt) },
                                    onSendFile = { comp, uri, name -> integrationsViewModel.sendPcFile(comp, uri, name) },
                                    onSendCommand = { comp, cmd -> integrationsViewModel.sendPcCommand(comp, cmd) },
                                    onDisconnect = { integrationsViewModel.disconnectPc(it) }
                                )
                            }

                            composable(NavRoute.SECURITY.route) {
                                SecurityCenterScreen(
                                    settings = settings,
                                    permissions = permissions,
                                    keystoreActive = integrationsViewModel.isKeystoreActive(),
                                    backgroundRunning = backgroundRunning,
                                    audits = securityAudits,
                                    onOpenAppSettings = { mainViewModel.container.permissionManager.openAppDetailsSettings() },
                                    onOpenOverlaySettings = { mainViewModel.container.permissionManager.openOverlaySettings() },
                                    onOpenListenerSettings = { mainViewModel.container.permissionManager.openNotificationListenerSettings() },
                                    onOpenDndSettings = { mainViewModel.container.permissionManager.openDndPolicySettings() },
                                    onOpenWriteSettings = { mainViewModel.container.permissionManager.openWriteSettings() },
                                    onToggleConfirmSensitive = { mainViewModel.setConfirmSensitive(it) },
                                    onStopBackgroundMode = { mainViewModel.setBackgroundMode(false) },
                                    onDisconnectAllDevices = { integrationsViewModel.disconnectAllDevices() },
                                    onClearConversations = { mainViewModel.clearAllConversations() },
                                    onClearMemories = { integrationsViewModel.clearAllMemories() }
                                )
                            }

                            composable(NavRoute.SETTINGS.route) {
                                SettingsScreen(
                                    settings = settings,
                                    backgroundRunning = backgroundRunning,
                                    onSelectLanguage = {
                                        mainViewModel.setLanguage(it)
                                        onSyncSettingsCloud(settings.copy(language = it))
                                    },
                                    onSelectVoice = { mainViewModel.setVoiceName(it) },
                                    onSetVoiceSpeed = { mainViewModel.setVoiceSpeed(it) },
                                    onToggleBackground = { mainViewModel.setBackgroundMode(it) },
                                    onToggleSilentBackground = { mainViewModel.setSilentBackground(it) },
                                    onToggleFloating = { mainViewModel.setFloatingEnabled(it) },
                                    onToggleMicMute = { mainViewModel.toggleMicMute() },
                                    onToggleGeminiLive = { mainViewModel.setUseGeminiLive(it) },
                                    onToggleDarkTheme = { mainViewModel.setDarkTheme(it) },
                                    onToggleMemory = { mainViewModel.setMemoryEnabled(it) },
                                    onOpenBatteryOptSettings = { mainViewModel.container.permissionManager.openBatteryOptimizationSettings() },
                                    onNavigate = { navigateTo(it) },
                                    userEmail = userEmail,
                                    onSignOut = onSignOut,
                                    onToggleRgbEdgeLighting = { mainViewModel.setRgbEdgeLighting(it) },
                                    onToggleVoiceResponse = { mainViewModel.setVoiceResponseEnabled(it) },
                                    onToggleNotificationSound = { mainViewModel.setNotificationSoundEnabled(it) },
                                    onSetEditorDefaults = { r, f, fmt -> mainViewModel.setEditorExportDefaults(r, f, fmt) },
                                    onClearCache = { mainViewModel.clearAppCache() },
                                    onReplayOnboarding = { mainViewModel.setOnboardingCompleted(false) }
                                )
                            }

                            composable(NavRoute.PROFILE.route) {
                                ProfileScreen(
                                    settings = settings,
                                    userEmail = userEmail,
                                    userPhotoUrl = userPhotoUrl,
                                    cloudProfileState = cloudProfileState,
                                    syncMessage = syncMessage,
                                    memoryCount = memories.size,
                                    routineCount = routines.size,
                                    onSelectPersonality = {
                                        mainViewModel.setPersonality(it)
                                        onSyncSettingsCloud(settings.copy(personality = it))
                                    },
                                    onSaveProfile = { n, r, i ->
                                        mainViewModel.updateProfile(n, r, i)
                                        onSaveProfileCloud(n, r, i, settings)
                                    },
                                    onSignOut = onSignOut
                                )
                            }
                        }
                    }
                }

                // In-app Siri-like Floating AI Mode sheet (and fallback when SYSTEM_ALERT_WINDOW isn't granted)
                FloatingAssistantSheet(
                    visible = floatingVisible,
                    state = assistantState,
                    amplitude = voiceAmplitude,
                    transcript = floatingTranscript,
                    response = floatingResponse,
                    micMuted = settings.micMuted,
                    overlayPermissionGranted = permissions.overlayGranted,
                    onTalkClick = { mainViewModel.container.assistantCoordinator.startVoiceCommand(settings) },
                    onQuickSend = { cmd -> mainViewModel.container.assistantCoordinator.processCommand(cmd, settings) },
                    onToggleMute = { mainViewModel.toggleMicMute() },
                    onClose = { mainViewModel.closeFloatingAssistant() },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )

                // Optional on-screen visual RGB edge lighting overlay
                RgbEdgeLightingOverlay(
                    enabled = settings.rgbEdgeLightingEnabled,
                    assistantState = assistantState
                )
            }
        }
    }

    ConfirmationActionDialog(
        confirmation = pendingConfirmation,
        onConfirm = { mainViewModel.container.assistantCoordinator.confirmPendingAction() },
        onDismiss = { mainViewModel.container.assistantCoordinator.dismissPendingAction() }
    )
}

private fun iconForRoute(route: NavRoute): ImageVector = when (route) {
    NavRoute.HOME -> Icons.Default.Home
    NavRoute.CHAT -> Icons.Default.ChatBubble
    NavRoute.VOICE -> Icons.Default.Mic
    NavRoute.DEVICE_CONTROL -> Icons.Default.Tune
    NavRoute.AUTOMATION -> Icons.Default.Bolt
    NavRoute.CREATIVE_STUDIO -> Icons.Default.AutoAwesome
    NavRoute.EDITING_STUDIO -> Icons.Default.VideoLibrary
    NavRoute.TOOLS_HUB -> Icons.Default.Build
    NavRoute.PLUGINS -> Icons.Default.Extension
    NavRoute.VISION -> Icons.Default.CameraAlt
    NavRoute.DOCUMENTS -> Icons.Default.Description
    NavRoute.NOTIFICATIONS -> Icons.Default.Notifications
    NavRoute.MEMORY -> Icons.Default.Memory
    NavRoute.SMART_HOME -> Icons.Default.Hub
    NavRoute.PC_COMPANION -> Icons.Default.Computer
    NavRoute.SECURITY -> Icons.Default.Security
    NavRoute.SETTINGS -> Icons.Default.Settings
    NavRoute.PROFILE -> Icons.Default.Person
}
