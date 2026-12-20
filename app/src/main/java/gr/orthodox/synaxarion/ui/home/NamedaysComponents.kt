package gr.orthodox.synaxarion.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import gr.orthodox.synaxarion.R
import gr.orthodox.synaxarion.data.namedays.DayNamedays
import gr.orthodox.synaxarion.ui.components.ChipShape

/** "Γιορτάζουν: …" with the main names; the full list opens in a sheet (decision 68). */
@Composable
fun NamedaysChip(namedays: DayNamedays, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = ChipShape,
    ) {
        Text(
            text = namedaysLine(namedays),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun namedaysLine(namedays: DayNamedays): String {
    val parts = buildList {
        if (namedays.allSaints) add(stringResource(R.string.namedays_all_saints))
        addAll(namedays.mainNames)
    }
    return stringResource(R.string.namedays_prefix, parts.joinToString(", "))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NamedaysSheet(namedays: DayNamedays, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.namedays_title),
                style = MaterialTheme.typography.titleLarge,
                fontFamily = FontFamily.Serif,
                color = MaterialTheme.colorScheme.primary,
            )
            if (namedays.allSaints) {
                Text(stringResource(R.string.namedays_all_saints), style = MaterialTheme.typography.titleMedium)
            }
            namedays.groups.forEach { names ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(names.first(), style = MaterialTheme.typography.titleMedium)
                    if (names.size > 1) {
                        Text(
                            names.drop(1).joinToString(", "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
