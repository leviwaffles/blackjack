# kotlinx.serialization: keep generated serializers for the saved table, settings and stats.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class com.blackjack.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.blackjack.**$$serializer { *; }
