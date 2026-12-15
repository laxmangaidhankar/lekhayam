package com.dhandrishti.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dhandrishti.app.R
import com.dhandrishti.app.ui.theme.Alarm
import com.dhandrishti.app.ui.theme.Hairline
import com.dhandrishti.app.ui.theme.Ink
import com.dhandrishti.app.ui.theme.Muted
import com.dhandrishti.app.ui.theme.Paper
import com.dhandrishti.core.util.Validate.Problem

@Composable
fun problemText(p: Problem?): String? = p?.let {
    stringResource(
        when (it) {
            Problem.REQUIRED -> R.string.err_required
            Problem.TOO_SHORT -> R.string.err_too_short
            Problem.TOO_LONG -> R.string.err_too_long
            Problem.BAD_CHARS -> R.string.err_bad_chars
            Problem.BAD_MOBILE -> R.string.err_bad_mobile
            Problem.PIN_LENGTH -> R.string.err_pin_length
            Problem.PIN_EASY -> R.string.err_pin_easy
            Problem.BAD_NUMBER -> R.string.err_bad_number
            Problem.TOO_SMALL -> R.string.err_too_small
            Problem.TOO_LARGE -> R.string.err_too_large
        },
    )
}

/**
 * Rounded outlined field. [error] is shown under the field (only pass it once the vendor has typed or tapped Next);
 * [hint] shows when there is no error.
 */
@Composable
fun AppTextField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    error: String? = null,
    hint: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    words: Boolean = false,
    singleLine: Boolean = true,
    prefix: String? = null,
    textStyle: TextStyle? = null,
) {
    OutlinedTextField(
        value, onChange, modifier,
        label = { Text(label) },
        isError = error != null,
        supportingText = (error ?: hint)?.let { { Text(it, color = if (error != null) Alarm else Muted) } },
        singleLine = singleLine,
        prefix = prefix?.let { { Text(it) } },
        textStyle = textStyle ?: MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard, imeAction = ImeAction.Next,
            capitalization = if (words) KeyboardCapitalization.Words else KeyboardCapitalization.None,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Ink, unfocusedBorderColor = Ink.copy(alpha = 0.35f),
            focusedLabelColor = Ink, focusedContainerColor = Paper, unfocusedContainerColor = Paper, cursorColor = Ink,
        ),
    )
}

/** Four boxes; a dot per digit typed. */
@Composable
fun PinBoxes(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, isError: Boolean = false) {
    BasicTextField(
        value, { v -> onChange(v.filter { it.isDigit() }.take(4)) }, modifier,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        decorationBox = { _ ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)) {
                repeat(4) { i ->
                    val active = i == value.length
                    val c = when { isError -> Alarm; active || i < value.length -> Ink; else -> Hairline }
                    Box(
                        Modifier.size(62.dp).clip(RoundedCornerShape(16.dp)).background(Paper)
                            .border(if (active) 2.dp else 1.dp, c, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) { if (i < value.length) Box(Modifier.size(14.dp).clip(CircleShape).background(Ink)) }
                }
            }
        },
    )
}
