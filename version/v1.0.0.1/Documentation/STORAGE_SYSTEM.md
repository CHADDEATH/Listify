# Storage & Playlist Architecture

## Zero-Duplication Storage
- Every song stays in its original folder (`Music/`, `Download/`, or user-selected SAF folder).
- **All Music** is a virtual Room query, not a copied folder.
- **Playlists** are pure database pointers (`playlist_songs`: `playlist_id`, `song_id`, `position`, `date_added`). Adding a 50 MB track to 3 playlists consumes 50 MB total.

## Playlist Operations
- **Create:** validates non-empty, max 60 chars, case-insensitive uniqueness; inserts into `playlists`.
- **Rename / Delete:** updates/deletes DB rows only. Original files are **never** touched.
- **Remove song from playlist:** deletes the single `(playlist_id, song_id)` row. Other playlists and the file remain intact.
- **Reorder:** transactional update of `position` indices in `playlist_songs`.
- **Delete original file:** separate explicit action. Queries `getPlaylistsContainingSong(id)`, displays confirmation listing every affected playlist, requests Android 10–15 `MediaStore.createDeleteRequest` if needed, deletes the physical file, and finally deletes the `songs` row (FK CASCADE cleans up all pointers).

## Moved / Renamed / Missing Files
- When a previously indexed file disappears from scan results and fails `openAssetFileDescriptor`, `is_available` becomes `false` — **playlist entries remain intact**.
- During future scans, `MusicScanner` attempts automatic relinking by `(contentHash)` or `(sizeBytes, durationMs ± 1.5s)`.
- Users can also manually click **Locate missing file** to relink via SAF picker.

## Export & Backup
- **Export playlist to folder** (optional, user-triggered): copies tracks to `Music/Listify/Exports/<name>/` using `IS_PENDING` on API 29+ with partial-file cleanup on failure. Ignored by the scanner.
- **Automatic JSON backup:** writes playlists, favourites, user exclusions, and preferences to internal `filesDir/backups/`, `Download/Listify/Backups/` (MediaStore), and any user-granted SAF backup folder (recommended for reinstall recovery on Android 11–15).
