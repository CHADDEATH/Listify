# Music Scanner & WhatsApp Exclusion System

## Core Guarantee
Listify **never** performs an unrestricted MediaStore query or full-device filesystem walk.

## Allowed Sources (Whitelist)
1. `Internal Storage/Music/` (enabled by default).
2. `Download/` (disabled by default; user toggle in *Manage Scan Folders*).
3. User-selected folders via Android Storage Access Framework (`OpenDocumentTree`) with persisted URI permissions.
4. Manual single-file import (supports skipped short clips and MP4 audio tracks).

## Always Excluded (Never Traversed)
Enforced inside `ExclusionRules` during **both** MediaStore filtering and recursive SAF traversal:
- **WhatsApp & WhatsApp Business** (both legacy `WhatsApp/` and `Android/media/com.whatsapp*`, plus `PTT-YYYYMMDD-WAxxxx.*` / `AUD-YYYYMMDD-WAxxxx.*` filename safeguards even if moved into `Music/`).
- **Telegram** (`Telegram Audio`, `Telegram Voice`, `org.telegram.messenger*`).
- **Voice / Sound Recorders** (`Voice Recorder`, `SoundRecorder`, `TranssionRecorder`, `SmartRecorder`, `MIUI/sound_recorder`, `Recordings`).
- **Call Recordings** (`Call Recordings`, `CallRecords`, `PhoneRecord`, `ACR`, etc.).
- **Screen Recordings** (`Screen Recordings`, `ScreenRecorder`, `Screen Capture`).
- **System Audio** (`Notifications`, `Ringtones`, `Alarms`, `UI`).
- **Hidden / Temp** (`.trash`, `.trashed`, `.thumbnails`).
- **Listify Internal Output** (`Music/Listify/Exports/` and `Music/Listify/Backups/`).
- **Any user-excluded folder** saved in `excluded_folders`.

A supported extension (`.mp3`, `.m4a`, `.opus`, etc.) **never** overrides an exclusion rule.

## Formats & Minimum Length
- Auto-scan allowlist: `mp3`, `m4a`, `aac`, `flac`, `wav`, `ogg`, `opus`, `alac`, `aiff`, `aif`.
- Video formats (`mp4`, `mkv`, `avi`, `mov`, `3gp`, `webm`, etc.) are rejected during auto-scan. `mp4` audio is allowed only through explicit manual import.
- Clips shorter than 30 seconds (configurable: Off / 15s / 30s / 60s) are skipped and logged to `skipped_files` so the user can manually add any track.

## Revoked Permissions
Before scanning any SAF tree, `hasPersistedReadPermission()` checks active URI grants. If revoked, `is_permission_revoked = true` is saved and a warning is surfaced in *Manage Scan Folders* — never a crash.
