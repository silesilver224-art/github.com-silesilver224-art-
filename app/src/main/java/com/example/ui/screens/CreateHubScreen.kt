package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.AutoSongWizardViewModel
import com.example.viewmodel.CreativeStudiosViewModel
import com.example.viewmodel.GenerationViewModel

@Composable
fun CreateHubScreen(
    selectedTab: CreateTab,
    onSelectTab: (CreateTab) -> Unit,
    autoWizardViewModel: AutoSongWizardViewModel,
    generationViewModel: GenerationViewModel,
    creativeViewModel: CreativeStudiosViewModel,
    onSendBlueprintToArtwork: () -> Unit,
    onOpenProject: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val wizardState = autoWizardViewModel.state.collectAsStateWithLifecycle().value
    val directorState = generationViewModel.directorState.collectAsStateWithLifecycle().value
    val songState = generationViewModel.songState.collectAsStateWithLifecycle().value
    val instrumentalState = generationViewModel.instrumentalState.collectAsStateWithLifecycle().value
    val lyricsState = creativeViewModel.lyricsState.collectAsStateWithLifecycle().value
    val libraryProjects = creativeViewModel.projects.collectAsStateWithLifecycle().value

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)) {
            Text(
                text = "Create Studio",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Pick an AI song idea first, then customize every step",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab.ordinal,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        ) {
            CreateTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                Tab(
                    selected = isSelected,
                    onClick = { onSelectTab(tab) },
                    text = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
            }
        }

        when (selectedTab) {
            CreateTab.WIZARD -> AutoSongWizardScreen(
                state = wizardState,
                viewModel = autoWizardViewModel,
                onOpenProject = onOpenProject
            )
            CreateTab.DIRECTOR -> DirectorStudioTab(
                state = directorState,
                viewModel = generationViewModel,
                onSendToCreateSong = {
                    generationViewModel.sendBlueprintToCreateSong()
                    onSelectTab(CreateTab.VOCAL)
                },
                onSendToLyrics = {
                    directorState.blueprint?.let { bp ->
                        creativeViewModel.loadBlueprintIntoLyrics(bp, directorState.idea)
                    }
                    onSelectTab(CreateTab.LYRICS)
                },
                onSendToArtwork = onSendBlueprintToArtwork,
                onOpenSavedProject = onOpenProject
            )
            CreateTab.VOCAL -> VocalWizardScreen(
                state = songState,
                viewModel = generationViewModel,
                onOpenProject = onOpenProject
            )
            CreateTab.INSTRUMENTAL -> InstrumentalWizardScreen(
                state = instrumentalState,
                viewModel = generationViewModel,
                onOpenProject = onOpenProject
            )
            CreateTab.LYRICS -> LyricsStudioTab(
                state = lyricsState,
                projects = libraryProjects,
                viewModel = creativeViewModel
            )
        }
    }
}
