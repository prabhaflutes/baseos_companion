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
import androidx.compose.runtime.remember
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
import com.baseos.companion.ui.components.PinPromptDialog
import com.baseos.companion.ui.screens.alerts.AlertsRepliesScreen
import com.baseos.companion.ui.screens.contacts.ContactsScreen
import com.baseos.companion.ui.screens.files.FilesScreen
import com.baseos.companion.ui.screens.find.FindHandsetScreen
import com.baseos.companion.ui.screens.home.HomeScreen
import com.baseos.companion.ui.screens.mirror.RemoteControlScreen
import com.baseos.companion.ui.screens.settings.SettingsScreen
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
    data object Settings : Route("settings")
}

private data class BottomTab(
    val label: String,
    val baseRoute: String,
    val navTarget: String,
    val icon: ImageVector
)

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

    LaunchedEffect(Unit) {
        repository.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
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
                Surface(
                    color = BaseOsColors.SurfaceCard,
                    border = BorderStroke(1.dp, BaseOsColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NavigationBar(
                        containerColor = BaseOsColors.SurfaceCard,
                        tonalElevation = 0.dp,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute.startsWith(tab.baseRoute)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.navTarget) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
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
                        onOpenAlerts = { navController.navigate(Route.Alerts.path) },
                        onToggleForwardAlerts = { repository.setForwardAlerts(it) },
                        onOpenFiles = { folder ->
                            navController.navigate(Route.Files.withDir(folder))
                        }
                    )
                }

                composable(Route.Mirror.path) {
                    RemoteControlScreen(
                        uiState = uiState,
                        mirrorBitmap = mirrorBitmap,
                        onBack = { navController.popBackStack() },
                        onMirrorVisibilityChanged = { repository.setMirrorActive(it) },
                        onSendKey = { bit, hold -> repository.sendKey(bit, hold) },
                        onInjectText = { text, submit -> repository.injectText(text, submit) },
                        onToggleTorch = { repository.toggleTorch() },
                        onTriggerSos = { active -> repository.triggerSos(active) },
                        onMessage = { repository.emitMessage(it) }
                    )
                }

                composable(Route.Find.path) {
                    FindHandsetScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onRing = { repository.findAction("ring") },
                        onFlash = { repository.findAction("flash") }
                    )
                }

                composable(Route.Alerts.path) {
                    AlertsRepliesScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onToggleForward = { repository.setForwardAlerts(it) },
                        onToggleAutoPause = { repository.setAutoPauseOnCall(it) },
                        onUpdateRule = { repository.updateRule(it) },
                        onAddQuickReply = { repository.addQuickReply(it) },
                        onRemoveQuickReply = { repository.removeQuickReply(it) },
                        onToggleCustomT9 = { repository.setAllowCustomT9Reply(it) },
                        onUpdateQuietHours = { repository.setQuietHours(it) },
                        onSendTestMessage = { repository.sendTestAlert() },
                        onQuickReplyToAlert = { id, text -> repository.sendDirectReplyToPhone(id, text) }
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
                        onSaveConnection = { host, pin -> repository.updateHostAndPin(host, pin) },
                        onAutoDiscover = { repository.autoDiscoverHandset() },
                        onTestConnection = { repository.testConnection(autoDisableDemo = true) },
                        onSoftReboot = { repository.softReboot() }
                    )
                }

                composable(Route.Contacts.path) {
                    ContactsScreen(
                        uiState = uiState,
                        onUpdateSlot = { repository.updateSpeedDialSlot(it) },
                        onOpenAlerts = { navController.navigate(Route.Alerts.path) }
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
                        onMessage = { repository.emitMessage(it) }
                    )
                }
            }
        }
    }

    if (uiState.pinPromptVisible && !uiState.settings.demoMode) {
        PinPromptDialog(
            errorMessage = uiState.pinErrorMessage,
            onDismiss = { repository.dismissPinPrompt() },
            onSubmit = { repository.submitPin(it) }
        )
    }
}
