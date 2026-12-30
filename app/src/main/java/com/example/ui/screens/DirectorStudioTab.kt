package com.example.ui.screens

import android.content.ClipData
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.MusicPackageFormatter
import com.example.data.model.StudioOptions
import com.example.data.model.VoicePreference
import com.example.ui.components.HorizontalChipSelector
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioGradientButton
import com.example.ui.components.StudioSectionHeader
import com.example.viewmodel.DirectorUiState
import com.example.viewmodel.GenerationViewModel
import com.example.viewmodel.StudioAsyncState
import kotlinx.coroutines.launch

@Composable
fun DirectorStudioTab(
    state: DirectorUiState,
    viewModel: GenerationViewModel,
    onSendToCreateSong: () -> Unit,
    onSendToLyrics: () -> Unit,
    onSendToArtwork: () -> Unit,
    onOpenSavedProject: (Long) -> Unit
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) viewModel.exportDirectorPackage(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StudioCard {
                StudioSectionHeader(
                    title = "AI Music Director",
                    subtitle = "Describe any song idea and Gemini builds the full editable studio blueprint."
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.idea,
                    onValueChange = viewModel::updateDirectorIdea,
                    label = { Text("Describe your song idea") },
                    placeholder = {
                        Text("Create an emotional reggae song about two friends who lost their friendship because of money.")
                    },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("director_idea_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Quick inspiration",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StudioOptions.exampleIdeas.take(2).forEach { sample ->
                        AssistChip(
                            onClick = { viewModel.updateDirectorIdea(sample) },
                            label = {
                                Text(
                                    text = sample,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("Optional Genre Hint", style = MaterialTheme.typography.titleSmall)
                HorizontalChipSelector(
                    options = listOf("Auto") + StudioOptions.genres,
                    selected = state.preferredGenre.ifBlank { "Auto" },
                    onSelected = { viewModel.updateDirectorGenre(if (it == "Auto") "" else it) }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text("Optional Mood Hint", style = MaterialTheme.typography.titleSmall)
                HorizontalChipSelector(
                    options = listOf("Auto") + StudioOptions.moods,
                    selected = state.preferredMood.ifBlank { "Auto" },
                    onSelected = { viewModel.updateDirectorMood(if (it == "Auto") "" else it) }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text("Primary Language", style = MaterialTheme.typography.titleSmall)
                HorizontalChipSelector(
                    options = StudioOptions.languages,
                    selected = state.preferredLanguage,
                    onSelected = viewModel::updateDirectorLanguage
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text("Singing Voice", style = MaterialTheme.typography.titleSmall)
                HorizontalChipSelector(
                    options = VoicePreference.entries.map { it.label },
                    selected = state.preferredVoice.label,
                    onSelected = { label ->
                        VoicePreference.entries.firstOrNull { it.label == label }
                            ?.let(viewModel::updateDirectorVoice)
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Allow mixed-language lyrics", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Blend English with Pidgin, Patois, or native hooks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.allowMixedLanguage,
                        onCheckedChange = viewModel::toggleMixedLanguage
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                StudioGradientButton(
                    text = if (state.blueprint == null) "Generate Complete Blueprint" else "Regenerate Full Blueprint",
                    icon = Icons.Rounded.AutoAwesome,
                    isLoading = state.asyncState is StudioAsyncState.Loading,
                    onClick = viewModel::runMusicDirector,
                    modifier = Modifier.testTag("director_generate_button")
                )
            }
        }

        when (val async = state.asyncState) {
            is StudioAsyncState.Error -> item {
                StatusBanner(
                    message = async.message,
                    isError = true,
                    actionLabel = "Retry",
                    onAction = viewModel::runMusicDirector,
                    onDismiss = viewModel::clearDirectorStatus
                )
            }
            is StudioAsyncState.Success -> item {
                StatusBanner(
                    message = async.message,
                    isError = false,
                    onDismiss = viewModel::clearDirectorStatus
                )
            }
            else -> Unit
        }

        state.blueprint?.let { bp ->
            item {
                StudioCard {
                    StudioSectionHeader(
                        title = "Editable Studio Blueprint",
                        subtitle = "${bp.tempoBpm} BPM · Edit or regenerate any section"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = bp.songTitle,
                        onValueChange = { v -> viewModel.updateBlueprint { it.copy(songTitle = v) } },
                        label = { Text("Song Title") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = bp.genre,
                            onValueChange = { v -> viewModel.updateBlueprint { it.copy(genre = v) } },
                            label = { Text("Genre") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = bp.subgenre,
                            onValueChange = { v -> viewModel.updateBlueprint { it.copy(subgenre = v) } },
                            label = { Text("Subgenre") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = bp.mood,
                            onValueChange = { v -> viewModel.updateBlueprint { it.copy(mood = v) } },
                            label = { Text("Mood & Atmosphere") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = bp.recommendedVoice,
                            onValueChange = { v -> viewModel.updateBlueprint { it.copy(recommendedVoice = v) } },
                            label = { Text("Vocal Style") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    SectionLabelWithRegen(
                        label = "Music-Generation Prompt",
                        enabled = state.asyncState !is StudioAsyncState.Loading,
                        onRegenerate = viewModel::regenerateDirectorMusicPrompt
                    )
                    OutlinedTextField(
                        value = bp.musicPrompt,
                        onValueChange = { v -> viewModel.updateBlueprint { it.copy(musicPrompt = v) } },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SectionLabelWithRegen(
                        label = "Complete Original Lyrics",
                        enabled = state.asyncState !is StudioAsyncState.Loading,
                        onRegenerate = viewModel::regenerateDirectorLyrics
                    )
                    OutlinedTextField(
                        value = bp.lyrics,
                        onValueChange = { v -> viewModel.updateBlueprint { it.copy(lyrics = v) } },
                        minLines = 8,
                        maxLines = 18,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = bp.songStructure,
                        onValueChange = { v -> viewModel.updateBlueprint { it.copy(songStructure = v) } },
                        label = { Text("Song Structure") },
                        singleLine = false,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SectionLabelWithRegen(
                        label = "Album Artwork Prompt",
                        enabled = state.asyncState !is StudioAsyncState.Loading,
                        onRegenerate = viewModel::regenerateDirectorArtworkPrompt
                    )
                    OutlinedTextField(
                        value = bp.artworkPrompt,
                        onValueChange = { v -> viewModel.updateBlueprint { it.copy(artworkPrompt = v) } },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Suggested Languages", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = bp.suggestedLanguages.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Suggested Instruments", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = bp.suggestedInstruments.joinToString(" · ").ifBlank { "Studio defaults" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    StudioGradientButton(
                        text = "Save Blueprint to Library",
                        icon = Icons.Rounded.Save,
                        onClick = { viewModel.saveDirectorBlueprintToLibrary(onOpenSavedProject) },
                        modifier = Modifier.testTag("director_save_button")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val text = MusicPackageFormatter.buildFromBlueprint(bp, state.idea)
                                scope.launch {
                                    clipboard.setClipEntry(
                                        ClipEntry(ClipData.newPlainText("Music Package", text))
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("director_copy_all_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy All", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                exportLauncher.launch(
                                    MusicPackageFormatter.safeFileName(bp.songTitle, "director_package")
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("director_export_txt_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export .txt", maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSendToCreateSong,
                            modifier = Modifier
                                .weight(1.25f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Guided Flow", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onSendToLyrics,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Lyrics, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Lyrics", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onSendToArtwork,
                            modifier = Modifier
                                .weight(0.9f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Art", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabelWithRegen(
    label: String,
    enabled: Boolean,
    onRegenerate: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        AssistChip(
            onClick = onRegenerate,
            enabled = enabled,
            leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
            label = { Text("Regenerate", style = MaterialTheme.typography.labelSmall) },
            modifier = Modifier.heightIn(min = 48.dp)
        )
    }
}
