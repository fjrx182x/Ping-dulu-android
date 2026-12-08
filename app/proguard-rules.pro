# PingDulu Field Ops — R8 / ProGuard Rules

# Retain Retrofit service interfaces and HTTP annotations
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep interface com.example.data.remote.PingDuluApiService { *; }

# Retain Moshi DTO models and generated JsonAdapter classes
-keepclassmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}
-keep @com.squareup.moshi.JsonClass class com.example.data.remote.dto.** { *; }
-keep class com.example.data.remote.dto.**JsonAdapter { *; }
-keep enum com.example.domain.model.** { *; }

# Retain Room database, entities, DAOs, and type converters
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class com.example.data.local.** { *; }
-keep class com.example.data.local.TaskConverters { *; }

# Suppress optional TLS provider warnings from OkHttp / Conscrypt
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
