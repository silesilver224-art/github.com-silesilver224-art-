package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.GenerationType
import com.example.player.AudioPlayerController
import com.example.ui.components.MiniAudioPlayerBar
import com.example.ui.screens.ArtworkStudioScreen
import com.example.ui.screens.CreateHubScreen
import com.example.ui.screens.CreateTab
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ProjectDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.viewmodel.AutoSongWizardViewModel
import com.example.viewmodel.CreativeStudiosViewModel
import com.example.viewmodel.GenerationViewModel
import com.example.viewmodel.LibraryViewModel
import com.example.viewmodel.SettingsViewModel

enum class StudioDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    CREATE("create", "Create", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    LIBRARY("library", "Library", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
    ARTWORK("artwork", "Artwork", Icons.Rounded.Palette, Icons.Outlined.Palette),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

private const val ROUTE_PROJECT_DETAIL = "project_detail/{projectId}"

@Composable
fun StudioAppShell(
    autoWizardViewModel: AutoSongWizardViewModel,
    generationViewModel: GenerationViewModel,
    creativeViewModel: CreativeStudiosViewModel,
    libraryViewModel: LibraryViewModel,
    settingsViewModel: SettingsViewModel,
    audioPlayer: AudioPlayerController
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: StudioDestination.HOME.route

    var selectedCreateTab by remember { mutableStateOf(CreateTab.WIZARD) }
    val directorState by generationViewModel.directorState.collectAsStateWithLifecycle()
    val recentProjects by libraryViewModel.allProjectsRaw.collectAsStateWithLifecycle()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val playbackState by audioPlayer.state.collectAsStateWithLifecycle()

    // Keep Media3 playable queue synchronized with Room library projects
    LaunchedEffect(recentProjects) {
        audioPlayer.updateQueue(recentProjects)
    }

    val isTopLevel = StudioDestination.entries.any { it.route == currentRoute }

    fun navigateTopLevel(dest: StudioDestination) {
        navController.navigate(dest.route) {
            popUpTo(StudioDestination.HOME.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (isTopLevel) {
                    Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                        if (playbackState.currentProject != null) {
                            MiniAudioPlayerBar(
                                playbackState = playbackState,
                                onTogglePlay = audioPlayer::togglePlayPause,
                                onSkipPrevious = audioPlayer::skipPrevious,
                                onSkipNext = audioPlayer::skipNext,
                                onOpenProject = { id -> navController.navigate("project_detail/$id") },
                                onClose = audioPlayer::stopAndClear
                            )
                        }
                        if (!useRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                tonalElevation = 0.dp
                            ) {
                                StudioDestination.entries.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = { Text(dest.label, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && isTopLevel) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        StudioDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = StudioDestination.HOME.route
                    ) {
                        composable(StudioDestination.HOME.route) {
                            HomeScreen(
                                artistName = settings.artistName,
                                quickIdea = directorState.idea,
                                recentProjects = recentProjects,
                                onQuickIdeaChange = generationViewModel::updateDirectorIdea,
                                onStartSongWizard = {
                                    selectedCreateTab = CreateTab.WIZARD
                                    navigateTopLevel(StudioDestination.CREATE)
                                },
                                onLaunchDirector = {
                                    selectedCreateTab = CreateTab.DIRECTOR
                                    navigateTopLevel(StudioDestination.CREATE)
                                    if (directorState.idea.isNotBlank()) {
                                        generationViewModel.runMusicDirector()
                                    }
                                },
                                onOpenCreateTab = { tab ->
                                    selectedCreateTab = tab
                                    navigateTopLevel(StudioDestination.CREATE)
                                },
                                onOpenArtwork = { navigateTopLevel(StudioDestination.ARTWORK) },
                                onOpenLibrary = { navigateTopLevel(StudioDestination.LIBRARY) },
                                onOpenProject = { id -> navController.navigate("project_detail/$id") },
                                onPlayProject = { project ->
                                    audioPlayer.playProject(project, recentProjects)
                                }
                            )
                        }

                        composable(StudioDestination.CREATE.route) {
                            CreateHubScreen(
                                selectedTab = selectedCreateTab,
                                onSelectTab = { selectedCreateTab = it },
                                autoWizardViewModel = autoWizardViewModel,
                                generationViewModel = generationViewModel,
                                creativeViewModel = creativeViewModel,
                                onSendBlueprintToArtwork = {
                                    directorState.blueprint?.let { bp ->
                                        creativeViewModel.updateArtworkTitle(bp.songTitle)
                                        creativeViewModel.updateArtworkPrompt(bp.artworkPrompt)
                                    }
                                    navigateTopLevel(StudioDestination.ARTWORK)
                                },
                                onOpenProject = { id -> navController.navigate("project_detail/$id") }
                            )
                        }

                        composable(StudioDestination.LIBRARY.route) {
                            LibraryScreen(
                                libraryViewModel = libraryViewModel,
                                playbackState = playbackState,
                                onOpenProject = { id -> navController.navigate("project_detail/$id") },
                                onPlayProject = { project ->
                                    audioPlayer.playProject(project, recentProjects)
                                },
                                onGoToCreate = {
                                    selectedCreateTab = CreateTab.WIZARD
                                    navigateTopLevel(StudioDestination.CREATE)
                                }
                            )
                        }

                        composable(StudioDestination.ARTWORK.route) {
                            ArtworkStudioScreen(creativeViewModel = creativeViewModel)
                        }

                        composable(StudioDestination.SETTINGS.route) {
                            SettingsScreen(settingsViewModel = settingsViewModel)
                        }

                        composable(
                            route = ROUTE_PROJECT_DETAIL,
                            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
                        ) { entry ->
                            val id = entry.arguments?.getLong("projectId") ?: return@composable
                            ProjectDetailScreen(
                                projectId = id,
                                libraryViewModel = libraryViewModel,
                                playbackState = playbackState,
                                onBack = { navController.popBackStack() },
                                onPlayProject = { project ->
                                    audioPlayer.playProject(project, recentProjects)
                                },
                                onSkipPrevious = audioPlayer::skipPrevious,
                                onSkipNext = audioPlayer::skipNext,
                                onSeekTo = audioPlayer::seekTo,
                                onReusePrompt = { project ->
                                    generationViewModel.loadProjectIntoCreateSong(project)
                                    selectedCreateTab = if (project.parsedGenerationType == GenerationType.INSTRUMENTAL) {
                                        CreateTab.INSTRUMENTAL
                                    } else {
                                        CreateTab.VOCAL
                                    }
                                    navigateTopLevel(StudioDestination.CREATE)
                                },
                                onReuseLyrics = { project ->
                                    creativeViewModel.loadProjectIntoLyrics(project)
                                    selectedCreateTab = CreateTab.LYRICS
                                    navigateTopLevel(StudioDestination.CREATE)
                                },
                                onOpenInArtwork = { project ->
                                    creativeViewModel.loadProjectIntoArtwork(project)
                                    navigateTopLevel(StudioDestination.ARTWORK)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
