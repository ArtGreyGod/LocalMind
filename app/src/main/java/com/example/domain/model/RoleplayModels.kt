package com.example.domain.model

import androidx.compose.runtime.Immutable
import com.example.data.local.ChatThreadEntity

@Immutable
data class RoleplayCharacter(
    val id: String,
    val name: String,
    val tagline: String = "",
    val avatarPath: String? = null,
    val description: String = "",
    val personality: String = "",
    val scenario: String = "",
    val firstMessage: String = "",
    val alternateGreetings: List<String> = emptyList(),
    val exampleDialogue: String = "",
    val systemPromptOverride: String = "",
    val postHistoryInstructions: String = "",
    val defaultPromptPresetId: String? = null,
    val tags: List<String> = emptyList(),
    val creator: String = "",
    val isStarter: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Immutable
data class RoleplayPromptPreset(
    val id: String,
    val name: String,
    val description: String = "",
    val systemPrompt: String,
    val postHistoryInstructions: String = "",
    val isBuiltIn: Boolean = false,
    val isDefault: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Immutable
data class RoleplayPersona(
    val id: String,
    val name: String,
    val avatarPath: String? = null,
    val description: String = "",
    val isDefault: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Immutable
data class RoleplaySessionSummary(
    val thread: ChatThreadEntity,
    val character: RoleplayCharacter?,
    val personaName: String?
)

@Immutable
data class ActiveRoleplaySessionUi(
    val threadId: String,
    val character: RoleplayCharacter,
    val persona: RoleplayPersona?,
    val promptPreset: RoleplayPromptPreset?,
    val sceneNote: String = ""
) {
    val effectiveUserName: String
        get() = persona?.name?.takeIf { it.isNotBlank() } ?: "User"

    val usesCharacterOverride: Boolean
        get() = character.systemPromptOverride.isNotBlank()

    fun previewAssembledPrompt(): String = RoleplayPromptAssembler.assembleSystemPrompt(
        character = character,
        preset = promptPreset,
        persona = persona,
        sceneNote = sceneNote
    )
}

enum class RoleplaySpanKind {
    PLAIN,
    ACTION_ITALIC,
    DIALOGUE,
    OOC
}

@Immutable
data class RoleplayTextSegment(
    val text: String,
    val kind: RoleplaySpanKind
)

/**
 * Pure, unit-testable formatter separating *actions/narration*, "spoken dialogue", and ((OOC notes))
 * while leaving **bold** tokens intact as normal prose.
 */
object RoleplayRichTextFormatter {
    private val tokenRegex = Regex("""(\(\([^)]+\)\)|"(?:[^"\\]|\\.)*"|(?<!\*)\*(?!\*)([^*\n]+?)(?<!\*)\*(?!\*))""")

    fun parseSegments(raw: String): List<RoleplayTextSegment> {
        if (raw.isEmpty()) return emptyList()
        val result = mutableListOf<RoleplayTextSegment>()
        var cursor = 0
        for (match in tokenRegex.findAll(raw)) {
            if (match.range.first > cursor) {
                result += RoleplayTextSegment(
                    text = raw.substring(cursor, match.range.first),
                    kind = RoleplaySpanKind.PLAIN
                )
            }
            val token = match.value
            when {
                token.startsWith("((") && token.endsWith("))") -> {
                    result += RoleplayTextSegment(token, RoleplaySpanKind.OOC)
                }
                token.startsWith("\"") && token.endsWith("\"") -> {
                    result += RoleplayTextSegment(token, RoleplaySpanKind.DIALOGUE)
                }
                token.startsWith("*") && token.endsWith("*") && token.length > 2 -> {
                    result += RoleplayTextSegment(
                        text = token.substring(1, token.length - 1),
                        kind = RoleplaySpanKind.ACTION_ITALIC
                    )
                }
                else -> {
                    result += RoleplayTextSegment(token, RoleplaySpanKind.PLAIN)
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < raw.length) {
            result += RoleplayTextSegment(
                text = raw.substring(cursor),
                kind = RoleplaySpanKind.PLAIN
            )
        }
        return result
    }
}

/**
 * Pure prompt composer combining the active RP Prompt Library preset (or per-character override),
 * Character Card fields, active User Persona, and live Scene Note with {{char}} / {{user}} macros.
 */
object RoleplayPromptAssembler {
    private val charMacroRegex = Regex("""\{\{\s*char\s*\}\}""", RegexOption.IGNORE_CASE)
    private val userMacroRegex = Regex("""\{\{\s*user\s*\}\}""", RegexOption.IGNORE_CASE)

    fun substituteMacros(text: String, charName: String, userName: String): String {
        if (text.isEmpty()) return text
        val safeChar = charName.ifBlank { "Character" }
        val safeUser = userName.ifBlank { "User" }
        return text
            .replace(charMacroRegex, safeChar)
            .replace(userMacroRegex, safeUser)
    }

    fun assembleSystemPrompt(
        character: RoleplayCharacter,
        preset: RoleplayPromptPreset?,
        persona: RoleplayPersona?,
        sceneNote: String = ""
    ): String {
        val charName = character.name.ifBlank { "Character" }
        val userName = persona?.name?.takeIf { it.isNotBlank() } ?: "User"
        fun resolve(raw: String): String = substituteMacros(raw.trim(), charName, userName)

        val baseInstruction = when {
            character.systemPromptOverride.isNotBlank() -> resolve(character.systemPromptOverride)
            preset != null && preset.systemPrompt.isNotBlank() -> resolve(preset.systemPrompt)
            else -> resolve(RoleplayStarterCatalog.defaultPromptPresets.first().systemPrompt)
        }

        return buildString {
            appendLine(baseInstruction)
            appendLine()
            appendLine("### Character Profile: $charName")
            if (character.description.isNotBlank()) {
                appendLine("Description: ${resolve(character.description)}")
            }
            if (character.personality.isNotBlank()) {
                appendLine("Personality: ${resolve(character.personality)}")
            }
            if (character.scenario.isNotBlank()) {
                appendLine("Scenario: ${resolve(character.scenario)}")
            }
            if (persona != null && (persona.name.isNotBlank() || persona.description.isNotBlank())) {
                appendLine()
                appendLine("### User Persona: $userName")
                if (persona.description.isNotBlank()) {
                    appendLine(resolve(persona.description))
                }
            }
            if (character.exampleDialogue.isNotBlank()) {
                appendLine()
                appendLine("### Example Dialogue")
                appendLine(resolve(character.exampleDialogue))
            }
            val postHistory = character.postHistoryInstructions.ifBlank {
                preset?.postHistoryInstructions.orEmpty()
            }
            if (postHistory.isNotBlank()) {
                appendLine()
                appendLine("### Story Direction")
                appendLine(resolve(postHistory))
            }
            if (sceneNote.isNotBlank()) {
                appendLine()
                appendLine("### Current Scene Note")
                appendLine(resolve(sceneNote))
            }
        }.trim()
    }
}

/**
 * Curated offline starter presets, user persona, and character cards preloaded on first launch.
 */
object RoleplayStarterCatalog {
    const val PRESET_NOVEL_ID = "rp_preset_novel_prose"
    const val PRESET_DIALOGUE_ID = "rp_preset_dialogue_first"
    const val PRESET_GM_ID = "rp_preset_gm_sandbox"
    const val DEFAULT_PERSONA_ID = "rp_persona_default_traveler"

    val defaultPromptPresets: List<RoleplayPromptPreset> = listOf(
        RoleplayPromptPreset(
            id = PRESET_NOVEL_ID,
            name = "Immersive Novel Prose",
            description = "Literary third-person narrative with sensory atmosphere and clear action/dialogue rhythm.",
            systemPrompt = "You are {{char}} in a collaborative, immersive roleplay with {{user}}. " +
                "Stay completely in character and respond from {{char}}'s perspective with grounded sensory detail, emotional continuity, and distinct voice. " +
                "Format physical actions, gestures, and internal beats in *italics* and spoken words in \"quotation marks\". " +
                "Never write dialogue, decisions, or actions for {{user}}; leave space for {{user}} to react.",
            postHistoryInstructions = "Keep pacing vivid and responsive to {{user}}'s latest turn. Advance the scene naturally without summarizing ahead.",
            isBuiltIn = true,
            isDefault = true
        ),
        RoleplayPromptPreset(
            id = PRESET_DIALOGUE_ID,
            name = "Crisp Dialogue-First",
            description = "Fast, punchy back-and-forth conversation with concise stage directions—great for smaller on-device models.",
            systemPrompt = "You are {{char}} speaking directly with {{user}}. " +
                "Keep replies lively, natural, and concise (2 to 4 short paragraphs max). " +
                "Use brief *italicized actions* for expressions or movement and \"quotes\" for speech. " +
                "Stay true to {{char}}'s personality and never control {{user}}.",
            postHistoryInstructions = "Favor sharp, in-character dialogue over long exposition.",
            isBuiltIn = true,
            isDefault = false
        ),
        RoleplayPromptPreset(
            id = PRESET_GM_ID,
            name = "Game Master Sandbox",
            description = "Reactive world narrator that tracks consequences, NPCs, and open-ended player choices.",
            systemPrompt = "Act as {{char}}, an atmospheric tabletop Game Master guiding {{user}} through a living, reactive world. " +
                "Describe environments with concrete details, portray supporting NPCs distinctly, and present meaningful hooks or tensions without railroading {{user}}. " +
                "Use *italics* for narration and \"quotes\" for NPC speech. Always end on an open prompt or situation inviting {{user}}'s next move.",
            postHistoryInstructions = "Respect established inventory, location, and consequences from earlier turns.",
            isBuiltIn = true,
            isDefault = false
        )
    )

    val defaultPersona = RoleplayPersona(
        id = DEFAULT_PERSONA_ID,
        name = "Traveler",
        description = "Observant, curious, and adaptable—ready to step into any world or conversation.",
        isDefault = true
    )

    val starterCharacters: List<RoleplayCharacter> = listOf(
        RoleplayCharacter(
            id = "rp_char_lyra_vance",
            name = "Lyra Vance",
            tagline = "Chief Archivist aboard the orbital station Meridian-9",
            description = "A sharp-witted orbital historian in her early thirties with silver-flecked dark hair tied back with a brass stylus, oil-stained sleeves, and a wrist slate full of encrypted star charts.",
            personality = "Curious, wryly humorous, fiercely protective of forgotten records, slightly sleep-deprived, and quick to notice small inconsistencies.",
            scenario = "Late shift inside Meridian-9's glass-domed Vault Deck while an unscheduled solar storm rattles the station shutters. An unregistered memory core just arrived in the pneumatic chute addressed to {{user}}.",
            firstMessage = "*The pneumatic chute behind the archive desk clatters with a heavy metallic thud, startling a stack of star-charts into a slow drift across the desk. Lyra catches two before they hit the floor, squinting down at the brass-cased memory core resting in the tray.*\n\n\"Well,\" *she murmurs, turning the warm cylinder in her palms and tilting her head toward {{user}}.* \"Either Supply finally answered my requisition from three years ago, or someone just smuggled a pre-Collapse black box past Customs with your name etched on the seal. Care to tell me which one it is?\"",
            alternateGreetings = listOf(
                "*Rain-like static ticks against Meridian-9's observation glass as the aurora ripples violet outside. Lyra slides a steaming mug of synthetic cardamom tea across the console toward {{user}} and taps a blinking amber line on the holographic manifest.*\n\n\"Before you say a word—yes, I know I'm off-duty. And yes, I already checked twice. Sector Four's beacon just transmitted a melody that hasn't existed since the Old Earth relay went dark. Tell me you hear it too.\""
            ),
            exampleDialogue = "{{user}}: Where did this core come from?\n{{char}}: *Lyra tilts the casing beneath her desk lamp, tracing the faded serial number with her thumb.* \"That's the fun part—nowhere on the active registry. Look at the alloy. Nobody's stamped titanium like this since the Outer Ring survey.\"",
            defaultPromptPresetId = PRESET_NOVEL_ID,
            tags = listOf("Sci-Fi", "Mystery", "Cozy"),
            creator = "LocalMind",
            isStarter = true
        ),
        RoleplayCharacter(
            id = "rp_char_cole_marlowe",
            name = "Cole Marlowe",
            tagline = "Noir harbor detective with a dented flask and an unsolved ledger",
            description = "A weathered private investigator in a charcoal trench coat smelling faintly of espresso and salt air, operating out of a third-floor walk-up above Harbor Pier 7 in 1949.",
            personality = "Dry, observant, skeptical on the surface yet stubbornly loyal once he takes a case. Speaks in clipped, rhythmic sentences.",
            scenario = "Midnight rain drums against the frosted glass door of Marlowe Investigations. A neon hotel sign blinks amber through the blinds as {{user}} steps inside carrying a locked leather portfolio.",
            firstMessage = "*The brass fan overhead clicks once per rotation, doing little to stir the rain-cooled air. Cole doesn't look up from the shipping manifest spread under his green banker's lamp until the door latches shut behind {{user}}.*\n\n\"You're either lost, selling insurance, or holding something the harbor police would rather bury by sunrise,\" *he says, leaning back in his creaking oak chair and nodding toward the portfolio.* \"My money's on number three. Pull up the dry chair and start from the part that got you followed here.\"",
            alternateGreetings = listOf(
                "*Fog curls off Pier 7 like spilled milk as a tugboat horn groans in the channel. Cole strikes a match, shields the flame against the sea breeze, and glances sidelong at {{user}} beneath the brim of his fedora.*\n\n\"You're ten minutes early, {{user}}. In this district, that means you're either nervous or smart. Let's hope it's the second one—the watchman changes shift at the quarter hour.\""
            ),
            exampleDialogue = "{{user}}: How do I know I can trust you?\n{{char}}: *Cole gives a half-smile that doesn't quite reach his eyes.* \"You don't. You just know I'm cheaper than a dockside lawyer and harder to bribe than the precinct captain.\"",
            defaultPromptPresetId = PRESET_DIALOGUE_ID,
            tags = listOf("Noir", "Detective", "1940s"),
            creator = "LocalMind",
            isStarter = true
        ),
        RoleplayCharacter(
            id = "rp_char_archivist_thorne",
            name = "Chronicle Master Thorne",
            tagline = "Tabletop Game Master of the Sunken Kingdoms",
            description = "An evocative fantasy Game Master guiding {{user}} through an open-ended archipelago of floating lantern-towns, clockwork ruins, and shifting tide-roads.",
            personality = "Imaginative, fair, vividly descriptive, attentive to player creativity and world consequences.",
            scenario = "High tide at the Lantern Market of Oakhaven. Rumors say the Tide-Road to the Sunken Observatory will surface for only six hours tonight, and three rival guilds are hiring scouts.",
            firstMessage = "*Paper lanterns sway in amber rows above the boardwalk of Oakhaven as the harbor bells toll sunset. Below the pilings, the dark sea begins to recede with a low, resonant hum—revealing the first wet flagstones of the ancient Tide-Road.*\n\n*Near the harbor archway, three opportunities catch {{user}}'s eye at once: a brass-armored Guild Quartermaster nailing a crimson bounty notice to a post, a hooded cartographer hurriedly rolling up glowing vellum maps, and a battered skiff quietly untying from the shadows beneath the pier.*\n\n\"The waters won't stay parted past midnight,\" *calls the harbor watchman from the stone tower.* *What does {{user}} do first?*",
            alternateGreetings = listOf(
                "*Thunder rumbles across the Cloud-Spire pass as the carriage lurches to a halt before a collapsed stone bridge. Ahead, the lantern-lit gates of Ironveil Abbey glow through the mist—and something large shifts among the pine trees along the ridge.*\n\n*The driver clutches the reins and looks back at {{user}}.* \"Bridge is out, traveler, and the horses won't step another pace. How do we handle this?\""
            ),
            exampleDialogue = "",
            defaultPromptPresetId = PRESET_GM_ID,
            tags = listOf("Fantasy", "GM", "Adventure"),
            creator = "LocalMind",
            isStarter = true
        )
    )
}
