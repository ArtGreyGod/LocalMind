package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.domain.engine.EngineLifecycleState
import com.example.domain.engine.HardwareAccelerator
import com.example.domain.engine.LoadedModelInfo
import com.example.domain.engine.ModelFormat
import com.example.domain.model.LatexMathParser
import com.example.domain.model.MathNode
import com.example.ui.components.MarkdownBlock
import com.example.ui.components.MarkdownParser
import com.example.ui.components.MarkdownText
import com.example.ui.components.buildInlineMarkdown
import com.example.ui.screens.ChatScreen
import com.example.ui.theme.LocalMindTheme
import com.example.ui.viewmodel.ChatMessageUi
import com.example.ui.viewmodel.ChatRole
import com.example.ui.viewmodel.LocalMindUiState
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
class LatexMathAndResendTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `latex parser builds structured AST for harmonic addition formula`() {
        val expr = """\sin x - \cos x = \sqrt{2} \sin\left(x - \frac{\pi}{4}\right)"""
        val ast = LatexMathParser.parse(expr)
        assertTrue(ast is MathNode.Row)
        val children = (ast as MathNode.Row).children

        assertTrue(children.any { it is MathNode.FunctionName && it.name == "sin" })
        assertTrue(children.any { it is MathNode.FunctionName && it.name == "cos" })
        assertTrue(children.any { it is MathNode.Sqrt })
        val delimited = children.filterIsInstance<MathNode.Delimited>().firstOrNull()
        assertTrue("Expected \\left(...\\right) delimited node", delimited != null)
        assertEquals("(", delimited!!.left)
        assertEquals(")", delimited.right)

        val bodyRow = delimited.body as MathNode.Row
        val fraction = bodyRow.children.filterIsInstance<MathNode.Fraction>().firstOrNull()
        assertTrue("Expected \\frac{\\pi}{4} fraction inside parentheses", fraction != null)
        assertEquals(MathNode.Variable("π"), fraction!!.numerator)
        assertEquals(MathNode.NumberLiteral("4"), fraction.denominator)
    }

    @Test
    fun `latex parser handles scripts big operators matrices accents and incomplete streaming safely`() {
        val sumAst = LatexMathParser.parse("""\sum_{k=1}^{n} k^2 = \frac{n(n+1)(2n+1)}{6}""")
        assertTrue(sumAst is MathNode.Row)
        val bigOp = (sumAst as MathNode.Row).children.filterIsInstance<MathNode.BigOperator>().firstOrNull()
        assertTrue(bigOp != null)
        assertEquals("∑", bigOp!!.symbol)
        assertTrue(bigOp.lower != null && bigOp.upper != null)

        val matrixAst = LatexMathParser.parse("""\begin{pmatrix} 1 & 2 \\ 3 & 4 \end{pmatrix}""")
        assertTrue(matrixAst is MathNode.Matrix)
        val matrix = matrixAst as MathNode.Matrix
        assertEquals("(", matrix.leftDelimiter)
        assertEquals(")", matrix.rightDelimiter)
        assertEquals(2, matrix.rows.size)
        assertEquals(2, matrix.rows[0].size)

        val unicodeR = LatexMathParser.toUnicodeMath(LatexMathParser.parse("""x \in \mathbb{R}"""))
        assertTrue(unicodeR.contains("∈"))
        assertTrue(unicodeR.contains("ℝ"))

        // Streaming-safe on truncated/unclosed expressions
        val partial1 = LatexMathParser.parse("""\frac{\pi}{""")
        val partial2 = LatexMathParser.parse("""\left(x - \sqrt{2""")
        val partial3 = LatexMathParser.parse("""\begin{cases} x & x \ge 0 \\""")
        assertTrue(partial1 is MathNode.Fraction)
        assertTrue(partial2 is MathNode.Delimited)
        assertTrue(partial3 is MathNode.Matrix)
    }

    @Test
    fun `markdown parser extracts display math blocks and guards currency vs inline math`() {
        val sample = """
            The formula for $\sin x - \cos x$ is:
            $$
            \sin x - \cos x = \sqrt{2} \sin\left(x - \frac{\pi}{4}\right)
            $$
            It costs $5 or $10 in plain prose, while \(x_1 + x_2\) stays math.
            \[
            E = mc^2
            \]
        """.trimIndent()

        val blocks = MarkdownParser.parseBlocks(sample)
        val mathBlocks = blocks.filterIsInstance<MarkdownBlock.MathBlock>()
        assertEquals(2, mathBlocks.size)
        assertTrue(mathBlocks[0].isClosed)
        assertTrue(mathBlocks[0].latex.contains("\\frac{\\pi}{4}"))
        assertEquals("E = mc^2", mathBlocks[1].latex)

        // Currency must NOT match as inline math
        val currency = "It costs $5 or $10 today."
        assertEquals(-1, LatexMathParser.findInlineDollarMathEnd(currency, currency.indexOf('$')))

        // Inline math must match and preserve underscores/backslashes
        val inlineAnnotated = buildInlineMarkdown(
            text = """Value $\sin x - \cos x$ and \(x_1 + x_2\) costs $5 or $10.""",
            inlineCodeBg = Color.DarkGray,
            linkColor = Color.Cyan
        )
        assertTrue(inlineAnnotated.text.contains("sin"))
        assertTrue(inlineAnnotated.text.contains("−"))
        assertTrue(inlineAnnotated.text.contains("$5 or $10"))
        assertFalse(inlineAnnotated.text.contains("\\sin"))
    }

    @Test
    fun `markdown text renders display math card with copy button`() {
        val latex = """\sin x - \cos x = \sqrt{2} \sin\left(x - \frac{\pi}{4}\right)"""
        val markdown = "Harmonic form:\n\n$$\n$latex\n$$"

        composeRule.setContent {
            LocalMindTheme(darkTheme = true) {
                MarkdownText(
                    markdown = markdown,
                    color = Color.White,
                    isStreaming = false
                )
            }
        }

        composeRule.onNodeWithTag("markdown_math_block").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_latex_button").assertIsDisplayed().performClick()
    }

    @Test
    fun `resending replaces old interrupted assistant turn cleanly without overlap`() {
        val userMsg = ChatMessageUi(
            id = "user_1",
            role = ChatRole.USER,
            text = "What is the formula for sin x - cos x?",
            turnOrder = 0,
            branchGroupId = "user_1"
        )
        val oldInterruptedAssistant = ChatMessageUi(
            id = "asst_old",
            role = ChatRole.ASSISTANT,
            thinkingText = "Analyze the Request: user asked trig identity",
            text = "",
            isStreaming = false,
            isInterrupted = true,
            turnOrder = 1,
            branchGroupId = "bg_old"
        )
        val newResentAssistant = ChatMessageUi(
            id = "asst_new",
            role = ChatRole.ASSISTANT,
            thinkingText = "",
            text = "The harmonic form is:\n\n$$\n\\sin x - \\cos x = \\sqrt{2} \\sin\\left(x - \\frac{\\pi}{4}\\right)\n$$",
            isStreaming = false,
            isInterrupted = false,
            turnOrder = 1,
            branchGroupId = "bg_new"
        )

        var currentMessages by mutableStateOf(listOf(userMsg, oldInterruptedAssistant))
        val readyState = EngineLifecycleState.Ready(
            LoadedModelInfo(
                modelName = "Qwen3.5",
                format = ModelFormat.GGUF,
                activeAccelerator = HardwareAccelerator.CPU,
                backendDescription = "llama.cpp CPU",
                visionSupported = false,
                loadDurationMs = 100L
            )
        )

        composeRule.setContent {
            LocalMindTheme(darkTheme = true) {
                ChatScreen(
                    uiState = LocalMindUiState(
                        activeThreadId = "thread_1",
                        messages = currentMessages
                    ),
                    engineState = readyState,
                    activeModel = null,
                    onSendPrompt = {},
                    onStopGeneration = {},
                    onResetConversation = {},
                    onRegenerateLastResponse = {},
                    onEditLastUserMessage = {},
                    onDeleteMessage = {},
                    onBuildMarkdownTranscript = { "" },
                    onShowStatusBanner = {},
                    onAttachImageUri = {},
                    onClearPendingImage = {},
                    onToggleThinking = {},
                    onOpenModelVault = {},
                    onOpenTelemetrySheet = {}
                )
            }
        }

        // Initially the old interrupted turn and its Thought card are shown
        composeRule.onNodeWithTag("thinking_block").assertIsDisplayed()
        composeRule.onNodeWithTag("interrupted_badge").assertIsDisplayed()

        // Simulate Edit & Resend replacing the old assistant message with the new one
        composeRule.runOnIdle {
            currentMessages = listOf(userMsg, newResentAssistant)
        }
        composeRule.waitForIdle()

        // Old interrupted turn and thought block must be completely gone (zero ghost overlap)
        composeRule.onAllNodesWithTag("thinking_block").assertCountEquals(0)
        composeRule.onAllNodesWithTag("interrupted_badge").assertCountEquals(0)
        // New reply with rendered LaTeX math block must be visible
        composeRule.onNodeWithTag("markdown_math_block").assertIsDisplayed()
        composeRule.onNodeWithText("The harmonic form is:", substring = true).assertIsDisplayed()
    }
}
