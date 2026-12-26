package com.example.data

enum class AppScreen {
    LOBBY,
    PLAYING,
    HUD_EDITOR
}

enum class GameMode(val label: String) {
    CLASH_SQUAD("Contra-Squad 4x4"),
    TRAINING_CAPA("Treino de Capa")
}

enum class MatchPhase {
    BUY_PHASE,
    ACTIVE,
    ROUND_END,
    MATCH_OVER
}

enum class AimMode(val label: String, val description: String) {
    DEFAULT("Padrão", "Mira gruda no peito e permite puxar capa para cima."),
    PRECISION_SCOPE("Precisão na Mira", "Gruda sem mira aberta; livre ao abrir luneta."),
    FULL_CONTROL("Controle Total", "Sem assistência — 100% controle manual.")
}

enum class WeaponCategory(val label: String) {
    PISTOL("Pistola"),
    SMG("SMG"),
    SHOTGUN("Escopeta"),
    AR("Rifle"),
    SNIPER("Sniper")
}

enum class ScopeType(val label: String, val fov: Float) {
    NONE("Padrão", 62f),
    RED_DOT("Ponto Vermelho", 46f),
    SCOPE_2X("Mira 2x", 32f),
    SCOPE_4X("Mira 4x", 20f),
    SCOPE_AWM("Luneta AWM", 12f)
}

enum class Posture(val eyeHeight: Float, val headY: Float, val chestY: Float, val moveScale: Float) {
    STANDING(1.62f, 1.56f, 1.12f, 1.0f),
    CROUCHING(1.08f, 1.04f, 0.72f, 0.62f),
    PRONE(0.48f, 0.42f, 0.30f, 0.35f)
}

enum class Team {
    ALLY,
    ENEMY
}

enum class LifeState {
    ALIVE,
    KNOCKED,
    ELIMINATED
}

enum class HudControlId(
    val label: String,
    val defaultX: Float,
    val defaultY: Float,
    val defaultScale: Float,
    val defaultAlpha: Float,
    val baseSizeDp: Float
) {
    JOYSTICK("Joystick", 0.14f, 0.72f, 1.0f, 0.85f, 128f),
    FIRE("Atirar", 0.86f, 0.67f, 1.0f, 0.90f, 82f),
    AIM("Mira", 0.91f, 0.42f, 1.0f, 0.85f, 58f),
    JUMP("Pular", 0.93f, 0.82f, 0.95f, 0.85f, 54f),
    CROUCH("Agachar", 0.77f, 0.84f, 0.95f, 0.85f, 54f),
    PRONE("Deitar", 0.67f, 0.86f, 0.90f, 0.80f, 48f),
    RELOAD("Recarregar", 0.77f, 0.47f, 0.90f, 0.85f, 52f),
    GLOO("Gelo", 0.27f, 0.82f, 1.0f, 0.92f, 58f),
    GLOO_CROUCH("Gelo Ag.", 0.37f, 0.84f, 0.90f, 0.88f, 50f),
    GRENADE("Granada", 0.25f, 0.61f, 0.95f, 0.90f, 54f),
    MEDKIT("Kit", 0.08f, 0.45f, 0.90f, 0.88f, 52f),
    SPRINT("Correr", 0.14f, 0.40f, 0.90f, 0.85f, 50f),
    WEAPON_BAR("Armas", 0.50f, 0.89f, 0.95f, 0.92f, 180f)
}

data class HudControlLayout(
    val id: String,
    val x: Float,
    val y: Float,
    val scale: Float = 1.0f,
    val alpha: Float = 0.88f
)

data class SensitivitySettings(
    val general: Int = 92,
    val redDot: Int = 105,
    val scope2x: Int = 88,
    val scope4x: Int = 72,
    val scopeAwm: Int = 48,
    val capaDragBoost: Int = 115,
    val fireButtonSize: Int = 55,
    val aimMode: AimMode = AimMode.DEFAULT,
    val sfxEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true
) {
    companion object {
        val PRESET_DEFAULT = SensitivitySettings()
        val PRESET_HIGH_MOBILE = SensitivitySettings(
            general = 148,
            redDot = 162,
            scope2x = 135,
            scope4x = 118,
            scopeAwm = 74,
            capaDragBoost = 152,
            fireButtonSize = 48
        )
        val PRESET_PRO_EMULATOR = SensitivitySettings(
            general = 68,
            redDot = 84,
            scope2x = 70,
            scope4x = 58,
            scopeAwm = 36,
            capaDragBoost = 132,
            fireButtonSize = 62
        )
    }
}

data class PlayerStats(
    val matchesPlayed: Int = 0,
    val matchesWon: Int = 0,
    val totalKills: Int = 0,
    val totalHeadshots: Int = 0,
    val totalDamage: Int = 0,
    val roundsWon: Int = 0
) {
    val headshotRate: Int
        get() = if (totalKills == 0) 0 else ((totalHeadshots * 100f) / totalKills).toInt().coerceIn(0, 100)
}

data class WeaponSpec(
    val id: String,
    val name: String,
    val category: WeaponCategory,
    val price: Int,
    val bodyDamage: Int,
    val headshotMultiplier: Float,
    val fireRateSeconds: Float,
    val magazineSize: Int,
    val reloadSeconds: Float,
    val range: Float,
    val spreadDeg: Float,
    val moveSpeedPenalty: Float,
    val aimAssistConeDeg: Float,
    val defaultScope: ScopeType,
    val pellets: Int = 1,
    val automatic: Boolean = true,
    val accentColorHex: Long = 0xFFFFB300,
    val capaRating: Int = 80
) {
    val headDamage: Int
        get() = (bodyDamage * headshotMultiplier).toInt()
}

data class DamagePopup(
    val id: Long,
    val screenX: Float,
    val screenY: Float,
    val amount: Int,
    val isHeadshot: Boolean,
    val alpha: Float,
    val scale: Float
)

data class WorldMarker(
    val id: Int,
    val screenX: Float,
    val screenY: Float,
    val team: Team,
    val hpRatio: Float,
    val isKnocked: Boolean,
    val isLocked: Boolean,
    val distanceMeters: Int,
    val name: String
)

data class KillFeedEntry(
    val id: Long,
    val killer: String,
    val victim: String,
    val weaponName: String,
    val isHeadshot: Boolean,
    val killerTeam: Team
)

data class MinimapDot(
    val normX: Float,
    val normZ: Float,
    val team: Team,
    val isPlayer: Boolean,
    val isKnocked: Boolean,
    val yawDeg: Float = 0f
)

data class RoundSummary(
    val roundNumber: Int,
    val winner: Team,
    val killsThisRound: Int,
    val headshotsThisRound: Int,
    val cashEarned: Int,
    val reason: String
)

data class HudSnapshot(
    val phase: MatchPhase = MatchPhase.BUY_PHASE,
    val mode: GameMode = GameMode.CLASH_SQUAD,
    val roundNumber: Int = 1,
    val maxRoundsToWin: Int = 4,
    val allyRoundsWon: Int = 0,
    val enemyRoundsWon: Int = 0,
    val alliesAlive: Int = 4,
    val enemiesAlive: Int = 4,
    val timerSeconds: Int = 12,
    val zoneShrinking: Boolean = false,
    val outsideZone: Boolean = false,
    val cash: Int = 800,
    val hp: Int = 200,
    val maxHp: Int = 200,
    val vestLevel: Int = 0,
    val vestArmor: Int = 0,
    val helmetLevel: Int = 0,
    val helmetArmor: Int = 0,
    val glooCount: Int = 2,
    val glooPreviewActive: Boolean = false,
    val glooPreviewValid: Boolean = true,
    val grenadeCount: Int = 1,
    val grenadeAiming: Boolean = false,
    val medkitCount: Int = 1,
    val isUsingMedkit: Boolean = false,
    val medkitProgress: Float = 0f,
    val canReviveAlly: Boolean = false,
    val reviveAllyName: String = "",
    val isReviving: Boolean = false,
    val reviveProgress: Float = 0f,
    val posture: Posture = Posture.STANDING,
    val isSprinting: Boolean = false,
    val isScoped: Boolean = false,
    val activeScope: ScopeType = ScopeType.NONE,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val primaryWeaponId: String = "g18",
    val secondaryWeaponId: String = "g18",
    val activeSlot: Int = 0,
    val ammoInMag: Int = 15,
    val maxAmmoInMag: Int = 15,
    val reserveAmmo: Int = 90,
    val isLockedOnEnemy: Boolean = false,
    val isLockedOnHead: Boolean = false,
    val capaFlashAlpha: Float = 0f,
    val hitmarkerAlpha: Float = 0f,
    val hitmarkerHeadshot: Boolean = false,
    val damageVignetteAlpha: Float = 0f,
    val hurtDirectionDeg: Float? = null,
    val matchKills: Int = 0,
    val matchHeadshots: Int = 0,
    val matchDamage: Int = 0,
    val matchWon: Boolean = false,
    val popups: List<DamagePopup> = emptyList(),
    val markers: List<WorldMarker> = emptyList(),
    val killFeed: List<KillFeedEntry> = emptyList(),
    val minimapDots: List<MinimapDot> = emptyList(),
    val minimapZoneX: Float = 0.5f,
    val minimapZoneZ: Float = 0.5f,
    val minimapZoneRadius: Float = 0.45f,
    val roundSummary: RoundSummary? = null,
    val playerKnocked: Boolean = false,
    val playerEliminated: Boolean = false,
    val statusHint: String = "",
    val trainingStreak: Int = 0,
    val trainingShots: Int = 0,
    val trainingHeadshots: Int = 0
)

/**
 * Distinct colorful urban streetwear character skins (Free Fire-inspired silhouettes & accents).
 */
data class CharacterStyle(
    val jacketR: Float, val jacketG: Float, val jacketB: Float,
    val trimR: Float, val trimG: Float, val trimB: Float,
    val pantsR: Float, val pantsG: Float, val pantsB: Float,
    val shoeR: Float, val shoeG: Float, val shoeB: Float,
    val hairR: Float, val hairG: Float, val hairB: Float,
    val skinR: Float, val skinG: Float, val skinB: Float,
    val packR: Float, val packG: Float, val packB: Float,
    val headgear: Int // 0 = spiky hair, 1 = bandana + hair, 2 = urban cap, 3 = visor/sunglasses + slick hair
)

object CharacterStyles {
    val ALLY_STYLES = listOf(
        // Player: Neon Cyan & Gold esports bomber jacket, white joggers, spiky dark hair + visor
        CharacterStyle(0.08f, 0.72f, 0.90f, 1.0f, 0.78f, 0.12f, 0.16f, 0.19f, 0.25f, 0.96f, 0.97f, 0.98f, 0.12f, 0.11f, 0.13f, 0.92f, 0.74f, 0.60f, 0.18f, 0.22f, 0.28f, 3),
        // Águia: White/Cobalt track jacket, blonde spiky hair + bandana
        CharacterStyle(0.92f, 0.94f, 0.98f, 0.12f, 0.48f, 0.96f, 0.18f, 0.22f, 0.30f, 0.12f, 0.62f, 0.98f, 0.94f, 0.78f, 0.32f, 0.86f, 0.65f, 0.50f, 0.14f, 0.34f, 0.62f, 1),
        // Lobo: Emerald/Obsidian streetwear hoodie, urban cap
        CharacterStyle(0.14f, 0.78f, 0.46f, 0.95f, 0.96f, 0.98f, 0.14f, 0.15f, 0.18f, 0.18f, 0.88f, 0.52f, 0.15f, 0.12f, 0.10f, 0.72f, 0.50f, 0.38f, 0.16f, 0.20f, 0.18f, 2),
        // Sombra: Deep indigo/amber windbreaker, slick hair
        CharacterStyle(0.24f, 0.32f, 0.82f, 1.0f, 0.72f, 0.10f, 0.15f, 0.16f, 0.22f, 0.96f, 0.72f, 0.12f, 0.10f, 0.10f, 0.12f, 0.90f, 0.72f, 0.58f, 0.22f, 0.24f, 0.32f, 0)
    )

    val ENEMY_STYLES = listOf(
        // Viper: Crimson/Obsidian streetwear jacket, red bandana + bleached hair
        CharacterStyle(0.88f, 0.18f, 0.20f, 1.0f, 0.74f, 0.14f, 0.14f, 0.14f, 0.16f, 0.94f, 0.22f, 0.22f, 0.92f, 0.88f, 0.82f, 0.88f, 0.68f, 0.54f, 0.20f, 0.14f, 0.15f, 1),
        // Fênix: Sunset Orange/Charcoal varsity hoodie, visor
        CharacterStyle(0.96f, 0.42f, 0.12f, 0.14f, 0.14f, 0.16f, 0.16f, 0.16f, 0.20f, 0.98f, 0.50f, 0.16f, 0.14f, 0.10f, 0.10f, 0.92f, 0.74f, 0.60f, 0.24f, 0.18f, 0.16f, 3),
        // Corvo: Purple/Magenta neon cyber jacket, cap
        CharacterStyle(0.62f, 0.18f, 0.78f, 1.0f, 0.26f, 0.58f, 0.13f, 0.13f, 0.18f, 0.95f, 0.28f, 0.62f, 0.12f, 0.12f, 0.16f, 0.76f, 0.56f, 0.42f, 0.18f, 0.14f, 0.22f, 2),
        // Titan: Dark Crimson/Gold armored bomber, spiky hair
        CharacterStyle(0.68f, 0.14f, 0.16f, 0.98f, 0.80f, 0.18f, 0.16f, 0.14f, 0.14f, 0.92f, 0.90f, 0.88f, 0.22f, 0.12f, 0.10f, 0.84f, 0.64f, 0.48f, 0.24f, 0.16f, 0.16f, 0)
    )
}

fun defaultHudLayouts(): Map<HudControlId, HudControlLayout> {
    return HudControlId.entries.associateWith { id ->
        HudControlLayout(
            id = id.name,
            x = id.defaultX,
            y = id.defaultY,
            scale = id.defaultScale,
            alpha = id.defaultAlpha
        )
    }
}
