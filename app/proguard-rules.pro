# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Gson
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.soiltester.data.model.** { *; }
-keep class com.google.gson.** { *; }

# osmdroid
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# USB Serial
-keep class com.hoho.android.usbserial.** { *; }

# Coroutines
-dontwarn kotlinx.coroutines.**

# Play Services Location
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**

# Compose — keep default stability
-dontwarn androidx.compose.**
