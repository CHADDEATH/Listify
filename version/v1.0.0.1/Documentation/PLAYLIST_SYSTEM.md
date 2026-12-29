# Playlist System Reference

See also [STORAGE_SYSTEM.md](STORAGE_SYSTEM.md) and [DATABASE.md](DATABASE.md).

## Supported Operations
- Create playlist (validates blank / >60 chars / duplicate names case-insensitively).
- Rename playlist (duplicate-safe).
- Delete playlist (confirmation dialog; DB-only, audio files untouched).
- Add single song or multi-selected batch of songs.
- Remove song pointer (keeps file and other playlists intact).
- Reorder tracks up/down inside playlist detail view.
- Play / Shuffle inside playlist context (scoped shuffle keeps queue within the playlist).
- Export playlist audio copies to `Music/Listify/Exports/<name>/`.
- Export / Import `.m3u` playlist files via SAF.
- Save active playback queue as a new playlist.
- Virtual Smart Playlists: **Most Played**, **Never Played**, **Added This Month**.
