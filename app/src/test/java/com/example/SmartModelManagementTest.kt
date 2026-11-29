package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.hub.HfModelFile
import com.example.data.hub.HfRepoSummary
import com.example.data.storage.AppThemeMode
import com.example.domain.engine.EngineLifecycleState
import com.example.domain.engine.HardwareAccelerator
import com.example.domain.engine.LocalModelEntry
import com.example.domain.engine.MemoryStats
import com.example.domain.engine.ModelFormat
import com.example.domain.model.CompareSlotResult
import com.example.domain.model.CompareSlotStatus
import com.example.domain.model.DeviceFitTier
import com.example.domain.model.ModelBenchmarkResult
import com.example.domain.model.ModelCompareRunState
import com.example.domain.model.ModelFitEstimator
import com.example.domain.model.ModelTuningProfile
import com.example.ui.components.HubDiscoverColumn
import com.example.ui.components.ModelCompareSheet
import com.example.ui.components.TelemetryAndTuningSheet
import com.example.ui.screens.ModelManagerScreen
import com.example.ui.theme.LocalMindTheme
import com.example.ui.viewmodel.HubBrowserState
import com.example.ui.viewmodel.InferenceTuningConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SmartModelManagementTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val gb = 1024L * 1024L * 1024L
    private val mb = 1024L * 1024L

    private fun memoryWithFree(freeBytes: Long, totalBytes: Long = 8L * gb): MemoryStats =
        MemoryStats(
            totalDeviceRamBytes = totalBytes,
            availableDeviceRamBytes = freeBytes,
            isLowMemory = freeBytes < 700L * mb,
            nativeHeapAllocatedBytes = 128L * mb,
            modelEstimatedFootprintBytes = 0L,
            kvCacheUsedTokens = 0,
            kvCacheMaxTokens = 4096,
            activeAccelerator = HardwareAccelerator.CPU,
            activeBackend = "llama.cpp CPU"
        )

    private fun sampleModel(
        id: String,
        name: String,
        sizeBytes: Long = 1L * gb,
        trainedCtx: Int? = null
    ): LocalModelEntry = LocalModelEntry(
        id = id,
        displayName = name,
        fileName = "$id.gguf",
        filePath = "/tmp/$id.gguf",
        fileSizeBytes = sizeBytes,
        format = ModelFormat.GGUF,
        quantizationLabel = "Q4_K_M",
        supportsNativeVision = false,
        importedAtMillis = 0L,
        trainedContextLength = trainedCtx
    )

    @Test
    fun `model fit estimator classifies smooth tight too large and unknown tiers`() {
        val stats4GbFree = memoryWithFree(freeBytes = 4L * gb)

        // 1.0 GB * 1.25 + 256 MB = 1.5 GB -> 37.5% of 4 GB -> SMOOTH
        val smooth = ModelFitEstimator.evaluateFileFit(1L * gb, stats4GbFree)
        assertEquals(DeviceFitTier.SMOOTH, smooth.tier)
        assertEquals("Smooth", smooth.summaryLabel)

        // 2.2 GB * 1.25 + 256 MB = 3.0 GB -> 75% of 4 GB -> TIGHT
        val tight = ModelFitEstimator.evaluateFileFit((2.2 * gb).toLong(), stats4GbFree)
        assertEquals(DeviceFitTier.TIGHT, tight.tier)
        assertEquals("Tight RAM", tight.summaryLabel)

        // 3.5 GB * 1.25 + 256 MB = 4.625 GB -> >100% of 4 GB -> TOO_LARGE
        val tooLarge = ModelFitEstimator.evaluateFileFit((3.5 * gb).toLong(), stats4GbFree)
        assertEquals(DeviceFitTier.TOO_LARGE, tooLarge.tier)
        assertEquals("Too Large", tooLarge.summaryLabel)

        // Missing telemetry or zero size -> UNKNOWN
        assertEquals(DeviceFitTier.UNKNOWN, ModelFitEstimator.evaluateFileFit(1L * gb, null).tier)
        assertEquals(DeviceFitTier.UNKNOWN, ModelFitEstimator.evaluateFileFit(0L, stats4GbFree).tier)
    }

    @Test
    fun `recommend tuning clamps trained context and steps down tight ram context`() {
        val base = InferenceTuningConfig(contextLength = 4096)

        val shortCtxModel = sampleModel(id = "short", name = "ShortCtx", sizeBytes = 500L * mb, trainedCtx = 1024)
        val clamped = ModelFitEstimator.recommendTuningForModel(shortCtxModel, base, memoryWithFree(6L * gb))
        assertEquals(1024, clamped.contextLength)

        val tightModel = sampleModel(id = "tight", name = "Tight 4B", sizeBytes = (2.2 * gb).toLong(), trainedCtx = 8192)
        val stepped = ModelFitEstimator.recommendTuningForModel(tightModel, base, memoryWithFree(4L * gb))
        assertEquals(2048, stepped.contextLength)
    }

    @Test
    fun `model tuning profile round trips parameters while preserving workspace system prompt`() {
        val customConfig = InferenceTuningConfig(
            preferredAccelerator = HardwareAccelerator.GPU,
            contextLength = 8192,
            threads = 6,
            gpuLayers = 24,
            temperature = 0.72f,
            topP = 0.88f,
            topK = 32,
            maxTokens = 1024,
            enableThinking = false,
            thinkingBudgetTokens = 2048,
            systemPrompt = "Old prompt that should not overwrite workspace prompt"
        )
        val profile = ModelTuningProfile.fromConfig("qwen_4b", customConfig)

        val workspaceBase = InferenceTuningConfig(
            systemPrompt = "Workspace Code Architect instruction"
        )
        val restored = profile.applyTo(workspaceBase)

        assertEquals(HardwareAccelerator.GPU, restored.preferredAccelerator)
        assertEquals(8192, restored.contextLength)
        assertEquals(6, restored.threads)
        assertEquals(24, restored.gpuLayers)
        assertEquals(0.72f, restored.temperature, 0.001f)
        assertEquals(0.88f, restored.topP, 0.001f)
        assertEquals(32, restored.topK)
        assertEquals(1024, restored.maxTokens)
        assertEquals(false, restored.enableThinking)
        assertEquals(2048, restored.thinkingBudgetTokens)
        assertEquals("Workspace Code Architect instruction", restored.systemPrompt)
    }

    @Test
    fun `model compare state picks fastest slot only when both slots completed`() {
        val incomplete = ModelCompareRunState(
            resultA = CompareSlotResult("a", "Model A", CompareSlotStatus.COMPLETED, decodeTokPerSec = 22.5),
            resultB = CompareSlotResult("b", "Model B", CompareSlotStatus.STREAMING, decodeTokPerSec = 30.0)
        )
        assertNull(incomplete.fastestSlot)

        val bFaster = incomplete.copy(
            resultB = CompareSlotResult("b", "Model B", CompareSlotStatus.COMPLETED, decodeTokPerSec = 31.4)
        )
        assertEquals("B", bFaster.fastestSlot)

        val aFaster = bFaster.copy(
            resultA = CompareSlotResult("a", "Model A", CompareSlotStatus.COMPLETED, decodeTokPerSec = 42.0)
        )
        assertEquals("A", aFaster.fastestSlot)
    }

    @Test
    fun `model manager screen displays profile badge benchmark telemetry and compare trigger`() {
        val modelA = sampleModel(id = "qwen3_1b", name = "Qwen3 1.7B")
        val modelB = sampleModel(id = "gemma3_4b", name = "Gemma 3 4B")
        var benchmarkedId: String? = null
        var compareOpened = false

        val benchmarkA = ModelBenchmarkResult(
            modelId = modelA.id,
            modelName = modelA.displayName,
            ttftMs = 310L,
            prefillTokensPerSec = 148.0,
            decodeTokensPerSec = 24.6,
            generatedTokens = 96,
            peakNativeHeapMb = 920L,
            acceleratorLabel = "GPU",
            backendLabel = "llama.cpp GPU",
            contextLength = 4096,
            threads = 4,
            gpuLayers = 20
        )

        composeRule.setContent {
            LocalMindTheme(darkTheme = true) {
                ModelManagerScreen(
                    models = listOf(modelA, modelB),
                    activeModelId = modelA.id,
                    engineState = EngineLifecycleState.Idle,
                    memoryStats = memoryWithFree(5L * gb),
                    importProgress = null,
                    pendingPreflightWarning = null,
                    onImportModelUri = {},
                    onPairMmprojUri = { _, _ -> },
                    onLoadModel = { _, _ -> },
                    onUnloadModel = {},
                    onDeleteModel = {},
                    onDismissPreflightWarning = {},
                    modelProfiles = mapOf(modelA.id to ModelTuningProfile(modelId = modelA.id)),
                    modelBenchmarks = mapOf(modelA.id to benchmarkA),
                    onRunBenchmark = { benchmarkedId = it.id },
                    onOpenCompareSheet = { compareOpened = true }
                )
            }
        }

        composeRule.onNodeWithTag("open_compare_sheet_button").assertExists().performClick()
        assertTrue(compareOpened)

        composeRule.onNodeWithTag("profile_badge_qwen3_1b").assertExists()
        composeRule.onNodeWithTag("benchmark_result_qwen3_1b").assertExists()
        composeRule.onNodeWithTag("benchmark_model_qwen3_1b").assertExists().performClick()
        assertEquals("qwen3_1b", benchmarkedId)
    }

    @Test
    fun `hub discover section renders semantic device fit badges per file`() {
        val repo = HfRepoSummary(
            repoId = "bartowski/Qwen3-GGUF",
            displayName = "Qwen3 GGUF",
            author = "bartowski",
            downloads = 42_000L,
            likes = 320,
            tags = listOf("gguf")
        )
        val smoothFile = HfModelFile(
            repoId = repo.repoId,
            fileName = "qwen3-1.7b-Q4_K_M.gguf",
            sizeBytes = 1L * gb,
            format = ModelFormat.GGUF,
            quantizationLabel = "Q4_K_M",
            isMmproj = false
        )
        val hugeFile = HfModelFile(
            repoId = repo.repoId,
            fileName = "qwen3-14b-Q8_0.gguf",
            sizeBytes = 12L * gb,
            format = ModelFormat.GGUF,
            quantizationLabel = "Q8_0",
            isMmproj = false
        )

        composeRule.setContent {
            LocalMindTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    HubDiscoverColumn(
                        hubState = HubBrowserState(
                            repos = listOf(repo),
                            repoFiles = mapOf(repo.repoId to listOf(smoothFile, hugeFile))
                        ),
                        downloads = emptyMap(),
                        memoryStats = memoryWithFree(4L * gb),
                        onSearchHubModels = {},
                        onLoadRepoFiles = {},
                        onDownloadFile = {},
                        onPauseDownload = {},
                        onResumeDownload = {},
                        onCancelDownload = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("hub_repo_${repo.repoId}").performScrollTo().performClick()
        composeRule.onNodeWithTag("fit_badge_${smoothFile.taskId}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fit_badge_${hugeFile.taskId}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Smooth").assertExists()
        composeRule.onNodeWithText("Too Large").assertExists()
    }

    @Test
    fun `model compare sheet renders side by side telemetry winner and triggers compare run`() {
        val modelA = sampleModel(id = "m_a", name = "Qwen3 1.7B")
        val modelB = sampleModel(id = "m_b", name = "Gemma 3 1B")
        var startedPair: Pair<String, String>? = null

        val completedState = ModelCompareRunState(
            isRunning = false,
            prompt = "Compare speed",
            modelAId = modelA.id,
            modelBId = modelB.id,
            resultA = CompareSlotResult(
                modelId = modelA.id,
                modelName = modelA.displayName,
                status = CompareSlotStatus.COMPLETED,
                answerText = "Response from A",
                ttftMs = 420L,
                prefillTokPerSec = 95.0,
                decodeTokPerSec = 18.2,
                acceleratorLabel = "CPU"
            ),
            resultB = CompareSlotResult(
                modelId = modelB.id,
                modelName = modelB.displayName,
                status = CompareSlotStatus.COMPLETED,
                answerText = "Response from B",
                ttftMs = 210L,
                prefillTokPerSec = 160.0,
                decodeTokPerSec = 31.5,
                acceleratorLabel = "GPU"
            )
        )

        composeRule.setContent {
            LocalMindTheme(darkTheme = true) {
                ModelCompareSheet(
                    models = listOf(modelA, modelB),
                    compareState = completedState,
                    onRunCompare = { a, b, _ -> startedPair = a.id to b.id },
                    onCancelCompare = {},
                    onClearCompare = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("model_compare_sheet").assertExists()
        composeRule.onNodeWithTag("compare_select_a_m_a").assertExists()
        composeRule.onNodeWithTag("compare_select_b_m_b").assertExists()
        composeRule.onNodeWithTag("compare_prompt_input").assertExists()
        composeRule.onNodeWithTag("compare_result_a").assertExists()
        composeRule.onNodeWithTag("compare_result_b").assertExists()
        composeRule.onNodeWithTag("compare_fastest_b").assertExists()
        composeRule.onNodeWithTag("compare_run_button").performClick()
        assertEquals("m_a" to "m_b", startedPair)
    }

    @Test
    fun `telemetry sheet shows active model profile banner and reset action`() {
        var resetClicked = false
        composeRule.setContent {
            LocalMindTheme(darkTheme = true) {
                TelemetryAndTuningSheet(
                    memoryStats = memoryWithFree(4L * gb),
                    livePrefillTokPerSec = 100.0,
                    liveDecodeTokPerSec = 22.0,
                    tuning = InferenceTuningConfig(),
                    themeMode = AppThemeMode.DARK,
                    autoLoadLastModel = true,
                    keepScreenOnDuringInference = true,
                    onUpdateTuning = {},
                    onUpdateThemeMode = {},
                    onSetAutoLoadLastModel = {},
                    onSetKeepScreenOn = {},
                    onDismiss = {},
                    activeModelName = "Qwen3 1.7B",
                    hasCustomModelProfile = true,
                    onResetModelProfile = { resetClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("active_model_profile_banner").assertExists()
        composeRule.onNodeWithTag("reset_model_profile_button").assertExists().performClick()
        assertTrue(resetClicked)
    }
}
