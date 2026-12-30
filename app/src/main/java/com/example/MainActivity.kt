package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.PlayerViewModel
import com.example.ui.TurntablePlayerScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val playerViewModel: PlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleOpenWithIntent(intent)
        }
        setContent {
            TurntableApp(playerViewModel = playerViewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenWithIntent(intent)
    }

    private fun handleOpenWithIntent(incomingIntent: Intent?) {
        if (incomingIntent?.action != Intent.ACTION_VIEW) return
        if (incomingIntent.getBooleanExtra(EXTRA_VIEW_INTENT_HANDLED, false)) return
        val uri = incomingIntent.data ?: return
        incomingIntent.putExtra(EXTRA_VIEW_INTENT_HANDLED, true)
        if ((incomingIntent.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
        }
        playerViewModel.playExternalAudioUri(uri)
    }

    private companion object {
        const val EXTRA_VIEW_INTENT_HANDLED = "com.example.extra.VIEW_INTENT_HANDLED"
    }
}

@Composable
fun TurntableApp(
    playerViewModel: PlayerViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by playerViewModel.uiState.collectAsStateWithLifecycle()

    MyApplicationTheme(isLightTheme = uiState.isLightTheme) {
        TurntableAppContent(
            playerViewModel = playerViewModel,
            uiState = uiState,
            context = context,
            lifecycleOwner = lifecycleOwner
        )
    }
}

@Composable
private fun TurntableAppContent(
    playerViewModel: PlayerViewModel,
    uiState: com.example.audio.PlayerUiState,
    context: android.content.Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner
) {

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> playerViewModel.onUiForegroundChanged(true)
                Lifecycle.Event.ON_STOP -> playerViewModel.onUiForegroundChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        playerViewModel.onPermissionResult(granted)
    }

    val openAudioDocumentsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
        }
        playerViewModel.importExternalAudioUris(uris)
    }

    val openScanFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            playerViewModel.addCustomScanFolder(treeUri)
        }
    }

    LaunchedEffect(Unit) {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            audioPermission
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            playerViewModel.onPermissionResult(true)
        }
    }

    val triggerLibraryScanWithPermissionCheck: (Boolean) -> Unit = { closeFoldersDialog ->
        val granted = ContextCompat.checkSelfPermission(
            context,
            audioPermission
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            playerViewModel.refreshLocalAudioLibrary(closeFoldersDialog = closeFoldersDialog)
        } else {
            if (closeFoldersDialog) {
                playerViewModel.toggleScanFoldersDialog(false)
            }
            permissionLauncher.launch(audioPermission)
        }
    }

    TurntablePlayerScreen(
        uiState = uiState,
        onTogglePlayPause = playerViewModel::togglePlayPause,
        onSkipPrevious = playerViewModel::skipToPrevious,
        onSkipNext = playerViewModel::skipToNext,
        onSeekFraction = playerViewModel::seekToFraction,
        onToggleRepeatDialog = playerViewModel::toggleRepeatDialog,
        onSelectRepeatOption = playerViewModel::selectRepeatOption,
        onToggleBrowseCategory = playerViewModel::toggleBrowseCategory,
        onReturnToLastLibrary = playerViewModel::openLastOpenedLibraryRoute,
        onSetDrillDown = playerViewModel::setLibraryDrillDown,
        onSelectTrack = playerViewModel::selectTrack,
        onLoadTrackParked = playerViewModel::loadTrackParked,
        onPlayTrackWithQueue = { track, queue, queueContext ->
            playerViewModel.selectTrackWithQueue(
                track = track,
                queue = queue,
                queueContext = queueContext,
                closeBrowser = false
            )
        },
        onToggleSettings = playerViewModel::toggleSettings,
        onToggleAboutUs = playerViewModel::toggleAboutUs,
        onToggleScanFoldersDialog = playerViewModel::toggleScanFoldersDialog,
        onAddScanFolderClick = {
            openScanFolderLauncher.launch(null)
        },
        onRemoveScanFolder = playerViewModel::removeCustomScanFolder,
        onScanFoldersNowClick = {
            triggerLibraryScanWithPermissionCheck(true)
        },
        onToggleEq = playerViewModel::toggleEq,
        onToggleEqPresetsDialog = playerViewModel::toggleEqPresetsDialog,
        onSetEqEnabled = playerViewModel::setEqEnabled,
        onSetPreampDb = playerViewModel::setPreampDb,
        onSetEqBandLevelDb = playerViewModel::setEqBandLevelDb,
        onSelectEqPreset = playerViewModel::applyEqPreset,
        onSelectCustomEqProfile = playerViewModel::applyCustomEqProfile,
        onSaveNamedCustomEqProfile = playerViewModel::saveNamedCustomEqProfile,
        onDeleteCustomEqProfile = playerViewModel::deleteCustomEqProfile,
        onResetEqToDefault = playerViewModel::resetEqToDefault,
        onSetBassDb = playerViewModel::setBassDb,
        onSetMidsDb = playerViewModel::setMidsDb,
        onSetTrebleDb = playerViewModel::setTrebleDb,
        onSetCompressorAmount = playerViewModel::setCompressorAmount,
        onSetBalance = playerViewModel::setBalance,
        onSetEffectsSpeedRpm = playerViewModel::setEffectsSpeedRpm,
        onResetEffectsDsp = playerViewModel::resetEffectsDsp,
        onSetEffectsBypassEnabled = playerViewModel::setEffectsBypassEnabled,
        onSetMonoEnabled = playerViewModel::setMonoEnabled,
        onToggleLightTheme = playerViewModel::setLightTheme,
        onToggleThemesScreen = playerViewModel::toggleThemesScreen,
        onSelectTheme = playerViewModel::selectTheme,
        onToggleGapless = playerViewModel::setGaplessPlayback,
        onToggleHaptics = playerViewModel::toggleHapticFeedback,
        onTogglePowerSaving = playerViewModel::setPowerSaving,
        onToggleShowAlbumArt = playerViewModel::setShowAlbumArtOnVinyl,
        onSelectVinylSpeed = playerViewModel::setVinylSpeedRpm,
        onSelectSleepTimer = playerViewModel::setSleepTimerOption,
        onSetWidgetOpacityPercent = playerViewModel::setWidgetOpacityPercent,
        onRequestAudioScan = {
            triggerLibraryScanWithPermissionCheck(false)
        },
        onImportExternalAudio = {
            openAudioDocumentsLauncher.launch(arrayOf("audio/*"))
        },
        onToggleTrackOptionsDialog = playerViewModel::toggleTrackOptionsDialog,
        onToggleAddToPlaylistDialog = playerViewModel::toggleAddToPlaylistDialog,
        onOpenMyPlaylists = playerViewModel::openMyPlaylistsScreen,
        onOpenPlaylistDetail = playerViewModel::openPlaylistDetail,
        onPlayOrTogglePlaylist = playerViewModel::playOrTogglePlaylist,
        onRemoveTrackFromPlaylist = playerViewModel::removeTrackFromPlaylist,
        onToggleCreatePlaylistDialog = playerViewModel::toggleCreatePlaylistDialog,
        onCreateNewPlaylist = playerViewModel::createNewPlaylist,
        onOpenRenamePlaylistDialog = playerViewModel::openRenamePlaylistDialog,
        onRenamePlaylist = playerViewModel::renamePlaylist,
        onDeletePlaylist = playerViewModel::deletePlaylist,
        onToggleTrackInPlaylist = playerViewModel::toggleTrackInPlaylist,
        onToggleDeleteConfirmDialog = playerViewModel::toggleDeleteConfirmDialog,
        onGoToCurrentArtist = playerViewModel::navigateToCurrentTrackArtist,
        onGoToCurrentAlbum = playerViewModel::navigateToCurrentTrackAlbum,
        onConfirmDeleteTrack = playerViewModel::confirmDeleteTrack,
        onPollPositionMs = playerViewModel::pollCurrentPositionMs,
        allSongsListState = playerViewModel.allSongsListState,
        artistListState = playerViewModel.artistListState,
        albumListState = playerViewModel.albumListState,
        titleListState = playerViewModel.titleListState,
        genreListState = playerViewModel.genreListState,
        playlistsListState = playerViewModel.playlistsListState,
        drillDownListState = playerViewModel.drillDownListState,
        allSongsGridState = playerViewModel.allSongsGridState,
        artistGridState = playerViewModel.artistGridState,
        albumGridState = playerViewModel.albumGridState,
        titleGridState = playerViewModel.titleGridState,
        genreGridState = playerViewModel.genreGridState,
        drillDownGridState = playerViewModel.drillDownGridState,
        modifier = Modifier.fillMaxSize()
    )
}
