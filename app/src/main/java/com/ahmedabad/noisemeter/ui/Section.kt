package com.ahmedabad.noisemeter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.ui.theme.ReadingMedium
import com.ahmedabad.noisemeter.ui.theme.appColors

/** A flat surface band between 1 dp dividers on the grey background. No shadow, no card. */
@Composable
fun Section(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = appColors.divider)
        Column(
            Modifier
                .fillMaxWidth()
                .background(appColors.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (title != null) SectionTitle(title)
            content()
        }
        HorizontalDivider(thickness = 1.dp, color = appColors.divider)
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = appColors.secondaryText)
}

/** A label on the left and a reading on the right, in the mono font. Wraps instead of cutting text off. */
@Composable
fun ReadingRow(label: String, value: String, valueColor: Color = Color.Unspecified, style: TextStyle = ReadingMedium) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = style, color = valueColor, textAlign = TextAlign.End)
    }
}

/** A label and plain text value; the value may be long and wraps. */
@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(0.45f), style = MaterialTheme.typography.bodyMedium, color = appColors.secondaryText)
        Text(value, Modifier.weight(0.55f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End)
    }
}

/** Says plainly that a feature is not built yet, or that there is nothing to show. Never a made-up number. */
@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = appColors.secondaryText)
    }
}

/** A warning band: over-limit colours, an icon and text, never colour alone. */
@Composable
fun WarningBand(text: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .background(appColors.overLimitBackground)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = appColors.overLimit)
        Box(Modifier.width(12.dp))
        Text(text, color = appColors.overLimit, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

/** A coloured strip with the class name printed on it. */
@Composable
fun LevelClassTag(levelClass: LevelClass, modifier: Modifier = Modifier) {
    Box(modifier.background(levelClass.color, MaterialTheme.shapes.small).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Text(
            androidx.compose.ui.res.stringResource(levelClass.label),
            color = levelClass.onColor,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
