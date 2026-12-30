package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.MusicProjectEntity
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ProjectArtworkThumbnail
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioGradientButton
import com.example.ui.components.StudioSectionHeader
import com.example.ui.components.StudioStatusBadge
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SapphireBlue
import com.example.ui.theme.StudioEmerald

enum class CreateTab(val label: String) {
    WIZARD("Song Wizard"),
    DIRECTOR("AI Director"),
    VOCAL("Vocal Guide"),
    INSTRUMENTAL("Instrumental"),
    LYRICS("Lyrics")
}

@Composable
fun HomeScreen(
    artistName: String,
    quickIdea: String,
    recentProjects: List<MusicProjectEntity>,
    onQuickIdeaChange: (String) -> Unit,
    onStartSongWizard: () -> Unit,
    onLaunchDirector: () -> Unit,
    onOpenCreateTab: (CreateTab) -> Unit,
    onOpenArtwork: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onPlayProject: (MusicProjectEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_studio_1798660966866)
    } else null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "PERSONALLY MUSIC",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Welcome back, $artistName",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioEmerald.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(StudioEmerald)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "AI READY",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioEmerald
                        )
                    }
                }
            }
        }

        // Hero Studio Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_studio_1798660966866,
                    contentDescription = "Personally Music dark studio banner",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    ObsidianBlack.copy(alpha = 0.55f),
                                    ObsidianBlack.copy(alpha = 0.92f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ElectricViolet.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "GEMINI AI MUSIC DIRECTOR",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Turn one idea into a ready-to-use song package.",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Guided steps for titles, lyrics, music prompts & 1:1 album cover art.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Primary Action: 8-Step Song Creation Wizard (Idea Selection First)
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Automatic Song Creation Wizard",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Generate 3 original AI song ideas first, pick your favorite, then step through genre, mood, vocal style, language, lyrics & prompts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                StudioGradientButton(
                    text = "Generate Song",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = onStartSongWizard,
                    modifier = Modifier.testTag("home_generate_song_wizard_button")
                )
            }
        }

        // Quick Idea Prompt Card (Direct AI Music Director)
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Already have an idea?",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = quickIdea,
                    onValueChange = onQuickIdeaChange,
                    placeholder = {
                        Text(
                            "e.g. Emotional reggae song about two friends who drifted apart over money…",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_quick_idea_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                StudioGradientButton(
                    text = "Launch AI Music Director",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = onLaunchDirector,
                    modifier = Modifier.testTag("home_launch_director_button")
                )
            }
        }

        // Studio Quick Actions 2x2 Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioSectionHeader(
                    title = "Production Suite",
                    subtitle = "Jump straight into any studio room"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickStudioTile(
                        title = "Vocal Guide",
                        subtitle = "7-step song flow",
                        icon = Icons.Rounded.MusicNote,
                        accent = ElectricViolet,
                        onClick = { onOpenCreateTab(CreateTab.VOCAL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_create_song")
                    )
                    QuickStudioTile(
                        title = "Instrumental",
                        subtitle = "5-step no-vocal flow",
                        icon = Icons.Rounded.Piano,
                        accent = SapphireBlue,
                        onClick = { onOpenCreateTab(CreateTab.INSTRUMENTAL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_instrumental")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickStudioTile(
                        title = "Lyrics Studio",
                        subtitle = "Write & rewrite",
                        icon = Icons.Rounded.Lyrics,
                        accent = ElectricCyan,
                        onClick = { onOpenCreateTab(CreateTab.LYRICS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_lyrics")
                    )
                    QuickStudioTile(
                        title = "Artwork Studio",
                        subtitle = "1:1 cover art",
                        icon = Icons.Rounded.Palette,
                        accent = StudioEmerald,
                        onClick = onOpenArtwork,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_artwork")
                    )
                }
            }
        }

        // Recent Projects
        item {
            StudioSectionHeader(
                title = "Recent Projects",
                subtitle = "Saved offline on this device",
                trailingActionLabel = if (recentProjects.isNotEmpty()) "View All" else null,
                onTrailingClick = onOpenLibrary
            )
        }

        if (recentProjects.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    title = "Your studio library is empty",
                    subtitle = "Tap Generate Song to launch the 8-step wizard and save your first complete song package offline.",
                    actionLabel = "Generate Song",
                    onAction = onStartSongWizard
                )
            }
        } else {
            items(recentProjects.take(4), key = { it.id }) { project ->
                RecentProjectRow(
                    project = project,
                    onClick = { onOpenProject(project.id) },
                    onPlay = { onPlayProject(project) }
                )
            }
        }

        // Local Audio Library Footer
        item {
            StudioCard(contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Local Audio Library",
                                style = MaterialTheme.typography.titleSmall
                            )
                            StudioStatusBadge("ON-DEVICE")
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Personally Music builds copy- and export-ready song packages with free AI writing tools. Import your own audio files in Library for offline Media3 playback.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickStudioTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StudioCard(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun RecentProjectRow(
    project: MusicProjectEntity,
    onClick: () -> Unit,
    onPlay: () -> Unit
) {
    StudioCard(
        onClick = onClick,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProjectArtworkThumbnail(
                artworkPath = project.artworkPath,
                contentDescription = project.songTitle,
                modifier = Modifier.size(54.dp)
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
                    text = "${project.genre} · ${project.mood} · ${project.language}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (project.hasAudioFile) {
                    Text(
                        text = "AUDIO ATTACHED · ${project.tempoBpm} BPM",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioEmerald
                    )
                } else {
                    Text(
                        text = "PACKAGE SAVED · ${project.parsedGenerationType.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (project.hasAudioFile) {
                IconButton(onClick = onPlay) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play ${project.songTitle}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}
