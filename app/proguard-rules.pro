# Keep Room's generated database implementation.
-keep class * extends androidx.room.RoomDatabase { *; }

# ML Kit discovers registrars by manifest name and calls their no-arg constructors.
-keep class com.google.mlkit.** implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
}
-dontwarn com.google.mlkit.**
