package gr.orthodox.synaxarion.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isUnspecified
import java.text.BreakIterator

/**
 * A paragraph whose first letter is a large colored initial spanning [capLines] lines, with the
 * text wrapping beside it (illuminated-manuscript style). Compose has no built-in drop cap, so the
 * text is measured at the narrower width, the lines that fit beside the initial are shown next to
 * it, and the rest continues below at full width.
 */
@Composable
fun DropCapParagraph(
    text: String,
    style: TextStyle,
    capColor: Color,
    modifier: Modifier = Modifier,
    capLines: Int = 2,
) {
    if (text.isBlank()) return
    // First user-perceived character (a letter plus any combining accents).
    val capEnd = remember(text) { BreakIterator.getCharacterInstance().apply { setText(text) }.next() }
    val cap = text.substring(0, capEnd)
    val rest = text.substring(capEnd)

    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val capGap = 8.dp

    BoxWithConstraints(modifier) {
        val lineHeightPx = with(density) {
            if (style.lineHeight.isUnspecified) style.fontSize.toPx() * 1.4f else style.lineHeight.toPx()
        }
        val capStyle = style.copy(
            color = capColor,
            fontWeight = FontWeight.Medium,
            fontSize = with(density) { (lineHeightPx * capLines * 0.9f).toSp() },
            lineHeight = with(density) { (lineHeightPx * capLines).toSp() },
        )
        val capWidthPx = measurer.measure(cap, capStyle).size.width + with(density) { capGap.roundToPx() }
        val besideWidthPx = (constraints.maxWidth - capWidthPx).coerceAtLeast(1)
        val beside = measurer.measure(rest, style, constraints = Constraints(maxWidth = besideWidthPx))
        val linesBeside = minOf(capLines, beside.lineCount)
        val splitAt = beside.getLineEnd(linesBeside - 1)

        Column {
            Row {
                Text(cap, style = capStyle, modifier = Modifier.padding(end = capGap))
                Text(rest.substring(0, splitAt).trimEnd(), style = style)
            }
            val remainder = rest.substring(splitAt).trimStart()
            if (remainder.isNotEmpty()) Text(remainder, style = style)
        }
    }
}
