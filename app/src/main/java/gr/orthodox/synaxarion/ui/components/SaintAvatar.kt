package gr.orthodox.synaxarion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import gr.orthodox.synaxarion.APP_LOCALE
import gr.orthodox.synaxarion.data.icons.IconStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Provided by MainActivity so list items can resolve stored icons without threading them through every screen. */
val LocalIconStore = staticCompositionLocalOf<IconStore> { error("IconStore not provided") }

/**
 * Circular saint icon from the offline icon store. Without a stored icon it shows the title's
 * first letter in a tinted circle ([showMonogram]), or nothing.
 */
@Composable
fun SaintAvatar(
    title: String,
    iconUrl: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    showMonogram: Boolean = true,
) {
    val iconStore = LocalIconStore.current
    val iconsVersion by iconStore.version.collectAsStateWithLifecycle()
    val file by produceState<File?>(initialValue = null, iconUrl, iconsVersion) {
        value = withContext(Dispatchers.IO) { iconStore.storedFile(iconUrl) }
    }

    val shape = Modifier.size(size).clip(CircleShape)
    when {
        file != null -> AsyncImage(
            model = file,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.then(shape),
        )
        showMonogram -> Monogram(title, size, modifier.then(shape))
    }
}

@Composable
private fun Monogram(title: String, size: Dp, modifier: Modifier) {
    val letter = title.firstOrNull { it.isLetter() }?.uppercase(APP_LOCALE) ?: return
    val fontSize = with(LocalDensity.current) { (size * 0.5f).toSp() }
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            color = MaterialTheme.colorScheme.onPrimary,
            fontFamily = FontFamily.Serif,
            fontSize = fontSize,
        )
    }
}
