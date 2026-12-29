package com.listify.musicplayer.data.scanner

import com.listify.musicplayer.util.Constants
import java.util.Locale

/**
 * Core whitelist + exclusion rule engine enforced INSIDE the scanner.
 * Pure Kotlin so it is 100% unit-testable without Android dependencies.
 *
 * Design principle:
 * 1. An excluded folder (or any subfolder inside it) is NEVER traversed.
 * 2. A supported audio extension (e.g. .opus, .mp3, .m4a) NEVER overrides an exclusion rule.
 * 3. Listify/Exports/ and Listify/Backups/ are ALWAYS excluded.
 */
object ExclusionRules {

    data class DefaultExclusion(
        val key: String,
        val displayName: String,
        val description: String
    )

    val DEFAULT_SYSTEM_EXCLUSIONS = listOf(
        DefaultExclusion("whatsapp", "WhatsApp", "Legacy and Android/media WhatsApp audio & voice notes"),
        DefaultExclusion("whatsapp business", "WhatsApp Business", "Legacy and Android/media WhatsApp Business audio & voice notes"),
        DefaultExclusion("telegram", "Telegram", "Telegram voice messages and cached audio"),
        DefaultExclusion("voice recorder", "Voice Recorder", "Device voice memos and recordings"),
        DefaultExclusion("call recordings", "Call Recordings", "Recorded phone calls across OEM paths"),
        DefaultExclusion("screen recordings", "Screen Recordings", "Screen capture audio/video folders"),
        DefaultExclusion("notifications", "Notifications", "System notification sounds"),
        DefaultExclusion("ringtones", "Ringtones", "System and custom ringtones"),
        DefaultExclusion("alarms", "Alarms", "Alarm tones"),
        DefaultExclusion("listify/exports", "Listify Exports", "Exported playlist copies (prevents duplicates)"),
        DefaultExclusion("listify/backups", "Listify Backups", "JSON backup metadata folder")
    )

    /** Path segment names (lowercased) that are ALWAYS excluded when encountered as a directory or path segment. */
    private val EXCLUDED_EXACT_SEGMENTS = setOf(
        // WhatsApp & Business
        "whatsapp",
        "whatsapp business",
        "whatsapp audio",
        "whatsapp voice notes",
        "whatsapp animated gifs",
        "whatsapp video",
        "whatsapp stickers",
        "com.whatsapp",
        "com.whatsapp.w4b",
        // Telegram
        "telegram",
        "telegram audio",
        "telegram voice",
        "telegram video",
        "telegram documents",
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.thunderdog.challegram",
        // Voice & Sound Recorders (including Tecno / Transsion / HiOS, Xiaomi, Samsung, Oppo, Vivo)
        "voice recorder",
        "voicerecorder",
        "voice_recorder",
        "voice notes",
        "voicenotes",
        "voice_notes",
        "sound recorder",
        "soundrecorder",
        "sound_recorder",
        "smartrecorder",
        "transsionrecorder",
        "transsion recorder",
        "my recordings",
        "easyvoicerecorder",
        "recorder",
        "recordings",
        // Call Recordings
        "call recordings",
        "callrecordings",
        "call_recordings",
        "call recording",
        "callrecording",
        "call_recording",
        "callrecords",
        "callrecord",
        "call recorder",
        "callrecorder",
        "call_recorder",
        "phonerecord",
        "phone_record",
        "cube call recorder",
        "acr",
        // Screen Recordings
        "screen recordings",
        "screenrecordings",
        "screen_recordings",
        "screen recording",
        "screenrecorder",
        "screen_recorder",
        "screen capture",
        "screencapture",
        // System audio directories
        "notifications",
        "ringtones",
        "alarms",
        "ui",
        // Hidden / Trash / Temp
        ".trash",
        ".trashed",
        ".thumbnails",
        ".nomedia_cache",
        "cache"
    )

    /** Lowercased substring patterns checked against normalized path. */
    private val EXCLUDED_PATH_SUBSTRINGS = listOf(
        "android/media/com.whatsapp",
        "android/media/com.whatsapp.w4b",
        "android/media/org.telegram",
        "whatsapp/media/whatsapp voice notes",
        "whatsapp/media/whatsapp audio",
        "whatsapp business/media/whatsapp business voice notes",
        "whatsapp business/media/whatsapp business audio",
        "telegram/telegram audio",
        "telegram/telegram voice",
        "listify/exports",
        "listify/backups",
        "miui/sound_recorder",
        "recordings/call",
        "recordings/voice",
        "recordings/screen",
        "music/call",
        "music/recordings",
        "music/voice recorder",
        "music/whatsapp",
        "music/telegram",
        "download/whatsapp",
        "download/telegram",
        "download/call"
    )

    /** Filename prefixes commonly used by WhatsApp voice notes / recordings. */
    private val EXCLUDED_FILENAME_PREFIXES = listOf(
        "ptt-", // WhatsApp push-to-talk voice notes (e.g. PTT-20260101-WA0001.opus)
        "aud-"  // WhatsApp forwarded audio (e.g. AUD-20260101-WA0001.mp3) when combined with -wa
    )

    fun normalizePath(rawPath: String): String {
        return rawPath
            .replace('\\', '/')
            .replace(Regex("/+"), "/")
            .trim()
            .lowercase(Locale.ROOT)
    }

    /**
     * Checks whether a single directory name or full path must be excluded and NEVER traversed.
     */
    fun isExcludedPath(
        pathOrUri: String,
        userExcludedPaths: Set<String> = emptySet()
    ): Boolean {
        val decoded = safeDecode(pathOrUri)
        val norm = normalizePath(decoded)
        if (norm.isBlank()) return true

        // 1. Check exact normalized path substrings for system exclusions
        for (sub in EXCLUDED_PATH_SUBSTRINGS) {
            if (norm.contains(sub)) return true
        }

        // 2. Check individual path segments (also handles SAF document IDs split by ':' or '/')
        val segments = norm.split('/', ':').filter { it.isNotBlank() }
        for (seg in segments) {
            if (seg in EXCLUDED_EXACT_SEGMENTS) return true
            if (seg.startsWith(".trash")) return true
            if (seg.contains("whatsapp")) return true
            if (seg.contains("telegram")) return true
            if (seg.contains("callrecord") || seg.contains("call record") || seg.contains("call_record")) return true
            if (seg.contains("voicerecord") || seg.contains("voice record") || seg.contains("voice_record")) return true
            if (seg.contains("soundrecord") || seg.contains("sound record") || seg.contains("sound_record")) return true
            if (seg.contains("screenrecord") || seg.contains("screen record") || seg.contains("screen_record")) return true
        }

        // 3. Check user-excluded folders
        for (excluded in userExcludedPaths) {
            val normEx = normalizePath(safeDecode(excluded)).trimEnd('/')
            if (normEx.isNotBlank()) {
                if (norm == normEx || norm.startsWith("$normEx/") || norm.contains("/$normEx/") || norm.contains(normEx)) {
                    return true
                }
            }
        }

        return false
    }

    /**
     * Checks whether a specific candidate file (path + display name) should be blocked.
     */
    fun isExcludedFile(
        pathOrUri: String,
        displayName: String,
        userExcludedPaths: Set<String> = emptySet()
    ): Boolean {
        if (isExcludedPath(pathOrUri, userExcludedPaths)) return true

        val lowerName = displayName.lowercase(Locale.ROOT).trim()
        // WhatsApp voice-note naming convention safeguard (even if manually moved into Music/!)
        if (lowerName.startsWith("ptt-") && lowerName.contains("-wa")) return true
        if (lowerName.startsWith("aud-") && lowerName.contains("-wa")) return true
        if (EXCLUDED_FILENAME_PREFIXES.any { lowerName.startsWith(it) && lowerName.matches(Regex("^(ptt|aud)-\\d{8}-wa\\d+.*")) }) {
            return true
        }
        return false
    }

    /**
     * Validates whether a relative MediaStore path falls inside an explicitly allowed whitelist folder.
     */
    fun isInAllowedMediaStoreFolder(
        relativePath: String,
        scanDownloadsEnabled: Boolean
    ): Boolean {
        val norm = normalizePath(relativePath).trimEnd('/') + "/"
        if (isExcludedPath(norm)) return false

        val inMusic = norm == "music/" || norm.startsWith("music/")
        val inDownload = norm == "download/" || norm.startsWith("download/") ||
            norm == "downloads/" || norm.startsWith("downloads/")

        return inMusic || (scanDownloadsEnabled && inDownload)
    }

    /**
     * Checks if a filename extension is allowed for automatic library scanning.
     * Video files (.mp4, .mkv, etc.) are strictly rejected during auto-scan.
     */
    fun isSupportedAudioFormat(fileName: String, allowManualMp4: Boolean = false): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext.isBlank()) return false
        if (allowManualMp4) {
            return ext in Constants.MANUAL_IMPORT_ALLOWED_EXTENSIONS
        }
        if (ext in Constants.BLOCKED_VIDEO_EXTENSIONS) return false
        return ext in Constants.SUPPORTED_AUDIO_EXTENSIONS
    }

    fun getFileExtension(fileName: String): String {
        return fileName.substringAfterLast('.', "").uppercase(Locale.ROOT)
    }

    private fun safeDecode(input: String): String {
        return try {
            java.net.URLDecoder.decode(input, "UTF-8")
        } catch (_: Exception) {
            input
        }
    }
}
