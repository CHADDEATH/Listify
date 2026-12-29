package com.listify.musicplayer

import com.listify.musicplayer.data.scanner.ExclusionRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExclusionRulesTest {

    @Test
    fun blocksLegacyAndScopedWhatsAppPaths() {
        val paths = listOf(
            "/storage/emulated/0/WhatsApp/Media/WhatsApp Voice Notes/202601/PTT-20260101-WA0001.opus",
            "/storage/emulated/0/WhatsApp/Media/WhatsApp Audio/AUD-20260101-WA0002.mp3",
            "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes/202605/PTT-20260512-WA0019.opus",
            "/storage/emulated/0/Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Business Audio/song.mp3",
            "content://com.android.externalstorage.documents/tree/primary%3AAndroid%2Fmedia%2Fcom.whatsapp%2FWhatsApp"
        )
        paths.forEach { p ->
            assertTrue("Expected WhatsApp path to be excluded: $p", ExclusionRules.isExcludedPath(p))
        }
    }

    @Test
    fun blocksWhatsAppVoiceNoteFileEvenInsideMusicFolder() {
        assertTrue(
            ExclusionRules.isExcludedFile(
                pathOrUri = "Music/Imported/PTT-20260405-WA0042.opus",
                displayName = "PTT-20260405-WA0042.opus"
            )
        )
        assertTrue(
            ExclusionRules.isExcludedFile(
                pathOrUri = "Music/AUD-20260405-WA0011.mp3",
                displayName = "AUD-20260405-WA0011.mp3"
            )
        )
    }

    @Test
    fun blocksTelegramRecordersCallsScreenAndSystemFolders() {
        val blocked = listOf(
            "/storage/emulated/0/Telegram/Telegram Voice/msg.ogg",
            "/storage/emulated/0/Android/media/org.telegram.messenger/Telegram/Telegram Audio/clip.mp3",
            "/storage/emulated/0/Voice Recorder/memo1.m4a",
            "/storage/emulated/0/Recordings/Call Recordings/call_01.amr",
            "/storage/emulated/0/PhoneRecord/2026_01.mp3",
            "/storage/emulated/0/TranssionRecorder/recording.m4a",
            "/storage/emulated/0/MIUI/sound_recorder/call_rec/foo.mp3",
            "/storage/emulated/0/Movies/Screen Recordings/clip.mp3",
            "/storage/emulated/0/Notifications/ping.ogg",
            "/storage/emulated/0/Ringtones/classic.mp3",
            "/storage/emulated/0/Alarms/morning.flac"
        )
        blocked.forEach { p ->
            assertTrue("Expected excluded: $p", ExclusionRules.isExcludedPath(p))
        }
    }

    @Test
    fun blocksListifyExportsAndBackupsFolders() {
        assertTrue(ExclusionRules.isExcludedPath("Music/Listify/Exports/Roadtrip/song.mp3"))
        assertTrue(ExclusionRules.isExcludedPath("Music/Listify/Backups/listify_backup_latest.json"))
        assertFalse(ExclusionRules.isInAllowedMediaStoreFolder("Music/Listify/Exports/Gym/", scanDownloadsEnabled = true))
        assertFalse(ExclusionRules.isInAllowedMediaStoreFolder("Music/Listify/Backups/", scanDownloadsEnabled = true))
    }

    @Test
    fun allowsPermittedMusicAndOptionalDownloads() {
        assertTrue(ExclusionRules.isInAllowedMediaStoreFolder("Music/", scanDownloadsEnabled = false))
        assertTrue(ExclusionRules.isInAllowedMediaStoreFolder("Music/Rock/Classic/", scanDownloadsEnabled = false))
        assertFalse(ExclusionRules.isInAllowedMediaStoreFolder("Download/", scanDownloadsEnabled = false))
        assertTrue(ExclusionRules.isInAllowedMediaStoreFolder("Download/", scanDownloadsEnabled = true))
        assertFalse(ExclusionRules.isInAllowedMediaStoreFolder("DCIM/Camera/", scanDownloadsEnabled = true))
        assertFalse(ExclusionRules.isInAllowedMediaStoreFolder("WhatsApp/Media/", scanDownloadsEnabled = true))
    }

    @Test
    fun enforcesUserExcludedFolders() {
        val userEx = setOf("podcasts/temp", "my private memos")
        assertTrue(ExclusionRules.isExcludedPath("Music/Podcasts/Temp/episode1.mp3", userEx))
        assertTrue(ExclusionRules.isExcludedPath("Music/My Private Memos/note.m4a", userEx))
        assertFalse(ExclusionRules.isExcludedPath("Music/Favorites/track.flac", userEx))
    }

    @Test
    fun enforcesAudioFormatWhitelistAndBlocksVideoOnAutoScan() {
        val allowed = listOf("a.mp3", "b.M4A", "c.aac", "d.flac", "e.wav", "f.ogg", "g.opus")
        allowed.forEach { assertTrue("Expected allowed: $it", ExclusionRules.isSupportedAudioFormat(it)) }

        val blocked = listOf("movie.mp4", "clip.mkv", "video.avi", "rec.3gp", "doc.pdf", "note.txt")
        blocked.forEach { assertFalse("Expected blocked: $it", ExclusionRules.isSupportedAudioFormat(it)) }

        // Explicit manual import permits mp4 audio
        assertTrue(ExclusionRules.isSupportedAudioFormat("concert.mp4", allowManualMp4 = true))
        assertFalse(ExclusionRules.isSupportedAudioFormat("movie.mkv", allowManualMp4 = true))
    }
}
