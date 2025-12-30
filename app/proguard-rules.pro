# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# Keep WebRTC classes
-keep class org.webrtc.** { *; }

# Keep Firebase classes
-keepattributes Signature
-keepattributes *Annotation*
-keepclassmembers class * {
    @com.google.firebase.database.PropertyName <fields>;
}

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Hilt - CRITICAL for generic type reflection
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }
-keepnames @dagger.hilt.android.lifecycle.HiltViewModel class * 
-keep class * extends androidx.lifecycle.ViewModel { *; }

# Retrofit
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# Gson
-keepattributes Signature
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer

# Keep all model/DTO classes
-keep class com.nell.chat.core.network.dto.** { *; }
-keep class com.nell.chat.feature.**.domain.model.** { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# Keep generic signatures for StateFlow
-keepattributes Signature
-keep class kotlinx.coroutines.flow.** { *; }

# Keep all presentation classes
-keep class com.nell.chat.feature.**.presentation.** { *; }

# Keep all data classes
-keep class com.nell.chat.feature.**.data.** { *; }

# CRITICAL: Keep SignalingManager and its inner classes with full type info
-keep class com.nell.chat.core.signaling.** { *; }
-keepclassmembers class com.nell.chat.core.signaling.** { *; }

# Keep SharedFlow/MutableSharedFlow generic type info
-keep,allowobfuscation class kotlinx.coroutines.flow.MutableSharedFlow { *; }
-keep,allowobfuscation class kotlinx.coroutines.flow.SharedFlow { *; }
-keep,allowobfuscation class kotlinx.coroutines.flow.StateFlow { *; }
-keep,allowobfuscation class kotlinx.coroutines.flow.MutableStateFlow { *; }

# Preserve all generic type information for Kotlin
-keepattributes InnerClasses
-keepattributes EnclosingMethod

