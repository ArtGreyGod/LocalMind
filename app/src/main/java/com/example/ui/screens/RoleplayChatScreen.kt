package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.engine.EngineLifecycleState
import com.example.domain.engine.LocalModelEntry
import com.example.domain.model.ActiveRoleplaySessionUi
import com.example.domain.model.RoleplayCharacter
import com.example.domain.model.RoleplayPersona
import com.example.domain.model.RoleplayPromptAssembler
import com.example.domain.model.RoleplayPromptPreset
import com.example.ui.components.CharacterCardEditorSheet
import com.example.ui.components.FloatingCircleButton
import com.example.ui.components.LocalMindIcons
import com.example.ui.components.RoleplayAvatar
import com.example.ui.components.RoleplayFormattedText
import com.example.ui.components.RoleplaySceneSettingsSheet
import com.example.ui.theme.LocalMindTypography
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MotionTokens
import com.example.ui.theme.pressScale
import com.example.ui.theme.rememberPrefersReducedMotion
import com.example.ui.theme.tabular
import com.example.ui.viewmodel.ChatMessageUi
import com.example.ui.viewmodel.ChatRole
import com.example.ui.viewmodel.LocalMindUiState
import kotlinx.coroutines.launch

@Composable
fun RoleplayChatScreen(
    session: ActiveRoleplaySessionUi?,
    uiState: LocalMindUiState,
    engineState: EngineLifecycleState,
    activeModel: LocalModelEntry?,
    personas: List<RoleplayPersona>,
    promptPresets: List<RoleplayPromptPreset>,
    onSendPrompt: (String) -> Unit,
    onContinueResponse: () -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerateLastResponse: () -> Unit,
    onSelectBranch: (branchGroupId: String, targetMessageId: String) -> Unit,
    onEditMessageInPlace: (messageId: String, newText: String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onToggleThinking: () -> Unit,
    onUpdateSceneSettings: (personaId: String?, promptPresetId: String?, sceneNote: String) -> Unit,
    onSaveCharacter: (RoleplayCharacter, Uri?, Boolean) -> Unit,
    onOpenModelVault: () -> Unit,
    onOpenTelemetrySheet: () -> Unit,
    onShowStatusBanner: (String) -> Unit,
    onBackToRoleplayHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val reducedMotion = rememberPrefersReducedMotion()
    val semantic = LocalSemanticColors.current

    if (session == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    text = "No Active Roleplay Scene",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Pick a character card from Roleplay Studio to begin an offline scene.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onBackToRoleplayHub) {
                    Text("Open Roleplay Studio")
                }
            }
        }
        return
    }

    var promptInput by rememberSaveable(session.threadId) { mutableStateOf("") }
    var showSceneSettings by rememberSaveable(session.threadId) { mutableStateOf(false) }
    var showEditCharacterSheet by rememberSaveable(session.threadId) { mutableStateOf(false) }
    var scenarioExpanded by rememberSaveable(session.threadId) { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<ChatMessageUi?>(null) }
    var editingMessageDraft by remember { mutableStateOf("") }

    val listState = rememberLazyListState()
    val isAtBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            if (total <= 1) true
            else {
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= total - 2
            }
        }
    }

    val isGenerating = engineState is EngineLifecycleState.Generating
    val isLoading = engineState is EngineLifecycleState.Loading
    val isReady = engineState is EngineLifecycleState.Ready

    val lastMsg = uiState.messages.lastOrNull()
    val anchorIndex = uiState.messages.size + 1
    var previousMessageCount by remember { mutableIntStateOf(uiState.messages.size) }
    LaunchedEffect(uiState.messages.size, lastMsg?.text?.length, lastMsg?.thinkingText?.length) {
        val countIncreased = uiState.messages.size > previousMessageCount
        previousMessageCount = uiState.messages.size
        if (uiState.messages.isNotEmpty() &&
            isAtBottom &&
            !listState.isScrollInProgress &&
            listState.layoutInfo.totalItemsCount > anchorIndex
        ) {
            if (isGenerating || lastMsg?.isStreaming == true) {
                listState.scrollToItem(anchorIndex)
            } else if (countIncreased) {
                listState.animateScrollToItem(anchorIndex)
            }
        }
    }

    if (showSceneSettings) {
        RoleplaySceneSettingsSheet(
            session = session,
            personas = personas,
            promptPresets = promptPresets,
            onApplySettings = onUpdateSceneSettings,
            onEditCharacter = { showEditCharacterSheet = true },
            onOpenModelVault = onOpenModelVault,
            onDismiss = { showSceneSettings = false }
        )
    }

    if (showEditCharacterSheet) {
        CharacterCardEditorSheet(
            initialCharacter = session.character,
            promptPresets = promptPresets,
            onSave = { updated, uri, clear ->
                onSaveCharacter(updated, uri, clear)
                showEditCharacterSheet = false
            },
            onDismiss = { showEditCharacterSheet = false }
        )
    }

    editingMessage?.let { target ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit Roleplay Turn") },
            text = {
                OutlinedTextField(
                    value = editingMessageDraft,
                    onValueChange = { editingMessageDraft = it },
                    minLines = 3,
                    maxLines = 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rp_edit_message_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = editingMessageDraft.trim()
                        editingMessage = null
                        if (updated.isNotEmpty()) {
                            onEditMessageInPlace(target.id, updated)
                        }
                    },
                    enabled = editingMessageDraft.isNotBlank(),
                    modifier = Modifier.testTag("rp_confirm_edit_button")
                ) {
                    Text("Save Turn")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    val resolvedScenario = remember(session.character.scenario, session.character.name, session.effectiveUserName) {
        RoleplayPromptAssembler.substituteMacros(
            text = session.character.scenario,
            charName = session.character.name,
            userName = session.effectiveUserName
        )
    }
    val resolvedSceneNote = remember(session.sceneNote, session.character.name, session.effectiveUserName) {
        RoleplayPromptAssembler.substituteMacros(
            text = session.sceneNote,
            charName = session.character.name,
            userName = session.effectiveUserName
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 112.dp,
                bottom = 178.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "rp_scene_header", contentType = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (engineState is EngineLifecycleState.Idle || engineState is EngineLifecycleState.Error) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rp_load_model_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "No local model loaded",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Load an offline GGUF or LiteRT model to roleplay.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = onOpenModelVault) {
                                    Text("Model Vault")
                                }
                            }
                        }
                    }

                    if (resolvedScenario.isNotBlank() || resolvedSceneNote.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize()
                                .testTag("rp_scenario_card")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { scenarioExpanded = !scenarioExpanded },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = LocalMindIcons.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "SCENE CONTEXT",
                                            style = LocalMindTypography.sectionEyebrow,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (scenarioExpanded) LocalMindIcons.ExpandLess else LocalMindIcons.ExpandMore,
                                        contentDescription = if (scenarioExpanded) "Collapse scenario" else "Expand scenario",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                if (resolvedScenario.isNotBlank()) {
                                    Text(
                                        text = resolvedScenario,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = if (scenarioExpanded) Int.MAX_VALUE else 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (resolvedSceneNote.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Scene Note: $resolvedSceneNote",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = if (scenarioExpanded) Int.MAX_VALUE else 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            itemsIndexed(
                items = uiState.messages,
                key = { _, msg -> msg.id },
                contentType = { _, msg -> msg.role }
            ) { index, msg ->
                val isLastMessage = index == uiState.messages.lastIndex
                val canRegenerate = isReady && !isGenerating && isLastMessage &&
                    msg.role == ChatRole.ASSISTANT && index > 0 &&
                    uiState.messages[index - 1].role == ChatRole.USER

                RoleplayMessageTurnCard(
                    message = msg,
                    character = session.character,
                    persona = session.persona,
                    canRegenerate = canRegenerate,
                    isGenerating = isGenerating,
                    onCopy = {
                        clipboard.setText(AnnotatedString(msg.text))
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShowStatusBanner("Copied roleplay turn")
                    },
                    onEdit = {
                        editingMessage = msg
                        editingMessageDraft = msg.text
                    },
                    onRegenerate = onRegenerateLastResponse,
                    onSelectBranch = onSelectBranch,
                    onDelete = { onDeleteMessage(msg.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(
                            fadeInSpec = if (reducedMotion) null else tween(MotionTokens.DurationStandardMs),
                            fadeOutSpec = if (reducedMotion) null else tween(MotionTokens.DurationQuickMs),
                            placementSpec = if (reducedMotion || msg.isStreaming) null else MotionTokens.listItemSpring<IntOffset>()
                        )
                        .alpha(if (msg.isOutsideContextWindow) 0.55f else 1f)
                )
            }

            item(key = "rp_bottom_anchor", contentType = "anchor") {
                Spacer(Modifier.height(1.dp))
            }
        }

        // Floating Roleplay Top Bar
        RoleplayTopBar(
            session = session,
            engineState = engineState,
            activeModel = activeModel,
            liveDecodeTokPerSec = uiState.liveDecodeTokensPerSec,
            onBack = onBackToRoleplayHub,
            onOpenSceneSettings = { showSceneSettings = true },
            onOpenTelemetrySheet = onOpenTelemetrySheet,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Jump to bottom floating button
        AnimatedVisibility(
            visible = !isAtBottom && uiState.messages.isNotEmpty(),
            enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(MotionTokens.DurationQuickMs)) + scaleIn(initialScale = 0.88f),
            exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(MotionTokens.DurationQuickMs)) + scaleOut(targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 148.dp)
        ) {
            FloatingCircleButton(
                onClick = {
                    coroutineScope.launch {
                        listState.animateScrollToItem(anchorIndex)
                    }
                },
                icon = LocalMindIcons.ArrowDownward,
                contentDescription = stringResource(R.string.btn_jump_to_bottom)
            )
        }

        // Floating Roleplay Composer Dock
        RoleplayComposerDock(
            promptInput = promptInput,
            onPromptChange = { promptInput = it },
            characterName = session.character.name,
            userName = session.effectiveUserName,
            isGenerating = isGenerating,
            isLoading = isLoading,
            isReady = isReady,
            loadingStage = (engineState as? EngineLifecycleState.Loading)?.stage,
            enableThinking = uiState.tuning.enableThinking,
            onSend = {
                val text = promptInput.trim()
                if (text.isNotEmpty()) {
                    promptInput = ""
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSendPrompt(text)
                }
            },
            onContinue = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onContinueResponse()
            },
            onStop = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onStopGeneration()
            },
            onToggleThinking = onToggleThinking,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun RoleplayTopBar(
    session: ActiveRoleplaySessionUi,
    engineState: EngineLifecycleState,
    activeModel: LocalModelEntry?,
    liveDecodeTokPerSec: Double,
    onBack: () -> Unit,
    onOpenSceneSettings: () -> Unit,
    onOpenTelemetrySheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val pillInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .align(Alignment.Center)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FloatingCircleButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBack()
                },
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Back to Roleplay Studio",
                iconSize = 22.dp,
                modifier = Modifier.testTag("rp_chat_back_button")
            )

            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenSceneSettings()
                },
                interactionSource = pillInteraction,
                shape = RoundedCornerShape(24.dp),
                color = semantic.floatingSurface,
                shadowElevation = if (semantic.isDark) 2.dp else 5.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 46.dp)
                    .pressScale(pillInteraction, pressedScale = 0.98f)
                    .testTag("rp_scene_settings_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RoleplayAvatar(
                        avatarPath = session.character.avatarPath,
                        fallbackName = session.character.name,
                        size = 32.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = session.character.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = buildString {
                            append("as ")
                            append(session.effectiveUserName)
                            append(" · ")
                            when {
                                liveDecodeTokPerSec > 0.0 -> append("${"%.1f".format(liveDecodeTokPerSec)} t/s")
                                activeModel != null -> append(activeModel.displayName)
                                else -> append("No model loaded")
                            }
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val dotColor = when (engineState) {
                        is EngineLifecycleState.Ready,
                        is EngineLifecycleState.Generating,
                        is EngineLifecycleState.Loading -> semantic.liveEmerald
                        is EngineLifecycleState.Error -> MaterialTheme.colorScheme.error
                        is EngineLifecycleState.Idle -> MaterialTheme.colorScheme.outline
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }

            FloatingCircleButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenTelemetrySheet()
                },
                icon = LocalMindIcons.Tune,
                contentDescription = "Inference tuning & settings",
                iconSize = 20.dp,
                modifier = Modifier.testTag("rp_tuning_button")
            )
        }
    }
}

@Composable
private fun RoleplayMessageTurnCard(
    message: ChatMessageUi,
    character: RoleplayCharacter,
    persona: RoleplayPersona?,
    canRegenerate: Boolean,
    isGenerating: Boolean,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onRegenerate: () -> Unit,
    onSelectBranch: (branchGroupId: String, targetMessageId: String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val isUser = message.role == ChatRole.USER
    val speakerName = if (isUser) {
        persona?.name?.takeIf { it.isNotBlank() } ?: "User"
    } else {
        character.name
    }

    val siblings = message.siblingIds
    val currentBranchIdx = siblings.indexOf(message.id).coerceAtLeast(0)
    val hasMultipleDrafts = !isUser && siblings.size > 1
    var thoughtExpanded by remember(message.id) { mutableStateOf(false) }

    var cumulativeDragX by remember(message.id) { mutableFloatStateOf(0f) }

    val swipeModifier = if (!isUser && !message.isStreaming && (hasMultipleDrafts || canRegenerate)) {
        Modifier.pointerInput(message.id, siblings, canRegenerate) {
            detectHorizontalDragGestures(
                onDragStart = { cumulativeDragX = 0f },
                onHorizontalDrag = { _, dragAmount -> cumulativeDragX += dragAmount },
                onDragEnd = {
                    val threshold = 72f
                    if (cumulativeDragX > threshold && currentBranchIdx > 0) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectBranch(message.branchGroupId, siblings[currentBranchIdx - 1])
                    } else if (cumulativeDragX < -threshold) {
                        if (currentBranchIdx < siblings.lastIndex) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectBranch(message.branchGroupId, siblings[currentBranchIdx + 1])
                        } else if (canRegenerate) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRegenerate()
                        }
                    }
                    cumulativeDragX = 0f
                }
            )
        }
    } else {
        Modifier
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isUser) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            semantic.floatingSurface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isUser) {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
            }
        ),
        shadowElevation = if (!isUser && !semantic.isDark) 3.dp else 0.dp,
        modifier = modifier
            .then(swipeModifier)
            .testTag("rp_turn_${message.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Speaker Header with Circular Avatar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RoleplayAvatar(
                    avatarPath = if (isUser) persona?.avatarPath else character.avatarPath,
                    fallbackName = speakerName,
                    size = 34.dp,
                    isUserPersona = isUser
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = speakerName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isUser && message.turnOrder == 0 && siblings.size > 1) {
                        Text(
                            text = "Opening Greeting · Swipe for alternate intros",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (!isUser && message.isStreaming) {
                        Text(
                            text = if (message.isThinking) "Thinking in character..." else "Writing...",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.liveEmerald
                        )
                    }
                }
                if (hasMultipleDrafts) {
                    RoleplaySwipePill(
                        messageId = message.id,
                        currentIndex = currentBranchIdx,
                        totalCount = siblings.size,
                        onPrevious = {
                            if (currentBranchIdx > 0) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectBranch(message.branchGroupId, siblings[currentBranchIdx - 1])
                            }
                        },
                        onNext = {
                            if (currentBranchIdx < siblings.lastIndex) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectBranch(message.branchGroupId, siblings[currentBranchIdx + 1])
                            }
                        }
                    )
                }
            }

            // Optional collapsible thought trace
            if (!isUser && message.thinkingText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { thoughtExpanded = !thoughtExpanded }
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (message.isThinking) "INNER THOUGHTS (STREAMING)" else "INNER THOUGHTS",
                                style = LocalMindTypography.sectionEyebrow,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = if (thoughtExpanded) LocalMindIcons.ExpandLess else LocalMindIcons.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        AnimatedVisibility(visible = thoughtExpanded) {
                            Text(
                                text = message.thinkingText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }

            // Immersive Formatted Roleplay Prose
            if (message.text.isNotBlank() || message.isStreaming) {
                RoleplayFormattedText(
                    text = message.text,
                    isStreaming = message.isStreaming
                )
            }

            // Compact Action Bar
            if (!message.isStreaming) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = LocalMindIcons.ContentCopy,
                            contentDescription = "Copy turn",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        enabled = !isGenerating,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit turn",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (canRegenerate) {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRegenerate()
                            },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("rp_regenerate_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Swipe new draft",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    if (!isGenerating && !(message.turnOrder == 0 && !isUser)) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = LocalMindIcons.DeleteOutline,
                                contentDescription = "Delete turn",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleplaySwipePill(
    messageId: String,
    currentIndex: Int,
    totalCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.testTag("rp_swipe_controls_$messageId")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            IconButton(
                onClick = onPrevious,
                enabled = currentIndex > 0,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("rp_swipe_prev_$messageId")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous draft",
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = "${currentIndex + 1} / $totalCount",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(
                onClick = onNext,
                enabled = currentIndex < totalCount - 1,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("rp_swipe_next_$messageId")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next draft",
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun RoleplayComposerDock(
    promptInput: String,
    onPromptChange: (String) -> Unit,
    characterName: String,
    userName: String,
    isGenerating: Boolean,
    isLoading: Boolean,
    isReady: Boolean,
    loadingStage: String?,
    enableThinking: Boolean,
    onSend: () -> Unit,
    onContinue: () -> Unit,
    onStop: () -> Unit,
    onToggleThinking: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val reducedMotion = rememberPrefersReducedMotion()
    var isFocused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
        },
        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationQuickMs),
        label = "rpComposerBorder"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .align(Alignment.Center)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isGenerating || isLoading) {
                Text(
                    text = if (isLoading) loadingStage ?: "Loading weights..." else "$characterName is responding...",
                    style = MaterialTheme.typography.labelMedium,
                    color = semantic.liveEmerald,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = semantic.floatingSurface,
                shadowElevation = if (semantic.isDark) 3.dp else 8.dp,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (promptInput.isEmpty()) {
                            Text(
                                text = "Reply as $userName (*action* or \"speech\")...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = promptInput,
                            onValueChange = onPromptChange,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isFocused = it.isFocused }
                                .testTag("rp_prompt_input")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RoleplayQuickChip(
                                label = "*Action*",
                                onClick = {
                                    onPromptChange(
                                        if (promptInput.isBlank()) "*...*"
                                        else "${promptInput.trimEnd()} *...*"
                                    )
                                }
                            )
                            RoleplayQuickChip(
                                label = "((OOC))",
                                onClick = {
                                    onPromptChange(
                                        if (promptInput.isBlank()) "(( ))"
                                        else "${promptInput.trimEnd()} (( ))"
                                    )
                                }
                            )
                            RoleplayQuickChip(
                                label = "Continue",
                                enabled = isReady && !isGenerating,
                                onClick = onContinue
                            )
                            RoleplayQuickChip(
                                label = if (enableThinking) "Think" else "Direct",
                                highlighted = enableThinking,
                                onClick = onToggleThinking
                            )
                        }

                        Spacer(Modifier.width(8.dp))

                        AnimatedContent(
                            targetState = isGenerating,
                            transitionSpec = {
                                fadeIn(tween(MotionTokens.DurationQuickMs)) togetherWith
                                    fadeOut(tween(MotionTokens.DurationQuickMs))
                            },
                            label = "rpSendStopMorph"
                        ) { generating ->
                            if (generating) {
                                Surface(
                                    onClick = onStop,
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("rp_stop_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = LocalMindIcons.Stop,
                                            contentDescription = "Stop roleplay generation",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else {
                                val canSend = isReady && promptInput.isNotBlank()
                                Surface(
                                    onClick = onSend,
                                    enabled = canSend,
                                    shape = CircleShape,
                                    color = if (canSend) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (canSend) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("rp_send_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = LocalMindIcons.ArrowUpward,
                                            contentDescription = "Send roleplay message",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleplayQuickChip(
    label: String,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(999.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        contentColor = if (highlighted) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            }
        ),
        modifier = Modifier.defaultMinSize(minHeight = 32.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}
