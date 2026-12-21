# kotlinx.serialization: keep generated serializers for content-pack models.
-keepclassmembers @kotlinx.serialization.Serializable class app.appchod.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class app.appchod.** {
    kotlinx.serialization.KSerializer serializer(...);
}
