package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChatHistoryRepository
import com.example.data.local.LocalMindDatabase
import com.example.data.local.RoleplayRepository
import com.example.domain.engine.EngineLifecycleState
import com.example.domain.engine.HardwareAccelerator
import com.example.domain.engine.LoadedModelInfo
import com.example.domain.engine.ModelFormat
import com.example.domain.model.ActiveRoleplaySessionUi
import com.example.domain.model.CharacterCardCodec
import com.example.domain.model.RoleplayCharacter
import com.example.domain.model.RoleplayPersona
import com.example.domain.model.RoleplayPromptAssembler
import com.example.domain.model.RoleplayPromptPreset
import com.example.domain.model.RoleplayRichTextFormatter
import com.example.domain.model.RoleplaySpanKind
import com.example.domain.model.RoleplayStarterCatalog
import com.example.ui.screens.RoleplayChatScreen
import com.example.ui.screens.RoleplayHubScreen
import com.example.ui.theme.LocalMindTheme
import com.example.ui.viewmodel.ChatMessageUi
import com.example.ui.viewmodel.ChatRole
import com.example.ui.viewmodel.LocalMindUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoleplayStudioTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `character card codec round-trips V2 JSON and parses V1 JSON`() {
        val original = RoleplayCharacter(
            id = "char_v2",
            name = "Captain Mira",
            tagline = "Skyship navigator",
            description = "Tall, silver-eyed airship pilot.",
            personality = "Bold and resourceful",
            scenario = "Storm over the Cloud-Spire.",
            firstMessage = "*Mira checks the compass.* \"Hold tight, {{user}}!\"",
            alternateGreetings = listOf("*Quiet twilight at the dock.* \"Ready to cast off?\""),
            exampleDialogue = "{{user}}: Where to?\n{{char}}: \"East of the gale.\"",
            systemPromptOverride = "Write brisk adventure prose for {{char}}.",
            postHistoryInstructions = "Stay focused on maritime weather details.",
            tags = listOf("Steampunk", "Adventure"),
            creator = "LocalMindTest"
        )

        val exportedJson = CharacterCardCodec.exportV2Json(original)
        val parsed = CharacterCardCodec.parseJson(exportedJson).getOrThrow()

        assertEquals(original.name, parsed.name)
        assertEquals(original.description, parsed.description)
        assertEquals(original.personality, parsed.personality)
        assertEquals(original.scenario, parsed.scenario)
        assertEquals(original.firstMessage, parsed.firstMessage)
        assertEquals(original.alternateGreetings, parsed.alternateGreetings)
        assertEquals(original.exampleDialogue, parsed.exampleDialogue)
        assertEquals(original.systemPromptOverride, parsed.systemPromptOverride)
        assertEquals(original.postHistoryInstructions, parsed.postHistoryInstructions)
        assertEquals(original.tags, parsed.tags)
        assertEquals(original.creator, parsed.creator)

        val v1Json = """
            {
              "name": "Old Tavern Bard",
              "description": "Plays a scarred lute.",
              "personality": "Warm, mischievous",
              "scenario": "A rainy inn",
              "first_mes": "*Strums a chord.* \"Welcome in, {{user}}.\""
            }
        """.trimIndent()
        val parsedV1 = CharacterCardCodec.parseJson(v1Json).getOrThrow()
        assertEquals("Old Tavern Bard", parsedV1.name)
        assertEquals("Plays a scarred lute.", parsedV1.description)
        assertEquals("*Strums a chord.* \"Welcome in, {{user}}.\"", parsedV1.firstMessage)
    }

    @Test
    fun `character card codec embeds and extracts SillyTavern PNG tEXt chara chunk`() {
        val starter = RoleplayStarterCatalog.starterCharacters.first()
        val json = CharacterCardCodec.exportV2Json(starter)
        val basePng = CharacterCardCodec.createFallbackPortraitPng(starter.name)

        assertTrue("Fallback bytes must be a valid PNG", CharacterCardCodec.isPng(basePng))

        val cardPng = CharacterCardCodec.embedCharaJsonIntoPng(basePng, json).getOrThrow()
        assertTrue("Exported card bytes must be a valid PNG", CharacterCardCodec.isPng(cardPng))

        val extractedJson = CharacterCardCodec.extractCharaJsonFromPng(cardPng).getOrThrow()
        val roundTripped = CharacterCardCodec.parseJson(extractedJson).getOrThrow()

        assertEquals(starter.name, roundTripped.name)
        assertEquals(starter.scenario, roundTripped.scenario)
        assertEquals(starter.alternateGreetings, roundTripped.alternateGreetings)
        assertEquals(starter.tags, roundTripped.tags)

        val invalidResult = CharacterCardCodec.extractCharaJsonFromPng(byteArrayOf(1, 2, 3, 4))
        assertTrue(invalidResult.isFailure)
    }

    @Test
    fun `roleplay prompt assembler applies macros and per-character override precedence`() {
        val preset = RoleplayPromptPreset(
            id = "preset_1",
            name = "Library Preset",
            systemPrompt = "LIBRARY PROMPT for {{char}} talking to {{USER}}.",
            postHistoryInstructions = "Preset direction for {{char}}."
        )
        val persona = RoleplayPersona(
            id = "persona_1",
            name = "Rowan",
            description = "A wandering cartographer."
        )
        val baseChar = RoleplayCharacter(
            id = "char_1",
            name = "Lyra",
            description = "Archivist",
            personality = "Curious",
            scenario = "Vault Deck with {{user}}",
            systemPromptOverride = ""
        )

        val usingLibrary = RoleplayPromptAssembler.assembleSystemPrompt(
            character = baseChar,
            preset = preset,
            persona = persona,
            sceneNote = "Keep tension high between {{char}} and {{user}}."
        )
        assertTrue(usingLibrary.contains("LIBRARY PROMPT for Lyra talking to Rowan."))
        assertTrue(usingLibrary.contains("Scenario: Vault Deck with Rowan"))
        assertTrue(usingLibrary.contains("### User Persona: Rowan"))
        assertTrue(usingLibrary.contains("A wandering cartographer."))
        assertTrue(usingLibrary.contains("Keep tension high between Lyra and Rowan."))

        val withOverride = baseChar.copy(
            systemPromptOverride = "CUSTOM OVERRIDE: {{char}} speaks in noir monologue to {{user}}."
        )
        val usingOverride = RoleplayPromptAssembler.assembleSystemPrompt(
            character = withOverride,
            preset = preset,
            persona = persona
        )
        assertTrue(usingOverride.contains("CUSTOM OVERRIDE: Lyra speaks in noir monologue to Rowan."))
        assertFalse(usingOverride.contains("LIBRARY PROMPT"))
    }

    @Test
    fun `roleplay rich text formatter separates italic actions dialogue OOC and preserves bold`() {
        val raw = "*She leans forward.* \"Did you see **that**?\" ((Pause for dramatic effect))"
        val segments = RoleplayRichTextFormatter.parseSegments(raw)

        assertTrue(segments.any { it.kind == RoleplaySpanKind.ACTION_ITALIC && it.text == "She leans forward." })
        assertTrue(segments.any { it.kind == RoleplaySpanKind.DIALOGUE && it.text == "\"Did you see **that**?\"" })
        assertTrue(segments.any { it.kind == RoleplaySpanKind.OOC && it.text == "((Pause for dramatic effect))" })
    }

    @Test
    fun `roleplay repository seeds starters starts swipeable greetings and isolates standard threads`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LocalMindDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val chatRepo = ChatHistoryRepository(db)
            val rpRepo = RoleplayRepository(context, db)

            val standardThread = chatRepo.ensureSeededAndGetInitialThread()
            rpRepo.ensureSeeded()

            val characters = rpRepo.characters.first()
            val presets = rpRepo.promptPresets.first()
            val personas = rpRepo.personas.first()

            assertEquals(3, characters.size)
            assertEquals(3, presets.size)
            assertEquals(1, personas.size)
            assertEquals("Traveler", personas.first().name)

            val lyra = characters.first { it.name == "Lyra Vance" }
            val rpThread = rpRepo.startRoleplaySession(
                character = lyra,
                persona = personas.first(),
                preset = presets.first(),
                modelId = null,
                modelName = null
            )

            // Standard threads flow must NOT contain the roleplay thread
            val standardThreads = chatRepo.threads.first()
            assertTrue(standardThreads.any { it.id == standardThread.id })
            assertFalse(standardThreads.any { it.id == rpThread.id })

            // Roleplay threads flow MUST contain the roleplay thread
            val rpThreads = rpRepo.roleplayThreads.first()
            assertEquals(1, rpThreads.size)
            assertEquals(rpThread.id, rpThreads.first().id)

            // Turn 0 must have firstMessage + alternateGreetings as swipeable siblings with {{user}} substituted
            val messages = chatRepo.loadActiveBranchMessages(rpThread.id)
            assertEquals(1, messages.size)
            val opening = messages.first()
            assertEquals(ChatRole.ASSISTANT, opening.role)
            assertEquals(1 + lyra.alternateGreetings.size, opening.siblingIds.size)
            assertTrue(opening.text.contains("Traveler"))
            assertFalse(opening.text.contains("{{user}}"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `roleplay hub screen displays starter characters and starts roleplay on play click`() {
        var startedCharacter: RoleplayCharacter? = null
        val starters = RoleplayStarterCatalog.starterCharacters

        composeRule.setContent {
            LocalMindTheme(darkTheme = true) {
                RoleplayHubScreen(
                    characters = starters,
                    promptPresets = RoleplayStarterCatalog.defaultPromptPresets,
                    personas = listOf(RoleplayStarterCatalog.defaultPersona),
                    sessions = emptyList(),
                    onStartRoleplay = { startedCharacter = it },
                    onOpenSession = {},
                    onDeleteSession = {},
                    onSaveCharacter = { _, _, _ -> },
                    onDuplicateCharacter = {},
                    onDeleteCharacter = {},
                    onImportCardUri = {},
                    onExportCardToUri = { _, _, _ -> },
                    onSavePromptPreset = {},
                    onSetDefaultPromptPreset = {},
                    onDeletePromptPreset = {},
                    onRestoreStarterPrompts = {},
                    onSavePersona = { _, _, _ -> },
                    onSetDefaultPersona = {},
                    onDeletePersona = {},
                    onBackToWorkbench = {}
                )
            }
        }

        val lyra = starters.first()
        composeRule.onNodeWithTag("roleplay_hub_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("rp_character_card_${lyra.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("rp_play_${lyra.id}").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(lyra.id, startedCharacter?.id)
    }

    @Test
    fun `roleplay chat screen supports draft swiping and scene settings sheet`() {
        val lyra = RoleplayStarterCatalog.starterCharacters.first()
        val persona = RoleplayStarterCatalog.defaultPersona
        val preset = RoleplayStarterCatalog.defaultPromptPresets.first()
        val session = ActiveRoleplaySessionUi(
            threadId = "rp_thread_1",
            character = lyra,
            persona = persona,
            promptPreset = preset,
            sceneNote = "Storm rattling the windows"
        )
        val greetingMsg = ChatMessageUi(
            id = "greet_1",
            role = ChatRole.ASSISTANT,
            text = "*Lyra turns.* \"Hello, Traveler.\"",
            turnOrder = 0,
            branchGroupId = "bg_0",
            revisionIndex = 0,
            siblingIds = listOf("greet_1", "greet_2")
        )

        var swipedTo: Pair<String, String>? = null
        var appliedNote: String? = null

        composeRule.setContent {
            LocalMindTheme(darkTheme = true) {
                RoleplayChatScreen(
                    session = session,
                    uiState = LocalMindUiState(
                        activeThreadId = session.threadId,
                        messages = listOf(greetingMsg)
                    ),
                    engineState = EngineLifecycleState.Ready(
                        LoadedModelInfo(
                            modelName = "TestModel",
                            format = ModelFormat.GGUF,
                            activeAccelerator = HardwareAccelerator.CPU,
                            backendDescription = "llama.cpp CPU",
                            visionSupported = false,
                            loadDurationMs = 120L
                        )
                    ),
                    activeModel = null,
                    personas = listOf(persona),
                    promptPresets = RoleplayStarterCatalog.defaultPromptPresets,
                    onSendPrompt = {},
                    onContinueResponse = {},
                    onStopGeneration = {},
                    onRegenerateLastResponse = {},
                    onSelectBranch = { bg, target -> swipedTo = bg to target },
                    onEditMessageInPlace = { _, _ -> },
                    onDeleteMessage = {},
                    onToggleThinking = {},
                    onUpdateSceneSettings = { _, _, note -> appliedNote = note },
                    onSaveCharacter = { _, _, _ -> },
                    onOpenModelVault = {},
                    onOpenTelemetrySheet = {},
                    onShowStatusBanner = {},
                    onBackToRoleplayHub = {}
                )
            }
        }

        // Verify turn and swipe controls render and trigger next sibling
        composeRule.onNodeWithTag("rp_turn_greet_1").assertIsDisplayed()
        composeRule.onNodeWithTag("rp_swipe_controls_greet_1").assertIsDisplayed()
        composeRule.onNodeWithText("1 / 2").assertIsDisplayed()
        composeRule.onNodeWithTag("rp_swipe_next_greet_1").performClick()
        assertEquals("bg_0" to "greet_2", swipedTo)

        // Open Scene Settings sheet and apply updated scene note
        composeRule.onNodeWithTag("rp_scene_settings_pill").performClick()
        composeRule.onNodeWithTag("roleplay_scene_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("scene_note_input").performTextReplacement("Power flickers out.")
        composeRule.onNodeWithTag("apply_scene_settings_button").performClick()
        assertEquals("Power flickers out.", appliedNote)
    }
}
