# Listify ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.listify.musicplayer.data.storage.BackupPayload { *; }
-keep class com.listify.musicplayer.data.storage.BackupPlaylist { *; }
-keep class com.listify.musicplayer.data.storage.BackupSongRef { *; }
-keep class com.listify.musicplayer.data.storage.BackupFolder { *; }
-keep class com.listify.musicplayer.data.storage.BackupSettings { *; }
-keep class com.listify.musicplayer.data.entities.** { *; }
-dontwarn androidx.media3.**
