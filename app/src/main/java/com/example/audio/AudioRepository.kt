package com.example.audio

import android.content.ContentUris
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class AudioRepository(context: Context) {
    private val context: Context = context.applicationContext

    companion object {
        private val SUPPORTED_AUDIO_EXTENSIONS = setOf(
            "mp3", "flac", "wav", "m4a", "ogg", "aac", "opus"
        )

        fun syntheticAlbumIdFor(albumName: String, fallbackSeed: Long): Long {
            val hash = abs(albumName.trim().uppercase(Locale.US).hashCode().toLong())
            return if (hash > 0L) 1_000_000L + hash else 1_000_000L + abs(fallbackSeed)
        }
    }

    fun clearArtworkCache() {
        AlbumArtCacheManager.clearCache()
    }

    fun evictTrackArtwork(track: AudioTrack) {
        AlbumArtCacheManager.evictTrack(track)
    }

    /**
     * Deletes the audio file backing [track] from device storage when confirmed by the user
     * (used as a fallback on Android 10 and below, SAF document URIs, or after scoped storage confirmation).
     */
    suspend fun deleteAudioTrackFromStorage(track: AudioTrack): Boolean = withContext(Dispatchers.IO) {
        var deleted = false
        try {
            if (!track.isReferenceSynth && track.uri != Uri.EMPTY) {
                val scheme = track.uri.scheme?.lowercase(Locale.US)
                if (scheme == "content") {
                    try {
                        val rows = context.contentResolver.delete(track.uri, null, null)
                        if (rows > 0) deleted = true
                    } catch (_: Exception) {
                    }
                    if (!deleted && DocumentsContract.isDocumentUri(context, track.uri)) {
                        try {
                            deleted = DocumentsContract.deleteDocument(context.contentResolver, track.uri)
                        } catch (_: Exception) {
                        }
                    }
                } else if (scheme == "file") {
                    val path = track.uri.path
                    if (!path.isNullOrBlank()) {
                        val f = File(path)
                        if (f.exists() && f.delete()) deleted = true
                    }
                }
            }
            if (!deleted && track.canonicalPath.isNotBlank()) {
                val f = File(track.canonicalPath)
                if (f.exists() && f.delete()) deleted = true
            }
        } catch (_: Exception) {
        }
        deleted
    }

    /**
     * Resolves a human-readable folder display path (e.g. "/Download/Tracks") and
     * a MediaStore-compatible relative path prefix (e.g. "Download/Tracks/") from
     * an OpenDocumentTree URI.
     */
    fun resolveCustomScanFolder(treeUri: Uri): CustomScanFolder {
        var displayPath = "/CustomFolder"
        var relativePrefix = ""

        try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri) ?: ""
            // Typical docId format: "primary:Download/Tracks" or "1A2B-3C4D:Music/Vinyl" or "raw:/storage/emulated/0/Download"
            if (docId.startsWith("raw:", ignoreCase = true)) {
                val rawPath = docId.substringAfter("raw:")
                val rel = rawPath
                    .substringAfter("/storage/emulated/0/", missingDelimiterValue = "")
                    .ifEmpty { rawPath.trim('/') }
                val cleanRel = rel.trim('/')
                if (cleanRel.isNotEmpty()) {
                    displayPath = "/$cleanRel"
                    relativePrefix = "$cleanRel/"
                }
            } else if (docId.contains(":")) {
                val volume = docId.substringBefore(":")
                val rel = docId.substringAfter(":").trim('/')
                if (rel.isNotEmpty()) {
                    displayPath = if (volume.equals("primary", ignoreCase = true)) {
                        "/$rel"
                    } else {
                        "/$volume/$rel"
                    }
                    relativePrefix = "$rel/"
                } else {
                    displayPath = if (volume.equals("primary", ignoreCase = true)) {
                        "/InternalStorage"
                    } else {
                        "/$volume"
                    }
                    relativePrefix = ""
                }
            } else if (docId.isNotBlank()) {
                val clean = docId.trim('/')
                displayPath = "/$clean"
                relativePrefix = "$clean/"
            }
        } catch (_: Exception) {
            val lastSeg = treeUri.lastPathSegment?.substringAfterLast(':')?.trim('/')
            if (!lastSeg.isNullOrBlank()) {
                displayPath = "/$lastSeg"
                relativePrefix = "$lastSeg/"
            }
        }

        return CustomScanFolder(
            uriString = treeUri.toString(),
            displayPath = displayPath,
            relativePathPrefix = relativePrefix
        )
    }

    /**
     * Combined Deduplicated Scan:
     * 1. Scans the default internal `/Music` folder in MediaStore (`IS_MUSIC != 0` AND
     *    (`RELATIVE_PATH` starts with `"Music/"` on Android 10+ or `DATA` contains `"/Music/"`
     *    on older Android versions)) plus any user-added custom folders matched in MediaStore.
     * 2. Traverses user-added SAF `DocumentTree` URIs as a fallback for `.mp3`, `.flac`, `.wav`,
     *    `.m4a`, `.ogg`, `.aac`, `.opus` files not indexed in MediaStore, extracting metadata via
     *    `MediaMetadataRetriever`.
     * 3. Deduplicates tracks by canonical file path and `(title + duration + size)` so overlapping
     *    folders never produce duplicate entries.
     */
    suspend fun loadDeviceAudioTracks(
        customFolders: List<CustomScanFolder> = emptyList()
    ): List<AudioTrack> = withContext(Dispatchers.IO) {
        val rawTracks = mutableListOf<AudioTrack>()
        val knownCanonicalPaths = HashSet<String>()
        val knownSignatures = HashSet<String>()
        val genreMap = loadMediaStoreGenreMap()

        val customPrefixes = customFolders
            .map { it.relativePathPrefix.trim('/').lowercase(Locale.US) }
            .filter { it.isNotEmpty() }

        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            @Suppress("DEPRECATION")
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
            }
        }.toTypedArray()

        // Default `/Music` SQL filter + in-cursor verification for both `/Music` and user-added folders
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    -1
                }
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val rawDataPath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    val rawRelPath = if (relPathCol >= 0) cursor.getString(relPathCol) ?: "" else ""
                    val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol) ?: "" else ""

                    val normalizedRel = rawRelPath.replace('\\', '/').trimStart('/')
                    val normalizedData = rawDataPath.replace('\\', '/')

                    // 1. Check Default /Music scope:
                    // RELATIVE_PATH starts with "Music/" on Android 10+ OR DATA contains "/Music/" on older Android
                    val isInDefaultMusic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && normalizedRel.isNotEmpty()) {
                        normalizedRel.startsWith("Music/", ignoreCase = true) ||
                            normalizedRel.equals("Music", ignoreCase = true)
                    } else {
                        normalizedData.contains("/Music/", ignoreCase = true)
                    }

                    // 2. Check User-Added Custom Folders scope:
                    val isInCustomFolder = customPrefixes.any { prefix ->
                        (normalizedRel.isNotEmpty() && (
                            normalizedRel.startsWith("$prefix/", ignoreCase = true) ||
                                normalizedRel.equals(prefix, ignoreCase = true)
                            )) ||
                            (normalizedData.isNotEmpty() && (
                                normalizedData.contains("/$prefix/", ignoreCase = true) ||
                                    normalizedData.endsWith("/$prefix", ignoreCase = true)
                                ))
                    }

                    if (!isInDefaultMusic && !isInCustomFolder) {
                        continue
                    }

                    val id = cursor.getLong(idCol)
                    val rawAlbumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol) else 0L
                    val rawTitle = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.').takeIf { it.isNotBlank() }
                        ?: "UNKNOWN TRACK"
                    val rawArtist = cursor.getString(artistCol)?.takeIf {
                        it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
                    } ?: "UNKNOWN ARTIST"
                    val rawAlbum = cursor.getString(albumCol)?.takeIf {
                        it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
                    } ?: "UNKNOWN ALBUM"
                    val albumUpper = rawAlbum.trim().uppercase(Locale.US)
                    val resolvedAlbumId = if (rawAlbumId > 0L) {
                        rawAlbumId
                    } else {
                        syntheticAlbumIdFor(albumUpper, id)
                    }
                    val directGenre = if (genreCol >= 0) cursor.getString(genreCol) else null
                    val resolvedGenre = directGenre?.takeIf {
                        it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
                    } ?: genreMap[id] ?: "UNKNOWN GENRE"

                    val duration = cursor.getLong(durationCol).coerceAtLeast(1000L)
                    val fileSize = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                    val mime = cursor.getString(mimeCol) ?: ""
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )

                    val isLossless = mime.contains("flac", ignoreCase = true) ||
                        mime.contains("wav", ignoreCase = true) ||
                        mime.contains("alac", ignoreCase = true) ||
                        displayName.endsWith(".flac", ignoreCase = true) ||
                        displayName.endsWith(".wav", ignoreCase = true)

                    val canonicalPath = buildCanonicalPathKey(
                        dataPath = normalizedData,
                        relativePath = normalizedRel,
                        displayName = displayName
                    )
                    val titleUpper = rawTitle.trim().uppercase(Locale.US)
                    val signature = buildTrackSignature(titleUpper, duration, fileSize)

                    if ((canonicalPath.isNotEmpty() && !knownCanonicalPaths.add(canonicalPath)) ||
                        !knownSignatures.add(signature)
                    ) {
                        continue
                    }
                    if (canonicalPath.isNotEmpty()) {
                        knownCanonicalPaths.add(canonicalPath)
                    }

                    rawTracks.add(
                        AudioTrack(
                            id = id,
                            uri = contentUri,
                            albumId = resolvedAlbumId,
                            title = titleUpper,
                            artist = rawArtist.trim().uppercase(Locale.US),
                            album = albumUpper,
                            genre = resolvedGenre.trim().uppercase(Locale.US),
                            durationMs = duration,
                            sampleRateHz = 44100,
                            bitrateKbps = if (isLossless) 1411 else 320,
                            isLossless = isLossless,
                            isReferenceSynth = false,
                            fileSizeBytes = fileSize,
                            canonicalPath = canonicalPath
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted yet
        } catch (_: Exception) {
            // Ignore query exceptions
        }

        // Step 2: SAF DocumentTree traversal fallback for user-added folders
        // Catches audio files in custom folders (e.g. /Download, SD card, custom directories)
        // that were not indexed by MediaStore or had IS_MUSIC == 0.
        var syntheticIdSeed = 500_000L
        for (folder in customFolders) {
            val treeUri = try {
                Uri.parse(folder.uriString)
            } catch (_: Exception) {
                null
            } ?: continue

            val treeTracks = scanSafDocumentTreeForAudio(
                treeUri = treeUri,
                folderPrefix = folder.relativePathPrefix,
                knownCanonicalPaths = knownCanonicalPaths,
                knownSignatures = knownSignatures,
                startId = syntheticIdSeed
            )
            rawTracks.addAll(treeTracks)
            syntheticIdSeed += treeTracks.size + 100L
        }

        rawTracks.sortedWith { a, b -> EnglishAlphabeticalComparator.compare(a.title, b.title) }
    }

    private fun buildCanonicalPathKey(
        dataPath: String,
        relativePath: String,
        displayName: String
    ): String {
        val cleanData = dataPath.trim().replace('\\', '/')
        if (cleanData.isNotEmpty()) {
            val afterEmulated = cleanData.substringAfter("/storage/emulated/0/", missingDelimiterValue = "")
            if (afterEmulated.isNotEmpty()) {
                return afterEmulated.trim('/').lowercase(Locale.US)
            }
            return cleanData.trim('/').lowercase(Locale.US)
        }
        val cleanRel = relativePath.trim().replace('\\', '/').trim('/')
        val cleanName = displayName.trim()
        if (cleanRel.isNotEmpty() && cleanName.isNotEmpty()) {
            return "$cleanRel/$cleanName".lowercase(Locale.US)
        }
        return cleanName.lowercase(Locale.US)
    }

    private fun buildTrackSignature(
        titleUpper: String,
        durationMs: Long,
        sizeBytes: Long
    ): String {
        // Round duration to nearest second so MediaStore and MediaMetadataRetriever match cleanly
        val durationSec = (durationMs / 1000L).coerceAtLeast(1L)
        return "$titleUpper|$durationSec|$sizeBytes"
    }

    /**
     * Traverses a user-selected SAF DocumentTree URI (analogous to DocumentFile.fromTreeUri)
     * for `.mp3`, `.flac`, `.wav`, `.m4a`, `.ogg`, `.aac`, `.opus` files, skipping files already
     * matched in MediaStore and using MediaMetadataRetriever only for newly discovered files.
     */
    private fun scanSafDocumentTreeForAudio(
        treeUri: Uri,
        folderPrefix: String,
        knownCanonicalPaths: MutableSet<String>,
        knownSignatures: MutableSet<String>,
        startId: Long
    ): List<AudioTrack> {
        val discovered = mutableListOf<AudioTrack>()
        val rootDocId = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (_: Exception) {
            null
        } ?: return discovered

        var nextId = startId

        fun traverseDirectory(parentDocId: String, currentRelDir: String, depth: Int) {
            if (depth > 4) return
            val childrenUri = try {
                DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            } catch (_: Exception) {
                return
            }

            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE
            )

            val subDirectories = mutableListOf<Pair<String, String>>()

            try {
                context.contentResolver.query(
                    childrenUri,
                    projection,
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val docIdCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                    while (cursor.moveToNext()) {
                        val childDocId = if (docIdCol >= 0) cursor.getString(docIdCol) else null
                        if (childDocId.isNullOrBlank()) continue
                        val displayName = (if (nameCol >= 0) cursor.getString(nameCol) else null)?.trim() ?: ""
                        val mimeType = (if (mimeCol >= 0) cursor.getString(mimeCol) else null) ?: ""
                        val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L

                        if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                            val subRel = if (currentRelDir.isEmpty()) displayName else "$currentRelDir/$displayName"
                            subDirectories.add(childDocId to subRel)
                            continue
                        }

                        val ext = displayName.substringAfterLast('.', missingDelimiterValue = "").lowercase(Locale.US)
                        val isSupportedAudio = ext in SUPPORTED_AUDIO_EXTENSIONS ||
                            (mimeType.startsWith("audio/", ignoreCase = true) && ext.isNotEmpty())
                        if (!isSupportedAudio) continue

                        val docRelativePath = extractRelativePathFromDocId(childDocId, currentRelDir, displayName)
                        val canonicalKey = docRelativePath.trim('/').lowercase(Locale.US)
                        if (canonicalKey.isNotEmpty() && canonicalKey in knownCanonicalPaths) {
                            // Already loaded quickly from MediaStore — skip slow MediaMetadataRetriever
                            continue
                        }

                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
                        val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "EXTERNAL TRACK" }
                        val builtTrack = extractTrackViaRetriever(
                            uri = fileUri,
                            trackId = nextId++,
                            fallbackTitle = fallbackTitle,
                            ext = ext,
                            fileSizeBytes = sizeBytes,
                            canonicalPath = canonicalKey
                        )

                        val signature = buildTrackSignature(
                            titleUpper = builtTrack.title,
                            durationMs = builtTrack.durationMs,
                            sizeBytes = builtTrack.fileSizeBytes
                        )

                        if ((canonicalKey.isNotEmpty() && !knownCanonicalPaths.add(canonicalKey)) ||
                            !knownSignatures.add(signature)
                        ) {
                            continue
                        }
                        if (canonicalKey.isNotEmpty()) {
                            knownCanonicalPaths.add(canonicalKey)
                        }
                        discovered.add(builtTrack)
                    }
                }
            } catch (_: Exception) {
                return
            }

            for ((subDocId, subRel) in subDirectories) {
                traverseDirectory(subDocId, subRel, depth + 1)
            }
        }

        val initialRel = folderPrefix.trim('/')
        traverseDirectory(rootDocId, initialRel, depth = 0)
        return discovered
    }

    private fun extractRelativePathFromDocId(
        docId: String,
        fallbackDir: String,
        displayName: String
    ): String {
        if (docId.startsWith("raw:", ignoreCase = true)) {
            val raw = docId.substringAfter("raw:").replace('\\', '/')
            val rel = raw.substringAfter("/storage/emulated/0/", missingDelimiterValue = "")
            if (rel.isNotEmpty()) return rel
            return raw.trim('/')
        }
        if (docId.contains(":")) {
            val afterColon = docId.substringAfter(":").replace('\\', '/').trim('/')
            if (afterColon.isNotEmpty()) return afterColon
        }
        return if (fallbackDir.isNotEmpty()) "$fallbackDir/$displayName" else displayName
    }

    private fun extractTrackViaRetriever(
        uri: Uri,
        trackId: Long,
        fallbackTitle: String,
        ext: String,
        fileSizeBytes: Long,
        canonicalPath: String
    ): AudioTrack {
        val retriever = MediaMetadataRetriever()
        var title = fallbackTitle.uppercase(Locale.US)
        var artist = "UNKNOWN ARTIST"
        var album = "UNKNOWN ALBUM"
        var genre = "UNKNOWN GENRE"
        var duration = 180_000L
        var isLossless = ext == "flac" || ext == "wav"
        var bitrateKbps = if (isLossless) 1411 else 320
        var sampleRate = 44100

        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }?.let { title = it.trim().uppercase(Locale.US) }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                ?.let { artist = it.trim().uppercase(Locale.US) }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                ?.let { album = it.trim().uppercase(Locale.US) }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                ?.let { genre = it.trim().uppercase(Locale.US) }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { duration = it.coerceAtLeast(1000L) }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()?.let { bps ->
                    if (bps > 0) bitrateKbps = (bps / 1000).coerceAtLeast(32)
                }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull()?.let { sr ->
                        if (sr > 0) sampleRate = sr
                    }
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.let { mime ->
                if (mime.contains("flac", ignoreCase = true) || mime.contains("wav", ignoreCase = true)) {
                    isLossless = true
                }
            }
        } catch (_: Exception) {
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        return AudioTrack(
            id = trackId,
            uri = uri,
            albumId = syntheticAlbumIdFor(album, trackId),
            title = title,
            artist = artist,
            album = album,
            genre = genre,
            durationMs = duration,
            sampleRateHz = sampleRate,
            bitrateKbps = bitrateKbps,
            isLossless = isLossless,
            isReferenceSynth = false,
            fileSizeBytes = fileSizeBytes,
            canonicalPath = canonicalPath
        )
    }

    /**
     * Queries MediaStore.Audio.Genres and maps audio_id -> Genre Name.
     */
    private fun loadMediaStoreGenreMap(): Map<Long, String> {
        val audioIdToGenre = mutableMapOf<Long, String>()
        try {
            val genreProjection = arrayOf(
                MediaStore.Audio.Genres._ID,
                MediaStore.Audio.Genres.NAME
            )
            val genresList = mutableListOf<Pair<Long, String>>()
            context.contentResolver.query(
                MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
                genreProjection,
                null,
                null,
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)
                while (cursor.moveToNext()) {
                    val gId = cursor.getLong(idCol)
                    val gName = cursor.getString(nameCol)?.trim()
                    if (!gName.isNullOrEmpty() && !gName.equals("<unknown>", ignoreCase = true)) {
                        genresList.add(gId to gName.uppercase())
                    }
                }
            }

            for ((genreId, genreName) in genresList) {
                val membersUri = MediaStore.Audio.Genres.Members.getContentUri("external", genreId)
                context.contentResolver.query(
                    membersUri,
                    arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID),
                    null,
                    null,
                    null
                )?.use { memberCursor ->
                    val audioIdCol = memberCursor.getColumnIndexOrThrow(MediaStore.Audio.Genres.Members.AUDIO_ID)
                    while (memberCursor.moveToNext()) {
                        val audioId = memberCursor.getLong(audioIdCol)
                        audioIdToGenre[audioId] = genreName
                    }
                }
            }
        } catch (_: Exception) {
        }
        return audioIdToGenre
    }

    suspend fun inspectTrackDetails(
        uri: Uri,
        isReferenceSynth: Boolean = false
    ): TrackTechnicalDetails =
        withContext(Dispatchers.IO) {
            if (isReferenceSynth) {
                return@withContext TrackTechnicalDetails(
                    sampleRateHz = 44100,
                    bitrateKbps = 320,
                    isLossless = false,
                    genre = "ROCK"
                )
            }

            var sampleRate = 44100
            var bitrateKbps = 320
            var isLossless = false
            var genre = "UNKNOWN GENRE"

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toIntOrNull()?.let { bps ->
                        if (bps > 0) {
                            bitrateKbps = (bps / 1000).coerceAtLeast(32)
                        }
                    }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                        ?.toIntOrNull()?.let { sr ->
                            if (sr > 0) sampleRate = sr
                        }
                }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.let { mime ->
                    if (mime.contains("flac", ignoreCase = true)) {
                        isLossless = true
                    }
                }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                    ?.takeIf { it.isNotBlank() }?.let { g ->
                        genre = g.uppercase()
                    }
            } catch (_: Exception) {
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }

            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            val sr = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            if (sr > 0) sampleRate = sr
                        }
                        if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                            val br = format.getInteger(MediaFormat.KEY_BIT_RATE)
                            if (br > 0) bitrateKbps = (br / 1000).coerceAtLeast(32)
                        }
                        if (mime.contains("flac", ignoreCase = true)) {
                            isLossless = true
                        }
                        break
                    }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    extractor.release()
                } catch (_: Exception) {
                }
            }

            TrackTechnicalDetails(
                sampleRateHz = sampleRate,
                bitrateKbps = bitrateKbps,
                isLossless = isLossless,
                genre = genre
            )
        }

    suspend fun buildTrackFromUri(uri: Uri, indexId: Long): AudioTrack = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var title = "EXTERNAL TRACK $indexId"
        var artist = "UNKNOWN ARTIST"
        var album = "UNKNOWN ALBUM"
        var genre = "UNKNOWN GENRE"
        var duration = 200_000L
        var bitrateKbps = 320
        var sampleRate = 44100
        var isLossless = false

        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }?.let { title = it.uppercase() }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }?.let { artist = it.uppercase() }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() }?.let { album = it.uppercase() }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.takeIf { it.isNotBlank() }?.let { genre = it.uppercase() }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { duration = it.coerceAtLeast(1000L) }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()?.let { bitrateKbps = (it / 1000).coerceAtLeast(32) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull()?.let { if (it > 0) sampleRate = it }
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.let { mime ->
                isLossless = mime.contains("flac", ignoreCase = true)
            }
        } catch (_: Exception) {
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        if (title.startsWith("EXTERNAL TRACK ")) {
            resolveDisplayNameWithoutExtension(uri)?.takeIf { it.isNotBlank() }?.let {
                title = it.uppercase()
            }
        }

        AudioTrack(
            id = indexId,
            uri = uri,
            albumId = syntheticAlbumIdFor(album, indexId),
            title = title,
            artist = artist,
            album = album,
            genre = genre,
            durationMs = duration,
            sampleRateHz = sampleRate,
            bitrateKbps = bitrateKbps,
            isLossless = isLossless,
            isReferenceSynth = false
        )
    }

    private fun resolveDisplayNameWithoutExtension(uri: Uri): String? {
        val rawName = try {
            if (uri.scheme == "content") {
                context.contentResolver.query(
                    uri,
                    arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            } else {
                uri.lastPathSegment
            }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
        return rawName
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    /**
     * Generates real playable 44100Hz 16-bit PCM WAV files in cache so that when MediaStore
     * has no local files on a fresh emulator, ExoPlayer still plays real audio with a rich
     * A–Z catalog across Artists, Albums, Titles, and Genres matching the reference mockups.
     */
    suspend fun ensureBuiltInVinylTracks(): List<AudioTrack> = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "turntable_synth_audio").apply { mkdirs() }

        data class PresetSpec(
            val id: Long,
            val fileName: String,
            val artist: String,
            val title: String,
            val album: String,
            val genre: String,
            val baseFreq: Double,
            val durationSec: Int,
            val sampleRate: Int,
            val bitrateKbps: Int,
            val isLossless: Boolean
        )

        val presets = listOf(
            PresetSpec(
                id = 9001L,
                fileName = "london_calling_master.wav",
                artist = "THE CLASH",
                title = "LONDON CALLING",
                album = "LONDON CALLING (REMASTERED)",
                genre = "ROCK",
                baseFreq = 164.81,
                durationSec = 200, // 03:20
                sampleRate = 44100,
                bitrateKbps = 320,
                isLossless = false
            ),
            PresetSpec(
                id = 9002L,
                fileName = "about_a_girl.wav",
                artist = "NIRVANA",
                title = "ABOUT A GIRL",
                album = "BLEACH",
                genre = "ROCK",
                baseFreq = 146.83,
                durationSec = 168, // 02:48
                sampleRate = 44100,
                bitrateKbps = 320,
                isLossless = false
            ),
            PresetSpec(
                id = 9003L,
                fileName = "another_brick_in_the_wall.wav",
                artist = "PINK FLOYD",
                title = "ANOTHER BRICK IN THE WALL",
                album = "THE WALL",
                genre = "ROCK",
                baseFreq = 146.83,
                durationSec = 191, // 03:11
                sampleRate = 48000,
                bitrateKbps = 1411,
                isLossless = true
            ),
            PresetSpec(
                id = 9004L,
                fileName = "a_forest.wav",
                artist = "THE CURE",
                title = "A FOREST",
                album = "SEVENTEEN SECONDS",
                genre = "ELECTRONIC",
                baseFreq = 220.00,
                durationSec = 355, // 05:55
                sampleRate = 44100,
                bitrateKbps = 320,
                isLossless = false
            ),
            PresetSpec(
                id = 9005L,
                fileName = "babe_im_gonna_leave_you.wav",
                artist = "LED ZEPPELIN",
                title = "BABE I'M GONNA LEAVE YOU",
                album = "LED ZEPPELIN I",
                genre = "ROCK",
                baseFreq = 196.00,
                durationSec = 402, // 06:42
                sampleRate = 48000,
                bitrateKbps = 1411,
                isLossless = true
            ),
            PresetSpec(
                id = 9006L,
                fileName = "born_to_run.wav",
                artist = "BRUCE SPRINGSTEEN",
                title = "BORN TO RUN",
                album = "BORN TO RUN",
                genre = "ROCK",
                baseFreq = 164.81,
                durationSec = 270, // 04:30
                sampleRate = 44100,
                bitrateKbps = 320,
                isLossless = false
            ),
            PresetSpec(
                id = 9007L,
                fileName = "bad_mj.wav",
                artist = "MICHAEL JACKSON",
                title = "BAD",
                album = "BAD (MASTER EDITION)",
                genre = "POP",
                baseFreq = 130.81,
                durationSec = 247, // 04:07
                sampleRate = 44100,
                bitrateKbps = 320,
                isLossless = false
            ),
            PresetSpec(
                id = 9008L,
                fileName = "blue_in_green.wav",
                artist = "MILES DAVIS",
                title = "BLUE IN GREEN",
                album = "KIND OF BLUE",
                genre = "JAZZ",
                baseFreq = 174.61,
                durationSec = 337, // 05:37
                sampleRate = 48000,
                bitrateKbps = 1411,
                isLossless = true
            ),
            PresetSpec(
                id = 9009L,
                fileName = "heroes_bowie.wav",
                artist = "DAVID BOWIE",
                title = "HEROES",
                album = "HEROES",
                genre = "POP",
                baseFreq = 196.00,
                durationSec = 367, // 06:07
                sampleRate = 44100,
                bitrateKbps = 320,
                isLossless = false
            ),
            PresetSpec(
                id = 9010L,
                fileName = "should_i_stay.wav",
                artist = "THE CLASH",
                title = "SHOULD I STAY OR SHOULD I GO",
                album = "COMBAT ROCK",
                genre = "ROCK",
                baseFreq = 146.83,
                durationSec = 189, // 03:09
                sampleRate = 48000,
                bitrateKbps = 1411,
                isLossless = true
            ),
            PresetSpec(
                id = 9011L,
                fileName = "trans_europe_express.wav",
                artist = "KRAFTWERK",
                title = "TRANS-EUROPE EXPRESS",
                album = "TEE STUDIO MASTER",
                genre = "ELECTRONIC",
                baseFreq = 130.81,
                durationSec = 195, // 03:15
                sampleRate = 44100,
                bitrateKbps = 320,
                isLossless = false
            ),
            PresetSpec(
                id = 9012L,
                fileName = "the_thrill_is_gone.wav",
                artist = "B.B. KING",
                title = "THE THRILL IS GONE",
                album = "COMPLETELY WELL",
                genre = "BLUES",
                baseFreq = 123.47,
                durationSec = 324, // 05:24
                sampleRate = 44100,
                bitrateKbps = 320,
                isLossless = false
            ),
            PresetSpec(
                id = 9013L,
                fileName = "white_riot.wav",
                artist = "THE CLASH",
                title = "WHITE RIOT",
                album = "THE CLASH",
                genre = "ROCK",
                baseFreq = 164.81,
                durationSec = 118, // 01:58
                sampleRate = 44100,
                bitrateKbps = 320,
                isLossless = false
            )
        )

        // Generate 4 base waveform files and reuse them across presets to keep startup fast
        val baseWaves = mapOf(
            164.81 to File(dir, "wave_e3.wav"),
            146.83 to File(dir, "wave_d3.wav"),
            196.00 to File(dir, "wave_g3.wav"),
            130.81 to File(dir, "wave_c3.wav")
        )
        for ((freq, waveFile) in baseWaves) {
            if (!waveFile.exists() || waveFile.length() < 1024L) {
                writeWarmAnalogWavFile(
                    file = waveFile,
                    sampleRate = 22050,
                    durationSeconds = 12,
                    baseFreqHz = freq
                )
            }
        }

        presets.map { spec ->
            val nearestWave = baseWaves[spec.baseFreq] ?: baseWaves.values.first()
            AudioTrack(
                id = spec.id,
                uri = Uri.fromFile(nearestWave),
                albumId = spec.id,
                title = spec.title,
                artist = spec.artist,
                album = spec.album,
                genre = spec.genre,
                durationMs = spec.durationSec * 1000L,
                sampleRateHz = spec.sampleRate,
                bitrateKbps = spec.bitrateKbps,
                isLossless = spec.isLossless,
                isReferenceSynth = true
            )
        }
    }

    private fun writeWarmAnalogWavFile(
        file: File,
        sampleRate: Int,
        durationSeconds: Int,
        baseFreqHz: Double
    ) {
        val numSamples = sampleRate * durationSeconds
        val dataSize = numSamples * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)

        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1)
        header.putShort(1)
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)

        val chordNotes = doubleArrayOf(
            baseFreqHz,
            baseFreqHz * 1.25,
            baseFreqHz * 1.5,
            baseFreqHz * 1.333
        )

        FileOutputStream(file).use { out ->
            out.write(header.array())
            val buffer = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until numSamples) {
                val t = i.toDouble() / sampleRate
                val beatIndex = ((t * 2.0).toInt()) % chordNotes.size
                val noteFreq = chordNotes[beatIndex]
                val beatPhase = (t * 2.0) % 1.0
                val envelope = (1.0 - beatPhase * 0.65).coerceIn(0.15, 1.0)

                val fundamental = sin(2.0 * PI * noteFreq * t)
                val fifth = 0.35 * sin(2.0 * PI * (noteFreq * 1.5) * t)
                val octave = 0.2 * sin(2.0 * PI * (noteFreq * 2.0) * t)
                val sampleVal = ((fundamental + fifth + octave) * 0.35 * envelope * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()

                if (buffer.remaining() < 2) {
                    out.write(buffer.array(), 0, buffer.position())
                    buffer.clear()
                }
                buffer.putShort(sampleVal)
            }
            if (buffer.position() > 0) {
                out.write(buffer.array(), 0, buffer.position())
            }
        }
    }
}
