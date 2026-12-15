package com.dhandrishti.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dhandrishti.app.ui.theme.Ink
import com.dhandrishti.app.ui.theme.Muted
import com.dhandrishti.app.ui.theme.Paper
import com.dhandrishti.core.model.CaptureSource

val CardShape = RoundedCornerShape(20.dp)
val PillShape = RoundedCornerShape(50)

@Composable
fun PlaceholderScreen(title: String, note: String = "") {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(note, style = MaterialTheme.typography.bodyLarge)
    }
}

/** White card with a thin dark outline; pass [container] = Ink for a black "hero" card. */
@Composable
fun SectionCard(modifier: Modifier = Modifier, container: Color = Paper, content: @Composable () -> Unit) {
    Card(
        modifier.fillMaxWidth(), shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = container, contentColor = if (container == Paper) Ink else Paper),
        border = if (container == Paper) BorderStroke(1.dp, Ink.copy(alpha = 0.85f)) else null,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

/** Black pill button. [color] overrides the fill; text turns black on light fills. */
@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color? = null, onClick: () -> Unit) {
    val fill = color ?: Ink
    val onFill = if (fill == Paper) Ink else Paper
    Button(
        onClick, modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled, shape = PillShape,
        colors = ButtonDefaults.buttonColors(containerColor = fill, contentColor = onFill),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

@Composable
fun BigOutlinedButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, light: Boolean = false, onClick: () -> Unit) {
    val c = if (light) Paper else Ink
    OutlinedButton(
        onClick, modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled, shape = PillShape,
        border = BorderStroke(1.dp, c), colors = ButtonDefaults.outlinedButtonColors(contentColor = c),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.background(color, PillShape).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { Text(text, color = Color.White, style = MaterialTheme.typography.labelMedium) }
}

/** Small spaced capitals between sections, e.g. "TODAY". */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), modifier.fillMaxWidth().padding(top = 10.dp),
        style = MaterialTheme.typography.labelSmall, color = Muted, textAlign = TextAlign.Center,
    )
}

/** Outlined row with a big icon on the right, like a menu entry. */
@Composable
fun ListTile(title: String, icon: ImageVector, modifier: Modifier = Modifier, subtitle: String? = null, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(CardShape).border(1.dp, Ink.copy(alpha = 0.85f), CardShape).background(Paper)
            .clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Muted) }
        }
        Icon(icon, null, Modifier.size(34.dp), tint = Ink)
    }
}

fun sourceIcon(source: CaptureSource): ImageVector = when (source) {
    CaptureSource.AUTO -> Icons.Filled.AutoAwesome
    CaptureSource.VOICE_CONFIRMED -> Icons.Filled.Mic
    CaptureSource.MANUAL -> Icons.Filled.EditNote
    CaptureSource.DEMO -> Icons.Filled.Movie
}

@Composable
fun SourceIcon(source: CaptureSource) = Icon(sourceIcon(source), contentDescription = source.name)

@Composable
fun KeyValue(key: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(key, style = MaterialTheme.typography.bodySmall, color = Muted)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}
