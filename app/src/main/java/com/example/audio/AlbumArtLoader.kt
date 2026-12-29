package com.example.audio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.Collections

/**
 * Application-wide byte-bounded `LruCache<String, Bitmap>` (~12% of `Runtime.getRuntime().maxMemory()`)
 * for per-track embedded artwork loading.
 *
 * Keyed strictly by `song.id` and `song.uri` (never `albumId`) so tracks within the same album
 * display their own unique embedded covers extracted directly via `MediaMetadataRetriever.getEmbeddedPicture()`.
 * Downsamples bitmaps on `Dispatchers.IO` using `inSampleSize` to `128x128px` (`RGB_565`) for list items
 * and `400x400px` for the main Now Playing hero cover.
 */
object AlbumArtCacheManager {

    private data class CachedArt(
        val bitmap: Bitmap,
        val imageBitmap: ImageBitmap
    )

    private val maxCacheBytes: Int = (
        (Runtime.getRuntime().maxMemory() * 12L) / 100L
        ).coerceIn(4L * 1024L * 1024L, 64L * 1024L * 1024L).toInt()

    const val LIST_THUMBNAIL_MAX_PX = 128
    const val MAIN_PLAYER_MAX_PX = 400

    private val cache = object : LruCache<String, CachedArt>(maxCacheBytes) {
        override fun sizeOf(key: String, value: CachedArt): Int {
            return value.bitmap.allocationByteCount.coerceAtLeast(1)
        }
    }

    // Tracks confirmed to have no embedded picture so scrolling doesn't re-open MediaMetadataRetriever
    private val noArtTrackKeys: MutableSet<String> =
        Collections.synchronizedSet(LinkedHashSet<String>())

    private fun trackIdentityKey(songId: Long, songUri: Uri): String {
        return "${songId}_${songUri}"
    }

    fun cacheKey(songId: Long, songUri: Uri, maxDimensionPx: Int): String {
        val tier = if (maxDimensionPx > LIST_THUMBNAIL_MAX_PX) "main" else "thumb"
        return "${songId}_${songUri}_$tier"
    }

    fun getCached(song: AudioTrack?, maxDimensionPx: Int): ImageBitmap? {
        if (song == null || song.isReferenceSynth || song.uri == Uri.EMPTY) return null
        val entry = cache.get(cacheKey(song.id, song.uri, maxDimensionPx)) ?: return null
        return if (!entry.bitmap.isRecycled) entry.imageBitmap else null
    }

    fun putCached(song: AudioTrack, maxDimensionPx: Int, bitmap: ImageBitmap) {
        if (song.isReferenceSynth || song.uri == Uri.EMPTY) return
        val fallbackConfig = if (maxDimensionPx <= LIST_THUMBNAIL_MAX_PX) {
            Bitmap.Config.RGB_565
        } else {
            Bitmap.Config.ARGB_8888
        }
        val synthetic = Bitmap.createBitmap(
            bitmap.width.coerceAtLeast(1),
            bitmap.height.coerceAtLeast(1),
            fallbackConfig
        )
        cache.put(cacheKey(song.id, song.uri, maxDimensionPx), CachedArt(synthetic, bitmap))
    }

    private fun putCachedBitmap(song: AudioTrack, maxDimensionPx: Int, bitmap: Bitmap): ImageBitmap {
        val imageBitmap = bitmap.asImageBitmap()
        if (!song.isReferenceSynth && song.uri != Uri.EMPTY) {
            cache.put(cacheKey(song.id, song.uri, maxDimensionPx), CachedArt(bitmap, imageBitmap))
        }
        return imageBitmap
    }

    /**
     * Evicts all cached thumbnail and Now Playing bitmaps associated with [song] (by `song.id` and `song.uri`).
     */
    fun evictTrack(song: AudioTrack) {
        cache.remove(cacheKey(song.id, song.uri, LIST_THUMBNAIL_MAX_PX))
        cache.remove(cacheKey(song.id, song.uri, MAIN_PLAYER_MAX_PX))
        noArtTrackKeys.remove(trackIdentityKey(song.id, song.uri))
        val idPrefix = "${song.id}_"
        val matchingKeys = cache.snapshot().keys.filter { it == song.id.toString() || it.startsWith(idPrefix) }
        matchingKeys.forEach { key -> cache.remove(key) }
    }

    fun clearCache() {
        cache.evictAll()
        noArtTrackKeys.clear()
    }

    suspend fun loadAlbumArt(
        context: Context,
        song: AudioTrack,
        maxDimensionPx: Int
    ): ImageBitmap? {
        if (song.isReferenceSynth || song.uri == Uri.EMPTY) return null

        getCached(song, maxDimensionPx)?.let { return it }

        val identityKey = trackIdentityKey(song.id, song.uri)
        if (noArtTrackKeys.contains(identityKey)) return null

        return withContext(Dispatchers.IO) {
            coroutineContext.ensureActive()
            getCached(song, maxDimensionPx)?.let { return@withContext it }
            if (noArtTrackKeys.contains(identityKey)) return@withContext null

            val appContext = context.applicationContext
            // 1. Extract unique embedded artwork directly from song.uri via MediaMetadataRetriever.getEmbeddedPicture()
            //    and ALWAYS release MediaMetadataRetriever inside try/finally immediately after extraction.
            val embeddedBytes: ByteArray? = run {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(appContext, song.uri)
                    retriever.embeddedPicture
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                } finally {
                    try {
                        retriever.release()
                    } catch (_: Exception) {
                    }
                }
            }

            coroutineContext.ensureActive()

            if (embeddedBytes == null || embeddedBytes.isEmpty()) {
                if (noArtTrackKeys.size > 4000) {
                    noArtTrackKeys.clear()
                }
                noArtTrackKeys.add(identityKey)
                return@withContext null
            }

            // 2. Decode and downsample using inSampleSize (128x128 RGB_565 for list items, 400x400 for Now Playing)
            val isCompactThumb = maxDimensionPx <= LIST_THUMBNAIL_MAX_PX
            val decodedBitmap = decodeSampledBitmap(
                bytes = embeddedBytes,
                maxDimensionPx = maxDimensionPx,
                preferRgb565 = isCompactThumb
            )
            coroutineContext.ensureActive()

            val finalBitmap = decodedBitmap?.let { bmp ->
                val scaled = downscaleIfNeeded(bmp, maxDimensionPx, preferRgb565 = isCompactThumb)
                putCachedBitmap(song, maxDimensionPx, scaled)
            }

            if (finalBitmap == null) {
                noArtTrackKeys.add(identityKey)
            }
            finalBitmap
        }
    }

    private fun decodeSampledBitmap(
        bytes: ByteArray,
        maxDimensionPx: Int,
        preferRgb565: Boolean
    ): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var inSampleSize = 1
            while ((srcW / (inSampleSize * 2)) >= maxDimensionPx &&
                (srcH / (inSampleSize * 2)) >= maxDimensionPx
            ) {
                inSampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize.coerceAtLeast(1)
                inPreferredConfig = if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
            if (preferRgb565 && decoded.config != Bitmap.Config.RGB_565) {
                val rgb565 = decoded.copy(Bitmap.Config.RGB_565, false)
                if (rgb565 != null) {
                    decoded.recycle()
                    rgb565
                } else {
                    decoded
                }
            } else {
                decoded
            }
        } catch (_: OutOfMemoryError) {
            clearCache()
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun downscaleIfNeeded(
        bitmap: Bitmap,
        maxDimensionPx: Int,
        preferRgb565: Boolean
    ): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDimensionPx && h <= maxDimensionPx) return bitmap
        val scale = maxDimensionPx.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * scale).toInt().coerceAtLeast(1)
        val targetH = (h * scale).toInt().coerceAtLeast(1)
        return try {
            val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
            if (scaled !== bitmap) {
                bitmap.recycle()
            }
            if (preferRgb565 && scaled.config != Bitmap.Config.RGB_565) {
                val rgb565 = scaled.copy(Bitmap.Config.RGB_565, false)
                if (rgb565 != null) {
                    scaled.recycle()
                    rgb565
                } else {
                    scaled
                }
            } else {
                scaled
            }
        } catch (_: Exception) {
            bitmap
        }
    }
}

/**
 * Loads per-track embedded artwork lazily on-demand inside visible UI items keyed by
 * `song.id` and `song.uri` (never `albumId`). Automatically cancels pending loads on
 * `Dispatchers.IO` when list items scroll off-screen.
 */
@Composable
fun rememberLazyAlbumArt(
    song: AudioTrack?,
    maxDimensionPx: Int = AlbumArtCacheManager.LIST_THUMBNAIL_MAX_PX,
    enabled: Boolean = true
): State<ImageBitmap?> {
    val context = LocalContext.current.applicationContext
    val songId = song?.id ?: 0L
    val songUri = song?.uri ?: Uri.EMPTY

    val state = remember(songId, songUri, maxDimensionPx, enabled) {
        mutableStateOf(
            if (enabled && song != null && !song.isReferenceSynth) {
                AlbumArtCacheManager.getCached(song, maxDimensionPx)
            } else {
                null
            }
        )
    }

    LaunchedEffect(songId, songUri, maxDimensionPx, enabled) {
        if (!enabled || song == null || song.isReferenceSynth || song.uri == Uri.EMPTY) {
            state.value = null
            return@LaunchedEffect
        }
        val cached = AlbumArtCacheManager.getCached(song, maxDimensionPx)
        if (cached != null) {
            state.value = cached
            return@LaunchedEffect
        }
        state.value = AlbumArtCacheManager.loadAlbumArt(
            context = context,
            song = song,
            maxDimensionPx = maxDimensionPx
        )
    }

    return state
}
