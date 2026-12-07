# ProGuard / R8 keep rules for Law School Primus

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Offline JSON question bank & statutory data models
-keep class com.example.data.VerbatimQuiz { *; }
-keep class com.example.data.TopicBundle { *; }
-keep class com.example.data.EssentialLawItem { *; }
-keep class com.example.multiplayer.AsyncChallengePayload { *; }
-keep class com.example.multiplayer.LanMatchConfig { *; }
-keep class com.example.multiplayer.LanPlayerStatus { *; }

# Kotlinx Serialization / Gson / Moshi reflection safety (if referenced transitively)
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    @kotlinx.serialization.* <fields>;
}

# Room Database, Entities, and DAOs
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.AppDatabase_Impl { *; }
-keep class com.example.data.QuizDao_Impl { *; }

# Google AdMob (Mobile Ads SDK)
-keep class com.google.android.gms.ads.** { *; }
-keep public class com.google.ads.** { *; }
-dontwarn com.google.android.gms.ads.**

# Google Play In-App Review
-keep class com.google.android.play.core.** { *; }
-dontwarn com.google.android.play.core.**

# Microsoft Clarity
-keep class com.microsoft.clarity.** { *; }
-dontwarn com.microsoft.clarity.**

# Preserve Android entry points & BroadcastReceiver
-keep class com.example.MainActivity { *; }
-keep class com.example.notifications.PassiveRecallReceiver { *; }

# OkHttp optional TLS platform providers
-dontwarn org.bouncycastle.jsse.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
