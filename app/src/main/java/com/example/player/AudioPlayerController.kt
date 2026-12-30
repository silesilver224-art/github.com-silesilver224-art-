package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.local.MusicProjectEntity
import com.example.util.FileStorageUtil
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "AudioPlayerController"

data class PlaybackUiState(
    val currentProject: MusicProjectEntity? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val fileInfo: String = "No audio file attached",
    val errorMessage: String? = null,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val queueCount: Int = 0
)

class AudioPlayerController(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var playableQueue: List<MusicProjectEntity> = emptyList()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startProgressPolling() else stopProgressPolling()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val dur = controller?.duration?.takeIf { it > 0L } ?: _state.value.durationMs
            _state.update { it.copy(durationMs = dur) }
            if (playbackState == Player.STATE_ENDED) {
                if (_state.value.hasNext) {
                    skipNext()
                } else {
                    _state.update { it.copy(isPlaying = false, positionMs = dur) }
                    stopProgressPolling()
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "Playback error", error)
            _state.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = "Unable to play this audio file (${error.errorCodeName}). Verify the file exists and is a supported format."
                )
            }
        }
    }

    init {
        connectController()
    }

    fun updateQueue(allProjects: List<MusicProjectEntity>) {
        playableQueue = allProjects.filter { FileStorageUtil.isPlayableAudioFile(it.audioPath) }
        val currentId = _state.value.currentProject?.id
        val idx = playableQueue.indexOfFirst { it.id == currentId }
        _state.update {
            it.copy(
                queueCount = playableQueue.size,
                hasPrevious = playableQueue.size > 1 && idx != -1,
                hasNext = playableQueue.size > 1 && idx != -1
            )
        }
    }

    private fun connectController(onReady: ((MediaController) -> Unit)? = null) {
        val existing = controller
        if (existing != null) {
            onReady?.invoke(existing)
            return
        }
        val token = SessionToken(context, ComponentName(context, StudioPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }
                .onSuccess { mc ->
                    controller = mc
                    mc.addListener(playerListener)
                    onReady?.invoke(mc)
                }
                .onFailure { e ->
                    Log.e(TAG, "Failed to connect MediaController", e)
                    _state.update { it.copy(errorMessage = "Audio playback engine could not start.") }
                }
        }, ContextCompat.getMainExecutor(context))
    }

    fun playProject(project: MusicProjectEntity, queueOverride: List<MusicProjectEntity>? = null) {
        if (queueOverride != null) {
            playableQueue = queueOverride.filter { FileStorageUtil.isPlayableAudioFile(it.audioPath) }
        }
        val path = project.audioPath
        if (!FileStorageUtil.isPlayableAudioFile(path)) {
            _state.update {
                it.copy(
                    currentProject = project,
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = 0L,
                    fileInfo = FileStorageUtil.getFileDetails(path),
                    errorMessage = "No playable audio file is attached to \"${project.songTitle}\". Import an audio file to play it."
                )
            }
            return
        }

        val file = File(path!!)
        val current = _state.value.currentProject
        if (current?.id == project.id && (controller?.mediaItemCount ?: 0) > 0) {
            togglePlayPause()
            return
        }

        connectController { mc ->
            val metadata = MediaMetadata.Builder()
                .setTitle(project.songTitle)
                .setArtist(project.artistName)
                .setGenre(project.genreDisplay)
                .build()

            val mediaItem = MediaItem.Builder()
                .setUri(Uri.fromFile(file))
                .setMediaId(project.id.toString())
                .setMediaMetadata(metadata)
                .build()

            val idx = playableQueue.indexOfFirst { it.id == project.id }
            val hasSiblings = playableQueue.size > 1 && idx != -1
            _state.update {
                it.copy(
                    currentProject = project,
                    positionMs = 0L,
                    durationMs = 0L,
                    fileInfo = FileStorageUtil.getFileDetails(path),
                    errorMessage = null,
                    queueCount = playableQueue.size,
                    hasPrevious = hasSiblings,
                    hasNext = hasSiblings
                )
            }
            mc.setMediaItem(mediaItem)
            mc.prepare()
            mc.play()
        }
    }

    fun skipNext() {
        val currentId = _state.value.currentProject?.id ?: return
        val next = computeAdjacentTrack(playableQueue, currentId, forward = true) ?: return
        playProject(next)
    }

    fun skipPrevious() {
        val currentId = _state.value.currentProject?.id ?: return
        if (_state.value.positionMs > 3000L) {
            seekTo(0L)
            return
        }
        val prev = computeAdjacentTrack(playableQueue, currentId, forward = false) ?: return
        playProject(prev)
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) {
            mc.pause()
        } else {
            if (mc.playbackState == Player.STATE_ENDED) {
                mc.seekTo(0L)
            }
            mc.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val mc = controller ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        mc.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun stopAndClear() {
        stopProgressPolling()
        controller?.stop()
        controller?.clearMediaItems()
        _state.value = PlaybackUiState(queueCount = playableQueue.size)
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun startProgressPolling() {
        stopProgressPolling()
        progressJob = scope.launch {
            while (true) {
                val mc = controller
                if (mc != null && mc.isPlaying) {
                    _state.update {
                        it.copy(
                            positionMs = mc.currentPosition.coerceAtLeast(0L),
                            durationMs = mc.duration.takeIf { d -> d > 0L } ?: it.durationMs
                        )
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
    }

    fun release() {
        stopProgressPolling()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }

    companion object {
        fun computeAdjacentTrack(
            queue: List<MusicProjectEntity>,
            currentId: Long,
            forward: Boolean
        ): MusicProjectEntity? {
            if (queue.size < 2) return null
            val idx = queue.indexOfFirst { it.id == currentId }
            if (idx == -1) return queue.firstOrNull()
            val targetIdx = if (forward) (idx + 1) % queue.size else (idx - 1 + queue.size) % queue.size
            return queue[targetIdx]
        }
    }
}
