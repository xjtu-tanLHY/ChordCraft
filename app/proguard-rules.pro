# Keep TuxGuitar plugin implementations loaded via ServiceLoader
-keep class * implements app.tuxguitar.util.plugin.TGPlugin {
    public <init>();
}
-keepclassmembers class * implements app.tuxguitar.util.plugin.TGPlugin {
    <init>();
}

# Keep Gervill SoundFont / MIDI classes
-keep class media.sound.** { *; }
-keep class com.sun.media.sound.** { *; }
