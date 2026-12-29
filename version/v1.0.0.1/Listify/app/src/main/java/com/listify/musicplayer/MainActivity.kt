package com.listify.musicplayer

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.listify.musicplayer.data.entities.PlaylistEntity
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.domain.models.AccentColorOption
import com.listify.musicplayer.domain.models.AppThemeMode
import com.listify.musicplayer.domain.models.PlaybackContextType
import com.listify.musicplayer.domain.models.SmartPlaylistType
import com.listify.musicplayer.navigation.ListifyRoutes
import com.listify.musicplayer.player.MediaPlaybackService
import com.listify.musicplayer.ui.MainViewModel
import com.listify.musicplayer.ui.components.AddToPlaylistSheet
import com.listify.musicplayer.ui.components.BottomNavTab
import com.listify.musicplayer.ui.components.ConfirmDeleteOriginalDialog
import com.listify.musicplayer.ui.components.CreateOrRenamePlaylistDialog
import com.listify.musicplayer.ui.components.EditTagsDialog
import com.listify.musicplayer.ui.components.FloatingBottomNavigation
import com.listify.musicplayer.ui.components.SongInfoDialog
import com.listify.musicplayer.ui.components.SongMoreMenuSheet
import com.listify.musicplayer.ui.home.HomeScreen
import com.listify.musicplayer.ui.library.LibraryScreen
import com.listify.musicplayer.ui.library.LibraryTab
import com.listify.musicplayer.ui.player.FullPlayerScreen
import com.listify.musicplayer.ui.playlists.CollectionSongsScreen
import com.listify.musicplayer.ui.playlists.ListeningStatsScreen
import com.listify.musicplayer.ui.playlists.PlaylistDetailScreen
import com.listify.musicplayer.ui.search.SearchScreen
import com.listify.musicplayer.ui.settings.DuplicateCleanerScreen
import com.listify.musicplayer.ui.settings.FileManagerScreen
import com.listify.musicplayer.ui.settings.ManageFoldersScreen
import com.listify.musicplayer.ui.settings.SettingsScreen
import com.listify.musicplayer.ui.settings.SkippedFilesScreen
import com.listify.musicplayer.ui.theme.ListifyTheme
import com.listify.musicplayer.util.PermissionUtils
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val openPlayerSignal = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(MediaPlaybackService.EXTRA_OPEN_PLAYER, false) == true) {
            openPlayerSignal.value = true
        }

        setContent {
            ListifyRootApp(
                viewModel = viewModel,
                openPlayerFromIntent = openPlayerSignal.value,
                onConsumedPlayerIntent = { openPlayerSignal.value = false }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(MediaPlaybackService.EXTRA_OPEN_PLAYER, false)) {
            openPlayerSignal.value = true
        }
    }
}

@Composable
private fun ListifyRootApp(
    viewModel: MainViewModel,
    openPlayerFromIntent: Boolean,
    onConsumedPlayerIntent: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val scanProgress by viewModel.scanProgress.collectAsState()
    val allSongs by viewModel.sortedAllSongs.collectAsState()
    val rawAllSongs by viewModel.allSongs.collectAsState()
    val currentRotation by viewModel.currentRotation.collectAsState()
    val recentlyAdded by viewModel.recentlyAdded.collectAsState()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsState()
    val favourites by viewModel.favourites.collectAsState()
    val favouriteIds by viewModel.favouriteIds.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val albums by viewModel.albums.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val searchHistory by viewModel.searchHistory.collectAsState()
    val scanFolders by viewModel.scanFolders.collectAsState()
    val excludedFolders by viewModel.excludedFolders.collectAsState()
    val skippedFiles by viewModel.skippedFiles.collectAsState()
    val totalLibrarySize by viewModel.totalLibrarySize.collectAsState()
    val artworkCacheSize by viewModel.artworkCacheSize.collectAsState()
    val missingSongs by viewModel.missingSongs.collectAsState()
    val duplicates by viewModel.duplicateGroups.collectAsState()
    val stats by viewModel.listeningStats.collectAsState()
    val exportProgress by viewModel.exportProgress.collectAsState()
    val lyrics by viewModel.lyrics.collectAsState()
    val dynamicArtColor by viewModel.dynamicArtworkColor.collectAsState()
    val pendingFileIntent by viewModel.pendingFileIntent.collectAsState()

    var libraryInitialTab by remember { mutableStateOf(LibraryTab.ALL_MUSIC) }

    // Global modal/dialog state
    var menuSong by remember { mutableStateOf<SongEntity?>(null) }
    var menuPlaylistContextId by remember { mutableStateOf<Long?>(null) }
    var addToPlaylistSongIds by remember { mutableStateOf<List<Long>?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var deleteConfirmSong by remember { mutableStateOf<SongEntity?>(null) }
    var deleteAffectedPlaylists by remember { mutableStateOf<List<PlaylistEntity>>(emptyList()) }
    var infoSong by remember { mutableStateOf<SongEntity?>(null) }
    var infoPlaylists by remember { mutableStateOf<List<PlaylistEntity>>(emptyList()) }
    var editTagsSong by remember { mutableStateOf<SongEntity?>(null) }
    var relinkTargetSong by remember { mutableStateOf<SongEntity?>(null) }
    var pendingM3uExport by remember { mutableStateOf<Pair<Long, String>?>(null) }

    // Activity Result Launchers
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val audioGranted = result[PermissionUtils.audioReadPermission()] == true ||
            PermissionUtils.hasAudioPermission(context)
        if (audioGranted) {
            viewModel.scanLibrary()
        } else {
            viewModel.emitMessage("Audio permission denied. You can still pick folders manually with SAF.")
        }
    }

    val addScanFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.addSafScanFolder(uri)
    }

    val backupFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setBackupSafFolder(uri)
    }

    val manualImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.manualImportAudioFile(uri)
    }

    val relinkFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = relinkTargetSong
        relinkTargetSong = null
        if (uri != null && target != null) {
            viewModel.relinkMissingSong(target, uri)
        }
    }

    val lyricsPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importLyricsForCurrentSong(uri)
    }

    val restoreFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.restoreBackupFromUri(uri)
    }

    val importM3uLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importM3uPlaylist(uri)
    }

    val exportM3uLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        val target = pendingM3uExport
        pendingM3uExport = null
        if (uri != null && target != null) {
            viewModel.exportPlaylistM3u(target.first, target.second, uri)
        }
    }

    val fileIntentSenderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        val pending = pendingFileIntent
        viewModel.clearPendingFileIntent()
        if (res.resultCode == Activity.RESULT_OK && pending != null) {
            if (pending.actionType == "DELETE") {
                viewModel.finalizeDeletedSong(pending.song)
            } else if (pending.actionType == "RENAME") {
                viewModel.renameOriginalFile(pending.song, pending.renameTarget)
            }
        }
    }

    LaunchedEffect(pendingFileIntent) {
        pendingFileIntent?.let { p ->
            fileIntentSenderLauncher.launch(IntentSenderRequest.Builder(p.intentSender).build())
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(openPlayerFromIntent) {
        if (openPlayerFromIntent && playbackState.currentSong != null) {
            navController.navigate(ListifyRoutes.PLAYER) { launchSingleTop = true }
            onConsumedPlayerIntent()
        }
    }

    val triggerScanWithPermission: () -> Unit = {
        val perms = mutableListOf<String>()
        if (!PermissionUtils.hasAudioPermission(context)) {
            perms.add(PermissionUtils.audioReadPermission())
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !PermissionUtils.hasNotificationPermission(context)) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (perms.isEmpty()) {
            viewModel.scanLibrary()
        } else {
            permissionLauncher.launch(perms.toTypedArray())
        }
    }

    val openDeleteConfirm: (SongEntity) -> Unit = { song ->
        scope.launch {
            deleteAffectedPlaylists = viewModel.getPlaylistsContainingSong(song.id)
            deleteConfirmSong = song
        }
    }

    val openSongInfo: (SongEntity) -> Unit = { song ->
        scope.launch {
            infoPlaylists = viewModel.getPlaylistsContainingSong(song.id)
            infoSong = song
        }
    }

    // Theme resolution
    val themeMode = runCatching { AppThemeMode.valueOf(settings.themeMode) }.getOrDefault(AppThemeMode.DARK)
    val accentOption = AccentColorOption.fromKey(settings.accentColorKey)

    ListifyTheme(
        themeMode = themeMode,
        accentOption = accentOption,
        dynamicArtworkColor = null
    ) {
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: ListifyRoutes.HOME
        val showChrome = currentRoute != ListifyRoutes.PLAYER
        val bottomPadding = if (playbackState.currentSong != null) 168.dp else 96.dp

        Scaffold(
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (showChrome) bottomPadding else 16.dp)
                )
            }
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = ListifyRoutes.HOME,
                    enterTransition = {
                        slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(260))
                    },
                    exitTransition = {
                        slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(260))
                    },
                    popEnterTransition = {
                        slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(260))
                    },
                    popExitTransition = {
                        slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(260))
                    }
                ) {
                    composable(ListifyRoutes.HOME) {
                        HomeScreen(
                            allSongs = rawAllSongs,
                            currentRotation = currentRotation,
                            recentlyAdded = recentlyAdded,
                            recentlyPlayed = recentlyPlayed,
                            favourites = favourites,
                            favouriteIds = favouriteIds,
                            playlists = playlists,
                            playbackState = playbackState,
                            scanProgress = scanProgress,
                            onScanClick = triggerScanWithPermission,
                            onAddFolderClick = { addScanFolderLauncher.launch(null) },
                            onSettingsClick = {
                                navController.navigate(ListifyRoutes.SETTINGS) { launchSingleTop = true }
                            },
                            onSeeAllMusic = {
                                libraryInitialTab = LibraryTab.ALL_MUSIC
                                navController.navigate(ListifyRoutes.LIBRARY) { launchSingleTop = true }
                            },
                            onSeeAllFavourites = {
                                libraryInitialTab = LibraryTab.FAVOURITES
                                navController.navigate(ListifyRoutes.LIBRARY) { launchSingleTop = true }
                            },
                            onSeeAllPlaylists = {
                                libraryInitialTab = LibraryTab.PLAYLISTS
                                navController.navigate(ListifyRoutes.LIBRARY) { launchSingleTop = true }
                            },
                            onPlaySong = { list, idx, type, id, name, shuffle ->
                                viewModel.playSongs(list, idx, type, id, name, shuffle)
                            },
                            onSongMoreClick = { s ->
                                menuPlaylistContextId = null
                                menuSong = s
                            },
                            onPlaylistClick = { id ->
                                navController.navigate(ListifyRoutes.playlistDetail(id))
                            },
                            contentBottomPadding = bottomPadding
                        )
                    }

                    composable(ListifyRoutes.SEARCH) {
                        SearchScreen(
                            query = searchQuery,
                            results = searchResults,
                            history = searchHistory,
                            favouriteIds = favouriteIds,
                            playbackState = playbackState,
                            onQueryChange = viewModel::updateSearchQuery,
                            onCommitHistory = viewModel::commitSearchHistory,
                            onRemoveHistory = viewModel::removeSearchHistory,
                            onClearHistory = viewModel::clearSearchHistory,
                            onPlaySong = { list, idx, type, id, name ->
                                viewModel.playSongs(list, idx, type, id, name, false)
                            },
                            onSongMoreClick = { s ->
                                menuPlaylistContextId = null
                                menuSong = s
                            },
                            onArtistClick = { name -> navController.navigate(ListifyRoutes.artistDetail(name)) },
                            onAlbumClick = { name -> navController.navigate(ListifyRoutes.albumDetail(name)) },
                            onPlaylistClick = { id -> navController.navigate(ListifyRoutes.playlistDetail(id)) },
                            onFolderClick = { path -> navController.navigate(ListifyRoutes.folderDetail(path)) },
                            contentBottomPadding = bottomPadding
                        )
                    }

                    composable(ListifyRoutes.LIBRARY) {
                        LibraryScreen(
                            allSongs = allSongs,
                            recentlyPlayed = recentlyPlayed,
                            recentlyAdded = recentlyAdded,
                            favourites = favourites,
                            favouriteIds = favouriteIds,
                            playlists = playlists,
                            albums = albums,
                            artists = artists,
                            folders = folders,
                            sortOption = sortOption,
                            playbackState = playbackState,
                            initialTab = libraryInitialTab,
                            onSortChange = viewModel::setSortOption,
                            onCreatePlaylist = { showCreatePlaylistDialog = true },
                            onImportM3u = { importM3uLauncher.launch(arrayOf("*/*")) },
                            onOpenStats = { navController.navigate(ListifyRoutes.STATS) },
                            onOpenSmartPlaylist = { smart ->
                                navController.navigate(ListifyRoutes.smartPlaylist(smart.name))
                            },
                            onPlaySong = { list, idx, type, id, name, shuffle ->
                                viewModel.playSongs(list, idx, type, id, name, shuffle)
                            },
                            onSongMoreClick = { s ->
                                menuPlaylistContextId = null
                                menuSong = s
                            },
                            onBatchAddToPlaylist = { ids -> addToPlaylistSongIds = ids },
                            onPlaylistClick = { id -> navController.navigate(ListifyRoutes.playlistDetail(id)) },
                            onAlbumClick = { name -> navController.navigate(ListifyRoutes.albumDetail(name)) },
                            onArtistClick = { name -> navController.navigate(ListifyRoutes.artistDetail(name)) },
                            onFolderClick = { path -> navController.navigate(ListifyRoutes.folderDetail(path)) },
                            contentBottomPadding = bottomPadding
                        )
                    }

                    composable(ListifyRoutes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            totalLibrarySize = totalLibrarySize,
                            artworkCacheSize = artworkCacheSize,
                            skippedCount = skippedFiles.size,
                            missingCount = missingSongs.size,
                            scanProgress = scanProgress,
                            onSetTheme = viewModel::setThemeMode,
                            onSetAccent = viewModel::setAccentColor,
                            onToggleArtworkColors = { viewModel.updateSettings { copy(useArtworkColors = it) } },
                            onOpenManageFolders = { navController.navigate(ListifyRoutes.MANAGE_FOLDERS) },
                            onOpenSkippedFiles = { navController.navigate(ListifyRoutes.SKIPPED_FILES) },
                            onOpenFileManager = { navController.navigate(ListifyRoutes.FILE_MANAGER) },
                            onOpenDuplicates = {
                                viewModel.loadDuplicates()
                                navController.navigate(ListifyRoutes.DUPLICATES)
                            },
                            onManualImportFile = { manualImportLauncher.launch(arrayOf("audio/*", "video/mp4")) },
                            onRescan = triggerScanWithPermission,
                            onUpdateSettings = viewModel::updateSettings,
                            onClearArtworkCache = viewModel::clearArtworkCache,
                            onBackupNow = viewModel::createBackupNow,
                            onChooseBackupFolder = { backupFolderLauncher.launch(null) },
                            onRestoreLatest = viewModel::restoreLatestBackup,
                            onRestoreFromFile = { restoreFileLauncher.launch(arrayOf("application/json", "*/*")) },
                            contentBottomPadding = bottomPadding
                        )
                    }

                    composable(ListifyRoutes.PLAYER) {
                        val isFav = playbackState.currentSong?.id in favouriteIds
                        FullPlayerScreen(
                            playbackState = playbackState,
                            isFavourite = isFav,
                            dynamicArtworkColor = dynamicArtColor,
                            useArtworkColors = settings.useArtworkColors,
                            lyrics = lyrics,
                            onDismiss = { navController.popBackStack() },
                            onTogglePlayPause = viewModel.playerManager::togglePlayPause,
                            onNext = viewModel.playerManager::next,
                            onPrevious = viewModel.playerManager::previous,
                            onSeekTo = viewModel.playerManager::seekTo,
                            onSeekBy = viewModel.playerManager::seekBy,
                            onToggleShuffle = viewModel.playerManager::toggleShuffle,
                            onCycleRepeat = viewModel.playerManager::cycleRepeatMode,
                            onSetSpeed = viewModel.playerManager::setPlaybackSpeed,
                            onToggleFavourite = viewModel::toggleFavourite,
                            onStartSleepTimer = viewModel.playerManager.sleepTimer::start,
                            onCancelSleepTimer = viewModel.playerManager.sleepTimer::cancel,
                            onSkipToQueueIndex = viewModel.playerManager::skipToQueueIndex,
                            onMoveQueueItem = viewModel.playerManager::reorderQueue,
                            onRemoveQueueItem = viewModel.playerManager::removeFromQueue,
                            onClearQueue = viewModel.playerManager::clearQueue,
                            onSaveQueueAsPlaylist = viewModel::saveQueueAsPlaylist,
                            onPickLyricsFile = { lyricsPickerLauncher.launch(arrayOf("text/*", "*/*")) },
                            onClearLyrics = viewModel::clearLyricsForCurrentSong,
                            onShareSong = viewModel::shareSong
                        )
                    }

                    composable(
                        route = ListifyRoutes.PLAYLIST_DETAIL,
                        arguments = listOf(navArgument("playlistId") { type = NavType.LongType })
                    ) { entry ->
                        val plId = entry.arguments?.getLong("playlistId") ?: return@composable
                        val playlist by viewModel.observePlaylist(plId).collectAsState(initial = null)
                        val plItems by viewModel.observeSongsInPlaylist(plId).collectAsState(initial = emptyList())
                        PlaylistDetailScreen(
                            playlist = playlist,
                            items = plItems,
                            favouriteIds = favouriteIds,
                            playbackState = playbackState,
                            exportProgress = exportProgress,
                            onBack = { navController.popBackStack() },
                            onPlaySong = { list, idx, type, id, name, shuffle ->
                                viewModel.playSongs(list, idx, type, id, name, shuffle)
                            },
                            onRename = { newName -> viewModel.renamePlaylist(plId, newName) },
                            onDeletePlaylist = { viewModel.deletePlaylist(plId) },
                            onExportFolder = { playlist?.let { viewModel.exportPlaylistToFolder(it.id, it.name) } },
                            onExportM3u = {
                                playlist?.let {
                                    pendingM3uExport = it.id to it.name
                                    exportM3uLauncher.launch("${it.name}.m3u")
                                }
                            },
                            onMoveSong = { ids, from, to -> viewModel.movePlaylistSong(plId, ids, from, to) },
                            onRemoveSongPointer = { songId -> viewModel.removeSongFromPlaylist(plId, songId) },
                            onSongMoreClick = { s ->
                                menuPlaylistContextId = plId
                                menuSong = s
                            },
                            contentBottomPadding = bottomPadding
                        )
                    }

                    composable(ListifyRoutes.ARTIST_DETAIL) { entry ->
                        val name = ListifyRoutes.decode(entry.arguments?.getString("artistName").orEmpty())
                        val songs by viewModel.observeSongsByArtist(name).collectAsState(initial = emptyList())
                        CollectionSongsScreen(
                            title = name,
                            subtitle = "${songs.size} songs • Artist",
                            songs = songs,
                            contextType = PlaybackContextType.ARTIST,
                            contextId = name,
                            favouriteIds = favouriteIds,
                            playbackState = playbackState,
                            onBack = { navController.popBackStack() },
                            onPlaySong = { list, idx, type, id, title, shuffle ->
                                viewModel.playSongs(list, idx, type, id, title, shuffle)
                            },
                            onSongMoreClick = { s -> menuPlaylistContextId = null; menuSong = s },
                            contentBottomPadding = bottomPadding
                        )
                    }

                    composable(ListifyRoutes.ALBUM_DETAIL) { entry ->
                        val name = ListifyRoutes.decode(entry.arguments?.getString("albumName").orEmpty())
                        val songs by viewModel.observeSongsByAlbum(name).collectAsState(initial = emptyList())
                        CollectionSongsScreen(
                            title = name,
                            subtitle = "${songs.size} songs • Album",
                            songs = songs,
                            contextType = PlaybackContextType.ALBUM,
                            contextId = name,
                            favouriteIds = favouriteIds,
                            playbackState = playbackState,
                            onBack = { navController.popBackStack() },
                            onPlaySong = { list, idx, type, id, title, shuffle ->
                                viewModel.playSongs(list, idx, type, id, title, shuffle)
                            },
                            onSongMoreClick = { s -> menuPlaylistContextId = null; menuSong = s },
                            contentBottomPadding = bottomPadding
                        )
                    }

                    composable(ListifyRoutes.FOLDER_DETAIL) { entry ->
                        val path = ListifyRoutes.decode(entry.arguments?.getString("folderPath").orEmpty())
                        val songs by viewModel.observeSongsByFolder(path).collectAsState(initial = emptyList())
                        CollectionSongsScreen(
                            title = path.substringAfterLast('/').ifBlank { path },
                            subtitle = "${songs.size} songs • $path",
                            songs = songs,
                            contextType = PlaybackContextType.FOLDER,
                            contextId = path,
                            favouriteIds = favouriteIds,
                            playbackState = playbackState,
                            onBack = { navController.popBackStack() },
                            onPlaySong = { list, idx, type, id, title, shuffle ->
                                viewModel.playSongs(list, idx, type, id, title, shuffle)
                            },
                            onSongMoreClick = { s -> menuPlaylistContextId = null; menuSong = s },
                            contentBottomPadding = bottomPadding
                        )
                    }

                    composable(ListifyRoutes.SMART_PLAYLIST) { entry ->
                        val typeStr = entry.arguments?.getString("smartType").orEmpty()
                        val type = runCatching { SmartPlaylistType.valueOf(typeStr) }.getOrDefault(SmartPlaylistType.MOST_PLAYED)
                        val songs by viewModel.observeSmartPlaylist(type).collectAsState(initial = emptyList())
                        CollectionSongsScreen(
                            title = type.title,
                            subtitle = "${songs.size} songs • ${type.subtitle}",
                            songs = songs,
                            contextType = PlaybackContextType.SMART_PLAYLIST,
                            contextId = type.name,
                            favouriteIds = favouriteIds,
                            playbackState = playbackState,
                            onBack = { navController.popBackStack() },
                            onPlaySong = { list, idx, ctxType, id, title, shuffle ->
                                viewModel.playSongs(list, idx, ctxType, id, title, shuffle)
                            },
                            onSongMoreClick = { s -> menuPlaylistContextId = null; menuSong = s },
                            contentBottomPadding = bottomPadding
                        )
                    }

                    composable(ListifyRoutes.MANAGE_FOLDERS) {
                        ManageFoldersScreen(
                            scanFolders = scanFolders,
                            excludedFolders = excludedFolders,
                            lastScanAt = settings.lastScanAt,
                            isScanning = scanProgress.isScanning,
                            onBack = { navController.popBackStack() },
                            onAddScanFolder = { addScanFolderLauncher.launch(null) },
                            onToggleScanFolder = viewModel::toggleScanFolder,
                            onRemoveScanFolder = viewModel::removeScanFolder,
                            onAddExcludedFolderName = viewModel::addUserExcludedFolderByName,
                            onRemoveExcludedFolder = viewModel::removeUserExcludedFolder,
                            onRescan = triggerScanWithPermission,
                            contentBottomPadding = bottomPadding
                        )
                    }

                    composable(ListifyRoutes.SKIPPED_FILES) {
                        SkippedFilesScreen(
                            skippedFiles = skippedFiles,
                            onBack = { navController.popBackStack() },
                            onAddManually = viewModel::addSkippedFileManually,
                            contentBottomPadding = bottomPadding
                        )
                    }

                    composable(ListifyRoutes.FILE_MANAGER) {
                        FileManagerScreen(
                            songs = rawAllSongs,
                            onBack = { navController.popBackStack() },
                            onRename = viewModel::renameOriginalFile,
                            onDelete = openDeleteConfirm,
                            onLocateMissing = { song ->
                                relinkTargetSong = song
                                relinkFileLauncher.launch(arrayOf("audio/*"))
                            },
                            contentBottomPadding = bottomPadding
                        )
                    }

                    composable(ListifyRoutes.DUPLICATES) {
                        DuplicateCleanerScreen(
                            groups = duplicates,
                            onBack = { navController.popBackStack() },
                            onDeleteSong = openDeleteConfirm,
                            contentBottomPadding = bottomPadding
                        )
                    }

                    composable(ListifyRoutes.STATS) {
                        ListeningStatsScreen(
                            stats = stats,
                            onBack = { navController.popBackStack() },
                            onPlaySong = { list, idx ->
                                viewModel.playSongs(list, idx, PlaybackContextType.MOST_PLAYED, "stats", "Most Played", false)
                            },
                            contentBottomPadding = bottomPadding
                        )
                    }
                }

                // Floating rounded Bottom Navigation + Persistent Mini-Player
                if (showChrome) {
                    val activeTabRoute = when (currentRoute) {
                        ListifyRoutes.SEARCH -> ListifyRoutes.SEARCH
                        ListifyRoutes.LIBRARY, ListifyRoutes.PLAYLIST_DETAIL,
                        ListifyRoutes.ARTIST_DETAIL, ListifyRoutes.ALBUM_DETAIL,
                        ListifyRoutes.FOLDER_DETAIL, ListifyRoutes.SMART_PLAYLIST,
                        ListifyRoutes.STATS -> ListifyRoutes.LIBRARY
                        ListifyRoutes.SETTINGS, ListifyRoutes.MANAGE_FOLDERS,
                        ListifyRoutes.SKIPPED_FILES, ListifyRoutes.FILE_MANAGER,
                        ListifyRoutes.DUPLICATES -> ListifyRoutes.SETTINGS
                        else -> ListifyRoutes.HOME
                    }

                    FloatingBottomNavigation(
                        currentRoute = activeTabRoute,
                        playbackState = playbackState,
                        onTabSelected = { tab ->
                            navController.navigate(tab.route) {
                                popUpTo(ListifyRoutes.HOME) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onMiniPlayerClick = {
                            navController.navigate(ListifyRoutes.PLAYER) { launchSingleTop = true }
                        },
                        onPlayPause = viewModel.playerManager::togglePlayPause,
                        onNext = viewModel.playerManager::next,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }

        // Global Song Options Sheet
        menuSong?.let { song ->
            val plCtxId = menuPlaylistContextId
            SongMoreMenuSheet(
                song = song,
                isFavourite = song.id in favouriteIds,
                inPlaylistContext = plCtxId != null,
                onDismiss = { menuSong = null },
                onPlayNext = { viewModel.playNext(song) },
                onAddToQueue = { viewModel.addToQueue(song) },
                onAddToPlaylist = { addToPlaylistSongIds = listOf(song.id) },
                onToggleFavourite = { viewModel.toggleFavourite(song.id) },
                onShare = { viewModel.shareSong(song) },
                onEditTags = { editTagsSong = song },
                onFileInfo = { openSongInfo(song) },
                onLocateMissing = {
                    relinkTargetSong = song
                    relinkFileLauncher.launch(arrayOf("audio/*"))
                },
                onRemoveFromPlaylist = plCtxId?.let { id ->
                    { viewModel.removeSongFromPlaylist(id, song.id) }
                },
                onDeleteOriginalFile = { openDeleteConfirm(song) }
            )
        }

        addToPlaylistSongIds?.let { songIds ->
            AddToPlaylistSheet(
                playlists = playlists,
                onDismiss = { addToPlaylistSongIds = null },
                onSelectPlaylist = { plId ->
                    viewModel.addSongsToPlaylist(plId, songIds)
                    addToPlaylistSongIds = null
                },
                onCreateNew = {
                    showCreatePlaylistDialog = true
                }
            )
        }

        if (showCreatePlaylistDialog) {
            CreateOrRenamePlaylistDialog(
                title = "Create Playlist",
                confirmLabel = "Create",
                onDismiss = { showCreatePlaylistDialog = false },
                onConfirm = { name ->
                    val pendingSongs = addToPlaylistSongIds
                    showCreatePlaylistDialog = false
                    viewModel.createPlaylist(name) { newId ->
                        if (!pendingSongs.isNullOrEmpty()) {
                            viewModel.addSongsToPlaylist(newId, pendingSongs)
                            addToPlaylistSongIds = null
                        }
                    }
                }
            )
        }

        deleteConfirmSong?.let { song ->
            ConfirmDeleteOriginalDialog(
                song = song,
                affectedPlaylists = deleteAffectedPlaylists,
                onDismiss = { deleteConfirmSong = null },
                onConfirm = {
                    deleteConfirmSong = null
                    viewModel.deleteOriginalFile(song)
                }
            )
        }

        infoSong?.let { song ->
            SongInfoDialog(song = song, playlists = infoPlaylists, onDismiss = { infoSong = null })
        }

        editTagsSong?.let { song ->
            EditTagsDialog(
                song = song,
                onDismiss = { editTagsSong = null },
                onSave = { title, artist, album ->
                    viewModel.updateSongTags(song, title, artist, album)
                    editTagsSong = null
                }
            )
        }
    }
}
