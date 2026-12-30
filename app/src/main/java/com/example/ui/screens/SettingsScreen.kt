package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.model.MusicPackageFormatter
import com.example.data.model.StudioOptions
import com.example.data.model.ThemeMode
import com.example.data.model.VoicePreference
import com.example.ui.components.HorizontalChipSelector
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioCard
import com.example.ui.theme.StudioEmerald
import com.example.util.FileStorageUtil
import com.example.viewmodel.SettingsViewModel

@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val storage by settingsViewModel.storageSummary.collectAsStateWithLifecycle()
    val feedback by settingsViewModel.feedback.collectAsStateWithLifecycle()

    var artistDraft by remember(settings.artistName) { mutableStateOf(settings.artistName) }

    LaunchedEffect(Unit) {
        settingsViewModel.refreshStorage()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Personal studio defaults, local storage & privacy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        feedback?.let { msg ->
            item {
                StatusBanner(
                    message = msg,
                    isError = false,
                    onDismiss = settingsViewModel::clearFeedback
                )
            }
        }

        // Theme & Identity
        item {
            StudioCard {
                Text("Appearance & Artist Profile", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                Text("App Theme", style = MaterialTheme.typography.titleSmall)
                HorizontalChipSelector(
                    options = ThemeMode.entries.map { it.label },
                    selected = settings.themeMode.label,
                    onSelected = { label ->
                        ThemeMode.entries.firstOrNull { it.label == label }?.let(settingsViewModel::setThemeMode)
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = artistDraft,
                    onValueChange = { artistDraft = it },
                    label = { Text("Default Artist / Producer Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { settingsViewModel.setArtistName(artistDraft) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_save_artist_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Name")
                }
            }
        }

        // Studio Defaults
        item {
            StudioCard {
                Text("Studio Defaults", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                Text("Default Language", style = MaterialTheme.typography.titleSmall)
                HorizontalChipSelector(
                    options = StudioOptions.languages,
                    selected = settings.defaultLanguage,
                    onSelected = settingsViewModel::setDefaultLanguage
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("Default Singing Voice", style = MaterialTheme.typography.titleSmall)
                HorizontalChipSelector(
                    options = VoicePreference.entries.map { it.label },
                    selected = settings.defaultVoice.label,
                    onSelected = { label ->
                        VoicePreference.entries.firstOrNull { it.label == label }?.let(settingsViewModel::setDefaultVoice)
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("Default Target Duration", style = MaterialTheme.typography.titleSmall)
                HorizontalChipSelector(
                    options = StudioOptions.durationSecondsOptions.map { MusicPackageFormatter.formatDurationLabel(it) },
                    selected = MusicPackageFormatter.formatDurationLabel(settings.defaultDurationSeconds),
                    onSelected = { label ->
                        StudioOptions.durationSecondsOptions
                            .firstOrNull { MusicPackageFormatter.formatDurationLabel(it) == label }
                            ?.let(settingsViewModel::setDefaultDurationSeconds)
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Used as the starting target length in new Vocal Guide and Instrumental packages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Free AI & Local Privacy
        item {
            StudioCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = StudioEmerald,
                        modifier = Modifier.width(20.dp).height(20.dp)
                    )
                    Text("Free AI & Local Privacy", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(10.dp))
                StatusCheckRow(
                    label = "AI Writing & Direction",
                    badge = "FREE TIER",
                    detail = "Titles, lyrics, music prompts, and artwork prompts run via Firebase AI Logic with App Check. No API keys or billing required."
                )
                Spacer(modifier = Modifier.height(10.dp))
                StatusCheckRow(
                    label = "Audio Generation Backend",
                    badge = "REMOVED",
                    detail = "No cloud audio servers, external GPU workers, or paid music APIs are connected. Export your completed text packages anywhere."
                )
                Spacer(modifier = Modifier.height(10.dp))
                StatusCheckRow(
                    label = "Audio Playback & Artwork",
                    badge = "ON-DEVICE",
                    detail = "Import your own audio tracks (SAF) and cover images (Photo Picker) to play and organize projects completely offline."
                )
                Spacer(modifier = Modifier.height(10.dp))
                StatusCheckRow(
                    label = "Project Storage & Sync",
                    badge = "ROOM LOCAL",
                    detail = "Projects save locally in Room on this device. Optional Firestore sync is prepared (draft rules & schema ready) with no paid billing enabled."
                )
            }
        }

        // Storage Info
        item {
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Local Storage", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = settingsViewModel::refreshStorage,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh storage")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Refresh")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                StorageRow("Total Private Usage", FileStorageUtil.formatBytes(storage.totalBytes))
                StorageRow("Imported Local Audio", FileStorageUtil.formatBytes(storage.audioBytes))
                StorageRow("Saved Cover Artwork", FileStorageUtil.formatBytes(storage.artworkBytes))
                StorageRow("Room Database", FileStorageUtil.formatBytes(storage.databaseBytes))
            }
        }

        // About
        item {
            StudioCard {
                Text("About Personally Music", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Version ${BuildConfig.VERSION_NAME} · Guided AI song-creation workflow studio built natively with Kotlin, Jetpack Compose, Material 3, Room, DataStore, Media3 ExoPlayer, and Firebase AI Logic.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Private by design — no ads, no subscriptions, no cloud music billing, and no hardcoded secrets.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun StatusCheckRow(label: String, badge: String, detail: String) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = StudioEmerald,
                    modifier = Modifier.width(14.dp).height(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(badge, style = MaterialTheme.typography.labelSmall, color = StudioEmerald)
            }
        }
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StorageRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 28.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
