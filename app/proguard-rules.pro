# kotlinx.serialization keeps its generated serializers via rules shipped in the library.
# Keep the @Serializable model classes' companion serializers just in case of reflection lookups.
-keepclassmembers @kotlinx.serialization.Serializable class com.feundation.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
