# ML Kit finds its parts by reflection. Its own rule keeps the classes, but since Android Gradle Plugin 9 that no longer
# keeps their constructors, and without them receipt scanning can't start.
-keepclassmembers class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
