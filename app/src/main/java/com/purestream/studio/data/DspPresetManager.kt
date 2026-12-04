package com.purestream.studio.data

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.purestream.studio.audio.DspSettings
import java.util.UUID

data class DspPreset(
    val id: String,
    val name: String,
    val eqBandsDb: List<Float>,
    val subBassBoostDb: Float,
    val virtualizerStrength: Float,
    val noiseGateDb: Float,
    val loudnessGainDb: Float,
    val isCustom: Boolean = false
) {
    fun toDspSettings(isBypassed: Boolean = false): DspSettings = DspSettings(
        isBypassed = isBypassed,
        eqBandsDb = List(10) { idx ->
            eqBandsDb.getOrElse(idx) { 0f }.coerceIn(-15f, 15f)
        },
        subBassBoostDb = subBassBoostDb.coerceIn(0f, 15f),
        virtualizerStrength = virtualizerStrength.coerceIn(0f, 1f),
        noiseGateDb = noiseGateDb.coerceIn(-80f, -20f),
        loudnessGainDb = loudnessGainDb.coerceIn(0f, 8f)
    )
}

data class PersistedDspSession(
    val activePresetId: String? = "preset_flat_studio",
    val isBypassed: Boolean = false,
    val eqBandsDb: List<Float> = List(10) { 0f },
    val subBassBoostDb: Float = 0f,
    val virtualizerStrength: Float = 0f,
    val noiseGateDb: Float = -65f,
    val loudnessGainDb: Float = 0f,
    val sampleRateHz: Int = 96_000
) {
    fun toDspSettings(): DspSettings = DspSettings(
        isBypassed = isBypassed,
        eqBandsDb = List(10) { idx ->
            eqBandsDb.getOrElse(idx) { 0f }.coerceIn(-15f, 15f)
        },
        subBassBoostDb = subBassBoostDb.coerceIn(0f, 15f),
        virtualizerStrength = virtualizerStrength.coerceIn(0f, 1f),
        noiseGateDb = noiseGateDb.coerceIn(-80f, -20f),
        loudnessGainDb = loudnessGainDb.coerceIn(0f, 8f)
    )
}

/**
 * Persists built-in & user-created custom DSP presets as well as the last active DSP state
 * using SharedPreferences and Gson so studio settings survive app restarts.
 */
class DspPresetManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
    private val gson = Gson()

    fun getAllPresets(): List<DspPreset> {
        return builtInPresets() + getCustomPresets()
    }

    fun getCustomPresets(): List<DspPreset> {
        val raw = prefs.getString(KEY_CUSTOM_PRESETS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<DspPreset>>() {}.type
            gson.fromJson<List<DspPreset>>(raw, type).orEmpty()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveCustomPreset(name: String, settings: DspSettings): DspPreset {
        val trimmed = name.trim().ifEmpty { "Custom Studio" }
        val existing = getCustomPresets().toMutableList()
        val newPreset = DspPreset(
            id = "custom_${UUID.randomUUID()}",
            name = trimmed,
            eqBandsDb = settings.eqBandsDb.take(10),
            subBassBoostDb = settings.subBassBoostDb,
            virtualizerStrength = settings.virtualizerStrength,
            noiseGateDb = settings.noiseGateDb,
            loudnessGainDb = settings.loudnessGainDb,
            isCustom = true
        )
        // Replace if a custom preset with the exact same name (case-insensitive) exists
        val idx = existing.indexOfFirst { it.name.equals(trimmed, ignoreCase = true) }
        if (idx >= 0) {
            existing[idx] = newPreset.copy(id = existing[idx].id)
        } else {
            existing.add(newPreset)
        }
        prefs.edit().putString(KEY_CUSTOM_PRESETS, gson.toJson(existing)).apply()
        return if (idx >= 0) existing[idx] else newPreset
    }

    fun deleteCustomPreset(presetId: String): List<DspPreset> {
        val updated = getCustomPresets().filterNot { it.id == presetId }
        prefs.edit().putString(KEY_CUSTOM_PRESETS, gson.toJson(updated)).apply()
        return builtInPresets() + updated
    }

    fun saveLastActiveProfile(
        settings: DspSettings,
        activePresetId: String?,
        sampleRateHz: Int
    ) {
        val session = PersistedDspSession(
            activePresetId = activePresetId,
            isBypassed = settings.isBypassed,
            eqBandsDb = settings.eqBandsDb,
            subBassBoostDb = settings.subBassBoostDb,
            virtualizerStrength = settings.virtualizerStrength,
            noiseGateDb = settings.noiseGateDb,
            loudnessGainDb = settings.loudnessGainDb,
            sampleRateHz = sampleRateHz
        )
        prefs.edit().putString(KEY_LAST_ACTIVE_PROFILE, gson.toJson(session)).apply()
    }

    fun getLastActiveProfile(): PersistedDspSession {
        val raw = prefs.getString(KEY_LAST_ACTIVE_PROFILE, null) ?: return PersistedDspSession()
        return try {
            gson.fromJson(raw, PersistedDspSession::class.java) ?: PersistedDspSession()
        } catch (_: Throwable) {
            PersistedDspSession()
        }
    }

    companion object {
        private const val PREFS_NAME = "purestream_dsp_studio_prefs"
        private const val KEY_CUSTOM_PRESETS = "purestream_custom_presets"
        private const val KEY_LAST_ACTIVE_PROFILE = "purestream_last_dsp"

        fun builtInPresets(): List<DspPreset> = listOf(
            DspPreset(
                id = "preset_flat_studio",
                name = "Flat Studio",
                eqBandsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
                subBassBoostDb = 0f,
                virtualizerStrength = 0f,
                noiseGateDb = -75f,
                loudnessGainDb = 0f,
                isCustom = false
            ),
            DspPreset(
                id = "preset_deep_sub_bass",
                name = "Deep Sub-Bass",
                eqBandsDb = listOf(5.0f, 4.0f, 2.0f, 0f, -0.5f, 0.5f, 1.5f, 2.0f, 2.0f, 1.5f),
                subBassBoostDb = 11.25f,
                virtualizerStrength = 0.25f,
                noiseGateDb = -65f,
                loudnessGainDb = 2.0f,
                isCustom = false
            ),
            DspPreset(
                id = "preset_vocal_crystal",
                name = "Vocal Crystal",
                eqBandsDb = listOf(-3.0f, -1.5f, 0f, 2.0f, 3.0f, 3.5f, 5.0f, 4.5f, 2.5f, 2.0f),
                subBassBoostDb = 1.5f,
                virtualizerStrength = 0.20f,
                noiseGateDb = -52f,
                loudnessGainDb = 4.0f,
                isCustom = false
            ),
            DspPreset(
                id = "preset_cinema_3d",
                name = "Cinema 3D",
                eqBandsDb = listOf(3.5f, 2.5f, 1.5f, 0f, -0.5f, 1.5f, 3.0f, 3.5f, 3.0f, 2.5f),
                subBassBoostDb = 9.0f,
                virtualizerStrength = 0.85f,
                noiseGateDb = -62f,
                loudnessGainDb = 2.5f,
                isCustom = false
            )
        )
    }
}
