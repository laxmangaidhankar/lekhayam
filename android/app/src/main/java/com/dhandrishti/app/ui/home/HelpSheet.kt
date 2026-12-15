package com.dhandrishti.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dhandrishti.app.R
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.theme.Paper

private val steps = listOf(
    R.string.help_1_t to R.string.help_1_b,
    R.string.help_2_t to R.string.help_2_b,
    R.string.help_qty to R.string.help_qty_b,
    R.string.help_4_t to R.string.help_4_b,
    R.string.help_5_t to R.string.help_5_b,
    R.string.help_6_t to R.string.help_6_b,
)

/** Short how-to: what to say, undo, receipts. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Paper) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.help_title), style = MaterialTheme.typography.headlineMedium)
            steps.forEach { (t, b) ->
                SectionCard {
                    Text(stringResource(t), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(b), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(4.dp))
            BigButton(stringResource(R.string.close), onClick = onDismiss)
        }
    }
}
