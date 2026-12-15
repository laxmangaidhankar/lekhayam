package com.dhandrishti.app.data

import com.dhandrishti.app.BuildConfig
import com.dhandrishti.app.security.KeystoreSigner
import com.dhandrishti.core.passport.Device
import com.dhandrishti.core.passport.PassportBuilder
import com.dhandrishti.core.passport.PassportSigning
import com.dhandrishti.core.passport.QrCodec
import com.dhandrishti.core.passport.Vendor
import com.dhandrishti.core.passport.Passport
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class IssuedPassport(val passport: Passport, val qrText: String)

/** Builds, signs and encodes the credit passport (spec §11). */
@Singleton
class PassportService @Inject constructor(
    private val trust: TrustService,
    private val signer: KeystoreSigner,
    private val settings: SettingsRepository,
) {
    suspend fun issue(from: LocalDate, to: LocalDate, challenge: String? = null): IssuedPassport {
        val ev = trust.evaluate(from, to)
        val s = settings.current()
        val p = PassportBuilder.build(
            view = ev.view, from = from, to = to,
            vendor = Vendor(alias = s.alias.ifBlank { "Vendor" }, city = s.city.ifBlank { "—" }),
            chain = ev.chain, trust = ev.trust,
            device = Device(signer.fingerprint, signer.securityLevel().name, BuildConfig.VERSION_NAME),
            nowMs = System.currentTimeMillis(), pid = UUID.randomUUID().toString(), challenge = challenge,
        )
        return IssuedPassport(p, QrCodec.encode(PassportSigning.sign(p, signer)))
    }
}
