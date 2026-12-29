package com.example.ui

import android.content.res.Configuration
import com.example.BuildConfig

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AlbumArtCacheManager
import com.example.audio.AlbumGroup
import com.example.audio.ArtistGroup
import com.example.audio.AudioTrack
import com.example.audio.BrowseCategory
import com.example.audio.EnglishAlphabeticalComparator
import com.example.audio.GenreGroup
import com.example.audio.LibraryDrillDown
import com.example.audio.PlayerUiState
import com.example.audio.firstEnglishLetterOrHash
import com.example.audio.rememberLazyAlbumArt
import com.example.ui.components.LedIndicatorDot
import com.example.ui.components.carbonWeaveBackground
import com.example.ui.components.createCachedImageBitmap
import com.example.ui.components.formatDurationMmSs
import com.example.ui.theme.LocalVinylColors
import com.example.ui.theme.TabularMonospaceStyle
import com.example.ui.theme.VinylColorPalette
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private val WarmHardwareAmber = Color(0xFFD97B38)
private val MutedPlaceholderAmber = Color(0xFF704A2E)
private val LightHardwareAmber = Color(0xFFC44D08)
private val LightPlaceholderAmber = Color(0xFF7E583E)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryBrowserScreen(
    uiState: PlayerUiState,
    allSongsListState: LazyListState = rememberLazyListState(),
    artistListState: LazyListState = rememberLazyListState(),
    albumListState: LazyListState = rememberLazyListState(),
    titleListState: LazyListState = rememberLazyListState(),
    genreListState: LazyListState = rememberLazyListState(),
    drillDownListState: LazyListState = rememberLazyListState(),
    allSongsGridState: LazyGridState = rememberLazyGridState(),
    artistGridState: LazyGridState = rememberLazyGridState(),
    albumGridState: LazyGridState = rememberLazyGridState(),
    titleGridState: LazyGridState = rememberLazyGridState(),
    genreGridState: LazyGridState = rememberLazyGridState(),
    drillDownGridState: LazyGridState = rememberLazyGridState(),
    onSetDrillDown: (LibraryDrillDown?) -> Unit = {},
    onCloseBrowser: () -> Unit,
    onSwitchCategory: (BrowseCategory) -> Unit,
    onPlayTrackWithQueue: (AudioTrack, List<AudioTrack>, String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeCategory = uiState.activeBrowseCategory
    val currentDrillDown = uiState.activeDrillDown
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var searchQuery by rememberSaveable(activeCategory, currentDrillDown?.title) { mutableStateOf("") }

    val handleBack = {
        if (currentDrillDown != null) {
            onSetDrillDown(null)
            searchQuery = ""
        } else {
            onCloseBrowser()
        }
    }

    BackHandler(onBack = handleBack)

    val coroutineScope = rememberCoroutineScope()

    // 1. Strict English Alphabetical Sorting (A–Z) for each category
    val allSongsSorted = remember(uiState.allTracks) {
        uiState.allTracks.sortedWith { a, b ->
            EnglishAlphabeticalComparator.compare(a.title, b.title)
        }
    }

    val artistGroupsSorted = remember(uiState.allTracks) {
        uiState.allTracks
            .groupBy { it.artist.ifBlank { "UNKNOWN ARTIST" } }
            .map { (artistName, artistTracks) ->
                val sortedTracks = artistTracks.sortedWith { a, b ->
                    EnglishAlphabeticalComparator.compare(a.title, b.title)
                }
                val albumCount = artistTracks.map { it.album }.distinct().size.coerceAtLeast(1)
                ArtistGroup(
                    artistName = artistName,
                    albumCount = albumCount,
                    songCount = sortedTracks.size,
                    tracks = sortedTracks
                )
            }
            .sortedWith { a, b ->
                EnglishAlphabeticalComparator.compare(a.artistName, b.artistName)
            }
    }

    val albumGroupsSorted = remember(uiState.allTracks) {
        uiState.allTracks
            .groupBy { it.album.ifBlank { "UNKNOWN ALBUM" } }
            .map { (albumName, albumTracks) ->
                val sortedTracks = albumTracks.sortedWith { a, b ->
                    EnglishAlphabeticalComparator.compare(a.title, b.title)
                }
                val primaryArtist = sortedTracks.firstOrNull()?.artist ?: "UNKNOWN ARTIST"
                AlbumGroup(
                    albumName = albumName,
                    artistName = primaryArtist,
                    songCount = sortedTracks.size,
                    tracks = sortedTracks
                )
            }
            .sortedWith { a, b ->
                EnglishAlphabeticalComparator.compare(a.albumName, b.albumName)
            }
    }

    val genreGroupsSorted = remember(uiState.allTracks) {
        uiState.allTracks
            .groupBy { it.genre.ifBlank { "UNKNOWN GENRE" } }
            .map { (genreName, genreTracks) ->
                val sortedTracks = genreTracks.sortedWith { a, b ->
                    EnglishAlphabeticalComparator.compare(a.title, b.title)
                }
                val albumCount = genreTracks.map { it.album }.distinct().size.coerceAtLeast(1)
                GenreGroup(
                    genreName = genreName,
                    albumCount = albumCount,
                    songCount = sortedTracks.size,
                    tracks = sortedTracks
                )
            }
            .sortedWith { a, b ->
                EnglishAlphabeticalComparator.compare(a.genreName, b.genreName)
            }
    }

    val colors = LocalVinylColors.current
    val normalizedQuery = searchQuery.trim()
    val headerTextColor = colors.textPrimary

    // Matching 180ms GPU-accelerated fade-in transition when entering the Library Browser
    val entryAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entryAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .carbonWeaveBackground(isLightTheme = colors.isLight)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("library_browser_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isLandscape) 1280.dp else 520.dp)
                .padding(horizontal = 14.dp, vertical = if (isLandscape) 3.dp else 6.dp)
                .graphicsLayer {
                    alpha = entryAlpha.value
                },
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. TOP HEADER BAR + SUB-ROW CATEGORY TABS
            LibraryBrowserTopHeader(
                title = currentDrillDown?.title ?: activeCategory.headerTitle,
                activeCategory = activeCategory,
                headerTextColor = headerTextColor,
                highContrastLed = uiState.highContrastLeds,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onBackClick = handleBack,
                onSelectTab = { newCategory ->
                    onSetDrillDown(null)
                    searchQuery = ""
                    if (newCategory != activeCategory) {
                        onSwitchCategory(newCategory)
                    }
                },
                isLandscape = isLandscape
            )

            Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 6.dp))

            // 2. HARDWARE SEARCH BOX
            val placeholderText = if (currentDrillDown != null) {
                "SEARCH IN ${currentDrillDown.title.take(16)}..."
            } else {
                activeCategory.searchPlaceholder
            }
            HardwareSearchBox(
                query = searchQuery,
                placeholder = placeholderText,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onQueryChange = { searchQuery = it },
                onClearQuery = { searchQuery = "" }
            )

            Spacer(modifier = Modifier.height(if (isLandscape) 6.dp else 8.dp))

            // 3. MAIN LIST CONTENT + SCROLLBAR / A-Z QUICK-SCROLL INDEX RAIL
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (currentDrillDown != null) {
                    // Drill-down track list for selected Artist, Album, or Genre
                    val filteredDrillTracks = remember(currentDrillDown, normalizedQuery) {
                        if (normalizedQuery.isEmpty()) {
                            currentDrillDown.tracks
                        } else {
                            currentDrillDown.tracks.filter {
                                it.title.contains(normalizedQuery, ignoreCase = true) ||
                                    it.artist.contains(normalizedQuery, ignoreCase = true) ||
                                    it.album.contains(normalizedQuery, ignoreCase = true)
                            }
                        }
                    }

                    val drillQueueContext = remember(currentDrillDown) {
                        when (currentDrillDown.parentCategory) {
                            BrowseCategory.ARTIST -> "ARTIST:${currentDrillDown.title}"
                            BrowseCategory.ALBUM -> "ALBUM:${currentDrillDown.title}"
                            BrowseCategory.GENRE -> "GENRE:${currentDrillDown.title}"
                            else -> "ALL_SONGS"
                        }
                    }

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (isLandscape) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                state = drillDownGridState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("drilldown_tracks_list"),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 8.dp)
                            ) {
                                gridItems(
                                    items = filteredDrillTracks,
                                    key = { it.id },
                                    contentType = { "track_row" }
                                ) { track ->
                                    AllSongsTrackCard(
                                        track = track,
                                        isCurrentTrack = track.id == uiState.currentTrack?.id,
                                        isPlaying = uiState.isPlaying && track.id == uiState.currentTrack?.id,
                                        hapticsEnabled = uiState.hapticFeedbackEnabled,
                                        onClick = {
                                            onPlayTrackWithQueue(
                                                track,
                                                filteredDrillTracks.ifEmpty { currentDrillDown.tracks },
                                                drillQueueContext
                                            )
                                        }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            LibraryMetallicGridScrollIndicator(
                                gridState = drillDownGridState,
                                totalItems = filteredDrillTracks.size,
                                modifier = Modifier
                                    .width(8.dp)
                                    .fillMaxHeight()
                            )
                        } else {
                            LazyColumn(
                                state = drillDownListState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("drilldown_tracks_list"),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 8.dp)
                            ) {
                                items(
                                    items = filteredDrillTracks,
                                    key = { it.id },
                                    contentType = { "track_row" }
                                ) { track ->
                                    AllSongsTrackCard(
                                        track = track,
                                        isCurrentTrack = track.id == uiState.currentTrack?.id,
                                        isPlaying = uiState.isPlaying && track.id == uiState.currentTrack?.id,
                                        hapticsEnabled = uiState.hapticFeedbackEnabled,
                                        onClick = {
                                            // Pass exclusively the filtered detail list in its current sort order
                                            onPlayTrackWithQueue(
                                                track,
                                                filteredDrillTracks.ifEmpty { currentDrillDown.tracks },
                                                drillQueueContext
                                            )
                                        }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            LibraryMetallicScrollIndicator(
                                listState = drillDownListState,
                                totalItems = filteredDrillTracks.size,
                                modifier = Modifier
                                    .width(8.dp)
                                    .fillMaxHeight()
                            )
                        }
                    }
                } else {
                    when (activeCategory) {
                        BrowseCategory.ALL_SONGS, BrowseCategory.MY_PLAYLISTS, BrowseCategory.NONE -> {
                            val filteredSongs = remember(allSongsSorted, normalizedQuery) {
                                if (normalizedQuery.isEmpty()) {
                                    allSongsSorted
                                } else {
                                    allSongsSorted.filter {
                                        it.title.contains(normalizedQuery, ignoreCase = true) ||
                                            it.artist.contains(normalizedQuery, ignoreCase = true)
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxSize()) {
                                if (isLandscape) {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(2),
                                        state = allSongsGridState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .testTag("all_songs_list"),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 8.dp)
                                    ) {
                                        gridItems(
                                            items = filteredSongs,
                                            key = { it.id },
                                            contentType = { "track_row" }
                                        ) { track ->
                                            AllSongsTrackCard(
                                                track = track,
                                                isCurrentTrack = track.id == uiState.currentTrack?.id,
                                                isPlaying = uiState.isPlaying && track.id == uiState.currentTrack?.id,
                                                hapticsEnabled = uiState.hapticFeedbackEnabled,
                                                onClick = {
                                                    onPlayTrackWithQueue(
                                                        track,
                                                        filteredSongs.ifEmpty { allSongsSorted },
                                                        "ALL_SONGS"
                                                    )
                                                }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    LibraryMetallicGridScrollIndicator(
                                        gridState = allSongsGridState,
                                        totalItems = filteredSongs.size,
                                        modifier = Modifier
                                            .width(8.dp)
                                            .fillMaxHeight()
                                    )
                                } else {
                                    LazyColumn(
                                        state = allSongsListState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .testTag("all_songs_list"),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 8.dp)
                                    ) {
                                        items(
                                            items = filteredSongs,
                                            key = { it.id },
                                            contentType = { "track_row" }
                                        ) { track ->
                                            AllSongsTrackCard(
                                                track = track,
                                                isCurrentTrack = track.id == uiState.currentTrack?.id,
                                                isPlaying = uiState.isPlaying && track.id == uiState.currentTrack?.id,
                                                hapticsEnabled = uiState.hapticFeedbackEnabled,
                                                onClick = {
                                                    onPlayTrackWithQueue(
                                                        track,
                                                        filteredSongs.ifEmpty { allSongsSorted },
                                                        "ALL_SONGS"
                                                    )
                                                }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    LibraryMetallicScrollIndicator(
                                        listState = allSongsListState,
                                        totalItems = filteredSongs.size,
                                        modifier = Modifier
                                            .width(8.dp)
                                            .fillMaxHeight()
                                    )
                                }
                            }
                        }

                        BrowseCategory.ARTIST -> {
                            val filteredArtists = remember(artistGroupsSorted, normalizedQuery) {
                                if (normalizedQuery.isEmpty()) {
                                    artistGroupsSorted
                                } else {
                                    artistGroupsSorted.filter {
                                        it.artistName.contains(normalizedQuery, ignoreCase = true)
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxSize()) {
                                if (isLandscape) {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(2),
                                        state = artistGridState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .testTag("artists_list"),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 8.dp)
                                    ) {
                                        gridItems(
                                            items = filteredArtists,
                                            key = { "artist_${it.artistName}" },
                                            contentType = { "artist_group" }
                                        ) { group ->
                                            val isPlayingArtist = uiState.currentTrack?.artist == group.artistName
                                            ArtistGroupCard(
                                                group = group,
                                                isActiveArtist = isPlayingArtist,
                                                hapticsEnabled = uiState.hapticFeedbackEnabled,
                                                onCardClick = {
                                                    onSetDrillDown(
                                                        LibraryDrillDown(
                                                            parentCategory = BrowseCategory.ARTIST,
                                                            title = group.artistName,
                                                            tracks = group.tracks
                                                        )
                                                    )
                                                },
                                                onQuickPlayClick = {
                                                    group.tracks.firstOrNull()?.let { first ->
                                                        onPlayTrackWithQueue(
                                                            first,
                                                            group.tracks,
                                                            "ARTIST:${group.artistName}"
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    LibraryMetallicGridScrollIndicator(
                                        gridState = artistGridState,
                                        totalItems = filteredArtists.size,
                                        modifier = Modifier
                                            .width(8.dp)
                                            .fillMaxHeight()
                                    )
                                } else {
                                    LazyColumn(
                                        state = artistListState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .testTag("artists_list"),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 8.dp)
                                    ) {
                                        items(
                                            items = filteredArtists,
                                            key = { "artist_${it.artistName}" },
                                            contentType = { "artist_group" }
                                        ) { group ->
                                            val isPlayingArtist = uiState.currentTrack?.artist == group.artistName
                                            ArtistGroupCard(
                                                group = group,
                                                isActiveArtist = isPlayingArtist,
                                                hapticsEnabled = uiState.hapticFeedbackEnabled,
                                                onCardClick = {
                                                    onSetDrillDown(
                                                        LibraryDrillDown(
                                                            parentCategory = BrowseCategory.ARTIST,
                                                            title = group.artistName,
                                                            tracks = group.tracks
                                                        )
                                                    )
                                                },
                                                onQuickPlayClick = {
                                                    group.tracks.firstOrNull()?.let { first ->
                                                        onPlayTrackWithQueue(
                                                            first,
                                                            group.tracks,
                                                            "ARTIST:${group.artistName}"
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    LibraryMetallicScrollIndicator(
                                        listState = artistListState,
                                        totalItems = filteredArtists.size,
                                        modifier = Modifier
                                            .width(8.dp)
                                            .fillMaxHeight()
                                    )
                                }
                            }
                        }

                        BrowseCategory.ALBUM -> {
                            val filteredAlbums = remember(albumGroupsSorted, normalizedQuery) {
                                if (normalizedQuery.isEmpty()) {
                                    albumGroupsSorted
                                } else {
                                    albumGroupsSorted.filter {
                                        it.albumName.contains(normalizedQuery, ignoreCase = true) ||
                                            it.artistName.contains(normalizedQuery, ignoreCase = true)
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxSize()) {
                                if (isLandscape) {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(2),
                                        state = albumGridState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .testTag("albums_list"),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 8.dp)
                                    ) {
                                        gridItems(
                                            items = filteredAlbums,
                                            key = { "album_${it.albumName}" },
                                            contentType = { "album_group" }
                                        ) { group ->
                                            val isPlayingAlbum = uiState.currentTrack?.album == group.albumName
                                            AlbumGroupCard(
                                                group = group,
                                                isActiveAlbum = isPlayingAlbum,
                                                hapticsEnabled = uiState.hapticFeedbackEnabled,
                                                onCardClick = {
                                                    onSetDrillDown(
                                                        LibraryDrillDown(
                                                            parentCategory = BrowseCategory.ALBUM,
                                                            title = group.albumName,
                                                            tracks = group.tracks
                                                        )
                                                    )
                                                },
                                                onQuickPlayClick = {
                                                    group.tracks.firstOrNull()?.let { first ->
                                                        onPlayTrackWithQueue(
                                                            first,
                                                            group.tracks,
                                                            "ALBUM:${group.albumName}"
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    LibraryMetallicGridScrollIndicator(
                                        gridState = albumGridState,
                                        totalItems = filteredAlbums.size,
                                        modifier = Modifier
                                            .width(8.dp)
                                            .fillMaxHeight()
                                    )
                                } else {
                                    LazyColumn(
                                        state = albumListState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .testTag("albums_list"),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 8.dp)
                                    ) {
                                        items(
                                            items = filteredAlbums,
                                            key = { "album_${it.albumName}" },
                                            contentType = { "album_group" }
                                        ) { group ->
                                            val isPlayingAlbum = uiState.currentTrack?.album == group.albumName
                                            AlbumGroupCard(
                                                group = group,
                                                isActiveAlbum = isPlayingAlbum,
                                                hapticsEnabled = uiState.hapticFeedbackEnabled,
                                                onCardClick = {
                                                    onSetDrillDown(
                                                        LibraryDrillDown(
                                                            parentCategory = BrowseCategory.ALBUM,
                                                            title = group.albumName,
                                                            tracks = group.tracks
                                                        )
                                                    )
                                                },
                                                onQuickPlayClick = {
                                                    group.tracks.firstOrNull()?.let { first ->
                                                        onPlayTrackWithQueue(
                                                            first,
                                                            group.tracks,
                                                            "ALBUM:${group.albumName}"
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    LibraryMetallicScrollIndicator(
                                        listState = albumListState,
                                        totalItems = filteredAlbums.size,
                                        modifier = Modifier
                                            .width(8.dp)
                                            .fillMaxHeight()
                                    )
                                }
                            }
                        }

                        BrowseCategory.TITLE -> {
                            val filteredTitles = remember(allSongsSorted, normalizedQuery) {
                                if (normalizedQuery.isEmpty()) {
                                    allSongsSorted
                                } else {
                                    allSongsSorted.filter {
                                        it.title.contains(normalizedQuery, ignoreCase = true)
                                    }
                                }
                            }

                            val groupedByLetter = remember(filteredTitles) {
                                filteredTitles.groupBy { it.titleSectionLetter }
                            }

                            // Map each section letter ('A'..'Z', '#') to its LazyColumn item index
                            val letterToItemIndex = remember(groupedByLetter) {
                                val map = mutableMapOf<Char, Int>()
                                var runningIdx = 0
                                for ((letter, tracksInLetter) in groupedByLetter) {
                                    map[letter] = runningIdx
                                    // 1 stickyHeader item + N track items
                                    runningIdx += 1 + tracksInLetter.size
                                }
                                map
                            }

                            Row(modifier = Modifier.fillMaxSize()) {
                                if (isLandscape) {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(2),
                                        state = titleGridState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .testTag("title_az_list"),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 8.dp)
                                    ) {
                                        groupedByLetter.forEach { (letter, tracksForLetter) ->
                                            item(
                                                key = "header_$letter",
                                                span = { GridItemSpan(maxLineSpan) },
                                                contentType = "section_header"
                                            ) {
                                                AlphabetSectionBadge(
                                                    letter = letter,
                                                    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                                                )
                                            }
                                            gridItems(
                                                items = tracksForLetter,
                                                key = { it.id },
                                                contentType = { "title_row" }
                                            ) { track ->
                                                TitleScreenTrackCard(
                                                    track = track,
                                                    isCurrentTrack = track.id == uiState.currentTrack?.id,
                                                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                                                    onClick = {
                                                        onPlayTrackWithQueue(
                                                            track,
                                                            filteredTitles.ifEmpty { allSongsSorted },
                                                            "TITLE"
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        state = titleListState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .testTag("title_az_list"),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 8.dp)
                                    ) {
                                        groupedByLetter.forEach { (letter, tracksForLetter) ->
                                            stickyHeader(
                                                key = "header_$letter",
                                                contentType = "section_header"
                                            ) {
                                                AlphabetSectionBadge(
                                                    letter = letter,
                                                    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                                                )
                                            }
                                            items(
                                                items = tracksForLetter,
                                                key = { it.id },
                                                contentType = { "title_row" }
                                            ) { track ->
                                                TitleScreenTrackCard(
                                                    track = track,
                                                    isCurrentTrack = track.id == uiState.currentTrack?.id,
                                                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                                                    onClick = {
                                                        onPlayTrackWithQueue(
                                                            track,
                                                            filteredTitles.ifEmpty { allSongsSorted },
                                                            "TITLE"
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(6.dp))

                                // Slim vertical A–Z quick-scroll index rail along the right edge
                                AlphabeticalQuickScrollRail(
                                    availableLetters = letterToItemIndex.keys,
                                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                                    onLetterSelected = { letter ->
                                        val targetIdx = letterToItemIndex[letter] ?: run {
                                            letterToItemIndex.entries
                                                .minByOrNull { kotlin.math.abs(it.key - letter) }
                                                ?.value
                                        }
                                        if (targetIdx != null) {
                                            coroutineScope.launch {
                                                if (isLandscape) {
                                                    titleGridState.scrollToItem(targetIdx)
                                                } else {
                                                    titleListState.scrollToItem(targetIdx)
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .width(20.dp)
                                        .fillMaxHeight()
                                )
                            }
                        }

                        BrowseCategory.GENRE -> {
                            val filteredGenres = remember(genreGroupsSorted, normalizedQuery) {
                                if (normalizedQuery.isEmpty()) {
                                    genreGroupsSorted
                                } else {
                                    genreGroupsSorted.filter {
                                        it.genreName.contains(normalizedQuery, ignoreCase = true)
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxSize()) {
                                if (isLandscape) {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(2),
                                        state = genreGridState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .testTag("genres_list"),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 8.dp)
                                    ) {
                                        gridItems(
                                            items = filteredGenres,
                                            key = { "genre_${it.genreName}" },
                                            contentType = { "genre_group" }
                                        ) { group ->
                                            val isPlayingGenre = uiState.currentTrack?.genre == group.genreName
                                            GenreGroupCard(
                                                group = group,
                                                isActiveGenre = isPlayingGenre,
                                                hapticsEnabled = uiState.hapticFeedbackEnabled,
                                                onCardClick = {
                                                    onSetDrillDown(
                                                        LibraryDrillDown(
                                                            parentCategory = BrowseCategory.GENRE,
                                                            title = group.genreName,
                                                            tracks = group.tracks
                                                        )
                                                    )
                                                },
                                                onQuickPlayClick = {
                                                    group.tracks.firstOrNull()?.let { first ->
                                                        onPlayTrackWithQueue(
                                                            first,
                                                            group.tracks,
                                                            "GENRE:${group.genreName}"
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    LibraryMetallicGridScrollIndicator(
                                        gridState = genreGridState,
                                        totalItems = filteredGenres.size,
                                        modifier = Modifier
                                            .width(8.dp)
                                            .fillMaxHeight()
                                    )
                                } else {
                                    LazyColumn(
                                        state = genreListState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .testTag("genres_list"),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 8.dp)
                                    ) {
                                        items(
                                            items = filteredGenres,
                                            key = { "genre_${it.genreName}" },
                                            contentType = { "genre_group" }
                                        ) { group ->
                                            val isPlayingGenre = uiState.currentTrack?.genre == group.genreName
                                            GenreGroupCard(
                                                group = group,
                                                isActiveGenre = isPlayingGenre,
                                                hapticsEnabled = uiState.hapticFeedbackEnabled,
                                                onCardClick = {
                                                    onSetDrillDown(
                                                        LibraryDrillDown(
                                                            parentCategory = BrowseCategory.GENRE,
                                                            title = group.genreName,
                                                            tracks = group.tracks
                                                        )
                                                    )
                                                },
                                                onQuickPlayClick = {
                                                    group.tracks.firstOrNull()?.let { first ->
                                                        onPlayTrackWithQueue(
                                                            first,
                                                            group.tracks,
                                                            "GENRE:${group.genreName}"
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    LibraryMetallicScrollIndicator(
                                        listState = genreListState,
                                        totalItems = filteredGenres.size,
                                        modifier = Modifier
                                            .width(8.dp)
                                            .fillMaxHeight()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 4. STICKY MECHANICAL MINI-PLAYER BAR (Docked Above Bottom Footer)
            MechanicalMiniPlayerBar(
                currentTrack = uiState.currentTrack,
                isPlaying = uiState.isPlaying,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onTrackInfoClick = onCloseBrowser,
                onPrevClick = onSkipPrevious,
                onPlayPauseClick = onTogglePlayPause,
                onNextClick = onSkipNext,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 5. BOTTOM TECHNICAL TELEMETRY FOOTER (Sample rate left, BUILD 5 center, Bitrate right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("browser_telemetry_footer"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = uiState.currentTrack?.formattedSampleRate ?: "44100Hz",
                    style = TabularMonospaceStyle.copy(
                        color = colors.accentText,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.5.sp
                    )
                )
                Text(
                    text = "BUILD ${BuildConfig.VERSION_NAME.removeSuffix(".0")}",
                    style = TabularMonospaceStyle.copy(
                        color = colors.accentText,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.5.sp
                    )
                )
                Text(
                    text = uiState.currentTrack?.formattedBitrate ?: "320kbps",
                    style = TabularMonospaceStyle.copy(
                        color = colors.accentText,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.5.sp
                    )
                )
            }
        }
    }
}

/**
 * Top Header Bar with tactile BACK push button on left, centered active category title,
 * and sub-row of quick-switch category tabs below.
 */
@Composable
private fun LibraryBrowserTopHeader(
    title: String,
    activeCategory: BrowseCategory,
    headerTextColor: Color,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onBackClick: () -> Unit,
    onSelectTab: (BrowseCategory) -> Unit,
    isLandscape: Boolean = false
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = tween(60),
        label = "browserBackScale"
    )
    val amberText = if (colors.isLight) LightHardwareAmber else WarmHardwareAmber

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
        ) {
            // Top-left BACK push button
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .testTag("browser_back_button")
                    .semantics {
                        role = Role.Button
                        contentDescription = "Back"
                    }
                    .pointerInput(hapticsEnabled, onBackClick) {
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
                            onTap = { onBackClick() }
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 34.dp)
                        .scale(scale)
                        .drawBehind {
                            val outerR = CornerRadius(7.dp.toPx())
                            val innerR = CornerRadius(5.5.dp.toPx())
                            drawRoundRect(
                                color = if (colors.isLight) Color(0xFFA8A298) else Color(0xFF0A0A0A),
                                size = size,
                                cornerRadius = outerR
                            )
                            val pad = 1.8.dp.toPx()
                            drawRoundRect(
                                color = if (colors.isLight) colors.panelTopHighlight else Color(0xFF3A3A3A),
                                topLeft = Offset(pad, pad),
                                size = Size(size.width - pad * 2, size.height - pad * 2),
                                cornerRadius = innerR,
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                            val capPad = 2.8.dp.toPx()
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
                                            listOf(Color(0xFF1C1C1C), Color(0xFF282828))
                                        } else {
                                            listOf(Color(0xFF474747), Color(0xFF2B2B2B), Color(0xFF1E1E1E))
                                        }
                                    }
                                ),
                                topLeft = Offset(capPad, capPad),
                                size = Size(size.width - capPad * 2, size.height - capPad * 2),
                                cornerRadius = innerR
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(18.dp)) {
                        val cy = size.height / 2f
                        val w = size.width
                        val arrowColor = if (colors.isLight) colors.textPrimary else Color(0xFF141414)
                        val arrowHead = Path().apply {
                            moveTo(w * 0.18f, cy)
                            lineTo(w * 0.48f, cy - size.height * 0.28f)
                            lineTo(w * 0.48f, cy + size.height * 0.28f)
                            close()
                        }
                        drawPath(arrowHead, color = arrowColor)
                        drawLine(
                            color = arrowColor,
                            start = Offset(w * 0.42f, cy),
                            end = Offset(w * 0.82f, cy),
                            strokeWidth = 2.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Centered Category Title (ALL SONGS, ARTISTS, ALBUMS, TITLE, GENRE)
            Text(
                text = title,
                style = TabularMonospaceStyle.copy(
                    color = headerTextColor,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 2.0.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 56.dp)
                    .testTag("browser_header_title")
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Sub-row: BACK label on left + Quick-switch category tabs (ALL SONGS, ARTIST, ALBUM, TITLE, GENRE, MY PLAYLIST)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("browser_category_tabs"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "BACK",
                style = TabularMonospaceStyle.copy(
                    color = colors.accentText,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .width(44.dp)
                    .clickable {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onBackClick()
                    }
            )

            val tabs = listOf(
                BrowseCategory.ALL_SONGS,
                BrowseCategory.ARTIST,
                BrowseCategory.ALBUM,
                BrowseCategory.TITLE,
                BrowseCategory.GENRE,
                BrowseCategory.MY_PLAYLISTS
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (isLandscape) Modifier.horizontalScroll(rememberScrollState()) else Modifier
                    ),
                horizontalArrangement = if (isLandscape) Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally) else Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val isSelected = tab == activeCategory
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelectTab(tab)
                            }
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                            .testTag("browser_tab_${tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = tab.tabLabel,
                            style = TabularMonospaceStyle.copy(
                                color = if (isSelected) colors.accentLed else amberText.copy(alpha = 0.85f),
                                fontSize = 9.2.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = 0.2.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height(2.dp)
                                .background(
                                    color = if (isSelected) colors.accentLed else Color.Transparent,
                                    shape = RoundedCornerShape(1.dp)
                                )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Framed dark metallic search bar with custom Canvas magnifying glass icon,
 * orange accent border, and clear (X) button when typing.
 */
@Composable
private fun HardwareSearchBox(
    query: String,
    placeholder: String,
    hapticsEnabled: Boolean,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    val amberIcon = if (colors.isLight) colors.accentText else WarmHardwareAmber
    val placeholderColor = if (colors.isLight) LightPlaceholderAmber else MutedPlaceholderAmber

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .shadow(elevation = if (colors.isLight) 3.dp else 6.dp, shape = RoundedCornerShape(11.dp), ambientColor = colors.panelDropShadow, spotColor = colors.panelDropShadow)
            .clip(RoundedCornerShape(11.dp))
            .drawBehind {
                val outerR = CornerRadius(11.dp.toPx())
                val midR = CornerRadius(9.dp.toPx())
                val innerR = CornerRadius(7.5.dp.toPx())

                // Outer metallic rim
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = if (colors.isLight) {
                            listOf(Color(0xFFF5F2EC), Color(0xFFB5AFA5))
                        } else {
                            listOf(Color(0xFF424242), Color(0xFF222222))
                        }
                    ),
                    size = size,
                    cornerRadius = outerR
                )

                // Recessed inner well plate
                val pad = 2.8.dp.toPx()
                drawRoundRect(
                    color = if (colors.isLight) colors.wellFill else Color(0xFF141414),
                    topLeft = Offset(pad, pad),
                    size = Size(size.width - pad * 2, size.height - pad * 2),
                    cornerRadius = midR
                )

                // Crisp Braun orange inner accent border matching the mockups
                val borderPad = 4.2.dp.toPx()
                drawRoundRect(
                    color = if (isFocused) colors.accentLed else if (colors.isLight) colors.accentText.copy(alpha = 0.78f) else Color(0xFFD96528),
                    topLeft = Offset(borderPad, borderPad),
                    size = Size(size.width - borderPad * 2, size.height - borderPad * 2),
                    cornerRadius = innerR,
                    style = Stroke(width = if (isFocused) 1.5.dp.toPx() else 1.1.dp.toPx())
                )
            }
            .padding(horizontal = 14.dp)
            .testTag("library_search_box"),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Custom Canvas Magnifying Glass Icon
            Canvas(modifier = Modifier.size(18.dp)) {
                val r = size.minDimension * 0.34f
                val cx = size.width * 0.42f
                val cy = size.height * 0.42f
                drawCircle(
                    color = amberIcon,
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.8.dp.toPx())
                )
                drawLine(
                    color = amberIcon,
                    start = Offset(cx + r * 0.72f, cy + r * 0.72f),
                    end = Offset(size.width * 0.88f, size.height * 0.88f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = placeholder,
                            style = TabularMonospaceStyle.copy(
                                color = placeholderColor,
                                fontSize = 14.sp,
                                letterSpacing = 1.1.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Box(
                            modifier = Modifier
                                .width(1.5.dp)
                                .height(16.dp)
                                .background(colors.accentLed)
                        )
                    }
                }

                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TabularMonospaceStyle.copy(
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        letterSpacing = 1.sp
                    ),
                    cursorBrush = SolidColor(colors.accentLed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag("library_search_input")
                )
            }

            if (query.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .clickable {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onClearQuery()
                            focusManager.clearFocus()
                        }
                        .testTag("library_search_clear_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(12.dp)) {
                        drawLine(
                            color = amberIcon,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = amberIcon,
                            start = Offset(size.width, 0f),
                            end = Offset(0f, size.height),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable double-framed metallic list card matching the reference browser screens.
 */
@Composable
private fun LibraryFramedRowCard(
    isHighlighted: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .shadow(elevation = if (colors.isLight) 2.5.dp else 4.dp, shape = RoundedCornerShape(10.dp), ambientColor = colors.panelDropShadow, spotColor = colors.panelDropShadow)
            .clip(RoundedCornerShape(10.dp))
            .drawWithCache {
                val wPx = size.width.roundToInt().coerceAtLeast(2)
                val hPx = size.height.roundToInt().coerceAtLeast(2)
                val outerColor = if (colors.isLight) Color(0xFFB0AAA0) else Color(0xFF080808)
                val rimColors = if (colors.isLight) {
                    if (isHighlighted) {
                        listOf(colors.accentLed, Color(0xFFC25818))
                    } else {
                        listOf(Color(0xFFF5F2EC), Color(0xFFCBC6BC))
                    }
                } else {
                    if (isHighlighted) {
                        listOf(Color(0xFF6B4832), Color(0xFF3A281D))
                    } else {
                        listOf(Color(0xFF4A4A4A), Color(0xFF262626))
                    }
                }
                val trenchColor = if (colors.isLight) Color(0xFFC2BDB3) else Color(0xFF0D0D0D)
                val plateColors = if (colors.isLight) {
                    if (isHighlighted) {
                        listOf(colors.rowSurfaceActiveTop, colors.rowSurfaceActiveBottom)
                    } else {
                        listOf(colors.rowSurfaceTop, colors.panelMid, colors.rowSurfaceBottom)
                    }
                } else {
                    listOf(Color(0xFF212121), Color(0xFF181818), Color(0xFF141414))
                }
                val rowBitmap = createCachedImageBitmap(
                    widthPx = wPx,
                    heightPx = hPx,
                    density = Density(density, fontScale)
                ) {
                    val outerR = CornerRadius(10.dp.toPx())
                    val midR = CornerRadius(8.5.dp.toPx())
                    val innerR = CornerRadius(7.dp.toPx())

                    drawRoundRect(
                        color = outerColor,
                        size = size,
                        cornerRadius = outerR
                    )

                    val rimPad = 1.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(colors = rimColors),
                        topLeft = Offset(rimPad, rimPad),
                        size = Size(size.width - rimPad * 2, size.height - rimPad * 2),
                        cornerRadius = midR
                    )

                    val trenchPad = 2.8.dp.toPx()
                    drawRoundRect(
                        color = trenchColor,
                        topLeft = Offset(trenchPad, trenchPad),
                        size = Size(size.width - trenchPad * 2, size.height - trenchPad * 2),
                        cornerRadius = innerR
                    )

                    val platePad = 4.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(colors = plateColors),
                        topLeft = Offset(platePad, platePad),
                        size = Size(size.width - platePad * 2, size.height - platePad * 2),
                        cornerRadius = innerR
                    )
                }
                onDrawBehind {
                    drawImage(rowBitmap)
                }
            }
            .clickable {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        content()
    }
}

/**
 * 1. ALL SONGS Track Card:
 * Displays square album art on left, Track Title (off-white), Artist Name (warm muted orange),
 * Duration + Format/Bitrate (03:20 / 320K or FLAC) stacked on the right, and a small tactile
 * play/active indicator button on the far right.
 */
@Composable
private fun AllSongsTrackCard(
    track: AudioTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalVinylColors.current
    val amberText = if (colors.isLight) LightHardwareAmber else WarmHardwareAmber
    LibraryFramedRowCard(
        isHighlighted = isCurrentTrack,
        hapticsEnabled = hapticsEnabled,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibraryThumbnailCanvas(
                song = track,
                title = track.title,
                artist = track.artist,
                album = track.album,
                seedId = track.id,
                modifier = Modifier.size(46.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = track.title,
                    style = TabularMonospaceStyle.copy(
                        color = colors.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.8.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = track.artist,
                    style = TabularMonospaceStyle.copy(
                        color = amberText,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = formatDurationMmSs(track.durationMs),
                    style = TabularMonospaceStyle.copy(
                        color = amberText,
                        fontSize = 11.5.sp
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = track.shortFormatLabel,
                    style = TabularMonospaceStyle.copy(
                        color = amberText,
                        fontSize = 11.sp
                    )
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            CompactRowActionButton(
                isActive = isCurrentTrack,
                showDotsIcon = isCurrentTrack && isPlaying || track.isLossless,
                onClick = onClick
            )
        }
    }
}

/**
 * 2. ARTIST Group Card:
 * Representative thumbnail on left, Artist Name in off-white, subtitle "X ALBUMS • Y SONGS" in muted orange.
 */
@Composable
private fun ArtistGroupCard(
    group: ArtistGroup,
    isActiveArtist: Boolean,
    hapticsEnabled: Boolean,
    onCardClick: () -> Unit,
    onQuickPlayClick: () -> Unit
) {
    val colors = LocalVinylColors.current
    val amberText = if (colors.isLight) LightHardwareAmber else WarmHardwareAmber
    val firstTrack = group.tracks.firstOrNull()
    val albumWord = if (group.albumCount == 1) "ALBUM" else "ALBUMS"
    val songWord = if (group.songCount == 1) "SONG" else "SONGS"

    LibraryFramedRowCard(
        isHighlighted = isActiveArtist,
        hapticsEnabled = hapticsEnabled,
        onClick = onCardClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibraryThumbnailCanvas(
                song = firstTrack,
                title = firstTrack?.title ?: group.artistName,
                artist = group.artistName,
                album = firstTrack?.album ?: group.artistName,
                seedId = firstTrack?.id ?: group.artistName.hashCode().toLong(),
                modifier = Modifier.size(46.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = group.artistName,
                    style = TabularMonospaceStyle.copy(
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        letterSpacing = 0.9.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${group.albumCount} $albumWord • ${group.songCount} $songWord",
                    style = TabularMonospaceStyle.copy(
                        color = amberText,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            CompactRowActionButton(
                isActive = isActiveArtist,
                showDotsIcon = isActiveArtist,
                onClick = onQuickPlayClick
            )
        }
    }
}

/**
 * 3. ALBUM Group Card:
 * Album Cover thumbnail on left, Album Name in off-white, subtitle "ARTIST NAME • X SONGS" in muted orange.
 */
@Composable
private fun AlbumGroupCard(
    group: AlbumGroup,
    isActiveAlbum: Boolean,
    hapticsEnabled: Boolean,
    onCardClick: () -> Unit,
    onQuickPlayClick: () -> Unit
) {
    val colors = LocalVinylColors.current
    val amberText = if (colors.isLight) LightHardwareAmber else WarmHardwareAmber
    val firstTrack = group.tracks.firstOrNull()
    val songWord = if (group.songCount == 1) "SONG" else "SONGS"

    LibraryFramedRowCard(
        isHighlighted = isActiveAlbum,
        hapticsEnabled = hapticsEnabled,
        onClick = onCardClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibraryThumbnailCanvas(
                song = firstTrack,
                title = firstTrack?.title ?: group.albumName,
                artist = group.artistName,
                album = group.albumName,
                seedId = firstTrack?.id ?: group.albumName.hashCode().toLong(),
                modifier = Modifier.size(46.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = group.albumName,
                    style = TabularMonospaceStyle.copy(
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        letterSpacing = 0.9.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${group.artistName} • ${group.songCount} $songWord",
                    style = TabularMonospaceStyle.copy(
                        color = amberText,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            CompactRowActionButton(
                isActive = isActiveAlbum,
                showDotsIcon = isActiveAlbum,
                onClick = onQuickPlayClick
            )
        }
    }
}

/**
 * 4. TITLE Screen Track Card + Sticky Alphabetical Section Header Badge ([A], [B], ...).
 */
@Composable
private fun AlphabetSectionBadge(
    letter: Char,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    Box(
        modifier = modifier
            .width(64.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(7.dp))
            .drawBehind {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = if (colors.isLight) {
                            listOf(Color(0xFFF5F2EC), Color(0xFFB5AFA5))
                        } else {
                            listOf(Color(0xFF424242), Color(0xFF1E1E1E))
                        }
                    ),
                    size = size,
                    cornerRadius = CornerRadius(7.dp.toPx())
                )
                val pad = 2.dp.toPx()
                drawRoundRect(
                    color = if (colors.isLight) colors.panelFlat else Color(0xFF161616),
                    topLeft = Offset(pad, pad),
                    size = Size(size.width - pad * 2, size.height - pad * 2),
                    cornerRadius = CornerRadius(5.5.dp.toPx())
                )
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Glowing vertical orange LED indicator bar
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(12.dp)
                    .background(colors.accentLed, RoundedCornerShape(1.5.dp))
            )
            Text(
                text = "[$letter]",
                style = TabularMonospaceStyle.copy(
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp
                )
            )
        }
    }
}

@Composable
private fun TitleScreenTrackCard(
    track: AudioTrack,
    isCurrentTrack: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalVinylColors.current
    val amberText = if (colors.isLight) LightHardwareAmber else WarmHardwareAmber
    val formatLower = if (track.isLossless) "FLAC" else "${track.bitrateKbps}k"

    LibraryFramedRowCard(
        isHighlighted = isCurrentTrack,
        hapticsEnabled = hapticsEnabled,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibraryThumbnailCanvas(
                song = track,
                title = track.title,
                artist = track.artist,
                album = track.album,
                seedId = track.id,
                modifier = Modifier.size(46.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = track.title,
                    style = TabularMonospaceStyle.copy(
                        color = colors.textPrimary,
                        fontSize = 14.5.sp,
                        letterSpacing = 0.8.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = track.artist,
                        style = TabularMonospaceStyle.copy(
                            color = amberText,
                            fontSize = 11.sp,
                            letterSpacing = 0.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${formatDurationMmSs(track.durationMs)} | $formatLower",
                        style = TabularMonospaceStyle.copy(
                            color = amberText,
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            CompactRowActionButton(
                isActive = isCurrentTrack,
                showDotsIcon = isCurrentTrack || track.isLossless,
                onClick = onClick
            )
        }
    }
}

/**
 * 5. GENRE Group Card:
 * Minimalist vector instrument/audio icon drawn on Canvas, Genre Name in off-white,
 * and "X ALBUMS • Y SONGS" in muted orange.
 */
@Composable
private fun GenreGroupCard(
    group: GenreGroup,
    isActiveGenre: Boolean,
    hapticsEnabled: Boolean,
    onCardClick: () -> Unit,
    onQuickPlayClick: () -> Unit
) {
    val colors = LocalVinylColors.current
    val amberText = if (colors.isLight) LightHardwareAmber else WarmHardwareAmber
    val albumWord = if (group.albumCount == 1) "ALBUM" else "ALBUMS"
    val songWord = if (group.songCount == 1) "SONG" else "SONGS"

    LibraryFramedRowCard(
        isHighlighted = isActiveGenre,
        hapticsEnabled = hapticsEnabled,
        onClick = onCardClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GenreInstrumentIconCanvas(
                genreName = group.genreName,
                modifier = Modifier.size(46.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = group.genreName,
                    style = TabularMonospaceStyle.copy(
                        color = colors.textPrimary,
                        fontSize = 15.5.sp,
                        letterSpacing = 1.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${group.albumCount} $albumWord • ${group.songCount} $songWord",
                    style = TabularMonospaceStyle.copy(
                        color = amberText,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            CompactRowActionButton(
                isActive = isActiveGenre,
                showDotsIcon = isActiveGenre || group.genreName.contains("JAZZ") || group.genreName.contains("ELECTRONIC"),
                onClick = onQuickPlayClick
            )
        }
    }
}

/**
 * Small square tactile mechanical action button on the right edge of every list card
 * showing a glowing warm orange play triangle (▶) or 3 glowing orange dots (•••).
 */
@Composable
private fun CompactRowActionButton(
    isActive: Boolean,
    showDotsIcon: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    Canvas(
        modifier = modifier
            .size(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
    ) {
        val r = CornerRadius(6.dp.toPx())
        drawRoundRect(
            color = if (colors.isLight) Color(0xFFA8A298) else Color(0xFF0A0A0A),
            size = size,
            cornerRadius = r
        )
        val pad = 1.5.dp.toPx()
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = if (colors.isLight) {
                    listOf(colors.capTop, colors.capBottom)
                } else {
                    listOf(Color(0xFF3E3E3E), Color(0xFF222222))
                }
            ),
            topLeft = Offset(pad, pad),
            size = Size(size.width - pad * 2, size.height - pad * 2),
            cornerRadius = CornerRadius(5.dp.toPx())
        )
        drawRoundRect(
            color = if (isActive) {
                colors.accentLed.copy(alpha = 0.8f)
            } else if (colors.isLight) {
                Color(0xFF9C968C)
            } else {
                Color(0xFF4A4A4A)
            },
            topLeft = Offset(pad, pad),
            size = Size(size.width - pad * 2, size.height - pad * 2),
            cornerRadius = CornerRadius(5.dp.toPx()),
            style = Stroke(width = 0.9.dp.toPx())
        )

        val iconColor = if (isActive) colors.accentLed else if (colors.isLight) colors.accentText else WarmHardwareAmber
        val cx = size.width / 2f
        val cy = size.height / 2f

        if (showDotsIcon) {
            val dotR = 1.6.dp.toPx()
            val spacing = 4.5.dp.toPx()
            drawCircle(color = iconColor, radius = dotR, center = Offset(cx - spacing, cy))
            drawCircle(color = iconColor, radius = dotR, center = Offset(cx, cy))
            drawCircle(color = iconColor, radius = dotR, center = Offset(cx + spacing, cy))
        } else {
            val tri = Path().apply {
                moveTo(cx - 3.dp.toPx(), cy - 4.2.dp.toPx())
                lineTo(cx + 4.5.dp.toPx(), cy)
                lineTo(cx - 3.dp.toPx(), cy + 4.2.dp.toPx())
                close()
            }
            drawPath(tri, color = iconColor)
        }
    }
}

/**
 * Slim vertical A–Z quick-scroll index rail along the right edge of the TITLE screen
 * supporting tap and vertical drag scrubbing with haptic detents.
 */
@Composable
private fun AlphabeticalQuickScrollRail(
    availableLetters: Set<Char>,
    hapticsEnabled: Boolean,
    onLetterSelected: (Char) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val alphabet = remember { ('A'..'Z').toList() + '#' }
    var lastSelectedLetter by remember { mutableStateOf<Char?>(null) }
    val amberText = if (colors.isLight) LightHardwareAmber else WarmHardwareAmber

    Box(
        modifier = modifier
            .testTag("az_quick_scroll_rail")
            .pointerInput(alphabet, hapticsEnabled) {
                detectTapGestures { offset ->
                    val safeHeight = size.height.toFloat().coerceAtLeast(1f)
                    val idx = ((offset.y / safeHeight) * alphabet.size)
                        .toInt()
                        .coerceIn(0, alphabet.lastIndex)
                    val letter = alphabet[idx]
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    lastSelectedLetter = letter
                    onLetterSelected(letter)
                }
            }
            .pointerInput(alphabet, hapticsEnabled) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val safeHeight = size.height.toFloat().coerceAtLeast(1f)
                    val idx = ((change.position.y / safeHeight) * alphabet.size)
                        .toInt()
                        .coerceIn(0, alphabet.lastIndex)
                    val letter = alphabet[idx]
                    if (letter != lastSelectedLetter) {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        lastSelectedLetter = letter
                        onLetterSelected(letter)
                    }
                }
            }
            .drawBehind {
                // Recessed metallic capsule background along rail
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = if (colors.isLight) {
                            listOf(Color(0xFFC8C3B9), Color(0xFFD6D2CA), Color(0xFFC2BDB3))
                        } else {
                            listOf(Color(0xFF3E3E3E), Color(0xFF181818), Color(0xFF101010))
                        }
                    ),
                    size = size,
                    cornerRadius = CornerRadius(size.width / 2f, size.width / 2f)
                )
                drawRoundRect(
                    color = if (colors.isLight) Color(0xFFA8A298) else Color(0xFF484848),
                    size = size,
                    cornerRadius = CornerRadius(size.width / 2f, size.width / 2f),
                    style = Stroke(width = 0.8.dp.toPx())
                )
            }
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            alphabet.forEach { letter ->
                val isPresent = availableLetters.contains(letter)
                val isCurrent = lastSelectedLetter == letter
                Text(
                    text = letter.toString(),
                    style = TabularMonospaceStyle.copy(
                        color = when {
                            isCurrent -> colors.accentLed
                            isPresent -> amberText
                            else -> if (colors.isLight) colors.textSecondary.copy(alpha = 0.55f) else WarmHardwareAmber.copy(alpha = 0.45f)
                        },
                        fontSize = 8.5.sp,
                        lineHeight = 9.sp,
                        fontWeight = if (isCurrent || isPresent) FontWeight.Bold else FontWeight.Normal
                    )
                )
            }
        }
    }
}

/**
 * Metallic vertical scrollbar track & brushed-metal thumb indicator on the right edge of ALL SONGS / ARTISTS / ALBUMS / GENRES.
 */
@Composable
private fun LibraryMetallicScrollIndicator(
    listState: LazyListState,
    totalItems: Int,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val firstVisible by remember { derivedStateOf { listState.firstVisibleItemIndex } }

    Canvas(modifier = modifier) {
        val r = CornerRadius(size.width / 2f, size.width / 2f)
        // Vertical track groove
        drawRoundRect(
            color = colors.scrollTrack,
            size = size,
            cornerRadius = r
        )
        drawRoundRect(
            color = if (colors.isLight) colors.wellBorder else Color(0xFF2C2C2C),
            size = size,
            cornerRadius = r,
            style = Stroke(width = 0.8.dp.toPx())
        )

        // Brushed metallic scroll thumb
        val thumbH = (size.height * 0.24f).coerceIn(36.dp.toPx(), 96.dp.toPx())
        val maxTravel = (size.height - thumbH).coerceAtLeast(1f)
        val fraction = if (totalItems > 1) {
            (firstVisible.toFloat() / (totalItems - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
        } else {
            0f
        }
        val thumbY = fraction * maxTravel

        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = if (colors.isLight) {
                    listOf(Color(0xFF8F8A80), Color(0xFFB5B0A6), Color(0xFF757169))
                } else {
                    listOf(Color(0xFF626262), Color(0xFF9E9E9E), Color(0xFF424242))
                },
                startY = thumbY,
                endY = thumbY + thumbH
            ),
            topLeft = Offset(0.5.dp.toPx(), thumbY),
            size = Size(size.width - 1.dp.toPx(), thumbH),
            cornerRadius = r
        )
    }
}

/**
 * Metallic vertical scrollbar track & brushed-metal thumb indicator for 2-column landscape LazyVerticalGrids.
 */
@Composable
private fun LibraryMetallicGridScrollIndicator(
    gridState: LazyGridState,
    totalItems: Int,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val firstVisible by remember { derivedStateOf { gridState.firstVisibleItemIndex } }

    Canvas(modifier = modifier) {
        val r = CornerRadius(size.width / 2f, size.width / 2f)
        drawRoundRect(
            color = colors.scrollTrack,
            size = size,
            cornerRadius = r
        )
        drawRoundRect(
            color = if (colors.isLight) colors.wellBorder else Color(0xFF2C2C2C),
            size = size,
            cornerRadius = r,
            style = Stroke(width = 0.8.dp.toPx())
        )

        val thumbH = (size.height * 0.24f).coerceIn(36.dp.toPx(), 96.dp.toPx())
        val maxTravel = (size.height - thumbH).coerceAtLeast(1f)
        val fraction = if (totalItems > 2) {
            (firstVisible.toFloat() / (totalItems - 2).coerceAtLeast(1)).coerceIn(0f, 1f)
        } else {
            0f
        }
        val thumbY = fraction * maxTravel

        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = if (colors.isLight) {
                    listOf(Color(0xFF8F8A80), Color(0xFFB5B0A6), Color(0xFF757169))
                } else {
                    listOf(Color(0xFF626262), Color(0xFF9E9E9E), Color(0xFF424242))
                },
                startY = thumbY,
                endY = thumbY + thumbH
            ),
            topLeft = Offset(0.5.dp.toPx(), thumbY),
            size = Size(size.width - 1.dp.toPx(), thumbH),
            cornerRadius = r
        )
    }
}

/**
 * Sticky Mechanical Mini-Player Bar docked above the bottom telemetry footer:
 * Left: Small square album thumbnail
 * Middle: NOW PLAYING label + ARTIST - TRACK TITLE (tapping returns to Main Player Screen)
 * Right: 3 compact mechanical buttons (PREV, PLAY/PAUSE, NEXT)
 */
@Composable
private fun MechanicalMiniPlayerBar(
    currentTrack: AudioTrack?,
    isPlaying: Boolean,
    hapticsEnabled: Boolean,
    onTrackInfoClick: () -> Unit,
    onPrevClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val amberText = if (colors.isLight) LightHardwareAmber else WarmHardwareAmber
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .height(64.dp)
            .shadow(elevation = if (colors.isLight) 4.dp else 10.dp, shape = RoundedCornerShape(8.dp), ambientColor = colors.panelDropShadow, spotColor = colors.panelDropShadow)
            .clip(RoundedCornerShape(8.dp))
            .drawBehind {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = if (colors.isLight) {
                            listOf(colors.panelTop, colors.panelMid, colors.panelBottom)
                        } else {
                            listOf(Color(0xFF212121), Color(0xFF171717), Color(0xFF121212))
                        }
                    ),
                    size = size,
                    cornerRadius = CornerRadius(8.dp.toPx())
                )
                drawLine(
                    color = if (colors.isLight) colors.panelTopHighlight else Color(0xFF343434),
                    start = Offset(0f, 0.5.dp.toPx()),
                    end = Offset(size.width, 0.5.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = if (colors.isLight) colors.panelBorder else Color(0xFF080808),
                    start = Offset(0f, size.height - 0.5.dp.toPx()),
                    end = Offset(size.width, size.height - 0.5.dp.toPx()),
                    strokeWidth = 1.5.dp.toPx()
                )
            }
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("mini_player_bar")
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Square Album Thumbnail + Track Info (tapping returns to Main Player Screen)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onTrackInfoClick()
                    }
                    .testTag("mini_player_track_info"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LibraryThumbnailCanvas(
                    song = currentTrack,
                    title = currentTrack?.title ?: "LONDON CALLING",
                    artist = currentTrack?.artist ?: "THE CLASH",
                    album = currentTrack?.album ?: "LONDON CALLING",
                    seedId = currentTrack?.id ?: 9001L,
                    modifier = Modifier.size(46.dp)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "NOW PLAYING",
                        style = TabularMonospaceStyle.copy(
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = 0.8.sp
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val artistTitle = if (currentTrack != null) {
                        "${currentTrack.artist} - ${currentTrack.title}"
                    } else {
                        "THE CLASH - LONDON CALLING"
                    }
                    Text(
                        text = artistTitle,
                        style = TabularMonospaceStyle.copy(
                            color = amberText,
                            fontSize = 11.sp,
                            letterSpacing = 0.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right: 3 Compact Mechanical Transport Buttons (PREV, PLAY/PAUSE, NEXT)
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniPlayerTransportKey(
                    iconType = MiniTransportIconType.PREV,
                    isPlaying = isPlaying,
                    hapticsEnabled = hapticsEnabled,
                    onClick = onPrevClick,
                    testTagName = "mini_player_prev"
                )
                MiniPlayerTransportKey(
                    iconType = MiniTransportIconType.PLAY_PAUSE,
                    isPlaying = isPlaying,
                    hapticsEnabled = hapticsEnabled,
                    onClick = onPlayPauseClick,
                    testTagName = "mini_player_play_pause"
                )
                MiniPlayerTransportKey(
                    iconType = MiniTransportIconType.NEXT,
                    isPlaying = isPlaying,
                    hapticsEnabled = hapticsEnabled,
                    onClick = onNextClick,
                    testTagName = "mini_player_next"
                )
            }
        }
    }
}

private enum class MiniTransportIconType {
    PREV, PLAY_PAUSE, NEXT
}

@Composable
private fun MiniPlayerTransportKey(
    iconType: MiniTransportIconType,
    isPlaying: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    Canvas(
        modifier = Modifier
            .size(width = 32.dp, height = 30.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
            .testTag(testTagName)
    ) {
        val r = CornerRadius(6.dp.toPx())
        drawRoundRect(
            color = if (colors.isLight) Color(0xFFA8A298) else Color(0xFF0A0A0A),
            size = size,
            cornerRadius = r
        )
        val pad = 1.5.dp.toPx()
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = if (colors.isLight) {
                    listOf(colors.capTop, colors.capMid, colors.capBottom)
                } else {
                    listOf(Color(0xFF3E3E3E), Color(0xFF222222), Color(0xFF181818))
                }
            ),
            topLeft = Offset(pad, pad),
            size = Size(size.width - pad * 2, size.height - pad * 2),
            cornerRadius = CornerRadius(4.8.dp.toPx())
        )
        drawRoundRect(
            color = if (colors.isLight) Color(0xFF9C968C) else Color(0xFF4D4D4D),
            topLeft = Offset(pad, pad),
            size = Size(size.width - pad * 2, size.height - pad * 2),
            cornerRadius = CornerRadius(4.8.dp.toPx()),
            style = Stroke(width = 0.8.dp.toPx())
        )

        val cx = size.width / 2f
        val cy = size.height / 2f
        val iconH = 8.5.dp.toPx()
        val tint = if (colors.isLight) colors.accentText else WarmHardwareAmber

        when (iconType) {
            MiniTransportIconType.PREV -> {
                val leftTri = Path().apply {
                    moveTo(cx - 6.dp.toPx(), cy)
                    lineTo(cx, cy - iconH / 2f)
                    lineTo(cx, cy + iconH / 2f)
                    close()
                }
                val rightTri = Path().apply {
                    moveTo(cx, cy)
                    lineTo(cx + 6.dp.toPx(), cy - iconH / 2f)
                    lineTo(cx + 6.dp.toPx(), cy + iconH / 2f)
                    close()
                }
                drawPath(leftTri, color = tint)
                drawPath(rightTri, color = tint)
            }

            MiniTransportIconType.NEXT -> {
                val leftTri = Path().apply {
                    moveTo(cx, cy)
                    lineTo(cx - 6.dp.toPx(), cy - iconH / 2f)
                    lineTo(cx - 6.dp.toPx(), cy + iconH / 2f)
                    close()
                }
                val rightTri = Path().apply {
                    moveTo(cx + 6.dp.toPx(), cy)
                    lineTo(cx, cy - iconH / 2f)
                    lineTo(cx, cy + iconH / 2f)
                    close()
                }
                drawPath(leftTri, color = tint)
                drawPath(rightTri, color = tint)
            }

            MiniTransportIconType.PLAY_PAUSE -> {
                if (isPlaying) {
                    val barW = 2.4.dp.toPx()
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(cx - 4.2.dp.toPx(), cy - iconH / 2f),
                        size = Size(barW, iconH),
                        cornerRadius = CornerRadius(0.8.dp.toPx())
                    )
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(cx + 1.8.dp.toPx(), cy - iconH / 2f),
                        size = Size(barW, iconH),
                        cornerRadius = CornerRadius(0.8.dp.toPx())
                    )
                } else {
                    val playTri = Path().apply {
                        moveTo(cx - 3.5.dp.toPx(), cy - iconH / 2f)
                        lineTo(cx + 4.8.dp.toPx(), cy)
                        lineTo(cx - 3.5.dp.toPx(), cy + iconH / 2f)
                        close()
                    }
                    drawPath(playTri, color = tint)
                }
            }
        }
    }
}

/**
 * Square album/artist thumbnail that loads album artwork lazily on-demand via
 * `LaunchedEffect(song.albumId)` (`rememberLazyAlbumArt`) capped at 128x128 in the shared
 * 12 MB `LruCache<Long, ImageBitmap>`, and cancels pending loads when scrolled off-screen.
 * When no embedded/MediaStore thumbnail exists, renders cached procedural sleeve art.
 */
@Composable
fun LibraryThumbnailCanvas(
    song: AudioTrack?,
    title: String,
    artist: String,
    album: String,
    seedId: Long,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val lazyThumbnail by rememberLazyAlbumArt(
        song = song,
        maxDimensionPx = AlbumArtCacheManager.LIST_THUMBNAIL_MAX_PX,
        enabled = true
    )
    val textMeasurer = rememberTextMeasurer()

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .border(0.8.dp, if (colors.isLight) colors.panelBorder else Color(0xFF3A3A3A), RoundedCornerShape(4.dp))
    ) {
        val loadedThumb = lazyThumbnail
        if (loadedThumb != null) {
            Image(
                bitmap = loadedThumb,
                contentDescription = album,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val wPx = size.width.roundToInt().coerceAtLeast(2)
                        val hPx = size.height.roundToInt().coerceAtLeast(2)
                        val miniBitmap = createCachedImageBitmap(
                            widthPx = wPx,
                            heightPx = hPx,
                            density = Density(density, fontScale)
                        ) {
                            drawMiniSleeveArt(
                                title = title,
                                artist = artist,
                                album = album,
                                seedId = seedId,
                                textMeasurer = textMeasurer
                            )
                        }
                        onDrawBehind {
                            drawImage(miniBitmap)
                        }
                    }
            )
        }
    }
}

private fun DrawScope.drawMiniSleeveArt(
    title: String,
    artist: String,
    album: String,
    seedId: Long,
    textMeasurer: TextMeasurer
) {
    val w = size.width
    val h = size.height

    when {
        album.contains("LONDON CALLING") || title.contains("LONDON CALLING") || artist.contains("CLASH") -> {
            // Iconic London Calling mini sleeve: monochrome concert stage + coral left strip + green bottom strip
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFE0E0E0), Color(0xFF707070), Color(0xFF141414)),
                    center = Offset(w * 0.55f, h * 0.45f),
                    radius = w * 0.7f
                )
            )
            // Guitarist silhouette
            val fig = Path().apply {
                moveTo(w * 0.35f, h * 0.78f)
                lineTo(w * 0.50f, h * 0.35f)
                lineTo(w * 0.68f, h * 0.25f)
                lineTo(w * 0.62f, h * 0.75f)
                close()
            }
            drawPath(fig, color = Color(0xFF111111))
            // Coral pink vertical L-O-N-D-O-N blocks along left edge
            drawRect(
                color = Color(0xFFE86A58),
                topLeft = Offset(w * 0.06f, h * 0.08f),
                size = Size(w * 0.14f, h * 0.68f)
            )
            // Clash green C-A-L-L-I-N-G strip along bottom
            drawRect(
                color = Color(0xFF147A4B),
                topLeft = Offset(w * 0.06f, h * 0.80f),
                size = Size(w * 0.88f, h * 0.14f)
            )
        }

        artist.contains("PINK FLOYD") || album.contains("WALL") -> {
            // White brick wall cover
            drawRect(color = Color(0xFFF0EFEA))
            val brickRows = 5
            val rowH = h / brickRows
            for (r in 0..brickRows) {
                drawLine(
                    color = Color(0xFF8A8A8A),
                    start = Offset(0f, r * rowH),
                    end = Offset(w, r * rowH),
                    strokeWidth = 1f
                )
            }
            val wallStyle = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Black,
                fontSize = 6.5.sp,
                color = Color(0xFF1B1B1B)
            )
            val measured = textMeasurer.measure("PINK\nFLOYD", wallStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset((w - measured.size.width) / 2f, (h - measured.size.height) / 2f)
            )
        }

        artist.contains("CURE") || title.contains("FOREST") -> {
            // Atmospheric monochrome misty forest sleeve
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFFE8E8E8), Color(0xFF7A7A7A), Color(0xFF181818))
                )
            )
            for (i in 1..4) {
                val tx = w * (0.2f * i)
                drawLine(
                    color = Color(0xFF121212).copy(alpha = 0.7f),
                    start = Offset(tx, h * 0.1f),
                    end = Offset(tx, h * 0.9f),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        else -> {
            // Classic high-contrast vintage vinyl sleeve with geometric emblem
            val palette = listOf(
                Color(0xFFD96528),
                Color(0xFFC8A050),
                Color(0xFF4A789C),
                Color(0xFF9C4A4A),
                Color(0xFF4A8C6F)
            )
            val accent = palette[(kotlin.math.abs(seedId) % palette.size).toInt()]
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF2A2A2A), Color(0xFF121212))
                )
            )
            drawCircle(
                color = accent,
                radius = w * 0.34f,
                center = Offset(w / 2f, h / 2f)
            )
            drawCircle(
                color = Color(0xFF141414),
                radius = w * 0.12f,
                center = Offset(w / 2f, h / 2f)
            )
            val initStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 7.sp,
                color = Color(0xFFE5E5E5)
            )
            val tag = artist.take(6)
            val measured = textMeasurer.measure(tag, initStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset((w - measured.size.width) / 2f, h * 0.06f)
            )
        }
    }
}

/**
 * Minimalist vector instrument/audio icon drawn on Canvas for the GENRE screen cards
 * (Electric Guitar for ROCK, Saxophone for JAZZ, Synthesizer Keyboard for ELECTRONIC,
 * Mixing Matrix for POP, Silhouette/Mic for HIP HOP, Acoustic Guitar for BLUES, Strings for CLASSICAL).
 */
@Composable
private fun GenreInstrumentIconCanvas(
    genreName: String,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .border(0.9.dp, Color(0xFF444444), RoundedCornerShape(5.dp))
    ) {
        val w = size.width
        val h = size.height

        // Metallic brushed instrument tile background
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF9A8B7A), Color(0xFF4A423A), Color(0xFF1A1816)),
                center = Offset(w * 0.45f, h * 0.45f),
                radius = w * 0.72f
            )
        )

        val upper = genreName.uppercase()
        when {
            upper.contains("JAZZ") -> {
                // Vector Saxophone silhouette
                val saxPath = Path().apply {
                    moveTo(w * 0.30f, h * 0.16f)
                    lineTo(w * 0.40f, h * 0.22f)
                    lineTo(w * 0.62f, h * 0.72f)
                    cubicTo(w * 0.66f, h * 0.86f, w * 0.78f, h * 0.84f, w * 0.78f, h * 0.65f)
                }
                drawPath(
                    path = saxPath,
                    color = Color(0xFF141414),
                    style = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawCircle(
                    color = Color(0xFF141414),
                    radius = 4.5.dp.toPx(),
                    center = Offset(w * 0.78f, h * 0.62f)
                )
            }

            upper.contains("ELECTRONIC") || upper.contains("SYNTH") -> {
                // Analog Synthesizer Front Panel with Piano Keys & Knobs
                val bodyTop = h * 0.24f
                val bodyH = h * 0.54f
                drawRoundRect(
                    color = Color(0xFF161616),
                    topLeft = Offset(w * 0.10f, bodyTop),
                    size = Size(w * 0.80f, bodyH),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
                // White keyboard keys along bottom half of synth
                val keyTop = bodyTop + bodyH * 0.52f
                val keyH = bodyH * 0.40f
                val keyCount = 7
                val keyW = (w * 0.72f) / keyCount
                for (k in 0 until keyCount) {
                    drawRect(
                        color = Color(0xFFD8CFC2),
                        topLeft = Offset(w * 0.14f + k * keyW, keyTop),
                        size = Size(keyW - 1.2.dp.toPx(), keyH)
                    )
                }
                // Rotary synth knobs on upper half
                for (n in 0..4) {
                    drawCircle(
                        color = WarmHardwareAmber,
                        radius = 1.6.dp.toPx(),
                        center = Offset(w * (0.20f + n * 0.15f), bodyTop + bodyH * 0.26f)
                    )
                }
            }

            upper.contains("POP") -> {
                // Studio Sequencer / Matrix Grid
                drawRoundRect(
                    color = Color(0xFF161616),
                    topLeft = Offset(w * 0.12f, h * 0.16f),
                    size = Size(w * 0.76f, h * 0.68f),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
                for (r in 0..3) {
                    for (c in 0..4) {
                        drawRect(
                            color = if ((r + c) % 2 == 0) Color(0xFFD8CFC2) else WarmHardwareAmber,
                            topLeft = Offset(w * (0.18f + c * 0.14f), h * (0.24f + r * 0.14f)),
                            size = Size(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }
            }

            upper.contains("HIP") || upper.contains("VOCAL") -> {
                // Vocalist / Hat Silhouette
                drawCircle(
                    color = Color(0xFF141414),
                    radius = w * 0.16f,
                    center = Offset(w * 0.50f, h * 0.36f)
                )
                val shoulders = Path().apply {
                    moveTo(w * 0.22f, h * 0.88f)
                    cubicTo(w * 0.25f, h * 0.56f, w * 0.75f, h * 0.56f, w * 0.78f, h * 0.88f)
                    close()
                }
                drawPath(shoulders, color = Color(0xFF141414))
            }

            else -> {
                // Electric / Blues Guitar angled diagonally from bottom-left to top-right
                val bodyCenter = Offset(w * 0.36f, h * 0.64f)
                drawCircle(
                    color = Color(0xFF141414),
                    radius = w * 0.22f,
                    center = bodyCenter
                )
                drawCircle(
                    color = Color(0xFF141414),
                    radius = w * 0.16f,
                    center = Offset(w * 0.48f, h * 0.52f)
                )
                // Neck extending to top-right headstock
                drawLine(
                    color = Color(0xFF141414),
                    start = bodyCenter,
                    end = Offset(w * 0.84f, h * 0.16f),
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // White pickguard highlight
                drawCircle(
                    color = Color(0xFFD8CFC2),
                    radius = w * 0.08f,
                    center = Offset(bodyCenter.x + 2.dp.toPx(), bodyCenter.y - 2.dp.toPx())
                )
            }
        }
    }
}
