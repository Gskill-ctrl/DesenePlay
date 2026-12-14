# DesenePlay ProGuard rules
# Keep all annotation classes
-keepattributes *Annotation*

# Keep serializable classes
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    private Object readResolve();
}

# Keep Room entities
-keep @androidx.room.Entity class * { *; }
-keepclassmembers @androidx.room.Entity class * { *; }

# Remediación: More specific Hilt rules - removed overly broad **_** pattern
# Keep Hilt-generated classes with specific patterns
-keep class **$$HiltSvgComponent { *; }
-keep class **$$HiltSvgWorker { *; }
-keep class **$$HiltViewModel { *; }
-keep class **$$HiltSavedStateViewModel { *; }
-keep class **$_Impl { *; }
-keep @com.google.dagger.hilt.android.internal.quals.** class * { *; }
-keep @com.google.dagger.hilt.android.internal.qualifiedcomponents.** class * { *; }

# Keep kotlinx.serialization
-keep @kotlinx.serialization.Serializable class * { *; }
-keepclassmembers @kotlinx.serialization.Serializable class * {
    @kotlinx.serialization.SerialName <fields>;
    @kotlinx.serialization.Transient <fields>;
}

# Keep Compose composables
-keep @androidx.compose.runtime.Composable class * { *; }

# OkHttp
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**

# Media3
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**