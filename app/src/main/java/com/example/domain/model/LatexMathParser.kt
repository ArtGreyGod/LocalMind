package com.example.domain.model

import androidx.compose.runtime.Immutable

enum class MathTextStyle {
    UPRIGHT,
    BOLD,
    ITALIC,
    MONOSPACE,
    BLACKBOARD,
    CALLIGRAPHIC
}

enum class MathAccentKind {
    HAT,
    VEC,
    BAR,
    OVERLINE,
    UNDERLINE,
    TILDE,
    DOT,
    DDOT
}

@Immutable
sealed interface MathNode {
    @Immutable
    data class Row(val children: List<MathNode>) : MathNode

    @Immutable
    data class Variable(val text: String) : MathNode

    @Immutable
    data class NumberLiteral(val text: String) : MathNode

    @Immutable
    data class Operator(val text: String, val spaced: Boolean = true) : MathNode

    @Immutable
    data class FunctionName(val name: String) : MathNode

    @Immutable
    data class TextSpan(val text: String, val style: MathTextStyle = MathTextStyle.UPRIGHT) : MathNode

    @Immutable
    data class Punctuation(val text: String) : MathNode

    @Immutable
    data class Space(val widthEm: Float) : MathNode

    @Immutable
    data class Fraction(val numerator: MathNode, val denominator: MathNode) : MathNode

    @Immutable
    data class Binom(val top: MathNode, val bottom: MathNode) : MathNode

    @Immutable
    data class Sqrt(val radicand: MathNode, val index: MathNode? = null) : MathNode

    @Immutable
    data class Script(
        val base: MathNode,
        val subscript: MathNode? = null,
        val superscript: MathNode? = null
    ) : MathNode

    @Immutable
    data class BigOperator(
        val symbol: String,
        val isWord: Boolean = false,
        val lower: MathNode? = null,
        val upper: MathNode? = null
    ) : MathNode

    @Immutable
    data class Delimited(
        val left: String,
        val body: MathNode,
        val right: String
    ) : MathNode

    @Immutable
    data class Matrix(
        val rows: List<List<MathNode>>,
        val leftDelimiter: String = "",
        val rightDelimiter: String = "",
        val isAligned: Boolean = false
    ) : MathNode

    @Immutable
    data class Accent(
        val base: MathNode,
        val kind: MathAccentKind
    ) : MathNode
}

/**
 * Pure-Kotlin, streaming-safe recursive-descent LaTeX math parser.
 * Produces an immutable [MathNode] AST suitable for native Compose math layout and inline formatting.
 */
object LatexMathParser {

    fun parse(latex: String): MathNode {
        val cleaned = latex.trim()
        if (cleaned.isEmpty()) return MathNode.Row(emptyList())
        val parser = ParserState(cleaned)
        return parser.parseRoot()
    }

    /**
     * Checks whether a `$` at [startIndex] starts a valid inline math span (avoiding currency like
     * `$5` or `$10 to $20`) and returns the index of the closing `$`, or `-1` if not inline math.
     */
    fun findInlineDollarMathEnd(text: String, startIndex: Int): Int {
        val len = text.length
        if (startIndex >= len || text[startIndex] != '$') return -1
        // Reject $$ (display math) and escaped \$
        if (startIndex + 1 < len && text[startIndex + 1] == '$') return -1
        if (startIndex > 0 && text[startIndex - 1] == '\\') return -1
        // Opening $ cannot be followed immediately by whitespace
        if (startIndex + 1 >= len || text[startIndex + 1].isWhitespace()) return -1

        var i = startIndex + 1
        while (i < len) {
            val ch = text[i]
            if (ch == '\\' && i + 1 < len) {
                i += 2
                continue
            }
            if (ch == '\n') {
                // Inline $...$ should stay within a single line
                return -1
            }
            if (ch == '$') {
                // Reject $$ as closing of single $
                if (i + 1 < len && text[i + 1] == '$') return -1
                // Closing $ cannot be preceded immediately by whitespace
                if (text[i - 1].isWhitespace()) return -1
                // If closing $ is immediately followed by a digit (e.g. "$5 and $10"), treat as currency
                if (i + 1 < len && text[i + 1].isDigit()) return -1
                val inner = text.substring(startIndex + 1, i)
                if (looksLikeCurrencySpan(inner)) return -1
                return i
            }
            i++
        }
        return -1
    }

    /**
     * Finds the closing `\)` for an inline `\(...\)` math span starting at [startIndex].
     */
    fun findInlineParenMathEnd(text: String, startIndex: Int): Int {
        val len = text.length
        if (startIndex + 1 >= len || text[startIndex] != '\\' || text[startIndex + 1] != '(') return -1
        var i = startIndex + 2
        while (i + 1 < len) {
            if (text[i] == '\\' && text[i + 1] == ')') {
                return i
            }
            if (text[i] == '\\' && i + 1 < len) {
                i += 2
                continue
            }
            i++
        }
        return -1
    }

    /**
     * Heuristic guard so prose like "Costs $5 or $10" isn't mistakenly parsed as math.
     */
    private fun looksLikeCurrencySpan(inner: String): Boolean {
        val trimmed = inner.trim()
        if (trimmed.isEmpty()) return true
        // If inner starts with a digit and contains multi-word English prose (e.g. "5 and "), reject
        if (trimmed.first().isDigit() && trimmed.contains(' ')) {
            val hasMathSignals = trimmed.any { it in "\\^_{}=+-*/<>()[]" }
            if (!hasMathSignals) return true
        }
        return false
    }

    /**
     * Flattens a [MathNode] into clean Unicode mathematical text for compact inline rendering or
     * plain-text previews.
     */
    fun toUnicodeMath(node: MathNode): String = buildString {
        appendUnicode(node, this)
    }

    private fun appendUnicode(node: MathNode, sb: StringBuilder) {
        when (node) {
            is MathNode.Row -> {
                node.children.forEachIndexed { idx, child ->
                    if (idx > 0 && needsThinSpaceBetween(node.children[idx - 1], child)) {
                        sb.append(' ')
                    }
                    appendUnicode(child, sb)
                }
            }
            is MathNode.Variable -> sb.append(node.text)
            is MathNode.NumberLiteral -> sb.append(node.text)
            is MathNode.Operator -> {
                if (node.spaced) {
                    if (sb.isNotEmpty() && sb.last() != ' ' && sb.last() != '(' && sb.last() != '[' && sb.last() != '{') {
                        sb.append(' ')
                    }
                    sb.append(node.text)
                    sb.append(' ')
                } else {
                    sb.append(node.text)
                }
            }
            is MathNode.FunctionName -> sb.append(node.name)
            is MathNode.TextSpan -> sb.append(applyMathTextStyle(node.text, node.style))
            is MathNode.Punctuation -> {
                sb.append(node.text)
                if (node.text == "," || node.text == ";") sb.append(' ')
            }
            is MathNode.Space -> sb.append(' ')
            is MathNode.Fraction -> {
                val num = toUnicodeMath(node.numerator).trim()
                val den = toUnicodeMath(node.denominator).trim()
                val wrapNum = num.length > 1 && num.any { it == ' ' || it == '+' || it == '−' }
                val wrapDen = den.length > 1 && den.any { it == ' ' || it == '+' || it == '−' }
                if (wrapNum) sb.append('(').append(num).append(')') else sb.append(num)
                sb.append('/')
                if (wrapDen) sb.append('(').append(den).append(')') else sb.append(den)
            }
            is MathNode.Binom -> {
                sb.append('(')
                appendUnicode(node.top, sb)
                sb.append(" choose ")
                appendUnicode(node.bottom, sb)
                sb.append(')')
            }
            is MathNode.Sqrt -> {
                node.index?.let {
                    sb.append(toUnicodeSuperscript(toUnicodeMath(it).trim()))
                }
                val inner = toUnicodeMath(node.radicand).trim()
                sb.append('√')
                if (inner.length > 1 && !inner.all { it.isDigit() }) {
                    sb.append('(').append(inner).append(')')
                } else {
                    sb.append(inner)
                }
            }
            is MathNode.Script -> {
                appendUnicode(node.base, sb)
                node.subscript?.let { sb.append(toUnicodeSubscript(toUnicodeMath(it).trim())) }
                node.superscript?.let { sb.append(toUnicodeSuperscript(toUnicodeMath(it).trim())) }
            }
            is MathNode.BigOperator -> {
                sb.append(node.symbol)
                node.lower?.let { sb.append(toUnicodeSubscript(toUnicodeMath(it).trim())) }
                node.upper?.let { sb.append(toUnicodeSuperscript(toUnicodeMath(it).trim())) }
                sb.append(' ')
            }
            is MathNode.Delimited -> {
                if (node.left.isNotEmpty()) sb.append(node.left)
                appendUnicode(node.body, sb)
                if (node.right.isNotEmpty()) sb.append(node.right)
            }
            is MathNode.Matrix -> {
                if (node.leftDelimiter.isNotEmpty()) sb.append(node.leftDelimiter)
                node.rows.forEachIndexed { rIdx, row ->
                    if (rIdx > 0) sb.append("; ")
                    row.forEachIndexed { cIdx, cell ->
                        if (cIdx > 0) sb.append(if (node.isAligned) " " else ", ")
                        appendUnicode(cell, sb)
                    }
                }
                if (node.rightDelimiter.isNotEmpty()) sb.append(node.rightDelimiter)
            }
            is MathNode.Accent -> {
                val inner = toUnicodeMath(node.base)
                sb.append(inner)
                when (node.kind) {
                    MathAccentKind.HAT -> sb.append('\u0302')
                    MathAccentKind.VEC -> sb.append('\u20D7')
                    MathAccentKind.BAR, MathAccentKind.OVERLINE -> sb.append('\u0304')
                    MathAccentKind.UNDERLINE -> sb.append('\u0332')
                    MathAccentKind.TILDE -> sb.append('\u0303')
                    MathAccentKind.DOT -> sb.append('\u0307')
                    MathAccentKind.DDOT -> sb.append('\u0308')
                }
            }
        }
    }

    internal fun needsThinSpaceBetween(prev: MathNode, next: MathNode): Boolean {
        if (prev is MathNode.FunctionName) {
            return next !is MathNode.Delimited &&
                !(next is MathNode.Punctuation && next.text in setOf("(", "[", "{", ",", ";", "."))
        }
        return false
    }

    internal fun applyMathTextStyle(text: String, style: MathTextStyle): String {
        if (style != MathTextStyle.BLACKBOARD) return text
        return buildString(text.length) {
            for (c in text) {
                append(BLACKBOARD_MAP[c] ?: c)
            }
        }
    }

    private fun toUnicodeSuperscript(raw: String): String {
        val mapped = raw.map { SUPERSCRIPT_MAP[it] }
        return if (mapped.all { it != null }) mapped.joinToString("") else "^($raw)"
    }

    private fun toUnicodeSubscript(raw: String): String {
        val mapped = raw.map { SUBSCRIPT_MAP[it] }
        return if (mapped.all { it != null }) mapped.joinToString("") else "_($raw)"
    }

    private class ParserState(private val src: String) {
        private var pos = 0
        private val len = src.length

        fun parseRoot(): MathNode {
            val rows = mutableListOf<List<MathNode>>()
            var currentCells = mutableListOf<MathNode>()
            var currentNodes = mutableListOf<MathNode>()

            while (pos < len) {
                skipWhitespace()
                if (pos >= len) break
                if (peekCommand("\\\\")) {
                    pos += 2
                    skipOptionalBracketArg()
                    currentCells.add(simplifyRow(currentNodes))
                    rows.add(currentCells)
                    currentCells = mutableListOf()
                    currentNodes = mutableListOf()
                    continue
                }
                if (src[pos] == '&') {
                    pos++
                    currentCells.add(simplifyRow(currentNodes))
                    currentNodes = mutableListOf()
                    continue
                }
                val node = parseScriptedAtom()
                if (node != null) {
                    currentNodes.add(node)
                }
            }

            if (rows.isEmpty() && currentCells.isEmpty()) {
                return simplifyRow(currentNodes)
            }
            if (currentNodes.isNotEmpty() || currentCells.isNotEmpty()) {
                currentCells.add(simplifyRow(currentNodes))
                rows.add(currentCells)
            }
            return MathNode.Matrix(rows = rows, isAligned = true)
        }

        private fun parseSequence(
            stopOnCloseBrace: Boolean = false,
            stopOnRight: Boolean = false,
            stopOnEndEnv: String? = null,
            stopOnCellOrRow: Boolean = false
        ): MathNode {
            val nodes = mutableListOf<MathNode>()
            while (pos < len) {
                skipWhitespace()
                if (pos >= len) break
                val ch = src[pos]
                if (stopOnCloseBrace && ch == '}') {
                    pos++
                    break
                }
                if (stopOnCellOrRow && (ch == '&' || peekCommand("\\\\"))) {
                    break
                }
                if (stopOnRight && peekNamedCommand("right")) {
                    break
                }
                if (stopOnEndEnv != null && peekEndEnvironment(stopOnEndEnv)) {
                    break
                }
                val node = parseScriptedAtom()
                if (node != null) {
                    nodes.add(node)
                }
            }
            return simplifyRow(nodes)
        }

        private fun parseScriptedAtom(): MathNode? {
            skipWhitespace()
            if (pos >= len) return null
            val base = parseAtom() ?: return null

            var sub: MathNode? = null
            var sup: MathNode? = null

            // Handle \limits / \nolimits modifiers before scripts
            while (true) {
                skipWhitespace()
                if (peekNamedCommand("limits")) {
                    pos += "\\limits".length
                    continue
                }
                if (peekNamedCommand("nolimits")) {
                    pos += "\\nolimits".length
                    continue
                }
                if (pos < len && src[pos] == '_' && sub == null) {
                    pos++
                    sub = parseRequiredArg()
                    continue
                }
                if (pos < len && src[pos] == '^' && sup == null) {
                    pos++
                    sup = parseRequiredArg()
                    continue
                }
                if (pos < len && src[pos] == '\'') {
                    var primes = 0
                    while (pos < len && src[pos] == '\'') {
                        primes++
                        pos++
                    }
                    val primeStr = "′".repeat(primes)
                    val primeNode = MathNode.Operator(primeStr, spaced = false)
                    sup = if (sup == null) primeNode else MathNode.Row(listOf(sup, primeNode))
                    continue
                }
                break
            }

            if (sub == null && sup == null) return base

            if (base is MathNode.BigOperator && base.lower == null && base.upper == null) {
                return base.copy(lower = sub, upper = sup)
            }
            return MathNode.Script(base = base, subscript = sub, superscript = sup)
        }

        private fun parseAtom(): MathNode? {
            skipWhitespace()
            if (pos >= len) return null
            val ch = src[pos]

            return when {
                ch == '{' -> {
                    pos++
                    parseSequence(stopOnCloseBrace = true)
                }
                ch == '}' -> {
                    // Stray closing brace while streaming; skip safely
                    pos++
                    null
                }
                ch == '\\' -> parseCommand()
                ch.isDigit() -> {
                    val start = pos
                    while (pos < len && (src[pos].isDigit() || (src[pos] == '.' && pos + 1 < len && src[pos + 1].isDigit()))) {
                        pos++
                    }
                    MathNode.NumberLiteral(src.substring(start, pos))
                }
                ch.isLetter() -> {
                    pos++
                    MathNode.Variable(ch.toString())
                }
                ch == '-' -> {
                    pos++
                    MathNode.Operator("−", spaced = true)
                }
                ch == '+' || ch == '=' || ch == '<' || ch == '>' -> {
                    pos++
                    MathNode.Operator(ch.toString(), spaced = true)
                }
                ch == '*' -> {
                    pos++
                    MathNode.Operator("⋅", spaced = true)
                }
                ch == '/' -> {
                    pos++
                    MathNode.Operator("/", spaced = false)
                }
                ch in setOf('(', ')', '[', ']', '|', ',', ';', ':', '!', '.', '?') -> {
                    pos++
                    MathNode.Punctuation(ch.toString())
                }
                ch == '~' -> {
                    pos++
                    MathNode.Space(0.32f)
                }
                else -> {
                    pos++
                    MathNode.Punctuation(ch.toString())
                }
            }
        }

        private fun parseCommand(): MathNode? {
            pos++ // consume '\'
            if (pos >= len) return null

            val first = src[pos]
            // Single-character non-letter commands
            if (!first.isLetter()) {
                pos++
                return when (first) {
                    ',' -> MathNode.Space(0.18f)
                    ':' -> MathNode.Space(0.24f)
                    ';' -> MathNode.Space(0.30f)
                    '!' -> MathNode.Space(0f)
                    ' ' -> MathNode.Space(0.30f)
                    '{' -> MathNode.Punctuation("{")
                    '}' -> MathNode.Punctuation("}")
                    '|' -> MathNode.Punctuation("‖")
                    '\\' -> MathNode.Space(0.35f)
                    '%', '$', '#', '&', '_' -> MathNode.TextSpan(first.toString())
                    else -> MathNode.TextSpan(first.toString())
                }
            }

            val start = pos
            while (pos < len && src[pos].isLetter()) pos++
            // Optional trailing * (e.g. \operatorname*)
            val cmd = src.substring(start, pos)
            if (pos < len && src[pos] == '*' && cmd in setOf("operatorname", "hspace", "vspace")) {
                pos++
            }

            return when (cmd) {
                "frac", "dfrac", "tfrac", "cfrac" -> {
                    val num = parseRequiredArg()
                    val den = parseRequiredArg()
                    MathNode.Fraction(num, den)
                }
                "binom", "dbinom", "tbinom" -> {
                    val top = parseRequiredArg()
                    val bottom = parseRequiredArg()
                    MathNode.Binom(top, bottom)
                }
                "sqrt" -> {
                    val idx = parseOptionalBracketNode()
                    val rad = parseRequiredArg()
                    MathNode.Sqrt(radicand = rad, index = idx)
                }
                "left" -> {
                    val leftDelim = parseDelimiterToken()
                    val body = parseSequence(stopOnRight = true)
                    val rightDelim = if (peekNamedCommand("right")) {
                        pos += "\\right".length
                        parseDelimiterToken()
                    } else {
                        ""
                    }
                    MathNode.Delimited(left = leftDelim, body = body, right = rightDelim)
                }
                "right" -> {
                    // Unmatched \right while streaming; consume delimiter gracefully
                    val d = parseDelimiterToken()
                    if (d.isEmpty()) null else MathNode.Punctuation(d)
                }
                "big", "Big", "bigg", "Bigg",
                "bigl", "Bigl", "biggl", "Biggl",
                "bigr", "Bigr", "biggr", "Biggr",
                "bigm", "Bigm", "biggm", "Biggm" -> {
                    val d = parseDelimiterToken()
                    if (d.isEmpty()) null else MathNode.Punctuation(d)
                }
                "begin" -> parseEnvironment()
                "end" -> {
                    parseRawBracedText()
                    null
                }
                "text", "textrm", "mbox", "hbox" -> {
                    MathNode.TextSpan(parseRawBracedText(), MathTextStyle.UPRIGHT)
                }
                "mathrm", "operatorname" -> {
                    MathNode.TextSpan(parseRawBracedText(), MathTextStyle.UPRIGHT)
                }
                "mathbf", "textbf", "boldsymbol", "bm" -> {
                    MathNode.TextSpan(parseRawBracedText(), MathTextStyle.BOLD)
                }
                "mathit", "textit" -> {
                    MathNode.TextSpan(parseRawBracedText(), MathTextStyle.ITALIC)
                }
                "mathtt", "texttt" -> {
                    MathNode.TextSpan(parseRawBracedText(), MathTextStyle.MONOSPACE)
                }
                "mathbb" -> {
                    MathNode.TextSpan(parseRawBracedText(), MathTextStyle.BLACKBOARD)
                }
                "mathcal", "mathscr", "mathfrak" -> {
                    MathNode.TextSpan(parseRawBracedText(), MathTextStyle.CALLIGRAPHIC)
                }
                "hat", "widehat" -> MathNode.Accent(parseRequiredArg(), MathAccentKind.HAT)
                "vec", "overrightarrow" -> MathNode.Accent(parseRequiredArg(), MathAccentKind.VEC)
                "bar" -> MathNode.Accent(parseRequiredArg(), MathAccentKind.BAR)
                "overline" -> MathNode.Accent(parseRequiredArg(), MathAccentKind.OVERLINE)
                "underline" -> MathNode.Accent(parseRequiredArg(), MathAccentKind.UNDERLINE)
                "tilde", "widetilde" -> MathNode.Accent(parseRequiredArg(), MathAccentKind.TILDE)
                "dot" -> MathNode.Accent(parseRequiredArg(), MathAccentKind.DOT)
                "ddot" -> MathNode.Accent(parseRequiredArg(), MathAccentKind.DDOT)
                "quad" -> MathNode.Space(0.8f)
                "qquad" -> MathNode.Space(1.4f)
                "enspace", "enskip" -> MathNode.Space(0.5f)
                "thinspace" -> MathNode.Space(0.18f)
                "displaystyle", "textstyle", "scriptstyle", "scriptscriptstyle",
                "limits", "nolimits", "allowbreak", "notag", "nonumber" -> null
                "boxed" -> MathNode.Delimited("[", parseRequiredArg(), "]")
                "color", "textcolor" -> {
                    // Consume color name, parse content if textcolor
                    parseRawBracedText()
                    if (cmd == "textcolor") parseRequiredArg() else null
                }
                "pmod" -> {
                    val arg = parseRequiredArg()
                    MathNode.Row(
                        listOf(
                            MathNode.Space(0.45f),
                            MathNode.Delimited("(", MathNode.Row(listOf(MathNode.FunctionName("mod"), MathNode.Space(0.25f), arg)), ")")
                        )
                    )
                }
                "bmod" -> MathNode.Operator("mod", spaced = true)
                "not" -> {
                    skipWhitespace()
                    if (peekNamedCommand("in")) {
                        pos += "\\in".length
                        MathNode.Operator("∉", spaced = true)
                    } else if (pos < len && src[pos] == '=') {
                        pos++
                        MathNode.Operator("≠", spaced = true)
                    } else {
                        MathNode.Operator("¬", spaced = false)
                    }
                }
                else -> resolveSymbolCommand(cmd)
            }
        }

        private fun resolveSymbolCommand(cmd: String): MathNode {
            BIG_OPERATORS[cmd]?.let { (glyph, isWord) ->
                return MathNode.BigOperator(symbol = glyph, isWord = isWord)
            }
            if (cmd in NAMED_FUNCTIONS) {
                return MathNode.FunctionName(cmd)
            }
            GREEK_LOWER[cmd]?.let { return MathNode.Variable(it) }
            GREEK_UPPER[cmd]?.let { return MathNode.TextSpan(it, MathTextStyle.UPRIGHT) }
            SPACED_OPERATORS[cmd]?.let { return MathNode.Operator(it, spaced = true) }
            UNSPACED_SYMBOLS[cmd]?.let { return MathNode.TextSpan(it, MathTextStyle.UPRIGHT) }
            // Graceful fallback for unknown commands so streaming / niche commands never disappear
            return MathNode.TextSpan(cmd, MathTextStyle.UPRIGHT)
        }

        private fun parseEnvironment(): MathNode {
            val envName = parseRawBracedText().trim()
            // Skip optional column specification for array environment like \begin{array}{cc}
            if (envName == "array") {
                skipWhitespace()
                if (pos < len && src[pos] == '{') parseRawBracedText()
            }

            val rows = mutableListOf<List<MathNode>>()
            var currentCells = mutableListOf<MathNode>()

            while (pos < len) {
                skipWhitespace()
                if (pos >= len) break
                if (peekEndEnvironment(envName)) {
                    consumeEndEnvironment()
                    break
                }
                val cell = parseSequence(stopOnEndEnv = envName, stopOnCellOrRow = true)
                currentCells.add(cell)
                skipWhitespace()
                if (pos < len && src[pos] == '&') {
                    pos++
                    continue
                }
                if (peekCommand("\\\\")) {
                    pos += 2
                    skipOptionalBracketArg()
                    rows.add(currentCells)
                    currentCells = mutableListOf()
                    continue
                }
                if (peekEndEnvironment(envName)) {
                    consumeEndEnvironment()
                    break
                }
            }
            if (currentCells.isNotEmpty()) {
                rows.add(currentCells)
            }

            val (leftDelim, rightDelim, aligned) = when (envName) {
                "pmatrix" -> Triple("(", ")", false)
                "bmatrix" -> Triple("[", "]", false)
                "Bmatrix" -> Triple("{", "}", false)
                "vmatrix" -> Triple("|", "|", false)
                "Vmatrix" -> Triple("‖", "‖", false)
                "cases", "dcases", "rcases" -> Triple("{", "", true)
                "aligned", "align", "align*", "gathered", "gather", "gather*", "split", "eqnarray" -> Triple("", "", true)
                else -> Triple("", "", false)
            }
            return MathNode.Matrix(
                rows = rows,
                leftDelimiter = leftDelim,
                rightDelimiter = rightDelim,
                isAligned = aligned
            )
        }

        private fun parseRequiredArg(): MathNode {
            skipWhitespace()
            if (pos >= len) return MathNode.Row(emptyList())
            return if (src[pos] == '{') {
                pos++
                parseSequence(stopOnCloseBrace = true)
            } else {
                parseAtom() ?: MathNode.Row(emptyList())
            }
        }

        private fun parseOptionalBracketNode(): MathNode? {
            skipWhitespace()
            if (pos >= len || src[pos] != '[') return null
            val closeIdx = findMatchingBracket(pos)
            if (closeIdx < 0) return null
            val inner = src.substring(pos + 1, closeIdx)
            pos = closeIdx + 1
            return parse(inner)
        }

        private fun skipOptionalBracketArg() {
            skipWhitespace()
            if (pos < len && src[pos] == '[') {
                val close = findMatchingBracket(pos)
                if (close > pos) pos = close + 1
            }
        }

        private fun findMatchingBracket(openIndex: Int): Int {
            var depth = 0
            var i = openIndex
            while (i < len) {
                when (src[i]) {
                    '\\' -> i += 2
                    '[' -> {
                        depth++
                        i++
                    }
                    ']' -> {
                        depth--
                        if (depth == 0) return i
                        i++
                    }
                    else -> i++
                }
            }
            return -1
        }

        private fun parseRawBracedText(): String {
            skipWhitespace()
            if (pos >= len) return ""
            if (src[pos] != '{') {
                val ch = src[pos]
                pos++
                return ch.toString()
            }
            pos++ // consume '{'
            var depth = 1
            val start = pos
            while (pos < len && depth > 0) {
                when (src[pos]) {
                    '\\' -> pos = (pos + 2).coerceAtMost(len)
                    '{' -> {
                        depth++
                        pos++
                    }
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            val result = src.substring(start, pos)
                            pos++
                            return result
                        }
                        pos++
                    }
                    else -> pos++
                }
            }
            return src.substring(start, pos)
        }

        private fun parseDelimiterToken(): String {
            skipWhitespace()
            if (pos >= len) return ""
            val ch = src[pos]
            if (ch == '.') {
                pos++
                return ""
            }
            if (ch in setOf('(', ')', '[', ']', '|', '/')) {
                pos++
                return ch.toString()
            }
            if (ch == '\\') {
                pos++
                if (pos >= len) return ""
                val next = src[pos]
                if (!next.isLetter()) {
                    pos++
                    return when (next) {
                        '{' -> "{"
                        '}' -> "}"
                        '|' -> "‖"
                        else -> next.toString()
                    }
                }
                val start = pos
                while (pos < len && src[pos].isLetter()) pos++
                return when (val name = src.substring(start, pos)) {
                    "lbrace" -> "{"
                    "rbrace" -> "}"
                    "lfloor" -> "⌊"
                    "rfloor" -> "⌋"
                    "lceil" -> "⌈"
                    "rceil" -> "⌉"
                    "langle" -> "⟨"
                    "rangle" -> "⟩"
                    "lvert", "rvert", "vert" -> "|"
                    "lVert", "rVert", "Vert" -> "‖"
                    "backslash" -> "\\"
                    else -> name
                }
            }
            return ""
        }

        private fun peekCommand(literal: String): Boolean = src.startsWith(literal, pos)

        private fun peekNamedCommand(name: String): Boolean {
            if (!src.startsWith("\\$name", pos)) return false
            val after = pos + 1 + name.length
            return after >= len || !src[after].isLetter()
        }

        private fun peekEndEnvironment(envName: String): Boolean {
            if (!peekNamedCommand("end")) return false
            var i = pos + "\\end".length
            while (i < len && src[i].isWhitespace()) i++
            if (i >= len || src[i] != '{') return false
            val close = src.indexOf('}', i + 1)
            if (close < 0) return false
            val found = src.substring(i + 1, close).trim()
            return found == envName
        }

        private fun consumeEndEnvironment() {
            if (!peekNamedCommand("end")) return
            pos += "\\end".length
            parseRawBracedText()
        }

        private fun skipWhitespace() {
            while (pos < len && src[pos].isWhitespace()) pos++
        }

        private fun simplifyRow(nodes: List<MathNode>): MathNode = when (nodes.size) {
            0 -> MathNode.Row(emptyList())
            1 -> nodes[0]
            else -> MathNode.Row(nodes)
        }
    }

    private val NAMED_FUNCTIONS = setOf(
        "sin", "cos", "tan", "csc", "sec", "cot",
        "arcsin", "arccos", "arctan",
        "sinh", "cosh", "tanh", "coth",
        "ln", "log", "lg", "exp",
        "det", "dim", "gcd", "hom", "ker", "arg", "deg", "Pr", "mod"
    )

    private val BIG_OPERATORS = mapOf(
        "sum" to ("∑" to false),
        "prod" to ("∏" to false),
        "coprod" to ("∐" to false),
        "int" to ("∫" to false),
        "iint" to ("∬" to false),
        "iiint" to ("∭" to false),
        "oint" to ("∮" to false),
        "bigcup" to ("⋃" to false),
        "bigcap" to ("⋂" to false),
        "bigoplus" to ("⨁" to false),
        "bigotimes" to ("⨂" to false),
        "bigvee" to ("⋁" to false),
        "bigwedge" to ("⋀" to false),
        "lim" to ("lim" to true),
        "limsup" to ("lim sup" to true),
        "liminf" to ("lim inf" to true),
        "max" to ("max" to true),
        "min" to ("min" to true),
        "sup" to ("sup" to true),
        "inf" to ("inf" to true)
    )

    private val GREEK_LOWER = mapOf(
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
        "epsilon" to "ϵ", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
        "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
        "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
        "omicron" to "ο", "pi" to "π", "varpi" to "ϖ", "rho" to "ρ",
        "varrho" to "ϱ", "sigma" to "σ", "varsigma" to "ς", "tau" to "τ",
        "upsilon" to "υ", "phi" to "ϕ", "varphi" to "φ", "chi" to "χ",
        "psi" to "ψ", "omega" to "ω"
    )

    private val GREEK_UPPER = mapOf(
        "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
        "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Upsilon" to "Υ",
        "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω"
    )

    private val SPACED_OPERATORS = mapOf(
        "pm" to "±", "mp" to "∓", "times" to "×", "cdot" to "·", "div" to "÷",
        "ast" to "∗", "star" to "⋆", "circ" to "∘", "bullet" to "•",
        "oplus" to "⊕", "ominus" to "⊖", "otimes" to "⊗",
        "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥",
        "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡",
        "sim" to "∼", "simeq" to "≃", "cong" to "≅", "propto" to "∝",
        "ll" to "≪", "gg" to "≫", "doteq" to "≐",
        "to" to "→", "rightarrow" to "→", "leftarrow" to "←", "gets" to "←",
        "leftrightarrow" to "↔", "mapsto" to "↦",
        "Rightarrow" to "⇒", "implies" to "⇒", "Leftarrow" to "⇐",
        "Leftrightarrow" to "⇔", "iff" to "⇔",
        "in" to "∈", "notin" to "∉", "ni" to "∋",
        "subset" to "⊂", "supset" to "⊃", "subseteq" to "⊆", "supseteq" to "⊇",
        "cup" to "∪", "cap" to "∩", "setminus" to "∖",
        "land" to "∧", "wedge" to "∧", "lor" to "∨", "vee" to "∨",
        "mid" to "∣", "parallel" to "∥", "perp" to "⊥"
    )

    private val UNSPACED_SYMBOLS = mapOf(
        "infty" to "∞", "partial" to "∂", "nabla" to "∇",
        "forall" to "∀", "exists" to "∃", "nexists" to "∄",
        "emptyset" to "∅", "varnothing" to "∅",
        "neg" to "¬", "lnot" to "¬",
        "therefore" to "∴", "because" to "∵",
        "cdots" to "⋯", "ldots" to "…", "dots" to "…", "vdots" to "⋮", "ddots" to "⋱",
        "angle" to "∠", "triangle" to "△", "degree" to "°",
        "hbar" to "ℏ", "ell" to "ℓ", "Re" to "ℜ", "Im" to "ℑ", "aleph" to "ℵ",
        "prime" to "′", "dagger" to "†", "ddagger" to "‡", "checkmark" to "✓"
    )

    private val BLACKBOARD_MAP = mapOf(
        'C' to 'ℂ', 'H' to 'ℍ', 'N' to 'ℕ', 'P' to 'ℙ', 'Q' to 'ℚ', 'R' to 'ℝ', 'Z' to 'ℤ'
    )

    private val SUPERSCRIPT_MAP = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '−' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
        'n' to 'ⁿ', 'i' to 'ⁱ', 'x' to 'ˣ', 'y' to 'ʸ'
    )

    private val SUBSCRIPT_MAP = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '−' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
        'a' to 'ₐ', 'e' to 'ₑ', 'i' to 'ᵢ', 'j' to 'ⱼ', 'k' to 'ₖ', 'm' to 'ₘ',
        'n' to 'ₙ', 'o' to 'ₒ', 'p' to 'ₚ', 'r' to 'ᵣ', 's' to 'ₛ', 't' to 'ₜ',
        'u' to 'ᵤ', 'v' to 'ᵥ', 'x' to 'ₓ'
    )
}
