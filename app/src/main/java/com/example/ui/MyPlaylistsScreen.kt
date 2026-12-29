package com.example.ui

import com.example.BuildConfig

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AlbumArtCacheManager
import com.example.audio.AudioTrack
import com.example.audio.CustomPlaylist
import com.example.audio.LibraryDrillDown
import com.example.audio.PlayerUiState
import com.example.audio.rememberLazyAlbumArt
import com.example.ui.components.CornerRivet
import com.example.ui.components.CreateOrRenamePlaylistPopupDialog
import com.example.ui.components.LedIndicatorDot
import com.example.ui.components.VerticalThreeDotsHardwareIcon
import com.example.ui.components.carbonWeaveBackground
import com.example.ui.components.createCachedImageBitmap
import com.example.ui.components.formatDurationMmSs
import com.example.ui.theme.DarkVinylColors
import com.example.ui.theme.LocalVinylColors
import com.example.ui.theme.TabularMonospaceStyle
import com.example.ui.theme.VinylColorPalette
import kotlin.math.roundToInt

/**
 * Dedicated `MY PLAYLISTS` Screen & Playlist Detail View matching the hardware reference mockup:
 * - Top Bar: Mechanical `<- BACK` button (left), centered `MY PLAYLISTS` title, and compact `+ NEW`
 *   mechanical button with orange LED (top-right). No large bottom `+ CREATE NEW PLAYLIST` card button.
 * - Playlist Cards: Riveted metallic-matte hardware cards displaying cover thumbnail/icon, playlist title,
 *   track count & creation date (`X SONGS • CREATED ...`), a quick `PLAY/PAUSE` button, and a `DELETE`
 *   (trash) button (plus rename/options for `FAVORITES`).
 * - Playlist Detail View: Tapping a playlist card opens its track list in order with an option to remove
 *   tracks from that playlist (reference-only removal) and scoped ExoPlayer playback (`PLAYLIST:<id>`).
 */
@Composable
fun MyPlaylistsScreen(
    uiState: PlayerUiState,
    playlistsListState: LazyListState = rememberLazyListState(),
    drillDownListState: LazyListState = rememberLazyListState(),
    onBackToPlayer: () -> Unit,
    onOpenPlaylistDetail: (CustomPlaylist) -> Unit,
    onExitPlaylistDetail: () -> Unit,
    onPlayOrTogglePlaylist: (CustomPlaylist) -> Unit,
    onPlayTrackInPlaylist: (AudioTrack, List<AudioTrack>, String) -> Unit,
    onRemoveTrackFromPlaylist: (String, AudioTrack) -> Unit,
    onOpenCreatePlaylistDialog: () -> Unit,
    onDismissCreatePlaylistDialog: () -> Unit,
    onCreateNewPlaylist: (String) -> Unit,
    onOpenRenamePlaylistDialog: (String) -> Unit,
    onDismissRenamePlaylistDialog: () -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeDrillDown: LibraryDrillDown? = uiState.activeDrillDown
    val isDetailViewOpen = activeDrillDown != null && activeDrillDown.playlistId != null

    val handleBack = {
        if (isDetailViewOpen) {
            onExitPlaylistDetail()
        } else {
            onBackToPlayer()
        }
    }

    BackHandler(onBack = handleBack)

    val entryAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entryAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
        )
    }

    val colors = LocalVinylColors.current
    val headerTextColor = colors.textPrimary
    val tracksById = remember(uiState.allTracks) {
        uiState.allTracks.associateBy { it.id }
    }
    val tracksByUri = remember(uiState.allTracks) {
        uiState.allTracks.associateBy { it.uri.toString() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .carbonWeaveBackground(isLightTheme = colors.isLight)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("my_playlists_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .graphicsLayer {
                    alpha = entryAlpha.value
                },
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. TOP HEADER BAR: `<- BACK` (left), centered `MY PLAYLISTS` (or playlist detail title), `+ NEW` with LED (right)
            MyPlaylistsTopBar(
                title = if (isDetailViewOpen) activeDrillDown?.title ?: "PLAYLIST" else "MY PLAYLISTS",
                headerTextColor = headerTextColor,
                highContrastLed = uiState.highContrastLeds,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onBackClick = handleBack,
                onNewClick = onOpenCreatePlaylistDialog
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 2. MAIN CONTENT: Playlist Cards List OR Playlist Detail Track List
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (isDetailViewOpen && activeDrillDown != null) {
                    val playlistId = activeDrillDown.playlistId ?: ""
                    val playlistTracks = activeDrillDown.tracks
                    val queueContext = "PLAYLIST:$playlistId"

                    if (playlistTracks.isEmpty()) {
                        EmptyPlaylistDetailPlaceholder(
                            playlistTitle = activeDrillDown.title,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            state = drillDownListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("playlist_detail_tracks_list"),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            itemsIndexed(
                                items = playlistTracks,
                                key = { index, track -> "pl_track_${playlistId}_${track.id}_$index" },
                                contentType = { _, _ -> "playlist_track_row" }
                            ) { index, track ->
                                val isCurrentTrack = track.id == uiState.currentTrack?.id
                                val isTrackPlaying = uiState.isPlaying && isCurrentTrack
                                PlaylistDetailTrackCard(
                                    orderNumber = index + 1,
                                    track = track,
                                    isCurrentTrack = isCurrentTrack,
                                    isPlaying = isTrackPlaying,
                                    highContrastLed = uiState.highContrastLeds,
                                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                                    onPlayClick = {
                                        onPlayTrackInPlaylist(track, playlistTracks, queueContext)
                                    },
                                    onRemoveFromPlaylistClick = {
                                        onRemoveTrackFromPlaylist(playlistId, track)
                                    }
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = playlistsListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("my_playlists_list"),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(
                            items = uiState.playlists,
                            key = { it.id },
                            contentType = { "playlist_card" }
                        ) { playlist ->
                            // Resolve the first track of the playlist for cover thumbnail lookup
                            val firstTrack = remember(playlist, tracksById, tracksByUri) {
                                val firstId = playlist.trackIds.firstOrNull()
                                val firstUri = playlist.trackUriStrings.firstOrNull()
                                (if (firstId != null) tracksById[firstId] else null)
                                    ?: (if (!firstUri.isNullOrBlank()) tracksByUri[firstUri] else null)
                            }
                            val resolvedTrackCount = remember(playlist, tracksById, tracksByUri) {
                                val count = maxOf(playlist.trackIds.size, playlist.trackUriStrings.size)
                                if (uiState.allTracks.isEmpty()) {
                                    count
                                } else {
                                    var matched = 0
                                    val seen = HashSet<Long>()
                                    for (i in 0 until count) {
                                        val idC = playlist.trackIds.getOrNull(i)
                                        val uriC = playlist.trackUriStrings.getOrNull(i)
                                        val t = (if (idC != null) tracksById[idC] else null)
                                            ?: (if (!uriC.isNullOrBlank()) tracksByUri[uriC] else null)
                                        if (t != null && seen.add(t.id)) {
                                            matched++
                                        }
                                    }
                                    matched
                                }
                            }
                            val playlistContext = "PLAYLIST:${playlist.id}"
                            val isThisPlaylistActive = uiState.activeQueueContext == playlistContext
                            val isThisPlaylistPlaying = isThisPlaylistActive && uiState.isPlaying
                            val isLeftLedLit = isThisPlaylistActive || resolvedTrackCount > 0

                            RivetedPlaylistHardwareCard(
                                playlist = playlist,
                                songCount = resolvedTrackCount,
                                firstTrack = firstTrack,
                                isLedLit = isLeftLedLit,
                                isPlaying = isThisPlaylistPlaying,
                                highContrastLed = uiState.highContrastLeds,
                                hapticsEnabled = uiState.hapticFeedbackEnabled,
                                onCardClick = { onOpenPlaylistDetail(playlist) },
                                onPlayPauseClick = { onPlayOrTogglePlaylist(playlist) },
                                onSecondaryActionClick = {
                                    if (playlist.isFavorites) {
                                        onOpenRenamePlaylistDialog(playlist.id)
                                    } else {
                                        onDeletePlaylist(playlist.id)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 3. BOTTOM TECHNICAL TELEMETRY FOOTER (AUDIO: DIRECT left, BUILD 5 right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("playlists_telemetry_footer"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AUDIO: DIRECT",
                    style = TabularMonospaceStyle.copy(
                        color = colors.accentText,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.6.sp
                    )
                )
                Text(
                    text = "BUILD ${BuildConfig.VERSION_NAME.removeSuffix(".0")}",
                    style = TabularMonospaceStyle.copy(
                        color = colors.accentText,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.6.sp
                    )
                )
            }
        }

        // OVERLAY DIALOGS: Create New Playlist (`+ NEW`) or Rename/Options (`FAVORITES`)
        if (uiState.isCreatePlaylistDialogVisible) {
            CreateOrRenamePlaylistPopupDialog(
                isRenameMode = false,
                initialName = "",
                isFavoritesPlaylist = false,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onConfirmName = onCreateNewPlaylist,
                onDismiss = onDismissCreatePlaylistDialog
            )
        }

        val renamingPlaylist = uiState.renamingPlaylistId?.let { targetId ->
            uiState.playlists.find { it.id == targetId }
        }
        if (renamingPlaylist != null) {
            CreateOrRenamePlaylistPopupDialog(
                isRenameMode = true,
                initialName = renamingPlaylist.title,
                isFavoritesPlaylist = renamingPlaylist.isFavorites,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onConfirmName = { newTitle ->
                    onRenamePlaylist(renamingPlaylist.id, newTitle)
                },
                onClearTracks = {
                    onDeletePlaylist(renamingPlaylist.id)
                },
                onDismiss = onDismissRenamePlaylistDialog
            )
        }
    }
}

/**
 * Top Header Bar matching the attached `MY PLAYLISTS` mockup:
 * - Left: Mechanical `<- BACK` button with left arrow and `BACK` label inside the button cap.
 * - Center: `MY PLAYLISTS` title.
 * - Right: Compact `+ NEW` mechanical button with a glowing orange LED dot centered above it.
 */
@Composable
private fun MyPlaylistsTopBar(
    title: String,
    headerTextColor: Color,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onBackClick: () -> Unit,
    onNewClick: () -> Unit
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val backInteraction = remember { MutableInteractionSource() }
    val isBackPressed by backInteraction.collectIsPressedAsState()
    val backScale by animateFloatAsState(
        targetValue = if (isBackPressed) 0.96f else 1f,
        animationSpec = tween(60),
        label = "playlistsBackScale"
    )

    val newInteraction = remember { MutableInteractionSource() }
    val isNewPressed by newInteraction.collectIsPressedAsState()
    val newScale by animateFloatAsState(
        targetValue = if (isNewPressed) 0.96f else 1f,
        animationSpec = tween(60),
        label = "playlistsNewScale"
    )
    val buttonInk = if (colors.isLight) colors.textPrimary else Color(0xFFB8B8B8)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp)
    ) {
        // Left `<- BACK` mechanical button
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(width = 88.dp, height = 38.dp)
                .scale(backScale)
                .testTag("playlists_back_button")
                .semantics {
                    role = Role.Button
                    contentDescription = "Back"
                }
                .drawBehind {
                    drawHardwarePillButtonBackground(isPressed = isBackPressed, colors = colors)
                }
                .pointerInput(hapticsEnabled, onBackClick) {
                    detectTapGestures(
                        onPress = { offset ->
                            val press = androidx.compose.foundation.interaction.PressInteraction.Press(offset)
                            backInteraction.emit(press)
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            if (tryAwaitRelease()) {
                                backInteraction.emit(
                                    androidx.compose.foundation.interaction.PressInteraction.Release(press)
                                )
                            } else {
                                backInteraction.emit(
                                    androidx.compose.foundation.interaction.PressInteraction.Cancel(press)
                                )
                            }
                        },
                        onTap = { onBackClick() }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Canvas(modifier = Modifier.size(14.dp)) {
                    val cy = size.height / 2f
                    val w = size.width
                    val strokeW = 1.8.dp.toPx()
                    drawLine(
                        color = buttonInk,
                        start = Offset(w * 0.16f, cy),
                        end = Offset(w * 0.88f, cy),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = buttonInk,
                        start = Offset(w * 0.16f, cy),
                        end = Offset(w * 0.48f, cy - size.height * 0.30f),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = buttonInk,
                        start = Offset(w * 0.16f, cy),
                        end = Offset(w * 0.48f, cy + size.height * 0.30f),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }
                Text(
                    text = "BACK",
                    style = TabularMonospaceStyle.copy(
                        color = buttonInk,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8.sp
                    )
                )
            }
        }

        // Centered `MY PLAYLISTS` title
        Text(
            text = title,
            style = TabularMonospaceStyle.copy(
                color = headerTextColor,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 92.dp, end = 92.dp, bottom = 5.dp)
                .testTag("my_playlists_header_title")
        )

        // Top-Right `+ NEW` mechanical button with glowing orange LED dot above
        Column(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LedIndicatorDot(
                isActive = true,
                highContrast = highContrastLed,
                dotSize = 5.dp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .size(width = 82.dp, height = 38.dp)
                    .scale(newScale)
                    .testTag("btn_new_playlist")
                    .semantics {
                        role = Role.Button
                        contentDescription = "New playlist"
                    }
                    .drawBehind {
                        drawHardwarePillButtonBackground(isPressed = isNewPressed, colors = colors)
                    }
                    .pointerInput(hapticsEnabled, onNewClick) {
                        detectTapGestures(
                            onPress = { offset ->
                                val press = androidx.compose.foundation.interaction.PressInteraction.Press(offset)
                                newInteraction.emit(press)
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (tryAwaitRelease()) {
                                    newInteraction.emit(
                                        androidx.compose.foundation.interaction.PressInteraction.Release(press)
                                    )
                                } else {
                                    newInteraction.emit(
                                        androidx.compose.foundation.interaction.PressInteraction.Cancel(press)
                                    )
                                }
                            },
                            onTap = { onNewClick() }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+ NEW",
                    style = TabularMonospaceStyle.copy(
                        color = buttonInk,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8.sp
                    )
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHardwarePillButtonBackground(
    isPressed: Boolean,
    colors: VinylColorPalette = DarkVinylColors
) {
    val outerR = CornerRadius(10.dp.toPx())
    val innerR = CornerRadius(8.5.dp.toPx())
    drawRoundRect(
        color = if (colors.isLight) Color(0xFFA8A298) else Color(0xFF0A0A0A),
        size = size,
        cornerRadius = outerR
    )
    val pad = 1.5.dp.toPx()
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (colors.isLight) {
                if (isPressed) {
                    listOf(colors.capPressedTop, colors.capPressedBottom)
                } else {
                    listOf(colors.capTop, colors.capMid, colors.capBottom)
                }
            } else {
                if (isPressed) {
                    listOf(Color(0xFF1D1D1D), Color(0xFF151515))
                } else {
                    listOf(Color(0xFF2D2D2D), Color(0xFF1C1C1C), Color(0xFF141414))
                }
            }
        ),
        topLeft = Offset(pad, pad),
        size = Size(size.width - pad * 2, size.height - pad * 2),
        cornerRadius = innerR
    )
    drawRoundRect(
        color = if (colors.isLight) colors.panelBorder else Color(0xFF3E3E3E),
        topLeft = Offset(pad, pad),
        size = Size(size.width - pad * 2, size.height - pad * 2),
        cornerRadius = innerR,
        style = Stroke(width = 1.1.dp.toPx())
    )
}

/**
 * Riveted metallic-matte hardware playlist card matching the attached mockup:
 * - Outer metallic chassis with double recessed border and 4 corner rivets.
 * - Far-left glowing orange LED indicator dot.
 * - Square recessed thumbnail frame (dual vinyl discs for `FAVORITES`, embedded album cover with
 *   peeking vinyl disc for playlists with track art, or `≡♪` playlist notes icon when empty/no art).
 * - Center column: Bold off-white Playlist Title + `<COUNT> SONGS • CREATED <DATE>` in muted gray.
 * - Right controls: Tactile mechanical `PLAY/PAUSE` (`▶||`) button and `DELETE` (`🗑️` trash) button
 *   (or `⋮` options button for `FAVORITES`).
 */
@Composable
private fun RivetedPlaylistHardwareCard(
    playlist: CustomPlaylist,
    songCount: Int,
    firstTrack: AudioTrack?,
    isLedLit: Boolean,
    isPlaying: Boolean,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onCardClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onSecondaryActionClick: () -> Unit
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val secondaryIconTint = if (colors.isLight) colors.textSecondary else Color(0xFFB5B5B5)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(98.dp)
            .shadow(elevation = if (colors.isLight) 4.dp else 8.dp, shape = RoundedCornerShape(12.dp), ambientColor = colors.panelDropShadow, spotColor = colors.panelDropShadow)
            .clip(RoundedCornerShape(12.dp))
            .drawWithCache {
                val wPx = size.width.roundToInt().coerceAtLeast(2)
                val hPx = size.height.roundToInt().coerceAtLeast(2)
                val chassisColors = if (colors.isLight) {
                    listOf(Color(0xFFE3E0D8), Color(0xFFD6D2CA), Color(0xFFC8C3B9))
                } else {
                    listOf(Color(0xFF323232), Color(0xFF202020), Color(0xFF171717))
                }
                val outerStroke = if (colors.isLight) colors.panelTopHighlight else Color(0xFF474747)
                val innerColors = if (colors.isLight) {
                    listOf(colors.panelTop, colors.panelMid, colors.panelBottom)
                } else {
                    listOf(Color(0xFF252525), Color(0xFF1B1B1B), Color(0xFF151515))
                }
                val innerDarkStroke = if (colors.isLight) Color(0xFFA8A298) else Color(0xFF0B0B0B)
                val innerLightStroke = if (colors.isLight) colors.panelTopHighlight else Color(0xFF3A3A3A)
                val tabFill = if (colors.isLight) Color(0xFFD4D0C7) else Color(0xFF232323)
                val tabStroke = if (colors.isLight) Color(0xFFA59F95) else Color(0xFF0B0B0B)
                val tabInnerStroke = if (colors.isLight) Color(0xFFF2EFE9) else Color(0xFF363636)
                val cardBitmap = createCachedImageBitmap(
                    widthPx = wPx,
                    heightPx = hPx,
                    density = Density(density, fontScale)
                ) {
                    val outerCr = CornerRadius(12.dp.toPx())
                    val innerCr = CornerRadius(9.dp.toPx())

                    // Outer metallic chassis
                    drawRoundRect(
                        brush = Brush.verticalGradient(colors = chassisColors),
                        size = size,
                        cornerRadius = outerCr
                    )
                    drawRoundRect(
                        color = outerStroke,
                        topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                        size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                        cornerRadius = outerCr,
                        style = Stroke(width = 1.2.dp.toPx())
                    )

                    // Inner recessed faceplate seam with sculpted corner rivet tabs
                    val inset = 6.5.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(colors = innerColors),
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = innerCr
                    )
                    drawRoundRect(
                        color = innerDarkStroke,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = innerCr,
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                    drawRoundRect(
                        color = innerLightStroke,
                        topLeft = Offset(inset + 1.2.dp.toPx(), inset + 1.2.dp.toPx()),
                        size = Size(
                            size.width - (inset + 1.2.dp.toPx()) * 2,
                            size.height - (inset + 1.2.dp.toPx()) * 2
                        ),
                        cornerRadius = innerCr,
                        style = Stroke(width = 0.9.dp.toPx())
                    )

                    // Corner rivet mounting tabs matching the hardware chassis in the mockup
                    val tabRadius = 11.dp.toPx()
                    val corners = listOf(
                        Offset(12.dp.toPx(), 11.dp.toPx()),
                        Offset(size.width - 12.dp.toPx(), 11.dp.toPx()),
                        Offset(12.dp.toPx(), size.height - 11.dp.toPx()),
                        Offset(size.width - 12.dp.toPx(), size.height - 11.dp.toPx())
                    )
                    corners.forEach { c ->
                        drawCircle(
                            color = tabFill,
                            radius = tabRadius,
                            center = c
                        )
                        drawCircle(
                            color = tabStroke,
                            radius = tabRadius,
                            center = c,
                            style = Stroke(width = 1.1.dp.toPx())
                        )
                        drawCircle(
                            color = tabInnerStroke,
                            radius = tabRadius - 1.1.dp.toPx(),
                            center = c,
                            style = Stroke(width = 0.7.dp.toPx())
                        )
                    }
                }
                onDrawBehind {
                    drawImage(cardBitmap)
                }
            }
            .clickable {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onCardClick()
            }
            .testTag("playlist_card_${playlist.id}")
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        // 4 Metallic Corner Rivets
        CornerRivet(modifier = Modifier.align(Alignment.TopStart))
        CornerRivet(modifier = Modifier.align(Alignment.TopEnd))
        CornerRivet(modifier = Modifier.align(Alignment.BottomStart))
        CornerRivet(modifier = Modifier.align(Alignment.BottomEnd))

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Far-left glowing orange LED indicator dot
            LedIndicatorDot(
                isActive = isLedLit,
                highContrast = highContrastLed,
                dotSize = 6.dp
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Square recessed hardware thumbnail box (62.dp x 62.dp)
            PlaylistHardwareThumbnailBox(
                isFavorites = playlist.isFavorites,
                firstTrack = firstTrack,
                modifier = Modifier.size(62.dp)
            )

            Spacer(modifier = Modifier.width(14.dp))

            // Center Metadata Column: Title + "<X> SONGS • CREATED <DATE>"
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = playlist.title,
                    style = TabularMonospaceStyle.copy(
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("playlist_title_${playlist.id}")
                )
                Spacer(modifier = Modifier.height(5.dp))
                val songsWord = if (songCount == 1) "1 SONG" else "$songCount SONGS"
                Text(
                    text = "$songsWord • CREATED ${playlist.createdDateLabel}",
                    style = TabularMonospaceStyle.copy(
                        color = if (colors.isLight) colors.textSecondary else Color(0xFF9E9E9E),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("playlist_subtitle_${playlist.id}")
                )
            }

            // Right Action Buttons: Quick PLAY/PAUSE + DELETE (or ⋮ for FAVORITES)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Quick PLAY/PAUSE button
                CompactPlaylistActionButton(
                    onClick = onPlayPauseClick,
                    hapticsEnabled = hapticsEnabled,
                    isHighlighted = isPlaying,
                    width = 42.dp,
                    height = 36.dp,
                    testTagName = "btn_play_playlist_${playlist.id}",
                    contentDescriptionText = "Play or pause ${playlist.title}"
                ) {
                    MiniPlayPauseHardwareIcon(isPlaying = isPlaying)
                }

                // Secondary action: ⋮ options for FAVORITES, or Trash/Delete button for custom playlists
                if (playlist.isFavorites) {
                    Box(
                        modifier = Modifier
                            .size(width = 32.dp, height = 36.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .clickable {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSecondaryActionClick()
                            }
                            .testTag("btn_options_playlist_${playlist.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        VerticalThreeDotsHardwareIcon(tint = secondaryIconTint)
                    }
                } else {
                    CompactPlaylistActionButton(
                        onClick = onSecondaryActionClick,
                        hapticsEnabled = hapticsEnabled,
                        isHighlighted = false,
                        width = 40.dp,
                        height = 36.dp,
                        testTagName = "btn_delete_playlist_${playlist.id}",
                        contentDescriptionText = "Delete ${playlist.title}"
                    ) {
                        MiniTrashCanHardwareIcon(tint = secondaryIconTint)
                    }
                }
            }
        }
    }
}

/**
 * Square recessed metallic thumbnail container on each playlist card:
 * - For `FAVORITES`: draws two overlapping brushed-metal vinyl discs (matching card 1 in the mockup).
 * - When `firstTrack` has embedded artwork: displays the downsampled `150x150px` album cover with a
 *   subtle vinyl disc peeking from the right side (matching card 2 / card 4 in the mockup).
 * - When empty or no embedded art: draws the crisp `≡♪` playlist bars + eighth-note icon (matching card 3).
 */
@Composable
private fun PlaylistHardwareThumbnailBox(
    isFavorites: Boolean,
    firstTrack: AudioTrack?,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val lazyArtBitmap by rememberLazyAlbumArt(
        song = firstTrack,
        maxDimensionPx = AlbumArtCacheManager.LIST_THUMBNAIL_MAX_PX,
        enabled = !isFavorites && firstTrack != null && !firstTrack.isReferenceSynth
    )
    val artBitmap = lazyArtBitmap

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .drawBehind {
                val outerR = CornerRadius(9.dp.toPx())
                val innerR = CornerRadius(7.dp.toPx())
                drawRoundRect(
                    color = if (colors.isLight) colors.wellFill else Color(0xFF0E0E0E),
                    size = size,
                    cornerRadius = outerR
                )
                drawRoundRect(
                    color = if (colors.isLight) colors.panelBorder else Color(0xFF3E3E3E),
                    size = size,
                    cornerRadius = outerR,
                    style = Stroke(width = 1.2.dp.toPx())
                )
                val pad = 2.5.dp.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = if (colors.isLight) {
                            listOf(Color(0xFFC9C4BA), Color(0xFFBCB7AD))
                        } else {
                            listOf(Color(0xFF2B2B2B), Color(0xFF1D1D1D))
                        }
                    ),
                    topLeft = Offset(pad, pad),
                    size = Size(size.width - pad * 2, size.height - pad * 2),
                    cornerRadius = innerR
                )
            }
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            isFavorites -> {
                // Dual overlapping mini vinyl discs icon (exact match for FAVORITES card in mockup)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension * 0.33f
                    val lowerCenter = Offset(size.width * 0.58f, size.height * 0.60f)
                    val upperCenter = Offset(size.width * 0.42f, size.height * 0.40f)

                    drawMiniMetallicDisc(center = lowerCenter, radius = r)
                    drawMiniMetallicDisc(center = upperCenter, radius = r)
                }
            }
            artBitmap != null -> {
                // Embedded album cover on left + peeking vinyl disc on right
                Box(modifier = Modifier.fillMaxSize()) {
                    Canvas(
                        modifier = Modifier
                            .size(38.dp)
                            .align(Alignment.CenterEnd)
                    ) {
                        drawMiniMetallicDisc(
                            center = Offset(size.width * 0.48f, size.height / 2f),
                            radius = size.minDimension * 0.46f
                        )
                    }
                    Image(
                        bitmap = artBitmap,
                        contentDescription = firstTrack?.album ?: "Playlist cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .align(Alignment.CenterStart)
                            .clip(RoundedCornerShape(5.dp))
                    )
                }
            }
            else -> {
                // Crisp `≡♪` playlist bars + eighth-note icon (exact match for CHILL & ACOUSTIC card in mockup)
                Canvas(modifier = Modifier.size(32.dp)) {
                    val w = size.width
                    val h = size.height
                    val tint = if (colors.isLight) colors.textSecondary else Color(0xFF9E9E9E)
                    val barStroke = 2.6.dp.toPx()

                    // 3 horizontal bars on left
                    drawLine(
                        color = tint,
                        start = Offset(w * 0.08f, h * 0.30f),
                        end = Offset(w * 0.52f, h * 0.30f),
                        strokeWidth = barStroke,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = tint,
                        start = Offset(w * 0.08f, h * 0.50f),
                        end = Offset(w * 0.52f, h * 0.50f),
                        strokeWidth = barStroke,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = tint,
                        start = Offset(w * 0.08f, h * 0.70f),
                        end = Offset(w * 0.40f, h * 0.70f),
                        strokeWidth = barStroke,
                        cap = StrokeCap.Round
                    )

                    // Eighth note on right
                    val stemX = w * 0.70f
                    val stemTop = h * 0.20f
                    val stemBottom = h * 0.74f
                    drawLine(
                        color = tint,
                        start = Offset(stemX, stemTop),
                        end = Offset(stemX, stemBottom),
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    val flagPath = Path().apply {
                        moveTo(stemX, stemTop)
                        lineTo(w * 0.92f, stemTop + h * 0.14f)
                        lineTo(w * 0.92f, stemTop + h * 0.25f)
                        lineTo(stemX, stemTop + h * 0.12f)
                        close()
                    }
                    drawPath(flagPath, color = tint)
                    drawOval(
                        color = tint,
                        topLeft = Offset(stemX - 7.dp.toPx(), stemBottom - 3.5.dp.toPx()),
                        size = Size(8.5.dp.toPx(), 6.5.dp.toPx())
                    )
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMiniMetallicDisc(
    center: Offset,
    radius: Float
) {
    // Drop shadow
    drawCircle(
        color = Color.Black.copy(alpha = 0.65f),
        radius = radius * 1.05f,
        center = Offset(center.x + 1.dp.toPx(), center.y + 1.2.dp.toPx())
    )
    // Metallic disc body with radial sheen
    drawCircle(
        brush = Brush.sweepGradient(
            colors = listOf(
                Color(0xFF383838),
                Color(0xFF7A7A7A),
                Color(0xFF303030),
                Color(0xFF858585),
                Color(0xFF383838)
            ),
            center = center
        ),
        radius = radius,
        center = center
    )
    drawCircle(
        color = Color(0xFF1A1A1A),
        radius = radius,
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )
    // Grooves
    drawCircle(
        color = Color.Black.copy(alpha = 0.35f),
        radius = radius * 0.72f,
        center = center,
        style = Stroke(width = 0.7.dp.toPx())
    )
    // Center label & spindle hole
    drawCircle(
        color = Color(0xFF222222),
        radius = radius * 0.34f,
        center = center
    )
    drawCircle(
        color = Color(0xFFB0B0B0),
        radius = radius * 0.14f,
        center = center
    )
}

@Composable
private fun CompactPlaylistActionButton(
    onClick: () -> Unit,
    hapticsEnabled: Boolean,
    isHighlighted: Boolean,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    testTagName: String,
    contentDescriptionText: String,
    content: @Composable () -> Unit
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = tween(60),
        label = "playlistActionScale"
    )

    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .scale(scale)
            .testTag(testTagName)
            .semantics {
                role = Role.Button
                contentDescription = contentDescriptionText
            }
            .drawBehind {
                val outerR = CornerRadius(8.dp.toPx())
                val innerR = CornerRadius(6.5.dp.toPx())
                drawRoundRect(
                    color = if (colors.isLight) Color(0xFFA8A298) else Color(0xFF0B0B0B),
                    size = size,
                    cornerRadius = outerR
                )
                val pad = 1.4.dp.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = if (colors.isLight) {
                            if (isPressed) {
                                listOf(colors.capPressedTop, colors.capPressedBottom)
                            } else {
                                listOf(colors.capTop, colors.capMid, colors.capBottom)
                            }
                        } else {
                            if (isPressed) {
                                listOf(Color(0xFF1C1C1C), Color(0xFF141414))
                            } else {
                                listOf(Color(0xFF333333), Color(0xFF212121), Color(0xFF181818))
                            }
                        }
                    ),
                    topLeft = Offset(pad, pad),
                    size = Size(size.width - pad * 2, size.height - pad * 2),
                    cornerRadius = innerR
                )
                drawRoundRect(
                    color = if (isHighlighted) {
                        colors.accentText.copy(alpha = 0.85f)
                    } else if (colors.isLight) {
                        Color(0xFF9C968C)
                    } else {
                        Color(0xFF444444)
                    },
                    topLeft = Offset(pad, pad),
                    size = Size(size.width - pad * 2, size.height - pad * 2),
                    cornerRadius = innerR,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            .pointerInput(hapticsEnabled, onClick) {
                detectTapGestures(
                    onPress = { offset ->
                        val press = androidx.compose.foundation.interaction.PressInteraction.Press(offset)
                        interactionSource.emit(press)
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        if (tryAwaitRelease()) {
                            interactionSource.emit(
                                androidx.compose.foundation.interaction.PressInteraction.Release(press)
                            )
                        } else {
                            interactionSource.emit(
                                androidx.compose.foundation.interaction.PressInteraction.Cancel(press)
                            )
                        }
                    },
                    onTap = { onClick() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun MiniPlayPauseHardwareIcon(isPlaying: Boolean) {
    val colors = LocalVinylColors.current
    val tint = if (isPlaying) colors.accentText else if (colors.isLight) colors.textPrimary else Color(0xFFB5B5B5)
    Canvas(modifier = Modifier.size(width = 20.dp, height = 13.dp)) {
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val iconH = h * 0.78f

        val playTri = Path().apply {
            moveTo(w * 0.08f, cy - iconH / 2f)
            lineTo(w * 0.46f, cy)
            lineTo(w * 0.08f, cy + iconH / 2f)
            close()
        }
        drawPath(playTri, color = tint)

        val barW = 2.2.dp.toPx()
        val barTop = cy - iconH / 2f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.58f, barTop),
            size = Size(barW, iconH),
            cornerRadius = CornerRadius(0.8.dp.toPx())
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.78f, barTop),
            size = Size(barW, iconH),
            cornerRadius = CornerRadius(0.8.dp.toPx())
        )
    }
}

@Composable
private fun MiniTrashCanHardwareIcon(tint: Color) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val w = size.width
        val h = size.height
        val strokeW = 1.4.dp.toPx()

        // Top lid bar
        drawLine(
            color = tint,
            start = Offset(w * 0.18f, h * 0.24f),
            end = Offset(w * 0.82f, h * 0.24f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
        // Handle on top of lid
        drawLine(
            color = tint,
            start = Offset(w * 0.38f, h * 0.14f),
            end = Offset(w * 0.62f, h * 0.14f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
        // Bin body outline
        val bodyPath = Path().apply {
            moveTo(w * 0.25f, h * 0.28f)
            lineTo(w * 0.30f, h * 0.86f)
            lineTo(w * 0.70f, h * 0.86f)
            lineTo(w * 0.75f, h * 0.28f)
        }
        drawPath(
            path = bodyPath,
            color = tint,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Vertical ribs inside bin
        drawLine(
            color = tint,
            start = Offset(w * 0.42f, h * 0.40f),
            end = Offset(w * 0.43f, h * 0.74f),
            strokeWidth = 1.1.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.58f, h * 0.40f),
            end = Offset(w * 0.57f, h * 0.74f),
            strokeWidth = 1.1.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Track row inside the Playlist Detail View:
 * - Displays track order number, downsampled 150x150px embedded album art thumbnail,
 *   title, artist/duration/format badge, glowing orange LED if playing, and a tactile
 *   `REMOVE` (trash) button that removes only the track reference from the playlist.
 */
@Composable
private fun PlaylistDetailTrackCard(
    orderNumber: Int,
    track: AudioTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onPlayClick: () -> Unit,
    onRemoveFromPlaylistClick: () -> Unit
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val lazyArtBitmap by rememberLazyAlbumArt(
        song = track,
        maxDimensionPx = AlbumArtCacheManager.LIST_THUMBNAIL_MAX_PX,
        enabled = !track.isReferenceSynth
    )
    val artBitmap = lazyArtBitmap

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(10.dp))
            .drawBehind {
                val cr = CornerRadius(10.dp.toPx())
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = if (colors.isLight) {
                            if (isCurrentTrack) {
                                listOf(colors.rowSurfaceActiveTop, colors.rowSurfaceActiveBottom)
                            } else {
                                listOf(colors.rowSurfaceTop, colors.rowSurfaceBottom)
                            }
                        } else {
                            if (isCurrentTrack) {
                                listOf(Color(0xFF2B231D), Color(0xFF1B1714))
                            } else {
                                listOf(Color(0xFF242424), Color(0xFF171717))
                            }
                        }
                    ),
                    size = size,
                    cornerRadius = cr
                )
                drawRoundRect(
                    color = if (isCurrentTrack) colors.accentText else if (colors.isLight) colors.panelBorder else Color(0xFF383838),
                    size = size,
                    cornerRadius = cr,
                    style = Stroke(width = if (isCurrentTrack) 1.4.dp.toPx() else 1.dp.toPx())
                )
            }
            .clickable {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onPlayClick()
            }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("playlist_detail_track_${track.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LedIndicatorDot(
            isActive = isCurrentTrack,
            highContrast = highContrastLed,
            dotSize = 5.dp
        )

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = String.format(java.util.Locale.US, "%02d", orderNumber),
            style = TabularMonospaceStyle.copy(
                color = if (isCurrentTrack) colors.accentText else colors.textSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        )

        Spacer(modifier = Modifier.width(10.dp))

        // Embedded track artwork thumbnail (150x150px downsampled)
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (colors.isLight) colors.wellFill else Color(0xFF121212)),
            contentAlignment = Alignment.Center
        ) {
            if (artBitmap != null) {
                Image(
                    bitmap = artBitmap,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Canvas(modifier = Modifier.size(28.dp)) {
                    drawMiniMetallicDisc(
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.45f
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = track.title,
                style = TabularMonospaceStyle.copy(
                    color = if (isCurrentTrack) colors.accentText else colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "${track.artist} • ${formatDurationMmSs(track.durationMs)} • ${track.shortFormatLabel}",
                style = TabularMonospaceStyle.copy(
                    color = if (isPlaying) colors.accentText.copy(alpha = 0.9f) else colors.textSecondary,
                    fontSize = 10.5.sp,
                    letterSpacing = 0.4.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Reference-only remove from playlist button (never deletes underlying audio file)
        CompactPlaylistActionButton(
            onClick = onRemoveFromPlaylistClick,
            hapticsEnabled = hapticsEnabled,
            isHighlighted = false,
            width = 36.dp,
            height = 34.dp,
            testTagName = "btn_remove_track_from_playlist_${track.id}",
            contentDescriptionText = "Remove ${track.title} from playlist"
        ) {
            MiniTrashCanHardwareIcon(tint = if (colors.isLight) colors.textSecondary else Color(0xFFB5B5B5))
        }
    }
}

@Composable
private fun EmptyPlaylistDetailPlaceholder(
    playlistTitle: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "NO TRACKS IN $playlistTitle",
            style = TabularMonospaceStyle.copy(
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            ),
            textAlign = TextAlign.Center
        )
        Text(
            text = "OPEN ANY SONG ON THE MAIN PLAYER AND TAP (⋮) → ADD TO PLAYLIST",
            style = TabularMonospaceStyle.copy(
                color = colors.textSecondary,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.6.sp
            ),
            textAlign = TextAlign.Center
        )
    }
}
