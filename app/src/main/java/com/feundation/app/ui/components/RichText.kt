package com.feundation.app.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em

/**
 * Tiny markup used by the study content:
 *  - `x_1`, `V_{th}`  → subscript
 *  - `x^2`, `e^{−at}` → superscript
 *  - `**bold**`
 * A single-character sub/superscript must be a letter or digit; otherwise the symbol is literal.
 */
fun parseRich(text: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    var bold = false
    val sub = SpanStyle(baselineShift = BaselineShift.Subscript, fontSize = 0.72.em)
    val sup = SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = 0.72.em)
    fun emit(s: String, style: SpanStyle?) {
        when {
            style != null && bold -> withStyle(style.merge(SpanStyle(fontWeight = FontWeight.SemiBold))) { append(s) }
            style != null -> withStyle(style) { append(s) }
            bold -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(s) }
            else -> append(s)
        }
    }
    val plain = StringBuilder()
    fun flush() {
        if (plain.isNotEmpty()) {
            emit(plain.toString(), null)
            plain.clear()
        }
    }
    while (i < text.length) {
        val c = text[i]
        if (c == '*' && i + 1 < text.length && text[i + 1] == '*') {
            flush()
            bold = !bold
            i += 2
            continue
        }
        if ((c == '_' || c == '^') && i + 1 < text.length) {
            val style = if (c == '_') sub else sup
            val next = text[i + 1]
            if (next == '{') {
                val close = text.indexOf('}', i + 2)
                if (close > 0) {
                    flush()
                    emit(text.substring(i + 2, close), style)
                    i = close + 1
                    continue
                }
            } else if (next.isLetterOrDigit()) {
                flush()
                emit(next.toString(), style)
                i += 2
                continue
            }
        }
        plain.append(c)
        i++
    }
    flush()
}

/** Strip markup for search and plain-text contexts. */
fun plainText(text: String): String = parseRich(text).text

@Composable
fun RichText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
) {
    val annotated = remember(text) { parseRich(text) }
    Text(annotated, modifier = modifier, style = style, color = color, maxLines = maxLines)
}
