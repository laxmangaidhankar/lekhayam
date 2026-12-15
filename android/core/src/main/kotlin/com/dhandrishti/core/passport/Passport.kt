package com.dhandrishti.core.passport

import kotlinx.serialization.Serializable

/** Credit passport payload (spec §11.1). Integers only. Field names are part of the signed format. */
@Serializable
data class Passport(
    val v: Int = 1,
    val pid: String,
    val issuedAtMs: Long,
    val expiresAtMs: Long,
    val period: Period,
    val vendor: Vendor,
    val metrics: Metrics,
    val integrity: Integrity,
    val device: Device,
    val challenge: String? = null,
)

@Serializable data class Period(val fromDay: String, val toDay: String)

@Serializable data class Vendor(val alias: String, val category: String = "FRUIT_VEG_CART", val city: String)

@Serializable
data class Metrics(
    val activeDays: Int,
    val totalSalesPaise: Long,
    val avgDailySalesPaise: Long,
    val medianDailySalesPaise: Long,
    val p10DailySalesPaise: Long,
    val salesCount: Int,
    val cashShareBp: Int,
    val upiShareBp: Int,
    val stockPurchasesPaise: Long,
    val udhaarOutstandingPaise: Long,
    val udhaarRepaymentBp: Int,
)

@Serializable
data class Integrity(
    val chainValid: Boolean,
    val chainLength: Int,
    val chainHeadHash: String,
    val manualShareBp: Int,
    val flags: Map<String, Int>,
    val trustScore: Int,
    val band: String,
)

@Serializable data class Device(val keyFp: String, val securityLevel: String, val appVersion: String)
