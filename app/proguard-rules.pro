# Kural Pay R8 rules.
# Libraries (Hilt, Room, Compose, Navigation, Paging, kotlinx.serialization, DataStore)
# ship their own consumer rules; these cover what is specific to this app.

# --- kotlinx.serialization -------------------------------------------------
# Parser rules JSON, raw-sample export and type-safe navigation routes.
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.kuralpay.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.kuralpay.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.kuralpay.**$$serializer { *; }

# --- Enums persisted by name ------------------------------------------------
# SourceApp / SourceType are stored in Room and VoiceLanguage in DataStore by enum
# name. Keeping the constants guarantees their names never change in release builds.
-keepclassmembers enum com.kuralpay.** {
    <fields>;
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# --- Logging ------------------------------------------------------------------
# Strip verbose/debug/info logs from release builds (payment details are only ever
# logged at debug level, and only in debug builds, but this makes it certain).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# --- Crash reports --------------------------------------------------------------
# Keep line numbers for readable stack traces; hide the original source file name.
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile
