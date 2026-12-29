# Database Schema — Listify (Room v1)

Database file: `listify_database.db`
Foreign keys: **Enabled** (`PRAGMA foreign_keys = ON;` on open).
Migrations: Explicit `ALL_MIGRATIONS` array — `fallbackToDestructiveMigration()` is **never** used.
Schema export: `Listify/app/schemas/`.

## Entities

### 1. `songs` (`SongEntity`)
| Column | Type | Notes |
|---|---|---|
| `id` | INTEGER PK (auto) | Internal song ID |
| `original_uri` | TEXT UNIQUE | Content URI / SAF URI |
| `file_path` | TEXT | Display/legacy path |
| `display_name` | TEXT | Filename with extension |
| `title`, `artist`, `album` | TEXT | Metadata (indexed: `artist`, `album`) |
| `artist_id`, `album_id` | INTEGER | Reserved ID links |
| `duration_ms`, `size_bytes` | INTEGER | Track length & size |
| `mime_type`, `format` | TEXT | e.g. `audio/mpeg`, `MP3` |
| `artwork_uri` | TEXT NULL | Cached extracted cover URI |
| `folder_path` | TEXT | Indexed relative/display folder |
| `date_added`, `date_modified` | INTEGER | Epoch millis |
| `content_hash` | TEXT | Indexed partial SHA-256 fingerprint |
| `is_available` | INTEGER (bool) | `false` if externally moved/deleted (playlist pointers preserved!) |
| `play_count`, `last_played_at`, `total_listen_ms` | INTEGER | Listening history stats |
| `is_manual_import` | INTEGER (bool) | `true` for user-imported single files |
| `track_number`, `year` | INTEGER | Optional tag fields |

### 2. `artists` (`ArtistEntity`)
`id` (PK), `name` (UNIQUE), `song_count`, `album_count`.

### 3. `albums` (`AlbumEntity`)
`id` (PK), `name`, `artist_name` (composite UNIQUE), `artwork_uri`, `song_count`, `year`.

### 4. `playlists` (`PlaylistEntity`)
`id` (PK), `name` (UNIQUE), `created_at`, `updated_at`, `artwork_uri`, `description`.

### 5. `playlist_songs` (`PlaylistSongEntity`) — Pointer Table
**Zero file paths stored here.**
- Composite PK: `(playlist_id, song_id)`
- FK `playlist_id -> playlists.id ON DELETE CASCADE`
- FK `song_id -> songs.id ON DELETE CASCADE`
- Columns: `playlist_id`, `song_id`, `position`, `date_added`

### 6. `favourites` (`FavouriteEntity`)
- `song_id` (PK, FK `-> songs.id ON DELETE CASCADE`), `date_added`

### 7. `listening_history` (`ListeningHistoryEntity`)
- `id` (PK auto), `song_id` (FK `-> songs.id ON DELETE CASCADE`), `played_at`, `listen_duration_ms`, `counted_as_play`

### 8. `scan_folders` (`ScanFolderEntity`)
- `id` (PK auto), `uri_string` (UNIQUE), `display_name`, `relative_path`, `source_type` (`MEDIA_STORE_MUSIC`, `MEDIA_STORE_DOWNLOAD`, `SAF_TREE`), `is_enabled`, `is_permission_revoked`, `last_scan_at`, `song_count`

### 9. `excluded_folders` (`ExcludedFolderEntity`)
- `id` (PK auto), `path_or_uri` (UNIQUE), `display_name`, `is_system_default`, `added_at`

### 10. `user_settings` (`UserSettingsEntity`)
Singleton row (`id = 1`) holding appearance, scanning, playback, session resume (`last_song_id`, `last_position_ms`, `last_context_*`), and backup settings.

### 11. `playback_queue` (`PlaybackQueueEntity`)
- `position` (PK), `song_id` (FK `-> songs.id ON DELETE CASCADE`), `original_index`, `context_type`, `context_id`, `context_name`

### 12. `lyrics` (`LyricsEntity`)
- `song_id` (PK, FK `-> songs.id ON DELETE CASCADE`), `source_type`, `content`, `is_synced`, `source_uri`, `updated_at`

### 13. `skipped_files` (`SkippedFileEntity`) & `search_history` (`SearchHistoryEntity`)
Supporting persistence for user-reviewable skipped scan files and offline search history.
