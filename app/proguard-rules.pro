# Kural Pay R8 rules (release builds only).
#
# Goals:
#   1. Make the APK hard to reverse-engineer: obfuscate and repackage every class that
#      doesn't have to keep its name, and remove readable strings (log messages, Kotlin
#      parameter names) that would explain the code.
#   2. Never break what depends on names: enums stored by name, kotlinx.serialization,
#      and Android components (the manifest keeps those through AAPT's generated rules).
#
# Libraries (Hilt, Room, Compose, Navigation, Paging, kotlinx.serialization, DataStore)
# ship their own consumer rules; these only cover what is specific to this app.
#
# AGP 8+ runs R8 in "full mode" by default, which optimises more aggressively than ProGuard.
# Keep the mapping file of every release (see "Mapping file" at the end).

# =============================================================================
# 1. Obfuscation strength
# =============================================================================

# Move every obfuscated class into one flat, meaningless package ("k.a", "k.b", ...),
# so the original package layout (core.parser, data.db, ...) isn't visible.
-repackageclasses 'k'

# Let R8 widen visibility while inlining/merging (also set by proguard-android-optimize.txt).
-allowaccessmodification

# Hide the original source file names in stack traces ("SourceFile" instead of
# "PaymentParser.kt"). Line numbers stay, so crash reports can be de-obfuscated with
# the mapping file; without the mapping they reveal nothing.
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# =============================================================================
# 2. Remove readable strings from the code
# =============================================================================

# All android.util.Log calls are removed from release builds, including warnings and errors.
# Payment details are never logged in release anyway (only under BuildConfig.DEBUG); this
# also drops package names, tags and messages that would describe how the app works.
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
    public static int println(...);
    public static java.lang.String getStackTraceString(java.lang.Throwable);
}

# Kotlin adds a null check with the parameter's NAME to every public function
# (Intrinsics.checkNotNullParameter(x, "paymentText")). Removing these drops thousands of
# parameter names from the APK. Kotlin callers are already null-checked at compile time.
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNullParameter(java.lang.Object, java.lang.String);
    public static void checkParameterIsNotNull(java.lang.Object, java.lang.String);
}

# =============================================================================
# 3. Names that must survive
# =============================================================================

# --- Enums persisted by name --------------------------------------------------
# SourceApp and SourceType are stored in Room and filtered in SQL by name; VoiceLanguage is
# stored in DataStore by name. Renaming their constants would lose users' history and
# settings after an update. Every other enum is free to be obfuscated.
-keepclassmembers enum com.kuralpay.domain.SourceApp,
                       com.kuralpay.domain.SourceType,
                       com.kuralpay.domain.VoiceLanguage {
    public static final ** *;
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# --- kotlinx.serialization ------------------------------------------------------
# Parser rules JSON (core.parser) and type-safe navigation routes (ui.navigation).
# Serial names are fixed at compile time, so the classes themselves can still be renamed;
# only the generated serializer accessors must be kept.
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

# =============================================================================
# Mapping file
# =============================================================================
# Every release build writes app/build/outputs/mapping/playRelease/mapping.txt.
# - Keep a private copy for each versionCode: it is the only way to read crash stack traces.
# - Never publish or share it: it undoes the obfuscation.
# - Play Console reads it automatically from the uploaded .aab (Android vitals).
