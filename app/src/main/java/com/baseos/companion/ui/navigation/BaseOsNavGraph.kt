package com.baseos.companion.ui.navigation

import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.baseos.companion.data.repository.BaseOsRepository
import com.baseos.companion.ui.components.ConnectionBottomSheet
import com.baseos.companion.ui.components.PinPromptDialog
import com.baseos.companion.ui.screens.alarms.AlarmsSosScreen
import com.baseos.companion.ui.screens.alerts.AlertsRepliesScreen
import com.baseos.companion.ui.screens.contacts.ContactsScreen
import com.baseos.companion.ui.screens.files.FilesScreen
import com.baseos.companion.ui.screens.find.FindHandsetScreen
import com.baseos.companion.ui.screens.home.HomeScreen
import com.baseos.companion.ui.screens.lora.LoRaMessengerScreen
import com.baseos.companion.ui.screens.maps.OfflineMapsScreen
import com.baseos.companion.ui.screens.memos.VoiceMemosScreen
import com.baseos.companion.ui.screens.mirror.RemoteControlScreen
import com.baseos.companion.ui.screens.settings.SettingsScreen
import com.baseos.companion.ui.screens.store.AppStoreScreen
import com.baseos.companion.ui.theme.BaseOsColors

sealed class Route(val path: String) {
    data object Home : Route("home")
    data object Mirror : Route("mirror")
    data object Contacts : Route("contacts")
    data object Files : Route("files?dir={dir}") {
        fun withDir(dir: String) = "files?dir=${Uri.encode(dir)}"
    }
    data object Find : Route("find")
    data object Alerts : Route("alerts")
    data object Alarms : Route("alarms")
    data object VoiceMemos : Route("memos")
    data object AppStore : Route("store")
    data object LoRa : Route("lora")
    data object OfflineMaps : Route("maps")
    data object Settings : Route("settings")
}

private data class BottomTab(val label: String, val baseRoute: String, val navTarget: String, val icon: ImageVector)

private val bottomTabs = listOf(
    BottomTab("Home", "home", Route.Home.path, Icons.Outlined.Home),
    BottomTab("Mirror", "mirror", Route.Mirror.path, Icons.Outlined.CenterFocusWeak),
    BottomTab("Contacts", "contacts", Route.Contacts.path, Icons.Outlined.PersonOutline),
    BottomTab("Files", "files", Route.Files.withDir("/"), Icons.Outlined.Folder)
)

@Composable
fun BaseOsNavHost(repository: BaseOsRepository) {
    val navController = rememberNavController()
    val uiState by repository.state.collectAsState()
    val mirrorBitmap by repository.mirrorBitmap.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showConnectionSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        repository.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route.orEmpty()
    val showBottomBar = currentRoute.startsWith("home") ||
        currentRoute.startsWith("contacts") ||
        currentRoute.startsWith("files")

    Scaffold(
        containerColor = BaseOsColors.BgWarm,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                Surface(color = BaseOsColors.SurfaceCard, border = BorderStroke(1.dp, BaseOsColors.BorderSubtle), modifier = Modifier.fillMaxWidth()) {
                    NavigationBar(containerColor = BaseOsColors.SurfaceCard, tonalElevation = 0.dp, modifier = Modifier.navigationBarsPadding()) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute.startsWith(tab.baseRoute)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.navTarget) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label, modifier = Modifier.size(22.dp)) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BaseOsColors.ForestGreen,
                                    selectedTextColor = BaseOsColors.ForestGreen,
                                    unselectedIconColor = BaseOsColors.InkSecondary,
                                    unselectedTextColor = BaseOsColors.InkSecondary,
                                    indicatorColor = Color.Transparent
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            NavHost(
                navController = navController,
                startDestination = Route.Home.path,
                enterTransition = { fadeIn() },
                exitTransition = { fadeOut() },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None }
            ) {
                composable(Route.Home.path) {
                    HomeScreen(
                        uiState = uiState,
                        mirrorBitmap = mirrorBitmap,
                        onOpenConnectionSheet = { showConnectionSheet = true },
                        onOpenSettings = { navController.navigate(Route.Settings.path) },
                        onSyncNow = { repository.syncNow() },
                        onOpenFind = { navController.navigate(Route.Find.path) },
                        onOpenRemote = { navController.navigate(Route.Mirror.path) },
                        onOpenContacts = {
                            navController.navigate(Route.Contacts.path) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenAlarms = { navController.navigate(Route.Alarms.path) },
                        onOpenAlerts = { navController.navigate(Route.Alerts.path) },
                        onToggleForwardAlerts = { repository.setForwardAlerts(it) },
                        onOpenVoiceMemos = { navController.navigate(Route.VoiceMemos.path) },
                        onOpenLoRa = { navController.navigate(Route.LoRa.path) },
                        onOpenAppStore = { navController.navigate(Route.AppStore.path) },
                        onOpenOfflineMaps = { navController.navigate(Route.OfflineMaps.path) }
                    )
                }

                composable(Route.Mirror.path) {
                    RemoteControlScreen(
                        uiState = uiState,
                        mirrorBitmap = mirrorBitmap,
                        onBack = { navController.popBackStack() },
                        onMirrorVisibilityChanged = { repository.setMirrorActive(it) },
                        onTogglePauseMirror = { repository.toggleMirrorPaused() },
                        onRunMacro = { repository.runMacro(it) },
                        onAddMacro = { label, steps -> repository.addMacro(label, steps) },
                        onSendKey = { bit, hold -> repository.sendKey(bit, hold) },
                        onInjectText = { text, submit -> repository.injectText(text, submit) },
                        onToggleTorch = { repository.toggleTorch() },
                        onTriggerSos = { repository.triggerSos(it) },
                        onMessage = { repository.emitMessage(it) }
                    )
                }

                composable(Route.Find.path) {
                    FindHandsetScreen(
                        uiState = uiState,
                        tileRepo = repository.tileRepo,
                        onBack = { navController.popBackStack() },
                        onRing = { repository.findAction("ring") },
                        onFlash = { repository.findAction("flash") },
                        onOpenOfflineMaps = { navController.navigate(Route.OfflineMaps.path) }
                    )
                }

                composable(Route.OfflineMaps.path) {
                    OfflineMapsScreen(
                        uiState = uiState,
                        tileRepo = repository.tileRepo,
                        onBack = { navController.popBackStack() },
                        onDownloadPack = { n, lat, lon, r, minZ, maxZ -> repository.downloadOfflineMapPack(n, lat, lon, r, minZ, maxZ) },
                        onPushPack = { repository.pushMapPackToHandset(it) },
                        onDeletePack = { repository.deleteMapPack(it) },
                        onSavePin = { repository.saveMapPin(it) },
                        onDeletePin = { repository.deleteMapPin(it) },
                        onExportPins = { repository.exportPinsToHandset() }
                    )
                }

                composable(Route.Alarms.path) {
                    AlarmsSosScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onSaveAlarm = { repository.saveAlarm(it) },
                        onDeleteAlarm = { repository.deleteAlarm(it) },
                        onUpdateSosConfig = { repository.updateSosConfig(it) },
                        onRunSilentSosCheck = { repository.runSilentSosCheck() }
                    )
                }

                composable(Route.VoiceMemos.path) {
                    VoiceMemosScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onRefresh = { repository.refreshVoiceMemos() },
                        onFetchBytes = { repository.fetchFileBytes(it) },
                        onSaveTranscript = { f, t -> repository.saveMemoTranscript(f, t) },
                        onRename = { old, newName -> repository.renameEntry(old, newName) },
                        onDelete = { repository.deleteEntry(it) },
                        onEnableDemoSd = { repository.setDemoSimulatedSd(true) },
                        onMessage = { repository.emitMessage(it) }
                    )
                }

                composable(Route.AppStore.path) {
                    AppStoreScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onRefresh = { repository.refreshStoreInstalledState() },
                        onInstall = { repository.installStoreApp(it) },
                        onUninstall = { repository.uninstallStoreApp(it) },
                        onEnableDemoSd = { repository.setDemoSimulatedSd(true) }
                    )
                }

                composable(Route.LoRa.path) {
                    LoRaMessengerScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onSend = { repository.sendLoRaMessage(it) }
                    )
                }

                composable(Route.Alerts.path) {
                    AlertsRepliesScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onToggleForward = { repository.setForwardAlerts(it) },
                        onToggleAutoPause = { repository.setAutoPauseOnCall(it) },
                        onToggleDedup = { repository.setDedupAlerts(it) },
                        onUpdateRule = { repository.updateRule(it) },
                        onAddKeywordRule = { repository.addKeywordRule(it) },
                        onUpdateKeywordRule = { repository.updateKeywordRule(it) },
                        onRemoveKeywordRule = { repository.removeKeywordRule(it) },
                        onAddQuickReply = { repository.addQuickReply(it) },
                        onRemoveQuickReply = { repository.removeQuickReply(it) },
                        onToggleCustomT9 = { repository.setAllowCustomT9Reply(it) },
                        onUpdateQuietHours = { repository.setQuietHours(it) },
                        onSendTestMessage = { repository.sendTestAlert() },
                        onQuickReplyToAlert = { id, text -> repository.sendDirectReplyToPhone(id, text) },
                        onResendAlert = { repository.resendAlert(it) }
                    )
                }

                composable(Route.Settings.path) {
                    SettingsScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onToggleDemoMode = { repository.setDemoMode(it) },
                        onToggleDemoCall = { repository.setDemoSimulatedCall(it) },
                        onToggleDemoSd = { repository.setDemoSimulatedSd(it) },
                        onSimulateDisconnectPin = { loc ->
                            repository.saveLastLocation(loc)
                            repository.emitMessage("Saved sample disconnect GPS pin")
                        },
                        onAutoDiscover = { repository.autoDiscoverHandset() },
                        onSaveConnection = { host, pin -> repository.updateHostAndPin(host, pin) },
                        onTestConnection = { repository.testConnection(autoDisableDemo = true) },
                        onUpdateHardware = { repository.updateHardwareControls(it) },
                        onSaveWifi = { repository.saveWifiProfile(it) },
                        onDeleteWifi = { repository.deleteWifiProfile(it) },
                        onPushWifi = { repository.pushWifiProfileToHandset(it) },
                        onUpdateAudio = { repository.updateAudioConfig(it) },
                        onRunLoopback = { repository.runAudioLoopbackTest() },
                        onStageOtaUri = { repository.inspectAndStageOta(it) },
                        onRefreshLogs = { repository.refreshSerialLogs() },
                        onSoftReboot = { repository.softReboot() },
                        onFactoryReset = { repository.factoryResetNvs() },
                        onExportBackupJson = { repository.exportConfigBackupJson() },
                        onImportBackupJson = { repository.importConfigBackupJson(it) },
                        onMessage = { repository.emitMessage(it) }
                    )
                }

                composable(Route.Contacts.path) {
                    ContactsScreen(
                        uiState = uiState,
                        onUpdateSlot = { repository.updateSpeedDialSlot(it) },
                        onRefreshCallLog = { repository.refreshCallLog() },
                        onSyncContactsVcf = { repository.syncContactsVcf(it) },
                        onOpenAlerts = { navController.navigate(Route.Alerts.path) },
                        onMessage = { repository.emitMessage(it) }
                    )
                }

                composable(
                    route = Route.Files.path,
                    arguments = listOf(navArgument("dir") {
                        type = NavType.StringType
                        defaultValue = "/"
                    })
                ) { entry ->
                    val dir = entry.arguments?.getString("dir") ?: "/"
                    FilesScreen(
                        uiState = uiState,
                        initialPath = dir,
                        onNavigatePath = { repository.refreshDirectory(it) },
                        onRefresh = { repository.refreshDirectory() },
                        onUploadUris = { uris -> repository.uploadUris(uris) },
                        onCreateFolder = { repository.createFolder(it) },
                        onRename = { old, newName -> repository.renameEntry(old, newName) },
                        onSetClipboard = { src, cut -> repository.setClipboard(src, cut) },
                        onPasteHere = { repository.pasteClipboardHere() },
                        onClearClipboard = { repository.clearClipboard() },
                        onDelete = { repository.deleteEntry(it) },
                        onFetchBytes = { repository.fetchFileBytes(it) },
                        onEnableDemoSd = { repository.setDemoSimulatedSd(true) },
                        onMessage = { repository.emitMessage(it) },
                        onOpenOfflineMaps = { navController.navigate(Route.OfflineMaps.path) }
                    )
                }
            }
        }
    }

    if (showConnectionSheet) {
        ConnectionBottomSheet(
            uiState = uiState,
            onDismiss = { showConnectionSheet = false },
            onAutoDiscover = { repository.autoDiscoverHandset() },
            onToggleDemoMode = { repository.setDemoMode(it) },
            onReconnect = { repository.testConnection(autoDisableDemo = false) },
            onPushWifiShortcut = { navController.navigate(Route.Settings.path) },
            onSaveAndConnectManual = { host, pin ->
                repository.updateHostAndPin(host, pin)
                repository.testConnection(autoDisableDemo = true)
            }
        )
    }

    if (uiState.pinPromptVisible && !uiState.settings.demoMode) {
        PinPromptDialog(
            errorMessage = uiState.pinErrorMessage,
            onDismiss = { repository.dismissPinPrompt() },
            onSubmit = { repository.submitPin(it) }
        )
    }
}
