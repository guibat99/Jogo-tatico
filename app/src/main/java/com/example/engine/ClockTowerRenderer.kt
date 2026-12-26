package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.CharacterModelMode
import com.example.data.CharacterModelSettings
import com.example.data.CharacterStyle
import com.example.data.CharacterStyles
import com.example.data.GameMode
import com.example.data.GlbTargetScope
import com.example.data.LifeState
import com.example.data.Team
import com.example.data.WeaponCategory
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

/**
 * Evolved OpenGL ES 2.0 renderer featuring:
 * - Sculpted urban streetwear characters (two-segment articulated arms/legs, sneakers, hair/caps/visors, backpacks)
 * - Multi-piece 3D weapons (receiver, magazine, barrel, stock, scope)
 * - Faceted crystalline Free Fire Gloo Walls + live ground hologram preview
 * - 3D spinning grenades, parabolic arc preview, expanding fireball & shockwave ring
 * - Animated 3D Medkit box + glowing spinning green healing ring
 */
/**
 * Thread-safe bridge carrying parsed CPU GLB models and settings from ViewModel to the GL thread.
 */
class GlbCharacterState {
    @Volatile var settings: CharacterModelSettings = CharacterModelSettings()
    @Volatile var pendingCpuModel: GlbLoader.CpuGlbModel? = null
    @Volatile var version: Int = 0

    fun setModel(cpu: GlbLoader.CpuGlbModel?) {
        pendingCpuModel = cpu
        version++
    }
}

class ClockTowerRenderer(
    private val world: GameWorld,
    private val glbState: GlbCharacterState
) : GLSurfaceView.Renderer {

    private lateinit var shader: LitShaderProgram
    private lateinit var tex: ProceduralTextures

    // Static world meshes
    private lateinit var groundPlazaMesh: GpuMesh
    private lateinit var outerGrassMesh: GpuMesh
    private lateinit var stuccoMesh: GpuMesh
    private lateinit var brickMesh: GpuMesh
    private lateinit var woodMesh: GpuMesh
    private lateinit var roofMesh: GpuMesh
    private lateinit var accentMesh: GpuMesh
    private lateinit var treesMesh: GpuMesh
    private lateinit var clockFacesMesh: GpuMesh
    private lateinit var rampsMesh: GpuMesh

    // Sculpted character & dynamic FX meshes
    private lateinit var unitBoxMesh: GpuMesh
    private lateinit var sphereMesh: GpuMesh
    private lateinit var limbMesh: GpuMesh
    private lateinit var torsoMesh: GpuMesh
    private lateinit var spikyHairMesh: GpuMesh
    private lateinit var sneakerMesh: GpuMesh
    private lateinit var healRingMesh: GpuMesh
    private lateinit var shadowDiscMesh: GpuMesh
    private lateinit var glooWallMesh: GpuMesh
    private lateinit var zoneCylinderMesh: GpuMesh

    // Matrices
    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var aspect = 16f / 9f
    private var lastTimeNs = System.nanoTime()
    private var animTime = 0f

    // Uploaded custom GLB character on GL thread
    private var gpuGlbModel: GlbLoader.GpuGlbModel? = null
    private var uploadedGlbVersion: Int = -1

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.54f, 0.72f, 0.90f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        shader = LitShaderProgram()
        tex = ProceduralTextures()
        buildStaticMeshes()
        buildDynamicUnitMeshes()
        uploadedGlbVersion = -1
        gpuGlbModel = null
        syncGlbModelIfNeeded()
        lastTimeNs = System.nanoTime()
    }

    private fun syncGlbModelIfNeeded() {
        val targetVersion = glbState.version
        if (targetVersion == uploadedGlbVersion) return
        gpuGlbModel?.release()
        gpuGlbModel = null
        val cpu = glbState.pendingCpuModel
        if (cpu != null) {
            gpuGlbModel = runCatching { GlbLoader.uploadToGpu(cpu) }.getOrNull()
        }
        uploadedGlbVersion = targetVersion
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastTimeNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
        lastTimeNs = now
        animTime += dt

        syncGlbModelIfNeeded()
        world.step(dt)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        shader.use()
        GLES20.glUniform3f(shader.uSunDir, 0.58f, 0.72f, 0.38f)
        GLES20.glUniform3f(shader.uFogColor, 0.84f, 0.80f, 0.72f)
        GLES20.glUniform1f(shader.uFogStart, 36f)
        GLES20.glUniform1f(shader.uFogEnd, 114f)
        GLES20.glUniform1f(shader.uUnlit, 0f)
        GLES20.glUniform1f(shader.uAlpha, 1f)
        GLES20.glUniform3f(shader.uColorTint, 1f, 1f, 1f)

        synchronized(world.lock) {
            Matrix.perspectiveM(projMatrix, 0, world.camFov, aspect, 0.2f, 180f)
            Matrix.setLookAtM(
                viewMatrix, 0,
                world.camX, world.camY, world.camZ,
                world.camTargetX, world.camTargetY, world.camTargetZ,
                0f, 1f, 0f
            )
            Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
            world.updateViewProj(vpMatrix)

            // 1. Static Clock Tower Arena
            Matrix.setIdentityM(modelMatrix, 0)
            drawTexturedMesh(outerGrassMesh, tex.grass, 1f, 1f, 1f)
            drawTexturedMesh(groundPlazaMesh, tex.stonePlaza, 1f, 1f, 1f)
            drawTexturedMesh(stuccoMesh, tex.stucco, 1f, 1f, 1f)
            drawTexturedMesh(brickMesh, tex.brickWall, 1f, 1f, 1f)
            drawTexturedMesh(rampsMesh, tex.stonePlaza, 1f, 1f, 1f)
            drawTexturedMesh(woodMesh, tex.woodCrate, 1f, 1f, 1f)
            drawTexturedMesh(roofMesh, tex.terracottaRoof, 1f, 1f, 1f)
            drawTexturedMesh(clockFacesMesh, tex.clockFace, 1f, 1f, 1f)
            drawColoredMesh(accentMesh, unlit = false)
            drawColoredMesh(treesMesh, unlit = false)

            // 2. Sculpted Urban Streetwear Characters OR Imported 3D .glb Model + Medkit Rings
            val charSettings = glbState.settings
            val activeGlb = if (charSettings.mode == CharacterModelMode.GLB) gpuGlbModel else null
            for (actor in world.actors) {
                if (actor.lifeState == LifeState.ELIMINATED) continue
                val useGlb = activeGlb != null && when (charSettings.targetScope) {
                    GlbTargetScope.PLAYER_ONLY -> actor.isPlayer
                    GlbTargetScope.ALLIES -> actor.team == Team.ALLY
                    GlbTargetScope.ALL -> true
                }
                if (useGlb) {
                    drawGlbActor(actor, activeGlb!!, charSettings)
                } else {
                    drawUrbanActor(actor)
                }
            }

            // 3. Sculpted Crystalline Free Fire Gloo Walls
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            for (g in world.glooWalls) {
                val hpRatio = (g.hp / g.maxHp).coerceIn(0.28f, 1f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, g.x, g.y, g.z)
                Matrix.rotateM(modelMatrix, 0, -g.yawDeg, 0f, 1f, 0f)
                // Tint shifts slightly icy-red/crack-pale when damaged!
                val r = if (hpRatio < 0.45f) 0.96f else 0.52f + hpRatio * 0.45f
                val gr = 0.80f + hpRatio * 0.20f
                val b = if (hpRatio < 0.45f) 0.88f else 1.0f
                GLES20.glUniform1f(shader.uAlpha, 0.78f + hpRatio * 0.20f)
                drawTexturedMesh(glooWallMesh, tex.glooCrystal, r, gr, b)
            }

            // 4. Holographic Gloo Wall ground preview (when aiming a Gloo Wall!)
            if (world.glooPreviewActive && !world.inLobby) {
                val pulse = 0.42f + 0.16f * sin(animTime * 7f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, world.glooPreviewX, world.glooPreviewY + 0.02f, world.glooPreviewZ)
                Matrix.rotateM(modelMatrix, 0, -world.glooPreviewYaw, 0f, 1f, 0f)
                GLES20.glDepthMask(false)
                GLES20.glUniform1f(shader.uAlpha, pulse)
                if (world.glooPreviewValid) {
                    drawTexturedMesh(glooWallMesh, tex.glooCrystal, 0.22f, 0.95f, 0.88f)
                } else {
                    drawTexturedMesh(glooWallMesh, tex.glooCrystal, 1.0f, 0.24f, 0.20f)
                }
                GLES20.glDepthMask(true)
            }
            GLES20.glUniform1f(shader.uAlpha, 1f)

            // 5. Flying Frag Grenades & Parabolic Arc Preview
            for (gr in world.grenades) {
                val blinkingRed = gr.fuseTimer < 1.2f && sin(animTime * 22f) > 0f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, gr.x, gr.y, gr.z)
                Matrix.rotateM(modelMatrix, 0, gr.spinAngle, 1f, 0.6f, 0.3f)
                Matrix.scaleM(modelMatrix, 0, 0.16f, 0.20f, 0.16f)
                GLES20.glUniform3f(shader.uColorTint, if (blinkingRed) 1.0f else 0.24f, if (blinkingRed) 0.22f else 0.34f, 0.18f)
                drawColoredMesh(sphereMesh, unlit = blinkingRed, keepTint = true)
            }

            if (world.grenadeAiming && world.grenadeArcPoints.isNotEmpty()) {
                GLES20.glDepthMask(false)
                world.grenadeArcPoints.forEachIndexed { idx, (px, py, pz) ->
                    val s = if (idx == world.grenadeArcPoints.lastIndex) 0.38f else 0.11f
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, px, py, pz)
                    Matrix.scaleM(modelMatrix, 0, s, s, s)
                    GLES20.glUniform1f(shader.uAlpha, if (idx == world.grenadeArcPoints.lastIndex) 0.65f else 0.85f)
                    GLES20.glUniform3f(shader.uColorTint, 1.0f, 0.72f, 0.16f)
                    drawColoredMesh(sphereMesh, unlit = true, keepTintAndAlpha = true)
                }
                GLES20.glDepthMask(true)
            }

            // 6. Bullet Tracers
            GLES20.glDepthMask(false)
            for (tr in world.tracers) {
                drawTracer(tr)
            }

            // 7. 3D Explosions (fireball core + expanding shockwave ring!)
            for (ex in world.explosions) {
                val p = (ex.age / ex.maxAge).coerceIn(0f, 1f)
                val ballScale = 0.8f + p * ex.maxRadius * 0.72f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, ex.x, ex.y + p * 1.4f, ex.z)
                Matrix.scaleM(modelMatrix, 0, ballScale, ballScale * 0.85f, ballScale)
                GLES20.glUniform1f(shader.uAlpha, (1f - p) * 0.78f)
                GLES20.glUniform3f(shader.uColorTint, 1.0f, 0.62f - p * 0.38f, 0.12f)
                drawColoredMesh(sphereMesh, unlit = true, keepTintAndAlpha = true)

                val ringScale = 0.5f + p * ex.maxRadius * 1.15f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, ex.x, ex.y + 0.12f, ex.z)
                Matrix.scaleM(modelMatrix, 0, ringScale, 1f, ringScale)
                GLES20.glUniform1f(shader.uAlpha, (1f - p) * 0.88f)
                GLES20.glUniform3f(shader.uColorTint, 1.0f, 0.85f, 0.32f)
                drawColoredMesh(healRingMesh, unlit = true, keepTintAndAlpha = true)
            }

            // 8. Particles (CAPA sparks, ice chips, fire debris, rising green heal sparkles!)
            for (p in world.particles) {
                val a = (p.life / p.maxLife).coerceIn(0f, 1f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                Matrix.scaleM(modelMatrix, 0, p.size, p.size, p.size)
                GLES20.glUniform1f(shader.uAlpha, a)
                GLES20.glUniform3f(shader.uColorTint, p.r, p.g, p.b)
                drawColoredMesh(sphereMesh, unlit = true, keepTintAndAlpha = true)
            }

            // 9. Shrinking Safe Zone cylinder wall
            if (!world.inLobby && world.mode == GameMode.CLASH_SQUAD) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.scaleM(modelMatrix, 0, world.zoneRadius, 1f, world.zoneRadius)
                GLES20.glUniform1f(shader.uAlpha, 0.22f)
                GLES20.glUniform3f(shader.uColorTint, 0.25f, 0.72f, 1.0f)
                drawColoredMesh(zoneCylinderMesh, unlit = true, keepTintAndAlpha = true)
            }

            GLES20.glDepthMask(true)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
            GLES20.glUniform1f(shader.uAlpha, 1f)
            GLES20.glUniform3f(shader.uColorTint, 1f, 1f, 1f)
        }
    }

    private fun getCharacterStyle(a: GameWorld.Actor): CharacterStyle {
        val list = if (a.team == Team.ALLY) CharacterStyles.ALLY_STYLES else CharacterStyles.ENEMY_STYLES
        return list[a.styleIndex.mod(list.size)]
    }

    /**
     * Renders an imported glTF 2.0 (.glb) 3D character mesh with procedural whole-body
     * animation (bob, lean, crouch/prone tilt, recoil), team tint option, healing ring, and 3D weapon.
     */
    private fun drawGlbActor(
        a: GameWorld.Actor,
        model: GlbLoader.GpuGlbModel,
        charSettings: CharacterModelSettings
    ) {
        val flash = if (a.hitFlashTimer > 0f) 0.45f else 0f

        // Ground contact shadow
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, a.x, a.y + 0.03f, a.z)
        GLES20.glUniform1f(shader.uAlpha, 0.38f)
        drawColoredMesh(shadowDiscMesh, unlit = true, keepAlpha = true)

        // Glowing spinning green 3D healing ring while using Medkit or reviving
        if (a.healAnimActive || a.reviveAnimActive) {
            val pulseScale = 0.85f + 0.14f * sin(animTime * 6.5f)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            GLES20.glDepthMask(false)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, a.x, a.y + 0.08f, a.z)
            Matrix.rotateM(modelMatrix, 0, animTime * 110f, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, pulseScale, 1f, pulseScale)
            GLES20.glUniform1f(shader.uAlpha, 0.85f)
            GLES20.glUniform3f(shader.uColorTint, 0.18f, 0.96f, 0.46f)
            drawColoredMesh(healRingMesh, unlit = true, keepTintAndAlpha = true)
            GLES20.glDepthMask(true)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
        }
        GLES20.glUniform1f(shader.uAlpha, 1f)

        val crouch = a.crouchBlend
        val prone = a.proneBlend
        val bob = if (a.isMoving && prone < 0.2f) kotlin.math.abs(sin(a.walkPhase)) * 0.065f else sin(animTime * 2.2f + a.id) * 0.012f
        val bodyPitch = a.leanPitch + crouch * 10f + prone * 78f + (if (a.healAnimActive || a.reviveAnimActive) 12f else 0f)
        val bodyRoll = a.leanRoll + if (a.isMoving && prone < 0.2f) sin(a.walkPhase) * 2.2f else 0f
        val crouchScaleY = 1f - crouch * 0.22f
        val scale = charSettings.glbScaleMultiplier.coerceIn(0.65f, 1.45f)

        // Subtle team tint when GLB is applied to all characters so allies & enemies stay readable
        val tintR = when {
            flash > 0f -> 1f
            charSettings.targetScope == GlbTargetScope.ALL && a.team == Team.ENEMY -> 1.0f
            else -> 1f
        }
        val tintG = when {
            flash > 0f -> 1f
            charSettings.targetScope == GlbTargetScope.ALL && a.team == Team.ENEMY -> 0.72f
            else -> 1f
        }
        val tintB = when {
            flash > 0f -> 1f
            charSettings.targetScope == GlbTargetScope.ALL && a.team == Team.ENEMY -> 0.72f
            else -> 1f
        }

        val recoilBack = a.recoilKick * 0.05f
        val rad = Math.toRadians(a.yawDeg.toDouble())
        val bx = (sin(rad) * recoilBack).toFloat()
        val bz = (cos(rad) * recoilBack).toFloat()

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, a.x + bx, a.y + bob, a.z + bz)
        Matrix.rotateM(modelMatrix, 0, -a.yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, bodyRoll, 0f, 0f, 1f)
        Matrix.rotateM(modelMatrix, 0, bodyPitch, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, charSettings.glbYawOffsetDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, scale, scale * crouchScaleY, scale)

        // Render opaque primitives first, then blended transparent ones
        for (passTransparent in booleanArrayOf(false, true)) {
            for (prim in model.primitives) {
                if (prim.isTransparent != passTransparent) continue
                if (prim.doubleSided) GLES20.glDisable(GLES20.GL_CULL_FACE) else GLES20.glEnable(GLES20.GL_CULL_FACE)
                if (passTransparent) GLES20.glDepthMask(false) else GLES20.glDepthMask(true)

                val r = (prim.baseR * tintR + flash * 0.5f).coerceIn(0f, 1f)
                val g = (prim.baseG * tintG + flash * 0.35f).coerceIn(0f, 1f)
                val b = (prim.baseB * tintB + flash * 0.35f).coerceIn(0f, 1f)
                GLES20.glUniform1f(shader.uAlpha, prim.baseA.coerceIn(0.05f, 1f))
                if (prim.textureId != 0) {
                    drawTexturedMesh(prim.mesh, prim.textureId, r, g, b)
                } else {
                    GLES20.glUniform3f(shader.uColorTint, r, g, b)
                    drawColoredMesh(prim.mesh, unlit = false, keepTintAndAlpha = true)
                }
            }
        }
        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glUniform1f(shader.uAlpha, 1f)

        // Attach 3D weapon or Medkit box aligned to hand height
        val hipBaseY = 0.84f - crouch * 0.28f - prone * 0.56f + bob
        val recoilZ = a.recoilKick * 0.10f
        fun drawAttachedBox(ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, a.x, a.y + hipBaseY, a.z)
            Matrix.rotateM(modelMatrix, 0, -a.yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, bodyRoll, 0f, 0f, 1f)
            Matrix.rotateM(modelMatrix, 0, bodyPitch, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, ox, oy, oz)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            GLES20.glUniform3f(shader.uColorTint, r, g, b)
            drawColoredMesh(unitBoxMesh, unlit = false, keepTint = true)
        }
        if (a.healAnimActive) {
            val bobKit = sin(a.healPhase) * 0.04f
            drawAttachedBox(0.05f, 0.40f + bobKit, -0.44f, 0.28f, 0.20f, 0.14f, 0.96f, 0.98f, 0.96f)
            drawAttachedBox(0.05f, 0.40f + bobKit, -0.515f, 0.14f, 0.045f, 0.02f, 0.16f, 0.90f, 0.42f)
            drawAttachedBox(0.05f, 0.40f + bobKit, -0.515f, 0.045f, 0.14f, 0.02f, 0.16f, 0.90f, 0.42f)
        } else {
            drawWeapon3D(a, recoilZ, ::drawAttachedBox)
        }
    }

    /**
     * Articulated Free Fire-inspired urban streetwear character renderer with:
     * tapered bomber jacket, backpack, sculpted sphere head, hair/cap/bandana/visor,
     * two-segment arms & legs with knee/elbow bend, sneakers, recoil & medkit/revive poses!
     */
    private fun drawUrbanActor(a: GameWorld.Actor) {
        val style = getCharacterStyle(a)
        val flash = if (a.hitFlashTimer > 0f) 0.42f else 0f

        // Ground contact shadow
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, a.x, a.y + 0.03f, a.z)
        GLES20.glUniform1f(shader.uAlpha, 0.36f)
        drawColoredMesh(shadowDiscMesh, unlit = true, keepAlpha = true)

        // Glowing spinning green 3D healing ring while using Medkit or reviving!
        if (a.healAnimActive || a.reviveAnimActive) {
            val pulseScale = 0.85f + 0.14f * sin(animTime * 6.5f)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            GLES20.glDepthMask(false)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, a.x, a.y + 0.08f, a.z)
            Matrix.rotateM(modelMatrix, 0, animTime * 110f, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, pulseScale, 1f, pulseScale)
            GLES20.glUniform1f(shader.uAlpha, 0.85f)
            GLES20.glUniform3f(shader.uColorTint, 0.18f, 0.96f, 0.46f)
            drawColoredMesh(healRingMesh, unlit = true, keepTintAndAlpha = true)
            GLES20.glDepthMask(true)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
        }
        GLES20.glUniform1f(shader.uAlpha, 1f)

        val crouch = a.crouchBlend
        val prone = a.proneBlend
        val bob = if (a.isMoving && prone < 0.2f) kotlin.math.abs(sin(a.walkPhase)) * 0.075f else sin(animTime * 2.2f + a.id) * 0.015f
        val hipBaseY = 0.84f - crouch * 0.28f - prone * 0.56f + bob
        val bodyPitch = a.leanPitch + crouch * 14f + prone * 76f + (if (a.healAnimActive || a.reviveAnimActive) 18f else 0f)
        val bodyRoll = a.leanRoll

        val legCycle = if (a.isMoving && prone < 0.3f) sin(a.walkPhase) else 0f
        val leftThighPitch = legCycle * 34f - crouch * 42f
        val rightThighPitch = -legCycle * 34f - crouch * 42f
        val leftKneeBend = (kotlin.math.max(0f, -legCycle) * 44f) + crouch * 62f
        val rightKneeBend = (kotlin.math.max(0f, legCycle) * 44f) + crouch * 62f

        val jR = (style.jacketR + flash).coerceAtMost(1f)
        val jG = (style.jacketG + flash).coerceAtMost(1f)
        val jB = (style.jacketB + flash).coerceAtMost(1f)
        val tR = (style.trimR + flash).coerceAtMost(1f)
        val tG = (style.trimG + flash).coerceAtMost(1f)
        val tB = (style.trimB + flash).coerceAtMost(1f)

        fun applyRoot() {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, a.x, a.y + hipBaseY, a.z)
            Matrix.rotateM(modelMatrix, 0, -a.yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, bodyRoll, 0f, 0f, 1f)
            Matrix.rotateM(modelMatrix, 0, bodyPitch, 1f, 0f, 0f)
        }

        fun drawPart(mesh: GpuMesh, ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float, rx: Float = 0f, ry: Float = 0f) {
            applyRoot()
            Matrix.translateM(modelMatrix, 0, ox, oy, oz)
            if (ry != 0f) Matrix.rotateM(modelMatrix, 0, ry, 0f, 1f, 0f)
            if (rx != 0f) Matrix.rotateM(modelMatrix, 0, rx, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            GLES20.glUniform3f(shader.uColorTint, r, g, b)
            drawColoredMesh(mesh, unlit = false, keepTint = true)
        }

        // 1. Athletic tapered torso (bomber jacket / hoodie)
        drawPart(torsoMesh, 0f, 0.30f, 0f, 1.0f, 1.0f, 1.0f, jR, jG, jB)
        // Contrasting chest trim band / varsity stripe
        drawPart(limbMesh, 0f, 0.44f, 0.01f, 0.30f, 0.14f, 0.18f, tR, tG, tB)
        // Stylish waist belt pouch
        drawPart(unitBoxMesh, 0f, 0.01f, 0f, 0.42f, 0.09f, 0.29f, 0.12f, 0.12f, 0.14f)

        // Tactical vest overlay if equipped
        if (a.vestLevel > 0) {
            val vr = if (a.vestLevel >= 3) 0.14f else 0.24f
            drawPart(unitBoxMesh, 0f, 0.32f, 0.01f, 0.50f, 0.38f, 0.32f, vr, vr + 0.05f, vr + 0.08f)
        }

        // Urban sporty backpack on back (+Z local)
        drawPart(unitBoxMesh, 0f, 0.36f, 0.21f, 0.32f, 0.38f, 0.14f, style.packR, style.packG, style.packB)
        drawPart(unitBoxMesh, 0f, 0.27f, 0.28f, 0.22f, 0.14f, 0.05f, tR, tG, tB)

        // 2. Neck & sculpted rounded head (head hitbox aligns cleanly!)
        drawPart(limbMesh, 0f, 0.65f, 0f, 0.08f, 0.12f, 0.08f, style.skinR, style.skinG, style.skinB)
        drawPart(sphereMesh, 0f, 0.80f, 0f, 0.20f, 0.22f, 0.20f, style.skinR, style.skinG, style.skinB)

        // Headgear & Free Fire streetwear hair
        if (a.helmetLevel > 0) {
            val hr = if (a.helmetLevel >= 3) 0.12f else 0.24f
            val hg = if (a.helmetLevel >= 3) 0.14f else 0.30f
            val hb = if (a.helmetLevel >= 3) 0.18f else 0.24f
            drawPart(sphereMesh, 0f, 0.86f, 0.01f, 0.23f, 0.19f, 0.24f, hr, hg, hb)
            // Helmet visor band
            drawPart(unitBoxMesh, 0f, 0.80f, -0.18f, 0.30f, 0.07f, 0.06f, tR, tG, tB)
        } else {
            when (style.headgear) {
                0 -> drawPart(spikyHairMesh, 0f, 0.82f, 0.01f, 1.0f, 1.0f, 1.0f, style.hairR, style.hairG, style.hairB)
                1 -> {
                    drawPart(spikyHairMesh, 0f, 0.83f, 0.02f, 1.02f, 0.92f, 1.02f, style.hairR, style.hairG, style.hairB)
                    // Bold forehead bandana!
                    drawPart(limbMesh, 0f, 0.88f, 0f, 0.215f, 0.065f, 0.215f, tR, tG, tB)
                }
                2 -> {
                    drawPart(sphereMesh, 0f, 0.87f, 0.01f, 0.22f, 0.15f, 0.22f, tR, tG, tB)
                    // Cap front brim facing -Z
                    drawPart(unitBoxMesh, 0f, 0.86f, -0.22f, 0.28f, 0.03f, 0.16f, jR, jG, jB)
                }
                else -> {
                    drawPart(spikyHairMesh, 0f, 0.82f, 0.01f, 1.0f, 0.95f, 1.0f, style.hairR, style.hairG, style.hairB)
                    // Cool glowing tactical sunglasses/visor!
                    drawPart(unitBoxMesh, 0f, 0.81f, -0.18f, 0.28f, 0.065f, 0.05f, tR, tG, tB)
                }
            }
        }

        // 3. Articulated Two-Segment Legs + Sneakers (hip -> thigh -> knee -> shin -> shoe)
        fun drawLeg(sideX: Float, thighPitch: Float, kneeBend: Float) {
            val thighLen = 0.40f
            val shinLen = 0.38f

            applyRoot()
            Matrix.translateM(modelMatrix, 0, sideX, -0.02f, 0f)
            Matrix.rotateM(modelMatrix, 0, thighPitch, 1f, 0f, 0f)
            // Thigh
            Matrix.translateM(modelMatrix, 0, 0f, -thighLen * 0.5f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.115f, thighLen, 0.115f)
            GLES20.glUniform3f(shader.uColorTint, style.pantsR, style.pantsG, style.pantsB)
            drawColoredMesh(limbMesh, unlit = false, keepTint = true)

            // Knee joint sphere + Shin + Sneaker
            applyRoot()
            Matrix.translateM(modelMatrix, 0, sideX, -0.02f, 0f)
            Matrix.rotateM(modelMatrix, 0, thighPitch, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, 0f, -thighLen, 0f)
            Matrix.rotateM(modelMatrix, 0, kneeBend, 1f, 0f, 0f)
            // Knee pad accent
            modelMatrix.clone().let { saved ->
                Matrix.scaleM(modelMatrix, 0, 0.105f, 0.105f, 0.105f)
                GLES20.glUniform3f(shader.uColorTint, style.pantsR * 0.85f, style.pantsG * 0.85f, style.pantsB * 0.85f)
                drawColoredMesh(sphereMesh, unlit = false, keepTint = true)
                System.arraycopy(saved, 0, modelMatrix, 0, 16)
            }
            // Shin
            modelMatrix.clone().let { saved ->
                Matrix.translateM(modelMatrix, 0, 0f, -shinLen * 0.5f, 0f)
                Matrix.scaleM(modelMatrix, 0, 0.092f, shinLen, 0.092f)
                GLES20.glUniform3f(shader.uColorTint, style.pantsR, style.pantsG, style.pantsB)
                drawColoredMesh(limbMesh, unlit = false, keepTint = true)
                System.arraycopy(saved, 0, modelMatrix, 0, 16)
            }
            // Athletic Sneaker
            Matrix.translateM(modelMatrix, 0, 0f, -shinLen, 0f)
            GLES20.glUniform3f(shader.uColorTint, style.shoeR, style.shoeG, style.shoeB)
            drawColoredMesh(sneakerMesh, unlit = false, keepTint = true)
        }
        drawLeg(-0.135f, leftThighPitch, leftKneeBend)
        drawLeg(0.135f, rightThighPitch, rightKneeBend)

        // 4. Articulated Arms + Weapon (or Medkit box when healing!)
        val throwSwing = if (a.throwAnimTimer > 0f) sin(a.throwAnimTimer * 10f) * 58f else 0f
        val recoilZ = a.recoilKick * 0.10f
        val reloadDip = if (a.reloadTimer > 0f) sin(animTime * 14f) * 20f else 0f
        val armRaise = when {
            a.healAnimActive -> -64f + sin(a.healPhase) * 14f
            a.reviveAnimActive -> -48f + sin(animTime * 8f) * 12f
            else -> -76f + a.recoilKick * 12f + reloadDip + throwSwing
        }

        // Rounded shoulders
        drawPart(sphereMesh, -0.32f, 0.54f, 0f, 0.115f, 0.11f, 0.115f, jR, jG, jB)
        drawPart(sphereMesh, 0.32f, 0.54f, 0f, 0.115f, 0.11f, 0.115f, jR, jG, jB)

        // Left arm (supports gun or holds medkit!)
        drawPart(limbMesh, -0.32f, 0.42f, -0.10f, 0.088f, 0.34f, 0.088f, jR, jG, jB, rx = armRaise * 0.72f)
        drawPart(limbMesh, -0.18f, 0.36f, -0.28f, 0.072f, 0.30f, 0.072f, style.skinR, style.skinG, style.skinB, rx = -88f, ry = -28f)

        // Right arm (trigger arm with recoil!)
        drawPart(limbMesh, 0.32f, 0.44f, -0.12f + recoilZ * 0.4f, 0.088f, 0.34f, 0.088f, jR, jG, jB, rx = armRaise)
        drawPart(limbMesh, 0.28f, 0.38f, -0.32f + recoilZ * 0.6f, 0.072f, 0.28f, 0.072f, style.skinR, style.skinG, style.skinB, rx = -90f)

        // 5. Medkit 3D Box with glowing green cross OR Multi-Piece 3D Weapon!
        if (a.healAnimActive) {
            val bobKit = sin(a.healPhase) * 0.04f
            drawPart(unitBoxMesh, 0.05f, 0.40f + bobKit, -0.44f, 0.28f, 0.20f, 0.14f, 0.96f, 0.98f, 0.96f)
            drawPart(unitBoxMesh, 0.05f, 0.40f + bobKit, -0.515f, 0.14f, 0.045f, 0.02f, 0.16f, 0.90f, 0.42f)
            drawPart(unitBoxMesh, 0.05f, 0.40f + bobKit, -0.515f, 0.045f, 0.14f, 0.02f, 0.16f, 0.90f, 0.42f)
        } else {
            drawWeapon3D(a, recoilZ) { ox, oy, oz, sx, sy, sz, r, g, b ->
                drawPart(unitBoxMesh, ox, oy, oz, sx, sy, sz, r, g, b)
            }
        }
    }

    private fun drawWeapon3D(
        a: GameWorld.Actor,
        recoilZ: Float,
        emitBox: (Float, Float, Float, Float, Float, Float, Float, Float, Float) -> Unit
    ) {
        val cat = a.weapon.category
        val zOff = recoilZ
        val gx = 0.28f
        val gy = 0.40f

        when (cat) {
            WeaponCategory.PISTOL -> {
                emitBox(gx, gy, -0.44f + zOff, 0.065f, 0.09f, 0.30f, 0.18f, 0.20f, 0.24f)
                emitBox(gx, gy + 0.03f, -0.56f + zOff, 0.045f, 0.05f, 0.14f, 0.72f, 0.76f, 0.80f)
                emitBox(gx, gy - 0.07f, -0.36f + zOff, 0.055f, 0.11f, 0.07f, 0.12f, 0.12f, 0.14f)
            }
            WeaponCategory.SMG -> {
                emitBox(gx, gy, -0.48f + zOff, 0.08f, 0.11f, 0.48f, 0.16f, 0.18f, 0.22f)
                emitBox(gx, gy - 0.11f, -0.48f + zOff, 0.05f, 0.16f, 0.06f, 0.92f, 0.42f, 0.20f) // Extended mag
                emitBox(gx, gy + 0.07f, -0.42f + zOff, 0.04f, 0.04f, 0.10f, 0.95f, 0.76f, 0.14f) // Red dot
                emitBox(gx, gy, -0.74f + zOff, 0.035f, 0.035f, 0.18f, 0.32f, 0.34f, 0.38f)
            }
            WeaponCategory.SHOTGUN -> {
                emitBox(gx, gy, -0.56f + zOff, 0.085f, 0.10f, 0.64f, 0.16f, 0.16f, 0.18f)
                emitBox(gx, gy - 0.02f, -0.30f + zOff, 0.075f, 0.11f, 0.22f, 0.48f, 0.28f, 0.14f) // Wood stock
                emitBox(gx, gy + 0.02f, -0.82f + zOff, 0.055f, 0.08f, 0.32f, 0.28f, 0.30f, 0.34f) // Double barrel
            }
            WeaponCategory.AR -> {
                emitBox(gx, gy, -0.54f + zOff, 0.08f, 0.11f, 0.60f, 0.18f, 0.20f, 0.24f)
                emitBox(gx, gy - 0.01f, -0.22f + zOff, 0.07f, 0.10f, 0.20f, 0.12f, 0.14f, 0.16f) // Stock
                emitBox(gx, gy - 0.11f, -0.52f + zOff, 0.05f, 0.16f, 0.08f, 0.96f, 0.74f, 0.14f) // Curved gold mag
                emitBox(gx, gy + 0.08f, -0.44f + zOff, 0.05f, 0.06f, 0.14f, 0.22f, 0.68f, 0.96f) // 2x scope
                emitBox(gx, gy + 0.01f, -0.88f + zOff, 0.036f, 0.036f, 0.24f, 0.32f, 0.35f, 0.40f) // Barrel
            }
            WeaponCategory.SNIPER -> {
                emitBox(gx, gy, -0.60f + zOff, 0.09f, 0.12f, 0.72f, 0.14f, 0.18f, 0.20f)
                emitBox(gx, gy - 0.01f, -0.18f + zOff, 0.08f, 0.12f, 0.26f, 0.22f, 0.28f, 0.22f)
                emitBox(gx, gy + 0.10f, -0.50f + zOff, 0.065f, 0.07f, 0.28f, 0.10f, 0.10f, 0.12f) // Sniper scope
                emitBox(gx, gy + 0.01f, -1.04f + zOff, 0.038f, 0.038f, 0.48f, 0.26f, 0.28f, 0.32f) // Long barrel
            }
        }

        // Bright golden muzzle flash star
        if (a.muzzleFlashTimer > 0f) {
            val fz = if (cat == WeaponCategory.SNIPER) -1.32f else if (cat == WeaponCategory.PISTOL) -0.68f else -1.02f
            emitBox(gx, gy + 0.02f, fz + zOff, 0.24f, 0.24f, 0.34f, 1.0f, 0.88f, 0.30f)
        }
    }

    private fun drawTracer(tr: GameWorld.BulletTracer) {
        val dx = tr.x1 - tr.x0
        val dy = tr.y1 - tr.y0
        val dz = tr.z1 - tr.z0
        val len = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.05f)
        val mx = (tr.x0 + tr.x1) * 0.5f
        val my = (tr.y0 + tr.y1) * 0.5f
        val mz = (tr.z0 + tr.z1) * 0.5f
        val yaw = Math.toDegrees(kotlin.math.atan2(dx.toDouble(), dz.toDouble())).toFloat()
        val horiz = kotlin.math.sqrt(dx * dx + dz * dz).coerceAtLeast(0.001f)
        val pitch = -Math.toDegrees(kotlin.math.atan2(dy.toDouble(), horiz.toDouble())).toFloat()

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, mx, my, mz)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        val thickness = if (tr.isHeadshot) 0.08f else 0.036f
        Matrix.scaleM(modelMatrix, 0, thickness, thickness, len)

        val alpha = (tr.life / tr.maxLife).coerceIn(0f, 1f)
        GLES20.glUniform1f(shader.uAlpha, alpha * 0.92f)
        if (tr.isHeadshot) {
            GLES20.glUniform3f(shader.uColorTint, 1.0f, 0.22f, 0.18f)
        } else {
            GLES20.glUniform3f(shader.uColorTint, 1.0f, 0.92f, 0.48f)
        }
        drawColoredMesh(unitBoxMesh, unlit = true, keepTintAndAlpha = true)
    }

    private fun drawTexturedMesh(mesh: GpuMesh, textureId: Int, r: Float, g: Float, b: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(shader.uColorTint, r, g, b)
        GLES20.glUniform1f(shader.uUseTexture, 1f)
        GLES20.glUniform1f(shader.uUnlit, 0f)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(shader.uTexture, 0)
        mesh.draw(shader)
    }

    private fun drawColoredMesh(
        mesh: GpuMesh,
        unlit: Boolean,
        keepTint: Boolean = false,
        keepAlpha: Boolean = false,
        keepTintAndAlpha: Boolean = false
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        if (!keepTint && !keepTintAndAlpha) GLES20.glUniform3f(shader.uColorTint, 1f, 1f, 1f)
        if (!keepAlpha && !keepTintAndAlpha) GLES20.glUniform1f(shader.uAlpha, 1f)
        GLES20.glUniform1f(shader.uUseTexture, 0f)
        GLES20.glUniform1f(shader.uUnlit, if (unlit) 1f else 0f)
        mesh.draw(shader)
    }

    private fun buildStaticMeshes() {
        outerGrassMesh = MeshBuilder().apply {
            quad(-110f, -0.04f, 110f, 110f, -0.04f, 110f, 110f, -0.04f, -110f, -110f, -0.04f, -110f, 0f, 1f, 0f, 22f, 22f, 1f, 1f, 1f)
            cylinder(-46f, -0.1f, -52f, 34f, 8f, 16f, 10, 0.56f, 0.66f, 0.44f)
            cylinder(48f, -0.1f, -48f, 32f, 7f, 14f, 10, 0.52f, 0.62f, 0.42f)
            cylinder(0f, -0.1f, -68f, 44f, 12f, 19f, 10, 0.50f, 0.60f, 0.42f)
        }.build()

        groundPlazaMesh = MeshBuilder().apply {
            quad(-28f, 0f, 28f, 28f, 0f, 28f, 28f, 0f, -28f, -28f, 0f, -28f, 0f, 1f, 0f, 11f, 11f, 1f, 1f, 1f)
        }.build()

        stuccoMesh = MeshBuilder().apply {
            ClockTowerMap.stuccoBoxes.forEach { b ->
                box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, uvTile = 4.5f, skipBottom = true)
            }
        }.build()

        brickMesh = MeshBuilder().apply {
            ClockTowerMap.brickWalls.forEach { b ->
                box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, uvTile = 3.2f, skipBottom = true)
            }
        }.build()

        rampsMesh = MeshBuilder().apply {
            ClockTowerMap.ramps.forEach { r ->
                rampZ(r.minX, r.maxX, r.minZ, r.maxZ, r.yAtMinZ, r.yAtMaxZ, 0.90f, 0.86f, 0.78f)
            }
        }.build()

        woodMesh = MeshBuilder().apply {
            ClockTowerMap.woodCrates.forEach { b ->
                box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, uvTile = 1.6f, skipBottom = true)
            }
        }.build()

        roofMesh = MeshBuilder().apply {
            ClockTowerMap.roofPyramids.forEach { rf ->
                pyramidRoof(rf.cx, rf.baseY, rf.cz, rf.halfW, rf.halfD, rf.h)
            }
        }.build()

        accentMesh = MeshBuilder().apply {
            ClockTowerMap.accents.forEach { c ->
                val b = c.box
                box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, c.r, c.g, c.b, skipBottom = true)
            }
        }.build()

        treesMesh = MeshBuilder().apply {
            ClockTowerMap.trees.forEach { t ->
                cylinder(t.x, 0f, t.z, 0.28f, 0.22f, 2.2f, 6, 0.36f, 0.24f, 0.14f)
                cylinder(t.x, 1.8f, t.z, t.radius, t.radius * 0.65f, t.height * 0.45f, 7, 0.18f, 0.36f, 0.16f)
                cylinder(t.x, 1.8f + t.height * 0.40f, t.z, t.radius * 0.72f, 0.12f, t.height * 0.48f, 7, 0.22f, 0.42f, 0.18f)
            }
        }.build()

        clockFacesMesh = MeshBuilder().apply {
            ClockTowerMap.clockFaces.forEach { cf ->
                val hs = cf.size * 0.5f
                when (cf.facing) {
                    0 -> quad(cf.x - hs, cf.y - hs, cf.z, cf.x + hs, cf.y - hs, cf.z, cf.x + hs, cf.y + hs, cf.z, cf.x - hs, cf.y + hs, cf.z, 0f, 0f, 1f)
                    1 -> quad(cf.x + hs, cf.y - hs, cf.z, cf.x - hs, cf.y - hs, cf.z, cf.x - hs, cf.y + hs, cf.z, cf.x + hs, cf.y + hs, cf.z, 0f, 0f, -1f)
                    2 -> quad(cf.x, cf.y - hs, cf.z + hs, cf.x, cf.y - hs, cf.z - hs, cf.x, cf.y + hs, cf.z - hs, cf.x, cf.y + hs, cf.z + hs, 1f, 0f, 0f)
                    else -> quad(cf.x, cf.y - hs, cf.z - hs, cf.x, cf.y - hs, cf.z + hs, cf.x, cf.y + hs, cf.z + hs, cf.x, cf.y + hs, cf.z - hs, -1f, 0f, 0f)
                }
            }
        }.build()
    }

    private fun buildDynamicUnitMeshes() {
        unitBoxMesh = MeshBuilder().apply { box(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f) }.build()
        sphereMesh = MeshBuilder().apply { sphere(1f, rings = 8, sectors = 10) }.build()
        limbMesh = MeshBuilder().apply { limb(0.86f, 1.0f, 1f, segments = 8) }.build()
        torsoMesh = MeshBuilder().apply { athleticTorso() }.build()
        spikyHairMesh = MeshBuilder().apply { spikyHair() }.build()
        sneakerMesh = MeshBuilder().apply { sneaker() }.build()
        healRingMesh = MeshBuilder().apply { ring(0.76f, 0.96f, segments = 24) }.build()
        shadowDiscMesh = MeshBuilder().apply { disc(0.58f, 12, 0.06f, 0.06f, 0.08f, 1f) }.build()
        glooWallMesh = MeshBuilder().apply { glooWallArc() }.build()
        zoneCylinderMesh = MeshBuilder().apply { cylinder(0f, 0f, 0f, 1f, 1f, 18f, 32, 1f, 1f, 1f, 1f, closedTop = false, openInside = true) }.build()
    }
}
