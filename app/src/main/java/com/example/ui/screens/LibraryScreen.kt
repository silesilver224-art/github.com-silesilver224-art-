package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MusicProjectEntity
import com.example.player.PlaybackUiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ProjectArtworkThumbnail
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioCard
import com.example.ui.theme.StudioEmerald
import com.example.viewmodel.LibraryFilter
import com.example.viewmodel.LibraryViewModel

@Composable
fun LibraryScreen(
    libraryViewModel: LibraryViewModel,
    playbackState: PlaybackUiState,
    onOpenProject: (Long) -> Unit,
    onPlayProject: (MusicProjectEntity) -> Unit,
    onGoToCreate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val projects by libraryViewModel.projects.collectAsStateWithLifecycle()
    val searchQuery by libraryViewModel.searchQuery.collectAsStateWithLifecycle()
    val activeFilter by libraryViewModel.filter.collectAsStateWithLifecycle()
    val feedback by libraryViewModel.feedbackMessage.collectAsStateWithLifecycle()

    var pendingDelete by remember { mutableStateOf<MusicProjectEntity?>(null) }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete project?") },
            text = { Text("This removes \"${target.songTitle}\" and any local audio or cover art saved privately for it.") },
            confirmButton = {
                TextButton(onClick = {
                    libraryViewModel.deleteProject(target.id)
                    pendingDelete = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Music Library",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${projects.size} project${if (projects.size == 1) "" else "s"} stored offline on device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = libraryViewModel::updateSearchQuery,
                placeholder = { Text("Search title, genre, mood, or language…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryFilter.entries.forEach { chip ->
                    FilterChip(
                        selected = activeFilter == chip,
                        onClick = { libraryViewModel.updateFilter(chip) },
                        label = { Text(chip.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        feedback?.let { msg ->
            item {
                StatusBanner(
                    message = msg,
                    isError = false,
                    onDismiss = libraryViewModel::clearFeedback
                )
            }
        }

        if (projects.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.LibraryMusic,
                    title = if (searchQuery.isBlank()) "No saved projects yet" else "No matching projects",
                    subtitle = if (searchQuery.isBlank()) {
                        "Use the AI Music Director, Create Song, Instrumental, or Lyrics Studio to build your offline collection."
                    } else {
                        "Try clearing your search or switching category filters."
                    },
                    actionLabel = if (searchQuery.isBlank()) "Open Create Studio" else null,
                    onAction = if (searchQuery.isBlank()) onGoToCreate else null
                )
            }
        } else {
            items(projects, key = { it.id }) { project ->
                val isCurrentPlaying = playbackState.currentProject?.id == project.id && playbackState.isPlaying
                StudioCard(
                    onClick = { onOpenProject(project.id) },
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.testTag("library_project_${project.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProjectArtworkThumbnail(
                            artworkPath = project.artworkPath,
                            contentDescription = project.songTitle,
                            modifier = Modifier.size(60.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = project.songTitle,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${project.genre} · ${project.mood}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (project.hasAudioFile) "AUDIO READY · ${project.language}"
                                else "${project.parsedGenerationType.label.uppercase()} · ${project.language}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (project.hasAudioFile) StudioEmerald else MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (project.hasAudioFile) {
                            IconButton(onClick = { onPlayProject(project) }) {
                                Icon(
                                    imageVector = if (isCurrentPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isCurrentPlaying) "Pause" else "Play",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(onClick = { pendingDelete = project }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete ${project.songTitle}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
