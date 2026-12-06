# Pen Fight ProGuard / R8 release safety rules
# Preserves stack trace line numbers and dynamic drawable/raw asset resolution
# if R8 minification is enabled for Play Store release builds.

-keepattributes SourceFile,LineNumberTable

# Preserve bundled pen & desk drawable IDs and optional res/raw audio IDs
-keepclassmembers class com.example.R$drawable {
    public static <fields>;
}
-keepclassmembers class com.example.R$raw {
    public static <fields>;
}
