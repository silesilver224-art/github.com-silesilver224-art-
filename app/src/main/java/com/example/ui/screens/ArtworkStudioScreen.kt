package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioGradientButton
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.CreativeStudiosViewModel
import com.example.viewmodel.StudioAsyncState
import java.io.File

@Composable
fun ArtworkStudioScreen(
    creativeViewModel: CreativeStudiosViewModel,
    modifier: Modifier = Modifier
) {
    val state by creativeViewModel.artworkState.collectAsStateWithLifecycle()
    val projects by creativeViewModel.projects.collectAsStateWithLifecycle()

    // Zero-permission Android Photo Picker for importing cover art from device
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) creativeViewModel.importArtworkFromPhone(uri)
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) creativeViewModel.exportArtworkToUri(uri)
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_artwork_empty_1798660967447)
    } else null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Artwork Studio",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "1:1 cover preview · AI prompt crafting · Import & export PNG",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Square 1:1 Live Preview
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center
            ) {
                val bitmap = state.generatedBitmap
                val savedFile = state.savedArtworkPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
                when {
                    bitmap != null -> Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Selected album cover artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    savedFile != null -> AsyncImage(
                        model = savedFile,
                        contentDescription = "Saved album cover artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    else -> AsyncImage(
                        model = R.drawable.img_artwork_empty_1798660967447,
                        contentDescription = "Album artwork studio preview",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if ((state.showTitleOverlay && state.title.isNotBlank()) || (state.showArtistOverlay && state.artistName.isNotBlank())) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.Transparent,
                                        ObsidianBlack.copy(alpha = 0.85f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(20.dp)
                    ) {
                        if (state.showTitleOverlay && state.title.isNotBlank()) {
                            Text(
                                text = state.title.uppercase(),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        if (state.showArtistOverlay && state.artistName.isNotBlank()) {
                            Text(
                                text = state.artistName,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                if (state.asyncState is StudioAsyncState.Loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianBlack.copy(alpha = 0.68f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Working…",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Link Project Chips
        if (projects.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Link a Library Project", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        projects.take(10).forEach { project ->
                            FilterChip(
                                selected = state.linkedProjectId == project.id,
                                onClick = { creativeViewModel.loadProjectIntoArtwork(project) },
                                label = { Text(project.songTitle, maxLines = 1) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }

        // Controls Card
        item {
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = state.title,
                        onValueChange = creativeViewModel::updateArtworkTitle,
                        label = { Text("Cover Title") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = state.artistName,
                        onValueChange = creativeViewModel::updateArtworkArtist,
                        label = { Text("Artist Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Preview title overlay", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = state.showTitleOverlay, onCheckedChange = creativeViewModel::toggleTitleOverlay)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Preview artist overlay", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = state.showArtistOverlay, onCheckedChange = creativeViewModel::toggleArtistOverlay)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.prompt,
                    onValueChange = creativeViewModel::updateArtworkPrompt,
                    label = { Text("Artwork Prompt (editable)") },
                    placeholder = { Text("Moody editorial album cover bathed in deep purple and sapphire rim light…") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("artwork_prompt_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = creativeViewModel::generateArtworkPromptFromContext,
                    enabled = state.asyncState !is StudioAsyncState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("artwork_regen_prompt_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Generate / Regenerate Prompt (Free)")
                }
                Spacer(modifier = Modifier.height(10.dp))
                StudioGradientButton(
                    text = "Import Artwork from Phone",
                    icon = Icons.Rounded.PhotoLibrary,
                    isLoading = state.asyncState is StudioAsyncState.Loading,
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("artwork_import_button")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = creativeViewModel::saveArtworkToLibrary,
                        enabled = state.savedArtworkPath != null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save")
                    }
                    OutlinedButton(
                        onClick = {
                            val clean = state.title.ifBlank { "personally_music_cover" }.replace(" ", "_")
                            exportLauncher.launch("$clean.png")
                        },
                        enabled = state.generatedBitmap != null || state.savedArtworkPath != null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export")
                    }
                }
            }
        }

        // Honest Billing-Free Notice
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Billing-free protection active: In-app AI image rendering requires a paid Firebase Blaze plan, so it is intentionally disabled. Gemini artwork prompt generation stays free, and you can import any cover image directly from your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    onAction = creativeViewModel::generateArtworkPromptFromContext,
                    onDismiss = creativeViewModel::clearArtworkStatus
                )
            }
            is StudioAsyncState.Success -> item {
                StatusBanner(async.message, isError = false, onDismiss = creativeViewModel::clearArtworkStatus)
            }
            else -> Unit
        }
    }
}
