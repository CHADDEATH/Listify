# Architecture Overview — Listify

Listify follows a clean layered architecture organized under `com.listify.musicplayer`:

## Layers
1. **UI / Presentation (`ui/`, `navigation/`)**
   - Jetpack Compose screens (`HomeScreen`, `SearchScreen`, `LibraryScreen`, `PlaylistDetailScreen`, `CollectionSongsScreen`, `ListeningStatsScreen`, `FullPlayerScreen`, `SettingsScreen`, `ManageFoldersScreen`, `SkippedFilesScreen`, `FileManagerScreen`, `DuplicateCleanerScreen`).
   - Shared `MainViewModel` exposes immutable `StateFlow` streams derived from Room Flows, `PlayerManager`, and `MusicScanner`.
   - `ListifyTheme` supports Dark (default), Light, and System themes, 5 selectable accent colors, and optional Palette-derived artwork tinting in the Full Player.

2. **Domain (`domain/models/`)**
   - Pure Kotlin enums and data models (`SortOption`, `RepeatModeOption`, `AppThemeMode`, `AccentColorOption`, `PlaybackContext`, `PlaybackContextType`, `ScanProgress`, `LyricLine`, `FolderSummary`, `SearchResults`, `DuplicateGroup`, `ListeningStats`, `ExportResult`, `BackupResult`).

3. **Data (`data/`)**
   - `database/`: `ListifyDatabase` (Room v1, foreign keys enabled via `PRAGMA foreign_keys = ON`, exported schemas, no destructive fallback).
   - `entities/`: 14 Room tables covering all 12 required entities plus `skipped_files` and `search_history`.
   - `dao/`: Coroutine/Flow DAOs (`SongDao`, `ArtistDao`, `AlbumDao`, `PlaylistDao`, `FavouriteDao`, `HistoryDao`, `FolderDao`, `SettingsDao`, `QueueDao`, `LyricsDao`, `UtilityDao`).
   - `scanner/`: `ExclusionRules` (pure Kotlin whitelist/exclusion engine), `FileHasher` (partial SHA-256), `AudioMetadataReader` (`MediaMetadataRetriever`), `MusicScanner` (MediaStore whitelist + SAF recursive tree traversal + moved-file relinker).
   - `storage/`: `ArtworkCacheManager`, `BackupManager`, `PlaylistExporter`, `FileManagerOps` (with Android 10–15 `RecoverableSecurityException` / `createDeleteRequest` / `createWriteRequest` support), `LyricsParser`, `M3uManager`.
   - `repository/`: `PlaylistRepository`, `SearchRepository`, `LyricsRepository`.

4. **Playback (`player/`)**
   - `MediaPlaybackService`: `Media3 MediaSessionService` with `ExoPlayer`, `AudioAttributes` (`USAGE_MEDIA`, `AUDIO_CONTENT_TYPE_MUSIC`), automatic audio focus, `setHandleAudioBecomingNoisy(true)`, `WAKE_LOCK`, and monochrome vector notification icon.
   - `PlayerManager`: connects via `MediaController`, syncs UI state every 500 ms while playing, persists queue/position/context to Room, tracks listening time & 30s/50% play-count threshold.
   - `QueueManager`: pure Kotlin context-scoped shuffle, play-next, append, remove, reorder.
   - `SleepTimerManager`: coroutine countdown pausing playback smoothly when finished.

5. **Background Work (`worker/`)**
   - `AutoScanWorker` (6-hour periodic check if enabled in Settings).
   - `AutoBackupWorker` (24-hour periodic JSON backup if enabled in Settings).

6. **DI (`di/AppContainer.kt`)**
   - Simple, zero-reflection constructor injection owned by `ListifyApplication`.
