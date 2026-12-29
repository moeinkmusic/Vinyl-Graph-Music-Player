package com.example.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.example.audio.AudioTrack
import com.example.audio.BrowseCategory
import com.example.audio.CustomEqProfile
import com.example.audio.CustomPlaylist
import com.example.audio.CustomScanFolder
import com.example.audio.EqPreset
import com.example.audio.LibraryDrillDown
import com.example.audio.PlayerUiState
import com.example.audio.RepeatOption
import com.example.audio.SleepTimerMinutes
import com.example.ui.components.AddToPlaylistPopupDialog
import com.example.ui.components.DeleteTrackConfirmationPopupDialog
import com.example.ui.components.EqSlidersTransportIcon
import com.example.ui.components.GearHardwareIcon
import com.example.ui.components.MechanicalButton
import com.example.ui.components.NextTransportIcon
import com.example.ui.components.PlayPauseTransportIcon
import com.example.ui.components.PlaylistHardwareIcon
import com.example.ui.components.PrevTransportIcon
import com.example.ui.components.RepeatPopupDialog
import com.example.ui.components.RepeatTransportIcon
import com.example.ui.components.SeekBarSection
import com.example.ui.components.TonearmOverlay
import com.example.ui.components.TrackMenuOption
import com.example.ui.components.TrackOptionsPopupDialog
import com.example.ui.components.VerticalThreeDotsHardwareIcon
import com.example.ui.components.VinylAlbumCenterpiece
import com.example.ui.components.carbonWeaveBackground
import com.example.ui.theme.BraunLightTextPrimary
import com.example.ui.theme.BraunLightTextSecondary
import com.example.ui.theme.TabularMonospaceStyle
import com.example.ui.theme.TelemetryOrange
import com.example.ui.theme.TextMutedGray
import com.example.ui.theme.TextOffWhite

@Composable
fun TurntablePlayerScreen(
    uiState: PlayerUiState,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onToggleRepeatDialog: (Boolean) -> Unit,
    onSelectRepeatOption: (RepeatOption) -> Unit,
    onToggleBrowseCategory: (BrowseCategory) -> Unit,
    onReturnToLastLibrary: () -> Unit = {
        val targetCat = uiState.lastOpenedLibraryRoute.category.takeIf { it != BrowseCategory.NONE }
            ?: BrowseCategory.ALL_SONGS
        onToggleBrowseCategory(targetCat)
    },
    onSetDrillDown: (LibraryDrillDown?) -> Unit = {},
    onSelectTrack: (AudioTrack) -> Unit,
    onPlayTrackWithQueue: (AudioTrack, List<AudioTrack>, String) -> Unit,
    onToggleSettings: (Boolean) -> Unit,
    onToggleAboutUs: (Boolean) -> Unit,
    onToggleScanFoldersDialog: (Boolean) -> Unit,
    onAddScanFolderClick: () -> Unit,
    onRemoveScanFolder: (CustomScanFolder) -> Unit,
    onScanFoldersNowClick: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onToggleEqPresetsDialog: (Boolean) -> Unit,
    onSetEqEnabled: (Boolean) -> Unit,
    onSetPreampDb: (Float) -> Unit,
    onSetEqBandLevelDb: (Int, Float) -> Unit,
    onSelectEqPreset: (EqPreset) -> Unit,
    onSelectCustomEqProfile: (CustomEqProfile) -> Unit,
    onSaveNamedCustomEqProfile: (String) -> Unit,
    onDeleteCustomEqProfile: (String) -> Unit,
    onResetEqToDefault: () -> Unit,
    onSetBassDb: (Float) -> Unit = {},
    onSetMidsDb: (Float) -> Unit = {},
    onSetTrebleDb: (Float) -> Unit = {},
    onSetCompressorAmount: (Float) -> Unit = {},
    onSetBalance: (Float) -> Unit = {},
    onSetEffectsSpeedRpm: (Int) -> Unit = {},
    onResetEffectsDsp: () -> Unit = {},
    onSetEffectsBypassEnabled: (Boolean) -> Unit = {},
    onSetMonoEnabled: (Boolean) -> Unit = {},
    onToggleLightTheme: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onTogglePowerSaving: (Boolean) -> Unit,
    onToggleShowAlbumArt: (Boolean) -> Unit,
    onSelectVinylSpeed: (Int) -> Unit,
    onSelectSleepTimer: (SleepTimerMinutes) -> Unit,
    onSetWidgetOpacityPercent: (Int) -> Unit = {},
    onRequestAudioScan: () -> Unit,
    onImportExternalAudio: () -> Unit,
    onToggleTrackOptionsDialog: (Boolean) -> Unit = {},
    onToggleAddToPlaylistDialog: (Boolean) -> Unit = {},
    onOpenMyPlaylists: () -> Unit = {
        onToggleBrowseCategory(BrowseCategory.MY_PLAYLISTS)
    },
    onOpenPlaylistDetail: (CustomPlaylist) -> Unit = {},
    onPlayOrTogglePlaylist: (CustomPlaylist) -> Unit = {},
    onRemoveTrackFromPlaylist: (String, AudioTrack) -> Unit = { _, _ -> },
    onToggleCreatePlaylistDialog: (Boolean) -> Unit = {},
    onCreateNewPlaylist: (String, AudioTrack?) -> Unit = { _, _ -> },
    onOpenRenamePlaylistDialog: (String?) -> Unit = {},
    onRenamePlaylist: (String, String) -> Unit = { _, _ -> },
    onDeletePlaylist: (String) -> Unit = {},
    onToggleTrackInPlaylist: (String) -> Unit = {},
    onToggleDeleteConfirmDialog: (Boolean) -> Unit = {},
    onGoToCurrentArtist: () -> Unit = {
        val current = uiState.currentTrack
        val artistName = current?.artist?.ifBlank { "UNKNOWN ARTIST" } ?: "UNKNOWN ARTIST"
        val artistTracks = uiState.allTracks.filter {
            it.artist.ifBlank { "UNKNOWN ARTIST" }.equals(artistName, ignoreCase = true)
        }
        onSetDrillDown(
            LibraryDrillDown(
                parentCategory = BrowseCategory.ARTIST,
                title = artistName,
                tracks = artistTracks
            )
        )
        onToggleBrowseCategory(BrowseCategory.ARTIST)
    },
    onGoToCurrentAlbum: () -> Unit = {
        val current = uiState.currentTrack
        val albumName = current?.album?.ifBlank { "UNKNOWN ALBUM" } ?: "UNKNOWN ALBUM"
        val albumTracks = uiState.allTracks.filter {
            it.album.ifBlank { "UNKNOWN ALBUM" }.equals(albumName, ignoreCase = true)
        }
        onSetDrillDown(
            LibraryDrillDown(
                parentCategory = BrowseCategory.ALBUM,
                title = albumName,
                tracks = albumTracks
            )
        )
        onToggleBrowseCategory(BrowseCategory.ALBUM)
    },
    onConfirmDeleteTrack: (AudioTrack?, Boolean) -> Unit = { _, _ -> },
    onPollPositionMs: () -> Long = { uiState.currentPositionMs },
    allSongsListState: LazyListState = rememberLazyListState(),
    artistListState: LazyListState = rememberLazyListState(),
    albumListState: LazyListState = rememberLazyListState(),
    titleListState: LazyListState = rememberLazyListState(),
    genreListState: LazyListState = rememberLazyListState(),
    playlistsListState: LazyListState = rememberLazyListState(),
    drillDownListState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    // Full-screen Hardware Settings Screen when gear button is pressed
    if (uiState.isSettingsVisible) {
        SettingsScreen(
            uiState = uiState,
            onBackClick = { onToggleSettings(false) },
            onToggleLightTheme = onToggleLightTheme,
            onToggleGapless = onToggleGapless,
            onToggleHaptics = onToggleHaptics,
            onTogglePowerSaving = onTogglePowerSaving,
            onToggleShowAlbumArt = onToggleShowAlbumArt,
            onSelectVinylSpeed = onSelectVinylSpeed,
            onSelectSleepTimer = onSelectSleepTimer,
            onSetWidgetOpacityPercent = onSetWidgetOpacityPercent,
            onScanLibraryClick = onRequestAudioScan,
            onOpenScanFoldersClick = { onToggleScanFoldersDialog(true) },
            onDismissScanFolders = { onToggleScanFoldersDialog(false) },
            onAddScanFolderClick = onAddScanFolderClick,
            onRemoveScanFolder = onRemoveScanFolder,
            onScanFoldersNowClick = onScanFoldersNowClick,
            onOpenAboutUsClick = { onToggleAboutUs(true) },
            onDismissAboutUs = { onToggleAboutUs(false) },
            modifier = modifier
        )
        return
    }

    // Full-screen Hardware 12-Band Equalizer & Preamp Screen when EQ button is pressed
    if (uiState.isEqVisible) {
        EqualizerScreen(
            uiState = uiState,
            onBackClick = { onToggleEq(false) },
            onToggleEqEnabled = onSetEqEnabled,
            onPreampChanged = onSetPreampDb,
            onBandLevelChanged = onSetEqBandLevelDb,
            onOpenPresetsDialog = { onToggleEqPresetsDialog(true) },
            onDismissPresetsDialog = { onToggleEqPresetsDialog(false) },
            onSelectPreset = onSelectEqPreset,
            onSelectCustomProfile = onSelectCustomEqProfile,
            onSaveNamedCustomProfile = onSaveNamedCustomEqProfile,
            onDeleteCustomProfile = onDeleteCustomEqProfile,
            onResetToDefault = onResetEqToDefault,
            onBassDbChanged = onSetBassDb,
            onMidsDbChanged = onSetMidsDb,
            onTrebleDbChanged = onSetTrebleDb,
            onCompressorChanged = onSetCompressorAmount,
            onBalanceChanged = onSetBalance,
            onSpeedRpmChanged = onSetEffectsSpeedRpm,
            onResetEffects = onResetEffectsDsp,
            onToggleEffectsBypass = onSetEffectsBypassEnabled,
            onToggleMono = onSetMonoEnabled,
            modifier = modifier
        )
        return
    }

    // Dedicated MY PLAYLISTS Screen & Playlist Detail View
    if (uiState.activeBrowseCategory == BrowseCategory.MY_PLAYLISTS) {
        MyPlaylistsScreen(
            uiState = uiState,
            playlistsListState = playlistsListState,
            drillDownListState = drillDownListState,
            onBackToPlayer = { onToggleBrowseCategory(BrowseCategory.NONE) },
            onOpenPlaylistDetail = onOpenPlaylistDetail,
            onExitPlaylistDetail = { onSetDrillDown(null) },
            onPlayOrTogglePlaylist = onPlayOrTogglePlaylist,
            onPlayTrackInPlaylist = onPlayTrackWithQueue,
            onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
            onOpenCreatePlaylistDialog = { onToggleCreatePlaylistDialog(true) },
            onDismissCreatePlaylistDialog = { onToggleCreatePlaylistDialog(false) },
            onCreateNewPlaylist = { title -> onCreateNewPlaylist(title, null) },
            onOpenRenamePlaylistDialog = { id -> onOpenRenamePlaylistDialog(id) },
            onDismissRenamePlaylistDialog = { onOpenRenamePlaylistDialog(null) },
            onRenamePlaylist = onRenamePlaylist,
            onDeletePlaylist = onDeletePlaylist,
            modifier = modifier
        )
        return
    }

    // Full-screen Hardware Music Library Browser (ALL SONGS, ARTIST, ALBUM, TITLE, GENRE)
    if (uiState.activeBrowseCategory != BrowseCategory.NONE) {
        LibraryBrowserScreen(
            uiState = uiState,
            allSongsListState = allSongsListState,
            artistListState = artistListState,
            albumListState = albumListState,
            titleListState = titleListState,
            genreListState = genreListState,
            drillDownListState = drillDownListState,
            onSetDrillDown = onSetDrillDown,
            onCloseBrowser = { onToggleBrowseCategory(BrowseCategory.NONE) },
            onSwitchCategory = { targetCategory ->
                if (targetCategory == BrowseCategory.MY_PLAYLISTS) {
                    onOpenMyPlaylists()
                } else if (targetCategory != uiState.activeBrowseCategory) {
                    onToggleBrowseCategory(targetCategory)
                }
            },
            onPlayTrackWithQueue = onPlayTrackWithQueue,
            onTogglePlayPause = onTogglePlayPause,
            onSkipPrevious = onSkipPrevious,
            onSkipNext = onSkipNext,
            modifier = modifier
        )
        return
    }

    val currentTrack = uiState.currentTrack
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val currentHapticsEnabled by rememberUpdatedState(uiState.hapticFeedbackEnabled)
    val currentOnReturnToLastLibrary by rememberUpdatedState(onReturnToLastLibrary)

    var pendingScopedDeleteTrack by remember { mutableStateOf<AudioTrack?>(null) }
    val scopedDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val deletedTrack = pendingScopedDeleteTrack ?: currentTrack
        pendingScopedDeleteTrack = null
        if (result.resultCode == Activity.RESULT_OK && deletedTrack != null) {
            onConfirmDeleteTrack(deletedTrack, false)
        }
    }

    // Interactive downward drag state read strictly inside graphicsLayer to avoid any child recomposition
    val dragOffsetY = remember { Animatable(0f) }
    var isCompletingSwipeExit by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .carbonWeaveBackground(isLightTheme = uiState.isLightTheme)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .pointerInput(Unit) {
                val thresholdPx = 90.dp.toPx()
                val fadeDistancePx = 220.dp.toPx().coerceAtLeast(1f)
                val flingVelocityThreshold = 600f
                val velocityTracker = VelocityTracker()

                detectVerticalDragGestures(
                    onDragStart = {
                        if (!isCompletingSwipeExit) {
                            velocityTracker.resetTracking()
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        if (!isCompletingSwipeExit) {
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val nextOffset = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                            if (nextOffset > 0f || dragAmount > 0f) {
                                change.consume()
                                coroutineScope.launch {
                                    dragOffsetY.snapTo(nextOffset)
                                }
                            }
                        }
                    },
                    onDragEnd = {
                        if (!isCompletingSwipeExit) {
                            val currentOffset = dragOffsetY.value
                            val velocityY = velocityTracker.calculateVelocity().y
                            val shouldTriggerNavigate = currentOffset > thresholdPx ||
                                (currentOffset > 18.dp.toPx() && velocityY > flingVelocityThreshold)

                            if (shouldTriggerNavigate) {
                                isCompletingSwipeExit = true
                                if (currentHapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                coroutineScope.launch {
                                    val exitTargetPx = fadeDistancePx.coerceAtLeast(currentOffset + 64.dp.toPx())
                                    dragOffsetY.animateTo(
                                        targetValue = exitTargetPx,
                                        animationSpec = tween(
                                            durationMillis = 180,
                                            easing = FastOutSlowInEasing
                                        )
                                    )
                                    currentOnReturnToLastLibrary()
                                    dragOffsetY.snapTo(0f)
                                    isCompletingSwipeExit = false
                                }
                            } else if (currentOffset > 0f) {
                                coroutineScope.launch {
                                    dragOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        if (!isCompletingSwipeExit && dragOffsetY.value > 0f) {
                            coroutineScope.launch {
                                dragOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    }
                )
            }
            .testTag("turntable_main_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        // Main hardware faceplate container (strictly inside screen bounds, responsive up to 520.dp)
        // Single GPU-accelerated graphicsLayer applies damped downward translation + proportional fade
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .graphicsLayer {
                    val fadeDistancePx = 220.dp.toPx().coerceAtLeast(1f)
                    val offset = dragOffsetY.value
                    translationY = offset * 0.45f
                    val rawAlpha = 1f - (offset / fadeDistancePx)
                    alpha = if (isCompletingSwipeExit) {
                        rawAlpha.coerceIn(0f, 1f)
                    } else {
                        rawAlpha.coerceIn(0.15f, 1f)
                    }
                }
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. TOP NAVIGATION BAR (6 compact mechanical buttons on left + space for tonearm pivot on right)
                TopMechanicalNavigationBar(
                    activeCategory = uiState.activeBrowseCategory,
                    isSettingsActive = uiState.isSettingsVisible,
                    highContrastLed = uiState.highContrastLeds,
                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                    onSettingsClick = { onToggleSettings(true) },
                    onCategoryClick = onToggleBrowseCategory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 68.dp) // Leave room on top-right for tonearm gimbal pivot
                )

                // 2. CENTERPIECE (Album Art on left-center + Peeking Spinning Vinyl on right)
                VinylAlbumCenterpiece(
                    track = currentTrack,
                    isPlaying = uiState.isPlaying,
                    vinylSpeedRpm = uiState.vinylSpeedRpm,
                    powerSavingEnabled = uiState.powerSavingEnabled,
                    showAlbumArtOnVinyl = uiState.showAlbumArtOnVinyl,
                    modifier = Modifier.fillMaxWidth()
                )

                // 3. TRACK METADATA (Left Compact Playlist Icon Button + Centered Artist/Title/Album + Right Vertical 3-Dot Button)
                TrackMetadataReadout(
                    artist = currentTrack?.artist ?: "THE CLASH",
                    title = currentTrack?.title ?: "LONDON CALLING",
                    album = currentTrack?.album ?: "LONDON CALLING (REMASTERED)",
                    isLightTheme = uiState.isLightTheme,
                    isPlaylistsActive = uiState.activeBrowseCategory == BrowseCategory.MY_PLAYLISTS,
                    isTrackOptionsOpen = uiState.isTrackOptionsDialogVisible || uiState.isAddToPlaylistDialogVisible,
                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                    onOpenPlaylists = onOpenMyPlaylists,
                    onOpenTrackOptions = { onToggleTrackOptionsDialog(true) },
                    modifier = Modifier.fillMaxWidth()
                )

                // 4. ISOLATED 1Hz SEEK BAR SECTION + TIMERS (01:45 / 03:20)
                SeekBarSection(
                    trackId = currentTrack?.id ?: 0L,
                    isPlaying = uiState.isPlaying,
                    durationMs = uiState.durationMs,
                    initialPositionMs = uiState.currentPositionMs,
                    seekGeneration = uiState.seekGeneration,
                    onPollPositionMs = onPollPositionMs,
                    onSeekFraction = onSeekFraction,
                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                    modifier = Modifier.fillMaxWidth()
                )

                // 5. PRIMARY TRANSPORT CONTROLS (Single Horizontal Row of 5 Mechanical Buttons)
                PrimaryTransportControlsBar(
                    isPlaying = uiState.isPlaying,
                    repeatOption = uiState.repeatOption,
                    isRepeatDialogOpen = uiState.isRepeatDialogVisible,
                    isEqActive = uiState.isEqEnabled || uiState.isEqVisible,
                    isLightTheme = uiState.isLightTheme,
                    highContrastLed = uiState.highContrastLeds,
                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                    onPrevClick = onSkipPrevious,
                    onPlayPauseClick = onTogglePlayPause,
                    onNextClick = onSkipNext,
                    onRepeatClick = { onToggleRepeatDialog(true) },
                    onEqClick = { onToggleEq(true) },
                    modifier = Modifier.fillMaxWidth()
                )

                // 6. BOTTOM TECHNICAL TELEMETRY FOOTER (Sample Rate left, Bitrate right)
                TechnicalTelemetryFooter(
                    sampleRateText = currentTrack?.formattedSampleRate ?: "44100Hz",
                    bitrateText = currentTrack?.formattedBitrate ?: "320kbps",
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // TOP-RIGHT TONEARM PIVOT & SLENDER ARM OVERLAY
            TonearmOverlay(
                isPlaying = uiState.isPlaying,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }

        // OVERLAY DIALOGS & PANELS
        if (uiState.isRepeatDialogVisible) {
            RepeatPopupDialog(
                selectedOption = uiState.repeatOption,
                highContrastLed = uiState.highContrastLeds,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onSelectOption = onSelectRepeatOption,
                onDismiss = { onToggleRepeatDialog(false) }
            )
        }

        if (uiState.isTrackOptionsDialogVisible) {
            TrackOptionsPopupDialog(
                currentTrack = currentTrack,
                highContrastLed = uiState.highContrastLeds,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onSelectOption = { option ->
                    when (option) {
                        TrackMenuOption.ADD_TO_PLAYLIST -> {
                            onToggleAddToPlaylistDialog(true)
                        }
                        TrackMenuOption.GO_TO_ARTIST -> {
                            onGoToCurrentArtist()
                        }
                        TrackMenuOption.GO_TO_ALBUM -> {
                            onGoToCurrentAlbum()
                        }
                        TrackMenuOption.SHARE -> {
                            onToggleTrackOptionsDialog(false)
                            if (currentTrack != null) {
                                shareTrackViaAndroidSheet(context, currentTrack)
                            }
                        }
                        TrackMenuOption.DELETE -> {
                            onToggleTrackOptionsDialog(false)
                            if (currentTrack != null) {
                                val uri = currentTrack.uri
                                val isMediaStoreUri = uri.scheme == "content" &&
                                    (uri.authority == MediaStore.AUTHORITY || uri.toString().contains("media/"))
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && isMediaStoreUri) {
                                    runCatching {
                                        val pendingIntent = MediaStore.createDeleteRequest(
                                            context.contentResolver,
                                            listOf(uri)
                                        )
                                        pendingScopedDeleteTrack = currentTrack
                                        scopedDeleteLauncher.launch(
                                            IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                                        )
                                    }.onFailure {
                                        pendingScopedDeleteTrack = currentTrack
                                        onToggleDeleteConfirmDialog(true)
                                    }
                                } else {
                                    pendingScopedDeleteTrack = currentTrack
                                    onToggleDeleteConfirmDialog(true)
                                }
                            }
                        }
                    }
                },
                onDismiss = { onToggleTrackOptionsDialog(false) }
            )
        }

        if (uiState.isAddToPlaylistDialogVisible) {
            AddToPlaylistPopupDialog(
                currentTrack = currentTrack,
                playlists = uiState.playlists,
                highContrastLed = uiState.highContrastLeds,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onToggleTrackInPlaylist = onToggleTrackInPlaylist,
                onCreatePlaylistAndAdd = { newTitle ->
                    onCreateNewPlaylist(newTitle, currentTrack)
                },
                onDismiss = { onToggleAddToPlaylistDialog(false) }
            )
        }

        if (uiState.isDeleteConfirmDialogVisible) {
            val targetDeleteTrack = pendingScopedDeleteTrack ?: currentTrack
            DeleteTrackConfirmationPopupDialog(
                track = targetDeleteTrack,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onConfirmDelete = {
                    val trackToRemove = targetDeleteTrack
                    pendingScopedDeleteTrack = null
                    onConfirmDeleteTrack(trackToRemove, true)
                },
                onDismiss = {
                    pendingScopedDeleteTrack = null
                    onToggleDeleteConfirmDialog(false)
                }
            )
        }
    }
}

/**
 * Top Navigation Bar: Single horizontal row of 6 compact mechanical buttons:
 * 1. Gear icon button
 * 2. ALL SONGS
 * 3. ARTIST
 * 4. ALBUM
 * 5. TITLE
 * 6. GENRE
 */
@Composable
private fun TopMechanicalNavigationBar(
    activeCategory: BrowseCategory,
    isSettingsActive: Boolean,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onSettingsClick: () -> Unit,
    onCategoryClick: (BrowseCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.testTag("top_navigation_bar"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        // 1. Gear icon button
        MechanicalButton(
            onClick = onSettingsClick,
            isActive = isSettingsActive,
            showTopLed = true,
            highContrastLed = highContrastLed,
            hapticsEnabled = hapticsEnabled,
            cornerRadius = 6.dp,
            buttonHeight = 32.dp,
            modifier = Modifier.weight(0.78f),
            testTagName = "nav_btn_settings",
            contentDescriptionText = "Settings"
        ) {
            GearHardwareIcon(
                tint = if (isSettingsActive) TextOffWhite else Color(0xFF9E9E9E)
            )
        }

        val categories = listOf(
            BrowseCategory.ALL_SONGS to "nav_btn_all_songs",
            BrowseCategory.ARTIST to "nav_btn_artist",
            BrowseCategory.ALBUM to "nav_btn_album",
            BrowseCategory.TITLE to "nav_btn_title",
            BrowseCategory.GENRE to "nav_btn_genre"
        )

        categories.forEach { (category, tag) ->
            val isSelected = activeCategory == category
            MechanicalButton(
                onClick = { onCategoryClick(category) },
                isActive = isSelected,
                showTopLed = true,
                highContrastLed = highContrastLed,
                hapticsEnabled = hapticsEnabled,
                cornerRadius = 6.dp,
                buttonHeight = 32.dp,
                modifier = Modifier.weight(1.06f),
                testTagName = tag,
                contentDescriptionText = category.label.replace("\n", " ")
            ) {
                Text(
                    text = category.label,
                    style = TabularMonospaceStyle.copy(
                        color = if (isSelected) TextOffWhite else Color(0xFFB5B5B5),
                        fontSize = if (category == BrowseCategory.ALL_SONGS) 8.5.sp else 9.2.sp,
                        lineHeight = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.2.sp
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }
        }
    }
}

/**
 * Centered Track Metadata Readout without field labels + Right-Aligned Vertical Three-Dot (`⋮`)
 * Mechanical Menu Button positioned cleanly with comfortable spacing slightly above the right end
 * of the segmented seek bar:
 * Line 1: Artist Name (bold off-white / dark charcoal in light theme)
 * Line 2: Track Title (regular off-white / dark charcoal in light theme)
 * Line 3: Album Name (muted gray)
 */
@Composable
private fun TrackMetadataReadout(
    artist: String,
    title: String,
    album: String,
    isLightTheme: Boolean,
    isPlaylistsActive: Boolean,
    isTrackOptionsOpen: Boolean,
    hapticsEnabled: Boolean,
    onOpenPlaylists: () -> Unit,
    onOpenTrackOptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryTextColor = if (isLightTheme) BraunLightTextPrimary else TextOffWhite
    val secondaryTextColor = if (isLightTheme) BraunLightTextSecondary else TextMutedGray

    Box(
        modifier = modifier.testTag("track_metadata_section")
    ) {
        // Left compact, icon-only mechanical playlist button matching the exact height (32.dp) and
        // width (36.dp) of the right-side three-dot (`⋮`) button, with NO text label
        MechanicalButton(
            onClick = onOpenPlaylists,
            isActive = isPlaylistsActive,
            showTopLed = false,
            hapticsEnabled = hapticsEnabled,
            cornerRadius = 6.dp,
            buttonHeight = 32.dp,
            testTagName = "btn_open_my_playlists",
            contentDescriptionText = "My Playlists",
            modifier = Modifier
                .width(36.dp)
                .align(Alignment.BottomStart)
        ) {
            PlaylistHardwareIcon(
                tint = when {
                    isPlaylistsActive -> TelemetryOrange
                    isLightTheme -> TextOffWhite
                    else -> Color(0xFFD2D2D2)
                },
                ledActive = true
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 46.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = artist,
                style = TabularMonospaceStyle.copy(
                    color = primaryTextColor,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("track_artist_text")
            )
            Text(
                text = title,
                style = TabularMonospaceStyle.copy(
                    color = primaryTextColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 1.1.sp
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("track_title_text")
            )
            Text(
                text = album,
                style = TabularMonospaceStyle.copy(
                    color = secondaryTextColor,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.8.sp
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("track_album_text")
            )
        }

        // Compact, tactile mechanical three-dot (`⋮`) button aligned to the right edge,
        // positioned cleanly slightly above the right end of the segmented seek bar
        MechanicalButton(
            onClick = onOpenTrackOptions,
            isActive = isTrackOptionsOpen,
            showTopLed = false,
            hapticsEnabled = hapticsEnabled,
            cornerRadius = 6.dp,
            buttonHeight = 32.dp,
            testTagName = "btn_track_options_menu",
            contentDescriptionText = "Track options menu",
            modifier = Modifier
                .width(36.dp)
                .align(Alignment.BottomEnd)
        ) {
            VerticalThreeDotsHardwareIcon(
                tint = when {
                    isTrackOptionsOpen -> TelemetryOrange
                    isLightTheme -> TextOffWhite
                    else -> Color(0xFFD2D2D2)
                }
            )
        }
    }
}

/**
 * Primary Transport Controls: Single horizontal row of 5 mechanical buttons with LED dots above
 * and crisp monospace labels below (PREV, PLAY/PAUSE, NEXT, REPEAT, EQ), framed by subtle
 * recessed faceplate seam lines above and below.
 */
@Composable
private fun PrimaryTransportControlsBar(
    isPlaying: Boolean,
    repeatOption: RepeatOption,
    isRepeatDialogOpen: Boolean,
    isEqActive: Boolean,
    isLightTheme: Boolean,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onPrevClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onRepeatClick: () -> Unit,
    onEqClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRepeatLedLit = repeatOption != RepeatOption.DONT_REPEAT || isRepeatDialogOpen
    val labelColor = if (isLightTheme) BraunLightTextPrimary else Color(0xFFB5B5B5)

    Column(
        modifier = modifier.testTag("primary_transport_controls"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HardwareFaceplateSeam(isLightTheme = isLightTheme)
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. PREV
            TransportButtonWithLabel(
                label = "PREV",
                labelColor = labelColor,
                isActive = false,
                highContrastLed = highContrastLed,
                hapticsEnabled = hapticsEnabled,
                onClick = onPrevClick,
                testTagName = "transport_btn_prev",
                modifier = Modifier.weight(1f)
            ) {
                PrevTransportIcon()
            }

            // 2. PLAY/PAUSE (Wider combined button with glowing orange LED when playing)
            TransportButtonWithLabel(
                label = "PLAY/PAUSE",
                labelColor = labelColor,
                isActive = isPlaying,
                highContrastLed = highContrastLed,
                hapticsEnabled = hapticsEnabled,
                onClick = onPlayPauseClick,
                testTagName = "transport_btn_play_pause",
                modifier = Modifier.weight(2.15f)
            ) {
                PlayPauseTransportIcon(isPlaying = isPlaying)
            }

            // 3. NEXT
            TransportButtonWithLabel(
                label = "NEXT",
                labelColor = labelColor,
                isActive = false,
                highContrastLed = highContrastLed,
                hapticsEnabled = hapticsEnabled,
                onClick = onNextClick,
                testTagName = "transport_btn_next",
                modifier = Modifier.weight(1f)
            ) {
                NextTransportIcon()
            }

            // 4. REPEAT
            TransportButtonWithLabel(
                label = "REPEAT",
                labelColor = labelColor,
                isActive = isRepeatLedLit,
                highContrastLed = highContrastLed,
                hapticsEnabled = hapticsEnabled,
                onClick = onRepeatClick,
                testTagName = "transport_btn_repeat",
                modifier = Modifier.weight(1f)
            ) {
                RepeatTransportIcon(isActive = isRepeatLedLit)
            }

            // 5. EQ
            TransportButtonWithLabel(
                label = "EQ",
                labelColor = labelColor,
                isActive = isEqActive,
                highContrastLed = highContrastLed,
                hapticsEnabled = hapticsEnabled,
                onClick = onEqClick,
                testTagName = "transport_btn_eq",
                modifier = Modifier.weight(1f)
            ) {
                EqSlidersTransportIcon(isActive = isEqActive)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        HardwareFaceplateSeam(isLightTheme = isLightTheme)
    }
}

@Composable
private fun TransportButtonWithLabel(
    label: String,
    labelColor: Color,
    isActive: Boolean,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    testTagName: String,
    modifier: Modifier = Modifier,
    iconContent: @Composable () -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MechanicalButton(
            onClick = onClick,
            isActive = isActive,
            showTopLed = true,
            highContrastLed = highContrastLed,
            hapticsEnabled = hapticsEnabled,
            cornerRadius = 10.dp,
            buttonHeight = 50.dp,
            testTagName = testTagName,
            contentDescriptionText = label,
            modifier = Modifier.fillMaxWidth()
        ) {
            iconContent()
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = TabularMonospaceStyle.copy(
                color = labelColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp
            ),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun HardwareFaceplateSeam(isLightTheme: Boolean = false) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        drawLine(
            color = if (isLightTheme) Color(0xFFB8B4AA) else Color(0xFF050505),
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = if (isLightTheme) Color(0xFFF4F2EC) else Color(0xFF222222),
            start = Offset(0f, 1.dp.toPx()),
            end = Offset(size.width, 1.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
    }
}

/**
 * Bottom Technical Telemetry Footer:
 * Bottom-left corner: Actual sample rate (e.g., 44100Hz) in muted Braun orange monospace
 * Bottom-right corner: Actual bitrate (e.g., 320kbps or FLAC) in muted Braun orange monospace
 */
@Composable
private fun TechnicalTelemetryFooter(
    sampleRateText: String,
    bitrateText: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag("telemetry_footer"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = sampleRateText,
            style = TabularMonospaceStyle.copy(
                color = TelemetryOrange,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.5.sp
            ),
            modifier = Modifier.testTag("telemetry_sample_rate")
        )
        Text(
            text = bitrateText,
            style = TabularMonospaceStyle.copy(
                color = TelemetryOrange,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.5.sp
            ),
            modifier = Modifier.testTag("telemetry_bitrate")
        )
    }
}

private fun shareTrackViaAndroidSheet(context: android.content.Context, track: AudioTrack) {
    runCatching {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"
            putExtra(Intent.EXTRA_STREAM, track.uri)
            putExtra(Intent.EXTRA_TITLE, "${track.artist} - ${track.title}")
            putExtra(Intent.EXTRA_SUBJECT, track.title)
            putExtra(Intent.EXTRA_TEXT, "${track.artist} - ${track.title} (${track.album})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "SHARE ${track.title}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
