package com.dhandrishti.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dhandrishti.app.R
import com.dhandrishti.app.capture.CaptureCoordinator
import com.dhandrishti.app.data.db.UnmatchedEntity
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.theme.Amber
import com.dhandrishti.core.fusion.FusionEngine
import com.dhandrishti.core.fusion.NoteSeen
import com.dhandrishti.core.fusion.Resolution
import com.dhandrishti.core.fusion.ScaleStable
import com.dhandrishti.core.fusion.Signal
import com.dhandrishti.core.fusion.SpeechAmount
import com.dhandrishti.core.fusion.UpiCredit
import com.dhandrishti.core.util.Money
import kotlinx.serialization.builtins.ListSerializer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** One row of the "Check these" list: a capture window the app could not turn into a confident entry. */
data class UnmatchedUi(val id: Long, val tsMs: Long, val reason: String, val summary: String, val hintPaise: Long?)

object UnmatchedMapper {
    fun map(e: UnmatchedEntity): UnmatchedUi {
        val signals = runCatching {
            CaptureCoordinator.signalJson.decodeFromString(ListSerializer(Signal.serializer()), e.signalsJson)
        }.getOrDefault(emptyList())
        return UnmatchedUi(e.id, e.tsMs, e.reason, summary(signals), hint(signals))
    }

    /** What was seen and heard, without names or transcripts. */
    fun summary(signals: List<Signal>): String = buildList {
        signals.filterIsInstance<UpiCredit>().forEach { add("UPI ${Money.format(it.paise)}") }
        signals.filterIsInstance<NoteSeen>().distinctBy { it.trackId }.forEach { add("note ₹${it.denom}") }
        signals.filterIsInstance<SpeechAmount>().lastOrNull()?.let { add("heard ${Money.format(it.paise)}") }
        signals.filterIsInstance<ScaleStable>().lastOrNull()?.let { add("${it.grams} g") }
    }.joinToString(" · ").ifEmpty { "—" }

    /** Best guess to prefill the keypad: the deterministic rules' amount, if any. */
    fun hint(signals: List<Signal>): Long? =
        (FusionEngine.resolve(signals) as? Resolution.Resolved)?.draft?.amountPaise?.takeIf { it > 0 }
}

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun CheckTheseCard(items: List<UnmatchedUi>, onConvert: (UnmatchedUi) -> Unit, onDismiss: (UnmatchedUi) -> Unit) {
    if (items.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.check_these, items.size), style = MaterialTheme.typography.titleMedium, color = Amber)
            Text(stringResource(R.string.check_these_help), style = MaterialTheme.typography.bodySmall)
            (if (expanded) items else items.take(3)).forEach { u ->
                Column {
                    Text(
                        "${timeFmt.format(Instant.ofEpochMilli(u.tsMs).atZone(ZoneId.systemDefault()))}  ${u.summary}",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(u.reason, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton({ onConvert(u) }) { Text(stringResource(R.string.add_as_entry)) }
                        TextButton({ onDismiss(u) }) { Text(stringResource(R.string.not_a_sale)) }
                    }
                }
            }
            if (items.size > 3 && !expanded) TextButton({ expanded = true }) { Text(stringResource(R.string.show_all)) }
        }
    }
}
