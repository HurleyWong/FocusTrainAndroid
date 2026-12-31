# R8 size & runtime optimization rules for FocusTrain
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Strip coroutine debug stack-trace machinery in release/preview builds
-assumenosideeffects class kotlinx.coroutines.DebugKt {
    public static boolean getDEBUG() return false;
    public static boolean getASSERTIONS_ENABLED() return false;
    public static boolean getRECOVER_STACK_TRACES() return false;
}
