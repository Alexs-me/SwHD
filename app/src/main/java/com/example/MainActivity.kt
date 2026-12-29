package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.presentation.components.PixelBlockBackground
import com.example.presentation.components.PixelBottomNavigation
import com.example.presentation.components.PixelNavItem
import com.example.presentation.components.PixelPanel
import com.example.presentation.navigation.Routes
import com.example.presentation.screens.HistoryScreen
import com.example.presentation.screens.HomeScreen
import com.example.presentation.screens.PreviewScreen
import com.example.presentation.screens.ProcessingScreen
import com.example.presentation.screens.QualitySelectionScreen
import com.example.presentation.screens.SelfHostScreen
import com.example.presentation.screens.SettingsScreen
import com.example.presentation.screens.VideoPickerScreen
import com.example.presentation.viewmodel.MainViewModel
import com.example.presentation.viewmodel.UiEvent
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.SwCiputihTheme
import com.example.ui.theme.TextPrimary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SwCiputihApp).container
        setContent {
            SwCiputihRoot(container = container)
        }
    }
}

@Composable
fun SwCiputihRoot(container: com.example.di.AppContainer) {
    val viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(container))
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val queueTasks by viewModel.queueTasks.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()
    val lastCommandPreview by viewModel.lastCommandPreview.collectAsStateWithLifecycle()
    val selfHostUiState by viewModel.selfHostUiState.collectAsStateWithLifecycle()
    val waClipsTray by viewModel.waClipsTray.collectAsStateWithLifecycle()
    val selectedMedia by viewModel.selectedMedia.collectAsStateWithLifecycle()
    val selectedProfile by viewModel.selectedProfile.collectAsStateWithLifecycle()
    val isReadingMetadata by viewModel.isReadingMetadata.collectAsStateWithLifecycle()
    val previewClips by viewModel.previewClips.collectAsStateWithLifecycle()
    val activePreviewIndex by viewModel.activePreviewIndex.collectAsStateWithLifecycle()
    val cacheStats by viewModel.cacheStats.collectAsStateWithLifecycle()
    val ffmpegVersion by viewModel.ffmpegVersion.collectAsStateWithLifecycle()
    val hasAvcDecoder by viewModel.hasAvcDecoder.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.HOME

    // Zero-permission Android Photo Picker launchers (Play Policy compliant)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.onMediaUrisPicked(listOf(uri), navigateToPicker = true)
            }
        }
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.onMediaUrisPicked(listOf(uri), navigateToPicker = true)
            }
        }
    )

    val multiMediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.onMediaUrisPicked(uris, navigateToPicker = true)
            }
        }
    )

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* Processing proceeds whether notifications are granted or denied */ }
    )

    val navigateSingleTop: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                launchSingleTop = true
                restoreState = true
                popUpTo(Routes.HOME) { saveState = true }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.text)
                }
                is UiEvent.Navigate -> {
                    navController.navigate(event.route) {
                        launchSingleTop = true
                    }
                }
                is UiEvent.LaunchShare -> {
                    runCatching { context.startActivity(event.intent) }
                }
            }
        }
    }

    val navItems = listOf(
        PixelNavItem(Routes.HOME, stringResource(R.string.nav_home), Icons.Filled.Home, "nav_home"),
        PixelNavItem(
            Routes.PICKER,
            stringResource(R.string.nav_pick),
            Icons.Filled.VideoLibrary,
            "nav_pick",
            badgeCount = selectedMedia.size
        ),
        PixelNavItem(
            Routes.SELF_HOST,
            stringResource(R.string.nav_wa),
            Icons.AutoMirrored.Filled.Send,
            "nav_wa",
            badgeCount = waClipsTray.size
        ),
        PixelNavItem(Routes.HISTORY, stringResource(R.string.nav_history), Icons.Filled.History, "nav_history"),
        PixelNavItem(Routes.SETTINGS, stringResource(R.string.nav_settings), Icons.Filled.Settings, "nav_settings")
    )

    SwCiputihTheme(variant = settings.themeVariant) {
        PixelBlockBackground {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        PixelPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            accentBorder = GoldAccent
                        ) {
                            Text(text = data.visuals.message, color = TextPrimary)
                        }
                    }
                },
                bottomBar = {
                    PixelBottomNavigation(
                        items = navItems,
                        currentRoute = when (currentRoute) {
                            Routes.QUALITY -> Routes.PICKER
                            Routes.PREVIEW, Routes.PROCESSING -> Routes.SELF_HOST
                            else -> currentRoute
                        },
                        onSelect = navigateSingleTop
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(bottom = innerPadding.calculateBottomPadding()),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME,
                        enterTransition = { fadeIn() },
                        exitTransition = { fadeOut() },
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 600.dp)
                            .background(Color.Transparent)
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                recentHistory = history,
                                activeTasks = queueTasks,
                                isProcessing = isProcessing,
                                defaultProfile = settings.defaultVideoProfile,
                                onPickVideo = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                onPickPhoto = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onPickMultiple = {
                                    multiMediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onSelectQuickProfile = { profile ->
                                    viewModel.selectProfile(profile)
                                    if (profile.isPhoto) {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    } else {
                                        videoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    }
                                },
                                onOpenQueue = { navigateSingleTop(Routes.PROCESSING) },
                                onOpenHistory = { navigateSingleTop(Routes.HISTORY) },
                                onOpenHistoryItem = { item -> viewModel.openPreviewForHistory(item) }
                            )
                        }

                        composable(Routes.PICKER) {
                            VideoPickerScreen(
                                selectedMedia = selectedMedia,
                                isReadingMetadata = isReadingMetadata,
                                onPickVideo = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                onPickPhoto = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onPickMultiple = {
                                    multiMediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onRemoveMedia = { uri -> viewModel.removeSelectedMedia(uri) },
                                onClearAll = { viewModel.clearSelectedMedia() },
                                onContinueToQuality = { navController.navigate(Routes.QUALITY) }
                            )
                        }

                        composable(Routes.QUALITY) {
                            QualitySelectionScreen(
                                selectedMedia = selectedMedia,
                                selectedProfile = selectedProfile,
                                showFfmpegDetails = settings.showFfmpegDetails,
                                onSelectProfile = { viewModel.selectProfile(it) },
                                onStartProcessing = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    viewModel.startProcessing()
                                },
                                onBackToPicker = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.PROCESSING) {
                            ProcessingScreen(
                                tasks = queueTasks,
                                isRunning = isProcessing,
                                showFfmpegDetails = settings.showFfmpegDetails,
                                lastCommandPreview = lastCommandPreview,
                                onCancelAll = { viewModel.cancelProcessing() },
                                onRetryTask = { viewModel.retryQueueTask(it) },
                                onClearFinished = { viewModel.clearFinishedTasks() },
                                onOpenPreview = { clips -> viewModel.openPreviewForClips(clips, 0) },
                                onPickMore = { navigateSingleTop(Routes.PICKER) }
                            )
                        }

                        composable(Routes.PREVIEW) {
                            PreviewScreen(
                                clips = previewClips,
                                activeIndex = activePreviewIndex,
                                onSelectClip = { viewModel.selectPreviewIndex(it) },
                                onTakeInWa = { clips -> viewModel.openAmbilInWa(clips) },
                                onShare = { viewModel.shareClip(it) },
                                onReprocess = { viewModel.reprocessClip(it) },
                                onDelete = { viewModel.deletePreviewClip(it) },
                                onGoPick = { navigateSingleTop(Routes.PICKER) }
                            )
                        }

                        composable(Routes.SELF_HOST) {
                            SelfHostScreen(
                                uiState = selfHostUiState,
                                clipsToSend = waClipsTray.ifEmpty { previewClips },
                                onConnectBridgeFile = { viewModel.connectSelfHostFromBridgeFile() },
                                onConnectManualBridge = { host, port, token ->
                                    viewModel.connectSelfHostManual(host, port, token)
                                },
                                onStartSelfHostService = { viewModel.startSelfHostService() },
                                onVerify = { viewModel.verifySelfHost() },
                                onRequestPairingCode = { num -> viewModel.requestSelfHostPairingCode(num) },
                                onRequestQrPairing = { viewModel.requestSelfHostQr() },
                                onCancelLink = { viewModel.cancelSelfHostLink() },
                                onSendTest = { viewModel.sendSelfHostTest() },
                                onLogout = { viewModel.logoutSelfHost() },
                                onShutdown = { viewModel.shutdownSelfHost() },
                                onSendToSelf = { clips -> viewModel.sendClipsToSelf(clips) },
                                onArmCodeDelivery = { clips -> viewModel.armSelfHostCodeDelivery(clips) },
                                onCancelArmedDelivery = { viewModel.cancelSelfHostArmedDelivery() },
                                onSendDirectWhatsApp = { clips -> viewModel.sendClipsDirectWhatsApp(clips) },
                                onRefreshLogs = { viewModel.refreshSelfHostLogs() },
                                onShowMessage = { msg -> viewModel.showMessage(msg) },
                                onPickMedia = { navigateSingleTop(Routes.PICKER) }
                            )
                        }

                        composable(Routes.HISTORY) {
                            HistoryScreen(
                                history = history,
                                isOutputAvailable = { viewModel.isHistoryOutputAvailable(it) },
                                onPlay = { viewModel.openPreviewForHistory(it) },
                                onResave = { viewModel.saveHistoryEntryToGallery(it) },
                                onDeleteItem = { viewModel.deleteHistoryEntry(it, deleteFile = true) },
                                onClearAll = { viewModel.clearAllHistory(deleteFiles = true) }
                            )
                        }

                        composable(Routes.SETTINGS) {
                            LaunchedEffect(Unit) { viewModel.refreshCacheStats() }
                            SettingsScreen(
                                settings = settings,
                                cacheStats = cacheStats,
                                ffmpegVersion = ffmpegVersion,
                                hasAvcDecoder = hasAvcDecoder,
                                onSelectTheme = { viewModel.updateTheme(it) },
                                onSelectDefaultProfile = { viewModel.updateDefaultVideoProfile(it) },
                                onToggleAutoCleanTemp = { viewModel.updateAutoCleanTemp(it) },
                                onToggleKeepOnError = { viewModel.updateKeepOnError(it) },
                                onToggleShowFfmpegDetails = { viewModel.updateShowFfmpegDetails(it) },
                                onClearTempFiles = { viewModel.clearTempFiles() },
                                onClearProcessedCache = { viewModel.clearProcessedOutputs() }
                            )
                        }
                    }
                }
            }
        }
    }
}
