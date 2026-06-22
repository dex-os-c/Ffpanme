# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# Preserve line numbers and source files for trace diagnostic reporting
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Optimize database and model speeds
-repackageclasses 'com.example.internal'
-allowaccessmodification

# Keep all Android application Entry Points and Services declared in Manifest
-keep public class * extends android.app.Service
-keep public class * extends android.app.Activity
-keep public class * extends android.accessibilityservice.AccessibilityService

# Keep serializable model data classes and associated properties safe from aggressive renaming
-keepclassmembers class com.example.StealthSettings {
    *** isEnabled;
    *** confidenceThreshold;
    *** focusPriority;
    *** fpsLimit;
    *** lowResCropPreset;
    *** irregularTimingMin;
    *** irregularTimingMax;
    *** variableShootDelayMin;
    *** variableShootDelayMax;
    *** aimOffsetNoise;
    *** missSimulationRate;
    *** maxBurstClicks;
    *** simulationGraphics;
}
-keep class com.example.StealthSettings { *; }
-keep class com.example.FocusPriority { *; }
-keep class com.example.CropPreset { *; }
-keep class com.example.GraphicsPreset { *; }

# Keep the global Kotlin State Flow Controller secure and clean
-keep class com.example.StealthStateController {
    public static com.example.StealthStateController INSTANCE;
    *** getSettings();
    *** isServiceRunning();
    *** isDetectionActive();
    *** targetLocked();
    *** getLogsList();
}
-keepclassmembers class com.example.StealthStateController { *; }

# Jetpack Compose and Coroutines specific configurations
# Avoid shrinking of Compose-related structures and Metadata
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

-dontwarn kotlinx.coroutines.**
-dontwarn androidx.compose.**
