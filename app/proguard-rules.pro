# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# ---- TheTome ----
# Saved game (DataStore JSON) and navigation args are serialized with kotlinx.serialization.
# The library ships consumer rules for generated serializers; these keep the app's models and
# their enum/serial names exactly as in the unminified build so old saved games still decode.
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class ru.nyxsed.thetome.core.domain.models.** { *; }
-keepclassmembers class ru.nyxsed.thetome.core.domain.models.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers enum ru.nyxsed.thetome.core.domain.models.** { *; }
-dontwarn kotlinx.serialization.**
