package com.example.data.sync

import com.example.data.local.MusicProjectEntity

/**
 * Current synchronization state for the optional cloud sync layer.
 * Personally Music keeps local Room storage as the primary source of truth.
 */
enum class CloudSyncAvailability {
    LOCAL_ONLY_ACTIVE,
    READY_FOR_PROVISIONING
}

/**
 * Schema-aligned representation of a music project safe for Firestore storage.
 * Device-local file paths (`audioPath`, `artworkPath`) are intentionally excluded
 * so private storage paths are never uploaded to the cloud.
 */
data class CloudProjectPayload(
    val userId: String,
    val localProjectId: Long,
    val songTitle: String,
    val artistName: String,
    val genre: String,
    val subgenre: String,
    val mood: String,
    val language: String,
    val voiceStyle: String,
    val description: String,
    val lyrics: String,
    val songStructure: String,
    val musicPrompt: String,
    val artworkPrompt: String,
    val instruments: String,
    val tempoBpm: Int,
    val generationType: String,
    val clientUpdatedAtMs: Long
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "localProjectId" to localProjectId,
        "songTitle" to songTitle,
        "artistName" to artistName,
        "genre" to genre,
        "subgenre" to subgenre,
        "mood" to mood,
        "language" to language,
        "voiceStyle" to voiceStyle,
        "description" to description,
        "lyrics" to lyrics,
        "songStructure" to songStructure,
        "musicPrompt" to musicPrompt,
        "artworkPrompt" to artworkPrompt,
        "instruments" to instruments,
        "tempoBpm" to tempoBpm,
        "generationType" to generationType,
        "clientUpdatedAtMs" to clientUpdatedAtMs
    )
}

object CloudProjectMapper {
    const val MAX_SHORT_FIELD = 160
    const val MAX_PROMPT_FIELD = 4_000
    const val MAX_LYRICS_FIELD = 20_000

    /**
     * Maps a local Room [MusicProjectEntity] to a validated [CloudProjectPayload]
     * matching the draft `firestore.rules` constraints.
     *
     * Throws [IllegalArgumentException] if [userId] is blank (fail-fast auth guard).
     */
    fun fromEntity(entity: MusicProjectEntity, userId: String): CloudProjectPayload {
        val cleanUid = userId.trim()
        require(cleanUid.isNotEmpty()) { "Authenticated userId is required for cloud sync." }
        return CloudProjectPayload(
            userId = cleanUid,
            localProjectId = entity.id,
            songTitle = entity.songTitle.trim().ifBlank { "Untitled Song" }.take(MAX_SHORT_FIELD),
            artistName = entity.artistName.trim().ifBlank { "My Studio" }.take(MAX_SHORT_FIELD),
            genre = entity.genre.trim().ifBlank { "Pop" }.take(80),
            subgenre = entity.subgenre.trim().take(80),
            mood = entity.mood.trim().ifBlank { "Emotional" }.take(80),
            language = entity.language.trim().ifBlank { "English" }.take(120),
            voiceStyle = entity.voiceStyle.trim().ifBlank { "Auto / Best Fit" }.take(80),
            description = entity.description.trim().take(MAX_PROMPT_FIELD),
            lyrics = entity.lyrics.take(MAX_LYRICS_FIELD),
            songStructure = entity.songStructure.trim().take(1_000),
            musicPrompt = entity.musicPrompt.trim().take(MAX_PROMPT_FIELD),
            artworkPrompt = entity.artworkPrompt.trim().take(MAX_PROMPT_FIELD),
            instruments = entity.instruments.trim().take(1_000),
            tempoBpm = entity.tempoBpm.coerceIn(40, 220),
            generationType = entity.generationType.take(40),
            clientUpdatedAtMs = entity.updatedAt
        )
    }
}

/**
 * Abstraction for optional Firestore synchronization.
 * When Firestore and Google Sign-In are later approved and enabled, a Firestore-backed
 * implementation can be plugged in without changing Room or UI screens.
 */
interface ProjectSyncContract {
    val availability: CloudSyncAvailability
    val statusSummary: String

    suspend fun pushProject(entity: MusicProjectEntity, userId: String): Result<Unit>
    suspend fun deleteRemoteProject(localProjectId: Long, userId: String): Result<Unit>
}

/**
 * Safe default no-op implementation used while the app operates in free local-only Room mode.
 * Performs zero network requests and incurs zero cloud charges.
 */
class LocalOnlyProjectSyncAdapter : ProjectSyncContract {
    override val availability: CloudSyncAvailability = CloudSyncAvailability.LOCAL_ONLY_ACTIVE
    override val statusSummary: String = "Local Room storage active · Optional Firestore sync not enabled"

    override suspend fun pushProject(entity: MusicProjectEntity, userId: String): Result<Unit> =
        Result.success(Unit)

    override suspend fun deleteRemoteProject(localProjectId: Long, userId: String): Result<Unit> =
        Result.success(Unit)
}
