# Cyber AI Release ProGuard / R8 Rules

# Preserve Kotlinx Serialization metadata & generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.cyberai.app.model.**$$serializer { *; }
-keepclassmembers class com.cyberai.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.cyberai.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.cyberai.app.model.** { *; }

# Supabase Kotlin SDK & Ktor client
-keep class io.github.jan.supabase.** { *; }
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**
-dontwarn org.slf4j.**

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase
