package voice.features.settings.views

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import voice.features.settings.DeveloperInfoRow

/**
 * Why playback costs the battery it costs, shown above the app version. Developer only, so its
 * labels are not translated, like the rest of the developer menu.
 */
@Composable
fun DeveloperInfo(
  modifier: Modifier = Modifier,
  rows: List<DeveloperInfoRow>,
) {
  val color = LocalContentColor.current.copy(alpha = 0.7F)
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    rows.forEach { row ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text(
          modifier = Modifier.weight(1F),
          text = row.label,
          style = MaterialTheme.typography.bodySmall,
          fontFamily = FontFamily.Monospace,
          color = color,
        )
        Text(
          text = row.value,
          style = MaterialTheme.typography.bodySmall,
          fontFamily = FontFamily.Monospace,
          color = color,
        )
      }
    }
  }
}
