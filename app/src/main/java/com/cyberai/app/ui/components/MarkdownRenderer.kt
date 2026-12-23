package com.cyberai.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyberai.app.R
import com.cyberai.app.ui.theme.LocalCyberColors
import kotlinx.coroutines.delay

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class BulletItem(val text: String) : MarkdownBlock
    data class NumberedItem(val index: String, val text: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock
    data object Divider : MarkdownBlock
}

object MarkdownParser {
    private val numberedRegex = Regex("""^(\d+)[.)]\s+(.*)$""")
    private val tableSeparatorCellRegex = Regex("""^:?-{3,}:?$""")

    fun parse(markdown: String): List<MarkdownBlock> {
        val lines = markdown.replace("\r\n", "\n").split("\n")
        val blocks = mutableListOf<MarkdownBlock>()
        val paragraphBuffer = mutableListOf<String>()
        var inCodeBlock = false
        var codeLanguage = ""
        val codeBuffer = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphBuffer.isNotEmpty()) {
                blocks += MarkdownBlock.Paragraph(paragraphBuffer.joinToString("\n"))
                paragraphBuffer.clear()
            }
        }

        var index = 0
        while (index < lines.size) {
            val rawLine = lines[index]
            val trimmed = rawLine.trim()

            if (trimmed.startsWith("```")) {
                if (!inCodeBlock) {
                    flushParagraph()
                    inCodeBlock = true
                    codeLanguage = trimmed.removePrefix("```").trim()
                    codeBuffer.clear()
                } else {
                    blocks += MarkdownBlock.CodeBlock(
                        language = codeLanguage.ifBlank { "code" },
                        code = codeBuffer.joinToString("\n")
                    )
                    inCodeBlock = false
                    codeLanguage = ""
                    codeBuffer.clear()
                }
                index++
                continue
            }

            if (inCodeBlock) {
                codeBuffer += rawLine
                index++
                continue
            }

            if (trimmed.isEmpty()) {
                flushParagraph()
                index++
                continue
            }

            // Markdown table detection: header row + separator row (e.g. | --- | --- |)
            if (trimmed.contains('|') && index + 1 < lines.size && isTableSeparator(lines[index + 1])) {
                flushParagraph()
                val headers = splitTableRow(trimmed)
                index += 2
                val rows = mutableListOf<List<String>>()
                while (index < lines.size) {
                    val rowTrimmed = lines[index].trim()
                    if (rowTrimmed.isEmpty() || !rowTrimmed.contains('|')) break
                    rows += splitTableRow(rowTrimmed)
                    index++
                }
                if (headers.isNotEmpty()) {
                    blocks += MarkdownBlock.Table(headers = headers, rows = rows)
                }
                continue
            }

            if (trimmed == "---" || trimmed == "***") {
                flushParagraph()
                blocks += MarkdownBlock.Divider
                index++
                continue
            }

            when {
                trimmed.startsWith("### ") -> {
                    flushParagraph()
                    blocks += MarkdownBlock.Heading(3, trimmed.removePrefix("### ").trim())
                }
                trimmed.startsWith("## ") -> {
                    flushParagraph()
                    blocks += MarkdownBlock.Heading(2, trimmed.removePrefix("## ").trim())
                }
                trimmed.startsWith("# ") -> {
                    flushParagraph()
                    blocks += MarkdownBlock.Heading(1, trimmed.removePrefix("# ").trim())
                }
                trimmed.startsWith("> ") -> {
                    flushParagraph()
                    blocks += MarkdownBlock.Quote(trimmed.removePrefix("> ").trim())
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    flushParagraph()
                    blocks += MarkdownBlock.BulletItem(trimmed.drop(2).trim())
                }
                else -> {
                    val numberedMatch = numberedRegex.matchEntire(trimmed)
                    if (numberedMatch != null) {
                        flushParagraph()
                        blocks += MarkdownBlock.NumberedItem(
                            index = numberedMatch.groupValues[1],
                            text = numberedMatch.groupValues[2].trim()
                        )
                    } else {
                        paragraphBuffer += rawLine
                    }
                }
            }
            index++
        }

        if (inCodeBlock && codeBuffer.isNotEmpty()) {
            blocks += MarkdownBlock.CodeBlock(
                language = codeLanguage.ifBlank { "code" },
                code = codeBuffer.joinToString("\n")
            )
        }
        flushParagraph()

        return blocks
    }

    private fun isTableSeparator(line: String): Boolean {
        val trimmed = line.trim()
        if (!trimmed.contains('|') || !trimmed.contains('-')) return false
        val cells = splitTableRow(trimmed)
        return cells.isNotEmpty() && cells.all { tableSeparatorCellRegex.matches(it.trim()) }
    }

    private fun splitTableRow(line: String): List<String> {
        val cleaned = line.trim().removePrefix("|").removeSuffix("|")
        return cleaned.split('|').map { it.trim() }
    }
}

@Composable
fun MarkdownMessageContent(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { MarkdownParser.parse(markdown) }
    val cyberColors = LocalCyberColors.current
    val linkColor = MaterialTheme.colorScheme.secondary

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                    }.copy(textDirection = TextDirection.Content)
                    Text(
                        text = buildInlineMarkdown(block.text, cyberColors.inlineCodeBackground, cyberColors.codeText, linkColor),
                        style = style,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = buildInlineMarkdown(block.text, cyberColors.inlineCodeBackground, cyberColors.codeText, linkColor),
                        style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                is MarkdownBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = buildInlineMarkdown(block.text, cyberColors.inlineCodeBackground, cyberColors.codeText, linkColor),
                            style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.NumberedItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${block.index}.",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = buildInlineMarkdown(block.text, cyberColors.inlineCodeBackground, cyberColors.codeText, linkColor),
                            style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.Quote -> {
                    Surface(
                        color = cyberColors.surfaceHighlight.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = buildInlineMarkdown(block.text, cyberColors.inlineCodeBackground, cyberColors.codeText, linkColor),
                            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                is MarkdownBlock.CodeBlock -> {
                    CodeBlockCard(
                        language = block.language,
                        code = block.code
                    )
                }

                is MarkdownBlock.Table -> {
                    MarkdownTableCard(
                        headers = block.headers,
                        rows = block.rows
                    )
                }

                MarkdownBlock.Divider -> {
                    HorizontalDivider(color = cyberColors.borderSubtle)
                }
            }
        }
    }
}

@Composable
private fun MarkdownTableCard(
    headers: List<String>,
    rows: List<List<String>>
) {
    val cyberColors = LocalCyberColors.current
    val linkColor = MaterialTheme.colorScheme.secondary
    val columnCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)
    if (columnCount == 0) return

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("markdown_table"),
        shape = RoundedCornerShape(12.dp),
        color = cyberColors.codeBackground,
        border = BorderStroke(1.dp, cyberColors.borderSubtle)
    ) {
        Column(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .width(IntrinsicSize.Max)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cyberColors.codeHeaderBackground)
                    .padding(vertical = 8.dp, horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (col in 0 until columnCount) {
                    val cellText = headers.getOrElse(col) { "" }
                    Text(
                        text = buildInlineMarkdown(cellText, cyberColors.inlineCodeBackground, cyberColors.codeText, linkColor),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            textDirection = TextDirection.Content
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.widthIn(min = 100.dp, max = 220.dp)
                    )
                }
            }

            rows.forEach { row ->
                HorizontalDivider(color = cyberColors.borderSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (col in 0 until columnCount) {
                        val cellText = row.getOrElse(col) { "" }
                        Text(
                            text = buildInlineMarkdown(cellText, cyberColors.inlineCodeBackground, cyberColors.codeText, linkColor),
                            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.widthIn(min = 100.dp, max = 220.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CodeBlockCard(
    language: String,
    code: String,
    modifier: Modifier = Modifier
) {
    val cyberColors = LocalCyberColors.current
    val clipboard = LocalClipboardManager.current
    var copied by remember(code) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = cyberColors.codeBackground,
        border = BorderStroke(1.dp, cyberColors.borderSubtle)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(color = cyberColors.codeHeaderBackground) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = language.lowercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = cyberColors.textMuted,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(code))
                            copied = true
                        },
                        modifier = Modifier.testTag("copy_code_button")
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.copy_code),
                            modifier = Modifier.size(16.dp),
                            tint = if (copied) MaterialTheme.colorScheme.primary else cyberColors.textMuted
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (copied) stringResource(R.string.copied) else stringResource(R.string.copy_code),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (copied) MaterialTheme.colorScheme.primary else cyberColors.textMuted
                        )
                    }
                }
            }
            HorizontalDivider(color = cyberColors.borderSubtle)
            SelectionContainer {
                Text(
                    text = code,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = cyberColors.codeText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                )
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

private val mdLinkRegex = Regex("""^\[([^\]]+)\]\((https://[^\s)]+)\)""")
private val bareHttpsRegex = Regex("""^https://[^\s<>)\]]+""")

private fun buildInlineMarkdown(
    text: String,
    inlineCodeBg: Color,
    inlineCodeFg: Color,
    linkColor: Color
): AnnotatedString = buildAnnotatedString {
    val linkStyles = TextLinkStyles(
        style = SpanStyle(
            color = linkColor,
            textDecoration = TextDecoration.Underline
        )
    )
    var index = 0
    while (index < text.length) {
        when {
            text[index] == '[' -> {
                val match = mdLinkRegex.find(text.substring(index))
                if (match != null) {
                    val label = match.groupValues[1]
                    val url = match.groupValues[2]
                    withLink(LinkAnnotation.Url(url = url, styles = linkStyles)) {
                        append(label)
                    }
                    index += match.value.length
                } else {
                    append('[')
                    index++
                }
            }
            text.startsWith("https://", index) -> {
                val match = bareHttpsRegex.find(text.substring(index))
                if (match != null) {
                    val url = match.value.trimEnd('.', ',', ';', ':')
                    withLink(LinkAnnotation.Url(url = url, styles = linkStyles)) {
                        append(url)
                    }
                    index += url.length
                } else {
                    append("https://")
                    index += 8
                }
            }
            text.startsWith("**", index) -> {
                val end = text.indexOf("**", index + 2)
                if (end > index + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(index + 2, end))
                    }
                    index = end + 2
                } else {
                    append("**")
                    index += 2
                }
            }
            text[index] == '`' -> {
                val end = text.indexOf('`', index + 1)
                if (end > index + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = inlineCodeBg,
                            color = inlineCodeFg
                        )
                    ) {
                        append(" ${text.substring(index + 1, end)} ")
                    }
                    index = end + 1
                } else {
                    append('`')
                    index += 1
                }
            }
            text[index] == '*' && (index + 1 >= text.length || text[index + 1] != '*') -> {
                val end = text.indexOf('*', index + 1)
                if (end > index + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(text.substring(index + 1, end))
                    }
                    index = end + 1
                } else {
                    append('*')
                    index += 1
                }
            }
            else -> {
                append(text[index])
                index += 1
            }
        }
    }
}
