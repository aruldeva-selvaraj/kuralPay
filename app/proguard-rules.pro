# Kural Pay R8 rules. Full rules are added in Phase 9.

# kotlinx.serialization (type-safe navigation routes, parser rules JSON)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.kuralpay.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
