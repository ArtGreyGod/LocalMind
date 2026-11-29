package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.model.RoleplayCharacter
import com.example.domain.model.RoleplayPersona
import com.example.domain.model.RoleplayPromptPreset
import com.example.domain.model.RoleplaySessionSummary
import com.example.ui.components.CharacterCardEditorSheet
import com.example.ui.components.FloatingCircleButton
import com.example.ui.components.FloatingPillButton
import com.example.ui.components.LocalMindIcons
import com.example.ui.components.PersonaEditorSheet
import com.example.ui.components.PromptPresetEditorSheet
import com.example.ui.components.RoleplayAvatar
import com.example.ui.components.SegmentedPillSwitcher
import com.example.ui.components.WrapFlowRow
import com.example.ui.theme.LocalMindTypography
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MotionTokens
import com.example.ui.theme.pressScale
import com.example.ui.theme.rememberPrefersReducedMotion
import com.example.ui.theme.tabular
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class RoleplayHubTab(val label: String) {
    CHARACTERS("Characters"),
    PROMPTS("Prompts"),
    PERSONAS("Personas")
}

@Composable
fun RoleplayHubScreen(
    characters: List<RoleplayCharacter>,
    promptPresets: List<RoleplayPromptPreset>,
    personas: List<RoleplayPersona>,
    sessions: List<RoleplaySessionSummary>,
    onStartRoleplay: (RoleplayCharacter) -> Unit,
    onOpenSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onSaveCharacter: (RoleplayCharacter, Uri?, Boolean) -> Unit,
    onDuplicateCharacter: (RoleplayCharacter) -> Unit,
    onDeleteCharacter: (String) -> Unit,
    onImportCardUri: (Uri) -> Unit,
    onExportCardToUri: (RoleplayCharacter, Uri, Boolean) -> Unit,
    onSavePromptPreset: (RoleplayPromptPreset) -> Unit,
    onSetDefaultPromptPreset: (String) -> Unit,
    onDeletePromptPreset: (String) -> Unit,
    onRestoreStarterPrompts: () -> Unit,
    onSavePersona: (RoleplayPersona, Uri?, Boolean) -> Unit,
    onSetDefaultPersona: (String) -> Unit,
    onDeletePersona: (String) -> Unit,
    onBackToWorkbench: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberPrefersReducedMotion()
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = RoleplayHubTab.CHARACTERS.ordinal) {
        RoleplayHubTab.entries.size
    }

    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    var editingCharacter by remember { mutableStateOf<RoleplayCharacter?>(null) }
    var showNewCharacterSheet by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteCharacter by remember { mutableStateOf<RoleplayCharacter?>(null) }

    var editingPreset by remember { mutableStateOf<RoleplayPromptPreset?>(null) }
    var showNewPresetSheet by rememberSaveable { mutableStateOf(false) }

    var editingPersona by remember { mutableStateOf<RoleplayPersona?>(null) }
    var showNewPersonaSheet by rememberSaveable { mutableStateOf(false) }

    // Pending SillyTavern export targets
    var pendingExportCharacter by remember { mutableStateOf<RoleplayCharacter?>(null) }

    val importCardLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportCardUri(uri)
    }

    val exportPngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val target = pendingExportCharacter
        pendingExportCharacter = null
        if (uri != null && target != null) {
            onExportCardToUri(target, uri, true)
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val target = pendingExportCharacter
        pendingExportCharacter = null
        if (uri != null && target != null) {
            onExportCardToUri(target, uri, false)
        }
    }

    if (showNewCharacterSheet || editingCharacter != null) {
        CharacterCardEditorSheet(
            initialCharacter = editingCharacter,
            promptPresets = promptPresets,
            onSave = { char, uri, clear ->
                onSaveCharacter(char, uri, clear)
            },
            onDismiss = {
                showNewCharacterSheet = false
                editingCharacter = null
            }
        )
    }

    if (showNewPresetSheet || editingPreset != null) {
        PromptPresetEditorSheet(
            initialPreset = editingPreset,
            onSave = onSavePromptPreset,
            onDismiss = {
                showNewPresetSheet = false
                editingPreset = null
            }
        )
    }

    if (showNewPersonaSheet || editingPersona != null) {
        PersonaEditorSheet(
            initialPersona = editingPersona,
            onSave = onSavePersona,
            onDismiss = {
                showNewPersonaSheet = false
                editingPersona = null
            }
        )
    }

    pendingDeleteCharacter?.let { char ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCharacter = null },
            title = { Text("Delete Character Card?") },
            text = {
                Text(
                    text = "Remove \"${char.name}\" and its roleplay sessions from LocalMind? This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCharacter(char.id)
                        pendingDeleteCharacter = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCharacter = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    val filteredCharacters = remember(characters, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) characters
        else characters.filter { c ->
            c.name.lowercase().contains(q) ||
                c.tagline.lowercase().contains(q) ||
                c.tags.any { it.lowercase().contains(q) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("roleplay_hub_screen")
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize()
        ) {
            // Header area below floating bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 74.dp, start = 20.dp, end = 20.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Roleplay Studio",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Offline character cards, saveable RP prompts & personas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                when (RoleplayHubTab.entries[page]) {
                    RoleplayHubTab.CHARACTERS -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 6.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item(key = "rp_search_box") {
                                AnimatedVisibility(
                                    visible = searchOpen,
                                    enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(MotionTokens.DurationStandardMs)) + expandVertically(MotionTokens.snappySpring()),
                                    exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(MotionTokens.DurationQuickMs)) + shrinkVertically(MotionTokens.snappySpring())
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = { Text("Filter characters or tags...") },
                                        singleLine = true,
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                        },
                                        trailingIcon = {
                                            if (searchQuery.isNotEmpty()) {
                                                IconButton(onClick = { searchQuery = "" }) {
                                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(24.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            // Recent Roleplay Sessions Strip
                            if (sessions.isNotEmpty()) {
                                item(key = "recent_rp_sessions") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "RECENT ROLEPLAYS",
                                            style = LocalMindTypography.sectionEyebrow,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            sessions.take(10).forEach { summary ->
                                                RecentRoleplaySessionChip(
                                                    summary = summary,
                                                    onClick = { onOpenSession(summary.thread.id) },
                                                    onDelete = { onDeleteSession(summary.thread.id) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Quick actions bar: Import SillyTavern PNG/JSON + New Card
                            item(key = "rp_card_actions") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { importCardLauncher.launch(arrayOf("image/png", "application/json", "*/*")) },
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("import_character_card_button")
                                    ) {
                                        Icon(LocalMindIcons.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Import PNG / JSON", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                    Button(
                                        onClick = {
                                            editingCharacter = null
                                            showNewCharacterSheet = true
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("create_character_card_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("New Character", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                }
                            }

                            item(key = "characters_header") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "CHARACTER CARDS",
                                        style = LocalMindTypography.sectionEyebrow,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${filteredCharacters.size}",
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (filteredCharacters.isEmpty()) {
                                item(key = "empty_characters") {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text("No matching character cards", style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = "Create a custom character card or import any SillyTavern .png or .json card from your device.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else {
                                item(key = "character_grid_container") {
                                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                        val columns = if (maxWidth >= 600.dp) 3 else 2
                                        val rows = filteredCharacters.chunked(columns)
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            rows.forEach { rowItems ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    rowItems.forEach { character ->
                                                        CharacterGalleryCard(
                                                            character = character,
                                                            onPlay = {
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                onStartRoleplay(character)
                                                            },
                                                            onEdit = { editingCharacter = character },
                                                            onDuplicate = { onDuplicateCharacter(character) },
                                                            onExportPng = {
                                                                pendingExportCharacter = character
                                                                val safe = character.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").lowercase()
                                                                exportPngLauncher.launch("${safe}_card.png")
                                                            },
                                                            onExportJson = {
                                                                pendingExportCharacter = character
                                                                val safe = character.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").lowercase()
                                                                exportJsonLauncher.launch("${safe}_card.json")
                                                            },
                                                            onDelete = { pendingDeleteCharacter = character },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    repeat(columns - rowItems.size) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    RoleplayHubTab.PROMPTS -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 6.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "prompts_header") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "RP SYSTEM PROMPT LIBRARY",
                                        style = LocalMindTypography.sectionEyebrow,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TextButton(onClick = onRestoreStarterPrompts) {
                                        Text("Restore Starters", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }

                            items(promptPresets, key = { it.id }) { preset ->
                                PromptPresetCard(
                                    preset = preset,
                                    onSetDefault = { onSetDefaultPromptPreset(preset.id) },
                                    onEdit = { editingPreset = preset },
                                    onDuplicate = {
                                        onSavePromptPreset(
                                            preset.copy(
                                                id = "",
                                                name = "${preset.name} (Copy)",
                                                isBuiltIn = false,
                                                isDefault = false
                                            )
                                        )
                                    },
                                    onDelete = { onDeletePromptPreset(preset.id) }
                                )
                            }

                            item(key = "add_prompt_preset_row") {
                                OutlinedButton(
                                    onClick = {
                                        editingPreset = null
                                        showNewPresetSheet = true
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("add_rp_prompt_preset_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Create Custom RP Prompt", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }

                    RoleplayHubTab.PERSONAS -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 6.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "personas_header") {
                                Text(
                                    text = "USER PERSONAS ({{USER}})",
                                    style = LocalMindTypography.sectionEyebrow,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            items(personas, key = { it.id }) { persona ->
                                PersonaCard(
                                    persona = persona,
                                    canDelete = personas.size > 1,
                                    onSetDefault = { onSetDefaultPersona(persona.id) },
                                    onEdit = { editingPersona = persona },
                                    onDelete = { onDeletePersona(persona.id) }
                                )
                            }

                            item(key = "add_persona_row") {
                                OutlinedButton(
                                    onClick = {
                                        editingPersona = null
                                        showNewPersonaSheet = true
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("add_rp_persona_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("New User Persona", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top soft gradient fade + floating chrome (smooth EaseInOutStrong expand/shrink so bar never jumps)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                            Color.Transparent
                        )
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 780.dp)
                    .align(Alignment.Center)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FloatingCircleButton(
                    onClick = onBackToWorkbench,
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Back to Workbench",
                    iconSize = 24.dp,
                    modifier = Modifier.testTag("nav_roleplay_back")
                )

                SegmentedPillSwitcher(
                    labels = RoleplayHubTab.entries.map { it.label },
                    selectedIndex = pagerState.currentPage,
                    onSelect = { idx ->
                        coroutineScope.launch {
                            if (reducedMotion) pagerState.scrollToPage(idx)
                            else pagerState.animateScrollToPage(idx, animationSpec = MotionTokens.pageSpring())
                        }
                    },
                    testTags = RoleplayHubTab.entries.map { "rp_tab_${it.name.lowercase()}" },
                    positionProvider = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                    itemHorizontalPadding = 12.dp,
                    itemVerticalPadding = 8.dp
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedVisibility(
                        visible = pagerState.currentPage == RoleplayHubTab.CHARACTERS.ordinal,
                        enter = if (reducedMotion) EnterTransition.None else (
                            expandHorizontally(
                                animationSpec = tween(320, easing = MotionTokens.EaseInOutStrong),
                                expandFrom = Alignment.End
                            ) + fadeIn(tween(220, delayMillis = 70, easing = MotionTokens.EaseInOutStrong)) +
                                scaleIn(initialScale = 0.84f, animationSpec = tween(300, easing = MotionTokens.EaseInOutStrong))
                            ),
                        exit = if (reducedMotion) ExitTransition.None else (
                            shrinkHorizontally(
                                animationSpec = tween(300, easing = MotionTokens.EaseInOutStrong),
                                shrinkTowards = Alignment.End
                            ) + fadeOut(tween(170, easing = MotionTokens.EaseInOutStrong)) +
                                scaleOut(targetScale = 0.84f, animationSpec = tween(220, easing = MotionTokens.EaseInOutStrong))
                            )
                    ) {
                        Box(modifier = Modifier.padding(end = 8.dp)) {
                            FloatingCircleButton(
                                onClick = { searchOpen = !searchOpen },
                                icon = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = "Search characters",
                                iconSize = 20.dp
                            )
                        }
                    }

                    FloatingCircleButton(
                        onClick = {
                            when (RoleplayHubTab.entries[pagerState.currentPage]) {
                                RoleplayHubTab.CHARACTERS -> {
                                    editingCharacter = null
                                    showNewCharacterSheet = true
                                }
                                RoleplayHubTab.PROMPTS -> {
                                    editingPreset = null
                                    showNewPresetSheet = true
                                }
                                RoleplayHubTab.PERSONAS -> {
                                    editingPersona = null
                                    showNewPersonaSheet = true
                                }
                            }
                        },
                        icon = Icons.Rounded.Add,
                        contentDescription = "Create new item",
                        iconSize = 22.dp,
                        modifier = Modifier.testTag("roleplay_top_add_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentRoleplaySessionChip(
    summary: RoleplaySessionSummary,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val interaction = remember { MutableInteractionSource() }
    val timeLabel = remember(summary.thread.updatedAtMillis) {
        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(summary.thread.updatedAtMillis))
    }

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(18.dp),
        color = semantic.floatingSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .widthIn(min = 188.dp, max = 240.dp)
            .pressScale(interaction, pressedScale = 0.97f)
            .testTag("rp_session_${summary.thread.id}")
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RoleplayAvatar(
                avatarPath = summary.character?.avatarPath,
                fallbackName = summary.character?.name ?: summary.thread.title,
                size = 38.dp
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = summary.character?.name ?: summary.thread.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (!summary.personaName.isNullOrBlank()) append("as ${summary.personaName} • ")
                        append(timeLabel)
                    },
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Delete roleplay session",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun CharacterGalleryCard(
    character: RoleplayCharacter,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onExportPng: () -> Unit,
    onExportJson: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val cardInteraction = remember { MutableInteractionSource() }
    var menuExpanded by remember { mutableStateOf(false) }

    val avatarFile = remember(character.avatarPath) {
        character.avatarPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    Surface(
        onClick = onPlay,
        interactionSource = cardInteraction,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (semantic.isDark) 1.dp else 3.dp,
        modifier = modifier
            .pressScale(cardInteraction, pressedScale = 0.975f)
            .testTag("rp_character_card_${character.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Portrait Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.18f)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentAlignment = Alignment.Center
            ) {
                if (avatarFile != null) {
                    AsyncImage(
                        model = avatarFile,
                        contentDescription = character.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    RoleplayAvatar(
                        avatarPath = null,
                        fallbackName = character.name,
                        size = 64.dp
                    )
                }

                // Overflow menu button top-right
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Surface(
                        onClick = { menuExpanded = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("rp_character_menu_${character.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = LocalMindIcons.MoreHoriz,
                                contentDescription = "Character actions",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit Card") },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate") },
                            onClick = {
                                menuExpanded = false
                                onDuplicate()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export PNG Card (SillyTavern)") },
                            onClick = {
                                menuExpanded = false
                                onExportPng()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export JSON (V2)") },
                            onClick = {
                                menuExpanded = false
                                onExportJson()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }

                if (character.systemPromptOverride.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "Custom Prompt",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Text Info & Play Action
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = character.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (character.tagline.isNotBlank()) {
                    Text(
                        text = character.tagline,
                        style = LocalMindTypography.thoughtProse,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (character.tags.isNotEmpty()) {
                    WrapFlowRow(horizontalSpacing = 4.dp, verticalSpacing = 4.dp) {
                        character.tags.take(3).forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (character.alternateGreetings.isNotEmpty()) {
                            "${character.alternateGreetings.size + 1} greetings"
                        } else {
                            "Ready"
                        },
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        onClick = onPlay,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("rp_play_${character.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("Play", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PromptPresetCard(
    preset: RoleplayPromptPreset,
    onSetDefault: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (preset.isDefault) semantic.liveEmerald.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rp_prompt_card_${preset.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (preset.isDefault) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.liveEmerald.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "Default",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semantic.liveEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            if (preset.description.isNotBlank()) {
                Text(
                    text = preset.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = preset.systemPrompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(10.dp)
                )
            }
            WrapFlowRow(horizontalSpacing = 8.dp, verticalSpacing = 6.dp) {
                if (!preset.isDefault) {
                    OutlinedButton(onClick = onSetDefault) {
                        Text("Set Default", style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onDuplicate) {
                    Text("Duplicate", style = MaterialTheme.typography.labelSmall)
                }
                if (!preset.isBuiltIn) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonaCard(
    persona: RoleplayPersona,
    canDelete: Boolean,
    onSetDefault: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (persona.isDefault) semantic.liveEmerald.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rp_persona_card_${persona.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RoleplayAvatar(
                    avatarPath = persona.avatarPath,
                    fallbackName = persona.name,
                    size = 48.dp,
                    isUserPersona = true
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = persona.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (persona.isDefault) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = semantic.liveEmerald.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Default",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.liveEmerald,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (persona.description.isNotBlank()) {
                        Text(
                            text = persona.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            WrapFlowRow(horizontalSpacing = 8.dp, verticalSpacing = 6.dp) {
                if (!persona.isDefault) {
                    OutlinedButton(onClick = onSetDefault) {
                        Text("Set Default", style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit", style = MaterialTheme.typography.labelSmall)
                }
                if (canDelete) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
