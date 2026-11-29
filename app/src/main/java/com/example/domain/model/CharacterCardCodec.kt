package com.example.domain.model

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.UUID
import java.util.zip.CRC32

/**
 * Spec-compliant SillyTavern / TavernAI Character Card V2 (and V1 fallback) JSON & PNG codec.
 * Supports reading/writing Base64 UTF-8 JSON inside standard PNG `tEXt` chunks (`chara` and `ccv3`)
 * with verified CRC32 checksums and zero external library dependencies.
 */
object CharacterCardCodec {
    private val PNG_SIGNATURE = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        coerceInputValues = true
    }

    @Serializable
    data class CharaCardV2(
        val spec: String = "chara_card_v2",
        @SerialName("spec_version") val specVersion: String = "2.0",
        val data: CharaCardV2Data
    )

    @Serializable
    data class CharaCardV2Data(
        val name: String = "",
        val description: String = "",
        val personality: String = "",
        val scenario: String = "",
        @SerialName("first_mes") val firstMes: String = "",
        @SerialName("mes_example") val mesExample: String = "",
        @SerialName("creator_notes") val creatorNotes: String = "",
        @SerialName("system_prompt") val systemPrompt: String = "",
        @SerialName("post_history_instructions") val postHistoryInstructions: String = "",
        @SerialName("alternate_greetings") val alternateGreetings: List<String> = emptyList(),
        val tags: List<String> = emptyList(),
        val creator: String = ""
    )

    @Serializable
    data class CharaCardV1(
        val name: String = "",
        val description: String = "",
        val personality: String = "",
        val scenario: String = "",
        @SerialName("first_mes") val firstMes: String = "",
        @SerialName("mes_example") val mesExample: String = "",
        @SerialName("creator_notes") val creatorNotes: String = "",
        @SerialName("system_prompt") val systemPrompt: String = "",
        @SerialName("post_history_instructions") val postHistoryInstructions: String = "",
        @SerialName("alternate_greetings") val alternateGreetings: List<String> = emptyList(),
        val tags: List<String> = emptyList(),
        val creator: String = ""
    )

    fun isPng(bytes: ByteArray): Boolean {
        if (bytes.size < PNG_SIGNATURE.size) return false
        for (i in PNG_SIGNATURE.indices) {
            if (bytes[i] != PNG_SIGNATURE[i]) return false
        }
        return true
    }

    fun exportV2Json(character: RoleplayCharacter): String {
        val v2 = CharaCardV2(
            data = CharaCardV2Data(
                name = character.name,
                description = character.description,
                personality = character.personality,
                scenario = character.scenario,
                firstMes = character.firstMessage,
                mesExample = character.exampleDialogue,
                creatorNotes = character.tagline,
                systemPrompt = character.systemPromptOverride,
                postHistoryInstructions = character.postHistoryInstructions,
                alternateGreetings = character.alternateGreetings.filter { it.isNotBlank() },
                tags = character.tags.filter { it.isNotBlank() },
                creator = character.creator.ifBlank { "LocalMind" }
            )
        )
        return json.encodeToString(v2)
    }

    fun parseJson(rawJson: String): Result<RoleplayCharacter> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.startsWith("{")) { "File is not a valid JSON character card." }
        val root = json.parseToJsonElement(trimmed).jsonObject
        val now = System.currentTimeMillis()
        if (root.containsKey("data") && root["data"] is JsonObject) {
            val v2 = json.decodeFromString<CharaCardV2>(trimmed)
            val d = v2.data
            require(d.name.isNotBlank()) { "Character card is missing a character name." }
            RoleplayCharacter(
                id = UUID.randomUUID().toString(),
                name = d.name.trim(),
                tagline = d.creatorNotes.trim().lines().firstOrNull().orEmpty().take(120),
                description = d.description.trim(),
                personality = d.personality.trim(),
                scenario = d.scenario.trim(),
                firstMessage = d.firstMes.trim(),
                alternateGreetings = d.alternateGreetings.map { it.trim() }.filter { it.isNotBlank() },
                exampleDialogue = d.mesExample.trim(),
                systemPromptOverride = d.systemPrompt.trim(),
                postHistoryInstructions = d.postHistoryInstructions.trim(),
                tags = d.tags.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
                creator = d.creator.trim(),
                isStarter = false,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        } else {
            val v1 = json.decodeFromString<CharaCardV1>(trimmed)
            require(v1.name.isNotBlank()) { "Character card is missing a character name." }
            RoleplayCharacter(
                id = UUID.randomUUID().toString(),
                name = v1.name.trim(),
                tagline = v1.creatorNotes.trim().lines().firstOrNull().orEmpty().take(120),
                description = v1.description.trim(),
                personality = v1.personality.trim(),
                scenario = v1.scenario.trim(),
                firstMessage = v1.firstMes.trim(),
                alternateGreetings = v1.alternateGreetings.map { it.trim() }.filter { it.isNotBlank() },
                exampleDialogue = v1.mesExample.trim(),
                systemPromptOverride = v1.systemPrompt.trim(),
                postHistoryInstructions = v1.postHistoryInstructions.trim(),
                tags = v1.tags.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
                creator = v1.creator.trim(),
                isStarter = false,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        }
    }

    /**
     * Reads embedded Base64 UTF-8 JSON from a SillyTavern/TavernAI PNG card (`tEXt` chunk
     * keyed by `ccv3` or `chara`).
     */
    fun extractCharaJsonFromPng(pngBytes: ByteArray): Result<String> = runCatching {
        require(isPng(pngBytes)) { "Selected file is not a valid PNG image." }
        var offset = PNG_SIGNATURE.size
        var charaPayload: String? = null
        var ccv3Payload: String? = null

        while (offset + 12 <= pngBytes.size) {
            val length = ByteBuffer.wrap(pngBytes, offset, 4).int
            require(length >= 0 && offset + 12L + length <= pngBytes.size) {
                "Corrupted PNG chunk structure."
            }
            val type = String(pngBytes, offset + 4, 4, StandardCharsets.US_ASCII)
            val dataStart = offset + 8

            if (type == "tEXt" && length > 0) {
                var nulIndex = -1
                for (i in dataStart until dataStart + length) {
                    if (pngBytes[i] == 0.toByte()) {
                        nulIndex = i
                        break
                    }
                }
                if (nulIndex > dataStart) {
                    val keyword = String(pngBytes, dataStart, nulIndex - dataStart, StandardCharsets.ISO_8859_1)
                    val valueStart = nulIndex + 1
                    val valueLen = (dataStart + length) - valueStart
                    if (valueLen > 0) {
                        val rawBase64 = String(pngBytes, valueStart, valueLen, StandardCharsets.ISO_8859_1).trim()
                        when (keyword.lowercase()) {
                            "ccv3" -> ccv3Payload = rawBase64
                            "chara" -> charaPayload = rawBase64
                        }
                    }
                }
            }
            if (type == "IEND") break
            offset += 12 + length
        }

        val chosen = ccv3Payload ?: charaPayload
            ?: error("No SillyTavern character metadata ('chara' or 'ccv3') found in this PNG.")
        val decoded = Base64.getMimeDecoder().decode(chosen)
        String(decoded, StandardCharsets.UTF_8)
    }

    /**
     * Embeds a Character Card V2 JSON string into a PNG image as a CRC32-signed `tEXt` chunk
     * keyed by `"chara"` right before `IEND`, stripping any stale `chara`/`ccv3` chunks.
     */
    fun embedCharaJsonIntoPng(pngBytes: ByteArray, v2Json: String): Result<ByteArray> = runCatching {
        require(isPng(pngBytes)) { "Base image must be a valid PNG." }
        val out = ByteArrayOutputStream(pngBytes.size + v2Json.length * 2)
        out.write(PNG_SIGNATURE)

        val encodedBase64 = Base64.getEncoder().encodeToString(v2Json.toByteArray(StandardCharsets.UTF_8))
        val textData = ByteArrayOutputStream().apply {
            write("chara".toByteArray(StandardCharsets.ISO_8859_1))
            write(0)
            write(encodedBase64.toByteArray(StandardCharsets.ISO_8859_1))
        }.toByteArray()

        var offset = PNG_SIGNATURE.size
        var inserted = false

        while (offset + 12 <= pngBytes.size) {
            val length = ByteBuffer.wrap(pngBytes, offset, 4).int
            require(length >= 0 && offset + 12L + length <= pngBytes.size) {
                "Corrupted PNG chunk structure."
            }
            val type = String(pngBytes, offset + 4, 4, StandardCharsets.US_ASCII)
            val dataStart = offset + 8
            val totalChunkBytes = 12 + length

            // Skip existing chara / ccv3 tEXt chunks so we replace cleanly
            var skipChunk = false
            if (type == "tEXt" && length > 0) {
                var nulIdx = -1
                for (i in dataStart until dataStart + length) {
                    if (pngBytes[i] == 0.toByte()) {
                        nulIdx = i
                        break
                    }
                }
                if (nulIdx > dataStart) {
                    val kw = String(pngBytes, dataStart, nulIdx - dataStart, StandardCharsets.ISO_8859_1).lowercase()
                    if (kw == "chara" || kw == "ccv3") {
                        skipChunk = true
                    }
                }
            }

            if (type == "IEND" && !inserted) {
                writePngChunk(out, "tEXt", textData)
                inserted = true
            }

            if (!skipChunk) {
                out.write(pngBytes, offset, totalChunkBytes)
            }
            offset += totalChunkBytes
            if (type == "IEND") break
        }

        if (!inserted) {
            writePngChunk(out, "tEXt", textData)
            writePngChunk(out, "IEND", ByteArray(0))
        }
        out.toByteArray()
    }

    private fun writePngChunk(out: ByteArrayOutputStream, type: String, data: ByteArray) {
        val typeBytes = type.toByteArray(StandardCharsets.US_ASCII)
        val lengthBytes = ByteBuffer.allocate(4).putInt(data.size).array()
        val crc = CRC32().apply {
            update(typeBytes)
            update(data)
        }
        val crcBytes = ByteBuffer.allocate(4).putInt(crc.value.toInt()).array()
        out.write(lengthBytes)
        out.write(typeBytes)
        out.write(data)
        out.write(crcBytes)
    }

    /**
     * Generates a tasteful 512x512 monogram portrait PNG when exporting a character without a photo.
     */
    fun createFallbackPortraitPng(name: String): ByteArray {
        val size = 512
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1F232A.toInt()
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF2F3846.toInt()
        }
        canvas.drawCircle(size / 2f, size / 2f, size * 0.34f, circlePaint)

        val initials = name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .map { it.first().uppercaseChar() }
            .joinToString("")
            .ifBlank { "LM" }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE8ECF2.toInt()
            textSize = 148f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bounds = Rect()
        textPaint.getTextBounds(initials, 0, initials.length, bounds)
        canvas.drawText(initials, size / 2f, size / 2f - bounds.exactCenterY(), textPaint)

        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        bitmap.recycle()
        return stream.toByteArray()
    }
}
