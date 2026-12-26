package com.example.engine

import android.opengl.Matrix
import com.example.audio.SoundEngine
import com.example.data.AimMode
import com.example.data.DamagePopup
import com.example.data.GameMode
import com.example.data.HudSnapshot
import com.example.data.KillFeedEntry
import com.example.data.LifeState
import com.example.data.MatchPhase
import com.example.data.MinimapDot
import com.example.data.Posture
import com.example.data.RoundSummary
import com.example.data.ScopeType
import com.example.data.SensitivitySettings
import com.example.data.Team
import com.example.data.WeaponCatalog
import com.example.data.WeaponSpec
import com.example.data.WorldMarker
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Authoritative 60 FPS simulation for Torre Tática:
 * - Free Fire-style Aim Assist ("Mira Grudar") + upward drag headshot ("Subir Capa")
 * - 4v4 Clash Squad rounds with buy economy, knockdown/elimination & shrinking safe zone
 * - Curved 3D Gloo Walls blocking bullets & line of sight
 * - Training Mode with strafing targets for instant sensitivity & capa tuning
 */
class GameWorld(
    private val soundEngine: SoundEngine,
    private val onMatchFinished: (won: Boolean, kills: Int, headshots: Int, damage: Int, roundsWon: Int) -> Unit
) {

    class Actor(
        val id: Int,
        val name: String,
        val team: Team,
        val isPlayer: Boolean,
        var x: Float,
        var y: Float,
        var z: Float,
        var yawDeg: Float,
        var pitchDeg: Float = 0f,
        var hp: Int = 200,
        var maxHp: Int = 200,
        var vestLevel: Int = 0,
        var vestArmor: Int = 0,
        var helmetLevel: Int = 0,
        var helmetArmor: Int = 0,
        var posture: Posture = Posture.STANDING,
        var lifeState: LifeState = LifeState.ALIVE,
        var bleedTimer: Float = 16f,
        var vy: Float = 0f,
        var grounded: Boolean = true,
        var primaryWeaponId: String = "g18",
        var secondaryWeaponId: String = "g18",
        var activeSlot: Int = 0,
        var ammoInMag: Int = 15,
        var reserveAmmo: Int = 90,
        var reloadTimer: Float = 0f,
        var fireCooldown: Float = 0f,
        var muzzleFlashTimer: Float = 0f,
        var hitFlashTimer: Float = 0f,
        var walkPhase: Float = 0f,
        var isMoving: Boolean = false,
        var aiTargetId: Int = -1,
        var aiStrafeDir: Float = 1f,
        var aiStrafeTimer: Float = 1.5f,
        var aiBurstTimer: Float = 0.5f,
        var aiWaypointX: Float = 0f,
        var aiWaypointZ: Float = 0f,
        var isTrainingDummy: Boolean = false,
        var strafeOriginX: Float = 0f,
        var strafeAmp: Float = 0f,
        var strafeSpeed: Float = 0f,
        // Procedural animation & skin state
        var styleIndex: Int = 0,
        var crouchBlend: Float = 0f,
        var proneBlend: Float = 0f,
        var recoilKick: Float = 0f,
        var leanRoll: Float = 0f,
        var leanPitch: Float = 0f,
        var throwAnimTimer: Float = 0f,
        var healAnimActive: Boolean = false,
        var reviveAnimActive: Boolean = false,
        var healPhase: Float = 0f,
        var moveVelX: Float = 0f,
        var moveVelZ: Float = 0f
    ) {
        val weaponId: String get() = if (activeSlot == 0) primaryWeaponId else secondaryWeaponId
        val weapon: WeaponSpec get() = WeaponCatalog.get(weaponId)
        val eyeY: Float get() = y + posture.eyeHeight
        val headY: Float get() = y + posture.headY
        val chestY: Float get() = y + posture.chestY
    }

    class GlooWall(
        val id: Int,
        val x: Float,
        val y: Float,
        val z: Float,
        val yawDeg: Float,
        var hp: Float = 260f,
        val maxHp: Float = 260f
    ) {
        val cosY: Float = cos(Math.toRadians(yawDeg.toDouble())).toFloat()
        val sinY: Float = sin(Math.toRadians(yawDeg.toDouble())).toFloat()
    }

    class BulletTracer(
        val x0: Float, val y0: Float, val z0: Float,
        val x1: Float, val y1: Float, val z1: Float,
        var life: Float = 0.11f,
        val maxLife: Float = 0.11f,
        val isHeadshot: Boolean = false,
        val fromPlayer: Boolean = false
    )

    class Particle(
        var x: Float, var y: Float, var z: Float,
        var vx: Float, var vy: Float, var vz: Float,
        val r: Float, val g: Float, val b: Float,
        var life: Float,
        val maxLife: Float,
        val size: Float = 0.14f,
        val gravityScale: Float = 1.0f
    )

    class Grenade(
        var x: Float, var y: Float, var z: Float,
        var vx: Float, var vy: Float, var vz: Float,
        val ownerId: Int,
        val ownerTeam: Team,
        var fuseTimer: Float = 2.6f,
        var lastBeepBucket: Int = 5,
        var spinAngle: Float = 0f
    )

    class ExplosionFx(
        val x: Float, val y: Float, val z: Float,
        var age: Float = 0f,
        val maxAge: Float = 0.65f,
        val maxRadius: Float = 5.4f
    )

    private class PopupInternal(
        val id: Long,
        val worldX: Float,
        var worldY: Float,
        val worldZ: Float,
        val amount: Int,
        val isHeadshot: Boolean,
        var life: Float,
        val maxLife: Float
    )

    private class KillEntryInternal(
        val id: Long,
        val killer: String,
        val victim: String,
        val weaponName: String,
        val isHeadshot: Boolean,
        val killerTeam: Team,
        var life: Float = 5.5f
    )

    // Thread-safe state lock between GL thread and UI actions
    val lock = Any()

    // Read by renderer
    val actors = ArrayList<Actor>()
    val glooWalls = ArrayList<GlooWall>()
    val tracers = ArrayList<BulletTracer>()
    val particles = ArrayList<Particle>()
    val grenades = ArrayList<Grenade>()
    val explosions = ArrayList<ExplosionFx>()
    val grenadeArcPoints = ArrayList<Triple<Float, Float, Float>>()

    // Holographic Gloo Wall placement preview state
    var glooPreviewActive: Boolean = false
    var glooPreviewValid: Boolean = true
    var glooPreviewX: Float = 0f
    var glooPreviewY: Float = 0f
    var glooPreviewZ: Float = 0f
    var glooPreviewYaw: Float = 0f

    // Zone state
    var zoneRadius = 32f
    var targetZoneRadius = 32f
    var zoneShrinking = false

    // Camera state (shared with renderer)
    var camX = 0f
    var camY = 3f
    var camZ = 25f
    var camTargetX = 0f
    var camTargetY = 2f
    var camTargetZ = 0f
    var camFov = 62f
    var screenShake = 0f
    var lobbyOrbitAngle = 0f

    // Settings & mode
    @Volatile var settings: SensitivitySettings = SensitivitySettings()
    var inLobby: Boolean = true
    var paused: Boolean = false
    var mode: GameMode = GameMode.CLASH_SQUAD
    var phase: MatchPhase = MatchPhase.BUY_PHASE

    // Input state written by Compose touch controls
    @Volatile var moveX: Float = 0f
    @Volatile var moveY: Float = 0f
    @Volatile var sprintLocked: Boolean = false
    @Volatile var fireHeld: Boolean = false
    private var fireQueued: Boolean = false
    private var pendingYawDelta: Float = 0f
    private var pendingPitchDelta: Float = 0f
    private var pendingCapaLift: Float = 0f
    private var fireDragActive: Boolean = false
    private var capaLiftDecay: Float = 0f

    // Match counters
    private var roundNumber = 1
    private val maxRoundsToWin = 4
    private var allyRoundsWon = 0
    private var enemyRoundsWon = 0
    private var phaseTimer = 12f
    private var cash = 800
    private var glooCount = 2
    private var grenadeCount = 1
    var grenadeAiming = false
        private set
    private var medkitCount = 1
    private var medkitTimer = 0f
    private var healSparkleTimer = 0f
    private var reviveCandidateId = -1
    private var reviveHeld = false
    private var reviveProgress = 0f
    private var isScoped = false
    private var matchKills = 0
    private var matchHeadshots = 0
    private var matchDamage = 0
    private var roundKills = 0
    private var roundHeadshots = 0
    private var roundSummary: RoundSummary? = null
    private var matchRecorded = false
    private var matchWon = false

    // Training counters
    private var trainingStreak = 0
    private var trainingShots = 0
    private var trainingHeadshots = 0

    // Feedback timers
    private var isLockedOnEnemy = false
    private var isLockedOnHead = false
    private var lockedEnemyId = -1
    private var capaFlashAlpha = 0f
    private var hitmarkerAlpha = 0f
    private var hitmarkerHeadshot = false
    private var damageVignetteAlpha = 0f
    private var hurtDirectionDeg: Float? = null
    private var hurtDirTimer = 0f
    private var statusHint = ""
    private var statusHintTimer = 0f
    private var recoilPitchKick = 0f

    private var nextPopupId = 1L
    private var nextKillId = 1L
    private var nextGlooId = 1
    private val popups = ArrayList<PopupInternal>()
    private val killFeed = ArrayList<KillEntryInternal>()

    // View/Proj matrices updated by renderer each frame for exact 3D->2D HUD projection
    private val vpMatrix = FloatArray(16)
    private val projTmp = FloatArray(4)

    @Volatile var snapshot: HudSnapshot = HudSnapshot()

    lateinit var player: Actor
        private set

    init {
        setupLobbyShowcase()
    }

    fun updateViewProj(matrix: FloatArray) {
        synchronized(lock) {
            System.arraycopy(matrix, 0, vpMatrix, 0, 16)
        }
    }

    fun setupLobbyShowcase() {
        synchronized(lock) {
            inLobby = true
            paused = false
            actors.clear()
            glooWalls.clear()
            tracers.clear()
            particles.clear()
            popups.clear()
            killFeed.clear()
            player = Actor(
                id = 0, name = "VOCÊ", team = Team.ALLY, isPlayer = true,
                x = 0f, y = 0f, z = 14f, yawDeg = 0f,
                primaryWeaponId = "ak74", secondaryWeaponId = "aguia50"
            )
            actors.add(player)
        }
    }

    fun startMatch(selectedMode: GameMode) {
        synchronized(lock) {
            inLobby = false
            paused = false
            mode = selectedMode
            roundNumber = 1
            allyRoundsWon = 0
            enemyRoundsWon = 0
            matchKills = 0
            matchHeadshots = 0
            matchDamage = 0
            matchRecorded = false
            matchWon = false
            trainingStreak = 0
            trainingShots = 0
            trainingHeadshots = 0
            killFeed.clear()
            popups.clear()
            roundSummary = null

            cash = if (selectedMode == GameMode.CLASH_SQUAD) 800 else 99999
            glooCount = if (selectedMode == GameMode.CLASH_SQUAD) 2 else 9
            grenadeCount = if (selectedMode == GameMode.CLASH_SQUAD) 1 else 9
            medkitCount = if (selectedMode == GameMode.CLASH_SQUAD) 1 else 5
            glooPreviewActive = false
            grenadeAiming = false
            reviveHeld = false
            reviveProgress = 0f

            val startWeapon = if (selectedMode == GameMode.CLASH_SQUAD) "g18" else "aguia50"
            val startSecondary = if (selectedMode == GameMode.CLASH_SQUAD) "g18" else "ak74"
            player = Actor(
                id = 0, name = "VOCÊ", team = Team.ALLY, isPlayer = true,
                x = 0f, y = 0f, z = 18f, yawDeg = 0f,
                primaryWeaponId = startWeapon, secondaryWeaponId = startSecondary
            )

            if (selectedMode == GameMode.TRAINING_CAPA) {
                startTrainingRound()
            } else {
                startClashRound()
            }
            pushSnapshotLocked()
        }
    }

    private fun startTrainingRound() {
        phase = MatchPhase.ACTIVE
        phaseTimer = 999f
        zoneRadius = 35f
        targetZoneRadius = 35f
        zoneShrinking = false
        glooWalls.clear()
        tracers.clear()
        particles.clear()
        popups.clear()
        actors.clear()

        player.x = 0f
        player.y = 0f
        player.z = 12f
        player.yawDeg = 0f
        player.pitchDeg = 0f
        player.hp = player.maxHp
        player.lifeState = LifeState.ALIVE
        player.posture = Posture.STANDING
        player.activeSlot = 0
        refillWeapon(player, infiniteReserve = true)
        actors.add(player)

        val names = listOf("ALVO 1", "ALVO 2", "ALVO 3", "MÓVEL 1", "MÓVEL 2")
        ClockTowerMap.trainingTargets.forEachIndexed { idx, (tx, ty, tz) ->
            val moving = idx >= 3
            actors.add(
                Actor(
                    id = 100 + idx,
                    name = names[idx],
                    team = Team.ENEMY,
                    isPlayer = false,
                    x = tx, y = ty, z = tz, yawDeg = 180f,
                    hp = 200, maxHp = 200,
                    helmetLevel = if (idx == 2) 2 else 0,
                    helmetArmor = if (idx == 2) 100 else 0,
                    primaryWeaponId = "g18",
                    isTrainingDummy = true,
                    strafeOriginX = tx,
                    strafeAmp = if (moving) 3.4f else 0f,
                    strafeSpeed = if (idx == 3) 1.7f else 2.2f,
                    styleIndex = idx % 4
                )
            )
        }
        showHint("Puxe o botão de atirar PARA CIMA para dar CAPA!")
    }

    private fun startClashRound() {
        phase = MatchPhase.BUY_PHASE
        phaseTimer = 12f
        roundKills = 0
        roundHeadshots = 0
        roundSummary = null
        zoneRadius = 32f
        targetZoneRadius = 32f
        zoneShrinking = false
        medkitTimer = 0f
        isScoped = false
        fireHeld = false
        sprintLocked = false
        glooPreviewActive = false
        grenadeAiming = false
        reviveHeld = false
        reviveProgress = 0f

        glooWalls.clear()
        tracers.clear()
        particles.clear()
        grenades.clear()
        explosions.clear()
        grenadeArcPoints.clear()
        popups.clear()
        actors.clear()

        // Keep player gear on survive, otherwise fresh vest/ammo
        player.x = ClockTowerMap.allySpawns[0].first
        player.z = ClockTowerMap.allySpawns[0].second
        player.y = 0f
        player.yawDeg = 0f
        player.pitchDeg = 0f
        player.hp = player.maxHp
        player.lifeState = LifeState.ALIVE
        player.bleedTimer = 16f
        player.posture = Posture.STANDING
        player.reloadTimer = 0f
        if (glooCount < 1) glooCount = 1
        refillWeapon(player, infiniteReserve = false)
        actors.add(player)

        // Ally bots
        val allyNames = listOf("ÁGUIA", "LOBO", "SOMBRA")
        val botWeapon = roundBotWeapon(roundNumber)
        allyNames.forEachIndexed { idx, name ->
            val sp = ClockTowerMap.allySpawns[idx + 1]
            actors.add(
                Actor(
                    id = idx + 1,
                    name = name,
                    team = Team.ALLY,
                    isPlayer = false,
                    x = sp.first, y = 0f, z = sp.second,
                    yawDeg = 0f,
                    primaryWeaponId = botWeapon,
                    vestLevel = (roundNumber - 1).coerceIn(0, 2),
                    vestArmor = ((roundNumber - 1).coerceIn(0, 2)) * 60,
                    helmetLevel = (roundNumber - 1).coerceIn(0, 1),
                    helmetArmor = ((roundNumber - 1).coerceIn(0, 1)) * 50,
                    aiWaypointX = sp.first * 0.8f,
                    aiWaypointZ = 6f - idx * 2f,
                    styleIndex = idx + 1
                ).also { refillWeapon(it, infiniteReserve = true) }
            )
        }

        // Enemy bots
        val enemyNames = listOf("VIPER", "FÊNIX", "CORVO", "TITAN")
        enemyNames.forEachIndexed { idx, name ->
            val sp = ClockTowerMap.enemySpawns[idx]
            actors.add(
                Actor(
                    id = 10 + idx,
                    name = name,
                    team = Team.ENEMY,
                    isPlayer = false,
                    x = sp.first, y = 0f, z = sp.second,
                    yawDeg = 180f,
                    primaryWeaponId = botWeapon,
                    vestLevel = (roundNumber - 1).coerceIn(0, 2),
                    vestArmor = ((roundNumber - 1).coerceIn(0, 2)) * 60,
                    helmetLevel = (roundNumber - 1).coerceIn(0, 1),
                    helmetArmor = ((roundNumber - 1).coerceIn(0, 1)) * 50,
                    aiWaypointX = sp.first * 0.9f,
                    aiWaypointZ = 0f + idx * 1.6f,
                    styleIndex = idx
                ).also { refillWeapon(it, infiniteReserve = true) }
            )
        }
        showHint("Rodada $roundNumber • Compre armas ou toque em PRONTO")
    }

    private fun roundBotWeapon(round: Int): String = when {
        round == 1 -> "g18"
        round == 2 -> "mpx40"
        round == 3 -> "m4a1"
        else -> "ak74"
    }

    private fun refillWeapon(actor: Actor, infiniteReserve: Boolean) {
        val w = actor.weapon
        actor.ammoInMag = w.magazineSize
        actor.reserveAmmo = if (infiniteReserve) 999 else w.magazineSize * 4
        actor.reloadTimer = 0f
    }

    fun endBuyPhaseNow() {
        synchronized(lock) {
            if (phase == MatchPhase.BUY_PHASE) {
                phase = MatchPhase.ACTIVE
                phaseTimer = 75f
                showHint("VALENDO! Mire e puxe capa!")
            }
        }
    }

    fun addCameraDrag(dxPx: Float, dyPx: Float, isFireButtonDrag: Boolean) {
        synchronized(lock) {
            if (inLobby || paused || phase == MatchPhase.MATCH_OVER) return
            val activeSens = currentScopeSensitivity() / 100f
            // Calibrated touch feel: smooth horizontal panning + crisp vertical drag for capa
            val yawScale = 0.21f * activeSens
            val pitchScale = 0.16f * activeSens

            var yawAdd = dxPx * yawScale
            var pitchAdd = -dyPx * pitchScale // Drag UP (dy < 0) => look UP (pitch > 0)

            // Aim assist friction while dragging across locked enemy
            if (isLockedOnEnemy && settings.aimMode != AimMode.FULL_CONTROL) {
                yawAdd *= 0.62f
                if (pitchAdd < 0f) pitchAdd *= 0.65f
            }

            pendingYawDelta += yawAdd
            if (isFireButtonDrag) {
                fireDragActive = true
                // Signature Free Fire "Subir Capa" drag from inside the fire button!
                val btnFactor = 1.25f - (settings.fireButtonSize / 160f)
                val capaBoost = (settings.capaDragBoost / 100f) * btnFactor.coerceIn(0.65f, 1.35f)
                if (dyPx < -1.5f) {
                    val lift = (-dyPx) * 0.20f * capaBoost
                    pendingCapaLift += lift
                    capaLiftDecay = 0.22f
                } else {
                    pendingPitchDelta += pitchAdd * 0.55f
                }
            } else {
                pendingPitchDelta += pitchAdd
            }
        }
    }

    fun setFirePressed(pressed: Boolean) {
        synchronized(lock) {
            if (pressed && !fireHeld) {
                fireQueued = true
            }
            fireHeld = pressed
            if (!pressed) {
                fireDragActive = false
            }
        }
    }

    fun toggleScope() {
        synchronized(lock) {
            if (phase == MatchPhase.BUY_PHASE && mode == GameMode.CLASH_SQUAD) return
            isScoped = !isScoped
            soundEngine.playClick()
        }
    }

    fun toggleSprint() {
        synchronized(lock) {
            sprintLocked = !sprintLocked
            if (sprintLocked) player.posture = Posture.STANDING
        }
    }

    fun toggleCrouch() {
        synchronized(lock) {
            player.posture = if (player.posture == Posture.CROUCHING) Posture.STANDING else Posture.CROUCHING
            if (player.posture != Posture.STANDING) sprintLocked = false
        }
    }

    fun toggleProne() {
        synchronized(lock) {
            player.posture = if (player.posture == Posture.PRONE) Posture.STANDING else Posture.PRONE
            if (player.posture != Posture.STANDING) {
                sprintLocked = false
                isScoped = false
            }
        }
    }

    fun jump() {
        synchronized(lock) {
            if (player.lifeState != LifeState.ALIVE) return
            if (player.grounded) {
                player.posture = Posture.STANDING
                player.vy = 6.2f
                player.grounded = false
            }
        }
    }

    fun reload() {
        synchronized(lock) {
            if (player.lifeState != LifeState.ALIVE) return
            val w = player.weapon
            if (player.reloadTimer > 0f || player.ammoInMag >= w.magazineSize || player.reserveAmmo <= 0) return
            player.reloadTimer = w.reloadSeconds
            isScoped = false
            soundEngine.playReload()
        }
    }

    fun switchWeaponSlot(slot: Int) {
        synchronized(lock) {
            if (player.activeSlot == slot) return
            player.activeSlot = slot.coerceIn(0, 1)
            player.reloadTimer = 0f
            isScoped = false
            soundEngine.playClick()
            if (player.ammoInMag == 0 && player.reserveAmmo > 0) {
                refillWeapon(player, infiniteReserve = mode == GameMode.TRAINING_CAPA)
            }
        }
    }

    fun toggleGlooPreview() {
        synchronized(lock) {
            if (player.lifeState != LifeState.ALIVE) return
            if (glooCount <= 0) {
                glooPreviewActive = false
                showHint("Sem Parede de Gelo!")
                return
            }
            if (glooPreviewActive) {
                placeGlooWall(crouchAfter = false)
            } else {
                glooPreviewActive = true
                grenadeAiming = false
                grenadeArcPoints.clear()
                isScoped = false
                soundEngine.playClick()
                showHint("Toque em ATIRAR ou GELO para plantar!")
            }
        }
    }

    fun cancelGlooPreview() {
        synchronized(lock) { glooPreviewActive = false }
    }

    fun placeGlooWall(crouchAfter: Boolean = false) {
        synchronized(lock) {
            if (player.lifeState != LifeState.ALIVE) return
            if (glooCount <= 0) {
                showHint("Sem Parede de Gelo!")
                glooPreviewActive = false
                return
            }
            updateGlooPreviewLocked()
            if (!glooPreviewValid) {
                showHint("Local bloqueado!")
                return
            }
            glooWalls.add(GlooWall(nextGlooId++, glooPreviewX, glooPreviewY, glooPreviewZ, glooPreviewYaw))
            if (glooWalls.size > 14) glooWalls.removeAt(0)
            if (mode == GameMode.CLASH_SQUAD) glooCount--
            glooPreviewActive = false
            player.throwAnimTimer = 0.28f
            if (crouchAfter) {
                player.posture = Posture.CROUCHING
                sprintLocked = false
            }
            spawnBurst(glooPreviewX, glooPreviewY + 1.15f, glooPreviewZ, 0.45f, 0.88f, 1.0f, 16, 4.8f)
            soundEngine.playGloo()
        }
    }

    fun setGrenadeAiming(aiming: Boolean) {
        synchronized(lock) {
            if (player.lifeState != LifeState.ALIVE) {
                grenadeAiming = false
                grenadeArcPoints.clear()
                return
            }
            if (aiming) {
                if (grenadeCount <= 0) {
                    showHint("Sem Granadas!")
                    return
                }
                grenadeAiming = true
                glooPreviewActive = false
                isScoped = false
                updateGrenadeArcLocked()
            } else if (grenadeAiming) {
                throwGrenadeLocked()
                grenadeAiming = false
                grenadeArcPoints.clear()
            }
        }
    }

    fun setReviveHeld(held: Boolean) {
        synchronized(lock) {
            reviveHeld = held
            if (!held) {
                reviveProgress = 0f
                player.reviveAnimActive = false
            }
        }
    }

    private fun throwGrenadeLocked() {
        if (grenadeCount <= 0 || player.lifeState != LifeState.ALIVE) return
        val dir = forwardVector(player.yawDeg, (player.pitchDeg + 14f).coerceIn(-10f, 55f))
        val speed = 17.5f
        grenades.add(
            Grenade(
                x = player.x + dir.first * 0.7f,
                y = player.chestY + 0.35f,
                z = player.z + dir.third * 0.7f,
                vx = dir.first * speed,
                vy = (dir.second * speed + 4.0f).coerceAtLeast(3.5f),
                vz = dir.third * speed,
                ownerId = player.id,
                ownerTeam = player.team
            )
        )
        if (mode == GameMode.CLASH_SQUAD) grenadeCount--
        player.throwAnimTimer = 0.34f
        soundEngine.playClick()
        showHint("GRANADA!")
    }

    private fun updateGrenadeArcLocked() {
        grenadeArcPoints.clear()
        val dir = forwardVector(player.yawDeg, (player.pitchDeg + 14f).coerceIn(-10f, 55f))
        val speed = 17.5f
        var px = player.x + dir.first * 0.7f
        var py = player.chestY + 0.35f
        var pz = player.z + dir.third * 0.7f
        val vx = dir.first * speed
        var vy = (dir.second * speed + 4.0f).coerceAtLeast(3.5f)
        val vz = dir.third * speed
        val stepDt = 0.08f
        for (i in 0 until 18) {
            grenadeArcPoints.add(Triple(px, py, pz))
            px += vx * stepDt
            py += vy * stepDt
            pz += vz * stepDt
            vy -= 18.0f * stepDt
            val floor = ClockTowerMap.floorHeightAt(px, py, pz)
            if (py <= floor + 0.05f) {
                grenadeArcPoints.add(Triple(px, floor + 0.06f, pz))
                break
            }
        }
    }

    private fun updateGlooPreviewLocked() {
        val yawRad = Math.toRadians(player.yawDeg.toDouble())
        val fx = sin(yawRad).toFloat()
        val fz = -cos(yawRad).toFloat()
        val distFront = 2.85f
        val gx = (player.x + fx * distFront).coerceIn(-ClockTowerMap.HALF_SIZE + 2f, ClockTowerMap.HALF_SIZE - 2f)
        val gz = (player.z + fz * distFront).coerceIn(-ClockTowerMap.HALF_SIZE + 2f, ClockTowerMap.HALF_SIZE - 2f)
        val gy = ClockTowerMap.floorHeightAt(gx, player.y, gz)
        glooPreviewX = gx
        glooPreviewY = gy
        glooPreviewZ = gz
        glooPreviewYaw = player.yawDeg
        // Check if blocked by solid building wall
        val wallDist = ClockTowerMap.nearestWallHitDist(player.x, player.y + 1.0f, player.z, fx, 0f, fz, distFront - 0.1f)
        glooPreviewValid = wallDist >= distFront - 0.65f
    }

    fun useMedkit() {
        synchronized(lock) {
            if (player.lifeState != LifeState.ALIVE) return
            if (medkitCount <= 0) {
                showHint("Sem Kit Médico!")
                return
            }
            if (player.hp >= player.maxHp || medkitTimer > 0f) return
            medkitTimer = 2.6f
            healSparkleTimer = 0f
            sprintLocked = false
            isScoped = false
            glooPreviewActive = false
            player.posture = Posture.CROUCHING
            showHint("Aplicando Kit Médico...")
        }
    }

    // Shop actions
    fun buyWeapon(weaponId: String): Boolean {
        synchronized(lock) {
            val spec = WeaponCatalog.get(weaponId)
            if (mode != GameMode.TRAINING_CAPA && cash < spec.price) {
                showHint("Dinheiro insuficiente!")
                return false
            }
            if (mode != GameMode.TRAINING_CAPA) cash -= spec.price
            if (spec.category == com.example.data.WeaponCategory.PISTOL) {
                player.secondaryWeaponId = spec.id
                player.activeSlot = 1
            } else {
                player.primaryWeaponId = spec.id
                player.activeSlot = 0
            }
            refillWeapon(player, infiniteReserve = mode == GameMode.TRAINING_CAPA)
            soundEngine.playBuy()
            showHint("${spec.name} equipada!")
            pushSnapshotLocked()
            return true
        }
    }

    fun buyArmor(type: String): Boolean {
        synchronized(lock) {
            val ok = when (type) {
                "vest2" -> if (cash >= WeaponCatalog.PRICE_VEST_2 || mode == GameMode.TRAINING_CAPA) {
                    if (mode != GameMode.TRAINING_CAPA) cash -= WeaponCatalog.PRICE_VEST_2
                    player.vestLevel = 2; player.vestArmor = 135; true
                } else false
                "vest3" -> if (cash >= WeaponCatalog.PRICE_VEST_3 || mode == GameMode.TRAINING_CAPA) {
                    if (mode != GameMode.TRAINING_CAPA) cash -= WeaponCatalog.PRICE_VEST_3
                    player.vestLevel = 3; player.vestArmor = 200; true
                } else false
                "helmet2" -> if (cash >= WeaponCatalog.PRICE_HELMET_2 || mode == GameMode.TRAINING_CAPA) {
                    if (mode != GameMode.TRAINING_CAPA) cash -= WeaponCatalog.PRICE_HELMET_2
                    player.helmetLevel = 2; player.helmetArmor = 110; true
                } else false
                "helmet3" -> if (cash >= WeaponCatalog.PRICE_HELMET_3 || mode == GameMode.TRAINING_CAPA) {
                    if (mode != GameMode.TRAINING_CAPA) cash -= WeaponCatalog.PRICE_HELMET_3
                    player.helmetLevel = 3; player.helmetArmor = 165; true
                } else false
                "gloo" -> if (glooCount < WeaponCatalog.MAX_GLOO && (cash >= WeaponCatalog.PRICE_GLOO || mode == GameMode.TRAINING_CAPA)) {
                    if (mode != GameMode.TRAINING_CAPA) cash -= WeaponCatalog.PRICE_GLOO
                    glooCount++; true
                } else false
                "medkit" -> if (medkitCount < WeaponCatalog.MAX_MEDKIT && (cash >= WeaponCatalog.PRICE_MEDKIT || mode == GameMode.TRAINING_CAPA)) {
                    if (mode != GameMode.TRAINING_CAPA) cash -= WeaponCatalog.PRICE_MEDKIT
                    medkitCount++; true
                } else false
                "grenade" -> if (grenadeCount < WeaponCatalog.MAX_GRENADE && (cash >= WeaponCatalog.PRICE_GRENADE || mode == GameMode.TRAINING_CAPA)) {
                    if (mode != GameMode.TRAINING_CAPA) cash -= WeaponCatalog.PRICE_GRENADE
                    grenadeCount++; true
                } else false
                else -> false
            }
            if (ok) soundEngine.playBuy() else showHint("Saldo insuficiente ou limite atingido!")
            pushSnapshotLocked()
            return ok
        }
    }

    private fun currentScopeSensitivity(): Int {
        if (!isScoped) return settings.general
        return when (player.weapon.defaultScope) {
            ScopeType.NONE -> settings.general
            ScopeType.RED_DOT -> settings.redDot
            ScopeType.SCOPE_2X -> settings.scope2x
            ScopeType.SCOPE_4X -> settings.scope4x
            ScopeType.SCOPE_AWM -> settings.scopeAwm
        }
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        synchronized(lock) {
            if (inLobby) {
                lobbyOrbitAngle += dt * 0.14f
                camX = sin(lobbyOrbitAngle) * 20f
                camY = 8.5f
                camZ = cos(lobbyOrbitAngle) * 18f - 4f
                camTargetX = 0f
                camTargetY = 5.5f
                camTargetZ = -10f
                camFov = 58f
                return
            }
            if (paused) return

            updateTimers(dt)
            updatePlayer(dt)
            updateBots(dt)
            updateGrenades(dt)
            updateActorPoses(dt)
            updateZone(dt)
            updateEffects(dt)
            updateCamera(dt)
            if (mode == GameMode.CLASH_SQUAD) {
                checkRoundState(dt)
            }
            pushSnapshotLocked()
        }
    }

    private fun updateTimers(dt: Float) {
        capaFlashAlpha = (capaFlashAlpha - dt * 2.2f).coerceAtLeast(0f)
        hitmarkerAlpha = (hitmarkerAlpha - dt * 4.0f).coerceAtLeast(0f)
        damageVignetteAlpha = (damageVignetteAlpha - dt * 1.9f).coerceAtLeast(0f)
        screenShake = (screenShake - dt * 3.8f).coerceAtLeast(0f)
        recoilPitchKick = (recoilPitchKick - dt * 14f).coerceAtLeast(0f)
        if (hurtDirTimer > 0f) {
            hurtDirTimer -= dt
            if (hurtDirTimer <= 0f) hurtDirectionDeg = null
        }
        if (statusHintTimer > 0f) {
            statusHintTimer -= dt
            if (statusHintTimer <= 0f) statusHint = ""
        }
        if (capaLiftDecay > 0f) capaLiftDecay = (capaLiftDecay - dt).coerceAtLeast(0f)
    }

    private fun updatePlayer(dt: Float) {
        if (player.lifeState != LifeState.ALIVE) {
            if (player.lifeState == LifeState.KNOCKED) {
                player.bleedTimer -= dt
                if (player.bleedTimer <= 0f) player.lifeState = LifeState.ELIMINATED
            }
            return
        }

        // Apply camera input
        player.yawDeg = (player.yawDeg + pendingYawDelta) % 360f
        player.pitchDeg = (player.pitchDeg + pendingPitchDelta).coerceIn(-55f, 65f)
        pendingYawDelta = 0f
        pendingPitchDelta = 0f

        // Apply upward "CAPA" drag lift
        val liftNow = pendingCapaLift
        pendingCapaLift = 0f
        if (liftNow > 0f) {
            player.pitchDeg = (player.pitchDeg + liftNow).coerceIn(-55f, 65f)
        }

        // Reload
        if (player.reloadTimer > 0f) {
            player.reloadTimer -= dt
            if (player.reloadTimer <= 0f) {
                val w = player.weapon
                val needed = w.magazineSize - player.ammoInMag
                val take = if (mode == GameMode.TRAINING_CAPA) needed else needed.coerceAtMost(player.reserveAmmo)
                player.ammoInMag += take
                if (mode != GameMode.TRAINING_CAPA) player.reserveAmmo -= take
                player.reloadTimer = 0f
            }
        }

        // Medkit 3D healing animation + floating green particles
        if (medkitTimer > 0f) {
            player.healAnimActive = true
            player.healPhase += dt * 4.5f
            medkitTimer -= dt
            healSparkleTimer -= dt
            if (healSparkleTimer <= 0f) {
                healSparkleTimer = 0.14f
                val ang = Random.nextFloat() * 6.28f
                particles.add(
                    Particle(
                        x = player.x + cos(ang) * 0.65f,
                        y = player.y + 0.18f,
                        z = player.z + sin(ang) * 0.65f,
                        vx = 0f, vy = 1.9f, vz = 0f,
                        r = 0.22f, g = 0.96f, b = 0.45f,
                        life = 0.65f, maxLife = 0.65f, size = 0.11f, gravityScale = -0.15f
                    )
                )
            }
            if (medkitTimer <= 0f) {
                player.hp = (player.hp + 75).coerceAtMost(player.maxHp)
                if (mode != GameMode.TRAINING_CAPA) medkitCount = (medkitCount - 1).coerceAtLeast(0)
                player.healAnimActive = false
                showHint("+75 HP recuperado!")
                soundEngine.playHeal()
            }
        } else {
            player.healAnimActive = false
        }

        // Revive knocked ally nearby
        reviveCandidateId = -1
        var reviveTarget: Actor? = null
        var bestReviveD = 3.2f
        for (a in actors) {
            if (a.team == Team.ALLY && !a.isPlayer && a.lifeState == LifeState.KNOCKED) {
                val d = dist(player.x, player.z, a.x, a.z)
                if (d < bestReviveD) {
                    bestReviveD = d
                    reviveCandidateId = a.id
                    reviveTarget = a
                }
            }
        }
        if (reviveHeld && reviveTarget != null) {
            player.reviveAnimActive = true
            player.posture = Posture.CROUCHING
            reviveProgress = (reviveProgress + dt / 3.0f).coerceIn(0f, 1f)
            if (reviveProgress >= 1f) {
                reviveTarget.lifeState = LifeState.ALIVE
                reviveTarget.hp = 100
                reviveTarget.posture = Posture.STANDING
                reviveProgress = 0f
                reviveHeld = false
                player.reviveAnimActive = false
                spawnBurst(reviveTarget.x, 1.0f, reviveTarget.z, 0.22f, 0.96f, 0.48f, 14, 3.6f)
                soundEngine.playRevive()
                showHint("${reviveTarget.name} revivido!")
            }
        } else {
            player.reviveAnimActive = false
            reviveProgress = (reviveProgress - dt * 2.5f).coerceAtLeast(0f)
        }

        // Update Gloo / Grenade previews
        if (glooPreviewActive) updateGlooPreviewLocked()
        if (grenadeAiming) updateGrenadeArcLocked()

        // Movement relative to camera yaw
        val inX = moveX
        val inY = if (sprintLocked && abs(moveY) < 0.25f) 1f else moveY
        val mag = sqrt(inX * inX + inY * inY)
        if (mag > 0.08f) {
            if (medkitTimer > 0f && mag > 0.45f) {
                medkitTimer = 0f
                player.healAnimActive = false
                showHint("Kit cancelado!")
            }
            if (reviveHeld && mag > 0.55f) {
                reviveHeld = false
                player.reviveAnimActive = false
                reviveProgress = 0f
            }
            val nx = inX / maxOf(mag, 1f)
            val ny = inY / maxOf(mag, 1f)
            val yawRad = Math.toRadians(player.yawDeg.toDouble())
            val fwdX = sin(yawRad).toFloat()
            val fwdZ = -cos(yawRad).toFloat()
            val rightX = cos(yawRad).toFloat()
            val rightZ = sin(yawRad).toFloat()

            val baseSpeed = 7.4f * (1f - player.weapon.moveSpeedPenalty) * player.posture.moveScale *
                (if (isScoped) 0.68f else 1f) * (if (sprintLocked) 1.18f else 1f)
            val dx = (fwdX * ny + rightX * nx) * baseSpeed * dt
            val dz = (fwdZ * ny + rightZ * nx) * baseSpeed * dt
            moveActorWithCollision(player, dx, dz)
            player.moveVelX = nx
            player.moveVelZ = ny
            player.isMoving = true
            player.walkPhase += dt * (if (sprintLocked) 12.5f else 9.0f)
        } else {
            player.moveVelX = 0f
            player.moveVelZ = 0f
            player.isMoving = false
        }

        // Gravity & ramps
        applyGravity(player, dt)

        // Aim Assist ("Mira Grudar") calculation
        updateAimAssist(dt, liftNow)

        // Firing (or planting gloo wall when preview is active!)
        if (player.fireCooldown > 0f) player.fireCooldown -= dt
        if (player.muzzleFlashTimer > 0f) player.muzzleFlashTimer -= dt
        if (player.hitFlashTimer > 0f) player.hitFlashTimer -= dt

        val wantsFire = if (player.weapon.automatic) fireHeld else fireQueued
        if (glooPreviewActive && fireQueued) {
            fireQueued = false
            placeGlooWall(crouchAfter = false)
            return
        }
        fireQueued = false
        if (wantsFire && !glooPreviewActive && phase == MatchPhase.ACTIVE && player.fireCooldown <= 0f && player.reloadTimer <= 0f) {
            if (player.ammoInMag > 0) {
                if (medkitTimer > 0f) { medkitTimer = 0f; player.healAnimActive = false }
                fireWeapon(player, isPlayerShot = true)
            } else {
                reload()
            }
        }
    }

    private fun updateAimAssist(dt: Float, upwardCapaLift: Float) {
        isLockedOnEnemy = false
        isLockedOnHead = false
        lockedEnemyId = -1

        val w = player.weapon
        val assistActive = when (settings.aimMode) {
            AimMode.DEFAULT -> true
            AimMode.PRECISION_SCOPE -> !isScoped
            AimMode.FULL_CONTROL -> false
        }

        val rayOrigin = getAimOrigin()
        val dir = forwardVector(player.yawDeg, player.pitchDeg)

        // Always compute whether crosshair is strictly over head/chest for red reticle feedback
        val directHit = findEnemyRayHit(rayOrigin.first, rayOrigin.second, rayOrigin.third, dir.first, dir.second, dir.third, w.range)
        if (directHit != null) {
            isLockedOnEnemy = true
            isLockedOnHead = directHit.isHeadshot
            lockedEnemyId = directHit.target.id
        }

        if (!assistActive || phase != MatchPhase.ACTIVE) return

        // Find best enemy inside aim-assist cone
        val coneDeg = w.aimAssistConeDeg + if (isScoped) 2.2f else 0f
        var bestEnemy: Actor? = null
        var bestAngle = coneDeg
        var bestYawErr = 0f
        var bestPitchChestErr = 0f
        var bestPitchHeadErr = 0f

        for (e in actors) {
            if (e.team == Team.ALLY || e.lifeState == LifeState.ELIMINATED) continue
            val tx = e.x - rayOrigin.first
            val tz = e.z - rayOrigin.third
            val horiz = sqrt(tx * tx + tz * tz).coerceAtLeast(0.5f)
            if (horiz > w.range) continue

            val distWall = wallOrGlooHitDist(
                rayOrigin.first, rayOrigin.second, rayOrigin.third,
                tx / horiz, (e.chestY - rayOrigin.second) / horiz, tz / horiz,
                horiz - 0.35f
            )
            if (distWall < horiz - 0.55f) continue

            val targetYaw = Math.toDegrees(atan2(tx.toDouble(), (-tz).toDouble())).toFloat()
            val targetChestPitch = Math.toDegrees(atan2((e.chestY - rayOrigin.second).toDouble(), horiz.toDouble())).toFloat()
            val targetHeadPitch = Math.toDegrees(atan2((e.headY - rayOrigin.second).toDouble(), horiz.toDouble())).toFloat()

            val yawErr = wrapAngle(targetYaw - player.yawDeg)
            val pitchErr = targetChestPitch - player.pitchDeg
            val ang = sqrt(yawErr * yawErr + pitchErr * pitchErr)
            if (ang < bestAngle) {
                bestAngle = ang
                bestEnemy = e
                bestYawErr = yawErr
                bestPitchChestErr = pitchErr
                bestPitchHeadErr = targetHeadPitch - player.pitchDeg
            }
        }

        if (bestEnemy != null) {
            isLockedOnEnemy = true
            lockedEnemyId = bestEnemy.id

            // Horizontal "grude": smoothly tracks enemy chest sideways!
            val pullStrength = if (fireHeld || isScoped) 9.5f else 5.0f
            player.yawDeg += bestYawErr * (pullStrength * dt).coerceAtMost(0.55f)

            // Vertical logic: chest lock normally, snaps cleanly toward HEAD during "Subir Capa" upward drag!
            if (upwardCapaLift > 0.35f || (capaLiftDecay > 0f && fireDragActive)) {
                val headAssist = (settings.capaDragBoost / 100f).coerceIn(0.6f, 1.8f) * 9.0f
                player.pitchDeg = (player.pitchDeg + bestPitchHeadErr * (headAssist * dt).coerceAtMost(0.45f))
                    .coerceIn(-55f, 65f)
                if (abs(bestPitchHeadErr) < 1.8f) isLockedOnHead = true
            } else {
                player.pitchDeg = (player.pitchDeg + bestPitchChestErr * (pullStrength * 0.85f * dt).coerceAtMost(0.42f))
                    .coerceIn(-55f, 65f)
            }
        }
    }

    private fun fireWeapon(shooter: Actor, isPlayerShot: Boolean) {
        val w = shooter.weapon
        shooter.ammoInMag = (shooter.ammoInMag - 1).coerceAtLeast(0)
        shooter.fireCooldown = w.fireRateSeconds
        shooter.muzzleFlashTimer = 0.06f
        shooter.recoilKick = 1.0f

        if (isPlayerShot) {
            if (mode == GameMode.TRAINING_CAPA) trainingShots++
            recoilPitchKick = (recoilPitchKick + (if (w.category == com.example.data.WeaponCategory.SHOTGUN) 1.8f else 0.7f)).coerceAtMost(3.2f)
            screenShake = (screenShake + if (w.category == com.example.data.WeaponCategory.SNIPER) 0.55f else 0.14f).coerceAtMost(0.75f)
            soundEngine.playShot(w.category, 1.0f)
        } else {
            val d = dist(shooter.x, shooter.z, player.x, player.z)
            val vol = (1f - d / 42f).coerceIn(0.08f, 0.55f)
            soundEngine.playShot(w.category, vol)
        }

        val origin = if (isPlayerShot) getAimOrigin() else Triple(shooter.x, shooter.headY - 0.1f, shooter.z)
        val muzzlePos = Triple(
            shooter.x + sin(Math.toRadians(shooter.yawDeg.toDouble())).toFloat() * 0.65f,
            shooter.chestY + 0.18f,
            shooter.z - cos(Math.toRadians(shooter.yawDeg.toDouble())).toFloat() * 0.65f
        )

        var anyHeadshot = false
        for (p in 0 until w.pellets) {
            val spreadScale = if (isPlayerShot && isScoped) 0.25f else if (isPlayerShot) 0.65f else 1.85f
            val sx = (Random.nextFloat() * 2f - 1f) * w.spreadDeg * spreadScale
            val sy = (Random.nextFloat() * 2f - 1f) * w.spreadDeg * spreadScale
            val dir = forwardVector(shooter.yawDeg + sx, shooter.pitchDeg + sy)
            val wallDist = wallOrGlooHitDist(origin.first, origin.second, origin.third, dir.first, dir.second, dir.third, w.range)

            // Check gloo wall damage separately
            val glooHit = findGlooHit(origin.first, origin.second, origin.third, dir.first, dir.second, dir.third, w.range)
            if (glooHit != null && glooHit.second <= wallDist + 0.05f) {
                glooHit.first.hp -= w.bodyDamage * 0.9f
                val hx = origin.first + dir.first * glooHit.second
                val hy = origin.second + dir.second * glooHit.second
                val hz = origin.third + dir.third * glooHit.second
                spawnBurst(hx, hy, hz, 0.55f, 0.88f, 1.0f, 5, 3.0f)
                tracers.add(BulletTracer(muzzlePos.first, muzzlePos.second, muzzlePos.third, hx, hy, hz, fromPlayer = isPlayerShot))
                if (glooHit.first.hp <= 0f) {
                    spawnBurst(glooHit.first.x, glooHit.first.y + 1.0f, glooHit.first.z, 0.65f, 0.92f, 1f, 14, 5.5f)
                    glooWalls.remove(glooHit.first)
                }
                continue
            }

            val hit = findActorRayHit(origin.first, origin.second, origin.third, dir.first, dir.second, dir.third, wallDist, shooter.team)
            if (hit != null) {
                val hx = origin.first + dir.first * hit.dist
                val hy = origin.second + dir.second * hit.dist
                val hz = origin.third + dir.third * hit.dist
                applyDamage(shooter, hit.target, w, hit.isHeadshot, hx, hy, hz)
                if (hit.isHeadshot) anyHeadshot = true
                tracers.add(BulletTracer(muzzlePos.first, muzzlePos.second, muzzlePos.third, hx, hy, hz, isHeadshot = hit.isHeadshot, fromPlayer = isPlayerShot))
            } else {
                val ex = origin.first + dir.first * wallDist
                val ey = origin.second + dir.second * wallDist
                val ez = origin.third + dir.third * wallDist
                if (wallDist < w.range - 0.1f) {
                    spawnBurst(ex, ey, ez, 0.85f, 0.78f, 0.65f, 3, 2.5f)
                }
                tracers.add(BulletTracer(muzzlePos.first, muzzlePos.second, muzzlePos.third, ex, ey, ez, fromPlayer = isPlayerShot))
            }
        }

        if (isPlayerShot && anyHeadshot) {
            capaFlashAlpha = 0.85f
            screenShake = (screenShake + 0.28f).coerceAtMost(0.85f)
        }
    }

    private fun applyDamage(
        attacker: Actor,
        target: Actor,
        weapon: WeaponSpec,
        isHeadshot: Boolean,
        hx: Float,
        hy: Float,
        hz: Float
    ) {
        if (target.lifeState == LifeState.ELIMINATED) return

        // Base damage with armor mitigation
        var dmg = if (isHeadshot) weapon.headDamage else weapon.bodyDamage
        if (isHeadshot && target.helmetLevel > 0 && target.helmetArmor > 0) {
            val reduction = if (target.helmetLevel >= 3) 0.34f else 0.22f
            val absorbed = (dmg * reduction).toInt()
            target.helmetArmor = (target.helmetArmor - absorbed / 2).coerceAtLeast(0)
            dmg = (dmg - absorbed).coerceAtLeast(15)
        } else if (!isHeadshot && target.vestLevel > 0 && target.vestArmor > 0) {
            val reduction = if (target.vestLevel >= 3) 0.36f else 0.24f
            val absorbed = (dmg * reduction).toInt()
            target.vestArmor = (target.vestArmor - absorbed / 2).coerceAtLeast(0)
            dmg = (dmg - absorbed).coerceAtLeast(8)
        }

        // Fair bot damage vs player so fights feel exciting and skill-based
        if (target.isPlayer && !attacker.isPlayer) {
            dmg = (dmg * 0.42f).toInt().coerceAtLeast(6)
        }

        target.hp = (target.hp - dmg).coerceAtLeast(0)
        target.hitFlashTimer = 0.14f

        if (isHeadshot) {
            spawnBurst(hx, hy, hz, 1.0f, 0.22f, 0.18f, 10, 4.8f)
            spawnBurst(hx, hy, hz, 1.0f, 0.85f, 0.25f, 5, 3.6f)
        } else {
            spawnBurst(hx, hy, hz, 1.0f, 0.9f, 0.55f, 4, 2.8f)
        }

        if (attacker.isPlayer) {
            matchDamage += dmg
            hitmarkerAlpha = 1.0f
            hitmarkerHeadshot = isHeadshot
            popups.add(PopupInternal(nextPopupId++, target.x, target.headY + 0.35f, target.z, dmg, isHeadshot, 0.85f, 0.85f))
            if (isHeadshot) {
                soundEngine.playHeadshot()
                if (mode == GameMode.TRAINING_CAPA) trainingHeadshots++
            } else {
                soundEngine.playBodyHit()
            }
        }

        if (target.isPlayer) {
            damageVignetteAlpha = 0.72f
            val dx = attacker.x - player.x
            val dz = attacker.z - player.z
            val attackerAngle = Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat()
            hurtDirectionDeg = wrapAngle(attackerAngle - player.yawDeg)
            hurtDirTimer = 0.95f
        }

        if (target.hp <= 0) {
            if (target.isTrainingDummy) {
                if (attacker.isPlayer) {
                    if (isHeadshot) trainingStreak++ else trainingStreak = 0
                    matchKills++
                    if (isHeadshot) matchHeadshots++
                    soundEngine.playKill(isHeadshot)
                    pushKillFeed(attacker, target, weapon.name, isHeadshot)
                }
                // Respawn training target immediately!
                target.hp = target.maxHp
                target.x = target.strafeOriginX
                spawnBurst(target.x, 1.2f, target.z, 0.35f, 0.85f, 1.0f, 10, 4.0f)
                return
            }

            if (target.lifeState == LifeState.ALIVE) {
                // Knockdown first if team still has another alive member; else direct eliminate
                val hasAliveTeammate = actors.any { it.team == target.team && it.id != target.id && it.lifeState == LifeState.ALIVE }
                if (hasAliveTeammate && !target.isPlayer) {
                    target.lifeState = LifeState.KNOCKED
                    target.hp = 85
                    target.bleedTimer = 14f
                    target.posture = Posture.PRONE
                } else {
                    target.lifeState = LifeState.ELIMINATED
                    target.posture = Posture.PRONE
                }
                if (attacker.isPlayer) {
                    matchKills++
                    roundKills++
                    cash += 300
                    if (isHeadshot) {
                        matchHeadshots++
                        roundHeadshots++
                        cash += 200
                        showHint("CAPA! +$500")
                    }
                    soundEngine.playKill(isHeadshot)
                }
                pushKillFeed(attacker, target, weapon.name, isHeadshot)
            } else {
                target.lifeState = LifeState.ELIMINATED
                if (attacker.isPlayer) {
                    soundEngine.playBodyHit()
                }
            }
        }
    }

    private fun pushKillFeed(killer: Actor, victim: Actor, weaponName: String, isHeadshot: Boolean) {
        killFeed.add(0, KillEntryInternal(nextKillId++, killer.name, victim.name, weaponName, isHeadshot, killer.team))
        if (killFeed.size > 4) killFeed.removeAt(killFeed.lastIndex)
    }

    private fun updateBots(dt: Float) {
        for (b in actors) {
            if (b.isPlayer) continue
            if (b.hitFlashTimer > 0f) b.hitFlashTimer -= dt
            if (b.muzzleFlashTimer > 0f) b.muzzleFlashTimer -= dt

            if (b.lifeState == LifeState.KNOCKED) {
                b.bleedTimer -= dt
                if (b.bleedTimer <= 0f) b.lifeState = LifeState.ELIMINATED
                continue
            }
            if (b.lifeState == LifeState.ELIMINATED) continue

            if (b.isTrainingDummy) {
                if (b.strafeAmp > 0f) {
                    b.walkPhase += dt * b.strafeSpeed
                    val nextX = b.strafeOriginX + sin(b.walkPhase) * b.strafeAmp
                    b.isMoving = abs(nextX - b.x) > 0.001f
                    b.x = nextX
                }
                // Face player
                b.yawDeg = Math.toDegrees(atan2((player.x - b.x).toDouble(), (-(player.z - b.z)).toDouble())).toFloat()
                continue
            }

            if (phase != MatchPhase.ACTIVE) {
                b.isMoving = false
                continue
            }

            if (b.fireCooldown > 0f) b.fireCooldown -= dt
            if (b.reloadTimer > 0f) {
                b.reloadTimer -= dt
                if (b.reloadTimer <= 0f) b.ammoInMag = b.weapon.magazineSize
            }

            // Pick closest visible enemy
            var target: Actor? = null
            var bestD = 999f
            for (o in actors) {
                if (o.team == b.team || o.lifeState == LifeState.ELIMINATED) continue
                val d = dist(b.x, b.z, o.x, o.z)
                if (d < bestD) {
                    bestD = d
                    target = o
                }
            }

            b.aiStrafeTimer -= dt
            if (b.aiStrafeTimer <= 0f) {
                b.aiStrafeDir = if (Random.nextBoolean()) 1f else -1f
                b.aiStrafeTimer = 1.1f + Random.nextFloat() * 1.4f
                if (bestD < 18f && Random.nextFloat() < 0.25f) {
                    b.posture = Posture.CROUCHING
                } else {
                    b.posture = Posture.STANDING
                }
            }

            // Stay inside safe zone
            val distFromZone = dist(b.x, b.z, ClockTowerMap.ZONE_CENTER_X, ClockTowerMap.ZONE_CENTER_Z)
            val needZoneMove = distFromZone > zoneRadius - 2.5f

            if (target != null) {
                val dx = target.x - b.x
                val dz = target.z - b.z
                val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1f)
                val targetYaw = Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat()
                val diff = wrapAngle(targetYaw - b.yawDeg)
                b.yawDeg += diff * (dt * 6f).coerceAtMost(0.6f)
                val dy = target.chestY - (b.headY - 0.1f)
                b.pitchDeg = Math.toDegrees(atan2(dy.toDouble(), d.toDouble())).toFloat()

                val lineBlocked = wallOrGlooHitDist(
                    b.x, b.chestY, b.z,
                    dx / d, dy / d, dz / d,
                    d - 0.5f
                ) < d - 0.7f

                val moveSpeed = 3.85f * b.posture.moveScale
                var mx = 0f
                var mz = 0f
                if (needZoneMove) {
                    val zx = -b.x; val zz = -b.z
                    val zl = sqrt(zx * zx + zz * zz).coerceAtLeast(0.1f)
                    mx = zx / zl * moveSpeed * dt
                    mz = zz / zl * moveSpeed * dt
                } else if (d > 11f || lineBlocked) {
                    mx = (dx / d) * moveSpeed * dt + (-dz / d) * b.aiStrafeDir * moveSpeed * 0.45f * dt
                    mz = (dz / d) * moveSpeed * dt + (dx / d) * b.aiStrafeDir * moveSpeed * 0.45f * dt
                } else {
                    mx = (-dz / d) * b.aiStrafeDir * moveSpeed * 0.7f * dt
                    mz = (dx / d) * b.aiStrafeDir * moveSpeed * 0.7f * dt
                }

                moveActorWithCollision(b, mx, mz)
                b.isMoving = true
                b.walkPhase += dt * 7.8f
                applyGravity(b, dt)

                // Shoot bursts when line of sight is open
                if (!lineBlocked && d < b.weapon.range * 0.9f && abs(diff) < 18f) {
                    b.aiBurstTimer -= dt
                    if (b.aiBurstTimer <= 0f && b.fireCooldown <= 0f && b.reloadTimer <= 0f) {
                        if (b.ammoInMag <= 0) {
                            b.reloadTimer = b.weapon.reloadSeconds
                        } else {
                            fireWeapon(b, isPlayerShot = false)
                            b.aiBurstTimer = if (b.team == Team.ENEMY) 0.24f + Random.nextFloat() * 0.35f else 0.3f + Random.nextFloat() * 0.4f
                        }
                    }
                }
            }
        }
    }

    private fun updateZone(dt: Float) {
        if (mode != GameMode.CLASH_SQUAD || phase != MatchPhase.ACTIVE) return
        phaseTimer -= dt
        if (phaseTimer < 50f) {
            zoneShrinking = true
            zoneRadius = (zoneRadius - dt * 0.62f).coerceAtLeast(5.5f)
        }
        // Damage outside zone
        for (a in actors) {
            if (a.lifeState == LifeState.ELIMINATED) continue
            val d = dist(a.x, a.z, ClockTowerMap.ZONE_CENTER_X, ClockTowerMap.ZONE_CENTER_Z)
            if (d > zoneRadius) {
                if (Random.nextFloat() < dt * 1.4f) {
                    a.hp = (a.hp - 6).coerceAtLeast(0)
                    if (a.isPlayer) damageVignetteAlpha = 0.55f
                    if (a.hp <= 0) a.lifeState = LifeState.ELIMINATED
                }
            }
        }
    }

    private fun checkRoundState(dt: Float) {
        when (phase) {
            MatchPhase.BUY_PHASE -> {
                phaseTimer -= dt
                if (phaseTimer <= 0f) {
                    phase = MatchPhase.ACTIVE
                    phaseTimer = 75f
                    showHint("VALENDO! Puxe capa nos inimigos!")
                }
            }
            MatchPhase.ACTIVE -> {
                val alliesAlive = actors.count { it.team == Team.ALLY && it.lifeState == LifeState.ALIVE }
                val enemiesAlive = actors.count { it.team == Team.ENEMY && it.lifeState == LifeState.ALIVE }
                if (enemiesAlive == 0 || alliesAlive == 0 || phaseTimer <= 0f) {
                    val allyWin = enemiesAlive == 0 || (phaseTimer <= 0f && alliesAlive >= enemiesAlive)
                    finishRound(if (allyWin) Team.ALLY else Team.ENEMY)
                }
            }
            MatchPhase.ROUND_END -> {
                phaseTimer -= dt
                if (phaseTimer <= 0f) {
                    if (allyRoundsWon >= maxRoundsToWin || enemyRoundsWon >= maxRoundsToWin) {
                        phase = MatchPhase.MATCH_OVER
                        matchWon = allyRoundsWon >= maxRoundsToWin
                        if (!matchRecorded) {
                            matchRecorded = true
                            if (matchWon) soundEngine.playVictory() else soundEngine.playDefeat()
                            onMatchFinished(matchWon, matchKills, matchHeadshots, matchDamage, allyRoundsWon)
                        }
                    } else {
                        roundNumber++
                        startClashRound()
                    }
                }
            }
            MatchPhase.MATCH_OVER -> Unit
        }
    }

    private fun finishRound(winner: Team) {
        phase = MatchPhase.ROUND_END
        phaseTimer = 3.6f
        val earned = if (winner == Team.ALLY) {
            allyRoundsWon++
            soundEngine.playVictory()
            1600 + roundKills * 250 + roundHeadshots * 150
        } else {
            enemyRoundsWon++
            soundEngine.playDefeat()
            1100 + roundKills * 250
        }
        cash += earned
        roundSummary = RoundSummary(
            roundNumber = roundNumber,
            winner = winner,
            killsThisRound = roundKills,
            headshotsThisRound = roundHeadshots,
            cashEarned = earned,
            reason = if (winner == Team.ALLY) "Esquadrão inimigo eliminado!" else "Seu esquadrão foi eliminado"
        )
    }

    private fun updateGrenades(dt: Float) {
        val gIt = grenades.iterator()
        while (gIt.hasNext()) {
            val g = gIt.next()
            g.fuseTimer -= dt
            g.spinAngle += dt * 420f
            val bucket = (g.fuseTimer * 4f).toInt()
            if (g.fuseTimer < 1.3f && bucket != g.lastBeepBucket && g.fuseTimer > 0f) {
                g.lastBeepBucket = bucket
                soundEngine.playBeep()
            }

            // Gravity & bounce physics
            g.vy -= 18.0f * dt
            val nx = g.x + g.vx * dt
            val ny = g.y + g.vy * dt
            val nz = g.z + g.vz * dt

            // Bounce off perimeter or building walls
            if (collides(nx, g.y, g.z, 0.22f)) {
                g.vx = -g.vx * 0.48f
                soundEngine.playBounce()
            } else {
                g.x = nx
            }
            if (collides(g.x, g.y, nz, 0.22f)) {
                g.vz = -g.vz * 0.48f
                soundEngine.playBounce()
            } else {
                g.z = nz
            }

            val floor = ClockTowerMap.floorHeightAt(g.x, g.y, g.z)
            if (ny <= floor + 0.14f) {
                g.y = floor + 0.14f
                if (abs(g.vy) > 1.8f) {
                    g.vy = -g.vy * 0.42f
                    g.vx *= 0.72f
                    g.vz *= 0.72f
                    soundEngine.playBounce()
                } else {
                    g.vy = 0f
                    g.vx *= 0.85f
                    g.vz *= 0.85f
                }
            } else {
                g.y = ny
            }

            if (g.fuseTimer <= 0f) {
                detonateGrenade(g)
                gIt.remove()
            }
        }

        val exIt = explosions.iterator()
        while (exIt.hasNext()) {
            val e = exIt.next()
            e.age += dt
            if (e.age >= e.maxAge) exIt.remove()
        }
    }

    private fun detonateGrenade(g: Grenade) {
        soundEngine.playExplosion()
        explosions.add(ExplosionFx(g.x, g.y + 0.2f, g.z))
        spawnBurst(g.x, g.y + 0.5f, g.z, 1.0f, 0.45f, 0.10f, 22, 8.5f)
        spawnBurst(g.x, g.y + 0.6f, g.z, 1.0f, 0.90f, 0.30f, 14, 6.0f)
        spawnBurst(g.x, g.y + 0.9f, g.z, 0.30f, 0.28f, 0.26f, 12, 4.2f)

        val dPlayer = dist(player.x, player.z, g.x, g.z)
        if (dPlayer < 16f) screenShake = (screenShake + (1f - dPlayer / 16f) * 0.95f).coerceAtMost(1.2f)

        val blastRadius = 6.2f
        val owner = actors.firstOrNull { it.id == g.ownerId } ?: player
        for (a in actors) {
            if (a.lifeState == LifeState.ELIMINATED) continue
            val d = dist(a.x, a.z, g.x, g.z)
            if (d <= blastRadius && (a.team != g.ownerTeam || a.isTrainingDummy)) {
                val falloff = (1f - d / blastRadius).coerceIn(0.25f, 1f)
                val fakeSpec = WeaponSpec(
                    id = "granada", name = "Granada", category = com.example.data.WeaponCategory.AR,
                    price = 0, bodyDamage = (195 * falloff).toInt(), headshotMultiplier = 1f,
                    fireRateSeconds = 1f, magazineSize = 1, reloadSeconds = 1f, range = 10f,
                    spreadDeg = 0f, moveSpeedPenalty = 0f, aimAssistConeDeg = 0f, defaultScope = ScopeType.NONE
                )
                applyDamage(owner, a, fakeSpec, isHeadshot = false, a.x, a.chestY, a.z)
            }
        }
        // Damage nearby gloo walls
        val gIt = glooWalls.iterator()
        while (gIt.hasNext()) {
            val w = gIt.next()
            if (dist(w.x, w.z, g.x, g.z) < 4.5f) {
                w.hp -= 190f
                if (w.hp <= 0f) {
                    spawnBurst(w.x, w.y + 1.0f, w.z, 0.65f, 0.92f, 1f, 14, 5.5f)
                    gIt.remove()
                }
            }
        }
    }

    private fun updateActorPoses(dt: Float) {
        val blendSpeed = (dt * 11f).coerceAtMost(1f)
        for (a in actors) {
            val targetCrouch = if (a.posture == Posture.CROUCHING || a.reviveAnimActive || a.healAnimActive) 1f else 0f
            val targetProne = if (a.posture == Posture.PRONE || a.lifeState == LifeState.KNOCKED) 1f else 0f
            a.crouchBlend += (targetCrouch - a.crouchBlend) * blendSpeed
            a.proneBlend += (targetProne - a.proneBlend) * blendSpeed
            a.recoilKick = (a.recoilKick - dt * 8.5f).coerceAtLeast(0f)
            if (a.throwAnimTimer > 0f) a.throwAnimTimer = (a.throwAnimTimer - dt).coerceAtLeast(0f)

            val targetRoll = if (a.isPlayer) -a.moveVelX * 7.5f else if (a.isMoving) a.aiStrafeDir * 4.5f else 0f
            val targetPitch = if (a.isMoving && sprintLocked && a.isPlayer) 10f else if (a.isMoving) 5.5f else 0f
            a.leanRoll += (targetRoll - a.leanRoll) * (dt * 9f).coerceAtMost(1f)
            a.leanPitch += (targetPitch - a.leanPitch) * (dt * 9f).coerceAtMost(1f)
        }
    }

    private fun updateEffects(dt: Float) {
        val tIt = tracers.iterator()
        while (tIt.hasNext()) {
            val t = tIt.next()
            t.life -= dt
            if (t.life <= 0f) tIt.remove()
        }

        val pIt = particles.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            p.life -= dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.vy -= 9.8f * p.gravityScale * dt
            if (p.life <= 0f) pIt.remove()
        }

        val popIt = popups.iterator()
        while (popIt.hasNext()) {
            val p = popIt.next()
            p.life -= dt
            p.worldY += dt * (if (p.isHeadshot) 1.55f else 1.05f)
            if (p.life <= 0f) popIt.remove()
        }

        val kfIt = killFeed.iterator()
        while (kfIt.hasNext()) {
            val k = kfIt.next()
            k.life -= dt
            if (k.life <= 0f) kfIt.remove()
        }
    }

    private fun updateCamera(dt: Float) {
        val effectivePitch = (player.pitchDeg + recoilPitchKick).coerceIn(-55f, 68f)
        val yawRad = Math.toRadians(player.yawDeg.toDouble())
        val pitchRad = Math.toRadians(effectivePitch.toDouble())
        val fwdX = (sin(yawRad) * cos(pitchRad)).toFloat()
        val fwdY = sin(pitchRad).toFloat()
        val fwdZ = (-cos(yawRad) * cos(pitchRad)).toFloat()
        val rightX = cos(yawRad).toFloat()
        val rightZ = sin(yawRad).toFloat()

        val targetFov = if (isScoped) player.weapon.defaultScope.fov else 62f
        camFov += (targetFov - camFov) * (dt * 12f).coerceAtMost(1f)

        val shoulder = if (isScoped) 0.10f else 0.78f
        val backDist = if (isScoped) 0.25f else 4.15f
        val eyeX = player.x + rightX * shoulder
        val eyeY = player.eyeY + if (isScoped) 0.04f else 0.22f
        val eyeZ = player.z + rightZ * shoulder

        val desiredX = eyeX - fwdX * backDist
        val desiredY = (eyeY - fwdY * backDist).coerceAtLeast(0.45f)
        val desiredZ = eyeZ - fwdZ * backDist

        // Prevent camera clipping inside walls
        val wallHit = ClockTowerMap.nearestWallHitDist(
            eyeX, eyeY, eyeZ,
            (desiredX - eyeX) / backDist,
            (desiredY - eyeY) / backDist,
            (desiredZ - eyeZ) / backDist,
            backDist
        )
        val safeDist = (wallHit - 0.35f).coerceAtLeast(0.25f)
        val shakeX = if (screenShake > 0f) (Random.nextFloat() * 2f - 1f) * screenShake * 0.18f else 0f
        val shakeY = if (screenShake > 0f) (Random.nextFloat() * 2f - 1f) * screenShake * 0.18f else 0f

        camX = eyeX - fwdX * safeDist + shakeX
        camY = (eyeY - fwdY * safeDist + shakeY).coerceAtLeast(0.35f)
        camZ = eyeZ - fwdZ * safeDist
        camTargetX = eyeX + fwdX * 30f
        camTargetY = eyeY + fwdY * 30f
        camTargetZ = eyeZ + fwdZ * 30f
    }

    private fun getAimOrigin(): Triple<Float, Float, Float> {
        val yawRad = Math.toRadians(player.yawDeg.toDouble())
        val rightX = cos(yawRad).toFloat()
        val rightZ = sin(yawRad).toFloat()
        val shoulder = if (isScoped) 0.05f else 0.55f
        return Triple(player.x + rightX * shoulder, player.eyeY + 0.06f, player.z + rightZ * shoulder)
    }

    private data class ActorHit(val target: Actor, val dist: Float, val isHeadshot: Boolean)

    private fun findEnemyRayHit(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float
    ): ActorHit? {
        val wallD = wallOrGlooHitDist(ox, oy, oz, dx, dy, dz, maxDist)
        return findActorRayHit(ox, oy, oz, dx, dy, dz, wallD, Team.ALLY)
    }

    private fun findActorRayHit(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float,
        shooterTeam: Team
    ): ActorHit? {
        var best: ActorHit? = null
        for (a in actors) {
            if (a.team == shooterTeam || a.lifeState == LifeState.ELIMINATED) continue
            // 1) Head hitbox (generous sphere for crisp Free Fire capa feel!)
            val headT = raySphere(ox, oy, oz, dx, dy, dz, a.x, a.headY, a.z, 0.36f)
            if (headT != null && headT < maxDist && (best == null || headT < best.dist)) {
                best = ActorHit(a, headT, true)
                continue
            }
            // 2) Torso hitbox
            val bodyBox = AabbBox(a.x - 0.38f, a.y + 0.1f, a.z - 0.38f, a.x + 0.38f, a.headY - 0.16f, a.z + 0.38f)
            val bodyT = ClockTowerMap.rayIntersectAabb(ox, oy, oz, dx, dy, dz, bodyBox, maxDist)
            if (bodyT != null && (best == null || bodyT < best.dist)) {
                best = ActorHit(a, bodyT, false)
            }
        }
        return best
    }

    private fun wallOrGlooHitDist(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float
    ): Float {
        var best = ClockTowerMap.nearestWallHitDist(ox, oy, oz, dx, dy, dz, maxDist)
        val gHit = findGlooHit(ox, oy, oz, dx, dy, dz, best)
        if (gHit != null && gHit.second < best) best = gHit.second
        return best
    }

    private fun findGlooHit(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float
    ): Pair<GlooWall, Float>? {
        var best: Pair<GlooWall, Float>? = null
        for (g in glooWalls) {
            val box = AabbBox(g.x - 1.5f, g.y, g.z - 1.0f, g.x + 1.5f, g.y + 2.35f, g.z + 1.0f)
            val t = ClockTowerMap.rayIntersectAabb(ox, oy, oz, dx, dy, dz, box, best?.second ?: maxDist)
            if (t != null) {
                // Transform hit into local gloo plane for accurate curved wall feel
                val lx = (ox + dx * t) - g.x
                val lz = (oz + dz * t) - g.z
                val localX = lx * g.cosY + lz * g.sinY
                val localZ = -lx * g.sinY + lz * g.cosY
                if (abs(localX) <= 1.95f && abs(localZ) <= 0.72f) {
                    best = Pair(g, t)
                }
            }
        }
        return best
    }

    private fun raySphere(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        cx: Float, cy: Float, cz: Float,
        r: Float
    ): Float? {
        val fx = ox - cx
        val fy = oy - cy
        val fz = oz - cz
        val b = 2f * (fx * dx + fy * dy + fz * dz)
        val c = fx * fx + fy * fy + fz * fz - r * r
        val disc = b * b - 4f * c
        if (disc < 0f) return null
        val t = (-b - sqrt(disc)) * 0.5f
        return if (t >= 0f) t else null
    }

    private fun moveActorWithCollision(actor: Actor, dx: Float, dz: Float) {
        val r = 0.44f
        val tryX = (actor.x + dx).coerceIn(-ClockTowerMap.HALF_SIZE + 1.5f, ClockTowerMap.HALF_SIZE - 1.5f)
        if (!collides(tryX, actor.y, actor.z, r)) actor.x = tryX
        val tryZ = (actor.z + dz).coerceIn(-ClockTowerMap.HALF_SIZE + 1.5f, ClockTowerMap.HALF_SIZE - 1.5f)
        if (!collides(actor.x, actor.y, tryZ, r)) actor.z = tryZ
    }

    private fun collides(x: Float, y: Float, z: Float, r: Float): Boolean {
        for (b in ClockTowerMap.colliders) {
            if (y + 1.5f <= b.minY || y + 0.55f >= b.maxY) continue
            if (x + r > b.minX && x - r < b.maxX && z + r > b.minZ && z - r < b.maxZ) {
                return true
            }
        }
        for (g in glooWalls) {
            if (y + 1.2f > g.y + 2.2f) continue
            val lx = x - g.x
            val lz = z - g.z
            val localX = lx * g.cosY + lz * g.sinY
            val localZ = -lx * g.sinY + lz * g.cosY
            if (abs(localX) < 1.85f && abs(localZ) < 0.65f) return true
        }
        return false
    }

    private fun applyGravity(actor: Actor, dt: Float) {
        val floorY = ClockTowerMap.floorHeightAt(actor.x, actor.y, actor.z)
        if (actor.y > floorY + 0.02f || actor.vy > 0f) {
            actor.vy -= 17.5f * dt
            actor.y += actor.vy * dt
            if (actor.y <= floorY) {
                actor.y = floorY
                actor.vy = 0f
                actor.grounded = true
            } else {
                actor.grounded = false
            }
        } else {
            actor.y = floorY
            actor.vy = 0f
            actor.grounded = true
        }
    }

    private fun spawnBurst(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, count: Int, speed: Float) {
        for (i in 0 until count) {
            if (particles.size > 160) particles.removeAt(0)
            particles.add(
                Particle(
                    x = x, y = y, z = z,
                    vx = (Random.nextFloat() * 2f - 1f) * speed,
                    vy = Random.nextFloat() * speed * 0.9f + 0.8f,
                    vz = (Random.nextFloat() * 2f - 1f) * speed,
                    r = r, g = g, b = b,
                    life = 0.28f + Random.nextFloat() * 0.25f,
                    maxLife = 0.53f,
                    size = 0.11f + Random.nextFloat() * 0.08f
                )
            )
        }
    }

    private fun showHint(msg: String) {
        statusHint = msg
        statusHintTimer = 2.6f
    }

    private fun projectToScreen(wx: Float, wy: Float, wz: Float): Pair<Float, Float>? {
        projTmp[0] = wx; projTmp[1] = wy; projTmp[2] = wz; projTmp[3] = 1f
        val res = FloatArray(4)
        Matrix.multiplyMV(res, 0, vpMatrix, 0, projTmp, 0)
        if (res[3] <= 0.1f) return null
        val nx = (res[0] / res[3]) * 0.5f + 0.5f
        val ny = 0.5f - (res[1] / res[3]) * 0.5f
        if (nx < -0.15f || nx > 1.15f || ny < -0.15f || ny > 1.15f) return null
        return Pair(nx, ny)
    }

    private fun pushSnapshotLocked() {
        val alliesAlive = actors.count { it.team == Team.ALLY && it.lifeState == LifeState.ALIVE }
        val enemiesAlive = actors.count { it.team == Team.ENEMY && it.lifeState == LifeState.ALIVE }

        val uiPopups = popups.mapNotNull { p ->
            val sp = projectToScreen(p.worldX, p.worldY, p.worldZ) ?: return@mapNotNull null
            DamagePopup(
                id = p.id,
                screenX = sp.first,
                screenY = sp.second,
                amount = p.amount,
                isHeadshot = p.isHeadshot,
                alpha = (p.life / p.maxLife).coerceIn(0f, 1f),
                scale = if (p.isHeadshot) 1.25f else 1.0f
            )
        }

        val uiMarkers = actors.filter { !it.isPlayer && it.lifeState != LifeState.ELIMINATED }.mapNotNull { a ->
            val sp = projectToScreen(a.x, a.headY + 0.55f, a.z) ?: return@mapNotNull null
            val d = dist(player.x, player.z, a.x, a.z).toInt()
            val showEnemy = a.team == Team.ENEMY && (a.id == lockedEnemyId || a.hitFlashTimer > 0f || a.hp < a.maxHp || a.lifeState == LifeState.KNOCKED || a.isTrainingDummy)
            if (a.team == Team.ENEMY && !showEnemy && d > 24) return@mapNotNull null
            WorldMarker(
                id = a.id,
                screenX = sp.first,
                screenY = sp.second,
                team = a.team,
                hpRatio = (a.hp.toFloat() / a.maxHp.toFloat()).coerceIn(0f, 1f),
                isKnocked = a.lifeState == LifeState.KNOCKED,
                isLocked = a.id == lockedEnemyId,
                distanceMeters = d,
                name = a.name
            )
        }

        val uiDots = actors.filter { it.lifeState != LifeState.ELIMINATED }.map { a ->
            MinimapDot(
                normX = ((a.x + ClockTowerMap.HALF_SIZE) / (ClockTowerMap.HALF_SIZE * 2f)).coerceIn(0f, 1f),
                normZ = ((a.z + ClockTowerMap.HALF_SIZE) / (ClockTowerMap.HALF_SIZE * 2f)).coerceIn(0f, 1f),
                team = a.team,
                isPlayer = a.isPlayer,
                isKnocked = a.lifeState == LifeState.KNOCKED,
                yawDeg = a.yawDeg
            )
        }

        val w = player.weapon
        snapshot = HudSnapshot(
            phase = phase,
            mode = mode,
            roundNumber = roundNumber,
            maxRoundsToWin = maxRoundsToWin,
            allyRoundsWon = allyRoundsWon,
            enemyRoundsWon = enemyRoundsWon,
            alliesAlive = alliesAlive,
            enemiesAlive = enemiesAlive,
            timerSeconds = phaseTimer.toInt().coerceAtLeast(0),
            zoneShrinking = zoneShrinking,
            outsideZone = dist(player.x, player.z, 0f, 0f) > zoneRadius,
            cash = cash,
            hp = player.hp,
            maxHp = player.maxHp,
            vestLevel = player.vestLevel,
            vestArmor = player.vestArmor,
            helmetLevel = player.helmetLevel,
            helmetArmor = player.helmetArmor,
            glooCount = glooCount,
            glooPreviewActive = glooPreviewActive,
            glooPreviewValid = glooPreviewValid,
            grenadeCount = grenadeCount,
            grenadeAiming = grenadeAiming,
            medkitCount = medkitCount,
            isUsingMedkit = medkitTimer > 0f,
            medkitProgress = if (medkitTimer > 0f) (1f - medkitTimer / 2.6f).coerceIn(0f, 1f) else 0f,
            canReviveAlly = reviveCandidateId != -1,
            reviveAllyName = actors.firstOrNull { it.id == reviveCandidateId }?.name.orEmpty(),
            isReviving = player.reviveAnimActive,
            reviveProgress = reviveProgress,
            posture = player.posture,
            isSprinting = sprintLocked,
            isScoped = isScoped,
            activeScope = if (isScoped) w.defaultScope else ScopeType.NONE,
            isReloading = player.reloadTimer > 0f,
            reloadProgress = if (player.reloadTimer > 0f) (1f - player.reloadTimer / w.reloadSeconds).coerceIn(0f, 1f) else 0f,
            primaryWeaponId = player.primaryWeaponId,
            secondaryWeaponId = player.secondaryWeaponId,
            activeSlot = player.activeSlot,
            ammoInMag = player.ammoInMag,
            maxAmmoInMag = w.magazineSize,
            reserveAmmo = player.reserveAmmo,
            isLockedOnEnemy = isLockedOnEnemy,
            isLockedOnHead = isLockedOnHead,
            capaFlashAlpha = capaFlashAlpha,
            hitmarkerAlpha = hitmarkerAlpha,
            hitmarkerHeadshot = hitmarkerHeadshot,
            damageVignetteAlpha = damageVignetteAlpha,
            hurtDirectionDeg = hurtDirectionDeg,
            matchKills = matchKills,
            matchHeadshots = matchHeadshots,
            matchDamage = matchDamage,
            matchWon = matchWon,
            popups = uiPopups,
            markers = uiMarkers,
            killFeed = killFeed.map { KillFeedEntry(it.id, it.killer, it.victim, it.weaponName, it.isHeadshot, it.killerTeam) },
            minimapDots = uiDots,
            minimapZoneX = 0.5f,
            minimapZoneZ = 0.5f,
            minimapZoneRadius = (zoneRadius / (ClockTowerMap.HALF_SIZE * 2f)).coerceIn(0.05f, 0.55f),
            roundSummary = roundSummary,
            playerKnocked = player.lifeState == LifeState.KNOCKED,
            playerEliminated = player.lifeState == LifeState.ELIMINATED,
            statusHint = statusHint,
            trainingStreak = trainingStreak,
            trainingShots = trainingShots,
            trainingHeadshots = trainingHeadshots
        )
    }

    private fun forwardVector(yawDeg: Float, pitchDeg: Float): Triple<Float, Float, Float> {
        val yr = Math.toRadians(yawDeg.toDouble())
        val pr = Math.toRadians(pitchDeg.toDouble())
        return Triple(
            (sin(yr) * cos(pr)).toFloat(),
            sin(pr).toFloat(),
            (-cos(yr) * cos(pr)).toFloat()
        )
    }

    private fun wrapAngle(a: Float): Float {
        var r = a % 360f
        if (r > 180f) r -= 360f
        if (r < -180f) r += 360f
        return r
    }

    private fun dist(x0: Float, z0: Float, x1: Float, z1: Float): Float {
        val dx = x1 - x0
        val dz = z1 - z0
        return sqrt(dx * dx + dz * dz)
    }
}
