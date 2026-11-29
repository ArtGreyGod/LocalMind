package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.room.withTransaction
import com.example.domain.model.CharacterCardCodec
import com.example.domain.model.RoleplayCharacter
import com.example.domain.model.RoleplayPersona
import com.example.domain.model.RoleplayPromptAssembler
import com.example.domain.model.RoleplayPromptPreset
import com.example.domain.model.RoleplayStarterCatalog
import com.example.ui.viewmodel.ChatRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID

class RoleplayRepository(
    private val context: Context,
    private val database: LocalMindDatabase
) {
    private val characterDao = database.roleplayCharacterDao()
    private val presetDao = database.roleplayPromptPresetDao()
    private val personaDao = database.roleplayPersonaDao()
    private val threadDao = database.chatThreadDao()
    private val messageDao = database.chatMessageDao()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val avatarDir: File by lazy {
        File(context.filesDir, "roleplay_avatars").apply { mkdirs() }
    }

    val characters: Flow<List<RoleplayCharacter>> = characterDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val promptPresets: Flow<List<RoleplayPromptPreset>> = presetDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val personas: Flow<List<RoleplayPersona>> = personaDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val roleplayThreads: Flow<List<ChatThreadEntity>> = threadDao.observeRoleplayThreads()

    suspend fun ensureSeeded() {
        if (presetDao.count() == 0) {
            presetDao.upsertAll(RoleplayStarterCatalog.defaultPromptPresets.map { it.toEntity() })
        }
        if (personaDao.count() == 0) {
            personaDao.upsert(RoleplayStarterCatalog.defaultPersona.toEntity())
        }
        if (characterDao.count() == 0) {
            characterDao.insertAllIgnore(RoleplayStarterCatalog.starterCharacters.map { it.toEntity() })
        }
    }

    suspend fun getCharacter(id: String): RoleplayCharacter? = characterDao.getById(id)?.toDomain()

    suspend fun getPromptPreset(id: String?): RoleplayPromptPreset? {
        if (!id.isNullOrBlank()) {
            presetDao.getById(id)?.let { return it.toDomain() }
        }
        return presetDao.getDefault()?.toDomain()
    }

    suspend fun getPersona(id: String?): RoleplayPersona? {
        if (!id.isNullOrBlank()) {
            personaDao.getById(id)?.let { return it.toDomain() }
        }
        return personaDao.getDefault()?.toDomain()
    }

    suspend fun saveCharacter(
        character: RoleplayCharacter,
        pickedAvatarUri: Uri? = null,
        clearAvatar: Boolean = false
    ): RoleplayCharacter {
        val now = System.currentTimeMillis()
        val existing = characterDao.getById(character.id)
        var resolvedAvatarPath = character.avatarPath ?: existing?.avatarPath

        if (clearAvatar) {
            deleteAvatarFileIfOwned(resolvedAvatarPath)
            resolvedAvatarPath = null
        } else if (pickedAvatarUri != null) {
            val savedPath = persistAvatarFromUri(pickedAvatarUri)
            if (savedPath != null) {
                if (resolvedAvatarPath != savedPath) {
                    deleteAvatarFileIfOwned(resolvedAvatarPath)
                }
                resolvedAvatarPath = savedPath
            }
        }

        val clean = character.copy(
            id = character.id.ifBlank { UUID.randomUUID().toString() },
            name = character.name.trim().ifEmpty { "Unnamed Character" },
            tagline = character.tagline.trim(),
            avatarPath = resolvedAvatarPath,
            description = character.description.trim(),
            personality = character.personality.trim(),
            scenario = character.scenario.trim(),
            firstMessage = character.firstMessage.trim(),
            alternateGreetings = character.alternateGreetings.map { it.trim() }.filter { it.isNotBlank() },
            exampleDialogue = character.exampleDialogue.trim(),
            systemPromptOverride = character.systemPromptOverride.trim(),
            postHistoryInstructions = character.postHistoryInstructions.trim(),
            tags = character.tags.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            creator = character.creator.trim(),
            updatedAtMillis = now
        )
        characterDao.upsert(clean.toEntity())
        return clean
    }

    suspend fun duplicateCharacter(source: RoleplayCharacter): RoleplayCharacter {
        val now = System.currentTimeMillis()
        val copiedAvatar = source.avatarPath?.let { path ->
            runCatching {
                val srcFile = File(path)
                if (srcFile.exists()) {
                    val dest = File(avatarDir, "${UUID.randomUUID()}.png")
                    srcFile.copyTo(dest, overwrite = true)
                    dest.absolutePath
                } else null
            }.getOrNull()
        }
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            name = "${source.name} (Copy)",
            avatarPath = copiedAvatar,
            isStarter = false,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        characterDao.upsert(copy.toEntity())
        return copy
    }

    suspend fun deleteCharacter(characterId: String) {
        val existing = characterDao.getById(characterId)
        database.withTransaction {
            threadDao.deleteByRoleplayCharacterId(characterId)
            characterDao.deleteById(characterId)
        }
        deleteAvatarFileIfOwned(existing?.avatarPath)
    }

    // --- Saveable RP System Prompt Library ---

    suspend fun savePromptPreset(preset: RoleplayPromptPreset): RoleplayPromptPreset {
        val now = System.currentTimeMillis()
        val clean = preset.copy(
            id = preset.id.ifBlank { UUID.randomUUID().toString() },
            name = preset.name.trim().ifEmpty { "Custom RP Prompt" },
            description = preset.description.trim(),
            systemPrompt = preset.systemPrompt.trim(),
            postHistoryInstructions = preset.postHistoryInstructions.trim(),
            updatedAtMillis = now
        )
        if (clean.isDefault) {
            database.withTransaction {
                presetDao.clearDefaultFlag()
                presetDao.upsert(clean.toEntity())
            }
        } else {
            presetDao.upsert(clean.toEntity())
        }
        return clean
    }

    suspend fun setDefaultPromptPreset(presetId: String) {
        presetDao.setDefault(presetId, System.currentTimeMillis())
    }

    suspend fun deletePromptPreset(presetId: String) {
        val target = presetDao.getById(presetId) ?: return
        presetDao.deleteById(presetId)
        if (target.isDefault) {
            val remaining = presetDao.count()
            if (remaining == 0) {
                presetDao.upsertAll(RoleplayStarterCatalog.defaultPromptPresets.map { it.toEntity() })
            }
        }
    }

    suspend fun restoreStarterPromptPresets() {
        presetDao.upsertAll(RoleplayStarterCatalog.defaultPromptPresets.map { it.toEntity() })
    }

    // --- User Personas ---

    suspend fun savePersona(
        persona: RoleplayPersona,
        pickedAvatarUri: Uri? = null,
        clearAvatar: Boolean = false
    ): RoleplayPersona {
        val now = System.currentTimeMillis()
        val existing = personaDao.getById(persona.id)
        var resolvedAvatarPath = persona.avatarPath ?: existing?.avatarPath

        if (clearAvatar) {
            deleteAvatarFileIfOwned(resolvedAvatarPath)
            resolvedAvatarPath = null
        } else if (pickedAvatarUri != null) {
            val saved = persistAvatarFromUri(pickedAvatarUri)
            if (saved != null) {
                if (resolvedAvatarPath != saved) deleteAvatarFileIfOwned(resolvedAvatarPath)
                resolvedAvatarPath = saved
            }
        }

        val clean = persona.copy(
            id = persona.id.ifBlank { UUID.randomUUID().toString() },
            name = persona.name.trim().ifEmpty { "User" },
            avatarPath = resolvedAvatarPath,
            description = persona.description.trim(),
            updatedAtMillis = now
        )
        if (clean.isDefault) {
            database.withTransaction {
                personaDao.clearDefaultFlag()
                personaDao.upsert(clean.toEntity())
            }
        } else {
            personaDao.upsert(clean.toEntity())
        }
        return clean
    }

    suspend fun setDefaultPersona(personaId: String) {
        personaDao.setDefault(personaId, System.currentTimeMillis())
    }

    suspend fun deletePersona(personaId: String) {
        val existing = personaDao.getById(personaId) ?: return
        personaDao.deleteById(personaId)
        deleteAvatarFileIfOwned(existing.avatarPath)
        if (personaDao.count() == 0) {
            personaDao.upsert(RoleplayStarterCatalog.defaultPersona.toEntity())
        }
    }

    // --- Roleplay Sessions ---

    suspend fun startRoleplaySession(
        character: RoleplayCharacter,
        persona: RoleplayPersona?,
        preset: RoleplayPromptPreset?,
        modelId: String?,
        modelName: String?
    ): ChatThreadEntity {
        val now = System.currentTimeMillis()
        val resolvedPersona = persona ?: personaDao.getDefault()?.toDomain()
        val resolvedPreset = preset
            ?: character.defaultPromptPresetId?.let { presetDao.getById(it)?.toDomain() }
            ?: presetDao.getDefault()?.toDomain()
        val userName = resolvedPersona?.name?.takeIf { it.isNotBlank() } ?: "User"

        val threadId = UUID.randomUUID().toString()
        val thread = ChatThreadEntity(
            id = threadId,
            workspaceId = null,
            title = character.name,
            lastModelId = modelId,
            lastModelName = modelName,
            roleplayCharacterId = character.id,
            roleplayPersonaId = resolvedPersona?.id,
            roleplayPromptPresetId = resolvedPreset?.id,
            roleplaySceneNote = null,
            createdAtMillis = now,
            updatedAtMillis = now
        )

        // Seed opening greeting + alternate greetings as swipeable revisions in turn 0!
        val greetings = buildList {
            if (character.firstMessage.isNotBlank()) add(character.firstMessage)
            addAll(character.alternateGreetings.filter { it.isNotBlank() })
        }

        val openingGroupId = UUID.randomUUID().toString()
        val greetingEntities = greetings.mapIndexed { idx, rawGreeting ->
            val resolvedText = RoleplayPromptAssembler.substituteMacros(
                text = rawGreeting,
                charName = character.name,
                userName = userName
            )
            ChatMessageEntity(
                id = UUID.randomUUID().toString(),
                threadId = threadId,
                turnOrder = 0,
                branchGroupId = openingGroupId,
                revisionIndex = idx,
                isActiveBranch = idx == 0,
                role = ChatRole.ASSISTANT.name,
                text = resolvedText,
                timestampMillis = now + idx
            )
        }

        database.withTransaction {
            threadDao.insert(thread)
            if (greetingEntities.isNotEmpty()) {
                messageDao.upsertAll(greetingEntities)
            }
        }
        return thread
    }

    suspend fun updateSessionRoleplaySettings(
        threadId: String,
        personaId: String?,
        promptPresetId: String?,
        sceneNote: String?
    ) {
        threadDao.updateRoleplaySettings(
            id = threadId,
            personaId = personaId,
            presetId = promptPresetId,
            sceneNote = sceneNote?.trim()?.takeIf { it.isNotEmpty() },
            updatedAt = System.currentTimeMillis()
        )
    }

    // --- SillyTavern PNG & JSON Import / Export ---

    suspend fun importCharacterCardBytes(bytes: ByteArray): Result<RoleplayCharacter> = withContext(Dispatchers.IO) {
        runCatching {
            val isPng = CharacterCardCodec.isPng(bytes)
            val jsonString = if (isPng) {
                CharacterCardCodec.extractCharaJsonFromPng(bytes).getOrThrow()
            } else {
                String(bytes, StandardCharsets.UTF_8)
            }
            val parsed = CharacterCardCodec.parseJson(jsonString).getOrThrow()
            val savedAvatarPath = if (isPng) persistAvatarBytes(bytes) else null
            val saved = parsed.copy(avatarPath = savedAvatarPath)
            characterDao.upsert(saved.toEntity())
            saved
        }
    }

    suspend fun exportCharacterAsJson(character: RoleplayCharacter): String = withContext(Dispatchers.IO) {
        CharacterCardCodec.exportV2Json(character)
    }

    suspend fun exportCharacterAsPng(character: RoleplayCharacter): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val basePng = character.avatarPath?.let { path ->
                val f = File(path)
                if (f.exists()) f.readBytes() else null
            }?.takeIf { CharacterCardCodec.isPng(it) }
                ?: CharacterCardCodec.createFallbackPortraitPng(character.name)

            val v2Json = CharacterCardCodec.exportV2Json(character)
            CharacterCardCodec.embedCharaJsonIntoPng(basePng, v2Json).getOrThrow()
        }
    }

    private suspend fun persistAvatarFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
            persistAvatarBytes(raw)
        }.getOrNull()
    }

    private fun persistAvatarBytes(rawBytes: ByteArray): String? = runCatching {
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
        val maxDim = 512
        val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1))
        val target = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            ).also { decoded.recycle() }
        } else {
            decoded
        }
        val dest = File(avatarDir, "${UUID.randomUUID()}.png")
        FileOutputStream(dest).use { out ->
            target.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        target.recycle()
        dest.absolutePath
    }.getOrNull()

    private fun deleteAvatarFileIfOwned(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val f = File(path)
            if (f.parentFile?.canonicalPath == avatarDir.canonicalPath && f.exists()) {
                f.delete()
            }
        }
    }

    // --- Entity <-> Domain Mappers ---

    private fun RoleplayCharacterEntity.toDomain(): RoleplayCharacter = RoleplayCharacter(
        id = id,
        name = name,
        tagline = tagline,
        avatarPath = avatarPath,
        description = description,
        personality = personality,
        scenario = scenario,
        firstMessage = firstMessage,
        alternateGreetings = runCatching { json.decodeFromString<List<String>>(alternateGreetingsJson) }.getOrDefault(emptyList()),
        exampleDialogue = exampleDialogue,
        systemPromptOverride = systemPromptOverride,
        postHistoryInstructions = postHistoryInstructions,
        defaultPromptPresetId = defaultPromptPresetId,
        tags = runCatching { json.decodeFromString<List<String>>(tagsJson) }.getOrDefault(emptyList()),
        creator = creator,
        isStarter = isStarter,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    private fun RoleplayCharacter.toEntity(): RoleplayCharacterEntity = RoleplayCharacterEntity(
        id = id,
        name = name,
        tagline = tagline,
        avatarPath = avatarPath,
        description = description,
        personality = personality,
        scenario = scenario,
        firstMessage = firstMessage,
        alternateGreetingsJson = json.encodeToString(alternateGreetings),
        exampleDialogue = exampleDialogue,
        systemPromptOverride = systemPromptOverride,
        postHistoryInstructions = postHistoryInstructions,
        defaultPromptPresetId = defaultPromptPresetId,
        tagsJson = json.encodeToString(tags),
        creator = creator,
        isStarter = isStarter,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    private fun RoleplayPromptPresetEntity.toDomain(): RoleplayPromptPreset = RoleplayPromptPreset(
        id = id,
        name = name,
        description = description,
        systemPrompt = systemPrompt,
        postHistoryInstructions = postHistoryInstructions,
        isBuiltIn = isBuiltIn,
        isDefault = isDefault,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    private fun RoleplayPromptPreset.toEntity(): RoleplayPromptPresetEntity = RoleplayPromptPresetEntity(
        id = id,
        name = name,
        description = description,
        systemPrompt = systemPrompt,
        postHistoryInstructions = postHistoryInstructions,
        isBuiltIn = isBuiltIn,
        isDefault = isDefault,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    private fun RoleplayPersonaEntity.toDomain(): RoleplayPersona = RoleplayPersona(
        id = id,
        name = name,
        avatarPath = avatarPath,
        description = description,
        isDefault = isDefault,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    private fun RoleplayPersona.toEntity(): RoleplayPersonaEntity = RoleplayPersonaEntity(
        id = id,
        name = name,
        avatarPath = avatarPath,
        description = description,
        isDefault = isDefault,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}
