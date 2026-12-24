package com.example.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

private val ASTERISK_SEGMENT_REGEX = Regex("\\*([^*]+)\\*")

@Composable
fun FormattedRoleplayText(
    text: String,
    dialogueColor: Color,
    actionColor: Color,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    modifier: Modifier = Modifier,
) {
    val annotated: AnnotatedString = remember(text, dialogueColor, actionColor) {
        buildAnnotatedString {
            var lastIndex = 0
            ASTERISK_SEGMENT_REGEX.findAll(text).forEach { match ->
                if (match.range.first > lastIndex) {
                    withStyle(SpanStyle(color = dialogueColor)) {
                        append(text.substring(lastIndex, match.range.first))
                    }
                }
                withStyle(
                    SpanStyle(
                        color = actionColor,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Medium,
                    )
                ) {
                    append(match.groupValues[1])
                }
                lastIndex = match.range.last + 1
            }
            if (lastIndex < text.length) {
                withStyle(SpanStyle(color = dialogueColor)) {
                    append(text.substring(lastIndex))
                }
            }
        }
    }

    Text(
        text = annotated,
        style = style,
        modifier = modifier,
    )
}
