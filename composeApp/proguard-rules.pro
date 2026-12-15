# --- kotlinx.serialization (official R8 rules) -------------------------------
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault

# Keep `Companion` object fields of serializable classes.
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}

# Keep `serializer()` on companion objects of serializable classes.
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep `INSTANCE.serializer()` of serializable objects.
-if @kotlinx.serialization.Serializable class ** {
    public static ** INSTANCE;
}
-keepclassmembers class <1> {
    public static <1> INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}

# --- WorkManager (workers are instantiated reflectively) ---------------------
-keep class * extends androidx.work.ListenableWorker {
    public <init>(...);
}

# --- Glance widget receiver (referenced from the manifest) -------------------
-keep class com.nibble.app.widget.NibbleWidgetReceiver { *; }

# --- PdfBox-Android (references desktop Java/AWT classes absent on Android) ----
-keep class com.tom_roush.** { *; }
-dontwarn com.tom_roush.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn org.apache.**
