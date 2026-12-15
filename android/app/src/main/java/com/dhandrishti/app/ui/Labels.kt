package com.dhandrishti.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.dhandrishti.app.R
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.PaymentMode

@Composable
fun modeLabel(mode: PaymentMode): String = stringResource(
    when (mode) {
        PaymentMode.CASH -> R.string.mode_cash
        PaymentMode.UPI -> R.string.mode_upi
        PaymentMode.UDHAAR -> R.string.mode_udhaar
        PaymentMode.MIXED -> R.string.mode_mixed
        PaymentMode.UNKNOWN -> R.string.mode_unknown
    },
)

@Composable
fun typeLabel(type: EntryType): String = stringResource(
    when (type) {
        EntryType.SALE -> R.string.type_sale
        EntryType.UDHAAR_GIVEN -> R.string.type_udhaar_given
        EntryType.UDHAAR_REPAID -> R.string.type_udhaar_repaid
        EntryType.STOCK_PURCHASE -> R.string.type_stock
        EntryType.CORRECTION -> R.string.type_correction
        EntryType.DAY_OPEN -> R.string.type_day_open
        EntryType.DAY_CLOSE -> R.string.type_day_close
        EntryType.KEY_INIT -> R.string.type_key_init
    },
)
