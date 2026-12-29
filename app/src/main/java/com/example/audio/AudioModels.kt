package com.example.audio

import android.net.Uri
import androidx.compose.runtime.Immutable

enum class RepeatOption(val label: String) {
    REPEAT_ALL_SONGS("REPEAT ALL SONGS"),
    REPEAT_SELECTED_TRACK("REPEAT SELECTED TRACK"),
    REPEAT_ALBUM("REPEAT ALBUM"),
    DONT_REPEAT("DON'T REPEAT")
}

enum class BrowseCategory(
    val navLabel: String,
    val headerTitle: String,
    val tabLabel: String,
    val searchPlaceholder: String
) {
    NONE("", "", "", ""),
    ALL_SONGS("ALL\nSONGS", "ALL SONGS", "ALL SONGS", "SEARCH TRACK OR ARTIST..."),
    ARTIST("ARTIST", "ARTISTS", "ARTIST", "SEARCH ARTIST..."),
    ALBUM("ALBUM", "ALBUMS", "ALBUM", "SEARCH ALBUM..."),
    TITLE("TITLE", "TITLE", "TITLE", "SEARCH TITLE..."),
    GENRE("GENRE", "GENRE", "GENRE", "SEARCH GENRE..."),
    MY_PLAYLISTS("MY\nPLAYLIST", "MY PLAYLISTS", "MY PLAYLIST", "SEARCH PLAYLIST...");

    val label: String
        get() = navLabel
}

/**
 * Lightweight, immutable song model containing ONLY primitives and Uri.
 * Zero Bitmap or ByteArray fields are stored in memory on the model.
 */
@Immutable
data class AudioTrack(
    val id: Long,
    val uri: Uri,
    val albumId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    val sampleRateHz: Int = 44100,
    val bitrateKbps: Int = 320,
    val isLossless: Boolean = false,
    val isReferenceSynth: Boolean = false,
    val fileSizeBytes: Long = 0L,
    val canonicalPath: String = ""
) {
    val duration: Long
        get() = durationMs

    val bitrate: Int
        get() = bitrateKbps

    val sampleRate: Int
        get() = sampleRateHz

    val formattedSampleRate: String
        get() = "${sampleRateHz}Hz"

    val formattedBitrate: String
        get() = if (isLossless) "FLAC" else "${bitrateKbps}kbps"

    val shortFormatLabel: String
        get() = if (isLossless) "FLAC" else "${bitrateKbps}K"

    val titleSectionLetter: Char
        get() = firstEnglishLetterOrHash(title)
}

typealias Song = AudioTrack

/**
 * Reference-only playlist metadata model.
 * Stores ONLY existing MediaStore song.id and content:// URI references — NEVER copies or duplicates audio files.
 */
@Immutable
data class CustomPlaylist(
    val id: String,
    val title: String,
    val createdAtEpochMs: Long,
    val createdDateLabel: String,
    val trackIds: List<Long> = emptyList(),
    val trackUriStrings: List<String> = emptyList(),
    val isFavorites: Boolean = false
) {
    fun containsTrack(track: AudioTrack): Boolean {
        val uriStr = track.uri.toString()
        return trackIds.contains(track.id) || (uriStr.isNotBlank() && trackUriStrings.contains(uriStr))
    }
}

fun formatPlaylistCreationDate(epochMs: Long): String {
    if (epochMs <= 0L) return "TODAY"
    val now = System.currentTimeMillis()
    val diffMs = now - epochMs
    val oneDayMs = 24L * 60L * 60L * 1000L
    if (diffMs in oneDayMs until (2L * oneDayMs)) {
        return "yesterday"
    }
    return try {
        val sdf = java.text.SimpleDateFormat("MM/dd", java.util.Locale.US)
        sdf.format(java.util.Date(epochMs))
    } catch (_: Exception) {
        "TODAY"
    }
}

@Immutable
data class CustomScanFolder(
    val uriString: String,
    val displayPath: String,
    val relativePathPrefix: String
)

@Immutable
data class ArtistGroup(
    val artistName: String,
    val albumCount: Int,
    val songCount: Int,
    val tracks: List<AudioTrack>
)

@Immutable
data class AlbumGroup(
    val albumName: String,
    val artistName: String,
    val songCount: Int,
    val tracks: List<AudioTrack>
)

@Immutable
data class GenreGroup(
    val genreName: String,
    val albumCount: Int,
    val songCount: Int,
    val tracks: List<AudioTrack>
)

@Immutable
data class LibraryDrillDown(
    val parentCategory: BrowseCategory,
    val title: String,
    val tracks: List<AudioTrack>,
    val playlistId: String? = null
)

@Immutable
data class LastOpenedLibraryRoute(
    val category: BrowseCategory = BrowseCategory.ALL_SONGS,
    val drillDown: LibraryDrillDown? = null
)

@Immutable
data class TrackTechnicalDetails(
    val sampleRateHz: Int = 44100,
    val bitrateKbps: Int = 320,
    val isLossless: Boolean = false,
    val genre: String = "ROCK"
)

/**
 * Returns the uppercase English letter 'A'..'Z' for the first character of [text] (ignoring leading
 * whitespace), or '#' for numeric / non-Latin characters.
 */
fun firstEnglishLetterOrHash(text: String): Char {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return '#'
    val first = trimmed[0].uppercaseChar()
    return if (first in 'A'..'Z') first else '#'
}

/**
 * Strict ascending English alphabetical comparator (A–Z first using CASE_INSENSITIVE_ORDER,
 * placing '#' / numeric / non-Latin entries cleanly under '#').
 */
val EnglishAlphabeticalComparator: Comparator<String> = Comparator { a, b ->
    val letterA = firstEnglishLetterOrHash(a)
    val letterB = firstEnglishLetterOrHash(b)
    when {
        letterA == '#' && letterB != '#' -> 1
        letterA != '#' && letterB == '#' -> -1
        else -> String.CASE_INSENSITIVE_ORDER.compare(a.trim(), b.trim())
    }
}
