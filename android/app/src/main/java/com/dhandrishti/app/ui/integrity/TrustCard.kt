package com.dhandrishti.app.ui.integrity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dhandrishti.app.R
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.passport.bandColor
import com.dhandrishti.core.plausibility.FlagCode
import com.dhandrishti.core.plausibility.TrustResult

@Composable
fun flagTitle(code: FlagCode): String = stringResource(
    when (code) {
        FlagCode.CHAIN_BROKEN -> R.string.flag_chain_broken
        FlagCode.REPLAYED_NOTE -> R.string.flag_replayed_note
        FlagCode.DUPLICATE_SCENE -> R.string.flag_duplicate_scene
        FlagCode.BURST -> R.string.flag_burst
        FlagCode.CLOCK_ROLLBACK -> R.string.flag_clock_rollback
        FlagCode.MANUAL_HEAVY -> R.string.flag_manual_heavy
        FlagCode.STOCK_MISMATCH -> R.string.flag_stock_mismatch
        FlagCode.PRE_LOAN_SPIKE -> R.string.flag_pre_loan_spike
        FlagCode.CASH_SHARE_SHIFT -> R.string.flag_cash_share_shift
        FlagCode.OFF_HOURS -> R.string.flag_off_hours
        FlagCode.LOW_HISTORY -> R.string.flag_low_history
    },
)

/** Trust score + flags, shown on Integrity (last 30 days) and on Passport (chosen period). */
@Composable
fun TrustCard(t: TrustResult, title: String) {
    SectionCard(container = bandColor(t.band)) {
        Text(title, color = Color.White)
        Text("${t.score} / 100 · ${t.band.name}", color = Color.White, style = MaterialTheme.typography.displayMedium)
    }
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.flags), style = MaterialTheme.typography.titleMedium)
            if (t.flags.isEmpty()) Text(stringResource(R.string.no_flags), style = MaterialTheme.typography.bodyMedium)
            t.flags.groupBy { it.code }.forEach { (code, list) ->
                val penalty = list.sumOf { it.penalty }.let { if (code == FlagCode.REPLAYED_NOTE) minOf(40, it) else if (code == FlagCode.BURST) minOf(20, it) else it }
                Text(flagTitle(code) + (if (list.size > 1) " ×${list.size}" else "") + (if (penalty > 0) "  (−$penalty)" else ""),
                    style = MaterialTheme.typography.titleSmall)
                list.take(3).forEach { Text(it.detail, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
