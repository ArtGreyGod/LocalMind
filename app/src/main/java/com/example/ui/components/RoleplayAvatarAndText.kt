package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.RoleplayRichTextFormatter
import com.example.domain.model.RoleplaySpanKind
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalMindTypography
import com.example.ui.theme.NewsreaderFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import java.io.File

@Composable
fun RoleplayAvatar(
    avatarPath: String?,
    fallbackName: String,
    size: Dp = 44.dp,
    isUserPersona: Boolean = false,
    modifier: Modifier = Modifier
) {
    val file = remember(avatarPath) {
        avatarPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }
    val initials = remember(fallbackName) {
        fallbackName.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .map { it.first().uppercaseChar() }
            .joinToString("")
            .ifBlank { "?" }
    }
    val containerColor = if (isUserPersona) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isUserPersona) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.size(size)
    ) {
        if (file != null) {
            AsyncImage(
                model = file,
                contentDescription = "$fallbackName avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(containerColor)
            ) {
                Text(
                    text = initials,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (size.value * 0.36f).coerceIn(11f, 26f).sp,
                    color = contentColor,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Renders immersive roleplay prose with warm italic editorial serif (*actions & narration*),
 * crisp high-contrast sans ("spoken dialogue"), and subtly muted ((OOC notes)).
 */
@Composable
fun RoleplayFormattedText(
    text: String,
    isStreaming: Boolean = false,
    baseStyle: TextStyle = LocalMindTypography.assistantProse,
    modifier: Modifier = Modifier
) {
    val dialogueColor = MaterialTheme.colorScheme.onSurface
    val actionColor = MaterialTheme.colorScheme.onSurfaceVariant
    val oocColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)

    val annotated = remember(text, isStreaming, dialogueColor, actionColor, oocColor) {
        val segments = RoleplayRichTextFormatter.parseSegments(text)
        buildAnnotatedString {
            for (seg in segments) {
                when (seg.kind) {
                    RoleplaySpanKind.ACTION_ITALIC -> {
                        withStyle(
                            SpanStyle(
                                fontFamily = NewsreaderFontFamily,
                                fontStyle = FontStyle.Italic,
                                color = actionColor
                            )
                        ) {
                            append(seg.text)
                        }
                    }

                    RoleplaySpanKind.DIALOGUE -> {
                        withStyle(
                            SpanStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                color = dialogueColor
                            )
                        ) {
                            append(seg.text)
                        }
                    }

                    RoleplaySpanKind.OOC -> {
                        withStyle(
                            SpanStyle(
                                fontFamily = InterFontFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 13.sp,
                                color = oocColor
                            )
                        ) {
                            append(seg.text)
                        }
                    }

                    RoleplaySpanKind.PLAIN -> {
                        withStyle(SpanStyle(color = dialogueColor)) {
                            append(seg.text)
                        }
                    }
                }
            }
            if (isStreaming) {
                append("▍")
            }
        }
    }

    Text(
        text = annotated,
        style = baseStyle,
        color = dialogueColor,
        modifier = modifier
    )
}
