# Preserve source file and line numbers for readable release crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# App Entry Points & Services
-keep public class com.example.MainActivity { *; }
-keep public class com.example.audio.PlaybackService { *; }
-keep public class com.example.widget.WidgetConfigActivity { *; }

# Home Screen AppWidgetProviders & RemoteViews Rendering
-keep public class com.example.widget.SquareTurntableWidgetProvider { *; }
-keep public class com.example.widget.WideTurntableWidgetProvider { *; }
-keep class com.example.widget.WidgetPlaybackSnapshot { *; }
-keep class com.example.widget.TurntableWidgetUpdater { *; }
-keep class com.example.widget.TurntableWidgetRenderer { *; }

# Custom Media3 32-bit Float DSP AudioProcessor
-keep class com.example.audio.VinylDspAudioProcessor { *; }

# Media3 / ExoPlayer & MediaSession
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.session.** { *; }
-keep class androidx.media3.common.audio.** { *; }
-keep interface androidx.media3.common.audio.AudioProcessor { *; }
-dontwarn androidx.media3.**
-dontwarn com.google.common.**

# Persistent SharedPreferences Models & Enums (keep names/fields for enum.name serialization)
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.example.audio.RepeatOption { *; }
-keep class com.example.audio.BrowseCategory { *; }
-keep class com.example.audio.EqPreset { *; }
-keep class com.example.audio.SleepTimerMinutes { *; }
-keep class com.example.audio.ThemeId { *; }
-keep class com.example.audio.CustomPlaylist { *; }
-keep class com.example.audio.CustomEqProfile { *; }
-keep class com.example.audio.CustomScanFolder { *; }
-keep class com.example.audio.AudioTrack { *; }

# AndroidX ProfileInstaller
-keep class androidx.profileinstaller.** { *; }
