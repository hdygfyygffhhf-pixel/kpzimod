package com.example.kpzi.ui

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.app.Activity
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.kpzi.KpziViewModel
import com.example.kpzi.engine.loader.GameLauncher.Mode
import com.example.kpzi.UiEvent
import com.example.kpzi.domain.model.BackupCategory
import com.example.kpzi.domain.model.SaveBackupInfo
import com.example.kpzi.coop.CoopScreen
import com.example.kpzi.ui.coop.CoopActions
import com.example.kpzi.ui.coop.CoopLaunchOverlay
import com.example.kpzi.ui.coop.PlayTogetherScreen
import com.example.kpzi.ui.components.KpziInstallSuccessDialog
import com.example.kpzi.ui.components.ZipBatchDialog
import com.example.kpzi.ui.components.KpziModInstallConfirmDialog
import com.example.kpzi.ui.components.KpziSplashOverlay
import com.example.kpzi.ui.i18n.AppLanguage
import com.example.kpzi.ui.auth.SocialViewModel
import com.example.kpzi.ui.auth.signOutFromGoogle
import com.example.kpzi.ui.screens.CatalogScreen
import com.example.kpzi.ui.screens.FriendActionsCallbacks
import com.example.kpzi.ui.screens.FriendsActivity
import com.example.kpzi.ui.screens.InviteFriendsPickerDialog
import com.example.kpzi.ui.screens.SourceFriendEntry
import com.example.kpzi.ui.screens.friendsPalette
import com.example.kpzi.ui.screens.toSourceStatus
import com.example.kpzi.data.remote.RoomActionKind
import com.example.kpzi.ui.screens.FriendsProfile
import com.example.kpzi.ui.screens.FriendsScreen
import com.example.kpzi.ui.screens.GoogleAuthScreen
import com.example.kpzi.ui.screens.ConflictDetectionScreen
import com.example.kpzi.ui.screens.DownloadsScreen
import com.example.kpzi.ui.screens.HomeScreen
import com.example.kpzi.ui.screens.LogsScreen
import com.example.kpzi.ui.screens.ModDetailScreen
import com.example.kpzi.ui.screens.MyModsScreen
import com.example.kpzi.ui.screens.NexusAccountScreen
import com.example.kpzi.ui.saves.SaveManagerScreen
import com.example.kpzi.ui.screens.SaveBackupScreen
import com.example.kpzi.ui.screens.SettingsScreen
import com.example.kpzi.ui.screens.SmapiManagerScreen
import com.example.kpzi.ui.i18n.LocalAppLanguage
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.KpziTheme
import com.example.ui.theme.LocalKpziColors

object KpziRoutes {
    const val HOME = "home"
    const val CATALOG = "catalog"
    const val MY_MODS = "my_mods"
    const val DOWNLOADS = "downloads"
    const val SETTINGS = "settings"
    const val FRIENDS = "friends"
    const val GOOGLE_ACCOUNT = "google_account"
    const val MOD_DETAIL = "mod_detail/{modId}?translate={translate}"
    const val NEXUS_ACCOUNT = "nexus_account"
    const val SMAPI_MANAGER = "smapi_manager"
    const val SAVE_BACKUP = "save_backup"
    const val LOG_VIEWER = "log_viewer"
    const val PLAY_TOGETHER = "play_together"
    const val SAVE_GAMES = "save_games"
    const val CONFLICT_DETECTION = "conflict_detection"

    fun modDetail(modId: Long) = "mod_detail/$modId"
}

internal data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val englishLabel: String = label,
    val lightAccent: Long = 0,
    val darkAccent: Long = 0,
)

internal val mainTabs = listOf(
    BottomTab(KpziRoutes.HOME, "หน้าหลัก", Icons.Outlined.Home, "Home", 0xFF059669, 0xFF34D399),
    BottomTab(KpziRoutes.FRIENDS, "เพื่อน", Icons.Outlined.Group, "Friends", 0xFF0284C7, 0xFF38BDF8),
    BottomTab(KpziRoutes.CATALOG, "ค้นพบ", Icons.Outlined.Explore, "Discover", 0xFF0284C7, 0xFF38BDF8),
    BottomTab(KpziRoutes.MY_MODS, "มอดของฉัน", Icons.Outlined.Inventory2, "My Mods", 0xFFD97706, 0xFFFBBF24),
    BottomTab(KpziRoutes.PLAY_TOGETHER, "เล่นด้วยกัน", Icons.Outlined.SportsEsports, "Co-op", 0xFFDB2777, 0xFFF472B6),
    BottomTab(KpziRoutes.SAVE_GAMES, "เซฟเกม", Icons.Outlined.Save, "Saves", 0xFF7C3AED, 0xFFA78BFA),
    BottomTab(KpziRoutes.SETTINGS, "ตั้งค่า", Icons.Outlined.Settings, "Settings", 0xFF0D9488, 0xFF2DD4BF),
)

@Composable
fun KpziApp(viewModel: KpziViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val splashStartup by viewModel.splashStartup.collectAsStateWithLifecycle()
    val isSplashVisible = splashStartup.visible
    val detection by viewModel.gameDetection.collectAsStateWithLifecycle()
    val smapiStatus by viewModel.smapiStatus.collectAsStateWithLifecycle()
    val preLaunchReport by viewModel.preLaunchReport.collectAsStateWithLifecycle()
    val installedMods by viewModel.installedMods.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val quotaState by viewModel.quotaState.collectAsStateWithLifecycle()
    val isValidatingAccount by viewModel.isValidatingAccount.collectAsStateWithLifecycle()
    val accountError by viewModel.accountError.collectAsStateWithLifecycle()
    val recentPlaySessions by viewModel.recentPlaySessions.collectAsStateWithLifecycle()
    val catalogState by viewModel.catalogState.collectAsStateWithLifecycle()
    val favoriteMods by viewModel.favoriteMods.collectAsStateWithLifecycle()
    val social: SocialViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val socialState by social.state.collectAsStateWithLifecycle()
    val modDetailState by viewModel.modDetailState.collectAsStateWithLifecycle()
    val pendingInstall by viewModel.pendingInstall.collectAsStateWithLifecycle()
    val zipBatch by viewModel.zipBatch.collectAsStateWithLifecycle()
    val installedSuccessMod by viewModel.installedSuccessMod.collectAsStateWithLifecycle()
    val saveBackups by viewModel.saveBackups.collectAsStateWithLifecycle()
    val isCreatingBackup by viewModel.isCreatingBackup.collectAsStateWithLifecycle()
    val isExportingSmapiMods by viewModel.isExportingSmapiMods.collectAsStateWithLifecycle()
    val isInstallingSmapi by viewModel.isInstallingSmapi.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val activeLogSource by viewModel.activeLogSource.collectAsStateWithLifecycle()
    val isReloadingLogs by viewModel.isReloadingLogs.collectAsStateWithLifecycle()
    val conflictReport by viewModel.conflictReport.collectAsStateWithLifecycle()
    val isScanningConflicts by viewModel.isScanningConflicts.collectAsStateWithLifecycle()
    val conflictCount = conflictReport?.issues?.size ?: 0
    val pendingNavigateTab by viewModel.pendingNavigateTab.collectAsStateWithLifecycle()
    val coopState by viewModel.coop.state.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val activity = context as? Activity
    val accountRoom = coopState.active?.takeIf { it.role == "host" }?.let { active ->
        coopState.lobby?.room?.takeIf { it.code == active.ticket.code } ?: active.ticket.room
    }
    val accountTicket = coopState.active?.takeIf { it.role == "host" }?.ticket
    LaunchedEffect(accountRoom, accountTicket) { social.updateHostRoom(accountRoom, accountTicket) }
    LaunchedEffect(coopState.active?.ticket?.code) { social.noteJoined(coopState.active?.ticket?.code) }
    LaunchedEffect(settings.activePlaytimeStartMs) { social.updatePlaying(settings.activePlaytimeStartMs) }
    LaunchedEffect(settings.appLanguage) {
        social.setLanguage(if (settings.appLanguage == AppLanguage.ENGLISH) "en" else "th")
    }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val rootScope = androidx.compose.runtime.rememberCoroutineScope()
    var pendingFriendInvite by rememberSaveable(socialState.user?.uid) { mutableStateOf<String?>(null) }
    var friendInboxSignal by rememberSaveable { mutableStateOf(0) }
    var lobbyInviteCode by rememberSaveable { mutableStateOf<String?>(null) }
    var lobbyInviteFeedback by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(accountRoom?.code) {
        if (accountRoom?.code != lobbyInviteCode) lobbyInviteCode = null
    }
    LaunchedEffect(accountTicket?.code, pendingFriendInvite, socialState.friends, socialState.busy) {
        val friend = socialState.friends.firstOrNull { it.friendUid == pendingFriendInvite } ?: return@LaunchedEffect
        if (accountTicket == null || socialState.busy) return@LaunchedEffect
        pendingFriendInvite = null
        social.invite(friend) { th, en ->
            rootScope.launch { snackbarHostState.showSnackbar(if (settings.appLanguage == AppLanguage.ENGLISH) en else th) }
        }
    }
    var launchBlockedReason by remember { mutableStateOf<String?>(null) }
    var pendingRestoreBackup by remember { mutableStateOf<SaveBackupInfo?>(null) }
    var pendingExportBackup by remember { mutableStateOf<SaveBackupInfo?>(null) }
    var imageTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var imageExportTargetId by rememberSaveable { mutableStateOf<String?>(null) }

    val modImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = imageTargetId
        imageTargetId = null
        if (uri != null && id != null) viewModel.setModImage(id, uri)
    }
    val modImageSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/*")) { uri ->
        val id = imageExportTargetId
        imageExportTargetId = null
        if (uri != null && id != null) viewModel.exportModImage(id, uri)
    }

    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importZipUris(uris)
    }

    val roomZipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.importRoomModZips(uris)
    }
    val coopActions = remember(viewModel) {
        val c = viewModel.coop
        CoopActions(
            back = c::back, go = c::go, openRecent = c::openRecent, forgetRecent = c::forgetRecent,
            setPlayerName = c::setPlayerName, selectFarm = c::selectFarm, setMaxPlayers = c::setMaxPlayers,
            createRoom = c::createRoom, setCode = c::setCodeInput, setReady = c::setReady, startGame = c::startGame,
            leave = c::leave, clearError = c::clearError, openGame = { viewModel.launchGame() },
            toggleSearch = c::toggleSearch, toggleFilter = c::toggleFilter, setQuery = c::setQuery,
            setTagFilter = c::setTagFilter, setSpaceOnly = c::setSpaceOnly, clearFilters = c::clearFilters,
            joinPublic = c::joinPublic, setRoomName = c::setRoomName, setTagInput = c::setTagInput, setPublic = c::setPublic,
            setPin = c::setPinInput, submitJoin = c::submitJoin, setCreatePin = c::setCreatePin, regeneratePin = c::regeneratePin,
            toggleDiagnostics = c::toggleDiagnostics, refreshDiagnostics = c::refreshDiagnostics, sendLog = c::sendLog,
            deleteFarm = c::deleteFarm, selectNewFarm = c::selectNewFarm,
            setRoomChat = c::setCreateChatEnabled, setRoomVoice = c::setCreateVoiceEnabled,
            refreshBrowser = c::refreshBrowser,
            openFriends = { navController.navigate(KpziRoutes.FRIENDS) { launchSingleTop = true } },
            modControls = com.example.kpzi.ui.coop.RoomModActions(
                c::setRequiredModsEnabled, c::setExactModVersions, c::setOnlyAllowedMods, c::toggleRequiredMod,
                c::selectAllRequiredMods, c::setRequiredModLink, c::refreshModReview, c::confirmReviewedJoin,
                { roomZipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
                {
                    navController.navigate(KpziRoutes.MY_MODS) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                viewModel.roomModSources::resolve,
            ),
        )
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        uri?.let { viewModel.importFolderUri(it) }
    }

    val safModsFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.saveSafModsFolder(it)
        }
    }

    val backupTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        uri?.let { viewModel.backupSavesFromUri(it) }
    }

    val restoreTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        val backup = pendingRestoreBackup
        pendingRestoreBackup = null
        if (uri != null && backup != null) {
            viewModel.restoreSaveBackup(backup, uri)
        }
    }

    val logImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.importSmapiLog(it)
        }
    }

    val exportBackupZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val backup = pendingExportBackup
        pendingExportBackup = null
        if (uri != null && backup != null) {
            viewModel.exportBackupZipToUri(backup, uri)
        }
    }

    val importBackupZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let { viewModel.importModsBackupZipUri(it) }
    }

    val exportSmapiModsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri -> uri?.let(viewModel::exportSmapiMods) }

    val smapiZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::installSmapiZip) }

    var notificationsAllowed by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                NotificationManagerCompat.from(context).areNotificationsEnabled()
            },
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsAllowed = granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!granted) {
            viewModel.showUiMessage("หากต้องการแถบแจ้งเตือนเวลาเล่นและแจ้งเตือนดาวน์โหลด กรุณาอนุญาตการแจ้งเตือนในตั้งค่า")
        }
    }

    LaunchedEffect(notificationsAllowed) { if (notificationsAllowed) social.registerNotifications() }

    LaunchedEffect(isSplashVisible) {
        if (!isSplashVisible && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsAllowed) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(pendingNavigateTab) {
        val target = pendingNavigateTab ?: return@LaunchedEffect
        val route = when (target) {
            "downloads" -> KpziRoutes.DOWNLOADS
            "home" -> KpziRoutes.HOME
            "friends_inbox" -> KpziRoutes.FRIENDS.also { friendInboxSignal++ }
            else -> target
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
        viewModel.consumeNavigateTab()
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text)
                is UiEvent.OpenExternalUrl -> {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(event.url)))
                    }.onFailure {
                        snackbarHostState.showSnackbar("ไม่พบเบราว์เซอร์สำหรับเปิดลิงก์: ${event.url}")
                    }
                }
                is UiEvent.LaunchBlocked -> launchBlockedReason = event.reason
                is UiEvent.PromptExportBackupZip -> {
                    pendingExportBackup = event.backup
                    exportBackupZipLauncher.launch(event.backup.fileName)
                }
            }
        }
    }

    // Android only lets a visible app open the game: tell the co-op controller when we are in the background
    val coopLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(coopLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> {
                    viewModel.coop.setForeground(true)
                    social.setForeground(true)
                }
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    viewModel.coop.setForeground(false)
                    social.setForeground(false)
                }
                else -> Unit
            }
        }
        coopLifecycleOwner.lifecycle.addObserver(observer)
        val managerActivity = activity as? com.example.MainActivity
        managerActivity?.onKpziInteraction = social::recordInteraction
        onDispose {
            managerActivity?.onKpziInteraction = null
            coopLifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    LaunchedEffect(currentRoute, coopState.screen, accountTicket?.code) {
        if (pendingFriendInvite != null && accountTicket == null &&
            (currentRoute != KpziRoutes.PLAY_TOGETHER || coopState.screen == com.example.kpzi.coop.CoopScreen.HOME)) {
            pendingFriendInvite = null
        }
    }
    val isModReview = currentRoute == KpziRoutes.PLAY_TOGETHER && coopState.screen == CoopScreen.CHECK_MODS
    val showMainNav = !isModReview && (mainTabs.any { it.route == currentRoute } || currentRoute == KpziRoutes.DOWNLOADS)

    KpziTheme(
        themeMode = settings.themeMode,
        onThemeModeChange = viewModel::setThemeMode,
    ) {
      CompositionLocalProvider(LocalAppLanguage provides settings.appLanguage) {
        val ext = LocalKpziColors.current

        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (showMainNav && !useNavigationRail) {
                            IosBottomTabBar(
                                tabs = mainTabs,
                                currentHierarchy = navBackStackEntry?.destination?.hierarchy,
                                coopInRoom = coopState.active != null,
                                borderColor = ext.border,
                                mutedColor = ext.mutedText,
                                onSelectTab = { route ->
                                    navController.navigate(route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                            )
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (showMainNav && useNavigationRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight(),
                            ) {
                                mainTabs.forEach { tab ->
                                    val selected = navBackStackEntry?.destination?.hierarchy?.any {
                                        it.route == tab.route
                                    } == true
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(tab.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(tab.icon, contentDescription = tr(tab.label, tab.englishLabel))
                                        },
                                        label = { Text(tr(tab.label, tab.englishLabel), style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = KpziRoutes.HOME,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 840.dp),
                            ) {
                                composable(KpziRoutes.HOME) {
                                    HomeScreen(
                                        installedMods = installedMods,
                                        onRefreshStats = viewModel::refreshSystemDiagnostics,
                                        onToggleLanguage = viewModel::toggleAppLanguage,
                                        detection = detection,
                                        smapiStatus = smapiStatus,
                                        userProfile = userProfile,
                                        totalPlaytimeSeconds = settings.totalPlaytimeSeconds,
                                        activePlaytimeStartMs = settings.activePlaytimeStartMs,
                                        totalLaunchCount = settings.totalLaunchCount,
                                        lastSessionSeconds = settings.lastSessionSeconds,
                                        longestSessionSeconds = settings.longestSessionSeconds,
                                        lastPlayedEpochMs = settings.lastPlayedEpochMs,
                                        recentSessions = recentPlaySessions,
                                        onLaunchGame = {
                                            viewModel.launchGame(activity = activity)
                                        },
                                        onOpenSmapiManager = { navController.navigate(KpziRoutes.SMAPI_MANAGER) },
                                        onOpenAccount = { navController.navigate(KpziRoutes.NEXUS_ACCOUNT) },
                                        onResetPlayStats = viewModel::resetPlayStatistics,
                                        onOpenMods = { navController.navigate(KpziRoutes.MY_MODS) { launchSingleTop = true; restoreState = true } },
                                        onOpenCoop = { navController.navigate(KpziRoutes.PLAY_TOGETHER) { launchSingleTop = true; restoreState = true } },
                                    )
                                }

                                composable(KpziRoutes.CATALOG) {
                                    CatalogScreen(
                                        state = catalogState,
                                        quotaState = quotaState,
                                        onQueryChange = viewModel::onSearchQueryChanged,
                                        onCategorySelect = viewModel::onCategorySelected,
                                        onLoadMore = { viewModel.refreshCatalog(reset = false) },
                                        onRefresh = { viewModel.refreshCatalog(reset = true) },
                                        onOpenAccount = { navController.navigate(KpziRoutes.NEXUS_ACCOUNT) },
                                        onModClick = { modId -> navController.navigate(KpziRoutes.modDetail(modId)) },
                                        onModDownloadClick = { mod -> navController.navigate(KpziRoutes.modDetail(mod.modId)) },
                                        favoriteModIds = remember(favoriteMods) { favoriteMods.mapTo(mutableSetOf()) { it.modId } },
                                        cachedMods = favoriteMods,
                                        onToggleFavoriteMod = viewModel::toggleFavoriteMod,
                                        initialTranslateAll = settings.autoTranslateDescriptions,
                                        onTranslateAllChanged = viewModel::setCatalogThaiTranslation,
                                        onModOpenWithTranslation = { id, translate ->
                                            navController.navigate(KpziRoutes.modDetail(id) + "?translate=$translate")
                                        },
                                    )
                                }

                                composable(KpziRoutes.MY_MODS) {
                                    val modImages by viewModel.modImages.collectAsStateWithLifecycle()
                                    val removingMods by viewModel.removingMods.collectAsStateWithLifecycle()
                                    val changingModStates by viewModel.changingModStates.collectAsStateWithLifecycle()
                                    val modCategories by viewModel.modCategories.collectAsStateWithLifecycle()
                                    MyModsScreen(
                                        totalDeviceStorageBytes = detection?.totalStorageBytes,
                                        modImages = modImages,
                                        onPickModImage = { id ->
                                            imageTargetId = id
                                            modImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        onResetModImage = viewModel::resetModImage,
                                        onSaveModImage = { id, fileName ->
                                            imageExportTargetId = id
                                            modImageSaver.launch(fileName)
                                        },
                                        mods = installedMods,
                                        onToggleMod = viewModel::toggleModEnabled,
                                        onUninstallMod = viewModel::uninstallMod,
                                        onUninstallMods = viewModel::uninstallMods,
                                        onSetModsEnabled = viewModel::setModsEnabled,
                                        removingMods = removingMods,
                                        changingModStates = changingModStates,
                                        categorySettings = modCategories,
                                        onSetModCategory = viewModel::setModCategory,
                                        onCreateModCategory = viewModel::createModCategory,
                                        onImportZip = {
                                            zipPickerLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                                        },
                                        onImportFolder = { folderPickerLauncher.launch(null) },
                                    )
                                }

                                composable(KpziRoutes.DOWNLOADS) {
                                    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
                                    DownloadsScreen(
                                        downloads = downloads,
                                        onPause = viewModel::pauseDownload,
                                        onResumeOrRetry = viewModel::resumeDownload,
                                        onCancel = viewModel::cancelDownload,
                                        onInstallCompleted = viewModel::installFromCompletedDownload,
                                        onRemoveHistory = viewModel::removeDownloadRecord,
                                    )
                                }

                                composable(KpziRoutes.PLAY_TOGETHER) {
                                    DisposableEffect(Unit) {
                                        viewModel.coop.open()
                                        onDispose { viewModel.coop.close() }
                                    }
                                    BackHandler(enabled = coopState.screen != CoopScreen.HOME || coopState.diagOpen) { viewModel.coop.back() }
                                    PlayTogetherScreen(
                                        state = coopState,
                                        gameLine = buildString {
                                            append(detection?.takeIf { it.isGameInstalled }?.versionName?.let { "Stardew Valley $it" } ?: "ไม่พบเกม Stardew Valley")
                                            append(" · ")
                                            append(if (smapiStatus.isReadyToLaunch) "SMAPI พร้อม" else smapiStatus.gameLoaderStateLabel)
                                        },
                                        actions = coopActions,
                                        installedGameVersion = detection?.takeIf { it.isGameInstalled }?.versionName,
                                        onInviteFriends = { lobbyInviteFeedback = null; lobbyInviteCode = accountRoom?.code },
                                    )
                                    val hostingRoom = accountRoom
                                    if (hostingRoom != null && hostingRoom.code == lobbyInviteCode &&
                                        coopState.screen == CoopScreen.LOBBY && !hostingRoom.isClosed) {
                                        val user = socialState.user
                                        if (user == null) {
                                            AlertDialog(
                                                onDismissRequest = { lobbyInviteCode = null },
                                                title = { Text(tr("เชิญเพื่อน", "Invite friends")) },
                                                text = { Text(tr("เข้าสู่ระบบ Google เพื่อส่งคำเชิญจากห้องนี้",
                                                    "Sign in with Google to send invites from this room.")) },
                                                confirmButton = {
                                                    TextButton(onClick = { navController.navigate(KpziRoutes.GOOGLE_ACCOUNT) }) {
                                                        Text(tr("เข้าสู่ระบบ", "Sign in"))
                                                    }
                                                },
                                                dismissButton = {
                                                    TextButton(onClick = { lobbyInviteCode = null }) { Text(tr("ปิด", "Close")) }
                                                },
                                            )
                                        } else {
                                            DisposableEffect(social) {
                                                social.setLobbyInviteVisible(true)
                                                onDispose { social.setLobbyInviteVisible(false) }
                                            }
                                            val now by produceState(System.currentTimeMillis()) {
                                                while (true) {
                                                    delay(10_000)
                                                    value = System.currentTimeMillis()
                                                }
                                            }
                                            val sentUids = socialState.roomActions.filter {
                                                it.kind == RoomActionKind.INVITE && it.from == user.uid &&
                                                    it.code == hostingRoom.code && it.roomCreatedAtMs == hostingRoom.createdAtMs &&
                                                    it.status == "PENDING" && it.expiresAtMs > now
                                            }.mapTo(hashSetOf()) { it.to }
                                            val friends = socialState.friends.map {
                                                val presence = socialState.presences[it.friendUid]
                                                SourceFriendEntry(
                                                    friend = it, room = null,
                                                    presenceStatus = presence?.status(now).toSourceStatus(),
                                                    gameSessionStartedAtMs = presence?.playingSinceMs,
                                                    lastSeenAtMs = presence?.lastSeenMs,
                                                    notifyWhenOnline = it.friendUid in socialState.notifyOnline,
                                                    muted = it.friendUid in socialState.muted,
                                                    roomUnavailable = false,
                                                )
                                            }.sortedBy { it.presenceStatus.ordinal }
                                            val error = when {
                                                socialState.cloudError -> tr("โหลดรายชื่อเพื่อนไม่สำเร็จ", "Could not load your friends")
                                                hostingRoom.hasPin && !socialState.privateAccessSupported ->
                                                    tr("เซิร์ฟเวอร์ยังไม่รองรับการเชิญเข้าห้องส่วนตัว", "The server does not support private-room invites yet")
                                                else -> null
                                            }
                                            val isEnglish = settings.appLanguage == AppLanguage.ENGLISH
                                            InviteFriendsPickerDialog(
                                                friends = friends,
                                                activeHostRoom = hostingRoom,
                                                allowOfflineInvites = settings.allowOfflineInvites,
                                                palette = friendsPalette(LocalKpziColors.current.isDark),
                                                isBusy = socialState.busy,
                                                onInviteFriend = { selected ->
                                                    social.invite(selected.friend) { th, en ->
                                                        lobbyInviteFeedback = if (isEnglish) en else th
                                                    }
                                                },
                                                onOpenMultiplayerToHost = {},
                                                onDismiss = { lobbyInviteCode = null },
                                                isLoading = socialState.loading,
                                                errorMessage = error,
                                                sentUids = sentUids,
                                                feedback = lobbyInviteFeedback,
                                                onRetry = if (socialState.cloudError) social::retrySync else null,
                                                onAddFriends = {
                                                    lobbyInviteCode = null
                                                    navController.navigate(KpziRoutes.FRIENDS) { launchSingleTop = true }
                                                },
                                            )
                                        }
                                    }
                                }

                                composable(KpziRoutes.FRIENDS) {
                                    DisposableEffect(social) {
                                        social.setFriendsVisible(true)
                                        onDispose { social.setFriendsVisible(false) }
                                    }
                                    val isEnglish = settings.appLanguage == AppLanguage.ENGLISH
                                    val scope = androidx.compose.runtime.rememberCoroutineScope()
                                    val showMessage: (String) -> Unit = { message ->
                                        scope.launch { snackbarHostState.showSnackbar(message) }
                                    }
                                    val showLocalizedMessage: (String, String) -> Unit = { th, en ->
                                        showMessage(if (isEnglish) en else th)
                                    }
                                    val openCoop = {
                                        if (!navController.popBackStack(KpziRoutes.PLAY_TOGETHER, inclusive = false)) {
                                            navController.navigate(KpziRoutes.PLAY_TOGETHER) { launchSingleTop = true }
                                        }
                                    }
                                    FriendsScreen(
                                        profile = socialState.user?.let { FriendsProfile(it.uid, it.displayName, it.email, it.photoUrl?.toString()) },
                                        myPlayerCard = socialState.playerCard,
                                        friends = socialState.friends,
                                        incomingRequests = socialState.incoming,
                                        outgoingRequests = socialState.outgoing,
                                        openRooms = socialState.friendRooms,
                                        isBusy = socialState.busy,
                                        cloudError = socialState.cloudError,
                                        onSendFriendRequest = { social.sendFriendRequest(it, showLocalizedMessage) },
                                        onAcceptRequest = { social.acceptRequest(it, showLocalizedMessage) },
                                        onDeclineOrCancelRequest = { social.removeFriendOrRequest(it, showLocalizedMessage) },
                                        onRemoveFriend = { social.removeFriendOrRequest(it, showLocalizedMessage) },
                                        onJoinFriendRoom = { room -> openCoop(); viewModel.coop.joinPublic(room) },
                                        onOpenGoogleAuth = { navController.navigate(KpziRoutes.GOOGLE_ACCOUNT) },
                                        onShowMessage = showMessage,
                                        activity = FriendsActivity(
                                            presences = socialState.presences, invitations = socialState.roomActions,
                                            invitationRooms = socialState.actionRooms, muted = socialState.muted,
                                            notifyOnline = socialState.notifyOnline, blocked = socialState.blocked,
                                            allowOfflineInvites = settings.allowOfflineInvites,
                                            playingSince = socialState.myPlayingSince,
                                            installedVersion = detection?.takeIf { it.isGameInstalled }?.versionName,
                                            supportsPrivate = socialState.privateAccessSupported, loading = socialState.loading,
                                            hostRoom = accountRoom,
                                        ),
                                        inboxSignal = friendInboxSignal,
                                        onInboxOpened = { friendInboxSignal = 0 },
                                        actions = FriendActionsCallbacks(
                                            lookup = { code, codeOnly, result -> social.lookup(code, codeOnly, result) },
                                            invite = { friend ->
                                                if (accountTicket != null) social.invite(friend, showLocalizedMessage)
                                                else {
                                                    pendingFriendInvite = friend.friendUid
                                                    openCoop()
                                                    viewModel.coop.go(com.example.kpzi.coop.CoopScreen.PICK_FARM)
                                                }
                                            },
                                            requestEntry = { friend, room -> social.requestEntry(friend, room, showLocalizedMessage) },
                                            respond = { action, accept ->
                                                social.respondToRoom(action, accept, { room, grant ->
                                                    openCoop()
                                                    if (grant == null) viewModel.coop.joinPublic(room)
                                                    else viewModel.coop.join(room.code, friendGrant = grant)
                                                }, showLocalizedMessage)
                                            },
                                            block = { social.block(it, showLocalizedMessage) },
                                            mute = { friend, value -> social.mute(friend, value, showLocalizedMessage) },
                                            unblock = { social.unblock(it, showLocalizedMessage) },
                                            notifyOnline = { friend, value -> social.notifyWhenOnline(friend, value, showLocalizedMessage) },
                                            allowOfflineInvites = viewModel::setAllowOfflineInvites,
                                            retry = social::retrySync,
                                            host = { openCoop(); viewModel.coop.go(com.example.kpzi.coop.CoopScreen.PICK_FARM) },
                                        ),
                                    )
                                }

                                composable(KpziRoutes.GOOGLE_ACCOUNT) {
                                    val scope = androidx.compose.runtime.rememberCoroutineScope()
                                    val credentialManager = remember(context) {
                                        androidx.credentials.CredentialManager.create(context)
                                    }
                                    GoogleAuthScreen(
                                        googleUser = socialState.user,
                                        cloudProfileState = socialState.profile,
                                        isAutoSigningIn = false,
                                        appLanguage = settings.appLanguage,
                                        onBack = { navController.popBackStack() },
                                        onToggleLanguage = viewModel::toggleAppLanguage,
                                        onAuthSuccess = {
                                            if (navController.previousBackStackEntry?.destination?.route in listOf(KpziRoutes.FRIENDS, KpziRoutes.PLAY_TOGETHER)) {
                                                navController.popBackStack()
                                            }
                                        },
                                        onSignOutGoogle = { signOutFromGoogle(context, credentialManager, scope) },
                                        onOpenNexusAccount = { navController.navigate(KpziRoutes.NEXUS_ACCOUNT) },
                                    )
                                }

                                composable(KpziRoutes.SAVE_GAMES) {
                                    SaveManagerScreen(
                                        controller = viewModel.saveManager,
                                        installedVersion = detection?.takeIf { it.isGameInstalled }?.versionName,
                                        inCoop = coopState.active != null || coopState.busy,
                                        onNewFarm = { viewModel.launchGame(Mode.NEW_FARM, activity) },
                                    )
                                }

                                composable(KpziRoutes.SETTINGS) {
                                    SettingsScreen(
                                        onLanguageChange = viewModel::setAppLanguage,
                                        onShowPlayerNameTagsChange = viewModel::setShowPlayerNameTags,
                                        settings = settings,
                                        smapiStatus = smapiStatus,
                                        userProfile = userProfile,
                                        conflictCount = conflictCount,
                                        notificationsEnabled = notificationsAllowed,
                                        onConfigureNotifications = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsAllowed) {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                runCatching {
                                                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                    }
                                                    context.startActivity(intent)
                                                }
                                            }
                                        },
                                        onPickGameModsFolder = { safModsFolderLauncher.launch(null) },
                                        onOpenSmapiManager = { navController.navigate(KpziRoutes.SMAPI_MANAGER) },
                                        onOpenConflictDetection = {
                                            viewModel.runConflictDetection()
                                            navController.navigate(KpziRoutes.CONFLICT_DETECTION)
                                        },
                                        onOpenNexusAccount = { navController.navigate(KpziRoutes.NEXUS_ACCOUNT) },
                                        googleDisplayName = socialState.user?.displayName,
                                        onOpenGoogleAccount = { navController.navigate(KpziRoutes.GOOGLE_ACCOUNT) },
                                        onOpenFriends = { navController.navigate(KpziRoutes.FRIENDS) },
                                        onOpenSaveBackup = { navController.navigate(KpziRoutes.SAVE_BACKUP) },
                                        onOpenLogs = {
                                            navController.navigate(KpziRoutes.LOG_VIEWER) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        onThemeModeChange = viewModel::setThemeMode,
                                    )
                                }

                                composable(
                                    route = KpziRoutes.MOD_DETAIL,
                                    arguments = listOf(
                                        navArgument("modId") { type = NavType.LongType },
                                        navArgument("translate") { type = NavType.StringType; nullable = true; defaultValue = null },
                                    ),
                                ) { backStackEntry ->
                                    val modId = backStackEntry.arguments?.getLong("modId") ?: 0L
                                    LaunchedEffect(modId) {
                                        viewModel.loadModDetail(modId, backStackEntry.arguments?.getString("translate")?.toBooleanStrictOrNull())
                                    }
                                    ModDetailScreen(
                                        state = modDetailState,
                                        userProfile = userProfile,
                                        onBack = { navController.popBackStack() },
                                        onToggleTranslate = viewModel::toggleDetailThaiTranslation,
                                        isFavorite = favoriteMods.any { it.modId == modId },
                                        onToggleFavorite = { modDetailState.detail?.summary?.let(viewModel::toggleFavoriteMod) },
                                        onDownloadFile = viewModel::startModFileDownload,
                                        onOpenOriginalUrl = { url ->
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }
                                        },
                                    )
                                }

                                composable(KpziRoutes.NEXUS_ACCOUNT) {
                                    NexusAccountScreen(
                                        userProfile = userProfile,
                                        quotaState = quotaState,
                                        isValidating = isValidatingAccount,
                                        errorMessage = accountError,
                                        onBack = { navController.popBackStack() },
                                        onConnectApiKey = viewModel::connectNexusApiKey,
                                        onDisconnect = viewModel::disconnectNexusAccount,
                                        onOpenNexusKeyPage = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(
                                                        Intent.ACTION_VIEW,
                                                        Uri.parse("https://www.nexusmods.com/users/myaccount?tab=api"),
                                                    ),
                                                )
                                            }
                                        },
                                    )
                                }

                                composable(KpziRoutes.SMAPI_MANAGER) {
                                    SmapiManagerScreen(
                                        detection = detection,
                                        smapiStatus = smapiStatus,
                                        report = preLaunchReport,
                                        preferredSmapiVersion = settings.preferredSmapiVersion,
                                        enabledModCount = installedMods.count { it.isEnabled },
                                        isExportingMods = isExportingSmapiMods,
                                        isInstallingSmapi = isInstallingSmapi,
                                        onRefresh = viewModel::refreshSystemDiagnostics,
                                        onSelectSmapiVersion = viewModel::setPreferredSmapiVersion,
                                        onExportMods = { exportSmapiModsLauncher.launch("Kpzi-Smapi-Mods.zip") },
                                        onOpenLauncher = { viewModel.launchGame(Mode.OPEN_SMAPI, activity) },
                                        onInstallSmapi = { smapiZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
                                        onPlaySmapi = { viewModel.launchGame(activity = activity) },
                                        onPlayVanilla = { viewModel.launchGame(Mode.PLAY_VANILLA, activity) },
                                        onBack = { navController.popBackStack() },
                                    )
                                }

                                composable(KpziRoutes.SAVE_BACKUP) {
                                    SaveBackupScreen(
                                        backups = saveBackups,
                                        installedModCount = installedMods.size,
                                        isCreatingBackup = isCreatingBackup,
                                        onCreateModsBackupZip = { viewModel.createModsBackupZip(downloadImmediately = true) },
                                        onImportModsBackupZip = {
                                            importBackupZipLauncher.launch(
                                                arrayOf("application/zip", "application/x-zip-compressed", "*/*"),
                                            )
                                        },
                                        onCreateSaveBackup = { backupTreeLauncher.launch(null) },
                                        onDownloadBackupZip = { backup ->
                                            pendingExportBackup = backup
                                            exportBackupZipLauncher.launch(backup.fileName)
                                        },
                                        onShareBackupZip = { backup ->
                                            runCatching {
                                                val shareUri = viewModel.getBackupShareUri(backup)
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/zip"
                                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                                    putExtra(Intent.EXTRA_SUBJECT, backup.fileName)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "แชร์ไฟล์สำรอง ZIP"))
                                            }.onFailure {
                                                pendingExportBackup = backup
                                                exportBackupZipLauncher.launch(backup.fileName)
                                            }
                                        },
                                        onRestoreBackup = { backup ->
                                            if (backup.category == BackupCategory.MODS_AND_CONFIG) {
                                                viewModel.restoreModsBackup(backup)
                                            } else {
                                                pendingRestoreBackup = backup
                                                restoreTreeLauncher.launch(null)
                                            }
                                        },
                                        onDeleteBackup = viewModel::deleteSaveBackup,
                                        onBack = { navController.popBackStack() },
                                    )
                                }

                                composable(KpziRoutes.LOG_VIEWER) {
                                    LogsScreen(
                                        logs = logs,
                                        activeLogSource = activeLogSource,
                                        isReloading = isReloadingLogs,
                                        onReloadLogs = viewModel::reloadLocalLogs,
                                        onImportLog = { logImportLauncher.launch(arrayOf("text/plain", "*/*")) },
                                        onShareLogs = {
                                            val text = viewModel.exportLogsText()
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "Kpzi Mod Manager Logs")
                                                putExtra(Intent.EXTRA_TEXT, text)
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, "แชร์บันทึก Log"))
                                        },
                                        onClearLogs = viewModel::clearLogs,
                                        onCopyMessage = viewModel::showUiMessage,
                                        onBack = { navController.popBackStack() },
                                    )
                                }

                                composable(KpziRoutes.CONFLICT_DETECTION) {
                                    ConflictDetectionScreen(
                                        report = conflictReport,
                                        isScanning = isScanningConflicts,
                                        onRunScan = viewModel::runConflictDetection,
                                        onEnableDisabledMod = viewModel::toggleModEnabled,
                                        onOpenMyMods = {
                                            navController.navigate(KpziRoutes.MY_MODS) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        onBack = { navController.popBackStack() },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            zipBatch?.let { batch ->
                ZipBatchDialog(
                    state = batch,
                    onClose = viewModel::dismissZipBatch,
                    onSubmitPassword = viewModel::submitZipPassword,
                    onSkipPassword = viewModel::skipZipPassword,
                )
            }

            pendingInstall?.let { pending ->
                KpziModInstallConfirmDialog(
                    pending = pending,
                    onConfirm = viewModel::confirmPendingInstall,
                    onDismiss = viewModel::cancelPendingInstall,
                )
            }

            installedSuccessMod?.let { mod ->
                KpziInstallSuccessDialog(
                    mod = mod,
                    onManageSmapi = {
                        viewModel.dismissInstallSuccess()
                        navController.navigate(KpziRoutes.SMAPI_MANAGER) { launchSingleTop = true }
                    },
                    onBackToCatalog = {
                        viewModel.dismissInstallSuccess()
                    },
                )
            }

            launchBlockedReason?.let { reason ->
                AlertDialog(
                    onDismissRequest = { launchBlockedReason = null },
                    containerColor = MaterialTheme.colorScheme.surface,
                    title = { Text("ยังไม่สามารถเปิดเกมได้", style = MaterialTheme.typography.titleLarge) },
                    text = { Text(reason, style = MaterialTheme.typography.bodyMedium) },
                    confirmButton = {
                        TextButton(onClick = {
                            launchBlockedReason = null
                            navController.navigate(KpziRoutes.SMAPI_MANAGER) { launchSingleTop = true }
                        }) {
                            Text("ตรวจสอบสถานะเกม")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { launchBlockedReason = null }) {
                            Text("ปิด")
                        }
                    },
                )
            }

            CoopLaunchOverlay(state = coopState, onCancel = { viewModel.coop.back() })
            KpziSplashOverlay(startup = splashStartup, onArtworkShown = viewModel::onSplashArtworkShown)
        }
      }
    }
}

@Composable
internal fun IosBottomTabBar(
    tabs: List<BottomTab>,
    currentHierarchy: Sequence<androidx.navigation.NavDestination>?,
    coopInRoom: Boolean,
    selectedRoute: String? = null,
    borderColor: Color,
    mutedColor: Color,
    onSelectTab: (String) -> Unit,
) {
    val isDark = LocalKpziColors.current.isDark
    val primary = MaterialTheme.colorScheme.primary
    val activeGradient = remember(primary) {
        Brush.linearGradient(listOf(Color(0xFFA855F7), primary))
    }
    val inactiveLabel = if (isDark) Color.White.copy(alpha = 0.80f) else mutedColor
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        tonalElevation = 0.dp,
        shadowElevation = 10.dp,
    ) {
        Column(Modifier.navigationBarsPadding()) {
            HorizontalDivider(thickness = 0.7.dp, color = borderColor.copy(alpha = 0.75f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 6.dp)
                    .testTag("kpzi_bottom_bar"),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val selected = selectedRoute?.let { it == tab.route }
                        ?: (currentHierarchy?.any { it.route == tab.route } == true)
                    val inactiveIcon = if (isDark) Color(tab.darkAccent) else Color(tab.lightAccent).copy(alpha = 0.85f)
                    BottomBarItem(
                        label = tr(tab.label, tab.englishLabel),
                        icon = tab.icon,
                        selected = selected,
                        hasRoom = tab.route == KpziRoutes.PLAY_TOGETHER && coopInRoom,
                        iconTint = if (selected) Color.White else inactiveIcon,
                        labelColor = if (!selected) inactiveLabel else if (isDark) Color.White else primary,
                        activeGradient = activeGradient,
                        compact = tabs.size > 6,
                        tag = "nav_${tab.route}",
                        onClick = { onSelectTab(tab.route) },
                    )
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BottomBarItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    hasRoom: Boolean,
    iconTint: Color,
    labelColor: Color,
    activeGradient: Brush,
    compact: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "tab_scale",
    )
    Column(
        modifier = Modifier
            .weight(1f)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 4.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier.scale(scale)
                .then(if (selected) Modifier.background(activeGradient, CircleShape) else Modifier)
                .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            BadgedBox(badge = {
                if (hasRoom) Badge(containerColor = MaterialTheme.colorScheme.primary)
            }) {
                Icon(icon, label, tint = iconTint, modifier = Modifier.size(19.dp))
            }
        }
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
