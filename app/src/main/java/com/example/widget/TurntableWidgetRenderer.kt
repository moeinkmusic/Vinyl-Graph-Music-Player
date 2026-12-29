package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import android.util.LruCache
import com.example.audio.RepeatOption
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class WidgetPlaybackSnapshot(
    val trackId: Long = 9001L,
    val trackUriString: String = "",
    val artist: String = "THE CLASH",
    val title: String = "LONDON CALLING",
    val album: String = "LONDON CALLING (REMASTERED)",
    val sampleRateText: String = "44100Hz",
    val bitrateText: String = "320kbps",
    val isPlaying: Boolean = false,
    val repeatOption: RepeatOption = RepeatOption.DONT_REPEAT,
    val progressFraction: Float = 0.52f
)

object TurntableWidgetRenderer {

    private const val PREFS_NAME = "turntable_hardware_prefs"
    const val KEY_WIDGET_OPACITY_PERCENT = "widget_opacity_percent"
    const val KEY_LIGHT_THEME = "is_light_theme"
    private const val KEY_WIDGET_OPACITY_INSTANCE_PREFIX = "widget_opacity_instance_"

    private const val KEY_WIDGET_ARTIST = "widget_snapshot_artist"
    private const val KEY_WIDGET_TITLE = "widget_snapshot_title"
    private const val KEY_WIDGET_ALBUM = "widget_snapshot_album"
    private const val KEY_WIDGET_SAMPLE_RATE = "widget_snapshot_sample_rate"
    private const val KEY_WIDGET_BITRATE = "widget_snapshot_bitrate"
    private const val KEY_WIDGET_IS_PLAYING = "widget_snapshot_is_playing"
    private const val KEY_WIDGET_PROGRESS = "widget_snapshot_progress_fraction"
    private const val KEY_LAST_TRACK_ID = "last_played_track_id"
    private const val KEY_LAST_TRACK_URI = "last_played_track_uri"
    private const val KEY_LAST_POSITION_MS = "last_played_position_ms"
    private const val KEY_REPEAT_OPTION = "repeat_option_name"

    const val WIDGET_ART_SIZE_PX = 144

    // Byte-bounded LruCache of 144x144 RGB_565 album thumbnails (~41 KB each)
    private val widgetArtCacheMaxBytes: Int = (
        Runtime.getRuntime().maxMemory() / 100L
        ).coerceIn(512L * 1024L, 2L * 1024L * 1024L).toInt()

    private val widgetArtCache = object : LruCache<String, Bitmap>(widgetArtCacheMaxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return value.allocationByteCount.coerceAtLeast(1)
        }
    }

    fun isLightThemeEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_LIGHT_THEME, false)
    }

    fun getGlobalWidgetOpacityPercent(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_WIDGET_OPACITY_PERCENT, 100).coerceIn(0, 100)
    }

    fun getWidgetOpacityPercent(context: Context, appWidgetId: Int): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
            prefs.contains("$KEY_WIDGET_OPACITY_INSTANCE_PREFIX$appWidgetId")
        ) {
            return prefs.getInt("$KEY_WIDGET_OPACITY_INSTANCE_PREFIX$appWidgetId", 100).coerceIn(0, 100)
        }
        return prefs.getInt(KEY_WIDGET_OPACITY_PERCENT, 100).coerceIn(0, 100)
    }

    fun setGlobalWidgetOpacityPercent(context: Context, opacityPercent: Int) {
        val clamped = opacityPercent.coerceIn(0, 100)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit().putInt(KEY_WIDGET_OPACITY_PERCENT, clamped)
        // Sync all per-instance overrides to the updated setting from Settings screen
        prefs.all.keys
            .filter { it.startsWith(KEY_WIDGET_OPACITY_INSTANCE_PREFIX) }
            .forEach { key -> editor.putInt(key, clamped) }
        editor.apply()
    }

    fun setWidgetInstanceOpacityPercent(context: Context, appWidgetId: Int, opacityPercent: Int) {
        val clamped = opacityPercent.coerceIn(0, 100)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit().putInt(KEY_WIDGET_OPACITY_PERCENT, clamped)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            editor.putInt("$KEY_WIDGET_OPACITY_INSTANCE_PREFIX$appWidgetId", clamped)
        }
        editor.apply()
    }

    fun saveWidgetPlaybackSnapshot(context: Context, snapshot: WidgetPlaybackSnapshot) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_LAST_TRACK_ID, snapshot.trackId)
            .putString(KEY_LAST_TRACK_URI, snapshot.trackUriString)
            .putString(KEY_WIDGET_ARTIST, snapshot.artist)
            .putString(KEY_WIDGET_TITLE, snapshot.title)
            .putString(KEY_WIDGET_ALBUM, snapshot.album)
            .putString(KEY_WIDGET_SAMPLE_RATE, snapshot.sampleRateText)
            .putString(KEY_WIDGET_BITRATE, snapshot.bitrateText)
            .putBoolean(KEY_WIDGET_IS_PLAYING, snapshot.isPlaying)
            .putString(KEY_REPEAT_OPTION, snapshot.repeatOption.name)
            .putFloat(KEY_WIDGET_PROGRESS, snapshot.progressFraction.coerceIn(0f, 1f))
            .apply()
    }

    fun loadWidgetPlaybackSnapshot(context: Context): WidgetPlaybackSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val repeatName = prefs.getString(KEY_REPEAT_OPTION, RepeatOption.DONT_REPEAT.name)
        val repeatOpt = RepeatOption.entries.find { it.name == repeatName } ?: RepeatOption.DONT_REPEAT
        val savedPos = prefs.getLong(KEY_LAST_POSITION_MS, 105_000L)
        val defaultFrac = (savedPos.toFloat() / 200_000f).coerceIn(0.12f, 0.92f)
        return WidgetPlaybackSnapshot(
            trackId = prefs.getLong(KEY_LAST_TRACK_ID, 9001L),
            trackUriString = prefs.getString(KEY_LAST_TRACK_URI, "") ?: "",
            artist = (prefs.getString(KEY_WIDGET_ARTIST, "THE CLASH") ?: "THE CLASH").ifBlank { "THE CLASH" },
            title = (prefs.getString(KEY_WIDGET_TITLE, "LONDON CALLING") ?: "LONDON CALLING").ifBlank { "LONDON CALLING" },
            album = (prefs.getString(KEY_WIDGET_ALBUM, "LONDON CALLING (REMASTERED)") ?: "LONDON CALLING (REMASTERED)"),
            sampleRateText = prefs.getString(KEY_WIDGET_SAMPLE_RATE, "44100Hz") ?: "44100Hz",
            bitrateText = prefs.getString(KEY_WIDGET_BITRATE, "320kbps") ?: "320kbps",
            isPlaying = prefs.getBoolean(KEY_WIDGET_IS_PLAYING, false),
            repeatOption = repeatOpt,
            progressFraction = prefs.getFloat(KEY_WIDGET_PROGRESS, defaultFrac).coerceIn(0.05f, 1f)
        )
    }

    /**
     * Loads and downsamples the track's embedded picture strictly to 144x144px (`RGB_565`) so
     * `TransactionTooLargeException` or RAM spikes can never occur. Always releases
     * `MediaMetadataRetriever` inside `try/finally`. Falls back to a procedural 144x144
     * `RGB_565` vinyl cover when no embedded artwork exists.
     */
    fun loadWidgetAlbumArt144(context: Context, snapshot: WidgetPlaybackSnapshot): Bitmap {
        val cacheKey = "${snapshot.trackId}_${snapshot.trackUriString}_${snapshot.title}"
        widgetArtCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }

        var decoded144: Bitmap? = null
        if (snapshot.trackUriString.isNotBlank() && !snapshot.trackUriString.startsWith("file:")) {
            val retriever = MediaMetadataRetriever()
            val rawBytes: ByteArray? = try {
                retriever.setDataSource(context, Uri.parse(snapshot.trackUriString))
                retriever.embeddedPicture
            } catch (_: Throwable) {
                null
            } finally {
                try {
                    retriever.release()
                } catch (_: Throwable) {
                }
            }

            if (rawBytes != null && rawBytes.isNotEmpty()) {
                decoded144 = decodeDownsampled144Rgb565(rawBytes)
            }
        }

        val finalArt = decoded144 ?: createProceduralCover144Rgb565(
            artist = snapshot.artist,
            title = snapshot.title
        )
        widgetArtCache.put(cacheKey, finalArt)
        return finalArt
    }

    private fun decodeDownsampled144Rgb565(bytes: ByteArray): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while ((bounds.outWidth / (sampleSize * 2)) >= WIDGET_ART_SIZE_PX &&
                (bounds.outHeight / (sampleSize * 2)) >= WIDGET_ART_SIZE_PX
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize.coerceAtLeast(1)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
            val scaled = Bitmap.createScaledBitmap(decoded, WIDGET_ART_SIZE_PX, WIDGET_ART_SIZE_PX, true)
            if (scaled !== decoded) {
                decoded.recycle()
            }
            if (scaled.config != Bitmap.Config.RGB_565) {
                val rgb565 = scaled.copy(Bitmap.Config.RGB_565, false)
                scaled.recycle()
                rgb565
            } else {
                scaled
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun createProceduralCover144Rgb565(artist: String, title: String): Bitmap {
        val size = WIDGET_ART_SIZE_PX
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // High-contrast monochrome/vintage vinyl sleeve background
        paint.shader = LinearGradient(
            0f, 0f, size.toFloat(), size.toFloat(),
            intArrayOf(
                Color.rgb(38, 42, 44),
                Color.rgb(18, 20, 22),
                Color.rgb(10, 12, 14)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null

        // Stage spotlight diagonal beam
        val beamPath = Path().apply {
            moveTo(size * 0.18f, 0f)
            lineTo(size * 0.68f, 0f)
            lineTo(size.toFloat(), size.toFloat())
            lineTo(size * 0.12f, size.toFloat())
            close()
        }
        paint.color = Color.argb(45, 240, 245, 250)
        canvas.drawPath(beamPath, paint)

        // Vintage vinyl record silhouette inside cover
        val cx = size * 0.56f
        val cy = size * 0.48f
        paint.color = Color.rgb(14, 14, 15)
        canvas.drawCircle(cx, cy, size * 0.30f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        paint.color = Color.rgb(65, 65, 68)
        canvas.drawCircle(cx, cy, size * 0.24f, paint)
        canvas.drawCircle(cx, cy, size * 0.18f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(228, 114, 52)
        canvas.drawCircle(cx, cy, size * 0.09f, paint)
        paint.color = Color.rgb(18, 18, 18)
        canvas.drawCircle(cx, cy, size * 0.025f, paint)

        // Left pink vertical typography & bottom green typography inspired by classic LP art
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val firstWord = title.split(" ").firstOrNull()?.take(7)?.uppercase(Locale.US) ?: "VINYL"
        val secondWord = title.split(" ").drop(1).firstOrNull()?.take(8)?.uppercase(Locale.US) ?: "HI-FI"

        textPaint.color = Color.rgb(226, 108, 132)
        textPaint.textSize = 18f
        val stepY = 18f
        firstWord.take(6).forEachIndexed { idx, ch ->
            canvas.drawText(ch.toString(), 10f, 26f + idx * stepY, textPaint)
        }

        textPaint.color = Color.rgb(28, 168, 108)
        textPaint.textSize = 20f
        canvas.drawText(secondWord, 10f, size - 12f, textPaint)

        textPaint.color = Color.rgb(242, 240, 234)
        textPaint.textSize = 11f
        canvas.drawText(artist.take(14), 32f, 20f, textPaint)

        return bmp
    }

    /**
     * Renders the 1:1 Compact Square Hardware Widget (`420x420` px) matching the left side of the UI mockup:
     * - Riveted dark metallic-matte hardware frame with configurable background opacity (`0%`..`100%`).
     * - Glowing orange status LED at top-left (lit when `isPlaying`).
     * - Square album cover thumbnail (`144x144px` `RGB_565`) on the left, paired with Artist Name
     *   (bold off-white) and Track Title (muted gray) on the right.
     * - Bottom row of 3 tactile mechanical icon buttons (`PREV`, combined `PLAY/PAUSE`, `NEXT`) with
     *   crisp vector icons (no text labels on the buttons) and glowing orange LED dots above them.
     */
    fun renderSquareWidgetBitmap(
        context: Context,
        snapshot: WidgetPlaybackSnapshot,
        opacityPercent: Int,
        includeMetadataText: Boolean = true,
        isLightTheme: Boolean = false
    ): Bitmap {
        val w = 420
        val h = 420
        val outBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)

        val alphaFrac = (opacityPercent.coerceIn(0, 100) / 100f)
        drawHardwareOuterFrame(
            canvas = canvas,
            width = w.toFloat(),
            height = h.toFloat(),
            cornerRadius = 38f,
            alphaFraction = alphaFrac,
            isLightTheme = isLightTheme
        )

        // Top-left glowing orange status LED (lit when playing)
        drawStatusLed(
            canvas = canvas,
            cx = 64f,
            cy = 54f,
            radius = 9f,
            isActive = snapshot.isPlaying,
            isLightTheme = isLightTheme
        )

        // Left Square Album Cover Thumbnail (144x144 RGB_565 inside metallic bezel)
        val artBmp = loadWidgetAlbumArt144(context, snapshot)
        val artRect = RectF(38f, 84f, 210f, 256f)
        drawAlbumCoverWithMetallicBezel(canvas, artBmp, artRect, isLightTheme = isLightTheme)

        // Right side: Artist Name and Track Title
        // Omitted when rendered for Home Screen RemoteViews so native marquee TextViews handle text
        if (includeMetadataText) {
            val textLeft = 226f
            val textMaxWidth = (w - textLeft - 26f).coerceAtLeast(80f)

            val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                color = if (isLightTheme) Color.rgb(30, 29, 27) else Color.rgb(244, 234, 214)
                textSize = 27f
                letterSpacing = 0.04f
                setShadowLayer(
                    if (isLightTheme) 2f else 4f,
                    0f,
                    if (isLightTheme) 1f else 2f,
                    if (isLightTheme) Color.argb(102, 255, 255, 255) else Color.argb(180, 0, 0, 0)
                )
            }
            val ellipsizedArtist = TextUtils.ellipsize(
                snapshot.artist.uppercase(Locale.US),
                artistPaint,
                textMaxWidth,
                TextUtils.TruncateAt.END
            ).toString()
            canvas.drawText(ellipsizedArtist, textLeft, 152f, artistPaint)

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                color = if (isLightTheme) Color.rgb(92, 88, 82) else Color.rgb(160, 164, 168)
                textSize = 23f
                letterSpacing = 0.03f
                setShadowLayer(
                    if (isLightTheme) 2f else 4f,
                    0f,
                    if (isLightTheme) 1f else 2f,
                    if (isLightTheme) Color.argb(102, 255, 255, 255) else Color.argb(180, 0, 0, 0)
                )
            }
            drawTwoLineMonospaceText(
                canvas = canvas,
                text = snapshot.title.uppercase(Locale.US),
                x = textLeft,
                firstLineY = 188f,
                lineHeight = 28f,
                maxWidth = textMaxWidth,
                paint = titlePaint
            )
        }

        // Bottom row of 3 tactile mechanical icon buttons (PREV, combined PLAY/PAUSE, NEXT)
        // with crisp vector icons (no text labels on the buttons) and glowing orange LED dots above them
        val btnTop = 298f
        val btnBottom = 368f
        val ledY = 279f

        val prevRect = RectF(38f, btnTop, 126f, btnBottom)
        val playPauseRect = RectF(140f, btnTop, 280f, btnBottom)
        val nextRect = RectF(294f, btnTop, 382f, btnBottom)

        // Glowing orange LED dots above each of the 3 mechanical transport buttons
        drawStatusLed(canvas, prevRect.centerX(), ledY, 4.5f, isActive = true, isLightTheme = isLightTheme)
        drawStatusLed(canvas, playPauseRect.centerX(), ledY, 4.5f, isActive = snapshot.isPlaying, isLightTheme = isLightTheme)
        drawStatusLed(canvas, nextRect.centerX(), ledY, 4.5f, isActive = true, isLightTheme = isLightTheme)

        drawMechanicalButtonCap(canvas, prevRect, cornerRadius = 16f, isHighlighted = false, isLightTheme = isLightTheme)
        drawPrevVectorIcon(canvas, prevRect, isLightTheme = isLightTheme)

        drawMechanicalButtonCap(canvas, playPauseRect, cornerRadius = 16f, isHighlighted = snapshot.isPlaying, isLightTheme = isLightTheme)
        drawCombinedPlayPauseVectorIcon(canvas, playPauseRect, isPlaying = snapshot.isPlaying, isLightTheme = isLightTheme)

        drawMechanicalButtonCap(canvas, nextRect, cornerRadius = 16f, isHighlighted = false, isLightTheme = isLightTheme)
        drawNextVectorIcon(canvas, nextRect, isLightTheme = isLightTheme)

        return outBmp
    }

    /**
     * Renders the 2:1 Wide Hardware Widget (`640x320` px) matching the right side of the UI mockup:
     * - Riveted dark metallic-matte hardware frame with configurable background opacity (`0%`..`100%`).
     * - Square album cover on the left (`144x144px` `RGB_565`) with a static vector vinyl disc peeking
     *   out from its right edge.
     * - Right upper section: Artist Name (bold off-white), Track Title (muted orange/gray), and a
     *   slim segmented LED progress bar.
     * - Bottom control row: 3 tactile mechanical icon buttons (`PREV`, combined `PLAY/PAUSE`, `NEXT`)
     *   with crisp vector icons only (no text labels inside buttons), followed on the right by the
     *   `REPEAT` mechanical slide toggle switch with orange LED, and bottom-right technical telemetry
     *   (`44100Hz | 320kbps`).
     */
    fun renderWideWidgetBitmap(
        context: Context,
        snapshot: WidgetPlaybackSnapshot,
        opacityPercent: Int,
        includeMetadataText: Boolean = true,
        includeSeekBar: Boolean = true,
        isLightTheme: Boolean = false
    ): Bitmap {
        val w = 640
        val h = 320
        val outBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)

        val alphaFrac = (opacityPercent.coerceIn(0, 100) / 100f)
        drawHardwareOuterFrame(
            canvas = canvas,
            width = w.toFloat(),
            height = h.toFloat(),
            cornerRadius = 32f,
            alphaFraction = alphaFrac,
            isLightTheme = isLightTheme
        )

        // Left section: Square Album Cover + Static Vector Vinyl Disc peeking out from its right edge
        val artRect = RectF(34f, 40f, 188f, 194f)
        val vinylCenterX = artRect.right - 22f
        val vinylCenterY = artRect.centerY()
        val vinylRadius = 68f
        drawPeekingVectorVinylDisc(
            canvas = canvas,
            cx = vinylCenterX,
            cy = vinylCenterY,
            radius = vinylRadius
        )

        val artBmp = loadWidgetAlbumArt144(context, snapshot)
        drawAlbumCoverWithMetallicBezel(canvas, artBmp, artRect, isLightTheme = isLightTheme)

        // Right upper section: Artist Name, Track Title, Segmented LED bar
        val rightColLeft = 252f
        val rightColMaxWidth = (w - rightColLeft - 32f).coerceAtLeast(120f)

        // Omitted when rendered for Home Screen RemoteViews so native marquee TextViews handle text
        if (includeMetadataText) {
            val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                color = if (isLightTheme) Color.rgb(30, 29, 27) else Color.rgb(245, 236, 218)
                textSize = 27f
                letterSpacing = 0.04f
                setShadowLayer(
                    if (isLightTheme) 2f else 4f,
                    0f,
                    if (isLightTheme) 1f else 2f,
                    if (isLightTheme) Color.argb(102, 255, 255, 255) else Color.argb(180, 0, 0, 0)
                )
            }
            val ellipsizedArtist = TextUtils.ellipsize(
                snapshot.artist.uppercase(Locale.US),
                artistPaint,
                rightColMaxWidth,
                TextUtils.TruncateAt.END
            ).toString()
            canvas.drawText(ellipsizedArtist, rightColLeft, 76f, artistPaint)

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                color = if (isLightTheme) Color.rgb(217, 85, 10) else Color.rgb(230, 134, 62)
                textSize = 21.5f
                letterSpacing = 0.03f
                setShadowLayer(
                    if (isLightTheme) 2f else 4f,
                    0f,
                    if (isLightTheme) 1f else 2f,
                    if (isLightTheme) Color.argb(102, 255, 255, 255) else Color.argb(180, 0, 0, 0)
                )
            }
            val displayTitle = if (snapshot.album.contains("REMASTERED", ignoreCase = true) &&
                !snapshot.title.contains("REMASTERED", ignoreCase = true)
            ) {
                "${snapshot.title.uppercase(Locale.US)}\n(REMASTERED)"
            } else {
                snapshot.title.uppercase(Locale.US)
            }
            drawTwoLineMonospaceText(
                canvas = canvas,
                text = displayTitle,
                x = rightColLeft,
                firstLineY = 107f,
                lineHeight = 25f,
                maxWidth = rightColMaxWidth,
                paint = titlePaint
            )
        }

        // Slim segmented LED progress bar (omitted for RemoteViews where widget_seek_bar_surface updates live)
        if (includeSeekBar) {
            val progressRect = RectF(rightColLeft, 154f, w - 34f, 174f)
            drawSegmentedLedProgressBar(
                canvas = canvas,
                rect = progressRect,
                progressFraction = snapshot.progressFraction,
                isLightTheme = isLightTheme
            )
        }

        // Bottom control row: 3 tactile mechanical icon buttons (PREV, single combined PLAY/PAUSE, NEXT)
        // followed on the right by REPEAT mechanical slide toggle switch with orange LED
        val btnTop = 216f
        val btnBottom = 266f

        val prevRect = RectF(34f, btnTop, 134f, btnBottom)
        val playPauseRect = RectF(150f, btnTop, 376f, btnBottom)
        val nextRect = RectF(392f, btnTop, 492f, btnBottom)

        drawMechanicalButtonCap(canvas, prevRect, cornerRadius = 13f, isHighlighted = false, isLightTheme = isLightTheme)
        drawPrevVectorIcon(canvas, prevRect, isLightTheme = isLightTheme)

        drawMechanicalButtonCap(canvas, playPauseRect, cornerRadius = 13f, isHighlighted = snapshot.isPlaying, isLightTheme = isLightTheme)
        drawCombinedPlayPauseVectorIcon(canvas, playPauseRect, isPlaying = snapshot.isPlaying, isLightTheme = isLightTheme)

        drawMechanicalButtonCap(canvas, nextRect, cornerRadius = 13f, isHighlighted = false, isLightTheme = isLightTheme)
        drawNextVectorIcon(canvas, nextRect, isLightTheme = isLightTheme)

        // Right-side REPEAT label + mechanical slide toggle switch with orange LED
        val repeatActive = snapshot.repeatOption != RepeatOption.DONT_REPEAT
        val repeatLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            color = if (isLightTheme) Color.rgb(217, 85, 10) else Color.rgb(228, 136, 68)
            textSize = 18.5f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.05f
            setShadowLayer(
                if (isLightTheme) 1.5f else 3f,
                0f,
                if (isLightTheme) 1f else 1.5f,
                if (isLightTheme) Color.argb(102, 255, 255, 255) else Color.argb(180, 0, 0, 0)
            )
        }
        val repeatSwitchRect = RectF(518f, 224f, 594f, 260f)
        canvas.drawText("REPEAT", repeatSwitchRect.centerX(), 208f, repeatLabelPaint)
        drawRepeatSlideToggleSwitch(
            canvas = canvas,
            rect = repeatSwitchRect,
            isRepeatActive = repeatActive,
            isLightTheme = isLightTheme
        )

        // Tiny bottom-right technical telemetry: "44100Hz | 320kbps"
        val telemetryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            color = if (isLightTheme) Color.rgb(217, 85, 10) else Color.rgb(218, 134, 72)
            textSize = 14.5f
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.03f
            setShadowLayer(
                if (isLightTheme) 1.5f else 3f,
                0f,
                if (isLightTheme) 1f else 1.5f,
                if (isLightTheme) Color.argb(102, 255, 255, 255) else Color.argb(190, 0, 0, 0)
            )
        }
        val telemetryText = "${snapshot.sampleRateText} | ${snapshot.bitrateText}"
        canvas.drawText(telemetryText, w - 38f, h - 22f, telemetryPaint)

        return outBmp
    }

    /**
     * Renders ONLY the slim segmented LED progress bar (`354x20` ARGB_8888, ~28 KB) for the 2:1
     * Wide widget so `AppWidgetManager.partiallyUpdateAppWidget` can update live progress at 1 Hz
     * without redrawing the album art, hardware frame, or transport buttons.
     */
    fun renderWideSeekBarBitmap(
        progressFraction: Float,
        isLightTheme: Boolean = false
    ): Bitmap {
        val barW = 354
        val barH = 20
        val outBmp = Bitmap.createBitmap(barW, barH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)
        drawSegmentedLedProgressBar(
            canvas = canvas,
            rect = RectF(0f, 0f, barW.toFloat(), barH.toFloat()),
            progressFraction = progressFraction.coerceIn(0.02f, 1f),
            isLightTheme = isLightTheme
        )
        return outBmp
    }

    private fun drawHardwareOuterFrame(
        canvas: Canvas,
        width: Float,
        height: Float,
        cornerRadius: Float,
        alphaFraction: Float,
        isLightTheme: Boolean = false
    ) {
        if (alphaFraction <= 0.005f) {
            // 0% Opacity: 100% transparent background — floating controls, art, text & LEDs over wallpaper
            return
        }

        val alphaInt = (alphaFraction * 255f).roundToInt().coerceIn(0, 255)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val outerRect = RectF(4f, 4f, width - 4f, height - 4f)
        // Outer metallic casing fill
        paint.shader = LinearGradient(
            0f, 0f, 0f, height,
            if (isLightTheme) {
                intArrayOf(
                    Color.argb(alphaInt, 227, 224, 216),
                    Color.argb(alphaInt, 216, 212, 204),
                    Color.argb(alphaInt, 203, 198, 188)
                )
            } else {
                intArrayOf(
                    Color.argb(alphaInt, 62, 62, 64),
                    Color.argb(alphaInt, 34, 34, 36),
                    Color.argb(alphaInt, 20, 20, 22)
                )
            },
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(outerRect, cornerRadius, cornerRadius, paint)
        paint.shader = null

        // Outer specular rim stroke
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.5f
        paint.color = if (isLightTheme) {
            Color.argb((alphaInt * 0.90f).roundToInt(), 176, 170, 160)
        } else {
            Color.argb((alphaInt * 0.85f).roundToInt(), 110, 110, 114)
        }
        canvas.drawRoundRect(outerRect, cornerRadius, cornerRadius, paint)

        // Recessed channel groove
        val grooveInset = 11f
        val grooveRect = RectF(
            grooveInset,
            grooveInset,
            width - grooveInset,
            height - grooveInset
        )
        val innerCorner = (cornerRadius - 7f).coerceAtLeast(12f)

        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            0f, grooveRect.top, width, grooveRect.bottom,
            if (isLightTheme) {
                intArrayOf(
                    Color.argb(alphaInt, 226, 223, 216),
                    Color.argb(alphaInt, 216, 212, 204),
                    Color.argb(alphaInt, 200, 195, 185)
                )
            } else {
                intArrayOf(
                    Color.argb(alphaInt, 56, 56, 58),
                    Color.argb(alphaInt, 38, 38, 40),
                    Color.argb(alphaInt, 24, 24, 26)
                )
            },
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(grooveRect, innerCorner, innerCorner, paint)
        paint.shader = null

        // Subtle inner groove shadow + highlight border
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = if (isLightTheme) {
            Color.argb(alphaInt, 158, 153, 143)
        } else {
            Color.argb(alphaInt, 14, 14, 15)
        }
        canvas.drawRoundRect(grooveRect, innerCorner, innerCorner, paint)

        val innerHighlightRect = RectF(
            grooveRect.left + 2f,
            grooveRect.top + 2f,
            grooveRect.right - 2f,
            grooveRect.bottom - 2f
        )
        paint.strokeWidth = 1.2f
        paint.color = if (isLightTheme) {
            Color.argb((alphaInt * 0.85f).roundToInt(), 247, 245, 240)
        } else {
            Color.argb((alphaInt * 0.55f).roundToInt(), 96, 96, 100)
        }
        canvas.drawRoundRect(innerHighlightRect, innerCorner - 1.5f, innerCorner - 1.5f, paint)
        paint.style = Paint.Style.FILL

        // 4 Corner Metallic Rivets
        val rivetOffset = 25f
        drawCornerRivet(canvas, rivetOffset, rivetOffset, 5.5f, alphaInt, isLightTheme)
        drawCornerRivet(canvas, width - rivetOffset, rivetOffset, 5.5f, alphaInt, isLightTheme)
        drawCornerRivet(canvas, rivetOffset, height - rivetOffset, 5.5f, alphaInt, isLightTheme)
        drawCornerRivet(canvas, width - rivetOffset, height - rivetOffset, 5.5f, alphaInt, isLightTheme)
    }

    private fun drawCornerRivet(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        alphaInt: Int,
        isLightTheme: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = if (isLightTheme) {
            Color.argb(alphaInt, 143, 138, 128)
        } else {
            Color.argb(alphaInt, 16, 16, 18)
        }
        canvas.drawCircle(cx, cy, radius * 1.2f, paint)

        paint.shader = RadialGradient(
            cx - radius * 0.25f,
            cy - radius * 0.25f,
            radius,
            if (isLightTheme) {
                intArrayOf(
                    Color.argb(alphaInt, 223, 220, 213),
                    Color.argb(alphaInt, 143, 138, 128)
                )
            } else {
                intArrayOf(
                    Color.argb(alphaInt, 110, 110, 114),
                    Color.argb(alphaInt, 42, 42, 44)
                )
            },
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, radius * 0.9f, paint)
        paint.shader = null

        paint.color = if (isLightTheme) {
            Color.argb(alphaInt, 110, 106, 99)
        } else {
            Color.argb(alphaInt, 22, 22, 24)
        }
        paint.strokeWidth = 1.6f
        canvas.drawLine(
            cx - radius * 0.5f,
            cy - radius * 0.25f,
            cx + radius * 0.5f,
            cy + radius * 0.25f,
            paint
        )
    }

    private fun drawStatusLed(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        isActive: Boolean,
        isLightTheme: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (isActive) {
            paint.shader = RadialGradient(
                cx,
                cy,
                radius * 2.8f,
                intArrayOf(
                    Color.argb(210, 255, 132, 36),
                    Color.argb(85, 255, 110, 20),
                    Color.argb(0, 255, 110, 20)
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius * 2.8f, paint)
            paint.shader = null
        }

        // Recessed socket bezel
        paint.color = if (isLightTheme) Color.rgb(158, 153, 143) else Color.rgb(22, 22, 24)
        canvas.drawCircle(cx, cy, radius * 1.28f, paint)

        // Core LED lens
        paint.color = when {
            isActive -> Color.rgb(255, 136, 42)
            isLightTheme -> Color.rgb(186, 181, 172)
            else -> Color.rgb(54, 42, 34)
        }
        canvas.drawCircle(cx, cy, radius, paint)

        if (isActive) {
            paint.color = Color.rgb(255, 224, 178)
            canvas.drawCircle(cx - radius * 0.22f, cy - radius * 0.22f, radius * 0.38f, paint)
        }
    }

    private fun drawAlbumCoverWithMetallicBezel(
        canvas: Canvas,
        artBitmap: Bitmap,
        rect: RectF,
        isLightTheme: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val corner = 16f

        // Drop shadow behind sleeve frame
        val shadowRect = RectF(rect.left + 2f, rect.top + 4f, rect.right + 4f, rect.bottom + 6f)
        paint.color = if (isLightTheme) Color.argb(64, 0, 0, 0) else Color.argb(155, 0, 0, 0)
        canvas.drawRoundRect(shadowRect, corner, corner, paint)

        // Metallic outer bezel
        paint.shader = LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            if (isLightTheme) {
                intArrayOf(
                    Color.rgb(242, 240, 234),
                    Color.rgb(202, 197, 188),
                    Color.rgb(168, 162, 152)
                )
            } else {
                intArrayOf(
                    Color.rgb(92, 92, 96),
                    Color.rgb(42, 42, 45),
                    Color.rgb(24, 24, 26)
                )
            },
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, corner, corner, paint)
        paint.shader = null

        val inset = 5f
        val innerRect = RectF(
            rect.left + inset,
            rect.top + inset,
            rect.right - inset,
            rect.bottom - inset
        )

        val saveCount = canvas.save()
        val clipPath = Path().apply {
            addRoundRect(innerRect, corner - 3f, corner - 3f, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        val srcRect = Rect(0, 0, artBitmap.width, artBitmap.height)
        canvas.drawBitmap(artBitmap, srcRect, innerRect, Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.restoreToCount(saveCount)

        // Inner bevel border
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        paint.color = if (isLightTheme) Color.argb(175, 255, 255, 255) else Color.argb(110, 255, 255, 255)
        canvas.drawRoundRect(innerRect, corner - 3f, corner - 3f, paint)
    }

    private fun drawPeekingVectorVinylDisc(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Soft drop shadow under vinyl disc
        paint.color = Color.argb(170, 0, 0, 0)
        canvas.drawCircle(cx + 3f, cy + 4f, radius + 2f, paint)

        // Main dark vinyl body
        paint.shader = RadialGradient(
            cx,
            cy,
            radius,
            intArrayOf(
                Color.rgb(36, 36, 38),
                Color.rgb(16, 16, 18),
                Color.rgb(10, 10, 12),
                Color.rgb(28, 28, 30)
            ),
            floatArrayOf(0f, 0.35f, 0.85f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, radius, paint)
        paint.shader = null

        // Anisotropic diagonal vinyl highlight sheen
        val save = canvas.save()
        val discClip = Path().apply {
            addCircle(cx, cy, radius, Path.Direction.CW)
        }
        canvas.clipPath(discClip)
        val sheenPath = Path().apply {
            moveTo(cx, cy)
            lineTo(cx + radius * 1.15f, cy - radius * 0.65f)
            lineTo(cx + radius * 1.15f, cy - radius * 0.12f)
            close()
        }
        paint.color = Color.argb(58, 255, 255, 255)
        canvas.drawPath(sheenPath, paint)

        val lowerSheenPath = Path().apply {
            moveTo(cx, cy)
            lineTo(cx + radius * 1.15f, cy + radius * 0.25f)
            lineTo(cx + radius * 1.15f, cy + radius * 0.68f)
            close()
        }
        paint.color = Color.argb(34, 255, 255, 255)
        canvas.drawPath(lowerSheenPath, paint)
        canvas.restoreToCount(save)

        // Concentric micro-groove rings
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.1f
        val grooveFractions = floatArrayOf(0.92f, 0.84f, 0.76f, 0.68f, 0.60f, 0.52f)
        for (i in grooveFractions.indices) {
            paint.color = if (i % 2 == 0) {
                Color.argb(85, 110, 110, 116)
            } else {
                Color.argb(50, 70, 70, 75)
            }
            canvas.drawCircle(cx, cy, radius * grooveFractions[i], paint)
        }

        // Outer vinyl rim highlight
        paint.strokeWidth = 1.8f
        paint.color = Color.rgb(66, 66, 70)
        canvas.drawCircle(cx, cy, radius - 0.8f, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawSegmentedLedProgressBar(
        canvas: Canvas,
        rect: RectF,
        progressFraction: Float,
        isLightTheme: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val pillCorner = rect.height() / 2f

        // Outer metallic rim
        paint.color = if (isLightTheme) Color.rgb(166, 161, 152) else Color.rgb(64, 64, 68)
        canvas.drawRoundRect(rect, pillCorner, pillCorner, paint)

        // Recessed inner slot
        val inset = 2.5f
        val innerRect = RectF(
            rect.left + inset,
            rect.top + inset,
            rect.right - inset,
            rect.bottom - inset
        )
        val innerCorner = innerRect.height() / 2f
        paint.color = if (isLightTheme) Color.rgb(194, 189, 179) else Color.rgb(17, 17, 19)
        canvas.drawRoundRect(innerRect, innerCorner, innerCorner, paint)

        val segmentCount = 34
        val activeSegments = (progressFraction.coerceIn(0.05f, 1f) * segmentCount).roundToInt()
            .coerceIn(1, segmentCount)

        val padX = 7f
        val padY = 3.5f
        val availW = innerRect.width() - padX * 2f
        val segGap = 2.4f
        val segW = ((availW - segGap * (segmentCount - 1)) / segmentCount).coerceAtLeast(2f)
        val segTop = innerRect.top + padY
        val segBottom = innerRect.bottom - padY

        for (i in 0 until segmentCount) {
            val sx = innerRect.left + padX + i * (segW + segGap)
            val segRect = RectF(sx, segTop, sx + segW, segBottom)
            val isCursor = i == activeSegments - 1
            val isLit = i < activeSegments

            if (isCursor) {
                // Glowing cursor head
                paint.shader = RadialGradient(
                    segRect.centerX(),
                    segRect.centerY(),
                    12f,
                    intArrayOf(
                        Color.argb(190, 255, 150, 50),
                        Color.argb(0, 255, 130, 30)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(segRect.centerX(), segRect.centerY(), 12f, paint)
                paint.shader = null
                paint.color = if (isLightTheme) Color.rgb(255, 138, 44) else Color.rgb(255, 185, 95)
            } else if (isLit) {
                paint.color = if (isLightTheme) Color.rgb(255, 107, 26) else Color.rgb(236, 124, 42)
            } else {
                paint.color = if (isLightTheme) Color.rgb(172, 167, 158) else Color.rgb(34, 32, 30)
            }
            canvas.drawRoundRect(segRect, 1.5f, 1.5f, paint)
        }
    }

    private fun drawMechanicalButtonCap(
        canvas: Canvas,
        rect: RectF,
        cornerRadius: Float,
        isHighlighted: Boolean,
        isLightTheme: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Outer recessed socket cavity
        val socketRect = RectF(
            rect.left - 2.5f,
            rect.top - 2.5f,
            rect.right + 2.5f,
            rect.bottom + 3.5f
        )
        paint.color = if (isLightTheme) Color.rgb(158, 153, 143) else Color.rgb(15, 15, 17)
        canvas.drawRoundRect(socketRect, cornerRadius + 2.5f, cornerRadius + 2.5f, paint)

        // Brushed metallic cap vertical gradient
        paint.shader = LinearGradient(
            rect.left, rect.top, rect.left, rect.bottom,
            if (isLightTheme) {
                if (isHighlighted) {
                    intArrayOf(
                        Color.rgb(245, 232, 222),
                        Color.rgb(235, 218, 204),
                        Color.rgb(220, 202, 188)
                    )
                } else {
                    intArrayOf(
                        Color.rgb(242, 240, 234),
                        Color.rgb(232, 229, 222),
                        Color.rgb(212, 207, 198)
                    )
                }
            } else {
                intArrayOf(
                    if (isHighlighted) Color.rgb(78, 76, 74) else Color.rgb(70, 70, 72),
                    Color.rgb(50, 50, 52),
                    Color.rgb(34, 34, 36)
                )
            },
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint)
        paint.shader = null

        // Top inner specular highlight bevel
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.6f
        paint.color = when {
            isLightTheme && isHighlighted -> Color.argb(195, 217, 85, 10)
            isLightTheme -> Color.argb(215, 255, 255, 255)
            isHighlighted -> Color.argb(175, 255, 175, 110)
            else -> Color.argb(135, 140, 140, 146)
        }
        val bevelRect = RectF(
            rect.left + 1.5f,
            rect.top + 1.5f,
            rect.right - 1.5f,
            rect.bottom - 1.5f
        )
        canvas.drawRoundRect(bevelRect, cornerRadius - 1f, cornerRadius - 1f, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawPrevVectorIcon(
        canvas: Canvas,
        btnRect: RectF,
        isLightTheme: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isLightTheme) Color.rgb(30, 29, 27) else Color.rgb(228, 134, 62)
            style = Paint.Style.FILL
        }
        val cx = btnRect.centerX()
        val cy = btnRect.centerY()
        val iconH = 19f
        val barW = 3.2f

        // Left vertical stop bar
        canvas.drawRoundRect(
            RectF(cx - 14f, cy - iconH / 2f, cx - 14f + barW, cy + iconH / 2f),
            1f, 1f, paint
        )
        // First left-pointing triangle
        val tri1 = Path().apply {
            moveTo(cx - 10f, cy)
            lineTo(cx + 1f, cy - iconH / 2f)
            lineTo(cx + 1f, cy + iconH / 2f)
            close()
        }
        canvas.drawPath(tri1, paint)
        // Second left-pointing triangle
        val tri2 = Path().apply {
            moveTo(cx + 1f, cy)
            lineTo(cx + 13f, cy - iconH / 2f)
            lineTo(cx + 13f, cy + iconH / 2f)
            close()
        }
        canvas.drawPath(tri2, paint)
    }

    private fun drawNextVectorIcon(
        canvas: Canvas,
        btnRect: RectF,
        isLightTheme: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isLightTheme) Color.rgb(30, 29, 27) else Color.rgb(228, 134, 62)
            style = Paint.Style.FILL
        }
        val cx = btnRect.centerX()
        val cy = btnRect.centerY()
        val iconH = 19f
        val barW = 3.2f

        // First right-pointing triangle
        val tri1 = Path().apply {
            moveTo(cx - 1f, cy)
            lineTo(cx - 13f, cy - iconH / 2f)
            lineTo(cx - 13f, cy + iconH / 2f)
            close()
        }
        canvas.drawPath(tri1, paint)
        // Second right-pointing triangle
        val tri2 = Path().apply {
            moveTo(cx + 10f, cy)
            lineTo(cx - 1f, cy - iconH / 2f)
            lineTo(cx - 1f, cy + iconH / 2f)
            close()
        }
        canvas.drawPath(tri2, paint)
        // Right vertical stop bar
        canvas.drawRoundRect(
            RectF(cx + 14f - barW, cy - iconH / 2f, cx + 14f, cy + iconH / 2f),
            1f, 1f, paint
        )
    }

    private fun drawCombinedPlayPauseVectorIcon(
        canvas: Canvas,
        btnRect: RectF,
        isPlaying: Boolean,
        isLightTheme: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                isLightTheme && isPlaying -> Color.rgb(217, 85, 10)
                isLightTheme -> Color.rgb(30, 29, 27)
                isPlaying -> Color.rgb(248, 146, 64)
                else -> Color.rgb(228, 134, 62)
            }
            style = Paint.Style.FILL
        }
        val cx = btnRect.centerX()
        val cy = btnRect.centerY()
        val iconH = 21f

        // Play triangle on left half of center
        val playTri = Path().apply {
            moveTo(cx - 17f, cy - iconH / 2f)
            lineTo(cx - 2f, cy)
            lineTo(cx - 17f, cy + iconH / 2f)
            close()
        }
        canvas.drawPath(playTri, paint)

        // Pause double bars on right half of center
        val barW = 4.2f
        canvas.drawRoundRect(
            RectF(cx + 4f, cy - iconH / 2f, cx + 4f + barW, cy + iconH / 2f),
            1.2f, 1.2f, paint
        )
        canvas.drawRoundRect(
            RectF(cx + 12.5f, cy - iconH / 2f, cx + 12.5f + barW, cy + iconH / 2f),
            1.2f, 1.2f, paint
        )
    }

    private fun drawRepeatSlideToggleSwitch(
        canvas: Canvas,
        rect: RectF,
        isRepeatActive: Boolean,
        isLightTheme: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val corner = rect.height() / 2f

        // Outer metallic switch bezel
        paint.shader = LinearGradient(
            rect.left, rect.top, rect.left, rect.bottom,
            if (isLightTheme) {
                intArrayOf(Color.rgb(242, 240, 234), Color.rgb(168, 162, 152))
            } else {
                intArrayOf(Color.rgb(74, 74, 78), Color.rgb(30, 30, 32))
            },
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, corner, corner, paint)
        paint.shader = null

        val inset = 3f
        val innerRect = RectF(
            rect.left + inset,
            rect.top + inset,
            rect.right - inset,
            rect.bottom - inset
        )
        val innerCorner = innerRect.height() / 2f
        paint.color = if (isLightTheme) Color.rgb(186, 181, 172) else Color.rgb(22, 22, 24)
        canvas.drawRoundRect(innerRect, innerCorner, innerCorner, paint)

        // Sliding metallic pill cap with repeat arrows icon on left + glowing orange LED on right
        val capRect = RectF(
            innerRect.left + 2f,
            innerRect.top + 2f,
            innerRect.left + innerRect.width() * 0.56f,
            innerRect.bottom - 2f
        )
        val capCorner = capRect.height() / 2f
        paint.shader = LinearGradient(
            capRect.left, capRect.top, capRect.left, capRect.bottom,
            if (isLightTheme) {
                intArrayOf(Color.rgb(242, 240, 234), Color.rgb(208, 203, 194))
            } else {
                intArrayOf(Color.rgb(80, 80, 84), Color.rgb(44, 44, 46))
            },
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(capRect, capCorner, capCorner, paint)
        paint.shader = null

        // Crisp repeat loop arrows icon inside cap
        val iconColor = when {
            isLightTheme && isRepeatActive -> Color.rgb(217, 85, 10)
            isLightTheme -> Color.rgb(92, 88, 82)
            isRepeatActive -> Color.rgb(245, 144, 62)
            else -> Color.rgb(185, 120, 72)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = iconColor
        val loopRect = RectF(
            capRect.centerX() - 8f,
            capRect.centerY() - 5f,
            capRect.centerX() + 8f,
            capRect.centerY() + 5f
        )
        canvas.drawRoundRect(loopRect, 4f, 4f, paint)
        paint.style = Paint.Style.FILL

        // Glowing orange LED dot on right side of switch track
        val ledX = innerRect.right - innerRect.width() * 0.22f
        val ledY = innerRect.centerY()
        drawStatusLed(canvas, ledX, ledY, 4.2f, isActive = isRepeatActive, isLightTheme = isLightTheme)
    }

    private fun drawTwoLineMonospaceText(
        canvas: Canvas,
        text: String,
        x: Float,
        firstLineY: Float,
        lineHeight: Float,
        maxWidth: Float,
        paint: TextPaint
    ) {
        val explicitLines = text.split("\n")
        if (explicitLines.size >= 2) {
            val l1 = TextUtils.ellipsize(explicitLines[0], paint, maxWidth, TextUtils.TruncateAt.END).toString()
            val l2 = TextUtils.ellipsize(explicitLines[1], paint, maxWidth, TextUtils.TruncateAt.END).toString()
            canvas.drawText(l1, x, firstLineY, paint)
            canvas.drawText(l2, x, firstLineY + lineHeight, paint)
            return
        }

        val words = text.split(" ").filter { it.isNotBlank() }
        if (words.isEmpty()) return

        val firstLineBuilder = StringBuilder()
        var splitIndex = words.size
        for (i in words.indices) {
            val candidate = if (firstLineBuilder.isEmpty()) words[i] else "$firstLineBuilder ${words[i]}"
            if (paint.measureText(candidate) <= maxWidth || firstLineBuilder.isEmpty()) {
                if (firstLineBuilder.isNotEmpty()) firstLineBuilder.append(" ")
                firstLineBuilder.append(words[i])
            } else {
                splitIndex = i
                break
            }
        }

        val line1 = TextUtils.ellipsize(firstLineBuilder.toString(), paint, maxWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(line1, x, firstLineY, paint)

        if (splitIndex < words.size) {
            val remaining = words.subList(splitIndex, words.size).joinToString(" ")
            val line2 = TextUtils.ellipsize(remaining, paint, maxWidth, TextUtils.TruncateAt.END).toString()
            canvas.drawText(line2, x, firstLineY + lineHeight, paint)
        }
    }
}
