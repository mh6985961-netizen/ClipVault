# ClipVault Release R8 Configuration
# Uses proguard-android-optimize.txt (R8 full optimization mode) with surgical keep rules only.

# Keep Moshi KSP-generated JsonAdapter classes and their (Moshi) constructors used reflectively by Moshi.adapter(...)
-keepclassmembers class * extends com.squareup.moshi.JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
}
-keep class com.example.**JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
}

# Keep @JsonClass DTO class names so Moshi can resolve <ClassName>JsonAdapter by reflection
-keep,allowobfuscation,allowshrinking @com.squareup.moshi.JsonClass class com.example.**

# Keep Room database implementation classes instantiated reflectively by Room.databaseBuilder(...)
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class com.example.data.local.**
-dontwarn androidx.room.paging.**

# Keep AndroidX / Coroutines / Biometric safe platform reflection hooks
-keepclassmembers class * implements androidx.lifecycle.ViewModelProvider$Factory {
    public <init>(...);
}
