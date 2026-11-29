package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.model.ActiveRoleplaySessionUi
import com.example.domain.model.RoleplayCharacter
import com.example.domain.model.RoleplayPersona
import com.example.domain.model.RoleplayPromptPreset
import com.example.ui.theme.LocalMindTypography
import com.example.ui.theme.LocalSemanticColors
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterCardEditorSheet(
    initialCharacter: RoleplayCharacter?,
    promptPresets: List<RoleplayPromptPreset>,
    onSave: (RoleplayCharacter, Uri?, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalSemanticColors.current

    var name by remember(initialCharacter?.id) { mutableStateOf(initialCharacter?.name.orEmpty()) }
    var tagline by remember(initialCharacter?.id) { mutableStateOf(initialCharacter?.tagline.orEmpty()) }
    var tagsText by remember(initialCharacter?.id) {
        mutableStateOf(initialCharacter?.tags?.joinToString(", ").orEmpty())
    }
    var description by remember(initialCharacter?.id) { mutableStateOf(initialCharacter?.description.orEmpty()) }
    var personality by remember(initialCharacter?.id) { mutableStateOf(initialCharacter?.personality.orEmpty()) }
    var scenario by remember(initialCharacter?.id) { mutableStateOf(initialCharacter?.scenario.orEmpty()) }
    var firstMessage by remember(initialCharacter?.id) { mutableStateOf(initialCharacter?.firstMessage.orEmpty()) }
    val alternateGreetings = remember(initialCharacter?.id) {
        mutableStateListOf<String>().apply {
            addAll(initialCharacter?.alternateGreetings.orEmpty())
        }
    }
    var exampleDialogue by remember(initialCharacter?.id) { mutableStateOf(initialCharacter?.exampleDialogue.orEmpty()) }
    var selectedPresetId by remember(initialCharacter?.id) {
        mutableStateOf(initialCharacter?.defaultPromptPresetId)
    }
    var systemPromptOverride by remember(initialCharacter?.id) {
        mutableStateOf(initialCharacter?.systemPromptOverride.orEmpty())
    }
    var postHistoryInstructions by remember(initialCharacter?.id) {
        mutableStateOf(initialCharacter?.postHistoryInstructions.orEmpty())
    }

    var pickedAvatarUri by remember(initialCharacter?.id) { mutableStateOf<Uri?>(null) }
    var clearAvatar by remember(initialCharacter?.id) { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedAvatarUri = uri
            clearAvatar = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = semantic.floatingSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .testTag("character_editor_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (initialCharacter == null) "New Character Card" else "Edit Character Card",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Supports {{char}} and {{user}} macros · Compatible with SillyTavern V2",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close editor")
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Avatar picker row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AvatarPreviewCircle(
                        pickedUri = pickedAvatarUri,
                        existingPath = if (clearAvatar) null else initialCharacter?.avatarPath,
                        fallbackName = name.ifBlank { "Character" },
                        isUserPersona = false
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "PORTRAIT AVATAR",
                            style = LocalMindTypography.sectionEyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Text("Choose Image")
                            }
                            if (pickedAvatarUri != null || (!clearAvatar && !initialCharacter?.avatarPath.isNullOrBlank())) {
                                TextButton(
                                    onClick = {
                                        pickedAvatarUri = null
                                        clearAvatar = true
                                    }
                                ) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Character Name *") },
                    placeholder = { Text("e.g., Lyra Vance") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_name_input")
                )

                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it },
                    label = { Text("Short Tagline") },
                    placeholder = { Text("One-line role or hook shown on the card") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text("Tags (comma separated)") },
                    placeholder = { Text("Sci-Fi, Mystery, Cozy") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description & Appearance") },
                    placeholder = { Text("Background, appearance, speech mannerisms...") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = personality,
                    onValueChange = { personality = it },
                    label = { Text("Personality Traits") },
                    placeholder = { Text("Curious, dry-witted, protective of forgotten archives...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = scenario,
                    onValueChange = { scenario = it },
                    label = { Text("Scenario / Setting") },
                    placeholder = { Text("Where {{char}} and {{user}} meet and what's happening...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = firstMessage,
                    onValueChange = { firstMessage = it },
                    label = { Text("First Message (Opening Greeting)") },
                    placeholder = { Text("*Actions in italics* and \"spoken dialogue\" to kick off the scene...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )

                // Alternate greetings section
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "ALTERNATE GREETINGS (${alternateGreetings.size})",
                            style = LocalMindTypography.sectionEyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { alternateGreetings.add("") }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Add Greeting")
                        }
                    }
                    alternateGreetings.forEachIndexed { idx, greeting ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = greeting,
                                onValueChange = { alternateGreetings[idx] = it },
                                label = { Text("Alternate Greeting #${idx + 1}") },
                                minLines = 2,
                                maxLines = 5,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { alternateGreetings.removeAt(idx) },
                                modifier = Modifier.padding(top = 6.dp)
                            ) {
                                Icon(
                                    imageVector = LocalMindIcons.DeleteOutline,
                                    contentDescription = "Remove alternate greeting"
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = exampleDialogue,
                    onValueChange = { exampleDialogue = it },
                    label = { Text("Example Dialogue") },
                    placeholder = { Text("{{user}}: ...\n{{char}}: *...* \"...\"") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // RP System Prompt Library selection + Per-character Override
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "RP SYSTEM PROMPT PRESET",
                        style = LocalMindTypography.sectionEyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Choose a default prompt from your RP Prompt Library, or write a custom override below for this character.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    WrapFlowRow(horizontalSpacing = 8.dp, verticalSpacing = 6.dp) {
                        FilterChip(
                            selected = selectedPresetId == null,
                            onClick = { selectedPresetId = null },
                            label = { Text("Library Default") }
                        )
                        promptPresets.forEach { preset ->
                            FilterChip(
                                selected = selectedPresetId == preset.id,
                                onClick = { selectedPresetId = preset.id },
                                label = {
                                    Text(
                                        text = preset.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = systemPromptOverride,
                    onValueChange = { systemPromptOverride = it },
                    label = { Text("Per-Character System Prompt Override (Optional)") },
                    placeholder = { Text("Leave blank to use the selected RP Prompt Library preset") },
                    minLines = 2,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_system_override_input")
                )

                OutlinedTextField(
                    value = postHistoryInstructions,
                    onValueChange = { postHistoryInstructions = it },
                    label = { Text("Post-History Story Direction (Optional)") },
                    placeholder = { Text("Reminders appended at the end of the prompt...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(4.dp))
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val now = System.currentTimeMillis()
                        val parsedTags = tagsText.split(',')
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                        val cleanedAlternates = alternateGreetings
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        val character = RoleplayCharacter(
                            id = initialCharacter?.id ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            tagline = tagline.trim(),
                            avatarPath = if (clearAvatar) null else initialCharacter?.avatarPath,
                            description = description.trim(),
                            personality = personality.trim(),
                            scenario = scenario.trim(),
                            firstMessage = firstMessage.trim(),
                            alternateGreetings = cleanedAlternates,
                            exampleDialogue = exampleDialogue.trim(),
                            systemPromptOverride = systemPromptOverride.trim(),
                            postHistoryInstructions = postHistoryInstructions.trim(),
                            defaultPromptPresetId = selectedPresetId,
                            tags = parsedTags,
                            creator = initialCharacter?.creator.orEmpty(),
                            isStarter = initialCharacter?.isStarter ?: false,
                            createdAtMillis = initialCharacter?.createdAtMillis ?: now,
                            updatedAtMillis = now
                        )
                        onSave(character, pickedAvatarUri, clearAvatar)
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("save_character_button")
                ) {
                    Text(if (initialCharacter == null) "Create Character" else "Save Changes")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromptPresetEditorSheet(
    initialPreset: RoleplayPromptPreset?,
    onSave: (RoleplayPromptPreset) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalSemanticColors.current

    var name by remember(initialPreset?.id) { mutableStateOf(initialPreset?.name.orEmpty()) }
    var description by remember(initialPreset?.id) { mutableStateOf(initialPreset?.description.orEmpty()) }
    var systemPrompt by remember(initialPreset?.id) { mutableStateOf(initialPreset?.systemPrompt.orEmpty()) }
    var postHistory by remember(initialPreset?.id) { mutableStateOf(initialPreset?.postHistoryInstructions.orEmpty()) }
    var isDefault by remember(initialPreset?.id) { mutableStateOf(initialPreset?.isDefault ?: false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = semantic.floatingSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .testTag("prompt_preset_editor_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (initialPreset == null) "New RP System Prompt" else "Edit RP System Prompt",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Reusable roleplay prompt template with {{char}} and {{user}} macros",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close editor")
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Preset Name *") },
                    placeholder = { Text("e.g., Cinematic Noir Prose") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prompt_preset_name_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Summary") },
                    placeholder = { Text("When to use this style or pacing") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text("System Prompt Instructions *") },
                    placeholder = { Text("You are {{char}} in an immersive roleplay with {{user}}...") },
                    minLines = 4,
                    maxLines = 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prompt_preset_body_input")
                )

                OutlinedTextField(
                    value = postHistory,
                    onValueChange = { postHistory = it },
                    label = { Text("Post-History Story Direction (Optional)") },
                    placeholder = { Text("Keep pacing vivid and never write {{user}}'s actions.") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Set as Default RP Prompt",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Used for new characters without a specific preset or override",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isDefault,
                        onCheckedChange = { isDefault = it }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val now = System.currentTimeMillis()
                        val preset = RoleplayPromptPreset(
                            id = initialPreset?.id ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            description = description.trim(),
                            systemPrompt = systemPrompt.trim(),
                            postHistoryInstructions = postHistory.trim(),
                            isBuiltIn = initialPreset?.isBuiltIn ?: false,
                            isDefault = isDefault,
                            createdAtMillis = initialPreset?.createdAtMillis ?: now,
                            updatedAtMillis = now
                        )
                        onSave(preset)
                    },
                    enabled = name.isNotBlank() && systemPrompt.isNotBlank(),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("save_prompt_preset_button")
                ) {
                    Text(if (initialPreset == null) "Save Preset" else "Update Preset")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonaEditorSheet(
    initialPersona: RoleplayPersona?,
    onSave: (RoleplayPersona, Uri?, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalSemanticColors.current

    var name by remember(initialPersona?.id) { mutableStateOf(initialPersona?.name.orEmpty()) }
    var description by remember(initialPersona?.id) { mutableStateOf(initialPersona?.description.orEmpty()) }
    var isDefault by remember(initialPersona?.id) { mutableStateOf(initialPersona?.isDefault ?: false) }
    var pickedAvatarUri by remember(initialPersona?.id) { mutableStateOf<Uri?>(null) }
    var clearAvatar by remember(initialPersona?.id) { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedAvatarUri = uri
            clearAvatar = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = semantic.floatingSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .testTag("persona_editor_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (initialPersona == null) "New User Persona" else "Edit User Persona",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Replaces {{user}} and injects your bio into roleplay scenes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close editor")
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AvatarPreviewCircle(
                        pickedUri = pickedAvatarUri,
                        existingPath = if (clearAvatar) null else initialPersona?.avatarPath,
                        fallbackName = name.ifBlank { "User" },
                        isUserPersona = true
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "PERSONA AVATAR",
                            style = LocalMindTypography.sectionEyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Text("Choose Image")
                            }
                            if (pickedAvatarUri != null || (!clearAvatar && !initialPersona?.avatarPath.isNullOrBlank())) {
                                TextButton(
                                    onClick = {
                                        pickedAvatarUri = null
                                        clearAvatar = true
                                    }
                                ) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Persona Name ({{user}}) *") },
                    placeholder = { Text("e.g., Rowan, Captain Alex") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("persona_name_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Persona Bio & Traits") },
                    placeholder = { Text("Appearance, role, backstory, and how characters perceive you...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Set as Default Persona",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Automatically selected when starting new roleplay sessions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isDefault,
                        onCheckedChange = { isDefault = it }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val now = System.currentTimeMillis()
                        val persona = RoleplayPersona(
                            id = initialPersona?.id ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            avatarPath = if (clearAvatar) null else initialPersona?.avatarPath,
                            description = description.trim(),
                            isDefault = isDefault,
                            createdAtMillis = initialPersona?.createdAtMillis ?: now,
                            updatedAtMillis = now
                        )
                        onSave(persona, pickedAvatarUri, clearAvatar)
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("save_persona_button")
                ) {
                    Text(if (initialPersona == null) "Create Persona" else "Save Persona")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleplaySceneSettingsSheet(
    session: ActiveRoleplaySessionUi,
    personas: List<RoleplayPersona>,
    promptPresets: List<RoleplayPromptPreset>,
    onApplySettings: (personaId: String?, promptPresetId: String?, sceneNote: String) -> Unit,
    onEditCharacter: () -> Unit,
    onOpenModelVault: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalSemanticColors.current

    var selectedPersonaId by remember(session.threadId, session.persona?.id) {
        mutableStateOf(session.persona?.id)
    }
    var selectedPresetId by remember(session.threadId, session.promptPreset?.id) {
        mutableStateOf(session.promptPreset?.id)
    }
    var sceneNote by remember(session.threadId, session.sceneNote) {
        mutableStateOf(session.sceneNote)
    }
    var showPromptPreview by remember { mutableStateOf(false) }

    val previewSession = remember(session, selectedPersonaId, selectedPresetId, sceneNote, personas, promptPresets) {
        session.copy(
            persona = personas.firstOrNull { it.id == selectedPersonaId } ?: session.persona,
            promptPreset = promptPresets.firstOrNull { it.id == selectedPresetId } ?: session.promptPreset,
            sceneNote = sceneNote
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = semantic.floatingSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .testTag("roleplay_scene_settings_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RoleplayAvatar(
                    avatarPath = session.character.avatarPath,
                    fallbackName = session.character.name,
                    size = 48.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.character.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (session.character.tagline.isNotBlank()) {
                        Text(
                            text = session.character.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onEditCharacter()
                    }
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Card")
                }
            }

            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // User Persona selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "YOUR PERSONA ({{user}})",
                        style = LocalMindTypography.sectionEyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    WrapFlowRow(horizontalSpacing = 8.dp, verticalSpacing = 6.dp) {
                        personas.forEach { persona ->
                            FilterChip(
                                selected = selectedPersonaId == persona.id,
                                onClick = { selectedPersonaId = persona.id },
                                label = { Text(persona.name) }
                            )
                        }
                    }
                }

                // RP Prompt Preset selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "RP SYSTEM PROMPT PRESET",
                        style = LocalMindTypography.sectionEyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (session.usesCharacterOverride) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "This character defines a per-character System Prompt Override, which takes priority over library presets. Edit the card to clear or modify it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    WrapFlowRow(horizontalSpacing = 8.dp, verticalSpacing = 6.dp) {
                        promptPresets.forEach { preset ->
                            FilterChip(
                                selected = selectedPresetId == preset.id,
                                onClick = { selectedPresetId = preset.id },
                                label = { Text(preset.name) }
                            )
                        }
                    }
                }

                // Live Scene Note
                OutlinedTextField(
                    value = sceneNote,
                    onValueChange = { sceneNote = it },
                    label = { Text("Live Scene Note / Author's Note") },
                    placeholder = { Text("Steer tone, current location, or active plot details...") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scene_note_input")
                )

                // Assembled Prompt Preview
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPromptPreview = !showPromptPreview },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "ASSEMBLED SYSTEM PROMPT PREVIEW",
                                style = LocalMindTypography.sectionEyebrow,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = if (showPromptPreview) LocalMindIcons.ExpandLess else LocalMindIcons.ExpandMore,
                                contentDescription = if (showPromptPreview) "Hide prompt preview" else "Show prompt preview",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AnimatedVisibility(visible = showPromptPreview) {
                            Text(
                                text = previewSession.previewAssembledPrompt(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenModelVault()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(LocalMindIcons.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Switch Local Model in Vault")
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Close")
                }
                Button(
                    onClick = {
                        onApplySettings(selectedPersonaId, selectedPresetId, sceneNote)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("apply_scene_settings_button")
                ) {
                    Text("Apply Scene Settings")
                }
            }
        }
    }
}

@Composable
private fun AvatarPreviewCircle(
    pickedUri: Uri?,
    existingPath: String?,
    fallbackName: String,
    isUserPersona: Boolean
) {
    if (pickedUri != null) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.size(64.dp)
        ) {
            AsyncImage(
                model = pickedUri,
                contentDescription = "$fallbackName selected avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    } else {
        RoleplayAvatar(
            avatarPath = existingPath,
            fallbackName = fallbackName,
            size = 64.dp,
            isUserPersona = isUserPersona
        )
    }
}
