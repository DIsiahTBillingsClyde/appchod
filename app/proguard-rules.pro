# kotlinx.serialization: keep generated serializers for content-pack models.
-keepclassmembers @kotlinx.serialization.Serializable class app.appchod.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class app.appchod.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Matrix Rust SDK (UniFFI bindings) and JNA: called from native code by name.
-keep class org.matrix.rustcomponents.** { *; }
-keep class uniffi.** { *; }
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-dontwarn java.awt.**
-dontwarn com.sun.jna.**
