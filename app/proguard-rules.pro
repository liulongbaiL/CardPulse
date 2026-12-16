# SQLCipher
-keep class net.zetetic.** { *; }
-keep class net.sqlcipher.** { *; }

# Strip debug/verbose/info logs from Release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.cardpulse.app.**$$serializer { *; }
-keepclassmembers class com.cardpulse.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.cardpulse.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
