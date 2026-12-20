package gr.orthodox.synaxarion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import gr.orthodox.synaxarion.ui.theme.LocalFrameColor

/** Corner radius of the inner screen; the bars around it read as inverted corners (decision 72). */
val InnerScreenRadius = 24.dp

/** Colour of the top/bottom bars that frame the content. */
@Composable
fun frameColor(): Color = LocalFrameColor.current

/**
 * The content's rounded "screen" inside the frame (decision 72). Clips its content, so lists
 * scroll inside the rounded edge instead of under the bars. No shadow.
 */
@Composable
fun InnerScreen(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(InnerScreenRadius))
            .background(MaterialTheme.colorScheme.background),
        content = content,
    )
}

/** Shape shared by the Σήμερα chips: plain rounded corners (decision 72). */
val ChipShape = RoundedCornerShape(8.dp)
