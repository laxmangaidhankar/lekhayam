package com.dhandrishti.core.model

enum class EntryType { SALE, UDHAAR_GIVEN, UDHAAR_REPAID, STOCK_PURCHASE, CORRECTION, DAY_OPEN, DAY_CLOSE, KEY_INIT }
enum class PaymentMode { CASH, UPI, UDHAAR, MIXED, UNKNOWN }
enum class CaptureSource { AUTO, VOICE_CONFIRMED, MANUAL, DEMO }
enum class SecurityLevel { STRONGBOX, TEE, SOFTWARE }
enum class Lang { MR, HI, EN }
