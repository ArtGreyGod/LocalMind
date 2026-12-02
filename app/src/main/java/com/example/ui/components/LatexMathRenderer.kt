package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.LatexMathParser
import com.example.domain.model.MathAccentKind
import com.example.domain.model.MathNode
import com.example.domain.model.MathTextStyle
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NewsreaderFontFamily
import com.example.ui.theme.pressScale
import kotlinx.coroutines.delay

/**
 * Editorial horizontally scrollable card for display LaTeX equations (`$$...$$` / `\[...\]`)
 * with one-tap raw LaTeX clipboard copy.
 */
@Composable
fun MarkdownMathBlock(
    latex: String,
    color: Color,
    containerColor: Color,
    isStreamingCursor: Boolean = false,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val parsedNode = remember(latex) { LatexMathParser.parse(latex) }
    val copyInteractionSource = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Math equation: $latex" }
            .testTag("markdown_math_block")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 18.dp, end = 56.dp, top = 16.dp, bottom = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    LatexMathNodeView(
                        node = parsedNode,
                        fontSize = 19.sp,
                        color = color
                    )
                    if (isStreamingCursor) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "▍",
                            style = TextStyle(
                                fontFamily = NewsreaderFontFamily,
                                fontSize = 18.sp,
                                color = color.copy(alpha = 0.7f)
                            )
                        )
                    }
                }
            }

            Surface(
                onClick = {
                    clipboardManager.setText(AnnotatedString(latex))
                    copied = true
                },
                interactionSource = copyInteractionSource,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(48.dp)
                    .pressScale(copyInteractionSource, pressedScale = 0.90f)
                    .testTag("copy_latex_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else LocalMindIcons.ContentCopy,
                        contentDescription = if (copied) "Copied LaTeX" else "Copy raw LaTeX",
                        tint = if (copied) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun LatexMathNodeView(
    node: MathNode,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier
) {
    val safeSizeSp = fontSize.value.coerceAtLeast(10f)
    val baseStyle = TextStyle(
        fontFamily = NewsreaderFontFamily,
        fontSize = safeSizeSp.sp,
        lineHeight = (safeSizeSp * 1.24f).sp,
        color = color
    )

    when (node) {
        is MathNode.Row -> {
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically
            ) {
                node.children.forEachIndexed { idx, child ->
                    if (idx > 0 && LatexMathParser.needsThinSpaceBetween(node.children[idx - 1], child)) {
                        Spacer(Modifier.width((safeSizeSp * 0.16f).dp))
                    }
                    LatexMathNodeView(
                        node = child,
                        fontSize = safeSizeSp.sp,
                        color = color
                    )
                }
            }
        }

        is MathNode.Variable -> {
            Text(
                text = node.text,
                style = baseStyle.copy(fontStyle = FontStyle.Italic),
                softWrap = false,
                modifier = modifier
            )
        }

        is MathNode.NumberLiteral -> {
            Text(
                text = node.text,
                style = baseStyle.copy(fontStyle = FontStyle.Normal),
                softWrap = false,
                modifier = modifier
            )
        }

        is MathNode.FunctionName -> {
            Text(
                text = node.name,
                style = baseStyle.copy(fontStyle = FontStyle.Normal),
                softWrap = false,
                modifier = modifier
            )
        }

        is MathNode.Operator -> {
            val hPad = if (node.spaced) (safeSizeSp * 0.22f).dp else 0.dp
            Text(
                text = node.text,
                style = baseStyle.copy(fontStyle = FontStyle.Normal),
                softWrap = false,
                modifier = modifier.padding(horizontal = hPad)
            )
        }

        is MathNode.TextSpan -> {
            val rendered = LatexMathParser.applyMathTextStyle(node.text, node.style)
            val spanStyle = when (node.style) {
                MathTextStyle.BOLD -> baseStyle.copy(fontWeight = FontWeight.Bold)
                MathTextStyle.ITALIC -> baseStyle.copy(fontStyle = FontStyle.Italic)
                MathTextStyle.MONOSPACE -> baseStyle.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = (safeSizeSp * 0.88f).sp)
                MathTextStyle.CALLIGRAPHIC -> baseStyle.copy(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium)
                MathTextStyle.BLACKBOARD, MathTextStyle.UPRIGHT -> baseStyle
            }
            Text(
                text = rendered,
                style = spanStyle,
                softWrap = false,
                modifier = modifier
            )
        }

        is MathNode.Punctuation -> {
            val endPad = if (node.text == "," || node.text == ";") (safeSizeSp * 0.20f).dp else 0.dp
            Text(
                text = node.text,
                style = baseStyle,
                softWrap = false,
                modifier = modifier.padding(end = endPad)
            )
        }

        is MathNode.Space -> {
            Spacer(modifier = modifier.width((safeSizeSp * node.widthEm).dp))
        }

        is MathNode.Fraction -> {
            val childSize = (safeSizeSp * 0.80f).coerceAtLeast(10f).sp
            Column(
                modifier = modifier
                    .padding(horizontal = 3.dp)
                    .width(IntrinsicSize.Max),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LatexMathNodeView(node = node.numerator, fontSize = childSize, color = color)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.15.dp)
                        .background(color.copy(alpha = 0.88f))
                )
                Box(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LatexMathNodeView(node = node.denominator, fontSize = childSize, color = color)
                }
            }
        }

        is MathNode.Binom -> {
            val childSize = (safeSizeSp * 0.80f).coerceAtLeast(10f).sp
            StretchyDelimitedContainer(
                left = "(",
                right = ")",
                color = color,
                fontSizeSp = safeSizeSp,
                forceStretchy = true,
                modifier = modifier
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 3.dp)
                ) {
                    LatexMathNodeView(node = node.top, fontSize = childSize, color = color)
                    LatexMathNodeView(node = node.bottom, fontSize = childSize, color = color)
                }
            }
        }

        is MathNode.Sqrt -> {
            val indexSize = (safeSizeSp * 0.58f).coerceAtLeast(9f).sp
            val hookWidthDp = (safeSizeSp * 0.58f).dp
            Row(
                modifier = modifier.padding(horizontal = 2.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (node.index != null) {
                    Box(
                        modifier = Modifier
                            .padding(end = 1.dp)
                            .offset(x = 3.dp, y = (-2).dp)
                    ) {
                        LatexMathNodeView(node = node.index, fontSize = indexSize, color = color)
                    }
                }
                Box(
                    modifier = Modifier
                        .drawBehind {
                            val strokeW = (1.25.dp).toPx()
                            val hookW = hookWidthDp.toPx()
                            val topY = strokeW * 1.1f
                            val bottomY = size.height - strokeW
                            val midY = size.height * 0.58f
                            val path = Path().apply {
                                moveTo(0f, midY)
                                lineTo(hookW * 0.28f, midY - strokeW)
                                lineTo(hookW * 0.56f, bottomY)
                                lineTo(hookW, topY)
                                lineTo(size.width, topY)
                            }
                            drawPath(
                                path = path,
                                color = color.copy(alpha = 0.92f),
                                style = Stroke(
                                    width = strokeW,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                        .padding(
                            start = hookWidthDp + 2.dp,
                            end = 3.dp,
                            top = 3.dp,
                            bottom = 1.dp
                        )
                ) {
                    LatexMathNodeView(node = node.radicand, fontSize = safeSizeSp.sp, color = color)
                }
            }
        }

        is MathNode.Script -> {
            val scriptSize = (safeSizeSp * 0.68f).coerceAtLeast(9.5f).sp
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LatexMathNodeView(node = node.base, fontSize = safeSizeSp.sp, color = color)
                Column(
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    horizontalAlignment = Alignment.Start,
                    modifier = Modifier.padding(start = 1.dp)
                ) {
                    if (node.superscript != null) {
                        Box(
                            modifier = Modifier.offset(
                                y = if (node.subscript == null) (-safeSizeSp * 0.24f).dp else (-1).dp
                            )
                        ) {
                            LatexMathNodeView(node = node.superscript, fontSize = scriptSize, color = color)
                        }
                    }
                    if (node.subscript != null) {
                        Box(
                            modifier = Modifier.offset(
                                y = if (node.superscript == null) (safeSizeSp * 0.24f).dp else 1.dp
                            )
                        ) {
                            LatexMathNodeView(node = node.subscript, fontSize = scriptSize, color = color)
                        }
                    }
                }
            }
        }

        is MathNode.BigOperator -> {
            val limitSize = (safeSizeSp * 0.65f).coerceAtLeast(9.5f).sp
            val opSize = if (node.isWord) safeSizeSp.sp else (safeSizeSp * 1.42f).sp
            Column(
                modifier = modifier.padding(horizontal = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (node.upper != null) {
                    LatexMathNodeView(node = node.upper, fontSize = limitSize, color = color)
                }
                Text(
                    text = node.symbol,
                    style = baseStyle.copy(
                        fontSize = opSize,
                        lineHeight = (opSize.value * 1.05f).sp,
                        fontStyle = FontStyle.Normal
                    ),
                    softWrap = false
                )
                if (node.lower != null) {
                    LatexMathNodeView(node = node.lower, fontSize = limitSize, color = color)
                }
            }
        }

        is MathNode.Delimited -> {
            val tall = containsTallMathNode(node.body)
            StretchyDelimitedContainer(
                left = node.left,
                right = node.right,
                color = color,
                fontSizeSp = safeSizeSp,
                forceStretchy = tall,
                modifier = modifier
            ) {
                LatexMathNodeView(node = node.body, fontSize = safeSizeSp.sp, color = color)
            }
        }

        is MathNode.Matrix -> {
            val cellSize = (safeSizeSp * 0.90f).coerceAtLeast(11f).sp
            val content = @Composable {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = if (node.isAligned) Alignment.Start else Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    node.rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(if (node.isAligned) 8.dp else 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row.forEach { cell ->
                                LatexMathNodeView(node = cell, fontSize = cellSize, color = color)
                            }
                        }
                    }
                }
            }

            if (node.leftDelimiter.isNotEmpty() || node.rightDelimiter.isNotEmpty()) {
                StretchyDelimitedContainer(
                    left = node.leftDelimiter,
                    right = node.rightDelimiter,
                    color = color,
                    fontSizeSp = safeSizeSp,
                    forceStretchy = true,
                    modifier = modifier
                ) {
                    content()
                }
            } else {
                Box(modifier = modifier) {
                    content()
                }
            }
        }

        is MathNode.Accent -> {
            when (node.kind) {
                MathAccentKind.OVERLINE, MathAccentKind.BAR -> {
                    Column(
                        modifier = modifier.width(IntrinsicSize.Max),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 1.dp)
                                .height(1.1.dp)
                                .background(color.copy(alpha = 0.88f))
                        )
                        LatexMathNodeView(node = node.base, fontSize = safeSizeSp.sp, color = color)
                    }
                }
                MathAccentKind.UNDERLINE -> {
                    Column(
                        modifier = modifier.width(IntrinsicSize.Max),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LatexMathNodeView(node = node.base, fontSize = safeSizeSp.sp, color = color)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 1.dp)
                                .height(1.1.dp)
                                .background(color.copy(alpha = 0.88f))
                        )
                    }
                }
                else -> {
                    val mark = when (node.kind) {
                        MathAccentKind.HAT -> "^"
                        MathAccentKind.VEC -> "→"
                        MathAccentKind.TILDE -> "˜"
                        MathAccentKind.DOT -> "·"
                        MathAccentKind.DDOT -> "··"
                        MathAccentKind.BAR,
                        MathAccentKind.OVERLINE,
                        MathAccentKind.UNDERLINE -> ""
                    }
                    Column(
                        modifier = modifier,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = mark,
                            style = baseStyle.copy(
                                fontSize = (safeSizeSp * 0.62f).sp,
                                lineHeight = (safeSizeSp * 0.62f).sp
                            ),
                            modifier = Modifier.offset(y = (safeSizeSp * 0.22f).dp)
                        )
                        LatexMathNodeView(node = node.base, fontSize = safeSizeSp.sp, color = color)
                    }
                }
            }
        }
    }
}

@Composable
private fun StretchyDelimitedContainer(
    left: String,
    right: String,
    color: Color,
    fontSizeSp: Float,
    forceStretchy: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (!forceStretchy) {
        val style = TextStyle(
            fontFamily = NewsreaderFontFamily,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.24f).sp,
            color = color
        )
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (left.isNotEmpty()) Text(text = left, style = style, softWrap = false)
            content()
            if (right.isNotEmpty()) Text(text = right, style = style, softWrap = false)
        }
        return
    }

    Row(
        modifier = modifier.height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (left.isNotEmpty()) {
            StretchyDelimiterGlyph(delimiter = left, color = color)
        }
        Box(
            modifier = Modifier.padding(horizontal = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
        if (right.isNotEmpty()) {
            StretchyDelimiterGlyph(delimiter = right, color = color)
        }
    }
}

@Composable
private fun StretchyDelimiterGlyph(
    delimiter: String,
    color: Color
) {
    val widthDp = when (delimiter) {
        "|", "‖" -> 6.dp
        "{", "}" -> 10.dp
        else -> 8.dp
    }
    Box(
        modifier = Modifier
            .width(widthDp)
            .fillMaxHeight()
            .padding(vertical = 1.dp)
            .drawBehind {
                val w = size.width
                val h = size.height
                val stroke = Stroke(
                    width = (1.35.dp).toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                val c = color.copy(alpha = 0.88f)
                when (delimiter) {
                    "(" -> {
                        val p = Path().apply {
                            moveTo(w * 0.82f, 0f)
                            quadraticTo(w * 0.08f, h * 0.5f, w * 0.82f, h)
                        }
                        drawPath(p, c, style = stroke)
                    }
                    ")" -> {
                        val p = Path().apply {
                            moveTo(w * 0.18f, 0f)
                            quadraticTo(w * 0.92f, h * 0.5f, w * 0.18f, h)
                        }
                        drawPath(p, c, style = stroke)
                    }
                    "[" -> {
                        val p = Path().apply {
                            moveTo(w * 0.85f, 0f)
                            lineTo(w * 0.25f, 0f)
                            lineTo(w * 0.25f, h)
                            lineTo(w * 0.85f, h)
                        }
                        drawPath(p, c, style = stroke)
                    }
                    "]" -> {
                        val p = Path().apply {
                            moveTo(w * 0.15f, 0f)
                            lineTo(w * 0.75f, 0f)
                            lineTo(w * 0.75f, h)
                            lineTo(w * 0.15f, h)
                        }
                        drawPath(p, c, style = stroke)
                    }
                    "{" -> {
                        val p = Path().apply {
                            moveTo(w * 0.85f, 0f)
                            cubicTo(w * 0.35f, 0f, w * 0.50f, h * 0.45f, w * 0.15f, h * 0.5f)
                            cubicTo(w * 0.50f, h * 0.55f, w * 0.35f, h, w * 0.85f, h)
                        }
                        drawPath(p, c, style = stroke)
                    }
                    "}" -> {
                        val p = Path().apply {
                            moveTo(w * 0.15f, 0f)
                            cubicTo(w * 0.65f, 0f, w * 0.50f, h * 0.45f, w * 0.85f, h * 0.5f)
                            cubicTo(w * 0.50f, h * 0.55f, w * 0.65f, h, w * 0.15f, h)
                        }
                        drawPath(p, c, style = stroke)
                    }
                    "|" -> {
                        drawLine(c, Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), strokeWidth = stroke.width)
                    }
                    "‖" -> {
                        drawLine(c, Offset(w * 0.30f, 0f), Offset(w * 0.30f, h), strokeWidth = stroke.width)
                        drawLine(c, Offset(w * 0.72f, 0f), Offset(w * 0.72f, h), strokeWidth = stroke.width)
                    }
                    "⟨" -> {
                        val p = Path().apply {
                            moveTo(w * 0.85f, 0f)
                            lineTo(w * 0.20f, h * 0.5f)
                            lineTo(w * 0.85f, h)
                        }
                        drawPath(p, c, style = stroke)
                    }
                    "⟩" -> {
                        val p = Path().apply {
                            moveTo(w * 0.15f, 0f)
                            lineTo(w * 0.80f, h * 0.5f)
                            lineTo(w * 0.15f, h)
                        }
                        drawPath(p, c, style = stroke)
                    }
                    "⌊" -> {
                        val p = Path().apply {
                            moveTo(w * 0.25f, 0f)
                            lineTo(w * 0.25f, h)
                            lineTo(w * 0.85f, h)
                        }
                        drawPath(p, c, style = stroke)
                    }
                    "⌋" -> {
                        val p = Path().apply {
                            moveTo(w * 0.75f, 0f)
                            lineTo(w * 0.75f, h)
                            lineTo(w * 0.15f, h)
                        }
                        drawPath(p, c, style = stroke)
                    }
                    "⌈" -> {
                        val p = Path().apply {
                            moveTo(w * 0.85f, 0f)
                            lineTo(w * 0.25f, 0f)
                            lineTo(w * 0.25f, h)
                        }
                        drawPath(p, c, style = stroke)
                    }
                    "⌉" -> {
                        val p = Path().apply {
                            moveTo(w * 0.15f, 0f)
                            lineTo(w * 0.75f, 0f)
                            lineTo(w * 0.75f, h)
                        }
                        drawPath(p, c, style = stroke)
                    }
                    else -> {
                        drawLine(c, Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), strokeWidth = stroke.width)
                    }
                }
            }
    )
}

private fun containsTallMathNode(node: MathNode): Boolean = when (node) {
    is MathNode.Fraction,
    is MathNode.Binom,
    is MathNode.Matrix -> true
    is MathNode.BigOperator -> node.lower != null || node.upper != null || !node.isWord
    is MathNode.Row -> node.children.any { containsTallMathNode(it) }
    is MathNode.Sqrt -> containsTallMathNode(node.radicand)
    is MathNode.Script -> containsTallMathNode(node.base)
    is MathNode.Delimited -> containsTallMathNode(node.body)
    is MathNode.Accent -> containsTallMathNode(node.base)
    is MathNode.Variable,
    is MathNode.NumberLiteral,
    is MathNode.Operator,
    is MathNode.FunctionName,
    is MathNode.TextSpan,
    is MathNode.Punctuation,
    is MathNode.Space -> false
}

/**
 * Formats an inline LaTeX math expression (`$...$` or `\(...\)`) directly into an
 * [AnnotatedString.Builder] using Newsreader italic math typography, upright operators/digits,
 * and BaselineShift superscripts/subscripts so inline formulas blend seamlessly into prose.
 */
internal fun AnnotatedString.Builder.appendInlineLatexMath(latex: String) {
    val ast = LatexMathParser.parse(latex)
    appendInlineNode(ast, scale = 1.0f)
}

private fun AnnotatedString.Builder.appendInlineNode(
    node: MathNode,
    scale: Float
) {
    val mathBase = SpanStyle(
        fontFamily = NewsreaderFontFamily,
        fontSize = (16f * scale).sp
    )

    when (node) {
        is MathNode.Row -> {
            node.children.forEachIndexed { idx, child ->
                if (idx > 0 && LatexMathParser.needsThinSpaceBetween(node.children[idx - 1], child)) {
                    append('\u2009')
                }
                appendInlineNode(child, scale)
            }
        }

        is MathNode.Variable -> {
            withStyle(mathBase.copy(fontStyle = FontStyle.Italic)) {
                append(node.text)
            }
        }

        is MathNode.NumberLiteral,
        is MathNode.FunctionName -> {
            val text = if (node is MathNode.NumberLiteral) node.text else (node as MathNode.FunctionName).name
            withStyle(mathBase.copy(fontStyle = FontStyle.Normal)) {
                append(text)
            }
        }

        is MathNode.Operator -> {
            withStyle(mathBase.copy(fontStyle = FontStyle.Normal)) {
                if (node.spaced) {
                    append(' ')
                    append(node.text)
                    append(' ')
                } else {
                    append(node.text)
                }
            }
        }

        is MathNode.TextSpan -> {
            val rendered = LatexMathParser.applyMathTextStyle(node.text, node.style)
            val styled = when (node.style) {
                MathTextStyle.BOLD -> mathBase.copy(fontWeight = FontWeight.Bold)
                MathTextStyle.ITALIC -> mathBase.copy(fontStyle = FontStyle.Italic)
                MathTextStyle.MONOSPACE -> mathBase.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = (13.5f * scale).sp)
                else -> mathBase.copy(fontStyle = FontStyle.Normal)
            }
            withStyle(styled) {
                append(rendered)
            }
        }

        is MathNode.Punctuation -> {
            withStyle(mathBase.copy(fontStyle = FontStyle.Normal)) {
                append(node.text)
                if (node.text == "," || node.text == ";") append(' ')
            }
        }

        is MathNode.Space -> append(' ')

        is MathNode.Fraction -> {
            val numStr = LatexMathParser.toUnicodeMath(node.numerator).trim()
            val denStr = LatexMathParser.toUnicodeMath(node.denominator).trim()
            val wrapNum = numStr.length > 1 && numStr.any { it == ' ' || it == '+' || it == '−' }
            val wrapDen = denStr.length > 1 && denStr.any { it == ' ' || it == '+' || it == '−' }
            if (wrapNum) withStyle(mathBase) { append('(') }
            appendInlineNode(node.numerator, scale * 0.94f)
            if (wrapNum) withStyle(mathBase) { append(')') }
            withStyle(mathBase) { append('⁄') }
            if (wrapDen) withStyle(mathBase) { append('(') }
            appendInlineNode(node.denominator, scale * 0.94f)
            if (wrapDen) withStyle(mathBase) { append(')') }
        }

        is MathNode.Binom -> {
            withStyle(mathBase) { append('(') }
            appendInlineNode(node.top, scale * 0.9f)
            withStyle(mathBase) { append(" choose ") }
            appendInlineNode(node.bottom, scale * 0.9f)
            withStyle(mathBase) { append(')') }
        }

        is MathNode.Sqrt -> {
            node.index?.let { idxNode ->
                withStyle(
                    SpanStyle(
                        fontFamily = NewsreaderFontFamily,
                        fontSize = (11f * scale).sp,
                        baselineShift = BaselineShift.Superscript
                    )
                ) {
                    append(LatexMathParser.toUnicodeMath(idxNode).trim())
                }
            }
            withStyle(mathBase.copy(fontStyle = FontStyle.Normal)) { append('√') }
            val radPlain = LatexMathParser.toUnicodeMath(node.radicand).trim()
            val needsParens = radPlain.length > 1 && !radPlain.all { it.isDigit() }
            if (needsParens) withStyle(mathBase) { append('(') }
            appendInlineNode(node.radicand, scale)
            if (needsParens) withStyle(mathBase) { append(')') }
        }

        is MathNode.Script -> {
            appendInlineNode(node.base, scale)
            node.subscript?.let { sub ->
                withStyle(
                    SpanStyle(
                        fontFamily = NewsreaderFontFamily,
                        fontSize = (11.5f * scale).sp,
                        baselineShift = BaselineShift.Subscript
                    )
                ) {
                    append(LatexMathParser.toUnicodeMath(sub).trim())
                }
            }
            node.superscript?.let { sup ->
                withStyle(
                    SpanStyle(
                        fontFamily = NewsreaderFontFamily,
                        fontSize = (11.5f * scale).sp,
                        baselineShift = BaselineShift.Superscript
                    )
                ) {
                    append(LatexMathParser.toUnicodeMath(sup).trim())
                }
            }
        }

        is MathNode.BigOperator -> {
            withStyle(mathBase.copy(fontStyle = FontStyle.Normal)) {
                append(node.symbol)
            }
            node.lower?.let { low ->
                withStyle(
                    SpanStyle(
                        fontFamily = NewsreaderFontFamily,
                        fontSize = (11f * scale).sp,
                        baselineShift = BaselineShift.Subscript
                    )
                ) {
                    append(LatexMathParser.toUnicodeMath(low).trim())
                }
            }
            node.upper?.let { up ->
                withStyle(
                    SpanStyle(
                        fontFamily = NewsreaderFontFamily,
                        fontSize = (11f * scale).sp,
                        baselineShift = BaselineShift.Superscript
                    )
                ) {
                    append(LatexMathParser.toUnicodeMath(up).trim())
                }
            }
            append('\u2009')
        }

        is MathNode.Delimited -> {
            if (node.left.isNotEmpty()) withStyle(mathBase) { append(node.left) }
            appendInlineNode(node.body, scale)
            if (node.right.isNotEmpty()) withStyle(mathBase) { append(node.right) }
        }

        is MathNode.Matrix -> {
            withStyle(mathBase) {
                append(LatexMathParser.toUnicodeMath(node))
            }
        }

        is MathNode.Accent -> {
            appendInlineNode(node.base, scale)
            val combining = when (node.kind) {
                MathAccentKind.HAT -> "\u0302"
                MathAccentKind.VEC -> "\u20D7"
                MathAccentKind.BAR, MathAccentKind.OVERLINE -> "\u0304"
                MathAccentKind.UNDERLINE -> "\u0332"
                MathAccentKind.TILDE -> "\u0303"
                MathAccentKind.DOT -> "\u0307"
                MathAccentKind.DDOT -> "\u0308"
            }
            withStyle(mathBase) { append(combining) }
        }
    }
}
