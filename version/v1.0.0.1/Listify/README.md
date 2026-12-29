# Listify — Complete Offline Android Music Player

> **Your Music. Your Library. Your Rules.**

Listify is a production-quality, 100% offline Android music player and local library manager built with Kotlin, Jetpack Compose, Material 3, Media3 ExoPlayer, and Room. It requires **no internet permission**, no account, no cloud, no ads, and no streaming service.

## Highlights
- **Zero `INTERNET` permission** — verified directly in `AndroidManifest.xml` and built APK manifest.
- **Whitelist-only music scanner** — scans only `Music/`, optional `Download/` (off by default), and user-selected SAF folders. Strictly excludes WhatsApp (legacy & `Android/media/`), WhatsApp Business, Telegram, Voice Recorders (including HiOS/Transsion), Call Recordings, Screen Recordings, Notifications, Ringtones, Alarms, `Music/Listify/Exports/`, and `Music/Listify/Backups/`.
- **Zero file duplication** — playlists hold Room pointer rows (`playlist_songs.song_id`) referencing original files. A 50 MB song in three playlists uses 50 MB.
- **Real Media3 background playback** — `MediaSessionService`, lock-screen & notification controls, audio focus handling, headphone unplug pause, Bluetooth/media buttons, context-scoped shuffle, Repeat Off/All/One, playback speed, gapless transitions, persistent session resume, and background sleep timer.
- **Smart local extras built in** — Smart Playlists (Most Played, Never Played, Added This Month), Duplicate Cleaner (content hash), Listening Stats, Drive Mode, Multi-select batch add-to-playlist, M3U import/export, Share song file, Tag editor (DB-only, non-destructive).

## Directory Structure
```
1 Music app/
├── Listify/                  # Android Studio Gradle project (com.listify.musicplayer)
├── Documentation/            # Deep-dive docs (Architecture, DB, Storage, Playlists, Scanner, Build)
├── Build/APK/Listify.apk     # Single signed release APK for installation
├── Build/Debug/              # Debug APK & build/verification logs
├── Screenshots/              # Optional app screenshots
└── Project_Notes/            # Progress log, signing keystore & signing notes
```

## Technology Stack
- **Language:** Kotlin 1.9.23
- **UI:** Jetpack Compose (BOM `2024.05.00`), Material 3, Navigation Compose `2.7.7`, Coil `2.6.0`, Palette KTX `1.0.0`
- **Audio Engine:** Media3 `1.3.1` (`media3-exoplayer`, `media3-session`, `media3-common`)
- **Database:** Room `2.6.1` with KSP `1.9.23-1.0.20`, explicit foreign keys & exported schema
- **Background Tasks:** WorkManager `2.9.0`
- **Serialization:** Gson `2.10.1` (offline JSON backup/restore)
- **SDK:** `minSdk 26`, `targetSdk 35`, `compileSdk 35`

## Permissions
| Permission | API Scope | Purpose |
|---|---|---|
| `READ_MEDIA_AUDIO` | 33+ | Discover audio inside allowed whitelist folders |
| `READ_EXTERNAL_STORAGE` | ≤ 32 | Discover audio on Android 8–12 |
| `WRITE_EXTERNAL_STORAGE` | ≤ 28 | Optional export/backup on Android 8–9 |
| `POST_NOTIFICATIONS` | 33+ | Show media notification & lock-screen controls |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | All / 34+ | Keep music playing when app is minimized or screen is off |
| `WAKE_LOCK` | All | Smooth screen-off local playback |

**No `INTERNET` permission is declared anywhere.**

## Documentation Index
- [ARCHITECTURE.md](../Documentation/ARCHITECTURE.md)
- [DATABASE.md](../Documentation/DATABASE.md)
- [STORAGE_SYSTEM.md](../Documentation/STORAGE_SYSTEM.md)
- [PLAYLIST_SYSTEM.md](../Documentation/PLAYLIST_SYSTEM.md)
- [MUSIC_SCANNER.md](../Documentation/MUSIC_SCANNER.md)
- [BUILD_INSTRUCTIONS.md](../Documentation/BUILD_INSTRUCTIONS.md)

## Known Limitations & Honest Notes
- **Android 11+ Scoped Storage Backups:** Automatic backup writes to `filesDir/backups/` and `Download/Listify/Backups/` (MediaStore). For guaranteed one-tap restore after uninstalling/reinstalling, grant a SAF backup folder in *Settings → Storage & Backups → Set Backup Folder*.
- **Tecno Camon 40 Pro / HiOS:** Dynamic Port rendering is controlled by OEM system policy. Listify uses standard Media3 `MediaSession` metadata and notifications; users should set Listify's battery mode to *Unrestricted* and lock it in Recents if HiOS aggressively kills background apps.
- **Equalizer:** Intentionally excluded from v1.0.0 as specified.
- **Home-Screen Widget & 30-Day Recycle Bin:** Deferred from v1.0.0 core build (see Future Work).
- **MP4 Audio:** Excluded during automatic scanning to avoid importing videos; importable explicitly via *Settings → Manual File Import*.

## Future Work
- AppWidgetProvider home-screen playback widget.
- 30-day soft-delete recycle bin inside app-managed staging directory.
- Direct ID3/Vorbis tag writing into physical audio files (currently metadata edits are safe, non-destructive DB overrides).
- Instrumented Espresso/Compose UI tests on a physical Android device or emulator.
