package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import android.content.pm.PackageManager
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.engine.MemoryPressureWarning
import com.example.data.local.DocumentCitationUi
import com.example.data.local.IndexedDocumentEntity
import com.example.data.local.SlashCommandItem
import com.example.domain.engine.EngineLifecycleState
import com.example.domain.engine.LocalModelEntry
import com.example.ui.components.AttachedDocumentsStrip
import com.example.ui.components.BranchSwitcherPill
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.CitationsChipRow
import com.example.ui.components.ContextWindowGaugePill
import com.example.ui.components.FloatingCircleButton
import com.example.ui.components.FloatingPillButton
import com.example.ui.components.LocalMindIcons
import com.example.ui.components.LocalMindLogoMark
import com.example.ui.components.MarkdownText
import com.example.ui.components.PendingAttachmentCard
import com.example.ui.components.SlashCommandPopover
import com.example.ui.components.VoiceListeningBanner
import com.example.ui.theme.LocalMindTypography
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MotionTokens
import com.example.ui.theme.pressScale
import com.example.ui.theme.rememberPrefersReducedMotion
import com.example.ui.theme.staggeredEntrance
import com.example.ui.theme.tabular
import com.example.ui.viewmodel.ChatMessageUi
import com.example.ui.viewmodel.ChatRole
import com.example.ui.viewmodel.LocalMindUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    uiState: LocalMindUiState,
    engineState: EngineLifecycleState,
    activeModel: LocalModelEntry?,
    onSendPrompt: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onResetConversation: () -> Unit,
    onRegenerateLastResponse: () -> Unit,
    onEditLastUserMessage: (String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onBuildMarkdownTranscript: () -> String,
    onShowStatusBanner: (String) -> Unit,
    onAttachImageUri: (Uri) -> Unit,
    onClearPendingImage: () -> Unit,
    onRemovePendingImage: (String) -> Unit = {},
    onToggleThinking: () -> Unit,
    onOpenModelVault: () -> Unit,
    onOpenTelemetrySheet: () -> Unit,
    modifier: Modifier = Modifier,
    attachedDocuments: List<IndexedDocumentEntity> = emptyList(),
    slashCommands: List<SlashCommandItem> = emptyList(),
    isListening: Boolean = false,
    partialTranscript: String = "",
    speakingMessageId: String? = null,
    onAttachDocumentUri: (Uri) -> Unit = {},
    onRemoveDocument: (String) -> Unit = {},
    onExecuteSlashAction: (String) -> Unit = {},
    onSelectBranch: (branchGroupId: String, targetMessageId: String) -> Unit = { _, _ -> },
    onTrimOlderContextTurns: () -> Unit = {},
    onStartVoiceDictation: ((String) -> Unit) -> Unit = {},
    onStopVoiceDictation: () -> Unit = {},
    onToggleReadAloud: (String, String) -> Unit = { _, _ -> },
    onOpenThreadsHub: () -> Unit = {},
    onOpenRoleplay: () -> Unit = {},
    onDismissMemoryWarning: () -> Unit = {},
    onTrimContextFromMemoryWarning: () -> Unit = {},
    onUnloadFromMemoryWarning: () -> Unit = {},
    onSaveDraft: (String?, String) -> Unit = { _, _ -> },
    onRestoreDraft: (String?) -> String = { "" },
    pendingSharedText: String? = null,
    onConsumeSharedText: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val reducedMotion = rememberPrefersReducedMotion()
    val semantic = LocalSemanticColors.current

    // Composer draft is scoped to the active thread: switching threads swaps the draft
    // (persisted in the ViewModel session store), and rememberSaveable survives process death.
    val activeThreadId = uiState.activeThreadId
    val promptInputState = rememberSaveable(activeThreadId) {
        mutableStateOf(onRestoreDraft(activeThreadId))
    }
    var showCameraDialog by rememberSaveable { mutableStateOf(false) }
    var editingPromptText by rememberSaveable { mutableStateOf<String?>(null) }
    var showTrimConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var inspectingCitation by remember { mutableStateOf<DocumentCitationUi?>(null) }

    // Text shared into LocalMind from other apps seeds the composer.
    LaunchedEffect(pendingSharedText) {
        if (!pendingSharedText.isNullOrBlank()) {
            promptInputState.value = pendingSharedText
            onConsumeSharedText()
        }
    }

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
    val anchorIndex = uiState.messages.size
    var previousMessageCount by remember { mutableIntStateOf(uiState.messages.size) }
    LaunchedEffect(anchorIndex, lastMsg?.text?.length, lastMsg?.thinkingText?.length) {
        val countIncreased = anchorIndex > previousMessageCount
        previousMessageCount = anchorIndex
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

    val exportAction = remember(onBuildMarkdownTranscript, onShowStatusBanner) {
        {
            val md = onBuildMarkdownTranscript()
            // Long transcripts overflow the ~1 MB binder buffer if pushed through intent
            // extras; share via a FileProvider-cached file instead, with a truncated
            // clipboard copy as a convenience.
            runCatching {
                val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val outFile = File(exportsDir, "localmind_transcript_${System.currentTimeMillis()}.md")
                outFile.writeText(md)
                val shareUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/markdown"
                    putExtra(Intent.EXTRA_SUBJECT, "LocalMind Chat Transcript")
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Export Markdown Transcript"))
                runCatching { clipboard.setText(AnnotatedString(md.take(100_000))) }
                onShowStatusBanner("Markdown transcript exported (large transcripts shared as file)")
            }.onFailure {
                onShowStatusBanner("Export failed: ${it.message ?: "unknown error"}")
            }
            Unit
        }
    }

    DisposableEffect(isGenerating, uiState.keepScreenOnDuringInference) {
        val window = context.findActivity()?.window
        val shouldKeepOn = isGenerating && uiState.keepScreenOnDuringInference
        if (shouldKeepOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    if (showCameraDialog) {
        CameraCaptureDialog(
            onPhotoCaptured = { uri ->
                showCameraDialog = false
                onAttachImageUri(uri)
            },
            onDismiss = { showCameraDialog = false }
        )
    }

    if (showTrimConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showTrimConfirmDialog = false },
            title = { Text("Trim Active Context Window?") },
            text = {
                Text(
                    "Older turns will be excluded from the model's active KV cache to reclaim headroom, while remaining readable in your local thread history.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showTrimConfirmDialog = false
                        onTrimOlderContextTurns()
                    }
                ) {
                    Text("Trim Older Turns")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTrimConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    inspectingCitation?.let { cit ->
        AlertDialog(
            onDismissRequest = { inspectingCitation = null },
            title = { Text("${cit.documentName} · ${cit.sectionLabel}") },
            text = {
                Text(
                    text = cit.snippet,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { inspectingCitation = null }) {
                    Text("Close")
                }
            }
        )
    }

    if (editingPromptText != null) {
        AlertDialog(
            onDismissRequest = { editingPromptText = null },
            title = { Text("Edit & Resend Prompt") },
            text = {
                OutlinedTextField(
                    value = editingPromptText.orEmpty(),
                    onValueChange = { editingPromptText = it },
                    minLines = 2,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_prompt_dialog_field")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = editingPromptText.orEmpty()
                        editingPromptText = null
                        onEditLastUserMessage(updated)
                    },
                    enabled = !editingPromptText.isNullOrBlank(),
                    modifier = Modifier.testTag("confirm_edit_prompt_button")
                ) {
                    Text("Resend")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingPromptText = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    val lastUserIndex = remember(uiState.messages) {
        uiState.messages.indexOfLast { it.role == ChatRole.USER }
    }

    val activeContextUsed = remember(uiState.memoryStats, uiState.estimatedContextTokens) {
        val reported = uiState.memoryStats?.kvCacheUsedTokens ?: 0
        if (reported > 0) reported else uiState.estimatedContextTokens
    }
    val activeContextMax = remember(uiState.memoryStats, uiState.tuning.contextLength) {
        val reportedMax = uiState.memoryStats?.kvCacheMaxTokens ?: 0
        if (reportedMax > 0) reportedMax else uiState.tuning.contextLength
    }
    val canTrimContext = remember(uiState.messages) {
        uiState.messages.count { !it.isOutsideContextWindow } > 2
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        val copyMessageStable = remember(clipboard, haptics, onShowStatusBanner) {
            { content: String ->
                clipboard.setText(AnnotatedString(content))
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onShowStatusBanner("Message copied")
            }
        }
        val inspectCitationStable = remember {
            { cit: DocumentCitationUi -> inspectingCitation = cit }
        }
        val editPromptStable = remember {
            { originalText: String -> editingPromptText = originalText }
        }

        AnimatedContent(
            targetState = uiState.messages.isEmpty(),
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (fadeIn(tween(MotionTokens.DurationPanelMs, easing = MotionTokens.EaseOutStrong)) +
                        slideInVertically(animationSpec = MotionTokens.gentleSpring()) { it / 16 }) togetherWith
                        (fadeOut(tween(MotionTokens.DurationQuickMs)) +
                            slideOutVertically(animationSpec = tween(MotionTokens.DurationQuickMs)) { -it / 24 })
                }
            },
            modifier = Modifier.fillMaxSize(),
            label = "workbenchEmptyToChat"
        ) { isEmpty ->
            if (isEmpty) {
                WorkbenchEmptyState(
                    isModelLoaded = isReady || isGenerating,
                    activeModel = activeModel,
                    onOpenModelVault = onOpenModelVault,
                    onPickSuggestion = { suggestion -> promptInputState.value = suggestion },
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(top = 96.dp, bottom = 148.dp)
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .align(Alignment.TopCenter)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 128.dp,
                            bottom = 168.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(22.dp)
                    ) {
                        itemsIndexed(
                            items = uiState.messages,
                            key = { _, msg -> msg.id },
                            contentType = { _, msg -> msg.role }
                        ) { index, msg ->
                            val prevMsg = if (index > 0) uiState.messages[index - 1] else null
                            val showTrimBoundary = prevMsg?.isOutsideContextWindow == true && !msg.isOutsideContextWindow

                            val isLastMessage = index == uiState.messages.lastIndex
                            val canRegenerate = isReady && !isGenerating && isLastMessage &&
                                msg.role == ChatRole.ASSISTANT && index > 0 &&
                                uiState.messages[index - 1].role == ChatRole.USER
                            val canEditPrompt = isReady && !isGenerating &&
                                msg.role == ChatRole.USER && index == lastUserIndex

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(
                                        fadeInSpec = if (reducedMotion) null else tween(
                                            MotionTokens.DurationStandardMs,
                                            easing = MotionTokens.EaseOutStrong
                                        ),
                                        fadeOutSpec = null,
                                        placementSpec = if (reducedMotion || msg.isStreaming) null else MotionTokens.listItemSpring<IntOffset>()
                                    )
                            ) {
                                if (showTrimBoundary) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.5.dp)
                                        Text(
                                            text = "ACTIVE CONTEXT WINDOW",
                                            style = LocalMindTypography.sectionEyebrow,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.5.dp)
                                    }
                                }

                                EditorialChatItem(
                                    message = msg,
                                    canRegenerate = canRegenerate,
                                    canEditPrompt = canEditPrompt,
                                    isSpeakingThis = speakingMessageId == msg.id,
                                    onCopyMessage = copyMessageStable,
                                    onToggleReadAloud = onToggleReadAloud,
                                    onSelectBranch = onSelectBranch,
                                    onInspectCitation = inspectCitationStable,
                                    onRegenerate = onRegenerateLastResponse,
                                    onEditPrompt = editPromptStable,
                                    onDeleteMessage = onDeleteMessage,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .alpha(if (msg.isOutsideContextWindow) 0.55f else 1f)
                                )
                            }
                        }

                        item(key = "bottom_anchor", contentType = "anchor") {
                            Spacer(modifier = Modifier.height(1.dp))
                        }
                    }
                }
            }
        }

        // Layer 2: Floating Top Bar + Workspace / Context Window Gauge + Warn-First Low-Memory Banner
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            FloatingThreadTopBar(
                engineState = engineState,
                activeModel = activeModel,
                workspaceName = uiState.activeWorkspaceName,
                liveDecodeTokPerSec = uiState.liveDecodeTokensPerSec,
                contextUsedTokens = activeContextUsed,
                contextMaxTokens = activeContextMax,
                canTrimContext = canTrimContext,
                onTrimContextClick = { showTrimConfirmDialog = true },
                onOpenThreadsHub = onOpenThreadsHub,
                onOpenRoleplay = onOpenRoleplay,
                onOpenModelVault = onOpenModelVault,
                onResetConversation = onResetConversation,
                onOpenTelemetrySheet = onOpenTelemetrySheet
            )

            AnimatedVisibility(
                visible = uiState.memoryPressureWarning != null,
                enter = if (reducedMotion) EnterTransition.None else (fadeIn(tween(MotionTokens.DurationStandardMs)) + expandVertically(MotionTokens.gentleSpring())),
                exit = if (reducedMotion) ExitTransition.None else (fadeOut(tween(MotionTokens.DurationQuickMs)) + shrinkVertically(MotionTokens.snappySpring()))
            ) {
                uiState.memoryPressureWarning?.let { warning ->
                    LowMemoryWarningBanner(
                        warning = warning,
                        canTrimContext = canTrimContext,
                        onTrimContext = onTrimContextFromMemoryWarning,
                        onUnloadModel = onUnloadFromMemoryWarning,
                        onDismiss = onDismissMemoryWarning
                    )
                }
            }
        }

        // Layer 3: Jump to bottom floating pill
        AnimatedVisibility(
            visible = !isAtBottom && uiState.messages.isNotEmpty(),
            enter = if (reducedMotion) EnterTransition.None else (
                fadeIn(tween(MotionTokens.DurationStandardMs, easing = MotionTokens.EaseOutStrong)) +
                    scaleIn(
                        initialScale = 0.88f,
                        animationSpec = MotionTokens.tactileSpring()
                    )
                ),
            exit = if (reducedMotion) ExitTransition.None else (
                fadeOut(tween(MotionTokens.DurationQuickMs)) +
                    scaleOut(targetScale = 0.88f, animationSpec = tween(MotionTokens.DurationQuickMs))
                ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 128.dp)
        ) {
            FloatingCircleButton(
                onClick = {
                    coroutineScope.launch {
                        listState.animateScrollToItem(anchorIndex)
                    }
                },
                icon = LocalMindIcons.ArrowDownward,
                contentDescription = stringResource(R.string.btn_jump_to_bottom),
                modifier = Modifier.testTag("jump_to_bottom_button")
            )
        }

        // Layer 4: Isolated Floating Composer Dock so typing never recomposes the LazyColumn
        FloatingComposerDock(
            promptInputState = promptInputState,
            hasMessages = uiState.messages.isNotEmpty(),
            isGenerating = isGenerating,
            isLoading = isLoading,
            isReady = isReady,
            loadingStage = (engineState as? EngineLifecycleState.Loading)?.stage,
            isThinkingStream = lastMsg?.isThinking == true,
            isPreparingImage = uiState.isPreparingImage,
            isIndexingDocument = uiState.isIndexingDocument,
            pendingImages = uiState.attachedImages,
            enableThinking = uiState.tuning.enableThinking,
            activeModelVisionCapable = activeModel == null || activeModel.isVisionCapable,
            attachedDocuments = attachedDocuments,
            slashCommands = slashCommands,
            isListening = isListening,
            partialTranscript = partialTranscript,
            onSendPrompt = onSendPrompt,
            onStopGeneration = onStopGeneration,
            onToggleThinking = onToggleThinking,
            onAttachImageUri = onAttachImageUri,
            onClearPendingImage = onClearPendingImage,
            onRemovePendingImage = onRemovePendingImage,
            onAttachDocumentUri = onAttachDocumentUri,
            onRemoveDocument = onRemoveDocument,
            onExecuteSlashAction = onExecuteSlashAction,
            onStartVoiceDictation = onStartVoiceDictation,
            onStopVoiceDictation = onStopVoiceDictation,
            onOpenCamera = { showCameraDialog = true },
            onOpenTelemetrySheet = onOpenTelemetrySheet,
            onExportMarkdown = exportAction,
            onResetConversation = onResetConversation,
            onShowStatusBanner = onShowStatusBanner,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun FloatingComposerDock(
    promptInputState: MutableState<String>,
    hasMessages: Boolean,
    isGenerating: Boolean,
    isLoading: Boolean,
    isReady: Boolean,
    loadingStage: String?,
    isThinkingStream: Boolean,
    isPreparingImage: Boolean,
    isIndexingDocument: Boolean,
    pendingImages: List<com.example.domain.engine.PreparedImage>,
    enableThinking: Boolean,
    activeModelVisionCapable: Boolean,
    attachedDocuments: List<IndexedDocumentEntity>,
    slashCommands: List<SlashCommandItem>,
    isListening: Boolean,
    partialTranscript: String,
    onSendPrompt: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onToggleThinking: () -> Unit,
    onAttachImageUri: (Uri) -> Unit,
    onClearPendingImage: () -> Unit,
    onRemovePendingImage: (String) -> Unit,
    onAttachDocumentUri: (Uri) -> Unit,
    onRemoveDocument: (String) -> Unit,
    onExecuteSlashAction: (String) -> Unit,
    onStartVoiceDictation: ((String) -> Unit) -> Unit,
    onStopVoiceDictation: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenTelemetrySheet: () -> Unit,
    onExportMarkdown: () -> Unit,
    onResetConversation: () -> Unit,
    onShowStatusBanner: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberPrefersReducedMotion()
    val semantic = LocalSemanticColors.current

    var promptInput by promptInputState
    var showAttachmentTray by remember { mutableStateOf(false) }
    var isInputFocused by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        uris.forEach { uri -> onAttachImageUri(uri) }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAttachDocumentUri(uri)
    }

    val appendDictatedText: (String) -> Unit = { spoken ->
        promptInput = if (promptInput.isBlank()) spoken else "${promptInput.trimEnd()} $spoken"
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartVoiceDictation(appendDictatedText)
        } else {
            onShowStatusBanner("Microphone permission is required for offline voice dictation.")
        }
    }

    val launchDocumentPicker = {
        documentPickerLauncher.launch(
            arrayOf("application/pdf", "text/*", "application/json")
        )
    }

    val matchingSlashCommands = remember(promptInput, slashCommands) {
        if (!promptInput.startsWith("/")) emptyList()
        else {
            val filter = promptInput.removePrefix("/").substringBefore(' ').trim().lowercase()
            slashCommands.filter {
                filter.isEmpty() || it.trigger.lowercase().contains(filter) || it.label.lowercase().contains(filter)
            }
        }
    }

    val composerBorderColor by animateColorAsState(
        targetValue = when {
            isInputFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
            showAttachmentTray -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f)
        },
        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationStandardMs, easing = MotionTokens.EaseOutStrong),
        label = "composerBorderColor"
    )
    val plusRotation by animateFloatAsState(
        targetValue = if (showAttachmentTray) 45f else 0f,
        animationSpec = if (reducedMotion) tween(0) else MotionTokens.tactileSpring(),
        label = "composerPlusRotation"
    )
    val plusContainerColor by animateColorAsState(
        targetValue = if (showAttachmentTray) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationQuickMs, easing = MotionTokens.EaseOutStrong),
        label = "plusContainerColor"
    )
    val plusIconColor by animateColorAsState(
        targetValue = if (showAttachmentTray) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationQuickMs, easing = MotionTokens.EaseOutStrong),
        label = "plusIconColor"
    )

    val thinkContainerColor by animateColorAsState(
        targetValue = if (enableThinking) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
        } else {
            Color.Transparent
        },
        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationStandardMs, easing = MotionTokens.EaseOutStrong),
        label = "thinkContainerColor"
    )
    val thinkContentColor by animateColorAsState(
        targetValue = if (enableThinking) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
        },
        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationStandardMs, easing = MotionTokens.EaseOutStrong),
        label = "thinkContentColor"
    )
    val thinkBorderColor by animateColorAsState(
        targetValue = if (enableThinking) {
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.36f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationStandardMs, easing = MotionTokens.EaseOutStrong),
        label = "thinkBorderColor"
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
            AnimatedVisibility(
                visible = matchingSlashCommands.isNotEmpty(),
                enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(MotionTokens.DurationQuickMs)) + expandVertically(MotionTokens.gentleSpring()),
                exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(110)) + shrinkVertically(MotionTokens.snappySpring())
            ) {
                SlashCommandPopover(
                    commands = matchingSlashCommands,
                    onSelectCommand = { cmd ->
                        if (cmd.isActionCommand) {
                            promptInput = ""
                            onExecuteSlashAction(cmd.id)
                        } else {
                            promptInput = cmd.promptBody
                        }
                    }
                )
            }

            AnimatedVisibility(
                visible = isListening,
                enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(MotionTokens.DurationQuickMs)) + expandVertically(MotionTokens.gentleSpring()),
                exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(110)) + shrinkVertically(MotionTokens.snappySpring())
            ) {
                VoiceListeningBanner(
                    partialTranscript = partialTranscript,
                    onStopDictation = onStopVoiceDictation
                )
            }

            AnimatedVisibility(
                visible = isGenerating || isLoading || isPreparingImage,
                enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(MotionTokens.DurationStandardMs)) + expandVertically(MotionTokens.gentleSpring()),
                exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(MotionTokens.DurationQuickMs)) + shrinkVertically(MotionTokens.snappySpring())
            ) {
                val statusLabel = when {
                    isPreparingImage -> "Preparing image..."
                    isLoading -> loadingStage ?: "Loading weights..."
                    isThinkingStream -> "Thinking"
                    else -> "Working"
                }
                WorkingStatusIndicator(label = statusLabel)
            }

            AnimatedVisibility(
                visible = attachedDocuments.isNotEmpty() || isIndexingDocument,
                enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(MotionTokens.DurationStandardMs)) + expandVertically(MotionTokens.gentleSpring()),
                exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(MotionTokens.DurationQuickMs)) + shrinkVertically(MotionTokens.snappySpring())
            ) {
                AttachedDocumentsStrip(
                    documents = attachedDocuments,
                    isIndexing = isIndexingDocument,
                    onRemoveDocument = onRemoveDocument
                )
            }

            AnimatedVisibility(
                visible = pendingImages.isNotEmpty() || isPreparingImage,
                enter = if (reducedMotion) EnterTransition.None else (
                    fadeIn(tween(MotionTokens.DurationStandardMs, easing = MotionTokens.EaseOutStrong)) +
                        expandVertically(MotionTokens.gentleSpring())
                    ),
                exit = if (reducedMotion) ExitTransition.None else (
                    fadeOut(tween(MotionTokens.DurationQuickMs)) +
                        shrinkVertically(MotionTokens.snappySpring())
                    )
            ) {
                PendingAttachmentCard(
                    images = pendingImages,
                    isPreparing = isPreparingImage,
                    visionWarning = !activeModelVisionCapable,
                    onPickVisionPrompt = { quick -> promptInput = quick },
                    onClear = onClearPendingImage
                )
            }

            // Unified, calm prompt composer card with inline expandable tools & understated bottom bar
            val plusInteraction = remember { MutableInteractionSource() }
            val thinkInteraction = remember { MutableInteractionSource() }
            val sendInteraction = remember { MutableInteractionSource() }
            val stopInteraction = remember { MutableInteractionSource() }
            val micInteraction = remember { MutableInteractionSource() }

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = semantic.floatingSurface,
                shadowElevation = if (semantic.isDark) 3.dp else 8.dp,
                border = BorderStroke(1.dp, composerBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = if (reducedMotion) tween(0) else MotionTokens.gentleSpring()
                    )
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Input field with generous breathing room
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (promptInput.isEmpty()) {
                            Text(
                                text = if (!hasMessages) {
                                    stringResource(R.string.prompt_hint)
                                } else {
                                    "Follow up or type /..."
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = promptInput,
                            onValueChange = { promptInput = it },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isInputFocused = it.isFocused }
                                .testTag("prompt_input_field")
                        )
                    }

                    // Inline expandable attachment & utility tray (hidden by default to keep composer serene)
                    AnimatedVisibility(
                        visible = showAttachmentTray,
                        enter = if (reducedMotion) EnterTransition.None else (
                            fadeIn(tween(MotionTokens.DurationStandardMs, easing = MotionTokens.EaseOutStrong)) +
                                expandVertically(animationSpec = MotionTokens.gentleSpring())
                            ),
                        exit = if (reducedMotion) ExitTransition.None else (
                            fadeOut(tween(MotionTokens.DurationQuickMs)) +
                                shrinkVertically(animationSpec = MotionTokens.snappySpring())
                            )
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ComposerTrayChip(
                                    icon = LocalMindIcons.Description,
                                    label = "Docs",
                                    contentDescription = stringResource(R.string.btn_attach_document),
                                    onClick = {
                                        showAttachmentTray = false
                                        launchDocumentPicker()
                                    },
                                    modifier = Modifier.testTag("attach_document_button")
                                )
                                ComposerTrayChip(
                                    icon = LocalMindIcons.AddPhotoAlternate,
                                    label = "Photo",
                                    contentDescription = stringResource(R.string.btn_attach_photo),
                                    onClick = {
                                        showAttachmentTray = false
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("photo_picker_button")
                                )
                                ComposerTrayChip(
                                    icon = LocalMindIcons.CameraAlt,
                                    label = "Camera",
                                    contentDescription = stringResource(R.string.btn_capture_camera),
                                    onClick = {
                                        showAttachmentTray = false
                                        onOpenCamera()
                                    },
                                    modifier = Modifier.testTag("camera_capture_button")
                                )
                                ComposerTrayChip(
                                    icon = LocalMindIcons.Tune,
                                    label = "Commands",
                                    contentDescription = "Slash commands",
                                    onClick = {
                                        showAttachmentTray = false
                                        promptInput = "/"
                                    }
                                )
                                if (hasMessages) {
                                    ComposerTrayChip(
                                        icon = Icons.Rounded.Share,
                                        label = "Export",
                                        contentDescription = stringResource(R.string.btn_export_markdown),
                                        onClick = {
                                            showAttachmentTray = false
                                            onExportMarkdown()
                                        },
                                        modifier = Modifier.testTag("export_markdown_button")
                                    )
                                    ComposerTrayChip(
                                        icon = Icons.Rounded.Refresh,
                                        label = "New",
                                        contentDescription = "New thread",
                                        onClick = {
                                            showAttachmentTray = false
                                            onResetConversation()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Calm bottom utility bar: [+] [Think] ............ [Mic / Send / Stop]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showAttachmentTray = !showAttachmentTray
                                },
                                interactionSource = plusInteraction,
                                shape = CircleShape,
                                color = plusContainerColor,
                                modifier = Modifier
                                    .size(40.dp)
                                    .minimumInteractiveComponentSize()
                                    .pressScale(plusInteraction, pressedScale = 0.90f)
                                    .testTag("composer_attach_toggle")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = if (showAttachmentTray) "Close attachments" else "Attach files or actions",
                                        tint = plusIconColor,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .graphicsLayer { rotationZ = plusRotation }
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleThinking()
                                },
                                enabled = !isGenerating,
                                interactionSource = thinkInteraction,
                                shape = RoundedCornerShape(18.dp),
                                color = thinkContainerColor,
                                contentColor = thinkContentColor,
                                border = BorderStroke(1.dp, thinkBorderColor),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 36.dp)
                                    .minimumInteractiveComponentSize()
                                    .pressScale(thinkInteraction, enabled = !isGenerating, pressedScale = 0.95f)
                                    .testTag("thinking_toggle_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = LocalMindIcons.Psychology,
                                        contentDescription = stringResource(R.string.btn_toggle_thinking),
                                        tint = if (enableThinking) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                        },
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (enableThinking) "Think" else "Direct",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }

                        val actionMode = when {
                            isGenerating -> ComposerActionMode.STOP
                            promptInput.isBlank() && pendingImages.isEmpty() -> ComposerActionMode.MIC
                            else -> ComposerActionMode.SEND
                        }

                        AnimatedContent(
                            targetState = actionMode,
                            transitionSpec = {
                                if (reducedMotion) {
                                    EnterTransition.None togetherWith ExitTransition.None
                                } else {
                                    (fadeIn(tween(MotionTokens.DurationQuickMs, easing = MotionTokens.EaseOutStrong)) +
                                        scaleIn(initialScale = 0.84f, animationSpec = MotionTokens.tactileSpring())) togetherWith
                                        (fadeOut(tween(110)) + scaleOut(targetScale = 0.84f, animationSpec = tween(110)))
                                }
                            },
                            label = "composerActionMorph"
                        ) { mode ->
                            when (mode) {
                                ComposerActionMode.STOP -> {
                                    Surface(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onStopGeneration()
                                        },
                                        interactionSource = stopInteraction,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .minimumInteractiveComponentSize()
                                            .pressScale(stopInteraction, pressedScale = 0.90f)
                                            .testTag("stop_generation_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = LocalMindIcons.Stop,
                                                contentDescription = stringResource(R.string.btn_stop_generation),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                ComposerActionMode.MIC -> {
                                    val micBg by animateColorAsState(
                                        targetValue = if (isListening) {
                                            semantic.liveEmerald
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationQuickMs),
                                        label = "micBg"
                                    )
                                    val micFg by animateColorAsState(
                                        targetValue = if (isListening) {
                                            Color.White
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationQuickMs),
                                        label = "micFg"
                                    )
                                    Surface(
                                        onClick = {
                                            if (isListening) {
                                                onStopVoiceDictation()
                                            } else {
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.RECORD_AUDIO
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) {
                                                    onStartVoiceDictation(appendDictatedText)
                                                } else {
                                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            }
                                        },
                                        interactionSource = micInteraction,
                                        shape = CircleShape,
                                        color = micBg,
                                        contentColor = micFg,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .minimumInteractiveComponentSize()
                                            .pressScale(micInteraction, pressedScale = 0.90f)
                                            .testTag("voice_dictate_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isListening) LocalMindIcons.Stop else LocalMindIcons.Mic,
                                                contentDescription = if (isListening) {
                                                    stringResource(R.string.btn_stop_dictate)
                                                } else {
                                                    stringResource(R.string.btn_voice_dictate)
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                ComposerActionMode.SEND -> {
                                    val canSend = isReady && (promptInput.isNotBlank() || pendingImages.isNotEmpty())
                                    val sendBg by animateColorAsState(
                                        targetValue = if (canSend) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationQuickMs),
                                        label = "sendBg"
                                    )
                                    val sendFg by animateColorAsState(
                                        targetValue = if (canSend) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        },
                                        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationQuickMs),
                                        label = "sendFg"
                                    )
                                    Surface(
                                        onClick = {
                                            val text = promptInput
                                            promptInput = ""
                                            showAttachmentTray = false
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onSendPrompt(text)
                                        },
                                        enabled = canSend,
                                        interactionSource = sendInteraction,
                                        shape = CircleShape,
                                        color = sendBg,
                                        contentColor = sendFg,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .minimumInteractiveComponentSize()
                                            .pressScale(sendInteraction, enabled = canSend, pressedScale = 0.90f)
                                            .testTag("send_prompt_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = LocalMindIcons.ArrowUpward,
                                                contentDescription = stringResource(R.string.btn_send_prompt),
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
}

@Composable
private fun ComposerTrayChip(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .minimumInteractiveComponentSize()
            .pressScale(interactionSource, pressedScale = 0.94f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun LowMemoryWarningBanner(
    warning: MemoryPressureWarning,
    canTrimContext: Boolean,
    onTrimContext: () -> Unit,
    onUnloadModel: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = semantic.floatingSurface,
            shadowElevation = if (semantic.isDark) 3.dp else 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
            modifier = Modifier
                .widthIn(max = 720.dp)
                .align(Alignment.Center)
                .fillMaxWidth()
                .testTag("low_memory_warning_banner")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = LocalMindIcons.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = warning.severityLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${warning.availableRamMb} MB free — keeping model loaded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canTrimContext) {
                        TextButton(
                            onClick = onTrimContext,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("memory_warning_trim_button")
                        ) {
                            Text("Trim Context", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    TextButton(
                        onClick = onUnloadModel,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("memory_warning_unload_button")
                    ) {
                        Text(
                            text = "Unload",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("memory_warning_dismiss_button")
                    ) {
                        Text("Dismiss", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

private enum class ComposerActionMode {
    STOP,
    MIC,
    SEND
}

@Composable
private fun FloatingThreadTopBar(
    engineState: EngineLifecycleState,
    activeModel: LocalModelEntry?,
    workspaceName: String,
    liveDecodeTokPerSec: Double,
    contextUsedTokens: Int,
    contextMaxTokens: Int,
    canTrimContext: Boolean,
    onTrimContextClick: () -> Unit,
    onOpenThreadsHub: () -> Unit,
    onOpenRoleplay: () -> Unit,
    onOpenModelVault: () -> Unit,
    onResetConversation: () -> Unit,
    onOpenTelemetrySheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberPrefersReducedMotion()
    val semantic = LocalSemanticColors.current
    val isLive = engineState is EngineLifecycleState.Generating || engineState is EngineLifecycleState.Loading
    val pulseAlpha = if (isLive && !reducedMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "statusPulse")
        val anim by infiniteTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 0.30f,
            animationSpec = infiniteRepeatable(
                animation = tween(700, easing = MotionTokens.EaseInOutStrong),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dotAlpha"
        )
        anim
    } else {
        1.0f
    }

    val selectorInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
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
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .align(Alignment.Center)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FloatingCircleButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenThreadsHub()
                    },
                    icon = LocalMindIcons.Forum,
                    contentDescription = stringResource(R.string.btn_open_threads),
                    iconSize = 20.dp,
                    modifier = Modifier.testTag("nav_threads")
                )

                FloatingCircleButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenRoleplay()
                    },
                    icon = LocalMindIcons.AutoAwesome,
                    contentDescription = stringResource(R.string.btn_open_roleplay),
                    iconSize = 20.dp,
                    modifier = Modifier.testTag("nav_roleplay")
                )

                // Center floating active model / Vault pill
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenModelVault()
                    },
                    interactionSource = selectorInteraction,
                    shape = RoundedCornerShape(24.dp),
                    color = semantic.floatingSurface,
                    shadowElevation = if (semantic.isDark) 2.dp else 5.dp,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .minimumInteractiveComponentSize()
                        .pressScale(selectorInteraction, pressedScale = 0.98f)
                        .testTag("nav_vault")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val targetDotColor = when (engineState) {
                            is EngineLifecycleState.Ready,
                            is EngineLifecycleState.Generating,
                            is EngineLifecycleState.Loading -> semantic.liveEmerald
                            is EngineLifecycleState.Error -> MaterialTheme.colorScheme.error
                            is EngineLifecycleState.Idle -> MaterialTheme.colorScheme.outline
                        }
                        val dotColor by animateColorAsState(
                            targetValue = targetDotColor,
                            animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationStandardMs),
                            label = "topBarDotColor"
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .graphicsLayer { alpha = pulseAlpha }
                                .clip(CircleShape)
                                .background(dotColor)
                        )

                        Text(
                            text = activeModel?.displayName ?: "Select Model",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        if (liveDecodeTokPerSec > 0.0) {
                            Text(
                                text = "${"%.1f".format(liveDecodeTokPerSec)} t/s",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        } else if (activeModel?.isVisionCapable == true) {
                            Text(
                                text = "VL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                FloatingCircleButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onResetConversation()
                    },
                    icon = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.btn_reset_session),
                    iconSize = 19.dp,
                    modifier = Modifier.testTag("reset_chat_button")
                )

                FloatingCircleButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenTelemetrySheet()
                    },
                    icon = LocalMindIcons.MoreHoriz,
                    contentDescription = stringResource(R.string.btn_telemetry),
                    iconSize = 20.dp,
                    modifier = Modifier.testTag("telemetry_button")
                )
            }

            // Quiet workspace & context window status sub-row
            AnimatedVisibility(
                visible = contextUsedTokens > 0 || activeModel != null,
                enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(MotionTokens.DurationStandardMs)) + expandVertically(MotionTokens.gentleSpring()),
                exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(MotionTokens.DurationQuickMs)) + shrinkVertically(MotionTokens.snappySpring())
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = workspaceName.uppercase(),
                        style = LocalMindTypography.sectionEyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    ContextWindowGaugePill(
                        usedTokens = contextUsedTokens,
                        maxTokens = contextMaxTokens,
                        canTrim = canTrimContext,
                        onClick = onTrimContextClick
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkingStatusIndicator(label: String) {
    val reducedMotion = rememberPrefersReducedMotion()
    val dotColor = LocalSemanticColors.current.liveEmerald

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!reducedMotion) {
            val transition = rememberInfiniteTransition(label = "workingWave")
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0..2) {
                    val wave by transition.animateFloat(
                        initialValue = 0.28f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(680, easing = MotionTokens.EaseInOutStrong),
                            repeatMode = RepeatMode.Reverse,
                            initialStartOffset = StartOffset(i * 150)
                        ),
                        label = "dotWave_$i"
                    )
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .graphicsLayer {
                                alpha = wave
                                val s = 0.8f + (wave * 0.25f)
                                scaleX = s
                                scaleY = s
                            }
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }

        AnimatedContent(
            targetState = label,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(tween(MotionTokens.DurationQuickMs)) togetherWith fadeOut(tween(110))
                }
            },
            label = "workingStatusText"
        ) { currentLabel ->
            Text(
                text = currentLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WorkbenchEmptyState(
    isModelLoaded: Boolean,
    activeModel: LocalModelEntry?,
    onOpenModelVault: () -> Unit,
    onPickSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val vaultInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier.padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.staggeredEntrance(stepIndex = 0)
            ) {
                LocalMindLogoMark(size = 46.dp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isModelLoaded) {
                            activeModel?.displayName ?: "Model Ready"
                        } else {
                            "LocalMind"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isModelLoaded) {
                            "PRIVATE ON-DEVICE WEIGHTS"
                        } else {
                            "LITERT-LM & LLAMA.CPP"
                        },
                        style = LocalMindTypography.sectionEyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = if (isModelLoaded) "What would you like to explore?" else "Load a local model to begin",
                style = LocalMindTypography.editorialHero,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.staggeredEntrance(stepIndex = 1)
            )

            if (!isModelLoaded) {
                Text(
                    text = stringResource(R.string.empty_chat_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.staggeredEntrance(stepIndex = 2)
                )
                FloatingPillButton(
                    onClick = onOpenModelVault,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    borderColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .staggeredEntrance(stepIndex = 3)
                        .pressScale(vaultInteraction)
                        .testTag("empty_open_vault_button")
                ) {
                    Text(
                        text = stringResource(R.string.btn_open_vault),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                val prompts = listOf(
                    "Compare INT4 vs Q4_K_M quantization in a Markdown table.",
                    "Write a Kotlin Flow debounce example with explanation.",
                    "Explain how NPU delegation accelerates KV cache prefill."
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    prompts.forEachIndexed { idx, sample ->
                        val rowInteraction = remember(idx) { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .staggeredEntrance(stepIndex = 2 + idx, stepDelayMs = 50L)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .pressScale(rowInteraction, pressedScale = 0.985f)
                                .clickable(
                                    interactionSource = rowInteraction,
                                    indication = null
                                ) { onPickSuggestion(sample) }
                                .padding(vertical = 13.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = sample,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (idx < prompts.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialChatItem(
    message: ChatMessageUi,
    canRegenerate: Boolean,
    canEditPrompt: Boolean,
    isSpeakingThis: Boolean,
    onCopyMessage: (String) -> Unit,
    onToggleReadAloud: (String, String) -> Unit,
    onSelectBranch: (String, String) -> Unit,
    onInspectCitation: (DocumentCitationUi) -> Unit,
    onRegenerate: () -> Unit,
    onEditPrompt: (String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isUser = message.role == ChatRole.USER
    var justCopied by remember { mutableStateOf(false) }
    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(1600)
            justCopied = false
        }
    }

    if (isUser) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.End
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                ),
                modifier = Modifier.widthIn(max = 560.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!message.imageUriString.isNullOrBlank()) {
                        AsyncImage(
                            model = message.imageUriString,
                            contentDescription = "User multimodal prompt image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }

                    MarkdownText(
                        markdown = message.text,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                        isStreaming = false,
                        codeContainerColor = MaterialTheme.colorScheme.surface,
                        inlineCodeBackground = MaterialTheme.colorScheme.surfaceContainerHigh,
                        accentColor = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            MessageActionRow(
                justCopied = justCopied,
                canEditPrompt = canEditPrompt,
                canRegenerate = false,
                canReadAloud = false,
                isSpeakingThis = false,
                revisionIndex = message.revisionIndex,
                siblingIds = message.siblingIds,
                onSelectBranch = { targetId -> onSelectBranch(message.branchGroupId, targetId) },
                onCopy = {
                    onCopyMessage(message.text)
                    justCopied = true
                },
                onToggleReadAloud = {},
                onEdit = { onEditPrompt(message.text) },
                onRegenerate = onRegenerate,
                onDelete = { onDeleteMessage(message.id) }
            )
        }
    } else {
        Column(
            modifier = modifier.widthIn(max = 680.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (message.thinkingText.isNotBlank() || message.isThinking) {
                ThinkingProcessCard(
                    messageId = message.id,
                    thinkingText = message.thinkingText,
                    isThinking = message.isThinking,
                    thoughtTokens = message.telemetry?.thoughtTokens ?: 0,
                    keepExpandedOnEmptyAnswer = !message.isStreaming && message.text.isBlank()
                )
            }

            val showAnswerText = message.text.isNotEmpty() || (message.isStreaming && !message.isThinking)
            if (showAnswerText) {
                if (message.text.isEmpty() && message.isStreaming) {
                    Text(
                        text = if (message.thinkingText.isNotEmpty()) {
                            "Synthesizing response..."
                        } else {
                            "Generating..."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    MarkdownText(
                        markdown = message.text,
                        color = MaterialTheme.colorScheme.onBackground,
                        style = LocalMindTypography.assistantProse,
                        isStreaming = message.isStreaming && !message.isThinking,
                        codeContainerColor = MaterialTheme.colorScheme.surface,
                        inlineCodeBackground = MaterialTheme.colorScheme.surfaceContainerLow,
                        accentColor = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            if (!message.isStreaming && message.isInterrupted) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                    modifier = Modifier.testTag("interrupted_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                        Text(
                            text = "Interrupted",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            if (message.citations.isNotEmpty()) {
                CitationsChipRow(
                    citations = message.citations,
                    onInspectCitation = onInspectCitation
                )
            }

            message.telemetry?.let { stats ->
                val thoughtPart = if (stats.thoughtTokens > 0) " • ${stats.thoughtTokens} thought" else ""
                Text(
                    text = "${stats.activeAccelerator.label} • Prefill ${"%.1f".format(stats.prefillTokensPerSec)} t/s • Decode ${"%.1f".format(stats.decodeTokensPerSec)} t/s (${stats.decodeTokens} tok$thoughtPart)",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }

            if (!message.isStreaming && (message.text.isNotEmpty() || message.thinkingText.isNotBlank() || message.isInterrupted)) {
                MessageActionRow(
                    justCopied = justCopied,
                    canEditPrompt = false,
                    canRegenerate = canRegenerate,
                    canReadAloud = message.text.isNotBlank(),
                    isSpeakingThis = isSpeakingThis,
                    revisionIndex = message.revisionIndex,
                    siblingIds = message.siblingIds,
                    onSelectBranch = { targetId -> onSelectBranch(message.branchGroupId, targetId) },
                    onCopy = {
                        onCopyMessage(message.text.ifEmpty { message.thinkingText })
                        justCopied = true
                    },
                    onToggleReadAloud = {
                        onToggleReadAloud(message.id, message.text.ifEmpty { message.thinkingText })
                    },
                    onEdit = {},
                    onRegenerate = onRegenerate,
                    onDelete = { onDeleteMessage(message.id) }
                )
            }
        }
    }
}

@Composable
private fun MessageActionRow(
    justCopied: Boolean,
    canEditPrompt: Boolean,
    canRegenerate: Boolean,
    canReadAloud: Boolean,
    isSpeakingThis: Boolean,
    revisionIndex: Int,
    siblingIds: List<String>,
    onSelectBranch: (String) -> Unit,
    onCopy: () -> Unit,
    onToggleReadAloud: () -> Unit,
    onEdit: () -> Unit,
    onRegenerate: () -> Unit,
    onDelete: () -> Unit
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val copyInteraction = remember { MutableInteractionSource() }
    val speakInteraction = remember { MutableInteractionSource() }
    val editInteraction = remember { MutableInteractionSource() }
    val regenInteraction = remember { MutableInteractionSource() }
    val deleteInteraction = remember { MutableInteractionSource() }
    val iconTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
    val copyTint by animateColorAsState(
        targetValue = if (justCopied) LocalSemanticColors.current.liveEmerald else iconTint,
        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationQuickMs),
        label = "copyTint"
    )
    val speakTint by animateColorAsState(
        targetValue = if (isSpeakingThis) LocalSemanticColors.current.liveEmerald else iconTint,
        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationQuickMs),
        label = "speakTint"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        IconButton(
            onClick = onCopy,
            interactionSource = copyInteraction,
            modifier = Modifier
                .size(48.dp)
                .pressScale(copyInteraction, pressedScale = 0.90f)
                .testTag("copy_message_button")
        ) {
            AnimatedContent(
                targetState = justCopied,
                transitionSpec = {
                    if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
                    else (fadeIn(tween(140)) + scaleIn(initialScale = 0.75f, animationSpec = MotionTokens.tactileSpring())) togetherWith
                        (fadeOut(tween(100)) + scaleOut(targetScale = 0.75f))
                },
                label = "copyIconMorph"
            ) { copied ->
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else LocalMindIcons.ContentCopy,
                    contentDescription = stringResource(R.string.btn_copy_message),
                    tint = copyTint,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        if (canReadAloud) {
            IconButton(
                onClick = onToggleReadAloud,
                interactionSource = speakInteraction,
                modifier = Modifier
                    .size(48.dp)
                    .pressScale(speakInteraction, pressedScale = 0.90f)
                    .testTag("read_aloud_button")
            ) {
                AnimatedContent(
                    targetState = isSpeakingThis,
                    transitionSpec = {
                        if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
                        else (fadeIn(tween(140)) + scaleIn(initialScale = 0.8f, animationSpec = MotionTokens.tactileSpring())) togetherWith
                            (fadeOut(tween(100)) + scaleOut(targetScale = 0.8f))
                    },
                    label = "speakIconMorph"
                ) { speaking ->
                    Icon(
                        imageVector = if (speaking) LocalMindIcons.Stop else LocalMindIcons.VolumeUp,
                        contentDescription = if (speaking) {
                            stringResource(R.string.btn_stop_speaking)
                        } else {
                            stringResource(R.string.btn_read_aloud)
                        },
                        tint = speakTint,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        if (canEditPrompt) {
            IconButton(
                onClick = onEdit,
                interactionSource = editInteraction,
                modifier = Modifier
                    .size(48.dp)
                    .pressScale(editInteraction, pressedScale = 0.90f)
                    .testTag("edit_prompt_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.btn_edit_prompt),
                    tint = iconTint,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        if (canRegenerate) {
            IconButton(
                onClick = onRegenerate,
                interactionSource = regenInteraction,
                modifier = Modifier
                    .size(48.dp)
                    .pressScale(regenInteraction, pressedScale = 0.90f)
                    .testTag("regenerate_button")
            ) {
                Icon(
                    imageVector = LocalMindIcons.Replay,
                    contentDescription = stringResource(R.string.btn_regenerate),
                    tint = iconTint,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        if (siblingIds.size > 1) {
            BranchSwitcherPill(
                revisionIndex = revisionIndex,
                siblingIds = siblingIds,
                onSelectBranch = onSelectBranch,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        IconButton(
            onClick = onDelete,
            interactionSource = deleteInteraction,
            modifier = Modifier
                .size(48.dp)
                .pressScale(deleteInteraction, pressedScale = 0.90f)
                .testTag("delete_message_button")
        ) {
            Icon(
                imageVector = LocalMindIcons.DeleteOutline,
                contentDescription = stringResource(R.string.btn_delete_message),
                tint = iconTint,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun ThinkingProcessCard(
    messageId: String,
    thinkingText: String,
    isThinking: Boolean,
    thoughtTokens: Int,
    keepExpandedOnEmptyAnswer: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberPrefersReducedMotion()
    var expanded by rememberSaveable(messageId) { mutableStateOf(isThinking || keepExpandedOnEmptyAnswer) }
    LaunchedEffect(isThinking, keepExpandedOnEmptyAnswer) {
        if (isThinking || keepExpandedOnEmptyAnswer) {
            expanded = true
        }
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) tween(0) else MotionTokens.tactileSpring(),
        label = "thinkingChevron"
    )

    val accentBarColor by animateColorAsState(
        targetValue = if (isThinking) {
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationStandardMs),
        label = "thinkingAccentBar"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = if (reducedMotion) tween(0) else MotionTokens.gentleSpring())
            .testTag("thinking_block")
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    expanded = !expanded
                }
                .padding(vertical = 8.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isThinking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            Text(
                text = if (isThinking) {
                    "Thinking"
                } else if (thoughtTokens > 0) {
                    "Thought  $thoughtTokens tok"
                } else {
                    "Thought"
                },
                style = MaterialTheme.typography.titleSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = LocalMindIcons.ExpandMore,
                contentDescription = if (expanded) "Collapse thought process" else "Expand thought process",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { rotationZ = chevronRotation }
            )
        }

        AnimatedVisibility(
            visible = expanded && thinkingText.isNotBlank(),
            enter = if (reducedMotion) EnterTransition.None else (
                fadeIn(tween(MotionTokens.DurationStandardMs, easing = MotionTokens.EaseOutStrong)) +
                    expandVertically(animationSpec = MotionTokens.gentleSpring())
                ),
            exit = if (reducedMotion) ExitTransition.None else (
                fadeOut(tween(110)) +
                    shrinkVertically(animationSpec = MotionTokens.snappySpring())
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(top = 2.dp, bottom = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(1.dp))
                        .background(accentBarColor)
                )
                MarkdownText(
                    markdown = thinkingText.trim(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.92f),
                    style = LocalMindTypography.thoughtProse,
                    isStreaming = isThinking,
                    codeContainerColor = MaterialTheme.colorScheme.surface,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(start = 12.dp, top = 2.dp, bottom = 2.dp)
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
