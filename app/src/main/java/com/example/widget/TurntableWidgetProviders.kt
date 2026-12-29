package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.PlaybackService
import java.util.Locale

private const val TAG = "TurntableWidget"

object TurntableWidgetActions {
    const val ACTION_PREV = "com.example.widget.ACTION_WIDGET_PREV"
    const val ACTION_PLAY_PAUSE = "com.example.widget.ACTION_WIDGET_PLAY_PAUSE"
    const val ACTION_NEXT = "com.example.widget.ACTION_WIDGET_NEXT"
    const val ACTION_TOGGLE_REPEAT = "com.example.widget.ACTION_WIDGET_TOGGLE_REPEAT"
}

/**
 * 1:1 Compact Square Home Screen Widget Provider (`2x2` cells).
 * Zero periodic polling (`updatePeriodMillis="0"`); updates strictly on playback/settings state changes.
 */
class SquareTurntableWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        TurntableWidgetUpdater.updateSquareWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
        PlaybackService.syncTickerIfRunning()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (TurntableWidgetUpdater.isWidgetTransportAction(action)) {
            TurntableWidgetUpdater.dispatchWidgetTransportAction(context, action)
        }
    }
}

/**
 * 2:1 Wide Hardware Home Screen Widget Provider (`4x2` cells).
 * Zero periodic polling (`updatePeriodMillis="0"`); updates strictly on playback/settings state changes.
 */
class WideTurntableWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        TurntableWidgetUpdater.updateWideWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
        PlaybackService.syncTickerIfRunning()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (TurntableWidgetUpdater.isWidgetTransportAction(action)) {
            TurntableWidgetUpdater.dispatchWidgetTransportAction(context, action)
        }
    }
}

object TurntableWidgetUpdater {

    private const val SQUARE_MARQUEE_MAX_CHARS = 13
    private const val WIDE_MARQUEE_MAX_CHARS = 24
    private const val MARQUEE_SEPARATOR = "   •   "
    private const val MARQUEE_START_HOLD_TICKS = 2
    private const val MARQUEE_CHARS_PER_TICK = 2

    fun isWidgetTransportAction(action: String): Boolean {
        return action == TurntableWidgetActions.ACTION_PREV ||
            action == TurntableWidgetActions.ACTION_PLAY_PAUSE ||
            action == TurntableWidgetActions.ACTION_NEXT ||
            action == TurntableWidgetActions.ACTION_TOGGLE_REPEAT
    }

    /**
     * Fast check used by [PlaybackService] so the 1Hz partial widget ticker never runs when
     * no Home Screen widgets are currently pinned.
     */
    fun hasAnyPinnedWidgets(context: Context): Boolean {
        return try {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val squareIds = manager.getAppWidgetIds(
                ComponentName(appContext, SquareTurntableWidgetProvider::class.java)
            )
            if (squareIds.isNotEmpty()) return true
            val wideIds = manager.getAppWidgetIds(
                ComponentName(appContext, WideTurntableWidgetProvider::class.java)
            )
            wideIds.isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Crash-free RemoteViews marquee fallback:
     * - Returns the full string 100% static when it fits within [maxChars].
     * - Smoothly shifts a [maxChars]-wide window wrapping with `"   •   "` when overflowing,
     *   holding briefly at offset 0 on each cycle so the start remains easy to read.
     */
    fun computeMarqueeWindow(fullText: String, maxChars: Int, tick: Int): String {
        val clean = fullText.uppercase(Locale.US).trim()
        if (clean.length <= maxChars) return clean
        val looped = clean + MARQUEE_SEPARATOR
        val cycleLen = looped.length
        val scrollStepsCount = (cycleLen + MARQUEE_CHARS_PER_TICK - 1) / MARQUEE_CHARS_PER_TICK
        val phase = Math.floorMod(tick, MARQUEE_START_HOLD_TICKS + scrollStepsCount)
        val offset = if (phase < MARQUEE_START_HOLD_TICKS) {
            0
        } else {
            ((phase - MARQUEE_START_HOLD_TICKS) * MARQUEE_CHARS_PER_TICK) % cycleLen
        }
        val sb = StringBuilder(maxChars)
        for (i in 0 until maxChars) {
            sb.append(looped[(offset + i) % cycleLen])
        }
        return sb.toString()
    }

    /**
     * Lightweight 1 Hz partial widget update called strictly while playing AND screen is interactive.
     * Uses `partiallyUpdateAppWidget` so album art, frame, rivets, and transport buttons are never
     * redrawn or flickered.
     */
    fun partiallyUpdateLiveWidgets(
        context: Context,
        progressFraction: Float,
        artistOverride: String = "",
        titleOverride: String = "",
        marqueeTick: Int = 0
    ) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val squareIds = manager.getAppWidgetIds(
            ComponentName(appContext, SquareTurntableWidgetProvider::class.java)
        )
        val wideIds = manager.getAppWidgetIds(
            ComponentName(appContext, WideTurntableWidgetProvider::class.java)
        )
        if (squareIds.isEmpty() && wideIds.isEmpty()) return

        val snapshot = if (artistOverride.isBlank() || titleOverride.isBlank()) {
            try {
                TurntableWidgetRenderer.loadWidgetPlaybackSnapshot(appContext)
            } catch (_: Exception) {
                WidgetPlaybackSnapshot()
            }
        } else {
            null
        }

        val rawArtist = artistOverride.ifBlank { snapshot?.artist ?: "THE CLASH" }.uppercase(Locale.US).trim()
        val rawTitle = titleOverride.ifBlank { snapshot?.title ?: "LONDON CALLING" }.uppercase(Locale.US).trim()
        val isLightTheme = TurntableWidgetRenderer.isLightThemeEnabled(appContext)

        // 1. Update 2:1 Wide widgets: live segmented LED seek bar + overflowing text marquee window
        if (wideIds.isNotEmpty()) {
            try {
                val seekBarBmp = try {
                    TurntableWidgetRenderer.renderWideSeekBarBitmap(
                        progressFraction = progressFraction,
                        isLightTheme = isLightTheme
                    )
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to render wide seek bar bitmap", t)
                    null
                }
                val wideLayoutId = if (isLightTheme) {
                    R.layout.widget_wide_turntable_light
                } else {
                    R.layout.widget_wide_turntable
                }
                val partialWide = RemoteViews(appContext.packageName, wideLayoutId)
                if (seekBarBmp != null) {
                    partialWide.setImageViewBitmap(R.id.widget_seek_bar_surface, seekBarBmp)
                }
                if (rawArtist.length > WIDE_MARQUEE_MAX_CHARS) {
                    partialWide.setTextViewText(
                        R.id.widget_artist_text,
                        computeMarqueeWindow(rawArtist, WIDE_MARQUEE_MAX_CHARS, marqueeTick)
                    )
                }
                if (rawTitle.length > WIDE_MARQUEE_MAX_CHARS) {
                    partialWide.setTextViewText(
                        R.id.widget_title_text,
                        computeMarqueeWindow(rawTitle, WIDE_MARQUEE_MAX_CHARS, marqueeTick)
                    )
                }
                manager.partiallyUpdateAppWidget(wideIds, partialWide)
            } catch (e: Exception) {
                Log.w(TAG, "Failed partial update for wide widgets", e)
            }
        }

        // 2. Update 1:1 Square widgets ONLY if Artist or Title overflows the visible character limit
        if (squareIds.isNotEmpty()) {
            val scrollArtist = rawArtist.length > SQUARE_MARQUEE_MAX_CHARS
            val scrollTitle = rawTitle.length > SQUARE_MARQUEE_MAX_CHARS
            if (scrollArtist || scrollTitle) {
                try {
                    val squareLayoutId = if (isLightTheme) {
                        R.layout.widget_square_turntable_light
                    } else {
                        R.layout.widget_square_turntable
                    }
                    val partialSquare = RemoteViews(appContext.packageName, squareLayoutId)
                    if (scrollArtist) {
                        partialSquare.setTextViewText(
                            R.id.widget_artist_text,
                            computeMarqueeWindow(rawArtist, SQUARE_MARQUEE_MAX_CHARS, marqueeTick)
                        )
                    }
                    if (scrollTitle) {
                        partialSquare.setTextViewText(
                            R.id.widget_title_text,
                            computeMarqueeWindow(rawTitle, SQUARE_MARQUEE_MAX_CHARS, marqueeTick)
                        )
                    }
                    manager.partiallyUpdateAppWidget(squareIds, partialSquare)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed partial update for square widgets", e)
                }
            }
        }
    }

    /**
     * Forwards widget transport button taps (`ACTION_PREV`, `ACTION_PLAY_PAUSE`, `ACTION_NEXT`,
     * `ACTION_TOGGLE_REPEAT`) directly to [PlaybackService].
     */
    fun dispatchWidgetTransportAction(context: Context, action: String) {
        val appContext = context.applicationContext
        val handledDirectly = PlaybackService.handleWidgetAction(appContext, action)
        if (!handledDirectly) {
            try {
                val serviceIntent = Intent(appContext, PlaybackService::class.java).apply {
                    this.action = action
                }
                ContextCompat.startForegroundService(appContext, serviceIntent)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Event-driven widget refresh called strictly on track change, play/pause toggle,
     * repeat mode change, or opacity setting update (zero background timer loops).
     */
    fun updateAllWidgets(
        context: Context,
        snapshotOverride: WidgetPlaybackSnapshot? = null
    ) {
        val appContext = context.applicationContext
        if (snapshotOverride != null) {
            TurntableWidgetRenderer.saveWidgetPlaybackSnapshot(appContext, snapshotOverride)
        }
        val manager = AppWidgetManager.getInstance(appContext)

        val squareComponent = ComponentName(appContext, SquareTurntableWidgetProvider::class.java)
        val squareIds = manager.getAppWidgetIds(squareComponent)
        if (squareIds.isNotEmpty()) {
            updateSquareWidgets(appContext, manager, squareIds, snapshotOverride)
        }

        val wideComponent = ComponentName(appContext, WideTurntableWidgetProvider::class.java)
        val wideIds = manager.getAppWidgetIds(wideComponent)
        if (wideIds.isNotEmpty()) {
            updateWideWidgets(appContext, manager, wideIds, snapshotOverride)
        }
    }

    fun updateSquareWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        snapshotOverride: WidgetPlaybackSnapshot? = null
    ) {
        val appContext = context.applicationContext
        val snapshot = try {
            snapshotOverride ?: TurntableWidgetRenderer.loadWidgetPlaybackSnapshot(appContext)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load widget snapshot", e)
            WidgetPlaybackSnapshot()
        }
        val artistText = snapshot.artist.uppercase(Locale.US)
        val titleText = snapshot.title.uppercase(Locale.US)
        val isLightTheme = TurntableWidgetRenderer.isLightThemeEnabled(appContext)
        val squareLayoutId = if (isLightTheme) {
            R.layout.widget_square_turntable_light
        } else {
            R.layout.widget_square_turntable
        }
        val openPlayerIntent = buildOpenMainPlayerPendingIntent(appContext)
        for (widgetId in appWidgetIds) {
            try {
                val opacity = TurntableWidgetRenderer.getWidgetOpacityPercent(appContext, widgetId)
                val bitmap = try {
                    TurntableWidgetRenderer.renderSquareWidgetBitmap(
                        context = appContext,
                        snapshot = snapshot,
                        opacityPercent = opacity,
                        includeMetadataText = false,
                        isLightTheme = isLightTheme
                    )
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to render square widget bitmap", t)
                    null
                }
                val views = RemoteViews(context.packageName, squareLayoutId).apply {
                    if (bitmap != null) {
                        setImageViewBitmap(R.id.widget_canvas_surface, bitmap)
                    }
                    setTextViewText(R.id.widget_artist_text, artistText)
                    setTextViewText(R.id.widget_title_text, titleText)
                    setOnClickPendingIntent(R.id.widget_open_player_area, openPlayerIntent)
                    setOnClickPendingIntent(R.id.widget_artist_text, openPlayerIntent)
                    setOnClickPendingIntent(R.id.widget_title_text, openPlayerIntent)
                    setOnClickPendingIntent(
                        R.id.widget_btn_prev,
                        buildBroadcastActionPendingIntent(
                            context,
                            SquareTurntableWidgetProvider::class.java,
                            TurntableWidgetActions.ACTION_PREV,
                            101
                        )
                    )
                    setOnClickPendingIntent(
                        R.id.widget_btn_play_pause,
                        buildBroadcastActionPendingIntent(
                            context,
                            SquareTurntableWidgetProvider::class.java,
                            TurntableWidgetActions.ACTION_PLAY_PAUSE,
                            102
                        )
                    )
                    setOnClickPendingIntent(
                        R.id.widget_btn_next,
                        buildBroadcastActionPendingIntent(
                            context,
                            SquareTurntableWidgetProvider::class.java,
                            TurntableWidgetActions.ACTION_NEXT,
                            103
                        )
                    )
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to update square widget $widgetId", e)
            }
        }
    }

    fun updateWideWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        snapshotOverride: WidgetPlaybackSnapshot? = null
    ) {
        val appContext = context.applicationContext
        val snapshot = try {
            snapshotOverride ?: TurntableWidgetRenderer.loadWidgetPlaybackSnapshot(appContext)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load widget snapshot", e)
            WidgetPlaybackSnapshot()
        }
        val artistText = snapshot.artist.uppercase(Locale.US)
        val titleText = snapshot.title.uppercase(Locale.US)
        val isLightTheme = TurntableWidgetRenderer.isLightThemeEnabled(appContext)
        val wideLayoutId = if (isLightTheme) {
            R.layout.widget_wide_turntable_light
        } else {
            R.layout.widget_wide_turntable
        }
        val openPlayerIntent = buildOpenMainPlayerPendingIntent(appContext)
        for (widgetId in appWidgetIds) {
            try {
                val opacity = TurntableWidgetRenderer.getWidgetOpacityPercent(appContext, widgetId)
                val bitmap = try {
                    TurntableWidgetRenderer.renderWideWidgetBitmap(
                        context = appContext,
                        snapshot = snapshot,
                        opacityPercent = opacity,
                        includeMetadataText = false,
                        includeSeekBar = false,
                        isLightTheme = isLightTheme
                    )
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to render wide widget bitmap", t)
                    null
                }
                val seekBarBmp = try {
                    TurntableWidgetRenderer.renderWideSeekBarBitmap(
                        progressFraction = snapshot.progressFraction,
                        isLightTheme = isLightTheme
                    )
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to render wide seek bar bitmap", t)
                    null
                }
                val views = RemoteViews(context.packageName, wideLayoutId).apply {
                    if (bitmap != null) {
                        setImageViewBitmap(R.id.widget_canvas_surface, bitmap)
                    }
                    if (seekBarBmp != null) {
                        setImageViewBitmap(R.id.widget_seek_bar_surface, seekBarBmp)
                    }
                    setTextViewText(R.id.widget_artist_text, artistText)
                    setTextViewText(R.id.widget_title_text, titleText)
                    setOnClickPendingIntent(R.id.widget_open_player_area, openPlayerIntent)
                    setOnClickPendingIntent(R.id.widget_artist_text, openPlayerIntent)
                    setOnClickPendingIntent(R.id.widget_title_text, openPlayerIntent)
                    setOnClickPendingIntent(
                        R.id.widget_btn_prev,
                        buildBroadcastActionPendingIntent(
                            context,
                            WideTurntableWidgetProvider::class.java,
                            TurntableWidgetActions.ACTION_PREV,
                            201
                        )
                    )
                    setOnClickPendingIntent(
                        R.id.widget_btn_play_pause,
                        buildBroadcastActionPendingIntent(
                            context,
                            WideTurntableWidgetProvider::class.java,
                            TurntableWidgetActions.ACTION_PLAY_PAUSE,
                            202
                        )
                    )
                    setOnClickPendingIntent(
                        R.id.widget_btn_next,
                        buildBroadcastActionPendingIntent(
                            context,
                            WideTurntableWidgetProvider::class.java,
                            TurntableWidgetActions.ACTION_NEXT,
                            203
                        )
                    )
                    setOnClickPendingIntent(
                        R.id.widget_btn_repeat,
                        buildBroadcastActionPendingIntent(
                            context,
                            WideTurntableWidgetProvider::class.java,
                            TurntableWidgetActions.ACTION_TOGGLE_REPEAT,
                            204
                        )
                    )
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to update wide widget $widgetId", e)
            }
        }
    }

    private fun buildOpenMainPlayerPendingIntent(context: Context): PendingIntent {
        val appContext = context.applicationContext
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            appContext,
            900,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildBroadcastActionPendingIntent(
        context: Context,
        providerClass: Class<*>,
        action: String,
        requestCode: Int
    ): PendingIntent {
        val appContext = context.applicationContext
        val intent = Intent(appContext, providerClass).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
