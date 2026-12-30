package com.example.data.ai

import android.util.Log
import com.example.data.model.LyricsAction
import com.example.data.model.SongBlueprint
import com.example.data.model.SongIdeaOption
import com.example.data.model.TitleSuggestion
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiMusicService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"

private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class GeminiMusicService {

    private val blueprintSchema = Schema.obj(
        properties = mapOf(
            "songTitle" to Schema.string(description = "Original evocative song title"),
            "genre" to Schema.string(description = "Primary musical genre"),
            "subgenre" to Schema.string(description = "Specific subgenre or fusion style e.g. Roots Reggae, Alté Afrobeats, Lo-Fi Neo-Soul"),
            "mood" to Schema.string(description = "Emotional mood descriptor"),
            "recommendedVoice" to Schema.string(description = "Recommended singing voice e.g. Male Vocal, Female Vocal, Duet"),
            "musicPrompt" to Schema.string(description = "Detailed production prompt for music generation describing tempo, groove, instrumentation, vocal delivery, mix texture"),
            "lyrics" to Schema.string(description = "Complete original lyrics structured with [Intro], [Verse 1], [Chorus], [Verse 2], [Bridge], [Final Chorus], [Outro]"),
            "songStructure" to Schema.string(description = "Concise structure outline separated by bullets"),
            "artworkPrompt" to Schema.string(description = "Rich square 1:1 album cover art prompt with NO watermarks and NO text baked in"),
            "suggestedLanguages" to Schema.array(
                items = Schema.string(),
                description = "Recommended languages or mixed-language combinations"
            ),
            "suggestedInstruments" to Schema.array(
                items = Schema.string(),
                description = "Key instruments fitting the arrangement"
            ),
            "tempoBpm" to Schema.integer(description = "Recommended tempo in BPM between 55 and 180")
        )
    )

    private val directorSystemInstruction = content {
        text(
            "You are an expert AI Music Director for a personal music production studio. " +
                "Turn simple creative ideas into complete, original, copyright-safe music production blueprints. " +
                "Never copy or quote existing copyrighted lyrics. " +
                "Support English, Nigerian Pidgin, Jamaican Patois, Yoruba, Igbo, Hausa, Swahili, French, Spanish, Portuguese, and natural mixed-language lyrics. " +
                "Always write vivid, authentic, singable lyrics with clear [Intro], [Verse 1], [Chorus], [Verse 2], [Bridge], [Final Chorus], and [Outro] tags. " +
                "Keep artwork prompts purely visual, 1:1 album-cover ready, without watermarks or baked-in typography."
        )
    }

    private fun blueprintConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = blueprintSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryBlueprintModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = blueprintConfig(ThinkingLevel.LOW),
            systemInstruction = directorSystemInstruction
        )
    }

    private val fallbackBlueprintModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = blueprintConfig(ThinkingLevel.MINIMAL),
            systemInstruction = directorSystemInstruction
        )
    }

    private val primaryTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = textConfig(ThinkingLevel.LOW),
            systemInstruction = directorSystemInstruction
        )
    }

    private val fallbackTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = textConfig(ThinkingLevel.MINIMAL),
            systemInstruction = directorSystemInstruction
        )
    }

    private val titleIdeasSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Original catchy song or instrumental title"),
                        "hookIdea" to Schema.string(description = "One-sentence creative concept describing the emotion or vibe")
                    )
                ),
                description = "5 distinct original title and concept suggestions"
            )
        )
    )

    private val primaryTitleModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = titleIdeasSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = directorSystemInstruction
        )
    }

    private val fallbackTitleModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = titleIdeasSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = directorSystemInstruction
        )
    }

    private val threeIdeasSchema = Schema.obj(
        properties = mapOf(
            "ideas" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Unique memorable song title"),
                        "storyConcept" to Schema.string(description = "2-sentence original story or emotional concept"),
                        "shortDescription" to Schema.string(description = "Concise one-line pitch describing the vibe and hook"),
                        "suggestedGenre" to Schema.string(description = "Best matching primary genre"),
                        "suggestedSubgenre" to Schema.string(description = "Specific subgenre or fusion style"),
                        "suggestedMood" to Schema.string(description = "Dominant emotional mood"),
                        "suggestedTempoBpm" to Schema.integer(description = "Recommended tempo in BPM between 55 and 180")
                    )
                ),
                description = "Exactly 3 completely distinct, original song ideas"
            )
        )
    )

    private val primaryThreeIdeasModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = threeIdeasSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = directorSystemInstruction
        )
    }

    private val fallbackThreeIdeasModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = threeIdeasSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = directorSystemInstruction
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; trying fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; trying fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateSongBlueprint(
        idea: String,
        preferredLanguage: String,
        preferredVoice: String,
        preferredGenre: String? = null,
        preferredMood: String? = null,
        allowMixedLanguage: Boolean = true
    ): SongBlueprint {
        val prompt = buildString {
            appendLine("Create a complete, original music production blueprint for this idea:")
            appendLine(idea.trim())
            appendLine()
            appendLine("Preferences:")
            appendLine("- Primary language: $preferredLanguage")
            appendLine("- Allow natural mixed-language phrases: $allowMixedLanguage")
            appendLine("- Voice style preference: $preferredVoice")
            if (!preferredGenre.isNullOrBlank()) appendLine("- Preferred genre: $preferredGenre")
            if (!preferredMood.isNullOrBlank()) appendLine("- Preferred mood: $preferredMood")
            appendLine("Ensure all lyrics are 100% original and never reference copyrighted songs.")
        }

        val jsonText = runWithFallback(primaryBlueprintModel, fallbackBlueprintModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) error("Gemini returned an empty blueprint. Please try again.")
        val json = JSONObject(jsonText)
        val langs = json.optJSONArray("suggestedLanguages")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        }.orEmpty().ifEmpty { listOf(preferredLanguage) }

        val instruments = json.optJSONArray("suggestedInstruments")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        }.orEmpty()

        return SongBlueprint(
            songTitle = json.optString("songTitle").ifBlank { "Untitled Studio Project" },
            genre = json.optString("genre").ifBlank { preferredGenre ?: "Pop" },
            subgenre = json.optString("subgenre"),
            mood = json.optString("mood").ifBlank { preferredMood ?: "Emotional" },
            recommendedVoice = json.optString("recommendedVoice").ifBlank { preferredVoice },
            musicPrompt = json.optString("musicPrompt"),
            lyrics = json.optString("lyrics"),
            songStructure = json.optString("songStructure")
                .ifBlank { "Intro • Verse 1 • Chorus • Verse 2 • Bridge • Final Chorus • Outro" },
            artworkPrompt = json.optString("artworkPrompt"),
            suggestedLanguages = langs,
            suggestedInstruments = instruments,
            tempoBpm = json.optInt("tempoBpm", 92).coerceIn(55, 180)
        )
    }

    suspend fun streamLyricsEdit(
        action: LyricsAction,
        currentLyrics: String,
        topic: String,
        genre: String,
        mood: String,
        language: String,
        onPartial: (String) -> Unit
    ): String {
        val prompt = buildString {
            appendLine("Task: ${action.label}")
            appendLine("Instructions: ${action.instruction}")
            appendLine("Genre: $genre | Mood: $mood | Language: $language")
            if (topic.isNotBlank()) appendLine("Theme / Idea: $topic")
            if (currentLyrics.isNotBlank()) {
                appendLine()
                appendLine("Current lyrics:")
                appendLine(currentLyrics)
            }
            appendLine()
            appendLine("Return ONLY the finished original lyrics with section headers like [Intro], [Verse 1], [Chorus], [Verse 2], [Bridge], [Final Chorus], [Outro]. No preamble or markdown fences.")
        }

        val full = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (full.isBlank()) error("Model returned empty lyrics. Please try again.")
        return full.trim()
    }

    suspend fun generateMusicPrompt(
        title: String,
        description: String,
        genre: String,
        mood: String,
        language: String,
        voiceOrInstrumental: String,
        instruments: List<String>,
        tempoBpm: Int,
        isInstrumental: Boolean
    ): String {
        val prompt = buildString {
            if (isInstrumental) {
                appendLine("Write one rich, studio-ready INSTRUMENTAL music-generation prompt with NO vocals, NO singing, NO humming.")
            } else {
                appendLine("Write one rich, studio-ready music-generation prompt for a full song with vocals.")
            }
            if (title.isNotBlank()) appendLine("Title: $title")
            if (description.isNotBlank()) appendLine("Idea: $description")
            appendLine("Genre: $genre | Mood: $mood | Tempo: $tempoBpm BPM")
            if (!isInstrumental) appendLine("Language: $language | Vocal style: $voiceOrInstrumental")
            if (instruments.isNotEmpty()) appendLine("Instruments: ${instruments.joinToString(", ")}")
            appendLine("Return only the polished prompt paragraph (2-4 sentences).")
        }
        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString().trim()
        }.ifBlank { error("Model returned an empty prompt.") }
    }

    suspend fun generateArtworkPrompt(
        title: String,
        genre: String,
        mood: String,
        lyricsSnippet: String
    ): String {
        val prompt = buildString {
            appendLine("Write a concise, visually striking 1:1 square album cover artwork prompt.")
            appendLine("Song title context: ${title.ifBlank { "Untitled Track" }}")
            appendLine("Genre: $genre | Mood: $mood")
            if (lyricsSnippet.isNotBlank()) {
                appendLine("Lyrics excerpt:")
                appendLine(lyricsSnippet.take(700))
            }
            appendLine("Requirements: high-resolution editorial or painterly aesthetic, evocative lighting, NO text/letters baked into the image, NO watermarks, NO logos. Return only the prompt.")
        }
        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString().trim()
        }.ifBlank { error("Model returned an empty artwork prompt.") }
    }

    suspend fun generateSongIdeasAndTitles(
        seedIdea: String,
        genre: String,
        mood: String,
        language: String,
        isInstrumental: Boolean
    ): List<TitleSuggestion> {
        val kind = if (isInstrumental) "instrumental track (no vocals)" else "vocal song"
        val prompt = buildString {
            appendLine("Suggest 5 distinct, original titles and one-sentence concept hooks for a $kind.")
            if (seedIdea.isNotBlank()) appendLine("User's idea: ${seedIdea.trim()}")
            if (genre.isNotBlank()) appendLine("Genre: $genre")
            if (mood.isNotBlank()) appendLine("Mood: $mood")
            if (!isInstrumental && language.isNotBlank()) appendLine("Language: $language")
            appendLine("Make every title memorable, original, and copyright-safe.")
        }
        val jsonText = runWithFallback(primaryTitleModel, fallbackTitleModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) error("Model returned no title suggestions. Please try again.")
        val arr = JSONObject(jsonText).optJSONArray("suggestions") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val title = obj.optString("title").trim()
            if (title.isBlank()) null
            else TitleSuggestion(title = title, hookIdea = obj.optString("hookIdea").trim())
        }
    }

    suspend fun generateThreeSongIdeas(
        previousTitles: List<String> = emptyList(),
        genreHint: String = "",
        moodHint: String = ""
    ): List<SongIdeaOption> {
        val prompt = buildString {
            appendLine("Generate EXACTLY 3 completely different, original, copyright-safe song ideas across varied themes and emotions.")
            appendLine("Include diverse musical storytelling (e.g. heartache, triumph, friendship, resilience, nostalgia, romance, midnight reflection).")
            if (genreHint.isNotBlank()) appendLine("Optional genre inspiration: $genreHint")
            if (moodHint.isNotBlank()) appendLine("Optional mood inspiration: $moodHint")
            if (previousTitles.isNotEmpty()) {
                appendLine("Do NOT repeat or closely resemble any of these previous titles: ${previousTitles.joinToString(", ")}")
            }
            appendLine("Each idea must include: title, storyConcept (2 vivid sentences), shortDescription (1 catchy line), suggestedGenre, suggestedSubgenre, suggestedMood, and suggestedTempoBpm (55-180).")
        }

        val jsonText = runWithFallback(primaryThreeIdeasModel, fallbackThreeIdeasModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) error("Gemini returned empty song ideas. Please try again.")
        val arr = JSONObject(jsonText).optJSONArray("ideas") ?: return emptyList()
        val timestamp = System.currentTimeMillis()
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val title = obj.optString("title").trim()
            if (title.isBlank()) null
            else SongIdeaOption(
                id = "idea_${timestamp}_$i",
                title = title,
                storyConcept = obj.optString("storyConcept").trim(),
                shortDescription = obj.optString("shortDescription").trim(),
                suggestedGenre = obj.optString("suggestedGenre").trim().ifBlank { "Afrobeats" },
                suggestedSubgenre = obj.optString("suggestedSubgenre").trim(),
                suggestedMood = obj.optString("suggestedMood").trim().ifBlank { "Emotional" },
                suggestedTempoBpm = obj.optInt("suggestedTempoBpm", 96).coerceIn(55, 180)
            )
        }.take(3)
    }

    suspend fun regenerateLyricsSection(
        sectionTag: String,
        currentLyrics: String,
        songTitle: String,
        storyConcept: String,
        genre: String,
        mood: String,
        language: String,
        allowMixedLanguage: Boolean,
        vocalStyle: String
    ): String {
        val prompt = buildString {
            appendLine("Rewrite ONLY the $sectionTag section for this original song.")
            appendLine("Title: ${songTitle.ifBlank { "Untitled Song" }}")
            if (storyConcept.isNotBlank()) appendLine("Story/Concept: $storyConcept")
            appendLine("Genre: $genre | Mood: $mood | Vocal: $vocalStyle")
            appendLine("Language: $language | Allow mixed-language hooks: $allowMixedLanguage")
            if (currentLyrics.isNotBlank()) {
                appendLine()
                appendLine("Full song context:")
                appendLine(currentLyrics.take(1800))
            }
            appendLine()
            appendLine("Return ONLY the header $sectionTag followed by the new singable lines for that section (4 to 8 lines). No explanations, no other sections, no markdown fences.")
        }
        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString().trim()
        }.ifBlank { error("Model returned an empty section. Please try again.") }
    }

    fun readableError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            e is TimeoutCancellationException -> "Request timed out. Check your connection and try again."
            "app check" in lower || "403" in lower -> "AI authentication check failed (HTTP 403). Make sure Firebase App Check is registered and try again."
            "blaze" in lower || "billing" in lower -> "AI artwork generation requires a Firebase Blaze billing plan. Text & prompt generation remain free."
            e is QuotaExceededException || "429" in lower || "quota" in lower -> "Free-tier quota reached right now. Please wait a moment and try again."
            "network" in lower || "unable to resolve host" in lower -> "No internet connection detected. Saved projects remain available offline."
            raw.isNotBlank() -> raw
            else -> "AI request failed. Please try again."
        }
    }
}
