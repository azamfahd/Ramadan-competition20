# ============================================
# Ramadan Quiz - ProGuard Rules (Release)
# ============================================

# --- Attributes ---
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keepattributes SourceFile, LineNumberTable, RuntimeVisibleAnnotations
-keepattributes RuntimeVisibleParameterAnnotations
-renamesourcefileattribute SourceFile

# --- Kotlin & Coroutines ---
-keep class kotlin.Metadata { *; }
-keepclassmembers class kotlin.Metadata { public <methods>; }
-dontwarn kotlin.**
-keep class kotlinx.coroutines.** { *; }
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.**

# --- Room ---
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-dontwarn androidx.room.paging.**

# --- Jetpack Compose & Lifecycle ---
-keep class androidx.compose.runtime.** { *; }
-keep class androidx.compose.ui.** { *; }
-dontwarn androidx.compose.**

# --- Navigation ---
-keep class androidx.navigation.** { *; }
-dontwarn androidx.navigation.**

# --- DataStore ---
-keep class androidx.datastore.** { *; }

# --- Domain Models & Entities ---
-keep class com.example.domain.model.** { *; }
-keep class com.example.data.local.entity.** { *; }
-keep class com.example.data.remote.model.** { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
}

# --- Keep class names for stack traces ---
-keepnames class com.example.** { *; }

# --- Firebase, Firestore & Credentials ---
-keep class com.google.firebase.** { *; }
-keep class com.google.firestore.** { *; }
-keep class io.grpc.** { *; }
-dontwarn io.grpc.**
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# --- Strip verbose logs in Release ---
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}
