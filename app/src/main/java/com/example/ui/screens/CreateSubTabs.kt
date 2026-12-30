package com.example.ui.screens

import android.content.ClipData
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.MusicProjectEntity
import com.example.data.model.LyricsAction
import com.example.data.model.StudioOptions
import com.example.ui.components.HorizontalChipSelector
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioGradientButton
import com.example.ui.components.StudioSectionHeader
import com.example.viewmodel.CreativeStudiosViewModel
import com.example.viewmodel.LyricsStudioUiState
import com.example.viewmodel.StudioAsyncState
import kotlinx.coroutines.launch

@Composable
fun LyricsStudioTab(
    state: LyricsStudioUiState,
    projects: List<MusicProjectEntity>,
    viewModel: CreativeStudiosViewModel
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (projects.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Load from Library", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        projects.take(10).forEach { project ->
                            FilterChip(
                                selected = state.linkedProjectId == project.id,
                                onClick = { viewModel.loadProjectIntoLyrics(project) },
                                label = { Text(project.songTitle, maxLines = 1) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            StudioCard {
                StudioSectionHeader(
                    title = "AI Lyrics Studio",
                    subtitle = "Generate, rewrite, extend, rhyme-check & translate original lyrics"
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::updateLyricsTitle,
                    label = { Text("Song Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.topic,
                    onValueChange = viewModel::updateLyricsTopic,
                    label = { Text("Theme / Storyline") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("Language", style = MaterialTheme.typography.titleSmall)
                HorizontalChipSelector(StudioOptions.languages, state.language, viewModel::updateLyricsLanguage)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Genre", style = MaterialTheme.typography.titleSmall)
                HorizontalChipSelector(StudioOptions.genres, state.genre, viewModel::updateLyricsGenre)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Mood", style = MaterialTheme.typography.titleSmall)
                HorizontalChipSelector(StudioOptions.moods, state.mood, viewModel::updateLyricsMood)
                Spacer(modifier = Modifier.height(10.dp))
                Text("Insert Song Section", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioOptions.songSections.forEach { header ->
                        AssistChip(
                            onClick = { viewModel.insertSectionHeader(header) },
                            label = { Text(header, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.streamingPreview ?: state.lyrics,
                    onValueChange = viewModel::updateLyricsText,
                    label = { Text(if (state.streamingPreview != null) "Streaming from AI…" else "Lyrics Editor") },
                    minLines = 10,
                    maxLines = 22,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lyrics_editor_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("AI Controls", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LyricsAction.entries.forEach { action ->
                        OutlinedButton(
                            onClick = { viewModel.runLyricsAction(action) },
                            enabled = state.asyncState !is StudioAsyncState.Loading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(action.label)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (state.lyrics.isNotBlank()) {
                                scope.launch {
                                    clipboard.setClipEntry(
                                        ClipEntry(ClipData.newPlainText("Lyrics", state.lyrics))
                                    )
                                    viewModel.notifyLyricsCopied()
                                }
                            }
                        },
                        enabled = state.lyrics.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy")
                    }
                    StudioGradientButton(
                        text = "Save Lyrics",
                        icon = Icons.Rounded.Save,
                        isLoading = state.asyncState is StudioAsyncState.Loading,
                        onClick = viewModel::saveLyricsToLibrary,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("lyrics_save_button")
                    )
                }
            }
        }

        when (val async = state.asyncState) {
            is StudioAsyncState.Error -> item {
                StatusBanner(
                    message = async.message,
                    isError = true,
                    actionLabel = "Retry",
                    onAction = viewModel::retryLastLyricsAction,
                    onDismiss = viewModel::clearLyricsStatus
                )
            }
            is StudioAsyncState.Success -> item {
                StatusBanner(async.message, isError = false, onDismiss = viewModel::clearLyricsStatus)
            }
            else -> Unit
        }
    }
}
