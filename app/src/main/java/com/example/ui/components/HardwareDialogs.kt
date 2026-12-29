package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioTrack
import com.example.audio.BrowseCategory
import com.example.audio.RepeatOption
import com.example.ui.theme.TabularMonospaceStyle
import com.example.ui.theme.TelemetryOrange
import com.example.ui.theme.TextMutedGray
import com.example.ui.theme.TextOffWhite
import kotlin.math.roundToInt

/**
 * Reusable matte-black mechanical hardware modal frame with metallic borders and 4 corner rivets.
 * Caches the static modal faceplate and metallic border into an offscreen ImageBitmap once per modal size.
 */
@Composable
fun MechanicalHardwareModalFrame(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    testTagName: String = "mechanical_modal",
    content: @Composable () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val backdropInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .shadow(elevation = 20.dp, shape = RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .drawWithCache {
                    val wPx = size.width.roundToInt().coerceAtLeast(2)
                    val hPx = size.height.roundToInt().coerceAtLeast(2)
                    val cornerPx = 12.dp.toPx()
                    val strokePx = 1.5.dp.toPx()
                    val modalFrameBitmap = createCachedImageBitmap(
                        widthPx = wPx,
                        heightPx = hPx,
                        density = Density(density, fontScale)
                    ) {
                        val cr = CornerRadius(cornerPx, cornerPx)
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFF1E1E1E), Color(0xFF111111), Color(0xFF0C0C0C))
                            ),
                            size = size,
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFF424242), Color(0xFF222222))
                            ),
                            topLeft = Offset(strokePx / 2f, strokePx / 2f),
                            size = Size(
                                (size.width - strokePx).coerceAtLeast(1f),
                                (size.height - strokePx).coerceAtLeast(1f)
                            ),
                            cornerRadius = cr,
                            style = Stroke(width = strokePx)
                        )
                    }
                    onDrawBehind {
                        drawImage(modalFrameBitmap)
                    }
                }
                .clickable(
                    interactionSource = panelInteraction,
                    indication = null,
                    onClick = {}
                )
                .testTag(testTagName)
                .padding(14.dp)
        ) {
            // 4 Metallic Corner Rivets
            CornerRivet(modifier = Modifier.align(Alignment.TopStart))
            CornerRivet(modifier = Modifier.align(Alignment.TopEnd))
            CornerRivet(modifier = Modifier.align(Alignment.BottomStart))
            CornerRivet(modifier = Modifier.align(Alignment.BottomEnd))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = TabularMonospaceStyle.copy(
                        color = TextOffWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    ),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0xFF2A2A2A))
                )
                Spacer(modifier = Modifier.height(14.dp))

                content()
            }
        }
    }
}

/**
 * Repeat Pop-Up Dialog:
 * Centered matte-black mechanical pop-up panel with metallic borders, 4 corner rivets,
 * header REPEAT, and 4 stacked mechanical selector buttons with individual orange LED dots:
 * - REPEAT ALL SONGS
 * - REPEAT SELECTED TRACK
 * - REPEAT ALBUM
 * - DON'T REPEAT
 */
@Composable
fun RepeatPopupDialog(
    selectedOption: RepeatOption,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onSelectOption: (RepeatOption) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    MechanicalHardwareModalFrame(
        title = "REPEAT",
        onDismiss = onDismiss,
        testTagName = "repeat_popup_dialog"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RepeatOption.entries.forEach { option ->
                val isSelected = option == selectedOption
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("repeat_option_${option.name.lowercase()}")
                        .cachedMechanicalCapBackground(
                            isPressed = false,
                            isActive = isSelected,
                            cornerRadius = 7.dp
                        )
                        .clickable {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelectOption(option)
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = option.label,
                        style = TabularMonospaceStyle.copy(
                            color = if (isSelected) TextOffWhite else TextMutedGray,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = 0.8.sp
                        )
                    )
                    LedIndicatorDot(
                        isActive = isSelected,
                        highContrast = highContrastLed,
                        dotSize = 5.dp
                    )
                }
            }
        }
    }
}

enum class TrackMenuOption(val label: String, val testTag: String) {
    ADD_TO_PLAYLIST("ADD TO PLAYLIST", "track_option_add_to_playlist"),
    GO_TO_ARTIST("GO TO THE ARTIST", "track_option_go_to_artist"),
    GO_TO_ALBUM("GO TO THE ALBUM", "track_option_go_to_album"),
    SHARE("SHARE", "track_option_share"),
    DELETE("DELETE", "track_option_delete")
}

/**
 * Track Options Pop-Up Dialog:
 * Centered riveted matte-black metallic framed dialog opened by the right-side three-dot (`⋮`) button,
 * containing 5 stacked mechanical selector buttons:
 * 1. `ADD TO PLAYLIST`
 * 2. `GO TO THE ARTIST`
 * 3. `GO TO THE ALBUM`
 * 4. `SHARE`
 * 5. `DELETE`
 */
@Composable
fun TrackOptionsPopupDialog(
    currentTrack: AudioTrack?,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onSelectOption: (TrackMenuOption) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    MechanicalHardwareModalFrame(
        title = "TRACK OPTIONS",
        onDismiss = onDismiss,
        testTagName = "track_options_popup_dialog"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (currentTrack != null) {
                Text(
                    text = "${currentTrack.artist} • ${currentTrack.title}",
                    style = TabularMonospaceStyle.copy(
                        color = TelemetryOrange,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp)
                        .testTag("track_options_subtitle")
                )
            }

            TrackMenuOption.entries.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag(option.testTag)
                        .cachedMechanicalCapBackground(
                            isPressed = false,
                            isActive = true,
                            cornerRadius = 7.dp
                        )
                        .clickable {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelectOption(option)
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = option.label,
                        style = TabularMonospaceStyle.copy(
                            color = TextOffWhite,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.0.sp
                        )
                    )
                    LedIndicatorDot(
                        isActive = true,
                        highContrast = highContrastLed,
                        dotSize = 5.5.dp
                    )
                }
            }
        }
    }
}

/**
 * ADD TO PLAYLIST Pop-Up Dialog:
 * Riveted matte-black mechanical dialog listing all existing custom playlists
 * (with an orange LED indicator if [currentTrack] is already inside) plus a text field
 * and `+ CREATE` button to create a new playlist and immediately add [currentTrack] to it.
 */
@Composable
fun AddToPlaylistPopupDialog(
    currentTrack: AudioTrack?,
    playlists: List<com.example.audio.CustomPlaylist>,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onToggleTrackInPlaylist: (String) -> Unit,
    onCreatePlaylistAndAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var newPlaylistName by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf("")
    }

    MechanicalHardwareModalFrame(
        title = "ADD TO PLAYLIST",
        onDismiss = onDismiss,
        testTagName = "add_to_playlist_popup_dialog"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (currentTrack != null) {
                Text(
                    text = "${currentTrack.artist} • ${currentTrack.title}",
                    style = TabularMonospaceStyle.copy(
                        color = TelemetryOrange,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Existing custom playlists list with orange LED indicator if currentTrack is already inside
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 210.dp)
                    .testTag("add_to_playlist_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = playlists,
                    key = { it.id },
                    contentType = { "playlist_option_row" }
                ) { playlist ->
                    val isTrackInside = currentTrack != null && playlist.containsTrack(currentTrack)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_to_playlist_item_${playlist.id}")
                            .cachedMechanicalCapBackground(
                                isPressed = false,
                                isActive = isTrackInside,
                                cornerRadius = 7.dp
                            )
                            .clickable {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onToggleTrackInPlaylist(playlist.id)
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = playlist.title,
                                style = TabularMonospaceStyle.copy(
                                    color = if (isTrackInside) TextOffWhite else Color(0xFFD2D2D2),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${playlist.trackIds.size} SONGS",
                                style = TabularMonospaceStyle.copy(
                                    color = if (isTrackInside) TelemetryOrange else TextMutedGray,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.5.sp
                                ),
                                maxLines = 1
                            )
                        }

                        LedIndicatorDot(
                            isActive = isTrackInside,
                            highContrast = highContrastLed,
                            dotSize = 5.5.dp
                        )
                    }
                }
            }

            // Divider before + CREATE new playlist input row
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFF2A2A2A))
            )

            // Text field + "+ CREATE" mechanical button to create a new playlist and immediately add currentTrack
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFF101010))
                        .border(
                            width = 1.dp,
                            color = if (newPlaylistName.isNotBlank()) TelemetryOrange else Color(0xFF3A3A3A),
                            shape = RoundedCornerShape(7.dp)
                        )
                        .padding(horizontal = 10.dp)
                        .testTag("add_to_playlist_input"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (newPlaylistName.isEmpty()) {
                        Text(
                            text = "NEW PLAYLIST NAME...",
                            style = TabularMonospaceStyle.copy(
                                color = TextMutedGray.copy(alpha = 0.65f),
                                fontSize = 11.sp,
                                letterSpacing = 0.6.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        value = newPlaylistName,
                        onValueChange = { if (it.length <= 28) newPlaylistName = it },
                        singleLine = true,
                        textStyle = TabularMonospaceStyle.copy(
                            color = TextOffWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(TelemetryOrange),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                MechanicalButton(
                    onClick = {
                        val trimmed = newPlaylistName.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreatePlaylistAndAdd(trimmed)
                            newPlaylistName = ""
                        }
                    },
                    isActive = newPlaylistName.isNotBlank(),
                    showTopLed = false,
                    hapticsEnabled = hapticsEnabled,
                    cornerRadius = 7.dp,
                    buttonHeight = 44.dp,
                    testTagName = "btn_create_and_add_playlist",
                    contentDescriptionText = "Create new playlist and add track",
                    modifier = Modifier.width(96.dp)
                ) {
                    Text(
                        text = "+ CREATE",
                        style = TabularMonospaceStyle.copy(
                            color = if (newPlaylistName.isNotBlank()) TelemetryOrange else TextOffWhite,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    )
                }
            }

            MechanicalButton(
                onClick = onDismiss,
                isActive = false,
                showTopLed = false,
                hapticsEnabled = hapticsEnabled,
                buttonHeight = 40.dp,
                modifier = Modifier.fillMaxWidth(),
                testTagName = "btn_done_add_to_playlist"
            ) {
                Text(
                    text = "DONE",
                    style = TabularMonospaceStyle.copy(
                        color = TextOffWhite,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                )
            }
        }
    }
}

/**
 * Riveted matte-black mechanical dialog for creating a new playlist (`+ NEW` on `MY PLAYLISTS`)
 * or renaming/clearing `FAVORITES` (or any playlist).
 */
@Composable
fun CreateOrRenamePlaylistPopupDialog(
    isRenameMode: Boolean,
    initialName: String = "",
    isFavoritesPlaylist: Boolean = false,
    hapticsEnabled: Boolean,
    onConfirmName: (String) -> Unit,
    onClearTracks: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var inputName by androidx.compose.runtime.remember(initialName) {
        androidx.compose.runtime.mutableStateOf(initialName)
    }

    MechanicalHardwareModalFrame(
        title = if (isRenameMode) "PLAYLIST OPTIONS" else "NEW PLAYLIST",
        onDismiss = onDismiss,
        testTagName = if (isRenameMode) "rename_playlist_dialog" else "create_playlist_dialog"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF101010))
                    .border(
                        width = 1.2.dp,
                        color = TelemetryOrange,
                        shape = RoundedCornerShape(7.dp)
                    )
                    .padding(horizontal = 12.dp)
                    .testTag("playlist_name_text_field"),
                contentAlignment = Alignment.CenterStart
            ) {
                if (inputName.isEmpty()) {
                    Text(
                        text = "ENTER PLAYLIST TITLE...",
                        style = TabularMonospaceStyle.copy(
                            color = TextMutedGray.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            letterSpacing = 0.8.sp
                        )
                    )
                }
                androidx.compose.foundation.text.BasicTextField(
                    value = inputName,
                    onValueChange = { if (it.length <= 28) inputName = it },
                    singleLine = true,
                    textStyle = TabularMonospaceStyle.copy(
                        color = TextOffWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(TelemetryOrange),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isRenameMode && isFavoritesPlaylist && onClearTracks != null) {
                MechanicalButton(
                    onClick = {
                        onClearTracks()
                        onDismiss()
                    },
                    isActive = false,
                    showTopLed = false,
                    hapticsEnabled = hapticsEnabled,
                    buttonHeight = 40.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTagName = "btn_clear_favorites_tracks"
                ) {
                    Text(
                        text = "CLEAR ALL TRACK REFERENCES",
                        style = TabularMonospaceStyle.copy(
                            color = TelemetryOrange,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MechanicalButton(
                    onClick = onDismiss,
                    isActive = false,
                    showTopLed = false,
                    hapticsEnabled = hapticsEnabled,
                    buttonHeight = 42.dp,
                    modifier = Modifier.weight(1f),
                    testTagName = "btn_cancel_playlist_dialog"
                ) {
                    Text(
                        text = "CANCEL",
                        style = TabularMonospaceStyle.copy(
                            color = TextOffWhite,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    )
                }

                MechanicalButton(
                    onClick = {
                        val trimmed = inputName.trim()
                        if (trimmed.isNotEmpty()) {
                            onConfirmName(trimmed)
                        }
                    },
                    isActive = inputName.isNotBlank(),
                    showTopLed = false,
                    hapticsEnabled = hapticsEnabled,
                    buttonHeight = 42.dp,
                    modifier = Modifier.weight(1f),
                    testTagName = "btn_confirm_playlist_dialog"
                ) {
                    Text(
                        text = if (isRenameMode) "SAVE" else "+ CREATE",
                        style = TabularMonospaceStyle.copy(
                            color = if (inputName.isNotBlank()) TelemetryOrange else TextMutedGray,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    )
                }
            }
        }
    }
}

/**
 * Hardware confirmation dialog fallback for deleting a track on Android 10 and below
 * or when scoped storage `MediaStore.createDeleteRequest` is not applicable to the URI.
 */
@Composable
fun DeleteTrackConfirmationPopupDialog(
    track: AudioTrack?,
    hapticsEnabled: Boolean,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    MechanicalHardwareModalFrame(
        title = "DELETE TRACK",
        onDismiss = onDismiss,
        testTagName = "delete_track_confirm_dialog"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = track?.title ?: "SELECTED TRACK",
                style = TabularMonospaceStyle.copy(
                    color = TelemetryOrange,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "REMOVE THIS AUDIO FILE FROM DEVICE STORAGE AND LIBRARY?",
                style = TabularMonospaceStyle.copy(
                    color = TextMutedGray,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    letterSpacing = 0.6.sp
                ),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MechanicalButton(
                    onClick = onDismiss,
                    isActive = false,
                    showTopLed = false,
                    hapticsEnabled = hapticsEnabled,
                    buttonHeight = 42.dp,
                    modifier = Modifier.weight(1f),
                    testTagName = "delete_confirm_cancel_button"
                ) {
                    Text(
                        text = "CANCEL",
                        style = TabularMonospaceStyle.copy(
                            color = TextOffWhite,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    )
                }
                MechanicalButton(
                    onClick = onConfirmDelete,
                    isActive = true,
                    showTopLed = false,
                    hapticsEnabled = hapticsEnabled,
                    buttonHeight = 42.dp,
                    modifier = Modifier.weight(1f),
                    testTagName = "delete_confirm_ok_button"
                ) {
                    Text(
                        text = "DELETE",
                        style = TabularMonospaceStyle.copy(
                            color = TelemetryOrange,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    )
                }
            }
        }
    }
}

/**
 * Library Browser Modal opened by ALL SONGS / ARTIST / ALBUM / TITLE / GENRE top buttons.
 */
@Composable
fun LibraryBrowserDialog(
    category: BrowseCategory,
    tracks: List<AudioTrack>,
    currentTrack: AudioTrack?,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onSelectTrack: (AudioTrack) -> Unit,
    onScanLocalMedia: () -> Unit,
    onImportAudioFiles: () -> Unit,
    onDismiss: () -> Unit
) {
    val headerTitle = when (category) {
        BrowseCategory.ALL_SONGS -> "ALL SONGS (${tracks.size})"
        BrowseCategory.ARTIST -> "BY ARTIST"
        BrowseCategory.ALBUM -> "BY ALBUM"
        BrowseCategory.TITLE -> "BY TITLE"
        BrowseCategory.GENRE -> "BY GENRE"
        BrowseCategory.MY_PLAYLISTS -> "MY PLAYLISTS"
        BrowseCategory.NONE -> "LIBRARY"
    }

    val sortedTracks = remember(category, tracks) {
        when (category) {
            BrowseCategory.ALL_SONGS -> tracks
            BrowseCategory.ARTIST -> tracks.sortedWith(compareBy({ it.artist }, { it.title }))
            BrowseCategory.ALBUM -> tracks.sortedWith(compareBy({ it.album }, { it.title }))
            BrowseCategory.TITLE -> tracks.sortedBy { it.title }
            BrowseCategory.GENRE -> tracks.sortedWith(compareBy({ it.genre }, { it.title }))
            BrowseCategory.MY_PLAYLISTS -> tracks
            BrowseCategory.NONE -> tracks
        }
    }

    MechanicalHardwareModalFrame(
        title = headerTitle,
        onDismiss = onDismiss,
        testTagName = "library_browser_dialog"
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MechanicalButton(
                    onClick = onScanLocalMedia,
                    isActive = false,
                    showTopLed = false,
                    hapticsEnabled = hapticsEnabled,
                    buttonHeight = 36.dp,
                    modifier = Modifier.weight(1f),
                    testTagName = "scan_media_button"
                ) {
                    Text(
                        text = "SCAN DEVICE",
                        style = TabularMonospaceStyle.copy(
                            color = TextOffWhite,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                MechanicalButton(
                    onClick = onImportAudioFiles,
                    isActive = false,
                    showTopLed = false,
                    hapticsEnabled = hapticsEnabled,
                    buttonHeight = 36.dp,
                    modifier = Modifier.weight(1f),
                    testTagName = "load_files_button"
                ) {
                    Text(
                        text = "LOAD FILES",
                        style = TabularMonospaceStyle.copy(
                            color = TelemetryOrange,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = sortedTracks,
                    key = { it.id },
                    contentType = { "dialog_track_row" }
                ) { track ->
                    val isCurrent = track.id == currentTrack?.id
                    val subtitle = when (category) {
                        BrowseCategory.ARTIST -> "${track.artist} • ${track.album}"
                        BrowseCategory.ALBUM -> "${track.album} • ${track.artist}"
                        BrowseCategory.GENRE -> "${track.genre} • ${track.artist}"
                        else -> "${track.artist} • ${track.formattedBitrate}"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .cachedMechanicalCapBackground(
                                isPressed = false,
                                isActive = isCurrent,
                                cornerRadius = 6.dp
                            )
                            .clickable { onSelectTrack(track) }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = TabularMonospaceStyle.copy(
                                    color = if (isCurrent) TextOffWhite else Color(0xFFC8C8C8),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                style = TabularMonospaceStyle.copy(
                                    color = if (isCurrent) TelemetryOrange else TextMutedGray,
                                    fontSize = 10.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        LedIndicatorDot(
                            isActive = isCurrent,
                            highContrast = highContrastLed,
                            dotSize = 4.5.dp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            MechanicalButton(
                onClick = onDismiss,
                isActive = false,
                showTopLed = false,
                hapticsEnabled = hapticsEnabled,
                buttonHeight = 38.dp,
                modifier = Modifier.fillMaxWidth(),
                testTagName = "close_browser_button"
            ) {
                Text(
                    text = "CLOSE DECK",
                    style = TabularMonospaceStyle.copy(
                        color = TextOffWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}
