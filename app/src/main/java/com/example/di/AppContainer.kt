package com.example.di

import android.content.Context
import com.example.data.ai.GeminiMusicService
import com.example.data.local.MusicProjectRepository
import com.example.data.local.PersonallyMusicDatabase
import com.example.data.preferences.StudioPreferences
import com.example.data.sync.LocalOnlyProjectSyncAdapter
import com.example.data.sync.ProjectSyncContract
import com.example.player.AudioPlayerController

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val database: PersonallyMusicDatabase by lazy {
        PersonallyMusicDatabase.getInstance(appContext)
    }

    val preferences: StudioPreferences by lazy {
        StudioPreferences(appContext)
    }

    val projectRepository: MusicProjectRepository by lazy {
        MusicProjectRepository(database.musicProjectDao(), appContext)
    }

    val projectSyncAdapter: ProjectSyncContract by lazy {
        LocalOnlyProjectSyncAdapter()
    }

    val geminiService: GeminiMusicService by lazy {
        GeminiMusicService()
    }

    val audioPlayer: AudioPlayerController by lazy {
        AudioPlayerController(appContext)
    }
}
