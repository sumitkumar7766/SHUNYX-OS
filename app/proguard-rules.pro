# SHUNYX OS ProGuard / R8 Rules
-dontwarn java.lang.invoke.StringConcatFactory

# Preserve enum values()/valueOf() used by DataStore and SecurityEvent deserialization
-keepclassmembers class * extends java.lang.Enum {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve coroutine & generic signature metadata
-keepattributes Signature,InnerClasses,EnclosingMethod
