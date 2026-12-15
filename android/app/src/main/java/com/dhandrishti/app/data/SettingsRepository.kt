package com.dhandrishti.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dhandrishti.core.model.Lang
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.SecureRandom
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "settings")

/** Normalised (0..1) rectangle in the camera frame. Not money, so floats are fine. */
data class NormRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    companion object {
        val DEFAULT_SCALE = NormRect(0.30f, 0.05f, 0.70f, 0.30f)
        val DEFAULT_COUNTER = NormRect(0.10f, 0.35f, 0.90f, 0.95f)
    }
}

data class Settings(
    val onboarded: Boolean = false,
    val lang: Lang = Lang.MR,
    val alias: String = "",
    val city: String = "",
    val scaleUnitKg: Boolean = true,
    val asrLang: Lang = Lang.MR,
    val demoMode: Boolean = false,
    val perfHud: Boolean = false,
    val useSpeechForAi: Boolean = true,
    val scaleRoi: NormRect = NormRect.DEFAULT_SCALE,
    val counterRoi: NormRect = NormRect.DEFAULT_COUNTER,
    val motionThreshold: Int = 12,
    val attestationSynced: Boolean = false,
    val sevenSegReader: Boolean = false,
    val upiPackagesCsv: String = "",
    /** Set after the vendor saved the camera boxes in "Set up the camera". */
    val cameraReady: Boolean = false,
)

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private object K {
        val onboarded = booleanPreferencesKey("onboarded")
        val lang = stringPreferencesKey("lang")
        val alias = stringPreferencesKey("alias")
        val city = stringPreferencesKey("city")
        val scaleUnitKg = booleanPreferencesKey("scale_unit_kg")
        val asrLang = stringPreferencesKey("asr_lang")
        val demoMode = booleanPreferencesKey("demo_mode")
        val perfHud = booleanPreferencesKey("perf_hud")
        val useSpeechForAi = booleanPreferencesKey("use_speech_for_ai")
        val scaleRoi = stringPreferencesKey("scale_roi")
        val counterRoi = stringPreferencesKey("counter_roi")
        val motionThreshold = intPreferencesKey("motion_threshold")
        val attestationSynced = booleanPreferencesKey("attestation_synced")
        val sevenSeg = booleanPreferencesKey("seven_seg")
        val upiPackages = stringPreferencesKey("upi_packages")
        val cameraReady = booleanPreferencesKey("camera_ready")
        val deviceSalt = stringPreferencesKey("device_salt")
        val attChallenge = stringPreferencesKey("attestation_challenge")
        val bootId = stringPreferencesKey("boot_id")
        val bootCount = intPreferencesKey("boot_count_seen")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { it.toSettings() }

    suspend fun current(): Settings = settings.first()

    private fun Preferences.toSettings() = Settings(
        onboarded = this[K.onboarded] ?: false,
        lang = this[K.lang]?.let { runCatching { Lang.valueOf(it) }.getOrNull() } ?: Lang.MR,
        alias = this[K.alias] ?: "",
        city = this[K.city] ?: "",
        scaleUnitKg = this[K.scaleUnitKg] ?: true,
        asrLang = this[K.asrLang]?.let { runCatching { Lang.valueOf(it) }.getOrNull() } ?: Lang.MR,
        demoMode = this[K.demoMode] ?: false,
        perfHud = this[K.perfHud] ?: false,
        useSpeechForAi = this[K.useSpeechForAi] ?: true,
        scaleRoi = this[K.scaleRoi]?.toRect() ?: NormRect.DEFAULT_SCALE,
        counterRoi = this[K.counterRoi]?.toRect() ?: NormRect.DEFAULT_COUNTER,
        motionThreshold = this[K.motionThreshold] ?: 12,
        attestationSynced = this[K.attestationSynced] ?: false,
        sevenSegReader = this[K.sevenSeg] ?: false,
        upiPackagesCsv = this[K.upiPackages] ?: "",
        cameraReady = this[K.cameraReady] ?: false,
    )

    private fun String.toRect(): NormRect? = split(',').mapNotNull { it.toFloatOrNull() }
        .takeIf { it.size == 4 }?.let { NormRect(it[0], it[1], it[2], it[3]) }

    private fun NormRect.encode() = "$left,$top,$right,$bottom"

    suspend fun update(transform: (Settings) -> Settings) {
        context.dataStore.edit { p ->
            val s = transform(p.toSettings())
            p[K.onboarded] = s.onboarded
            p[K.lang] = s.lang.name
            p[K.alias] = s.alias
            p[K.city] = s.city
            p[K.scaleUnitKg] = s.scaleUnitKg
            p[K.asrLang] = s.asrLang.name
            p[K.demoMode] = s.demoMode
            p[K.perfHud] = s.perfHud
            p[K.useSpeechForAi] = s.useSpeechForAi
            p[K.scaleRoi] = s.scaleRoi.encode()
            p[K.counterRoi] = s.counterRoi.encode()
            p[K.motionThreshold] = s.motionThreshold
            p[K.attestationSynced] = s.attestationSynced
            p[K.sevenSeg] = s.sevenSegReader
            p[K.upiPackages] = s.upiPackagesCsv
            p[K.cameraReady] = s.cameraReady
        }
    }

    /** 32 random bytes used as the HMAC key for serial and UPI-ref hashes. Never exported. */
    suspend fun deviceSalt(): ByteArray = getOrCreateRandom(K.deviceSalt)

    /** 32 random bytes used as the key-attestation challenge (spec §6.3). */
    suspend fun attestationChallenge(): ByteArray = getOrCreateRandom(K.attChallenge)

    private suspend fun getOrCreateRandom(key: Preferences.Key<String>): ByteArray {
        context.dataStore.data.first()[key]?.let { return Base64.getDecoder().decode(it) }
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        var stored: String? = null
        context.dataStore.edit { p ->
            stored = p[key] ?: Base64.getEncoder().encodeToString(bytes).also { p[key] = it }
        }
        return Base64.getDecoder().decode(stored!!)
    }

    /**
     * Stable id for the current boot (spec §5.2 bootId). Derived from Settings.Global.BOOT_COUNT
     * when readable, else a random id regenerated whenever the boot count changes.
     */
    suspend fun bootId(bootCount: Int): String {
        val p = context.dataStore.data.first()
        if (p[K.bootCount] == bootCount && p[K.bootId] != null) return p[K.bootId]!!
        val id = "b$bootCount-" + java.util.UUID.randomUUID().toString().take(8)
        context.dataStore.edit { it[K.bootCount] = bootCount; it[K.bootId] = id }
        return id
    }
}
