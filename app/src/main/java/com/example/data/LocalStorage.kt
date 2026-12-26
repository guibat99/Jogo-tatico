package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.torreDataStore: DataStore<Preferences> by preferencesDataStore(name = "torre_tatica_prefs")

class LocalStorage(private val context: Context) {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val hudListType = Types.newParameterizedType(List::class.java, HudControlLayout::class.java)
    private val hudListAdapter = moshi.adapter<List<HudControlLayout>>(hudListType)

    private object Keys {
        val SENS_GENERAL = intPreferencesKey("sens_general")
        val SENS_RED_DOT = intPreferencesKey("sens_red_dot")
        val SENS_2X = intPreferencesKey("sens_2x")
        val SENS_4X = intPreferencesKey("sens_4x")
        val SENS_AWM = intPreferencesKey("sens_awm")
        val SENS_CAPA_DRAG = intPreferencesKey("sens_capa_drag")
        val FIRE_BTN_SIZE = intPreferencesKey("fire_btn_size")
        val AIM_MODE = stringPreferencesKey("aim_mode")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")

        val HUD_LAYOUT_JSON = stringPreferencesKey("hud_layout_json")

        val STAT_MATCHES = intPreferencesKey("stat_matches")
        val STAT_WINS = intPreferencesKey("stat_wins")
        val STAT_KILLS = intPreferencesKey("stat_kills")
        val STAT_HEADSHOTS = intPreferencesKey("stat_headshots")
        val STAT_DAMAGE = intPreferencesKey("stat_damage")
        val STAT_ROUNDS_WON = intPreferencesKey("stat_rounds_won")

        val CHAR_MODEL_MODE = stringPreferencesKey("char_model_mode")
        val CHAR_GLB_NAME = stringPreferencesKey("char_glb_name")
        val CHAR_GLB_YAW = floatPreferencesKey("char_glb_yaw")
        val CHAR_GLB_SCALE = floatPreferencesKey("char_glb_scale")
        val CHAR_GLB_SCOPE = stringPreferencesKey("char_glb_scope")
    }

    val sensitivityFlow: Flow<SensitivitySettings> = context.torreDataStore.data.map { p ->
        val modeName = p[Keys.AIM_MODE] ?: AimMode.DEFAULT.name
        val mode = runCatching { AimMode.valueOf(modeName) }.getOrDefault(AimMode.DEFAULT)
        SensitivitySettings(
            general = p[Keys.SENS_GENERAL] ?: 92,
            redDot = p[Keys.SENS_RED_DOT] ?: 105,
            scope2x = p[Keys.SENS_2X] ?: 88,
            scope4x = p[Keys.SENS_4X] ?: 72,
            scopeAwm = p[Keys.SENS_AWM] ?: 48,
            capaDragBoost = p[Keys.SENS_CAPA_DRAG] ?: 115,
            fireButtonSize = p[Keys.FIRE_BTN_SIZE] ?: 55,
            aimMode = mode,
            sfxEnabled = p[Keys.SFX_ENABLED] ?: true,
            vibrationEnabled = p[Keys.VIBRATION_ENABLED] ?: true
        )
    }

    val hudLayoutsFlow: Flow<Map<HudControlId, HudControlLayout>> = context.torreDataStore.data.map { p ->
        val defaults = defaultHudLayouts().toMutableMap()
        val raw = p[Keys.HUD_LAYOUT_JSON]
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { hudListAdapter.fromJson(raw) }.getOrNull().orEmpty()
            parsed.forEach { item ->
                val id = runCatching { HudControlId.valueOf(item.id) }.getOrNull()
                if (id != null) {
                    defaults[id] = item.copy(
                        x = item.x.coerceIn(0.05f, 0.95f),
                        y = item.y.coerceIn(0.14f, 0.93f),
                        scale = item.scale.coerceIn(0.55f, 1.75f),
                        alpha = item.alpha.coerceIn(0.2f, 1.0f)
                    )
                }
            }
        }
        defaults
    }

    val statsFlow: Flow<PlayerStats> = context.torreDataStore.data.map { p ->
        PlayerStats(
            matchesPlayed = p[Keys.STAT_MATCHES] ?: 0,
            matchesWon = p[Keys.STAT_WINS] ?: 0,
            totalKills = p[Keys.STAT_KILLS] ?: 0,
            totalHeadshots = p[Keys.STAT_HEADSHOTS] ?: 0,
            totalDamage = p[Keys.STAT_DAMAGE] ?: 0,
            roundsWon = p[Keys.STAT_ROUNDS_WON] ?: 0
        )
    }

    val characterModelFlow: Flow<CharacterModelSettings> = context.torreDataStore.data.map { p ->
        val mode = runCatching {
            CharacterModelMode.valueOf(p[Keys.CHAR_MODEL_MODE] ?: CharacterModelMode.PROCEDURAL.name)
        }.getOrDefault(CharacterModelMode.PROCEDURAL)
        val scope = runCatching {
            GlbTargetScope.valueOf(p[Keys.CHAR_GLB_SCOPE] ?: GlbTargetScope.PLAYER_ONLY.name)
        }.getOrDefault(GlbTargetScope.PLAYER_ONLY)
        CharacterModelSettings(
            mode = mode,
            glbFileName = p[Keys.CHAR_GLB_NAME] ?: "",
            glbYawOffsetDeg = p[Keys.CHAR_GLB_YAW] ?: 180f,
            glbScaleMultiplier = (p[Keys.CHAR_GLB_SCALE] ?: 1.0f).coerceIn(0.65f, 1.45f),
            targetScope = scope
        )
    }

    suspend fun saveSensitivity(settings: SensitivitySettings) {
        context.torreDataStore.edit { p ->
            p[Keys.SENS_GENERAL] = settings.general.coerceIn(1, 200)
            p[Keys.SENS_RED_DOT] = settings.redDot.coerceIn(1, 200)
            p[Keys.SENS_2X] = settings.scope2x.coerceIn(1, 200)
            p[Keys.SENS_4X] = settings.scope4x.coerceIn(1, 200)
            p[Keys.SENS_AWM] = settings.scopeAwm.coerceIn(1, 200)
            p[Keys.SENS_CAPA_DRAG] = settings.capaDragBoost.coerceIn(1, 200)
            p[Keys.FIRE_BTN_SIZE] = settings.fireButtonSize.coerceIn(25, 100)
            p[Keys.AIM_MODE] = settings.aimMode.name
            p[Keys.SFX_ENABLED] = settings.sfxEnabled
            p[Keys.VIBRATION_ENABLED] = settings.vibrationEnabled
        }
    }

    suspend fun saveHudLayouts(layouts: Map<HudControlId, HudControlLayout>) {
        val json = hudListAdapter.toJson(layouts.values.toList())
        context.torreDataStore.edit { p ->
            p[Keys.HUD_LAYOUT_JSON] = json
        }
    }

    suspend fun resetHudLayouts() {
        context.torreDataStore.edit { p ->
            p.remove(Keys.HUD_LAYOUT_JSON)
        }
    }

    suspend fun recordMatchResult(
        won: Boolean,
        kills: Int,
        headshots: Int,
        damage: Int,
        roundsWon: Int
    ) {
        context.torreDataStore.edit { p ->
            p[Keys.STAT_MATCHES] = (p[Keys.STAT_MATCHES] ?: 0) + 1
            if (won) p[Keys.STAT_WINS] = (p[Keys.STAT_WINS] ?: 0) + 1
            p[Keys.STAT_KILLS] = (p[Keys.STAT_KILLS] ?: 0) + kills
            p[Keys.STAT_HEADSHOTS] = (p[Keys.STAT_HEADSHOTS] ?: 0) + headshots
            p[Keys.STAT_DAMAGE] = (p[Keys.STAT_DAMAGE] ?: 0) + damage
            p[Keys.STAT_ROUNDS_WON] = (p[Keys.STAT_ROUNDS_WON] ?: 0) + roundsWon
        }
    }

    suspend fun saveCharacterModel(settings: CharacterModelSettings) {
        context.torreDataStore.edit { p ->
            p[Keys.CHAR_MODEL_MODE] = settings.mode.name
            p[Keys.CHAR_GLB_NAME] = settings.glbFileName
            p[Keys.CHAR_GLB_YAW] = settings.glbYawOffsetDeg
            p[Keys.CHAR_GLB_SCALE] = settings.glbScaleMultiplier.coerceIn(0.65f, 1.45f)
            p[Keys.CHAR_GLB_SCOPE] = settings.targetScope.name
        }
    }
}
