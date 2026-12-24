# RedLine OS ProGuard / R8 Security Rules
-keepattributes *Annotation*
-keep class com.redline.os.core.model.** { *; }

# Strip verbose and debug logs from release builds to prevent metadata/PII leakage
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
