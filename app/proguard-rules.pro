# TITAN: LAST PILOT Release ProGuard / R8 Rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room Database Entities, DAOs, and Migrations
-keep class com.example.data.local.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>(...);
}

# Domain Models & Enums (used across Room serialization, Navigation, and Diagnostics)
-keep class com.example.domain.model.** { *; }
-keepclassmembers enum com.example.domain.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Moshi Codegen Adapters if referenced
-keepclassmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}

# OpenGL ES 3.0 Renderer & Native Audio Safeguards
-keep class com.example.engine.TitanGLRenderer { *; }
-keep class com.example.engine.TitanGLSurfaceView { *; }

# Google Filament & gltfio JNI Safeguards
-keep class com.google.android.filament.** { *; }
-keepclassmembers class com.google.android.filament.** { *; }
-dontwarn com.google.android.filament.**
