package com.example.domain.model

import androidx.compose.runtime.Immutable
import com.example.domain.engine.HardwareAccelerator
import com.example.domain.engine.LocalModelEntry
import com.example.domain.engine.MemoryStats
import com.example.ui.viewmodel.InferenceTuningConfig
import kotlinx.serialization.Serializable

/**
 * Compatibility tier for running a model file against the device's live free RAM.
 */
enum class DeviceFitTier(val label: String) {
    SMOOTH("Smooth"),
    TIGHT("Tight RAM"),
    TOO_LARGE("Too Large"),
    UNKNOWN("Unknown")
}

@Immutable
data class DeviceFitAssessment(
    val tier: DeviceFitTier,
    val estimatedRuntimeBytes: Long,
    val headroomRatio: Double,
    val summaryLabel: String
)

/**
 * Pure, unit-testable heuristics for estimating on-device RAM fit and sane default tuning
 * for a model before download or first load.
 */
object ModelFitEstimator {
    private const val WEIGHT_OVERHEAD_MULTIPLIER = 1.25
    private const val RUNTIME_OVERHEAD_BYTES = 256L * 1024L * 1024L
    private const val SMOOTH_HEADROOM_LIMIT = 0.65
    private const val TIGHT_HEADROOM_LIMIT = 0.90

    fun estimateRuntimeBytes(fileSizeBytes: Long): Long {
        if (fileSizeBytes <= 0L) return 0L
        return (fileSizeBytes * WEIGHT_OVERHEAD_MULTIPLIER).toLong() + RUNTIME_OVERHEAD_BYTES
    }

    fun evaluateFileFit(
        fileSizeBytes: Long,
        memoryStats: MemoryStats?
    ): DeviceFitAssessment {
        val estimated = estimateRuntimeBytes(fileSizeBytes)
        val avail = memoryStats?.availableDeviceRamBytes ?: 0L
        if (fileSizeBytes <= 0L || avail <= 0L) {
            return DeviceFitAssessment(
                tier = DeviceFitTier.UNKNOWN,
                estimatedRuntimeBytes = estimated,
                headroomRatio = 0.0,
                summaryLabel = DeviceFitTier.UNKNOWN.label
            )
        }

        val ratio = estimated.toDouble() / avail.toDouble()
        val tier = when {
            ratio <= SMOOTH_HEADROOM_LIMIT -> DeviceFitTier.SMOOTH
            ratio <= TIGHT_HEADROOM_LIMIT -> DeviceFitTier.TIGHT
            else -> DeviceFitTier.TOO_LARGE
        }
        return DeviceFitAssessment(
            tier = tier,
            estimatedRuntimeBytes = estimated,
            headroomRatio = ratio,
            summaryLabel = tier.label
        )
    }

    /**
     * Produces a safe starting tuning config when a model has no saved profile yet:
     * clamps context length to the GGUF's trained context (if smaller) and gently steps down
     * context when available RAM is tight.
     */
    fun recommendTuningForModel(
        model: LocalModelEntry,
        baseTuning: InferenceTuningConfig,
        memoryStats: MemoryStats?
    ): InferenceTuningConfig {
        var recommendedCtx = baseTuning.contextLength
        val trainedCtx = model.trainedContextLength
        if (trainedCtx != null && trainedCtx in 512 until recommendedCtx) {
            recommendedCtx = trainedCtx
        }
        val fit = evaluateFileFit(model.totalFootprintBytes, memoryStats)
        if (fit.tier == DeviceFitTier.TIGHT && recommendedCtx > 2048) {
            recommendedCtx = 2048
        }
        return baseTuning.copy(contextLength = recommendedCtx)
    }
}

/**
 * Persisted per-model tuning profile so switching between small fast models and heavy reasoning
 * models automatically restores each model's ideal settings.
 */
@Immutable
@Serializable
data class ModelTuningProfile(
    val modelId: String,
    val preferredAccelerator: HardwareAccelerator = HardwareAccelerator.NPU,
    val contextLength: Int = 4096,
    val threads: Int = 4,
    val gpuLayers: Int = 0,
    val temperature: Float = 0.4f,
    val topP: Float = 0.95f,
    val topK: Int = 40,
    val maxTokens: Int = 512,
    val enableThinking: Boolean = true,
    val thinkingBudgetTokens: Int = 1024,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun applyTo(base: InferenceTuningConfig): InferenceTuningConfig = base.copy(
        preferredAccelerator = preferredAccelerator,
        contextLength = contextLength,
        threads = threads,
        gpuLayers = gpuLayers,
        temperature = temperature,
        topP = topP,
        topK = topK,
        maxTokens = maxTokens,
        enableThinking = enableThinking,
        thinkingBudgetTokens = thinkingBudgetTokens
    )

    companion object {
        fun fromConfig(modelId: String, config: InferenceTuningConfig): ModelTuningProfile =
            ModelTuningProfile(
                modelId = modelId,
                preferredAccelerator = config.preferredAccelerator,
                contextLength = config.contextLength,
                threads = config.threads,
                gpuLayers = config.gpuLayers,
                temperature = config.temperature,
                topP = config.topP,
                topK = config.topK,
                maxTokens = config.maxTokens,
                enableThinking = config.enableThinking,
                thinkingBudgetTokens = config.thinkingBudgetTokens,
                updatedAtMillis = System.currentTimeMillis()
            )
    }
}

/**
 * Snapshot of a 1-tap standardized on-device benchmark run for a specific local model.
 */
@Immutable
@Serializable
data class ModelBenchmarkResult(
    val modelId: String,
    val modelName: String,
    val ttftMs: Long,
    val prefillTokensPerSec: Double,
    val decodeTokensPerSec: Double,
    val generatedTokens: Int,
    val peakNativeHeapMb: Long,
    val acceleratorLabel: String,
    val backendLabel: String,
    val contextLength: Int,
    val threads: Int,
    val gpuLayers: Int,
    val timestampMillis: Long = System.currentTimeMillis()
)

enum class CompareSlotStatus {
    IDLE,
    LOADING,
    STREAMING,
    COMPLETED,
    FAILED
}

@Immutable
data class CompareSlotResult(
    val modelId: String,
    val modelName: String,
    val status: CompareSlotStatus = CompareSlotStatus.IDLE,
    val answerText: String = "",
    val thinkingText: String = "",
    val ttftMs: Long = 0L,
    val prefillTokPerSec: Double = 0.0,
    val decodeTokPerSec: Double = 0.0,
    val totalTokens: Int = 0,
    val acceleratorLabel: String = "",
    val errorMessage: String? = null
)

@Immutable
data class ModelCompareRunState(
    val isRunning: Boolean = false,
    val activePhaseLabel: String? = null,
    val prompt: String = "",
    val modelAId: String? = null,
    val modelBId: String? = null,
    val resultA: CompareSlotResult? = null,
    val resultB: CompareSlotResult? = null,
    val errorMessage: String? = null
) {
    val fastestSlot: String?
        get() {
            val a = resultA
            val b = resultB
            if (a == null || b == null) return null
            if (a.status != CompareSlotStatus.COMPLETED || b.status != CompareSlotStatus.COMPLETED) return null
            if (a.decodeTokPerSec <= 0.0 || b.decodeTokPerSec <= 0.0) return null
            return if (a.decodeTokPerSec >= b.decodeTokPerSec) "A" else "B"
        }
}

object SmmBenchmarkPrompts {
    const val STANDARD_PROMPT =
        "In three concise bullet points, explain how 4-bit quantization reduces memory footprint and speeds up on-device LLM inference."
    const val STANDARD_MAX_TOKENS = 96
}
