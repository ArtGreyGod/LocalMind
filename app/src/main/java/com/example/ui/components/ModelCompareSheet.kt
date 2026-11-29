package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.LocalModelEntry
import com.example.domain.model.CompareSlotResult
import com.example.domain.model.CompareSlotStatus
import com.example.domain.model.ModelCompareRunState
import com.example.domain.model.SmmBenchmarkPrompts
import com.example.ui.theme.LocalMindTypography
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MotionTokens
import com.example.ui.theme.pressScale
import com.example.ui.theme.rememberPrefersReducedMotion
import com.example.ui.theme.tabular
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelCompareSheet(
    models: List<LocalModelEntry>,
    compareState: ModelCompareRunState,
    onRunCompare: (modelA: LocalModelEntry, modelB: LocalModelEntry, prompt: String) -> Unit,
    onCancelCompare: () -> Unit,
    onClearCompare: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalSemanticColors.current
    val reducedMotion = rememberPrefersReducedMotion()

    var selectedAId by rememberSaveable {
        mutableStateOf(compareState.modelAId ?: models.firstOrNull()?.id)
    }
    var selectedBId by rememberSaveable {
        mutableStateOf(compareState.modelBId ?: models.getOrNull(1)?.id ?: models.firstOrNull()?.id)
    }
    var promptText by rememberSaveable {
        mutableStateOf(compareState.prompt.ifBlank { SmmBenchmarkPrompts.STANDARD_PROMPT })
    }

    LaunchedEffect(models) {
        if (models.none { it.id == selectedAId }) {
            selectedAId = models.firstOrNull()?.id
        }
        if (models.none { it.id == selectedBId } || (models.size >= 2 && selectedBId == selectedAId)) {
            selectedBId = models.firstOrNull { it.id != selectedAId }?.id ?: models.firstOrNull()?.id
        }
    }

    val modelA = models.firstOrNull { it.id == selectedAId }
    val modelB = models.firstOrNull { it.id == selectedBId }
    val hasResults = compareState.resultA != null || compareState.resultB != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .testTag("model_compare_sheet")
        ) {
            // Top chrome matching TelemetryAndTuningSheet
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FloatingCircleButton(
                    onClick = onDismiss,
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close model compare sheet",
                    iconSize = 20.dp
                )

                Text(
                    text = "Model Compare",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                if (hasResults && !compareState.isRunning) {
                    FloatingPillButton(
                        onClick = onClearCompare,
                        modifier = Modifier.testTag("compare_clear_button")
                    ) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                } else {
                    FloatingPillButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("compare_done_button")
                    ) {
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (models.size < 2) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Install at least two local models",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "A/B Compare loads Model A, measures TTFT and decode speed, unloads it cleanly, then runs Model B so mobile RAM is never doubled.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    // Model A Selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "MODEL A",
                            style = LocalMindTypography.sectionEyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            models.forEach { model ->
                                CompareModelChip(
                                    label = model.displayName,
                                    selected = model.id == selectedAId,
                                    enabled = !compareState.isRunning,
                                    onClick = {
                                        if (model.id == selectedBId && selectedAId != null) {
                                            selectedBId = selectedAId
                                        }
                                        selectedAId = model.id
                                    },
                                    modifier = Modifier.testTag("compare_select_a_${model.id}")
                                )
                            }
                        }
                    }

                    // Model B Selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "MODEL B",
                            style = LocalMindTypography.sectionEyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            models.forEach { model ->
                                CompareModelChip(
                                    label = model.displayName,
                                    selected = model.id == selectedBId,
                                    enabled = !compareState.isRunning,
                                    onClick = {
                                        if (model.id == selectedAId && selectedBId != null) {
                                            selectedAId = selectedBId
                                        }
                                        selectedBId = model.id
                                    },
                                    modifier = Modifier.testTag("compare_select_b_${model.id}")
                                )
                            }
                        }
                    }

                    // Shared Prompt Input
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SHARED PROMPT",
                                style = LocalMindTypography.sectionEyebrow,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Runs A → unload → B",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            enabled = !compareState.isRunning,
                            placeholder = { Text("Enter one prompt to evaluate both models...") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compare_prompt_input")
                        )

                        Button(
                            onClick = {
                                if (compareState.isRunning) {
                                    onCancelCompare()
                                } else if (modelA != null && modelB != null) {
                                    onRunCompare(modelA, modelB, promptText)
                                }
                            },
                            enabled = compareState.isRunning || (modelA != null && modelB != null && promptText.isNotBlank()),
                            shape = RoundedCornerShape(22.dp),
                            colors = if (compareState.isRunning) {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            } else {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("compare_run_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (compareState.isRunning) {
                                    Icon(
                                        imageVector = LocalMindIcons.Stop,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Stop Comparison",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Run A/B Compare",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Phase Banner
                AnimatedVisibility(
                    visible = compareState.isRunning && !compareState.activePhaseLabel.isNullOrBlank(),
                    enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(MotionTokens.DurationStandardMs)) + expandVertically(),
                    exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(MotionTokens.DurationQuickMs)) + shrinkVertically()
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = semantic.liveEmerald
                            )
                            Text(
                                text = compareState.activePhaseLabel.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Error Banner
                compareState.errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Results Cards (side-by-side on tablets/landscape >= 600dp, stacked on phones)
                if (hasResults) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val sideBySide = maxWidth >= 600.dp
                        if (sideBySide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                compareState.resultA?.let { resA ->
                                    CompareSlotCard(
                                        slotLabel = "A",
                                        result = resA,
                                        isFastest = compareState.fastestSlot == "A",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                compareState.resultB?.let { resB ->
                                    CompareSlotCard(
                                        slotLabel = "B",
                                        result = resB,
                                        isFastest = compareState.fastestSlot == "B",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                compareState.resultA?.let { resA ->
                                    CompareSlotCard(
                                        slotLabel = "A",
                                        result = resA,
                                        isFastest = compareState.fastestSlot == "A",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                compareState.resultB?.let { resB ->
                                    CompareSlotCard(
                                        slotLabel = "B",
                                        result = resB,
                                        isFastest = compareState.fastestSlot == "B",
                                        modifier = Modifier.fillMaxWidth()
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

@Composable
private fun CompareModelChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationStandardMs),
        label = "compareChipBg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationStandardMs),
        label = "compareChipFg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = if (reducedMotion) tween(0) else tween(MotionTokens.DurationStandardMs),
        label = "compareChipBorder"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(20.dp),
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .pressScale(interactionSource, pressedScale = 0.95f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun CompareSlotCard(
    slotLabel: String,
    result: CompareSlotResult,
    isFastest: Boolean,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    var thoughtExpanded by rememberSaveable(result.modelId, slotLabel) { mutableStateOf(false) }

    val borderColor = when {
        isFastest -> semantic.liveEmerald.copy(alpha = 0.65f)
        result.status == CompareSlotStatus.FAILED -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.testTag("compare_result_${slotLabel.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = slotLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = result.modelName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (isFastest) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.liveEmerald.copy(alpha = 0.16f),
                        modifier = Modifier.testTag("compare_fastest_${slotLabel.lowercase()}")
                    ) {
                        Text(
                            text = "Faster",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semantic.liveEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else {
                    val statusLabel = when (result.status) {
                        CompareSlotStatus.IDLE -> "Queued"
                        CompareSlotStatus.LOADING -> "Loading..."
                        CompareSlotStatus.STREAMING -> "Streaming..."
                        CompareSlotStatus.COMPLETED -> "Done"
                        CompareSlotStatus.FAILED -> "Failed"
                    }
                    val statusColor = when (result.status) {
                        CompareSlotStatus.LOADING, CompareSlotStatus.STREAMING -> semantic.liveEmerald
                        CompareSlotStatus.FAILED -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                }
            }

            // Tabular Metrics Bar
            if (result.status == CompareSlotStatus.COMPLETED ||
                result.decodeTokPerSec > 0.0 ||
                result.ttftMs > 0L
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompareMetricCell(
                        label = "TTFT",
                        value = "${result.ttftMs} ms",
                        modifier = Modifier.weight(1f)
                    )
                    CompareMetricCell(
                        label = "PREFILL",
                        value = String.format(Locale.US, "%.1f t/s", result.prefillTokPerSec),
                        modifier = Modifier.weight(1f)
                    )
                    CompareMetricCell(
                        label = "DECODE",
                        value = String.format(Locale.US, "%.1f t/s", result.decodeTokPerSec),
                        modifier = Modifier.weight(1f)
                    )
                    if (result.acceleratorLabel.isNotBlank()) {
                        CompareMetricCell(
                            label = "ACCEL",
                            value = result.acceleratorLabel,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // Collapsible Thought Trace
            if (result.thinkingText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { thoughtExpanded = !thoughtExpanded }
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = LocalMindIcons.Psychology,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (thoughtExpanded) "Hide thoughts" else "Show thoughts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (thoughtExpanded) LocalMindIcons.ExpandLess else LocalMindIcons.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (thoughtExpanded) {
                            Text(
                                text = result.thinkingText,
                                style = LocalMindTypography.thoughtProse,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Answer / Status Body
            when {
                result.errorMessage != null -> {
                    Text(
                        text = result.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                result.status == CompareSlotStatus.LOADING -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Loading weights into memory...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                result.answerText.isNotBlank() || result.status == CompareSlotStatus.STREAMING -> {
                    MarkdownText(
                        markdown = result.answerText,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        isStreaming = result.status == CompareSlotStatus.STREAMING,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                else -> {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Waiting for previous model to finish and unload...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CompareMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
