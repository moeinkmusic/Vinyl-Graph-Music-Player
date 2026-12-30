package com.example.audio

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

enum class SleepTimerMinutes(
    val minutes: Int,
    val label: String,
    val showNumberLabel: Boolean,
    val readoutText: String
) {
    OFF(0, "OFF", true, "OFF"),
    MIN_10(10, "10", true, "10 MIN"),
    MIN_20(20, "20", true, "20 MIN"),
    MIN_30(30, "30", true, "30 MIN"),
    MIN_40(40, "40", true, "40 MIN"),
    MIN_50(50, "50", true, "50 MIN"),
    MIN_60(60, "60", true, "60 MIN"),
    MIN_70(70, "70", true, "70 MIN"),
    MIN_80(80, "80", true, "80 MIN")
}

enum class EqPreset(
    val displayName: String,
    val preampDb: Float,
    // 12 bands: 32Hz, 64Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 12kHz, 14kHz, 16kHz
    val bandLevelsDb: List<Float>,
    val isBuiltIn: Boolean = true
) {
    FLAT("FLAT", 0f, listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    BASS_BOOST("BASS BOOST", 2.0f, listOf(7f, 6f, 5f, 3f, 1f, 0f, 0f, 0f, 1f, 1f, 2f, 2f)),
    TREBLE_BOOST("TREBLE BOOST", 1.5f, listOf(-1f, -1f, 0f, 0f, 1f, 2f, 3f, 5f, 6f, 7f, 7f, 8f)),
    ELECTRO("ELECTRO", 1.5f, listOf(6f, 5f, 3f, 0f, -2f, -1f, 1f, 3f, 4f, 5f, 6f, 6f)),
    ROCK("ROCK", 1.5f, listOf(5f, 4f, 3f, 1f, -1f, -2f, 0f, 2f, 4f, 5f, 5f, 6f)),
    POP("POP", 1.0f, listOf(-1f, 1f, 2f, 4f, 4f, 3f, 2f, 1f, 0f, -1f, -1f, -2f)),
    JAZZ("JAZZ", 1.0f, listOf(3f, 3f, 2f, 1f, -1f, 1f, 2f, 3f, 3f, 4f, 4f, 4f)),
    RAP("RAP", 2.0f, listOf(6f, 6f, 4f, 2f, -1f, -1f, 1f, 2f, 3f, 4f, 4f, 5f)),
    COUNTRY("COUNTRY", 1.0f, listOf(2f, 2f, 1f, 1f, 1f, 2f, 3f, 3f, 2f, 2f, 1f, 1f)),
    CLASSICAL("CLASSICAL", 1.0f, listOf(4f, 3f, 2f, 1f, -1f, 0f, 1f, 2f, 3f, 4f, 5f, 5f)),
    AUDIOBOOK("AUDIOBOOK", 2.0f, listOf(-7f, -6f, -4f, -1f, 2f, 5f, 6f, 5f, 3f, 0f, -2f, -3f)),
    MODIFIED("MODIFIED", 0f, listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), isBuiltIn = false);

    val label: String
        get() = displayName

    companion object {
        val builtInPresets: List<EqPreset>
            get() = entries.filter { it.isBuiltIn }
    }
}

data class CustomEqProfile(
    val name: String,
    val preampDb: Float,
    val bandLevelsDb: List<Float>
)

data class EqBandState(
    val bandIndex: Int,
    val centerFreqHz: Int,
    val freqLabel: String,
    val levelDb: Float, // -12f to +12f dB
    val minLevelDb: Float = -12f,
    val maxLevelDb: Float = 12f
)

private val TWELVE_BAND_FREQS = listOf(
    32 to "32Hz",
    64 to "64Hz",
    125 to "125Hz",
    250 to "250Hz",
    500 to "500Hz",
    1000 to "1kHz",
    2000 to "2kHz",
    4000 to "4kHz",
    8000 to "8kHz",
    12000 to "12kHz",
    14000 to "14kHz",
    16000 to "16kHz"
)

fun buildTwelveEqBands(levelsDb: List<Float>): List<EqBandState> {
    return TWELVE_BAND_FREQS.mapIndexed { index, (freq, label) ->
        EqBandState(
            bandIndex = index,
            centerFreqHz = freq,
            freqLabel = label,
            levelDb = levelsDb.getOrElse(index) { 0f }.coerceIn(-12f, 12f)
        )
    }
}

data class PlayerUiState(
    val allTracks: List<AudioTrack> = emptyList(),
    val activeQueue: List<AudioTrack> = emptyList(),
    val activeQueueContext: String = "ALL_SONGS",
    val currentTrack: AudioTrack? = null,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 105_000L, // Initial/seek snapshot without per-second StateFlow emissions
    val seekGeneration: Int = 0,
    val durationMs: Long = 200_000L,        // 03:20 on reference track
    val repeatOption: RepeatOption = RepeatOption.DONT_REPEAT,
    val isRepeatDialogVisible: Boolean = false,
    val isTrackOptionsDialogVisible: Boolean = false,
    val isAddToPlaylistDialogVisible: Boolean = false,
    val isCreatePlaylistDialogVisible: Boolean = false,
    val renamingPlaylistId: String? = null,
    val isDeleteConfirmDialogVisible: Boolean = false,
    val activeBrowseCategory: BrowseCategory = BrowseCategory.NONE,
    val activeDrillDown: LibraryDrillDown? = null,
    val lastOpenedLibraryRoute: LastOpenedLibraryRoute = LastOpenedLibraryRoute(),
    val playlists: List<CustomPlaylist> = emptyList(),
    val isSettingsVisible: Boolean = false,
    val isThemesScreenVisible: Boolean = false,
    val isAboutUsVisible: Boolean = false,
    val isScanFoldersVisible: Boolean = false,
    val customScanFolders: List<CustomScanFolder> = emptyList(),
    // 12-Band Hardware Equalizer & Preamp State
    val isEqVisible: Boolean = false,
    val isEqPresetsDialogVisible: Boolean = false,
    val isEqEnabled: Boolean = true,
    val preampDb: Float = 0f, // -12f to +12f dB
    val eqBands: List<EqBandState> = buildTwelveEqBands(EqPreset.FLAT.bandLevelsDb),
    val selectedEqPreset: EqPreset = EqPreset.FLAT,
    val activeCustomPresetName: String? = null,
    val customEqProfiles: List<CustomEqProfile> = emptyList(),
    val isEqSaveLedLit: Boolean = false,
    val eqSaveStatusMessage: String? = null,
    // Effects & DSP State (Tab 2)
    val bassDb: Float = 0f,           // -12f to +12f dB (80 Hz Low-Shelf)
    val midsDb: Float = 0f,           // -12f to +12f dB (1.0 kHz Peaking Q=1.0)
    val trebleDb: Float = 0f,         // -12f to +12f dB (8.0 kHz High-Shelf)
    val compressorAmount: Float = 0f, // 0f (OFF) to 10f (MAX)
    val balance: Float = 0f,              // -1f (Left) to 0f (Center) to +1f (Right)
    val effectsSpeedRpm: Int = 45,        // 33, 45 (default 1.0x), or 78 RPM
    val effectsBypassEnabled: Boolean = false, // Bypasses only Effects & DSP (not 12-band EQ)
    val monoEnabled: Boolean = false,     // Stereo-to-mono L/R average downmix
    val hasAudioPermission: Boolean = false,
    val isUsingDeviceLibrary: Boolean = false,
    val highContrastLeds: Boolean = true,
    // Persisted Hardware Settings
    val selectedTheme: ThemeId = ThemeId.CLASSIC_DARK,
    val isLightTheme: Boolean = false,
    val gaplessPlayback: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val powerSavingEnabled: Boolean = false,
    val showAlbumArtOnVinyl: Boolean = true,
    val vinylSpeedRpm: Int = 33, // 33 or 45
    val sleepTimerOption: SleepTimerMinutes = SleepTimerMinutes.OFF,
    val sleepTimerRemainingSec: Int = 0,
    val widgetOpacityPercent: Int = 100, // 0% Transparent to 100% Solid
    val isScanLedFlashing: Boolean = false
) {
    val activeEqPresetDisplayName: String
        get() = activeCustomPresetName ?: selectedEqPreset.displayName
}

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val PREFS_NAME = "turntable_hardware_prefs"
        private const val KEY_LIGHT_THEME = "is_light_theme"
        private const val KEY_SELECTED_THEME = "selected_theme_id"
        private const val KEY_GAPLESS = "gapless_playback"
        private const val KEY_HAPTICS = "haptic_feedback"
        private const val KEY_POWER_SAVING = "power_saving"
        private const val KEY_SHOW_ALBUM_ART = "show_album_art_on_vinyl"
        private const val KEY_VINYL_SPEED = "vinyl_speed_rpm"
        private const val KEY_SLEEP_TIMER = "sleep_timer_minutes"
        private const val KEY_CUSTOM_SCAN_FOLDERS = "custom_scan_folders_json"

        // Equalizer & Preamp Persistence Keys
        private const val KEY_EQ_ENABLED = "eq_enabled"
        private const val KEY_EQ_PRESET = "eq_selected_preset"
        private const val KEY_EQ_ACTIVE_CUSTOM_NAME = "eq_active_custom_name"
        private const val KEY_EQ_CUSTOM_PROFILES_JSON = "eq_custom_profiles_json"
        private const val KEY_EQ_PREAMP_DB = "eq_preamp_db"
        private const val KEY_EQ_BAND_PREFIX = "eq_12band_db_"
        private const val KEY_EQ_SAVED_CUSTOM_FLAG = "eq_has_saved_custom"
        private const val KEY_EQ_SAVED_PREAMP_DB = "eq_saved_preamp_db"
        private const val KEY_EQ_SAVED_BAND_PREFIX = "eq_saved_12band_db_"

        // Effects & DSP Persistence Keys (Tab 2)
        private const val KEY_DSP_BASS_DB = "dsp_bass_db"
        private const val KEY_DSP_MIDS_DB = "dsp_mids_db"
        private const val KEY_DSP_TREBLE_DB = "dsp_treble_db"
        private const val KEY_DSP_COMPRESSOR = "dsp_compressor_amount"
        private const val KEY_DSP_BALANCE = "dsp_balance"
        private const val KEY_DSP_SPEED_RPM = "dsp_speed_rpm"
        private const val KEY_DSP_EFFECTS_BYPASS = "dsp_effects_bypass"
        private const val KEY_DSP_MONO_ENABLED = "dsp_mono_enabled"

        // Last Played Track, Active Queue Context & Position Persistence Keys
        private const val KEY_LAST_TRACK_ID = "last_played_track_id"
        private const val KEY_LAST_TRACK_URI = "last_played_track_uri"
        private const val KEY_LAST_QUEUE_CONTEXT = "last_played_queue_context"
        private const val KEY_LAST_POSITION_MS = "last_played_position_ms"
        private const val KEY_REPEAT_OPTION = "repeat_option_name"

        // Reference-Only Custom Playlists Metadata Key (Zero Audio File Duplication)
        private const val KEY_CUSTOM_PLAYLISTS_JSON = "custom_playlists_ref_json"
        const val FAVORITES_PLAYLIST_ID = "playlist_favorites"
    }

    private val prefs by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        getApplication<Application>().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val repository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AudioRepository(getApplication<Application>())
    }
    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    // Hoisted & retained LazyListState instances for each of the browser screens + playlists + detail drill-down
    val allSongsListState = LazyListState()
    val artistListState = LazyListState()
    val albumListState = LazyListState()
    val titleListState = LazyListState()
    val genreListState = LazyListState()
    val playlistsListState = LazyListState()
    val drillDownListState = LazyListState()

    // Hoisted & retained LazyGridState instances for 2-column landscape library views
    val allSongsGridState = LazyGridState()
    val artistGridState = LazyGridState()
    val albumGridState = LazyGridState()
    val titleGridState = LazyGridState()
    val genreGridState = LazyGridState()
    val drillDownGridState = LazyGridState()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var sleepTimerJob: Job? = null
    private var loadInitialJob: Job? = null
    @Volatile private var isDeviceScanInProgress: Boolean = false
    @Volatile private var initialLoadCompleted: Boolean = false
    @Volatile private var pendingPermissionRefresh: Boolean = false
    @Volatile private var externalOpenWithActive: Boolean = false
    @Volatile private var pendingExternalPlayUri: Uri? = null
    private var isUiInForeground: Boolean = true
    private var simulatedPositionMs: Long = 105_000L
    private var lastSimulatedPollElapsedMs: Long = 0L
    private var lastPositionPersistElapsedMs: Long = 0L

    private fun loadPersistedInitialState(): PlayerUiState {
        val legacyLight = prefs.getBoolean(KEY_LIGHT_THEME, false)
        val savedTheme = ThemeId.fromStorageKey(
            raw = prefs.getString(KEY_SELECTED_THEME, null),
            fallbackIsLight = legacyLight
        )
        val isLight = savedTheme.usesLightChrome
        val gapless = prefs.getBoolean(KEY_GAPLESS, true)
        val haptics = prefs.getBoolean(KEY_HAPTICS, true)
        val powerSaving = prefs.getBoolean(KEY_POWER_SAVING, false)
        val showArt = prefs.getBoolean(KEY_SHOW_ALBUM_ART, true)
        val speed = prefs.getInt(KEY_VINYL_SPEED, 33).let { if (it == 45) 45 else 33 }
        val savedSleepMin = prefs.getInt(KEY_SLEEP_TIMER, 0)
        val sleepOption = SleepTimerMinutes.entries.find { it.minutes == savedSleepMin }
            ?: SleepTimerMinutes.OFF

        val savedRepeatName = prefs.getString(KEY_REPEAT_OPTION, RepeatOption.DONT_REPEAT.name)
        val repeatOption = RepeatOption.entries.find { it.name == savedRepeatName }
            ?: RepeatOption.DONT_REPEAT
        val savedQueueContext = prefs.getString(KEY_LAST_QUEUE_CONTEXT, "ALL_SONGS") ?: "ALL_SONGS"

        PlaybackService.setGaplessEnabled(gapless)
        PlaybackService.setRepeatOption(repeatOption)

        val savedFolders = loadPersistedCustomFolders()
        val savedCustomProfiles = loadPersistedCustomEqProfiles()

        val eqEnabled = prefs.getBoolean(KEY_EQ_ENABLED, true)
        val hasSavedCustom = prefs.getBoolean(KEY_EQ_SAVED_CUSTOM_FLAG, false)
        val savedPresetName = prefs.getString(KEY_EQ_PRESET, EqPreset.FLAT.name)
        val preset = when (savedPresetName) {
            "CUSTOM" -> EqPreset.MODIFIED
            else -> EqPreset.entries.find { it.name == savedPresetName } ?: EqPreset.FLAT
        }
        val activeCustomName = prefs.getString(KEY_EQ_ACTIVE_CUSTOM_NAME, null)
            ?.takeIf { name -> savedCustomProfiles.any { it.name.equals(name, ignoreCase = true) } }

        val defaultCurve = preset.bandLevelsDb
        val loadedBandsDb = (0 until TWELVE_BAND_FREQS.size).map { idx ->
            val fallbackDb = defaultCurve.getOrElse(idx) { 0f }
            if (prefs.contains("$KEY_EQ_BAND_PREFIX$idx")) {
                prefs.getFloat("$KEY_EQ_BAND_PREFIX$idx", fallbackDb).coerceIn(-12f, 12f)
            } else if (hasSavedCustom && prefs.contains("$KEY_EQ_SAVED_BAND_PREFIX$idx")) {
                prefs.getFloat("$KEY_EQ_SAVED_BAND_PREFIX$idx", fallbackDb).coerceIn(-12f, 12f)
            } else {
                fallbackDb
            }
        }
        val loadedPreampDb = if (prefs.contains(KEY_EQ_PREAMP_DB)) {
            prefs.getFloat(KEY_EQ_PREAMP_DB, preset.preampDb).coerceIn(-12f, 12f)
        } else if (hasSavedCustom) {
            prefs.getFloat(KEY_EQ_SAVED_PREAMP_DB, 0f).coerceIn(-12f, 12f)
        } else {
            preset.preampDb
        }

        val loadedBassDb = prefs.getFloat(KEY_DSP_BASS_DB, 0f).coerceIn(-12f, 12f)
        val loadedMidsDb = prefs.getFloat(KEY_DSP_MIDS_DB, 0f).coerceIn(-12f, 12f)
        val loadedTrebleDb = prefs.getFloat(KEY_DSP_TREBLE_DB, 0f).coerceIn(-12f, 12f)
        val loadedCompressor = prefs.getFloat(KEY_DSP_COMPRESSOR, 0f).coerceIn(0f, 10f)
        val loadedBalance = prefs.getFloat(KEY_DSP_BALANCE, 0f).coerceIn(-1f, 1f)
        val loadedSpeedRpm = prefs.getInt(KEY_DSP_SPEED_RPM, 45).let {
            if (it == 33 || it == 78) it else 45
        }
        val loadedEffectsBypass = prefs.getBoolean(KEY_DSP_EFFECTS_BYPASS, false)
        val loadedMonoEnabled = prefs.getBoolean(KEY_DSP_MONO_ENABLED, false)

        PlaybackService.updateDspState(
            enabled = eqEnabled,
            preampDb = loadedPreampDb,
            bandLevelsDb = loadedBandsDb
        )
        PlaybackService.updateEffectsState(
            balance = loadedBalance,
            tone = 0f,
            bassDb = loadedBassDb,
            midsDb = loadedMidsDb,
            trebleDb = loadedTrebleDb,
            compressorAmount = loadedCompressor,
            limitsEnabled = false,
            effectsBypass = loadedEffectsBypass,
            monoEnabled = loadedMonoEnabled
        )
        PlaybackService.setEffectsSpeedRpm(loadedSpeedRpm)

        val savedWidgetOpacity = com.example.widget.TurntableWidgetRenderer.getGlobalWidgetOpacityPercent(
            getApplication()
        )
        val savedPlaylists = loadPersistedCustomPlaylists()

        return PlayerUiState(
            activeQueueContext = savedQueueContext,
            repeatOption = repeatOption,
            playlists = savedPlaylists,
            selectedTheme = savedTheme,
            isLightTheme = isLight,
            gaplessPlayback = gapless,
            hapticFeedbackEnabled = haptics,
            powerSavingEnabled = powerSaving,
            showAlbumArtOnVinyl = showArt,
            vinylSpeedRpm = speed,
            sleepTimerOption = sleepOption,
            sleepTimerRemainingSec = sleepOption.minutes * 60,
            widgetOpacityPercent = savedWidgetOpacity,
            customScanFolders = savedFolders,
            isEqEnabled = eqEnabled,
            preampDb = loadedPreampDb,
            eqBands = buildTwelveEqBands(loadedBandsDb),
            selectedEqPreset = preset,
            activeCustomPresetName = activeCustomName,
            customEqProfiles = savedCustomProfiles,
            isEqSaveLedLit = hasSavedCustom || savedCustomProfiles.isNotEmpty(),
            bassDb = loadedBassDb,
            midsDb = loadedMidsDb,
            trebleDb = loadedTrebleDb,
            compressorAmount = loadedCompressor,
            balance = loadedBalance,
            effectsSpeedRpm = loadedSpeedRpm,
            effectsBypassEnabled = loadedEffectsBypass,
            monoEnabled = loadedMonoEnabled
        )
    }

    /**
     * Loads reference-only custom playlists from SharedPreferences JSON.
     * Stores exclusively playlist ID, title, creation timestamp, and ordered song.id / URI references
     * (never duplicates or copies audio files on device storage).
     */
    private fun loadPersistedCustomPlaylists(): List<CustomPlaylist> {
        val rawJson = prefs.getString(KEY_CUSTOM_PLAYLISTS_JSON, null)
        val result = mutableListOf<CustomPlaylist>()
        if (!rawJson.isNullOrBlank()) {
            try {
                val array = JSONArray(rawJson)
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val title = obj.optString("title", "").trim().uppercase()
                    if (id.isEmpty() || title.isEmpty()) continue
                    val createdAt = obj.optLong("createdAtEpochMs", System.currentTimeMillis())
                    val savedLabel = obj.optString("createdDateLabel", "").ifBlank {
                        formatPlaylistCreationDate(createdAt)
                    }
                    val isFav = obj.optBoolean("isFavorites", id == FAVORITES_PLAYLIST_ID)
                    val idsJson = obj.optJSONArray("trackIds")
                    val trackIds = mutableListOf<Long>()
                    if (idsJson != null) {
                        for (k in 0 until idsJson.length()) {
                            trackIds.add(idsJson.optLong(k))
                        }
                    }
                    val urisJson = obj.optJSONArray("trackUris")
                    val trackUris = mutableListOf<String>()
                    if (urisJson != null) {
                        for (k in 0 until urisJson.length()) {
                            val u = urisJson.optString(k, "")
                            if (u.isNotBlank()) trackUris.add(u)
                        }
                    }
                    result.add(
                        CustomPlaylist(
                            id = id,
                            title = title,
                            createdAtEpochMs = createdAt,
                            createdDateLabel = savedLabel,
                            trackIds = trackIds,
                            trackUriStrings = trackUris,
                            isFavorites = isFav
                        )
                    )
                }
            } catch (_: Exception) {
            }
        }
        // Ensure a default FAVORITES playlist exists so the user always has FAVORITES out of the box
        if (result.none { it.isFavorites || it.id == FAVORITES_PLAYLIST_ID }) {
            val now = System.currentTimeMillis()
            result.add(
                0,
                CustomPlaylist(
                    id = FAVORITES_PLAYLIST_ID,
                    title = "FAVORITES",
                    createdAtEpochMs = now,
                    createdDateLabel = formatPlaylistCreationDate(now),
                    trackIds = emptyList(),
                    trackUriStrings = emptyList(),
                    isFavorites = true
                )
            )
        }
        return result
    }

    private fun savePersistedCustomPlaylists(playlists: List<CustomPlaylist>) {
        val snapshot = playlists.toList()
        viewModelScope.launch(Dispatchers.IO) {
            val array = JSONArray()
            snapshot.forEach { pl ->
                val idsArr = JSONArray()
                pl.trackIds.forEach { idsArr.put(it) }
                val urisArr = JSONArray()
                pl.trackUriStrings.forEach { urisArr.put(it) }
                val obj = JSONObject().apply {
                    put("id", pl.id)
                    put("title", pl.title)
                    put("createdAtEpochMs", pl.createdAtEpochMs)
                    put("createdDateLabel", pl.createdDateLabel)
                    put("isFavorites", pl.isFavorites)
                    put("trackIds", idsArr)
                    put("trackUris", urisArr)
                }
                array.put(obj)
            }
            prefs.edit().putString(KEY_CUSTOM_PLAYLISTS_JSON, array.toString()).apply()
        }
    }

    fun resolvePlaylistTracks(
        playlist: CustomPlaylist,
        allTracks: List<AudioTrack> = _uiState.value.allTracks
    ): List<AudioTrack> {
        if (allTracks.isEmpty()) return emptyList()
        val byId = allTracks.associateBy { it.id }
        val byUri = allTracks.associateBy { it.uri.toString() }
        val resolved = mutableListOf<AudioTrack>()
        val seenIds = HashSet<Long>()

        val count = maxOf(playlist.trackIds.size, playlist.trackUriStrings.size)
        for (i in 0 until count) {
            val idCandidate = playlist.trackIds.getOrNull(i)
            val uriCandidate = playlist.trackUriStrings.getOrNull(i)
            val track = (if (idCandidate != null) byId[idCandidate] else null)
                ?: (if (!uriCandidate.isNullOrBlank()) byUri[uriCandidate] else null)
            if (track != null && seenIds.add(track.id)) {
                resolved.add(track)
            }
        }
        return resolved
    }

    private fun loadPersistedCustomEqProfiles(): List<CustomEqProfile> {
        val rawJson = prefs.getString(KEY_EQ_CUSTOM_PROFILES_JSON, null) ?: return emptyList()
        val result = mutableListOf<CustomEqProfile>()
        val legacy7Freqs = listOf(60, 150, 400, 1000, 3000, 8000, 15000)
        try {
            val array = JSONArray(rawJson)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim().uppercase()
                if (name.isEmpty()) continue
                val preamp = obj.optDouble("preampDb", 0.0).toFloat().coerceIn(-12f, 12f)
                val bandsArr = obj.optJSONArray("bands")
                val bands = when {
                    bandsArr != null && bandsArr.length() == TWELVE_BAND_FREQS.size -> {
                        (0 until TWELVE_BAND_FREQS.size).map { idx ->
                            bandsArr.optDouble(idx, 0.0).toFloat().coerceIn(-12f, 12f)
                        }
                    }
                    bandsArr != null && bandsArr.length() == 7 -> {
                        // Migrate legacy 7-band custom profiles smoothly onto the 12-band frequencies
                        val legacyBands = (0 until 7).map { idx ->
                            EqBandState(
                                bandIndex = idx,
                                centerFreqHz = legacy7Freqs[idx],
                                freqLabel = "",
                                levelDb = bandsArr.optDouble(idx, 0.0).toFloat().coerceIn(-12f, 12f)
                            )
                        }
                        val legacyLogs = legacyBands.map { ln(it.centerFreqHz.toDouble()) }
                        TWELVE_BAND_FREQS.map { (freq, _) ->
                            interpolateLogFrequencyDb(
                                targetLogFreq = ln(freq.toDouble()),
                                uiLogFreqs = legacyLogs,
                                uiBands = legacyBands
                            ).coerceIn(-12f, 12f)
                        }
                    }
                    else -> List(TWELVE_BAND_FREQS.size) { 0f }
                }
                result.add(
                    CustomEqProfile(
                        name = name,
                        preampDb = preamp,
                        bandLevelsDb = bands
                    )
                )
            }
        } catch (_: Exception) {
        }
        return result
    }

    private fun savePersistedCustomEqProfiles(profiles: List<CustomEqProfile>) {
        val snapshot = profiles.toList()
        viewModelScope.launch(Dispatchers.IO) {
            val array = JSONArray()
            snapshot.forEach { profile ->
                val bandsArr = JSONArray()
                profile.bandLevelsDb.forEach { db -> bandsArr.put(db.toDouble()) }
                val obj = JSONObject().apply {
                    put("name", profile.name)
                    put("preampDb", profile.preampDb.toDouble())
                    put("bands", bandsArr)
                }
                array.put(obj)
            }
            prefs.edit().putString(KEY_EQ_CUSTOM_PROFILES_JSON, array.toString()).apply()
        }
    }

    private fun loadPersistedCustomFolders(): List<CustomScanFolder> {
        val rawJson = prefs.getString(KEY_CUSTOM_SCAN_FOLDERS, null) ?: return emptyList()
        val result = mutableListOf<CustomScanFolder>()
        try {
            val array = JSONArray(rawJson)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val uriStr = obj.optString("uriString", "")
                val displayPath = obj.optString("displayPath", "")
                val relPrefix = obj.optString("relativePathPrefix", "")
                if (uriStr.isNotBlank() && displayPath.isNotBlank()) {
                    result.add(
                        CustomScanFolder(
                            uriString = uriStr,
                            displayPath = displayPath,
                            relativePathPrefix = relPrefix
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return result
    }

    private fun savePersistedCustomFolders(folders: List<CustomScanFolder>) {
        val snapshot = folders.toList()
        viewModelScope.launch(Dispatchers.IO) {
            val array = JSONArray()
            snapshot.forEach { folder ->
                val obj = JSONObject().apply {
                    put("uriString", folder.uriString)
                    put("displayPath", folder.displayPath)
                    put("relativePathPrefix", folder.relativePathPrefix)
                }
                array.put(obj)
            }
            prefs.edit().putString(KEY_CUSTOM_SCAN_FOLDERS, array.toString()).apply()
        }
    }

    private fun persistPlaybackSnapshotAsync(
        track: AudioTrack? = _uiState.value.currentTrack,
        queueContext: String = _uiState.value.activeQueueContext,
        positionMs: Long = _uiState.value.currentPositionMs,
        updateWidgets: Boolean = true
    ) {
        if (track == null) return
        val safePos = positionMs.coerceIn(0L, track.durationMs.coerceAtLeast(0L))
        val state = _uiState.value
        val dur = state.durationMs.coerceAtLeast(1000L)
        val frac = (safePos.toFloat() / dur.toFloat()).coerceIn(0.05f, 1f)
        val widgetSnapshot = com.example.widget.WidgetPlaybackSnapshot(
            trackId = track.id,
            trackUriString = track.uri.toString(),
            artist = track.artist,
            title = track.title,
            album = track.album,
            sampleRateText = track.formattedSampleRate,
            bitrateText = track.formattedBitrate,
            isPlaying = state.isPlaying,
            repeatOption = state.repeatOption,
            progressFraction = frac
        )
        viewModelScope.launch(Dispatchers.IO) {
            prefs.edit()
                .putLong(KEY_LAST_TRACK_ID, track.id)
                .putString(KEY_LAST_TRACK_URI, track.uri.toString())
                .putString(KEY_LAST_QUEUE_CONTEXT, queueContext)
                .putLong(KEY_LAST_POSITION_MS, safePos)
                .apply()
            if (updateWidgets) {
                com.example.widget.TurntableWidgetUpdater.updateAllWidgets(
                    context = getApplication(),
                    snapshotOverride = widgetSnapshot
                )
            } else {
                com.example.widget.TurntableWidgetRenderer.saveWidgetPlaybackSnapshot(
                    context = getApplication(),
                    snapshot = widgetSnapshot
                )
            }
        }
    }

    private fun reconstructQueueForContext(
        allTracks: List<AudioTrack>,
        queueContext: String,
        targetTrack: AudioTrack?
    ): Pair<List<AudioTrack>, String> {
        val sortedAll = allTracks.sortedWith { a, b ->
            EnglishAlphabeticalComparator.compare(a.title, b.title)
        }
        if (sortedAll.isEmpty()) return emptyList<AudioTrack>() to "ALL_SONGS"

        val scopedList: List<AudioTrack> = when {
            queueContext.startsWith("ARTIST:") -> {
                val artistName = queueContext.removePrefix("ARTIST:")
                sortedAll.filter {
                    it.artist.ifBlank { "UNKNOWN ARTIST" }.equals(artistName, ignoreCase = true)
                }
            }
            queueContext.startsWith("ALBUM:") -> {
                val albumName = queueContext.removePrefix("ALBUM:")
                sortedAll.filter {
                    it.album.ifBlank { "UNKNOWN ALBUM" }.equals(albumName, ignoreCase = true)
                }
            }
            queueContext.startsWith("GENRE:") -> {
                val genreName = queueContext.removePrefix("GENRE:")
                sortedAll.filter {
                    it.genre.ifBlank { "UNKNOWN GENRE" }.equals(genreName, ignoreCase = true)
                }
            }
            queueContext.startsWith("PLAYLIST:") -> {
                val playlistId = queueContext.removePrefix("PLAYLIST:")
                val playlist = _uiState.value.playlists.find { it.id == playlistId }
                if (playlist != null) {
                    resolvePlaylistTracks(playlist, allTracks)
                } else {
                    emptyList()
                }
            }
            else -> sortedAll
        }

        return if (scopedList.isNotEmpty() && (targetTrack == null || scopedList.any { it.id == targetTrack.id })) {
            scopedList to queueContext
        } else {
            sortedAll to "ALL_SONGS"
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
            val snapshotPos = pollCurrentPositionMs()
            _uiState.update {
                it.copy(
                    isPlaying = isPlaying,
                    currentPositionMs = snapshotPos
                )
            }
            if (isPlaying) {
                applyDspChainToHardware()
                persistPlaybackSnapshotAsync(positionMs = snapshotPos, updateWidgets = true)
            } else {
                persistPlaybackSnapshotAsync(positionMs = snapshotPos, updateWidgets = true)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val state = _uiState.value
            val controller = mediaController

            // 1. In DON'T REPEAT mode, when the current track finishes naturally (MEDIA_ITEM_TRANSITION_REASON_AUTO),
            //    immediately stop/pause at the end of that single track and seek back to 0L on the same track.
            if (state.repeatOption == RepeatOption.DONT_REPEAT &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            ) {
                val currentTrack = state.currentTrack
                val currentIndex = state.activeQueue
                    .indexOfFirst { it.id == currentTrack?.id }
                    .coerceAtLeast(0)
                PlaybackService.updateActiveItemIndex(currentIndex)
                controller?.pause()
                if (controller != null && currentIndex < controller.mediaItemCount) {
                    controller.seekTo(currentIndex, 0L)
                }
                simulatedPositionMs = 0L
                lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        currentPositionMs = 0L,
                        seekGeneration = it.seekGeneration + 1
                    )
                }
                persistPlaybackSnapshotAsync(track = currentTrack, positionMs = 0L)
                return
            }

            val mediaId = mediaItem?.mediaId?.toLongOrNull() ?: return
            if (mediaId == state.currentTrack?.id) {
                // Rewound to the start of the current track
                return
            }

            val currentIdx = controller?.currentMediaItemIndex ?: -1
            val matchedFromIndex = state.activeQueue.getOrNull(currentIdx)?.takeIf { it.id == mediaId }
            val matched = matchedFromIndex
                ?: state.activeQueue.find { it.id == mediaId }
                ?: state.allTracks.find { it.id == mediaId }

            if (matched != null) {
                val resolvedIdx = state.activeQueue.indexOfFirst { it.id == matched.id }.coerceAtLeast(0)
                PlaybackService.updateActiveItemIndex(resolvedIdx)
                onTrackChangedInternal(matched)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val controller = mediaController ?: return
            val state = _uiState.value
            val currentTrack = state.currentTrack
            if (playbackState == Player.STATE_READY && currentTrack != null && !currentTrack.isReferenceSynth) {
                val playerDuration = controller.duration
                if (playerDuration > 0 && playerDuration != C.TIME_UNSET) {
                    _uiState.update { it.copy(durationMs = playerDuration) }
                }
            }
            if (playbackState == Player.STATE_ENDED) {
                if (currentTrack?.isReferenceSynth == true) {
                    handleReferenceSynthTrackEnd()
                } else if (state.repeatOption == RepeatOption.DONT_REPEAT) {
                    // Last track in queue finished naturally in DON'T REPEAT mode:
                    // pause immediately and seek to 0L on that same track.
                    val currentIndex = state.activeQueue
                        .indexOfFirst { it.id == currentTrack?.id }
                        .coerceAtLeast(0)
                    controller.pause()
                    if (currentIndex < controller.mediaItemCount) {
                        controller.seekTo(currentIndex, 0L)
                    } else {
                        controller.seekTo(0L)
                    }
                    simulatedPositionMs = 0L
                    lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
                    _uiState.update {
                        it.copy(
                            isPlaying = false,
                            currentPositionMs = 0L,
                            seekGeneration = it.seekGeneration + 1
                        )
                    }
                    persistPlaybackSnapshotAsync(track = currentTrack, positionMs = 0L)
                }
            }
        }
    }

    init {
        PlaybackService.audioSessionListener = { _ ->
            viewModelScope.launch {
                applyDspChainToHardware()
            }
        }
        PlaybackService.sleepTimerExpiredListener = {
            viewModelScope.launch {
                sleepTimerJob?.cancel()
                sleepTimerJob = null
                mediaController?.pause()
                val snapshotPos = pollCurrentPositionMs()
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        currentPositionMs = snapshotPos,
                        sleepTimerOption = SleepTimerMinutes.OFF,
                        sleepTimerRemainingSec = 0
                    )
                }
                prefs.edit().putInt(KEY_SLEEP_TIMER, 0).apply()
                persistPlaybackSnapshotAsync(positionMs = snapshotPos)
            }
        }
        PlaybackService.widgetActionListener = { action ->
            viewModelScope.launch {
                when (action) {
                    com.example.widget.TurntableWidgetActions.ACTION_PREV -> skipToPrevious()
                    com.example.widget.TurntableWidgetActions.ACTION_PLAY_PAUSE -> togglePlayPause()
                    com.example.widget.TurntableWidgetActions.ACTION_NEXT -> skipToNext()
                    com.example.widget.TurntableWidgetActions.ACTION_TOGGLE_REPEAT -> {
                        val nextRepeat = when (_uiState.value.repeatOption) {
                            RepeatOption.DONT_REPEAT -> RepeatOption.REPEAT_ALL_SONGS
                            RepeatOption.REPEAT_ALL_SONGS -> RepeatOption.REPEAT_SELECTED_TRACK
                            RepeatOption.REPEAT_SELECTED_TRACK -> RepeatOption.REPEAT_ALBUM
                            RepeatOption.REPEAT_ALBUM -> RepeatOption.DONT_REPEAT
                        }
                        selectRepeatOption(nextRepeat)
                    }
                }
            }
        }
        loadInitialJob = viewModelScope.launch(Dispatchers.IO) {
            // Load SharedPreferences & JSON metadata entirely off the Main Thread
            val persisted = loadPersistedInitialState()
            _uiState.update { current ->
                persisted.copy(
                    hasAudioPermission = current.hasAudioPermission,
                    isSettingsVisible = current.isSettingsVisible,
                    isAboutUsVisible = current.isAboutUsVisible,
                    isScanFoldersVisible = current.isScanFoldersVisible,
                    isEqVisible = current.isEqVisible,
                    isEqPresetsDialogVisible = current.isEqPresetsDialogVisible,
                    activeBrowseCategory = current.activeBrowseCategory,
                    activeDrillDown = current.activeDrillDown
                )
            }
            loadInitialTracksInternal(persisted.customScanFolders)
            initialLoadCompleted = true
            val shouldRefreshAfterStart = pendingPermissionRefresh && !_uiState.value.isUsingDeviceLibrary
            pendingPermissionRefresh = false
            withContext(Dispatchers.Main.immediate) {
                initializeMediaController()
                if (persisted.sleepTimerOption != SleepTimerMinutes.OFF) {
                    PlaybackService.scheduleSleepTimer(persisted.sleepTimerOption.minutes)
                    syncSleepTimerUiCountdown()
                }
                if (shouldRefreshAfterStart) {
                    refreshLocalAudioLibrary()
                }
            }
        }
    }

    private fun initializeMediaController() {
        val context = getApplication<Application>()
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.volume = 1.0f
                    controller.addListener(playerListener)
                    syncRepeatModeWithController(controller, _uiState.value.repeatOption)
                    applyDspChainToHardware()
                    val state = _uiState.value
                    val currentQueue = state.activeQueue
                    val hadPendingExternal = pendingExternalPlayUri != null
                    if (currentQueue.isNotEmpty() && (controller.mediaItemCount == 0 || hadPendingExternal)) {
                        val currentId = state.currentTrack?.id
                        val startIdx = currentQueue.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
                        val shouldPlay = state.isPlaying || hadPendingExternal
                        pendingExternalPlayUri = null
                        prepareQueueInPlayer(
                            queue = currentQueue,
                            startIndex = startIdx,
                            startPositionMs = if (hadPendingExternal) 0L else state.currentPositionMs,
                            playWhenReady = shouldPlay
                        )
                    }
                } catch (_: Exception) {
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    private suspend fun loadInitialTracksInternal(customScanFolders: List<CustomScanFolder>) {
        isDeviceScanInProgress = true
        try {
            val synthTracks = repository.ensureBuiltInVinylTracks()
            val deviceTracks = repository.loadDeviceAudioTracks(customScanFolders)
            val rawList = if (deviceTracks.isNotEmpty()) deviceTracks else synthTracks
            val initialList = rawList.sortedWith { a, b ->
                EnglishAlphabeticalComparator.compare(a.title, b.title)
            }

            // If user cold-started the app via "Open With", merge library tracks behind the opened file
            // without interrupting or overwriting active external playback.
            if (externalOpenWithActive) {
                _uiState.update { state ->
                    val current = state.currentTrack
                    val existingUris = state.allTracks.mapTo(mutableSetOf()) { it.uri.toString() }
                    val extras = initialList.filterNot { it.uri.toString() in existingUris }
                    val mergedAll = state.allTracks + extras
                    val mergedQueue = if (state.activeQueue.isNotEmpty()) state.activeQueue else listOfNotNull(current) + extras
                    state.copy(
                        allTracks = mergedAll,
                        activeQueue = mergedQueue,
                        isUsingDeviceLibrary = deviceTracks.isNotEmpty() || state.isUsingDeviceLibrary
                    )
                }
                return
            }

            // Restore last played track, queue context, and playback position from SharedPreferences on IO
            val savedTrackId = prefs.getLong(KEY_LAST_TRACK_ID, -1L)
            val savedTrackUri = prefs.getString(KEY_LAST_TRACK_URI, null)
            val savedQueueContext = prefs.getString(KEY_LAST_QUEUE_CONTEXT, "ALL_SONGS") ?: "ALL_SONGS"
            val savedPositionMs = prefs.getLong(KEY_LAST_POSITION_MS, -1L)

            val matchedSavedTrack = initialList.find { track ->
                (savedTrackId != -1L && track.id == savedTrackId) ||
                    (!savedTrackUri.isNullOrBlank() && track.uri.toString() == savedTrackUri)
            }
            val restoredTrack = matchedSavedTrack ?: initialList.firstOrNull()
            val (restoredQueue, resolvedContext) = reconstructQueueForContext(
                allTracks = initialList,
                queueContext = savedQueueContext,
                targetTrack = restoredTrack
            )

            val startPos = when {
                matchedSavedTrack != null && savedPositionMs >= 0L -> {
                    val maxPos = (matchedSavedTrack.durationMs - 500L).coerceAtLeast(0L)
                    savedPositionMs.coerceIn(0L, maxPos)
                }
                restoredTrack?.isReferenceSynth == true -> 105_000L
                else -> 0L
            }

            simulatedPositionMs = startPos
            lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
            val startIndex = restoredQueue.indexOfFirst { it.id == restoredTrack?.id }.coerceAtLeast(0)
            PlaybackService.updateActiveItemIndex(startIndex)

            _uiState.update {
                it.copy(
                    allTracks = initialList,
                    activeQueue = restoredQueue,
                    activeQueueContext = resolvedContext,
                    currentTrack = restoredTrack,
                    currentPositionMs = startPos,
                    seekGeneration = it.seekGeneration + 1,
                    durationMs = restoredTrack?.durationMs ?: 200_000L,
                    isPlaying = false,
                    isUsingDeviceLibrary = deviceTracks.isNotEmpty()
                )
            }
            if (restoredTrack != null) {
                withContext(Dispatchers.Main.immediate) {
                    loadTechnicalMetadataForTrack(restoredTrack)
                    prepareQueueInPlayer(
                        queue = restoredQueue,
                        startIndex = startIndex,
                        startPositionMs = startPos,
                        playWhenReady = false
                    )
                }
                persistPlaybackSnapshotAsync(
                    track = restoredTrack,
                    queueContext = resolvedContext,
                    positionMs = startPos,
                    updateWidgets = true
                )
            }
        } finally {
            isDeviceScanInProgress = false
        }
    }

    fun onPermissionResult(granted: Boolean) {
        val wasGranted = _uiState.value.hasAudioPermission
        _uiState.update { it.copy(hasAudioPermission = granted) }
        if (!granted) return
        if (!initialLoadCompleted || isDeviceScanInProgress) {
            pendingPermissionRefresh = true
            return
        }
        if (!_uiState.value.isUsingDeviceLibrary || !wasGranted) {
            refreshLocalAudioLibrary()
        }
    }

    fun toggleScanFoldersDialog(show: Boolean) {
        _uiState.update { it.copy(isScanFoldersVisible = show) }
    }

    fun addCustomScanFolder(treeUri: Uri) {
        val app = getApplication<Application>()
        try {
            app.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
        }

        val resolvedFolder = repository.resolveCustomScanFolder(treeUri)
        val existing = _uiState.value.customScanFolders
        if (existing.any {
                it.uriString == resolvedFolder.uriString ||
                    it.displayPath.equals(resolvedFolder.displayPath, ignoreCase = true)
            }
        ) {
            refreshLocalAudioLibrary(closeFoldersDialog = false)
            return
        }

        val updated = existing + resolvedFolder
        savePersistedCustomFolders(updated)
        _uiState.update { it.copy(customScanFolders = updated) }
        refreshLocalAudioLibrary(closeFoldersDialog = false)
    }

    fun removeCustomScanFolder(folder: CustomScanFolder) {
        val app = getApplication<Application>()
        try {
            app.contentResolver.releasePersistableUriPermission(
                Uri.parse(folder.uriString),
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
        }

        val updated = _uiState.value.customScanFolders.filterNot {
            it.uriString == folder.uriString && it.displayPath == folder.displayPath
        }
        savePersistedCustomFolders(updated)
        _uiState.update { it.copy(customScanFolders = updated) }
        refreshLocalAudioLibrary(closeFoldersDialog = false)
    }

    fun refreshLocalAudioLibrary(closeFoldersDialog: Boolean = false) {
        if (isDeviceScanInProgress) return
        isDeviceScanInProgress = true
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanLedFlashing = true,
                    isScanFoldersVisible = if (closeFoldersDialog) false else it.isScanFoldersVisible
                )
            }
            try {
                val stateSnapshot = _uiState.value
                val scanResult = withContext(Dispatchers.IO) {
                    val rawDeviceTracks = repository.loadDeviceAudioTracks(stateSnapshot.customScanFolders)
                    val deviceTracks = rawDeviceTracks.sortedWith { a, b ->
                        EnglishAlphabeticalComparator.compare(a.title, b.title)
                    }
                    if (deviceTracks.isNotEmpty()) {
                        val savedTrackId = prefs.getLong(KEY_LAST_TRACK_ID, -1L)
                        val savedTrackUri = prefs.getString(KEY_LAST_TRACK_URI, null)
                        val savedQueueContext = prefs.getString(KEY_LAST_QUEUE_CONTEXT, stateSnapshot.activeQueueContext)
                            ?: stateSnapshot.activeQueueContext
                        val savedPositionMs = prefs.getLong(KEY_LAST_POSITION_MS, 0L)

                        val previousCurrentId = stateSnapshot.currentTrack?.id?.takeIf { stateSnapshot.isUsingDeviceLibrary } ?: savedTrackId
                        val preservedTrack = deviceTracks.find { it.id == previousCurrentId }
                            ?: deviceTracks.find { !savedTrackUri.isNullOrBlank() && it.uri.toString() == savedTrackUri }
                            ?: deviceTracks.first()

                        val (reconstructedQueue, resolvedContext) = reconstructQueueForContext(
                            allTracks = deviceTracks,
                            queueContext = if (stateSnapshot.isUsingDeviceLibrary) stateSnapshot.activeQueueContext else savedQueueContext,
                            targetTrack = preservedTrack
                        )
                        Triple(
                            deviceTracks,
                            Triple(preservedTrack, reconstructedQueue, resolvedContext),
                            Triple(savedTrackId, savedTrackUri, savedPositionMs)
                        )
                    } else {
                        null
                    }
                }
                if (scanResult != null) {
                    val (deviceTracks, trackBundle, savedBundle) = scanResult
                    val (preservedTrack, reconstructedQueue, resolvedContext) = trackBundle
                    val (savedTrackId, savedTrackUri, savedPositionMs) = savedBundle
                    val state = _uiState.value
                    val wasPlaying = state.isPlaying
                    val preservedPosMs = when {
                        state.isUsingDeviceLibrary && preservedTrack.id == state.currentTrack?.id -> {
                            pollCurrentPositionMs()
                        }
                        preservedTrack.id == savedTrackId ||
                            (!savedTrackUri.isNullOrBlank() && preservedTrack.uri.toString() == savedTrackUri) -> {
                            savedPositionMs.coerceIn(0L, (preservedTrack.durationMs - 500L).coerceAtLeast(0L))
                        }
                        else -> 0L
                    }
                    simulatedPositionMs = preservedPosMs
                    lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()

                    _uiState.update {
                        it.copy(
                            allTracks = deviceTracks,
                            activeQueue = reconstructedQueue,
                            activeQueueContext = resolvedContext,
                            currentTrack = preservedTrack,
                            currentPositionMs = preservedPosMs,
                            seekGeneration = it.seekGeneration + 1,
                            durationMs = preservedTrack.durationMs,
                            isUsingDeviceLibrary = true
                        )
                    }
                    loadTechnicalMetadataForTrack(preservedTrack)
                    if (!wasPlaying || preservedTrack.id != state.currentTrack?.id) {
                        val startIdx = reconstructedQueue.indexOfFirst { it.id == preservedTrack.id }.coerceAtLeast(0)
                        prepareQueueInPlayer(
                            queue = reconstructedQueue,
                            startIndex = startIdx,
                            startPositionMs = preservedPosMs,
                            playWhenReady = wasPlaying
                        )
                    }
                } else if (_uiState.value.allTracks.isEmpty() || _uiState.value.isUsingDeviceLibrary) {
                    val synthTracks = withContext(Dispatchers.IO) { repository.ensureBuiltInVinylTracks() }
                    val first = synthTracks.firstOrNull()
                    simulatedPositionMs = 105_000L
                    lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
                    _uiState.update {
                        it.copy(
                            allTracks = synthTracks,
                            activeQueue = synthTracks,
                            activeQueueContext = "ALL_SONGS",
                            currentTrack = first,
                            currentPositionMs = 105_000L,
                            seekGeneration = it.seekGeneration + 1,
                            durationMs = first?.durationMs ?: 200_000L,
                            isUsingDeviceLibrary = false
                        )
                    }
                    if (first != null) {
                        loadTechnicalMetadataForTrack(first)
                        prepareQueueInPlayer(synthTracks, startIndex = 0, startPositionMs = 105_000L, playWhenReady = false)
                    }
                }
            } finally {
                isDeviceScanInProgress = false
            }
            delay(850L)
            _uiState.update { it.copy(isScanLedFlashing = false) }
        }
    }

    fun importExternalAudioUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val imported = uris.mapIndexed { idx, uri ->
                repository.buildTrackFromUri(uri, System.currentTimeMillis() + idx)
            }
            val combined = imported + _uiState.value.allTracks
            val first = imported.first()
            simulatedPositionMs = 0L
            lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
            _uiState.update {
                it.copy(
                    allTracks = combined,
                    activeQueue = combined,
                    activeQueueContext = "ALL_SONGS",
                    currentTrack = first,
                    currentPositionMs = 0L,
                    seekGeneration = it.seekGeneration + 1,
                    durationMs = first.durationMs,
                    isUsingDeviceLibrary = true
                )
            }
            loadTechnicalMetadataForTrack(first)
            prepareQueueInPlayer(combined, startIndex = 0, startPositionMs = 0L, playWhenReady = true)
            persistPlaybackSnapshotAsync(track = first, queueContext = "ALL_SONGS", positionMs = 0L)
        }
    }

    /**
     * Plays a single audio URI received from an Android "Open With" (`ACTION_VIEW`) intent.
     * Handles both cold start (before [mediaController] connects or initial scan finishes)
     * and warm start (`onNewIntent`), returning straight to the main turntable screen playing.
     */
    fun playExternalAudioUri(uri: Uri) {
        externalOpenWithActive = true
        pendingExternalPlayUri = uri
        viewModelScope.launch {
            val currentState = _uiState.value
            val existing = currentState.allTracks.firstOrNull { it.uri.toString() == uri.toString() }
            val targetTrack = existing ?: repository.buildTrackFromUri(uri, System.currentTimeMillis())
            val updatedAll = if (existing != null) {
                currentState.allTracks
            } else {
                listOf(targetTrack) + currentState.allTracks
            }
            val targetQueue = listOf(targetTrack) + updatedAll.filterNot { it.id == targetTrack.id }

            simulatedPositionMs = 0L
            lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
            PlaybackService.updateActiveItemIndex(0)

            _uiState.update { state ->
                state.copy(
                    allTracks = updatedAll,
                    activeQueue = targetQueue,
                    activeQueueContext = "ALL_SONGS",
                    currentTrack = targetTrack,
                    currentPositionMs = 0L,
                    seekGeneration = state.seekGeneration + 1,
                    durationMs = targetTrack.durationMs,
                    isPlaying = true,
                    isUsingDeviceLibrary = true,
                    activeBrowseCategory = BrowseCategory.NONE,
                    activeDrillDown = null,
                    isSettingsVisible = false,
                    isThemesScreenVisible = false,
                    isEqVisible = false,
                    isRepeatDialogVisible = false,
                    isTrackOptionsDialogVisible = false,
                    isAddToPlaylistDialogVisible = false,
                    isDeleteConfirmDialogVisible = false
                )
            }
            loadTechnicalMetadataForTrack(targetTrack)
            if (mediaController != null) {
                pendingExternalPlayUri = null
                prepareQueueInPlayer(
                    queue = targetQueue,
                    startIndex = 0,
                    startPositionMs = 0L,
                    playWhenReady = true
                )
            }
            persistPlaybackSnapshotAsync(
                track = targetTrack,
                queueContext = "ALL_SONGS",
                positionMs = 0L,
                updateWidgets = true
            )
        }
    }

    private fun prepareQueueInPlayer(
        queue: List<AudioTrack>,
        startIndex: Int,
        startPositionMs: Long = 0L,
        playWhenReady: Boolean
    ) {
        val controller = mediaController ?: return
        val mediaItems = queue.map { track ->
            MediaItem.Builder()
                .setMediaId(track.id.toString())
                .setUri(track.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setAlbumTitle(track.album)
                        .build()
                )
                .build()
        }
        val safeIndex = startIndex.coerceIn(0, (mediaItems.size - 1).coerceAtLeast(0))
        val targetTrack = queue.getOrNull(safeIndex)
        val initialSeekMs = if (targetTrack?.isReferenceSynth == true) {
            0L
        } else {
            startPositionMs.coerceAtLeast(0L)
        }
        PlaybackService.updateActiveItemIndex(safeIndex)
        syncRepeatModeWithController(controller, _uiState.value.repeatOption)
        controller.setMediaItems(mediaItems, safeIndex, initialSeekMs)
        controller.prepare()
        controller.playWhenReady = playWhenReady
    }

    private fun syncRepeatModeWithController(controller: MediaController, option: RepeatOption) {
        PlaybackService.setRepeatOption(option)
        when (option) {
            RepeatOption.REPEAT_ALL_SONGS -> controller.repeatMode = Player.REPEAT_MODE_ALL
            RepeatOption.REPEAT_SELECTED_TRACK -> controller.repeatMode = Player.REPEAT_MODE_ONE
            RepeatOption.REPEAT_ALBUM -> controller.repeatMode = Player.REPEAT_MODE_ALL
            RepeatOption.DONT_REPEAT -> controller.repeatMode = Player.REPEAT_MODE_OFF
        }
    }

    private fun onTrackChangedInternal(track: AudioTrack) {
        viewModelScope.launch {
            if (!_uiState.value.gaplessPlayback && _uiState.value.isPlaying) {
                mediaController?.pause()
                delay(280L)
                mediaController?.play()
            }
        }
        simulatedPositionMs = 0L
        lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
        _uiState.update {
            it.copy(
                currentTrack = track,
                currentPositionMs = 0L,
                seekGeneration = it.seekGeneration + 1,
                durationMs = track.durationMs
            )
        }
        loadTechnicalMetadataForTrack(track)
        persistPlaybackSnapshotAsync(track = track, positionMs = 0L)
    }

    private fun loadTechnicalMetadataForTrack(track: AudioTrack) {
        viewModelScope.launch {
            val details = repository.inspectTrackDetails(
                uri = track.uri,
                isReferenceSynth = track.isReferenceSynth
            )
            val updatedTrack = track.copy(
                sampleRateHz = details.sampleRateHz,
                bitrateKbps = details.bitrateKbps,
                isLossless = details.isLossless || track.isLossless,
                genre = if (track.genre == "AUDIO") details.genre else track.genre
            )
            _uiState.update { state ->
                val updatedAll = state.allTracks.map { if (it.id == track.id) updatedTrack else it }
                val updatedQueue = state.activeQueue.map { if (it.id == track.id) updatedTrack else it }
                state.copy(
                    allTracks = updatedAll,
                    activeQueue = updatedQueue,
                    currentTrack = if (state.currentTrack?.id == track.id) updatedTrack else state.currentTrack
                )
            }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController
        if (controller == null) {
            val nextPlay = !_uiState.value.isPlaying
            lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
            _uiState.update {
                it.copy(
                    isPlaying = nextPlay,
                    currentPositionMs = simulatedPositionMs
                )
            }
            if (!nextPlay) {
                persistPlaybackSnapshotAsync(positionMs = simulatedPositionMs)
            }
            return
        }
        if (controller.isPlaying) {
            controller.pause()
            persistPlaybackSnapshotAsync(positionMs = pollCurrentPositionMs())
        } else {
            if (controller.playbackState == Player.STATE_IDLE || controller.mediaItemCount == 0) {
                val state = _uiState.value
                val queue = state.activeQueue
                val currentId = state.currentTrack?.id
                val idx = queue.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
                prepareQueueInPlayer(
                    queue = queue,
                    startIndex = idx,
                    startPositionMs = state.currentPositionMs,
                    playWhenReady = true
                )
            } else {
                controller.play()
            }
        }
    }

    fun skipToNext() {
        val state = _uiState.value
        val queue = state.activeQueue
        if (queue.isEmpty()) return
        val currentId = state.currentTrack?.id
        val controllerIdx = mediaController?.currentMediaItemIndex ?: -1
        val currentIndex = if (controllerIdx in queue.indices && queue[controllerIdx].id == currentId) {
            controllerIdx
        } else {
            queue.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        }
        // Strictly wraps around from last track of the active scoped queue to the first track of that SAME queue
        val nextIndex = if (currentIndex + 1 < queue.size) currentIndex + 1 else 0
        selectTrackFromQueue(
            track = queue[nextIndex],
            queue = queue,
            queueContext = state.activeQueueContext,
            closeBrowser = false,
            forcePlay = state.isPlaying
        )
    }

    fun skipToPrevious() {
        val state = _uiState.value
        val livePosMs = pollCurrentPositionMs()
        if (livePosMs > 4000L && !(state.currentTrack?.isReferenceSynth == true && !state.isPlaying)) {
            seekToFraction(0f)
            return
        }
        val queue = state.activeQueue
        if (queue.isEmpty()) return
        val currentId = state.currentTrack?.id
        val controllerIdx = mediaController?.currentMediaItemIndex ?: -1
        val currentIndex = if (controllerIdx in queue.indices && queue[controllerIdx].id == currentId) {
            controllerIdx
        } else {
            queue.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        }
        // Strictly wraps around from first track of the active scoped queue to the last track of that SAME queue
        val prevIndex = if (currentIndex - 1 >= 0) currentIndex - 1 else queue.lastIndex
        selectTrackFromQueue(
            track = queue[prevIndex],
            queue = queue,
            queueContext = state.activeQueueContext,
            closeBrowser = false,
            forcePlay = state.isPlaying
        )
    }

    fun selectTrack(track: AudioTrack) {
        val sortedAll = _uiState.value.allTracks.sortedWith { a, b ->
            EnglishAlphabeticalComparator.compare(a.title, b.title)
        }
        selectTrackFromQueue(
            track = track,
            queue = sortedAll,
            queueContext = "ALL_SONGS",
            closeBrowser = false,
            forcePlay = true
        )
    }

    fun selectTrackWithQueue(
        track: AudioTrack,
        queue: List<AudioTrack>,
        queueContext: String = _uiState.value.activeQueueContext,
        closeBrowser: Boolean = false
    ) {
        val safeQueue = queue.ifEmpty { listOf(track) }
        selectTrackFromQueue(
            track = track,
            queue = safeQueue,
            queueContext = queueContext,
            closeBrowser = closeBrowser,
            forcePlay = true
        )
    }

    /**
     * Loads the selected track onto the player queue while keeping playback parked (paused),
     * ready for the user to manually start playback (e.g. via FV-33 Smoke START · STOP).
     */
    fun loadTrackParked(track: AudioTrack) {
        val sortedAll = _uiState.value.allTracks.sortedWith { a, b ->
            EnglishAlphabeticalComparator.compare(a.title, b.title)
        }.ifEmpty { listOf(track) }
        val index = sortedAll.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        simulatedPositionMs = 0L
        lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
        PlaybackService.updateActiveItemIndex(index)
        _uiState.update { state ->
            state.copy(
                activeQueue = sortedAll,
                activeQueueContext = "ALL_SONGS",
                currentTrack = track,
                currentPositionMs = 0L,
                seekGeneration = state.seekGeneration + 1,
                durationMs = track.durationMs,
                isPlaying = false
            )
        }
        loadTechnicalMetadataForTrack(track)
        persistPlaybackSnapshotAsync(track = track, queueContext = "ALL_SONGS", positionMs = 0L)
        if (mediaController != null) {
            prepareQueueInPlayer(
                queue = sortedAll,
                startIndex = index,
                startPositionMs = 0L,
                playWhenReady = false
            )
        }
    }

    private fun selectTrackFromQueue(
        track: AudioTrack,
        queue: List<AudioTrack>,
        queueContext: String = _uiState.value.activeQueueContext,
        closeBrowser: Boolean = false,
        forcePlay: Boolean = false
    ) {
        val index = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        simulatedPositionMs = 0L
        lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
        PlaybackService.updateActiveItemIndex(index)
        _uiState.update { state ->
            val updatedLastRoute = if (state.activeBrowseCategory != BrowseCategory.NONE) {
                LastOpenedLibraryRoute(
                    category = state.activeBrowseCategory,
                    drillDown = state.activeDrillDown
                )
            } else {
                state.lastOpenedLibraryRoute
            }
            state.copy(
                activeQueue = queue,
                activeQueueContext = queueContext,
                currentTrack = track,
                currentPositionMs = 0L,
                seekGeneration = state.seekGeneration + 1,
                durationMs = track.durationMs,
                isPlaying = if (forcePlay) true else state.isPlaying,
                activeBrowseCategory = if (closeBrowser) BrowseCategory.NONE else state.activeBrowseCategory,
                lastOpenedLibraryRoute = updatedLastRoute
            )
        }
        loadTechnicalMetadataForTrack(track)
        persistPlaybackSnapshotAsync(track = track, queueContext = queueContext, positionMs = 0L)
        val controller = mediaController
        if (controller != null) {
            val shouldPlay = forcePlay || controller.isPlaying || closeBrowser
            prepareQueueInPlayer(
                queue = queue,
                startIndex = index,
                startPositionMs = 0L,
                playWhenReady = shouldPlay
            )
        }
    }

    fun seekToFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        val duration = _uiState.value.durationMs.coerceAtLeast(1000L)
        val targetMs = (duration * clamped).toLong()
        simulatedPositionMs = targetMs
        lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
        _uiState.update {
            it.copy(
                currentPositionMs = targetMs,
                seekGeneration = it.seekGeneration + 1
            )
        }
        persistPlaybackSnapshotAsync(positionMs = targetMs)

        val controller = mediaController ?: return
        val currentTrack = _uiState.value.currentTrack
        if (currentTrack?.isReferenceSynth == true) {
            val actualFileDuration = controller.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: 16_000L
            controller.seekTo(targetMs % actualFileDuration)
        } else {
            controller.seekTo(targetMs)
        }
    }

    fun toggleRepeatDialog(show: Boolean) {
        _uiState.update { it.copy(isRepeatDialogVisible = show) }
    }

    fun selectRepeatOption(option: RepeatOption) {
        val state = _uiState.value
        val currentTrack = state.currentTrack
        prefs.edit().putString(KEY_REPEAT_OPTION, option.name).apply()

        var newQueue = state.activeQueue.ifEmpty { state.allTracks }
        var newQueueContext = state.activeQueueContext
        var didChangeQueue = false

        if (option == RepeatOption.REPEAT_ALBUM && currentTrack != null) {
            val albumTracks = state.allTracks
                .filter { it.album.equals(currentTrack.album, ignoreCase = true) }
                .sortedWith { a, b -> EnglishAlphabeticalComparator.compare(a.title, b.title) }
            if (albumTracks.isNotEmpty()) {
                newQueue = albumTracks
                newQueueContext = "ALBUM:${currentTrack.album}"
                didChangeQueue = true
            }
        }

        _uiState.update {
            it.copy(
                repeatOption = option,
                activeQueue = newQueue,
                activeQueueContext = newQueueContext,
                isRepeatDialogVisible = false
            )
        }
        persistPlaybackSnapshotAsync(track = currentTrack, queueContext = newQueueContext)

        val controller = mediaController
        if (controller != null) {
            syncRepeatModeWithController(controller, option)
            if (didChangeQueue && currentTrack != null) {
                val currentPos = pollCurrentPositionMs()
                val idx = newQueue.indexOfFirst { it.id == currentTrack.id }.coerceAtLeast(0)
                prepareQueueInPlayer(
                    queue = newQueue,
                    startIndex = idx,
                    startPositionMs = currentPos,
                    playWhenReady = state.isPlaying
                )
            }
        } else {
            PlaybackService.setRepeatOption(option)
        }
    }

    fun setLibraryDrillDown(drillDown: LibraryDrillDown?) {
        val currentDrillDown = _uiState.value.activeDrillDown
        if (drillDown != null &&
            (currentDrillDown?.parentCategory != drillDown.parentCategory ||
                currentDrillDown.title != drillDown.title)
        ) {
            viewModelScope.launch {
                drillDownListState.scrollToItem(0, 0)
            }
        }
        _uiState.update { state ->
            val parentCat = drillDown?.parentCategory
                ?: state.activeBrowseCategory.takeIf { it != BrowseCategory.NONE }
                ?: state.lastOpenedLibraryRoute.category
            state.copy(
                activeDrillDown = drillDown,
                lastOpenedLibraryRoute = LastOpenedLibraryRoute(
                    category = parentCat,
                    drillDown = drillDown
                )
            )
        }
    }

    fun toggleBrowseCategory(category: BrowseCategory) {
        _uiState.update { state ->
            val next = if (state.activeBrowseCategory == category) BrowseCategory.NONE else category
            val updatedLastRoute = when {
                next != BrowseCategory.NONE -> LastOpenedLibraryRoute(
                    category = next,
                    drillDown = if (next == state.activeBrowseCategory) state.activeDrillDown else null
                )
                state.activeBrowseCategory != BrowseCategory.NONE -> LastOpenedLibraryRoute(
                    category = state.activeBrowseCategory,
                    drillDown = state.activeDrillDown
                )
                else -> state.lastOpenedLibraryRoute
            }
            state.copy(
                activeBrowseCategory = next,
                activeDrillDown = if (next != state.activeBrowseCategory) null else state.activeDrillDown,
                lastOpenedLibraryRoute = updatedLastRoute,
                isSettingsVisible = false,
                isEqVisible = false
            )
        }
    }

    fun openLastOpenedLibraryRoute() {
        _uiState.update { state ->
            val route = state.lastOpenedLibraryRoute
            val targetCategory = route.category.takeIf { it != BrowseCategory.NONE }
                ?: BrowseCategory.ALL_SONGS
            val targetDrillDown = route.drillDown?.takeIf { it.parentCategory == targetCategory }
            state.copy(
                activeBrowseCategory = targetCategory,
                activeDrillDown = targetDrillDown,
                lastOpenedLibraryRoute = LastOpenedLibraryRoute(
                    category = targetCategory,
                    drillDown = targetDrillDown
                ),
                isSettingsVisible = false,
                isEqVisible = false
            )
        }
    }

    fun toggleSettings(show: Boolean) {
        _uiState.update {
            it.copy(
                isSettingsVisible = show,
                isThemesScreenVisible = if (!show) false else it.isThemesScreenVisible,
                isAboutUsVisible = if (!show) false else it.isAboutUsVisible,
                isScanFoldersVisible = if (!show) false else it.isScanFoldersVisible,
                activeBrowseCategory = if (show) BrowseCategory.NONE else it.activeBrowseCategory,
                isEqVisible = if (show) false else it.isEqVisible
            )
        }
        syncSleepTimerUiCountdown()
    }

    fun toggleThemesScreen(show: Boolean) {
        _uiState.update {
            it.copy(
                isThemesScreenVisible = show,
                isSettingsVisible = if (show) true else it.isSettingsVisible
            )
        }
    }

    fun toggleAboutUs(show: Boolean) {
        _uiState.update { it.copy(isAboutUsVisible = show) }
    }

    fun toggleEq(show: Boolean) {
        _uiState.update {
            it.copy(
                isEqVisible = show,
                isEqPresetsDialogVisible = if (!show) false else it.isEqPresetsDialogVisible,
                activeBrowseCategory = if (show) BrowseCategory.NONE else it.activeBrowseCategory,
                isSettingsVisible = if (show) false else it.isSettingsVisible,
                isThemesScreenVisible = if (show) false else it.isThemesScreenVisible
            )
        }
        if (show) {
            applyDspChainToHardware()
        }
    }

    fun toggleEqPresetsDialog(show: Boolean) {
        _uiState.update { it.copy(isEqPresetsDialogVisible = show) }
    }

    fun toggleTrackOptionsDialog(show: Boolean) {
        _uiState.update {
            it.copy(
                isTrackOptionsDialogVisible = show,
                isDeleteConfirmDialogVisible = if (show) false else it.isDeleteConfirmDialogVisible
            )
        }
    }

    fun toggleAddToPlaylistDialog(show: Boolean) {
        _uiState.update {
            it.copy(
                isAddToPlaylistDialogVisible = show,
                isTrackOptionsDialogVisible = false
            )
        }
    }

    fun toggleCreatePlaylistDialog(show: Boolean) {
        _uiState.update {
            it.copy(
                isCreatePlaylistDialogVisible = show,
                renamingPlaylistId = if (show) null else it.renamingPlaylistId
            )
        }
    }

    fun openRenamePlaylistDialog(playlistId: String?) {
        _uiState.update {
            it.copy(
                renamingPlaylistId = playlistId,
                isCreatePlaylistDialogVisible = false
            )
        }
    }

    fun openMyPlaylistsScreen() {
        _uiState.update { state ->
            state.copy(
                activeBrowseCategory = BrowseCategory.MY_PLAYLISTS,
                activeDrillDown = null,
                lastOpenedLibraryRoute = LastOpenedLibraryRoute(
                    category = BrowseCategory.MY_PLAYLISTS,
                    drillDown = null
                ),
                isTrackOptionsDialogVisible = false,
                isAddToPlaylistDialogVisible = false,
                isSettingsVisible = false,
                isEqVisible = false
            )
        }
    }

    fun openPlaylistDetail(playlist: CustomPlaylist) {
        val state = _uiState.value
        val orderedTracks = resolvePlaylistTracks(playlist, state.allTracks)
        val drillDown = LibraryDrillDown(
            parentCategory = BrowseCategory.MY_PLAYLISTS,
            title = playlist.title,
            tracks = orderedTracks,
            playlistId = playlist.id
        )
        viewModelScope.launch {
            drillDownListState.scrollToItem(0, 0)
        }
        _uiState.update {
            it.copy(
                activeBrowseCategory = BrowseCategory.MY_PLAYLISTS,
                activeDrillDown = drillDown,
                lastOpenedLibraryRoute = LastOpenedLibraryRoute(
                    category = BrowseCategory.MY_PLAYLISTS,
                    drillDown = drillDown
                ),
                isSettingsVisible = false,
                isEqVisible = false
            )
        }
    }

    /**
     * Reference-only playlist creation: stores only metadata + optional initial track ID/URI reference.
     * Zero audio files are copied or duplicated on disk.
     */
    fun createNewPlaylist(rawTitle: String, initialTrackToAdd: AudioTrack? = null) {
        val cleanTitle = rawTitle.trim().uppercase()
        if (cleanTitle.isEmpty()) return

        val state = _uiState.value
        val existingMatch = state.playlists.find { it.title.equals(cleanTitle, ignoreCase = true) }
        if (existingMatch != null) {
            if (initialTrackToAdd != null && !existingMatch.containsTrack(initialTrackToAdd)) {
                toggleTrackInPlaylist(existingMatch.id, initialTrackToAdd)
            }
            _uiState.update {
                it.copy(
                    isCreatePlaylistDialogVisible = false,
                    isAddToPlaylistDialogVisible = false
                )
            }
            return
        }

        val now = System.currentTimeMillis()
        val newPlaylist = CustomPlaylist(
            id = "pl_$now",
            title = cleanTitle,
            createdAtEpochMs = now,
            createdDateLabel = formatPlaylistCreationDate(now),
            trackIds = if (initialTrackToAdd != null) listOf(initialTrackToAdd.id) else emptyList(),
            trackUriStrings = if (initialTrackToAdd != null) listOf(initialTrackToAdd.uri.toString()) else emptyList(),
            isFavorites = false
        )

        val favorites = state.playlists.filter { it.isFavorites }
        val others = state.playlists.filterNot { it.isFavorites }
        val updatedPlaylists = favorites + listOf(newPlaylist) + others
        savePersistedCustomPlaylists(updatedPlaylists)

        _uiState.update {
            it.copy(
                playlists = updatedPlaylists,
                isCreatePlaylistDialogVisible = false,
                isAddToPlaylistDialogVisible = false
            )
        }
    }

    fun renamePlaylist(playlistId: String, newRawTitle: String) {
        val cleanTitle = newRawTitle.trim().uppercase()
        if (cleanTitle.isEmpty()) return

        val state = _uiState.value
        val updatedPlaylists = state.playlists.map { pl ->
            if (pl.id == playlistId) pl.copy(title = cleanTitle) else pl
        }
        savePersistedCustomPlaylists(updatedPlaylists)

        val updatedDrillDown = state.activeDrillDown?.let { dd ->
            if (dd.playlistId == playlistId) dd.copy(title = cleanTitle) else dd
        }
        val updatedLastDrillDown = state.lastOpenedLibraryRoute.drillDown?.let { dd ->
            if (dd.playlistId == playlistId) dd.copy(title = cleanTitle) else dd
        }

        _uiState.update {
            it.copy(
                playlists = updatedPlaylists,
                activeDrillDown = updatedDrillDown,
                lastOpenedLibraryRoute = it.lastOpenedLibraryRoute.copy(drillDown = updatedLastDrillDown),
                renamingPlaylistId = null
            )
        }
    }

    /**
     * Reference-only playlist deletion: removes the playlist entry from SharedPreferences JSON
     * (or clears track references if called on FAVORITES) without touching or deleting any audio files on the phone.
     */
    fun deletePlaylist(playlistId: String) {
        val state = _uiState.value
        val target = state.playlists.find { it.id == playlistId } ?: return
        val updatedPlaylists = if (target.isFavorites || target.id == FAVORITES_PLAYLIST_ID) {
            state.playlists.map { pl ->
                if (pl.id == playlistId) {
                    pl.copy(trackIds = emptyList(), trackUriStrings = emptyList())
                } else {
                    pl
                }
            }
        } else {
            state.playlists.filterNot { it.id == playlistId }
        }
        savePersistedCustomPlaylists(updatedPlaylists)

        val updatedDrillDown = state.activeDrillDown?.takeUnless { it.playlistId == playlistId }
        val updatedLastDrillDown = state.lastOpenedLibraryRoute.drillDown?.takeUnless { it.playlistId == playlistId }

        _uiState.update {
            it.copy(
                playlists = updatedPlaylists,
                activeDrillDown = updatedDrillDown,
                lastOpenedLibraryRoute = it.lastOpenedLibraryRoute.copy(drillDown = updatedLastDrillDown),
                renamingPlaylistId = null
            )
        }
    }

    /**
     * Adds or removes a track reference (`song.id` and `song.uri`) inside the specified playlist.
     * Zero audio files are copied, cloned, or deleted on device storage.
     */
    fun toggleTrackInPlaylist(
        playlistId: String,
        track: AudioTrack? = _uiState.value.currentTrack
    ) {
        val targetTrack = track ?: return
        val state = _uiState.value
        val uriStr = targetTrack.uri.toString()

        val updatedPlaylists = state.playlists.map { pl ->
            if (pl.id != playlistId) {
                pl
            } else {
                val alreadyIn = pl.containsTrack(targetTrack)
                if (alreadyIn) {
                    val removeIndices = pl.trackIds.indices.filter { idx ->
                        pl.trackIds.getOrNull(idx) == targetTrack.id ||
                            pl.trackUriStrings.getOrNull(idx) == uriStr
                    }.toSet()
                    val newIds = pl.trackIds.filterIndexed { idx, id ->
                        idx !in removeIndices && id != targetTrack.id
                    }
                    val newUris = pl.trackUriStrings.filterIndexed { idx, u ->
                        idx !in removeIndices && u != uriStr
                    }
                    pl.copy(trackIds = newIds, trackUriStrings = newUris)
                } else {
                    pl.copy(
                        trackIds = pl.trackIds + targetTrack.id,
                        trackUriStrings = pl.trackUriStrings + uriStr
                    )
                }
            }
        }
        savePersistedCustomPlaylists(updatedPlaylists)

        val updatedTarget = updatedPlaylists.find { it.id == playlistId }
        val refreshedTracks = if (updatedTarget != null) {
            resolvePlaylistTracks(updatedTarget, state.allTracks)
        } else {
            emptyList()
        }

        val updatedDrillDown = state.activeDrillDown?.let { dd ->
            if (dd.playlistId == playlistId) dd.copy(tracks = refreshedTracks) else dd
        }
        val updatedLastDrillDown = state.lastOpenedLibraryRoute.drillDown?.let { dd ->
            if (dd.playlistId == playlistId) dd.copy(tracks = refreshedTracks) else dd
        }

        _uiState.update {
            it.copy(
                playlists = updatedPlaylists,
                activeDrillDown = updatedDrillDown,
                lastOpenedLibraryRoute = it.lastOpenedLibraryRoute.copy(drillDown = updatedLastDrillDown)
            )
        }
    }

    /**
     * Removes a track reference from a playlist inside the Playlist Detail view without deleting the audio file.
     */
    fun removeTrackFromPlaylist(playlistId: String, track: AudioTrack) {
        val pl = _uiState.value.playlists.find { it.id == playlistId } ?: return
        if (pl.containsTrack(track)) {
            toggleTrackInPlaylist(playlistId, track)
        }
    }

    /**
     * Starts playback of a playlist with ExoPlayer's activeQueue strictly scoped to that playlist,
     * or toggles play/pause if that playlist is already the active queue.
     */
    fun playOrTogglePlaylist(playlist: CustomPlaylist) {
        val state = _uiState.value
        val contextKey = "PLAYLIST:${playlist.id}"
        val playlistTracks = resolvePlaylistTracks(playlist, state.allTracks)
        if (playlistTracks.isEmpty()) return

        if (state.activeQueueContext == contextKey &&
            state.currentTrack != null &&
            playlistTracks.any { it.id == state.currentTrack.id }
        ) {
            togglePlayPause()
            return
        }

        val firstTrack = playlistTracks.first()
        selectTrackFromQueue(
            track = firstTrack,
            queue = playlistTracks,
            queueContext = contextKey,
            closeBrowser = false,
            forcePlay = true
        )
    }

    fun toggleDeleteConfirmDialog(show: Boolean) {
        _uiState.update {
            it.copy(
                isDeleteConfirmDialogVisible = show,
                isTrackOptionsDialogVisible = false
            )
        }
    }

    /**
     * Closes the Track Options pop-up and navigates directly to the ARTIST detail view filtered for
     * the currently playing song's artist (also updating [PlayerUiState.lastOpenedLibraryRoute]).
     */
    fun navigateToCurrentTrackArtist() {
        val state = _uiState.value
        val current = state.currentTrack ?: return
        val artistName = current.artist.ifBlank { "UNKNOWN ARTIST" }
        val artistTracks = state.allTracks
            .filter { it.artist.ifBlank { "UNKNOWN ARTIST" }.equals(artistName, ignoreCase = true) }
            .sortedWith { a, b -> EnglishAlphabeticalComparator.compare(a.title, b.title) }
            .ifEmpty { listOf(current) }

        val drillDown = LibraryDrillDown(
            parentCategory = BrowseCategory.ARTIST,
            title = artistName,
            tracks = artistTracks
        )
        viewModelScope.launch {
            drillDownListState.scrollToItem(0, 0)
        }
        _uiState.update {
            it.copy(
                isTrackOptionsDialogVisible = false,
                isDeleteConfirmDialogVisible = false,
                activeBrowseCategory = BrowseCategory.ARTIST,
                activeDrillDown = drillDown,
                lastOpenedLibraryRoute = LastOpenedLibraryRoute(
                    category = BrowseCategory.ARTIST,
                    drillDown = drillDown
                ),
                isSettingsVisible = false,
                isEqVisible = false
            )
        }
    }

    /**
     * Closes the Track Options pop-up and navigates directly to the ALBUM detail view filtered for
     * the currently playing song's album (also updating [PlayerUiState.lastOpenedLibraryRoute]).
     */
    fun navigateToCurrentTrackAlbum() {
        val state = _uiState.value
        val current = state.currentTrack ?: return
        val albumName = current.album.ifBlank { "UNKNOWN ALBUM" }
        val albumTracks = state.allTracks
            .filter { it.album.ifBlank { "UNKNOWN ALBUM" }.equals(albumName, ignoreCase = true) }
            .sortedWith { a, b -> EnglishAlphabeticalComparator.compare(a.title, b.title) }
            .ifEmpty { listOf(current) }

        val drillDown = LibraryDrillDown(
            parentCategory = BrowseCategory.ALBUM,
            title = albumName,
            tracks = albumTracks
        )
        viewModelScope.launch {
            drillDownListState.scrollToItem(0, 0)
        }
        _uiState.update {
            it.copy(
                isTrackOptionsDialogVisible = false,
                isDeleteConfirmDialogVisible = false,
                activeBrowseCategory = BrowseCategory.ALBUM,
                activeDrillDown = drillDown,
                lastOpenedLibraryRoute = LastOpenedLibraryRoute(
                    category = BrowseCategory.ALBUM,
                    drillDown = drillDown
                ),
                isSettingsVisible = false,
                isEqVisible = false
            )
        }
    }

    /**
     * Once deletion is confirmed by the user:
     * 1. Removes [targetTrack] from [PlayerUiState.activeQueue], [PlayerUiState.allTracks], and any
     *    active or remembered drill-down lists.
     * 2. Evicts its `song.id` / `song.uri` from the thumbnail & Now Playing `LruCache`.
     * 3. Smoothly advances ExoPlayer to the next track in the queue (or stops playback cleanly if it
     *    was the last song).
     */
    fun confirmDeleteTrack(
        targetTrack: AudioTrack? = _uiState.value.currentTrack,
        performStorageDelete: Boolean = false
    ) {
        val trackToDelete = targetTrack ?: run {
            _uiState.update {
                it.copy(
                    isTrackOptionsDialogVisible = false,
                    isDeleteConfirmDialogVisible = false
                )
            }
            return
        }

        // 1. Evict song.id from the thumbnail and Now Playing LruCache immediately
        repository.evictTrackArtwork(trackToDelete)

        // 2. Delete underlying storage file asynchronously when using fallback confirmation dialog
        if (performStorageDelete) {
            viewModelScope.launch {
                repository.deleteAudioTrackFromStorage(trackToDelete)
            }
        }

        val state = _uiState.value
        val oldQueue = state.activeQueue.ifEmpty { state.allTracks }
        val deletedQueueIdx = oldQueue.indexOfFirst { it.id == trackToDelete.id }

        val updatedAllTracks = state.allTracks.filterNot { it.id == trackToDelete.id }
        val updatedActiveQueue = oldQueue.filterNot { it.id == trackToDelete.id }
        val deletedUriStr = trackToDelete.uri.toString()
        val updatedPlaylists = state.playlists.map { pl ->
            pl.copy(
                trackIds = pl.trackIds.filterNot { it == trackToDelete.id },
                trackUriStrings = pl.trackUriStrings.filterNot { it == deletedUriStr }
            )
        }
        savePersistedCustomPlaylists(updatedPlaylists)

        val updatedActiveDrillDown = state.activeDrillDown?.let { dd ->
            val filtered = dd.tracks.filterNot { it.id == trackToDelete.id }
            if (filtered.isEmpty() && dd.playlistId == null) null else dd.copy(tracks = filtered)
        }
        val updatedLastDrillDown = state.lastOpenedLibraryRoute.drillDown?.let { dd ->
            val filtered = dd.tracks.filterNot { it.id == trackToDelete.id }
            if (filtered.isEmpty() && dd.playlistId == null) null else dd.copy(tracks = filtered)
        }
        val updatedLastRoute = state.lastOpenedLibraryRoute.copy(drillDown = updatedLastDrillDown)

        simulatedPositionMs = 0L
        lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()

        if (updatedActiveQueue.isNotEmpty()) {
            // Check whether there is a subsequent song in the queue after the deleted track
            val hasNextTrackInQueue = deletedQueueIdx in 0 until updatedActiveQueue.size
            val nextIdx = if (hasNextTrackInQueue) {
                deletedQueueIdx
            } else {
                (updatedActiveQueue.size - 1).coerceAtLeast(0)
            }
            val nextTrack = updatedActiveQueue[nextIdx]
            // Smoothly advance and keep playing if there is a next track; stop cleanly if it was the last song
            val shouldPlayNext = hasNextTrackInQueue && state.isPlaying

            PlaybackService.updateActiveItemIndex(nextIdx)
            _uiState.update {
                it.copy(
                    allTracks = updatedAllTracks,
                    activeQueue = updatedActiveQueue,
                    playlists = updatedPlaylists,
                    currentTrack = nextTrack,
                    currentPositionMs = 0L,
                    seekGeneration = it.seekGeneration + 1,
                    durationMs = nextTrack.durationMs,
                    isPlaying = shouldPlayNext,
                    activeDrillDown = updatedActiveDrillDown,
                    lastOpenedLibraryRoute = updatedLastRoute,
                    isTrackOptionsDialogVisible = false,
                    isDeleteConfirmDialogVisible = false
                )
            }
            loadTechnicalMetadataForTrack(nextTrack)
            prepareQueueInPlayer(
                queue = updatedActiveQueue,
                startIndex = nextIdx,
                startPositionMs = 0L,
                playWhenReady = shouldPlayNext
            )
            persistPlaybackSnapshotAsync(track = nextTrack, positionMs = 0L)
        } else if (updatedAllTracks.isNotEmpty()) {
            // Scoped queue became empty after deleting its last track: stop playback cleanly and fall back to first library track
            val fallbackTrack = updatedAllTracks.first()
            PlaybackService.updateActiveItemIndex(0)
            _uiState.update {
                it.copy(
                    allTracks = updatedAllTracks,
                    activeQueue = updatedAllTracks,
                    playlists = updatedPlaylists,
                    activeQueueContext = "ALL_SONGS",
                    currentTrack = fallbackTrack,
                    currentPositionMs = 0L,
                    seekGeneration = it.seekGeneration + 1,
                    durationMs = fallbackTrack.durationMs,
                    isPlaying = false,
                    activeDrillDown = updatedActiveDrillDown,
                    lastOpenedLibraryRoute = updatedLastRoute,
                    isTrackOptionsDialogVisible = false,
                    isDeleteConfirmDialogVisible = false
                )
            }
            loadTechnicalMetadataForTrack(fallbackTrack)
            prepareQueueInPlayer(
                queue = updatedAllTracks,
                startIndex = 0,
                startPositionMs = 0L,
                playWhenReady = false
            )
            persistPlaybackSnapshotAsync(track = fallbackTrack, queueContext = "ALL_SONGS", positionMs = 0L)
        } else {
            // Entire library is empty: stop playback cleanly
            mediaController?.pause()
            mediaController?.stop()
            mediaController?.clearMediaItems()
            PlaybackService.updateActiveItemIndex(0)
            _uiState.update {
                it.copy(
                    allTracks = emptyList(),
                    activeQueue = emptyList(),
                    playlists = updatedPlaylists,
                    currentTrack = null,
                    currentPositionMs = 0L,
                    seekGeneration = it.seekGeneration + 1,
                    durationMs = 0L,
                    isPlaying = false,
                    activeDrillDown = null,
                    lastOpenedLibraryRoute = updatedLastRoute,
                    isTrackOptionsDialogVisible = false,
                    isDeleteConfirmDialogVisible = false
                )
            }
        }
    }

    // --- Real 12-Band Biquad Graphic Equalizer + Preamp 32-Bit Float DSP Integration ---

    fun setEqEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_EQ_ENABLED, enabled).apply()
        _uiState.update { it.copy(isEqEnabled = enabled) }
        applyDspChainToHardware()
    }

    fun setPreampDb(levelDb: Float) {
        val clamped = levelDb.coerceIn(-12f, 12f)
        prefs.edit()
            .putFloat(KEY_EQ_PREAMP_DB, clamped)
            .putString(KEY_EQ_PRESET, EqPreset.MODIFIED.name)
            .remove(KEY_EQ_ACTIVE_CUSTOM_NAME)
            .apply()
        _uiState.update {
            it.copy(
                preampDb = clamped,
                selectedEqPreset = EqPreset.MODIFIED,
                activeCustomPresetName = null
            )
        }
        applyDspChainToHardware()
    }

    fun setEqBandLevelDb(bandIndex: Int, levelDb: Float) {
        val clamped = levelDb.coerceIn(-12f, 12f)
        prefs.edit()
            .putFloat("$KEY_EQ_BAND_PREFIX$bandIndex", clamped)
            .putString(KEY_EQ_PRESET, EqPreset.MODIFIED.name)
            .remove(KEY_EQ_ACTIVE_CUSTOM_NAME)
            .apply()
        _uiState.update { state ->
            val updatedBands = state.eqBands.map {
                if (it.bandIndex == bandIndex) it.copy(levelDb = clamped) else it
            }
            state.copy(
                eqBands = updatedBands,
                selectedEqPreset = EqPreset.MODIFIED,
                activeCustomPresetName = null
            )
        }
        applyDspChainToHardware()
    }

    fun applyEqPreset(preset: EqPreset) {
        val editor = prefs.edit()
            .putString(KEY_EQ_PRESET, preset.name)
            .remove(KEY_EQ_ACTIVE_CUSTOM_NAME)
            .putFloat(KEY_EQ_PREAMP_DB, preset.preampDb)
            .putBoolean(KEY_EQ_ENABLED, true)

        preset.bandLevelsDb.forEachIndexed { index, db ->
            editor.putFloat("$KEY_EQ_BAND_PREFIX$index", db)
        }
        editor.apply()

        _uiState.update {
            it.copy(
                isEqEnabled = true,
                selectedEqPreset = preset,
                activeCustomPresetName = null,
                isEqPresetsDialogVisible = false,
                preampDb = preset.preampDb,
                eqBands = buildTwelveEqBands(preset.bandLevelsDb)
            )
        }
        applyDspChainToHardware()
    }

    fun applyCustomEqProfile(profile: CustomEqProfile) {
        val editor = prefs.edit()
            .putString(KEY_EQ_PRESET, EqPreset.MODIFIED.name)
            .putString(KEY_EQ_ACTIVE_CUSTOM_NAME, profile.name)
            .putFloat(KEY_EQ_PREAMP_DB, profile.preampDb)
            .putBoolean(KEY_EQ_ENABLED, true)

        profile.bandLevelsDb.forEachIndexed { index, db ->
            editor.putFloat("$KEY_EQ_BAND_PREFIX$index", db)
        }
        editor.apply()

        _uiState.update {
            it.copy(
                isEqEnabled = true,
                selectedEqPreset = EqPreset.MODIFIED,
                activeCustomPresetName = profile.name,
                isEqPresetsDialogVisible = false,
                preampDb = profile.preampDb,
                eqBands = buildTwelveEqBands(profile.bandLevelsDb)
            )
        }
        applyDspChainToHardware()
    }

    fun resetEqToDefault() {
        applyEqPreset(EqPreset.FLAT)
        viewModelScope.launch {
            _uiState.update { it.copy(eqSaveStatusMessage = "RESET TO 0 dB") }
            delay(1100L)
            _uiState.update { it.copy(eqSaveStatusMessage = null) }
        }
    }

    fun saveNamedCustomEqProfile(rawName: String) {
        val cleanName = rawName.trim().uppercase()
        if (cleanName.isEmpty()) return

        val state = _uiState.value
        val currentBandValues = state.eqBands.map { it.levelDb }
        val newProfile = CustomEqProfile(
            name = cleanName,
            preampDb = state.preampDb,
            bandLevelsDb = currentBandValues
        )

        val updatedProfiles = listOf(newProfile) + state.customEqProfiles.filterNot {
            it.name.equals(cleanName, ignoreCase = true)
        }
        savePersistedCustomEqProfiles(updatedProfiles)

        val editor = prefs.edit()
            .putBoolean(KEY_EQ_SAVED_CUSTOM_FLAG, true)
            .putString(KEY_EQ_PRESET, EqPreset.MODIFIED.name)
            .putString(KEY_EQ_ACTIVE_CUSTOM_NAME, cleanName)
            .putFloat(KEY_EQ_PREAMP_DB, state.preampDb)

        state.eqBands.forEach { band ->
            editor.putFloat("$KEY_EQ_BAND_PREFIX${band.bandIndex}", band.levelDb)
        }
        editor.apply()

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    customEqProfiles = updatedProfiles,
                    selectedEqPreset = EqPreset.MODIFIED,
                    activeCustomPresetName = cleanName,
                    isEqSaveLedLit = true,
                    eqSaveStatusMessage = "SAVED: $cleanName"
                )
            }
            delay(1400L)
            _uiState.update {
                it.copy(eqSaveStatusMessage = null)
            }
        }
    }

    fun deleteCustomEqProfile(profileName: String) {
        val state = _uiState.value
        val updatedProfiles = state.customEqProfiles.filterNot {
            it.name.equals(profileName, ignoreCase = true)
        }
        savePersistedCustomEqProfiles(updatedProfiles)

        val wasActive = state.activeCustomPresetName?.equals(profileName, ignoreCase = true) == true
        if (wasActive) {
            prefs.edit()
                .remove(KEY_EQ_ACTIVE_CUSTOM_NAME)
                .putString(KEY_EQ_PRESET, EqPreset.MODIFIED.name)
                .apply()
        }

        _uiState.update {
            it.copy(
                customEqProfiles = updatedProfiles,
                activeCustomPresetName = if (wasActive) null else it.activeCustomPresetName,
                selectedEqPreset = if (wasActive) EqPreset.MODIFIED else it.selectedEqPreset
            )
        }
    }

    fun saveCustomEqCurve() {
        saveNamedCustomEqProfile("CUSTOM")
    }

    fun setBassDb(levelDb: Float) {
        val clamped = levelDb.coerceIn(-12f, 12f)
        prefs.edit().putFloat(KEY_DSP_BASS_DB, clamped).apply()
        _uiState.update { it.copy(bassDb = clamped) }
        applyDspChainToHardware()
    }

    fun setMidsDb(levelDb: Float) {
        val clamped = levelDb.coerceIn(-12f, 12f)
        prefs.edit().putFloat(KEY_DSP_MIDS_DB, clamped).apply()
        _uiState.update { it.copy(midsDb = clamped) }
        applyDspChainToHardware()
    }

    fun setTrebleDb(levelDb: Float) {
        val clamped = levelDb.coerceIn(-12f, 12f)
        prefs.edit().putFloat(KEY_DSP_TREBLE_DB, clamped).apply()
        _uiState.update { it.copy(trebleDb = clamped) }
        applyDspChainToHardware()
    }

    fun setCompressorAmount(amount: Float) {
        val clamped = amount.coerceIn(0f, 10f)
        prefs.edit().putFloat(KEY_DSP_COMPRESSOR, clamped).apply()
        _uiState.update { it.copy(compressorAmount = clamped) }
        applyDspChainToHardware()
    }

    fun setBalance(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        prefs.edit().putFloat(KEY_DSP_BALANCE, clamped).apply()
        _uiState.update { it.copy(balance = clamped) }
        applyDspChainToHardware()
    }

    fun setEffectsSpeedRpm(rpm: Int) {
        val validRpm = when (rpm) {
            33, 78 -> rpm
            else -> 45
        }
        prefs.edit().putInt(KEY_DSP_SPEED_RPM, validRpm).apply()
        _uiState.update { it.copy(effectsSpeedRpm = validRpm) }
        PlaybackService.setEffectsSpeedRpm(validRpm)
    }

    fun setEffectsBypassEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DSP_EFFECTS_BYPASS, enabled).apply()
        _uiState.update { it.copy(effectsBypassEnabled = enabled) }
        applyDspChainToHardware()
    }

    fun setMonoEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DSP_MONO_ENABLED, enabled).apply()
        _uiState.update { it.copy(monoEnabled = enabled) }
        applyDspChainToHardware()
    }

    fun resetEffectsDsp() {
        prefs.edit()
            .putFloat(KEY_DSP_BASS_DB, 0f)
            .putFloat(KEY_DSP_MIDS_DB, 0f)
            .putFloat(KEY_DSP_TREBLE_DB, 0f)
            .putFloat(KEY_DSP_COMPRESSOR, 0f)
            .putFloat(KEY_DSP_BALANCE, 0f)
            .putInt(KEY_DSP_SPEED_RPM, 45)
            .apply()
        _uiState.update {
            it.copy(
                bassDb = 0f,
                midsDb = 0f,
                trebleDb = 0f,
                compressorAmount = 0f,
                balance = 0f,
                effectsSpeedRpm = 45
            )
        }
        PlaybackService.setEffectsSpeedRpm(45)
        applyDspChainToHardware()
    }

    /**
     * Pushes the 12 UI frequency bands (32Hz..16kHz), Preamp dB, Effects & DSP controls,
     * BYPASS flag, MONO flag, and EQ ON/OFF state directly into ExoPlayer's custom
     * 32-bit float [VinylDspAudioProcessor]. Turntable RPM speed/pitch runs on ExoPlayer PlaybackParameters.
     */
    private fun applyDspChainToHardware() {
        val state = _uiState.value
        mediaController?.volume = 1.0f
        PlaybackService.updateDspState(
            enabled = state.isEqEnabled,
            preampDb = state.preampDb,
            bandLevelsDb = state.eqBands.map { it.levelDb }
        )
        PlaybackService.updateEffectsState(
            balance = state.balance,
            tone = 0f,
            bassDb = state.bassDb,
            midsDb = state.midsDb,
            trebleDb = state.trebleDb,
            compressorAmount = state.compressorAmount,
            limitsEnabled = false,
            effectsBypass = state.effectsBypassEnabled,
            monoEnabled = state.monoEnabled
        )
    }

    private fun interpolateLogFrequencyDb(
        targetLogFreq: Double,
        uiLogFreqs: List<Double>,
        uiBands: List<EqBandState>
    ): Float {
        if (targetLogFreq <= uiLogFreqs.first()) return uiBands.first().levelDb
        if (targetLogFreq >= uiLogFreqs.last()) return uiBands.last().levelDb

        for (i in 0 until uiLogFreqs.size - 1) {
            val lowLog = uiLogFreqs[i]
            val highLog = uiLogFreqs[i + 1]
            if (targetLogFreq in lowLog..highLog) {
                val span = (highLog - lowLog).coerceAtLeast(1e-5)
                val t = ((targetLogFreq - lowLog) / span).toFloat().coerceIn(0f, 1f)
                val lowDb = uiBands[i].levelDb
                val highDb = uiBands[i + 1].levelDb
                return lowDb + (highDb - lowDb) * t
            }
        }
        return 0f
    }

    // --- Persisted Hardware Settings Controls ---

    fun selectTheme(theme: ThemeId) {
        val isLight = theme.usesLightChrome
        prefs.edit()
            .putString(KEY_SELECTED_THEME, theme.name)
            .putBoolean(KEY_LIGHT_THEME, isLight)
            .apply()
        _uiState.update {
            it.copy(
                selectedTheme = theme,
                isLightTheme = isLight
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                com.example.widget.TurntableWidgetUpdater.updateAllWidgets(getApplication())
            }
        }
    }

    fun setLightTheme(isLight: Boolean) {
        selectTheme(if (isLight) ThemeId.CLASSIC_LIGHT else ThemeId.CLASSIC_DARK)
    }

    fun setGaplessPlayback(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GAPLESS, enabled).apply()
        _uiState.update { it.copy(gaplessPlayback = enabled) }
        PlaybackService.setGaplessEnabled(enabled)
    }

    fun toggleHapticFeedback(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
        _uiState.update { it.copy(hapticFeedbackEnabled = enabled) }
    }

    fun setPowerSaving(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_POWER_SAVING, enabled).apply()
        _uiState.update { it.copy(powerSavingEnabled = enabled) }
    }

    fun setShowAlbumArtOnVinyl(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_ALBUM_ART, show).apply()
        if (!show) {
            repository.clearArtworkCache()
        }
        _uiState.update { it.copy(showAlbumArtOnVinyl = show) }
    }

    fun setVinylSpeedRpm(rpm: Int) {
        val validRpm = if (rpm == 45) 45 else 33
        prefs.edit().putInt(KEY_VINYL_SPEED, validRpm).apply()
        _uiState.update { it.copy(vinylSpeedRpm = validRpm) }
    }

    fun setSleepTimerOption(option: SleepTimerMinutes) {
        prefs.edit().putInt(KEY_SLEEP_TIMER, option.minutes).apply()
        PlaybackService.scheduleSleepTimer(option.minutes)
        _uiState.update {
            it.copy(
                sleepTimerOption = option,
                sleepTimerRemainingSec = option.minutes * 60
            )
        }
        syncSleepTimerUiCountdown()
    }

    /**
     * Runs the 1Hz UI countdown strictly while the app is in the foreground AND Settings is open.
     * Actual timer expiration is handled independently by [PlaybackService.scheduleSleepTimer]
     * with a single zero-polling delay, so zero timers tick in the background or when hidden.
     */
    private fun syncSleepTimerUiCountdown() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (!isUiInForeground || !_uiState.value.isSettingsVisible || _uiState.value.sleepTimerOption == SleepTimerMinutes.OFF) {
            return
        }
        sleepTimerJob = viewModelScope.launch {
            while (isActive &&
                isUiInForeground &&
                _uiState.value.isSettingsVisible &&
                _uiState.value.sleepTimerOption != SleepTimerMinutes.OFF
            ) {
                val endElapsedMs = PlaybackService.sleepTimerEndElapsedRealtimeMs
                if (endElapsedMs <= 0L) break
                val remainingMs = (endElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                val remainingSec = ((remainingMs + 999L) / 1000L).toInt()
                _uiState.update { it.copy(sleepTimerRemainingSec = remainingSec) }
                if (remainingMs <= 0L) break
                delay(1000L)
            }
        }
    }

    fun toggleHighContrastLeds(enabled: Boolean) {
        _uiState.update { it.copy(highContrastLeds = enabled) }
    }

    private fun handleReferenceSynthTrackEnd() {
        val state = _uiState.value
        val controller = mediaController ?: return
        if (simulatedPositionMs + 1000L < state.durationMs) {
            controller.seekTo(0L)
            controller.play()
        } else {
            when (state.repeatOption) {
                RepeatOption.REPEAT_SELECTED_TRACK -> {
                    simulatedPositionMs = 0L
                    lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
                    _uiState.update {
                        it.copy(
                            currentPositionMs = 0L,
                            seekGeneration = it.seekGeneration + 1
                        )
                    }
                    controller.seekTo(0L)
                    controller.play()
                }
                RepeatOption.DONT_REPEAT -> {
                    // In DON'T REPEAT mode, immediately pause at the end of the single track and seek to 0L
                    simulatedPositionMs = 0L
                    lastSimulatedPollElapsedMs = SystemClock.elapsedRealtime()
                    _uiState.update {
                        it.copy(
                            isPlaying = false,
                            currentPositionMs = 0L,
                            seekGeneration = it.seekGeneration + 1
                        )
                    }
                    controller.pause()
                    controller.seekTo(0L)
                    persistPlaybackSnapshotAsync(positionMs = 0L)
                }
                else -> skipToNext()
            }
        }
    }

    fun onUiForegroundChanged(inForeground: Boolean) {
        isUiInForeground = inForeground
        if (inForeground) {
            viewModelScope.launch(Dispatchers.IO) {
                val latestOpacity = com.example.widget.TurntableWidgetRenderer.getGlobalWidgetOpacityPercent(
                    getApplication()
                )
                if (latestOpacity != _uiState.value.widgetOpacityPercent) {
                    _uiState.update { it.copy(widgetOpacityPercent = latestOpacity) }
                }
            }
            syncPlaybackPositionFromController()
            syncSleepTimerUiCountdown()
        } else {
            sleepTimerJob?.cancel()
            sleepTimerJob = null
            persistPlaybackSnapshotAsync(positionMs = pollCurrentPositionMs(), updateWidgets = true)
        }
    }

    fun setWidgetOpacityPercent(opacityPercent: Int) {
        val clamped = opacityPercent.coerceIn(0, 100)
        com.example.widget.TurntableWidgetRenderer.setGlobalWidgetOpacityPercent(
            context = getApplication(),
            opacityPercent = clamped
        )
        _uiState.update { it.copy(widgetOpacityPercent = clamped) }
        persistPlaybackSnapshotAsync(positionMs = pollCurrentPositionMs(), updateWidgets = true)
    }

    private fun syncPlaybackPositionFromController() {
        val controller = mediaController ?: return
        val state = _uiState.value
        val track = state.currentTrack ?: return
        val playing = controller.isPlaying
        if (!track.isReferenceSynth) {
            val pos = controller.currentPosition.coerceAtLeast(0L)
            val dur = controller.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: track.durationMs
            _uiState.update {
                it.copy(
                    isPlaying = playing,
                    currentPositionMs = pos.coerceAtMost(dur),
                    seekGeneration = it.seekGeneration + 1,
                    durationMs = dur
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    isPlaying = playing,
                    currentPositionMs = simulatedPositionMs,
                    seekGeneration = it.seekGeneration + 1
                )
            }
        }
    }

    /**
     * Called strictly by the isolated [com.example.ui.components.SeekBarSection] composable once per
     * second (`delay(1000L)`) while playing and at least STARTED. Never mutates `_uiState` on regular
     * 1Hz ticks, guaranteeing zero recomposition of the album art, top bar, or transport buttons.
     */
    fun pollCurrentPositionMs(): Long {
        val state = _uiState.value
        val track = state.currentTrack ?: return state.currentPositionMs
        val controller = mediaController
        val livePos = if (track.isReferenceSynth || controller == null) {
            if (state.isPlaying) {
                val now = SystemClock.elapsedRealtime()
                val delta = if (lastSimulatedPollElapsedMs > 0L) {
                    (now - lastSimulatedPollElapsedMs).coerceIn(0L, 2500L)
                } else {
                    1000L
                }
                lastSimulatedPollElapsedMs = now
                val nextPos = simulatedPositionMs + delta
                if (nextPos >= state.durationMs) {
                    simulatedPositionMs = state.durationMs
                    handleReferenceSynthTrackEnd()
                } else {
                    simulatedPositionMs = nextPos
                }
            }
            simulatedPositionMs.coerceIn(0L, state.durationMs)
        } else {
            val pos = controller.currentPosition.coerceAtLeast(0L)
            val dur = controller.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: state.durationMs
            pos.coerceAtMost(dur)
        }

        if (state.isPlaying) {
            val nowElapsed = SystemClock.elapsedRealtime()
            if (nowElapsed - lastPositionPersistElapsedMs >= 5000L) {
                lastPositionPersistElapsedMs = nowElapsed
                // Save position snapshot to SharedPreferences without polling/redrawing widgets
                persistPlaybackSnapshotAsync(track = track, positionMs = livePos, updateWidgets = false)
            }
        }

        return livePos
    }

    override fun onCleared() {
        val state = _uiState.value
        val track = state.currentTrack
        if (track != null) {
            val rawPos = if (track.isReferenceSynth || mediaController == null) {
                simulatedPositionMs
            } else {
                mediaController?.currentPosition?.coerceAtLeast(0L) ?: state.currentPositionMs
            }
            val safePos = rawPos.coerceIn(0L, track.durationMs.coerceAtLeast(0L))
            // Persist directly via SharedPreferences.apply() instead of viewModelScope (cancelled by super.onCleared())
            prefs.edit()
                .putLong(KEY_LAST_TRACK_ID, track.id)
                .putString(KEY_LAST_TRACK_URI, track.uri.toString())
                .putString(KEY_LAST_QUEUE_CONTEXT, state.activeQueueContext)
                .putLong(KEY_LAST_POSITION_MS, safePos)
                .apply()
            val dur = state.durationMs.coerceAtLeast(1000L)
            val frac = (safePos.toFloat() / dur.toFloat()).coerceIn(0.05f, 1f)
            com.example.widget.TurntableWidgetRenderer.saveWidgetPlaybackSnapshot(
                context = getApplication(),
                snapshot = com.example.widget.WidgetPlaybackSnapshot(
                    trackId = track.id,
                    trackUriString = track.uri.toString(),
                    artist = track.artist,
                    title = track.title,
                    album = track.album,
                    sampleRateText = track.formattedSampleRate,
                    bitrateText = track.formattedBitrate,
                    isPlaying = state.isPlaying,
                    repeatOption = state.repeatOption,
                    progressFraction = frac
                )
            )
        }
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        loadInitialJob?.cancel()
        loadInitialJob = null
        PlaybackService.audioSessionListener = null
        PlaybackService.sleepTimerExpiredListener = null
        PlaybackService.widgetActionListener = null
        mediaController?.removeListener(playerListener)
        mediaController = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onCleared()
    }
}
