package com.example.ui.screens

import android.content.ClipData
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MusicProjectEntity
import com.example.data.model.MusicPackageFormatter
import com.example.player.PlaybackUiState
import com.example.ui.components.ProjectArtworkThumbnail
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioGradientButton
import com.example.ui.components.StudioStatusBadge
import com.example.ui.components.formatDuration
import com.example.util.FileStorageUtil
import com.example.viewmodel.LibraryViewModel
import kotlinx.coroutines.launch

@Composable
fun ProjectDetailScreen(
    projectId: Long,
    libraryViewModel: LibraryViewModel,
    playbackState: PlaybackUiState,
    onBack: () -> Unit,
    onPlayProject: (MusicProjectEntity) -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onReusePrompt: (MusicProjectEntity) -> Unit,
    onReuseLyrics: (MusicProjectEntity) -> Unit,
    onOpenInArtwork: (MusicProjectEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val projectFlow = remember(projectId) { libraryViewModel.observeProject(projectId) }
    val project by projectFlow.collectAsStateWithLifecycle(initialValue = null)
    val feedback by libraryViewModel.feedbackMessage.collectAsStateWithLifecycle()

    val current = project
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var editableLyrics by remember(current?.id) { mutableStateOf(current?.lyrics.orEmpty()) }

    LaunchedEffect(current?.lyrics) {
        if (current != null && current.lyrics != editableLyrics && editableLyrics.isBlank()) {
            editableLyrics = current.lyrics
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && current != null) {
            libraryViewModel.importAudioForProject(current.id, uri)
        }
    }

    val audioExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/*")
    ) { uri ->
        if (uri != null && current != null) {
            libraryViewModel.exportFile(current.audioPath, uri, "Audio")
        }
    }

    val artworkExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null && current != null) {
            libraryViewModel.exportFile(current.artworkPath, uri, "Artwork")
        }
    }

    val packageExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null && current != null) {
            libraryViewModel.exportPackageText(
                content = MusicPackageFormatter.buildFromEntity(current),
                destinationUri = uri
            )
        }
    }

    if (showEditDialog && current != null) {
        EditProjectDialog(
            project = current,
            onDismiss = { showEditDialog = false },
            onSave = { title, artist, genre, subgenre, mood, lang, musicPrompt, artPrompt, bpm ->
                libraryViewModel.updateProjectDetails(
                    id = current.id,
                    title = title,
                    artistName = artist,
                    genre = genre,
                    subgenre = subgenre,
                    mood = mood,
                    language = lang,
                    musicPrompt = musicPrompt,
                    artworkPrompt = artPrompt,
                    tempoBpm = bpm
                )
                showEditDialog = false
            }
        )
    }

    if (showDeleteDialog && current != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete \"${current.songTitle}\"?") },
            text = { Text("This deletes the project and removes its private local audio and cover artwork files.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    libraryViewModel.deleteProject(current.id, onDeleted = onBack)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = current?.songTitle ?: "Project Details",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1
            )
            if (current != null) {
                IconButton(onClick = { showEditDialog = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit project details")
                }
                IconButton(onClick = { showDeleteDialog = true }) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete project",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        if (current == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Project not found.", style = MaterialTheme.typography.bodyMedium)
            }
            return
        }

        val isThisActive = playbackState.currentProject?.id == current.id
        val isPlaying = isThisActive && playbackState.isPlaying
        val pos = if (isThisActive) playbackState.positionMs else 0L
        val dur = if (isThisActive) playbackState.durationMs else 0L

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            feedback?.let { msg ->
                item {
                    StatusBanner(msg, isError = false, onDismiss = libraryViewModel::clearFeedback)
                }
            }

            playbackState.errorMessage?.let { err ->
                item {
                    StatusBanner(err, isError = true)
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProjectArtworkThumbnail(
                        artworkPath = current.artworkPath,
                        contentDescription = current.songTitle,
                        modifier = Modifier
                            .size(112.dp)
                            .aspectRatio(1f)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(current.songTitle, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${current.artistName} · ${current.genreDisplay} · ${current.mood}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${current.language} · ${current.voiceStyle} · ${current.tempoBpm} BPM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!current.hasAudioFile) {
                            Spacer(modifier = Modifier.height(4.dp))
                            StudioStatusBadge("NO LOCAL AUDIO")
                        }
                    }
                }
            }

            // Media3 Audio Player Card
            item {
                StudioCard {
                    Text("Media3 Audio Player", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = FileStorageUtil.getFileDetails(current.audioPath),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (current.hasAudioFile) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Slider(
                            value = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f,
                            onValueChange = { fraction ->
                                if (dur > 0L) onSeekTo((fraction * dur).toLong())
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(formatDuration(pos), style = MaterialTheme.typography.labelSmall)
                            Text(formatDuration(dur), style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onSkipPrevious,
                                enabled = playbackState.hasPrevious || pos > 3000L
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track", modifier = Modifier.size(28.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Surface(
                                onClick = { onPlayProject(current) },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .testTag("detail_play_pause_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            IconButton(
                                onClick = onSkipNext,
                                enabled = playbackState.hasNext
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", modifier = Modifier.size(28.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.AudioFile, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Replace")
                            }
                            OutlinedButton(
                                onClick = { audioExporter.launch("${current.songTitle.replace(" ", "_")}.mp3") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Export")
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                        StudioGradientButton(
                            text = "Import Local Audio File (SAF)",
                            icon = Icons.Rounded.AudioFile,
                            onClick = { audioPicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.testTag("detail_import_audio_button")
                        )
                    }
                }
            }

            // Prompts & Reuse Actions
            item {
                StudioCard {
                    Text("Studio Actions", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onReusePrompt(current) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Prompt", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onReuseLyrics(current) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Lyrics, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Lyrics", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onOpenInArtwork(current) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Art", maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val text = MusicPackageFormatter.buildFromEntity(current)
                                scope.launch {
                                    clipboard.setClipEntry(
                                        ClipEntry(ClipData.newPlainText("Music Package", text))
                                    )
                                    libraryViewModel.notifyMessage("Full package copied to clipboard.")
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("detail_copy_package_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy All", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                packageExporter.launch(
                                    MusicPackageFormatter.safeFileName(current.songTitle, "package")
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("detail_export_package_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export .txt", maxLines = 1)
                        }
                    }
                    if (current.hasArtworkFile) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { artworkExporter.launch("${current.songTitle.replace(" ", "_")}_cover.png") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export Cover Artwork (PNG)")
                        }
                    }
                }
            }

            if (current.musicPrompt.isNotBlank() || current.artworkPrompt.isNotBlank()) {
                item {
                    StudioCard {
                        if (current.musicPrompt.isNotBlank()) {
                            Text("Music-Generation Prompt", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(current.musicPrompt, style = MaterialTheme.typography.bodySmall)
                        }
                        if (current.artworkPrompt.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Artwork Prompt", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(current.artworkPrompt, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item {
                StudioCard {
                    Text("Lyrics", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = editableLyrics,
                        onValueChange = { editableLyrics = it },
                        minLines = 6,
                        maxLines = 20,
                        placeholder = { Text("No lyrics saved yet. Type or edit lyrics here.") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { libraryViewModel.updateProjectLyrics(current.id, editableLyrics) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Lyrics Offline")
                    }
                }
            }
        }
    }
}

@Composable
private fun EditProjectDialog(
    project: MusicProjectEntity,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, Int) -> Unit
) {
    var title by remember { mutableStateOf(project.songTitle) }
    var artist by remember { mutableStateOf(project.artistName) }
    var genre by remember { mutableStateOf(project.genre) }
    var subgenre by remember { mutableStateOf(project.subgenre) }
    var mood by remember { mutableStateOf(project.mood) }
    var language by remember { mutableStateOf(project.language) }
    var musicPrompt by remember { mutableStateOf(project.musicPrompt) }
    var artworkPrompt by remember { mutableStateOf(project.artworkPrompt) }
    var bpmText by remember { mutableStateOf(project.tempoBpm.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Project Details") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = artist, onValueChange = { artist = it }, label = { Text("Artist") }, singleLine = true)
                OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, singleLine = true)
                OutlinedTextField(value = subgenre, onValueChange = { subgenre = it }, label = { Text("Subgenre") }, singleLine = true)
                OutlinedTextField(value = mood, onValueChange = { mood = it }, label = { Text("Mood") }, singleLine = true)
                OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("Language") }, singleLine = true)
                OutlinedTextField(value = bpmText, onValueChange = { bpmText = it.filter(Char::isDigit) }, label = { Text("Tempo BPM") }, singleLine = true)
                OutlinedTextField(value = musicPrompt, onValueChange = { musicPrompt = it }, label = { Text("Music Prompt") }, minLines = 2, maxLines = 4)
                OutlinedTextField(value = artworkPrompt, onValueChange = { artworkPrompt = it }, label = { Text("Artwork Prompt") }, minLines = 2, maxLines = 4)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    title,
                    artist,
                    genre,
                    subgenre,
                    mood,
                    language,
                    musicPrompt,
                    artworkPrompt,
                    bpmText.toIntOrNull() ?: project.tempoBpm
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
