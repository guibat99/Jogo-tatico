package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.South
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameMode
import com.example.data.HudControlId
import com.example.data.HudControlLayout
import com.example.data.HudSnapshot
import com.example.data.MatchPhase
import com.example.data.Posture
import com.example.data.ScopeType
import com.example.data.SensitivitySettings
import com.example.data.Team
import com.example.data.WeaponCatalog
import com.example.data.defaultHudLayouts
import com.example.engine.GameWorld
import com.example.ui.theme.AllyEmerald
import com.example.ui.theme.ArmorBlue
import com.example.ui.theme.CapaCrimson
import com.example.ui.theme.CashGold
import com.example.ui.theme.GlooCyan
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkWhite
import com.example.ui.theme.SlateBg
import com.example.ui.theme.TacticalAmber
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun CombatScreen(
    world: GameWorld,
    snapshot: HudSnapshot,
    hudLayouts: Map<HudControlId, HudControlLayout>,
    settings: SensitivitySettings,
    onOpenShop: () -> Unit,
    onPause: () -> Unit
) {
    val layouts = remember(hudLayouts) { defaultHudLayouts() + hudLayouts }
    val density = LocalDensity.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        // 1. Full-screen right/center camera drag look surface (sits directly over 3D GL view)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(world) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var lastPos = down.position
                        drag(down.id) { change ->
                            val delta = change.position - lastPos
                            lastPos = change.position
                            world.addCameraDrag(delta.x, delta.y, isFireButtonDrag = false)
                            change.consume()
                        }
                    }
                }
        )

        // 2. Scope overlay (2x / 4x / AWM sniper reticle)
        if (snapshot.isScoped && snapshot.activeScope != ScopeType.NONE && snapshot.activeScope != ScopeType.RED_DOT) {
            ScopeOverlay(snapshot.activeScope)
        }

        // 3. Damage vignette edge glow & safe zone pulse
        if (snapshot.damageVignetteAlpha > 0.02f || snapshot.outsideZone) {
            val alpha = maxOf(snapshot.damageVignetteAlpha * 0.55f, if (snapshot.outsideZone) 0.25f else 0f)
            val tint = if (snapshot.outsideZone && snapshot.damageVignetteAlpha < 0.1f) GlooCyan else CapaCrimson
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0.45f to Color.Transparent,
                            1.0f to tint.copy(alpha = alpha)
                        )
                    )
            )
        }

        // 4. World-projected ally chevrons & enemy health bars
        snapshot.markers.forEach { m ->
            val mx = m.screenX * widthPx
            val my = m.screenY * heightPx
            Column(
                modifier = Modifier
                    .offset { IntOffset((mx - 36f).roundToInt(), (my - 28f).roundToInt()) }
                    .width(72.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (m.team == Team.ALLY) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (m.isKnocked) CapaCrimson else AllyEmerald)
                    )
                    Text(
                        m.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkWhite,
                        fontSize = 9.sp
                    )
                } else {
                    if (m.isKnocked) {
                        Text("DERRUBADO", style = MaterialTheme.typography.labelSmall, color = TacticalAmber, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    } else if (m.isLocked) {
                        Text("${m.distanceMeters}m", style = MaterialTheme.typography.labelSmall, color = CapaCrimson, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xB0000000))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(m.hpRatio)
                                .fillMaxHeight()
                                .background(CapaCrimson)
                        )
                    }
                }
            }
        }

        // 5. Floating 3D-projected damage numbers (BIG RED for CAPA!)
        snapshot.popups.forEach { p ->
            val px = p.screenX * widthPx
            val py = p.screenY * heightPx
            Box(
                modifier = Modifier
                    .offset { IntOffset((px - 32f).roundToInt(), (py - 20f).roundToInt()) }
                    .alpha(p.alpha)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (p.isHeadshot) {
                        Text(
                            text = "${p.amount}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = CapaCrimson,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        )
                    } else {
                        Text(
                            text = "${p.amount}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (snapshot.hitmarkerAlpha > 0.1f) TacticalAmber else InkWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        // 6. Signature Center Crosshair (WHITE normally, RED when Mira Gruda locks!) + Hitmarker X
        CrosshairCanvas(
            locked = snapshot.isLockedOnEnemy,
            headLocked = snapshot.isLockedOnHead,
            hitmarkerAlpha = snapshot.hitmarkerAlpha,
            hitmarkerHeadshot = snapshot.hitmarkerHeadshot,
            hurtDirDeg = snapshot.hurtDirectionDeg,
            modifier = Modifier.fillMaxSize()
        )

        // 7. Big subtle "CAPA!" flash pill above crosshair
        if (snapshot.capaFlashAlpha > 0.05f) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-64).dp)
                    .alpha(snapshot.capaFlashAlpha)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CapaCrimson.copy(alpha = 0.85f))
                    .padding(horizontal = 12.dp, vertical = 3.dp)
            ) {
                Text("CAPA!", style = MaterialTheme.typography.titleMedium, color = InkWhite, fontWeight = FontWeight.Bold)
            }
        }

        // 8. Top Match Score / Mode Bar + Minimap + Kill Feed
        TopHudOverlay(
            snapshot = snapshot,
            onOpenShop = onOpenShop,
            onPause = onPause
        )

        // 9. Bottom-center compact HP / Vest / Helmet status bar
        PlayerVitalBar(
            snapshot = snapshot,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )

        // 10. Status Hint & Circular Medkit / Revive Progress Rings!
        if (snapshot.isUsingMedkit || snapshot.isReviving) {
            val isRev = snapshot.isReviving
            val prog = if (isRev) snapshot.reviveProgress else snapshot.medkitProgress
            val ringColor = if (isRev) TacticalAmber else AllyEmerald
            val ringTitle = if (isRev) "REANIMANDO ${snapshot.reviveAllyName}" else "APLICANDO KIT MÉDICO"
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = 74.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(64.dp)) {
                    drawCircle(color = Color(0xA612161E), radius = size.minDimension / 2f)
                    drawCircle(color = Color(0x45FFFFFF), radius = size.minDimension / 2f - 4f, style = Stroke(width = 6f))
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * prog,
                        useCenter = false,
                        style = Stroke(width = 7f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${(prog * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = ringColor)
                    Text(ringTitle, style = MaterialTheme.typography.labelSmall, color = InkWhite, fontSize = 8.sp)
                }
            }
        } else if (snapshot.isReloading || snapshot.statusHint.isNotBlank()) {
            val label = if (snapshot.isReloading) "RECARREGANDO..." else snapshot.statusHint
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SlateBg.copy(alpha = 0.78f))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalAmber, fontWeight = FontWeight.Bold)
            }
        }

        // Contextual Ally Revive Button (appears when close to a knocked squad mate!)
        if (snapshot.canReviveAlly && !snapshot.playerKnocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = 92.dp, y = 40.dp)
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(AllyEmerald.copy(alpha = if (snapshot.isReviving) 0.90f else 0.72f))
                    .border(2.5.dp, InkWhite, CircleShape)
                    .pointerInput(world) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            world.setReviveHeld(true)
                            try {
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    if (ev.changes.none { it.pressed }) break
                                }
                            } finally {
                                world.setReviveHeld(false)
                            }
                        }
                    }
                    .testTag("revive_button"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.VolunteerActivism, contentDescription = "Reanimar aliado", tint = SlateBg, modifier = Modifier.size(22.dp))
                    Text("REANIMAR", style = MaterialTheme.typography.labelSmall, color = SlateBg, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 11. FREE-POSITIONABLE TOUCH HUD CONTROLS (reads saved HudEditor layouts!)
        // Joystick
        layouts[HudControlId.JOYSTICK]?.let { l ->
            val sizeDp = (HudControlId.JOYSTICK.baseSizeDp * l.scale).dp
            val sizePx = with(density) { sizeDp.toPx() }
            JoystickControl(
                sizeDp = sizeDp,
                alpha = l.alpha,
                modifier = Modifier.offset {
                    IntOffset((l.x * widthPx - sizePx / 2f).roundToInt(), (l.y * heightPx - sizePx / 2f).roundToInt())
                },
                onMove = { mx, my ->
                    world.moveX = mx
                    world.moveY = my
                }
            )
        }

        // Fire Button — DYNAMIC Free Fire drag button (physically follows your thumb for real CAPA pull!)
        layouts[HudControlId.FIRE]?.let { l ->
            val sensScale = (settings.fireButtonSize / 55f).coerceIn(0.65f, 1.45f)
            val sizeDp = (HudControlId.FIRE.baseSizeDp * l.scale * sensScale).dp
            val sizePx = with(density) { sizeDp.toPx() }
            FireCapaButton(
                sizeDp = sizeDp,
                alpha = l.alpha,
                locked = snapshot.isLockedOnEnemy,
                glooMode = snapshot.glooPreviewActive,
                modifier = Modifier
                    .offset {
                        IntOffset((l.x * widthPx - sizePx / 2f).roundToInt(), (l.y * heightPx - sizePx / 2f).roundToInt())
                    }
                    .testTag("fire_button"),
                onPressed = { world.setFirePressed(it) },
                onCapaDrag = { dx, dy -> world.addCameraDrag(dx, dy, isFireButtonDrag = true) }
            )
        }

        // Aim / Scope Button
        HudActionButton(HudControlId.AIM, layouts, widthPx, heightPx, density, Icons.Default.GpsFixed, if (snapshot.isScoped) TacticalAmber else InkWhite, active = snapshot.isScoped) {
            world.toggleScope()
        }
        // Jump
        HudActionButton(HudControlId.JUMP, layouts, widthPx, heightPx, density, Icons.Default.KeyboardArrowUp, InkWhite) {
            world.jump()
        }
        // Crouch
        HudActionButton(HudControlId.CROUCH, layouts, widthPx, heightPx, density, Icons.Default.South, if (snapshot.posture == Posture.CROUCHING) TacticalAmber else InkWhite, active = snapshot.posture == Posture.CROUCHING) {
            world.toggleCrouch()
        }
        // Prone
        HudActionButton(HudControlId.PRONE, layouts, widthPx, heightPx, density, Icons.Default.South, if (snapshot.posture == Posture.PRONE) TacticalAmber else InkMuted, active = snapshot.posture == Posture.PRONE, labelOverride = "DEI") {
            world.toggleProne()
        }
        // Reload
        HudActionButton(HudControlId.RELOAD, layouts, widthPx, heightPx, density, Icons.Default.Refresh, InkWhite) {
            world.reload()
        }
        // Gloo Wall (Tap once = Hologram ground preview; Tap again or Fire = Plant!)
        HudActionButton(HudControlId.GLOO, layouts, widthPx, heightPx, density, Icons.Default.Shield, if (snapshot.glooPreviewActive) TacticalAmber else GlooCyan, badge = "${snapshot.glooCount}", active = snapshot.glooPreviewActive || snapshot.glooCount > 0) {
            world.toggleGlooPreview()
        }
        // Gelo Agachado (Pro move: instantly crouch + drop sculpted Gloo Wall!)
        HudActionButton(HudControlId.GLOO_CROUCH, layouts, widthPx, heightPx, density, Icons.Default.Shield, GlooCyan, labelOverride = "G-AG", active = snapshot.glooCount > 0) {
            world.placeGlooWall(crouchAfter = true)
        }
        // Grenade (Hold = 3D parabolic arc preview; Release = Throw!)
        layouts[HudControlId.GRENADE]?.let { l ->
            val sizeDp = (HudControlId.GRENADE.baseSizeDp * l.scale).dp.coerceAtLeast(48.dp)
            val sizePx = with(density) { sizeDp.toPx() }
            GrenadeHoldButton(
                sizeDp = sizeDp,
                alpha = l.alpha,
                count = snapshot.grenadeCount,
                aiming = snapshot.grenadeAiming,
                modifier = Modifier
                    .offset {
                        IntOffset((l.x * widthPx - sizePx / 2f).roundToInt(), (l.y * heightPx - sizePx / 2f).roundToInt())
                    }
                    .testTag("grenade_button"),
                onAimingChange = { world.setGrenadeAiming(it) }
            )
        }
        // Medkit (with count badge!)
        HudActionButton(HudControlId.MEDKIT, layouts, widthPx, heightPx, density, Icons.Default.Healing, AllyEmerald, badge = "${snapshot.medkitCount}", active = snapshot.isUsingMedkit) {
            world.useMedkit()
        }
        // Sprint lock
        HudActionButton(HudControlId.SPRINT, layouts, widthPx, heightPx, density, Icons.Default.DirectionsRun, if (snapshot.isSprinting) TacticalAmber else InkWhite, active = snapshot.isSprinting) {
            world.toggleSprint()
        }

        // Weapon Switch Bar
        layouts[HudControlId.WEAPON_BAR]?.let { l ->
            val wDp = (HudControlId.WEAPON_BAR.baseSizeDp * l.scale).dp
            val hDp = (48f * l.scale).dp
            val wPx = with(density) { wDp.toPx() }
            val hPx = with(density) { hDp.toPx() }
            val w0 = WeaponCatalog.get(snapshot.primaryWeaponId)
            val w1 = WeaponCatalog.get(snapshot.secondaryWeaponId)
            Row(
                modifier = Modifier
                    .offset {
                        IntOffset((l.x * widthPx - wPx / 2f).roundToInt(), (l.y * heightPx - hPx / 2f).roundToInt())
                    }
                    .size(width = wDp, height = hDp)
                    .alpha(l.alpha)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xA812161E))
                    .border(1.dp, Color(0x45FFFFFF), RoundedCornerShape(10.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WeaponSlotChip(
                    name = w0.name,
                    ammo = if (snapshot.activeSlot == 0) "${snapshot.ammoInMag}/${snapshot.reserveAmmo}" else "${w0.magazineSize}",
                    selected = snapshot.activeSlot == 0,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { world.switchWeaponSlot(0) }
                )
                WeaponSlotChip(
                    name = w1.name,
                    ammo = if (snapshot.activeSlot == 1) "${snapshot.ammoInMag}/${snapshot.reserveAmmo}" else "${w1.magazineSize}",
                    selected = snapshot.activeSlot == 1,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { world.switchWeaponSlot(1) }
                )
            }
        }
    }
}

@Composable
private fun TopHudOverlay(
    snapshot: HudSnapshot,
    onOpenShop: () -> Unit,
    onPause: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        // Left: Minimap radar + Cash
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MinimapRadar(snapshot)
            if (snapshot.mode == GameMode.CLASH_SQUAD) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xB812161E))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("$${snapshot.cash}", style = MaterialTheme.typography.labelLarge, color = CashGold, fontSize = 12.sp)
                    Spacer(Modifier.width(6.dp))
                    Text("K:${snapshot.matchKills} HS:${snapshot.matchHeadshots}", style = MaterialTheme.typography.labelSmall, color = InkWhite, fontSize = 10.sp)
                }
            }
        }

        // Center: Scoreboard (Clash Squad) or Training Streak Counter
        if (snapshot.mode == GameMode.TRAINING_CAPA) {
            val hsPct = if (snapshot.trainingShots == 0) 0 else (snapshot.trainingHeadshots * 100 / snapshot.trainingShots)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xC812161E))
                    .border(1.dp, TacticalAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("TREINO CAPA", style = MaterialTheme.typography.labelLarge, color = TacticalAmber)
                Text("SEQUÊNCIA: ${snapshot.trainingStreak}", style = MaterialTheme.typography.labelLarge, color = CapaCrimson)
                Text("CAPAS: ${snapshot.trainingHeadshots}", style = MaterialTheme.typography.labelLarge, color = InkWhite)
                Text("HS: $hsPct%", style = MaterialTheme.typography.labelLarge, color = GlooCyan)
            }
        } else {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xC812161E))
                    .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${snapshot.allyRoundsWon}", style = MaterialTheme.typography.headlineSmall, color = GlooCyan, fontWeight = FontWeight.Bold)
                Text("(${snapshot.alliesAlive}v${snapshot.enemiesAlive})", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("R${snapshot.roundNumber}", style = MaterialTheme.typography.labelSmall, color = TacticalAmber, fontSize = 10.sp)
                    Text("${snapshot.timerSeconds}s", style = MaterialTheme.typography.labelLarge, color = if (snapshot.zoneShrinking) CapaCrimson else InkWhite)
                }
                Text("${snapshot.enemyRoundsWon}", style = MaterialTheme.typography.headlineSmall, color = CapaCrimson, fontWeight = FontWeight.Bold)
            }
        }

        // Right: Shop & Pause + Kill Feed
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (snapshot.mode == GameMode.TRAINING_CAPA || snapshot.phase == MatchPhase.BUY_PHASE) {
                    IconButton(
                        onClick = onOpenShop,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(TacticalAmber.copy(alpha = 0.88f))
                            .testTag("open_shop_hud_button")
                    ) {
                        Icon(Icons.Default.ShoppingCart, contentDescription = "Abrir loja", tint = SlateBg)
                    }
                }
                IconButton(
                    onClick = onPause,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xB812161E))
                        .testTag("pause_button")
                ) {
                    Icon(Icons.Default.Pause, contentDescription = "Pausar", tint = InkWhite)
                }
            }
            // Compact kill feed
            snapshot.killFeed.take(3).forEach { entry ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x9E12161E))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(entry.killer, style = MaterialTheme.typography.labelSmall, color = if (entry.killerTeam == Team.ALLY) GlooCyan else CapaCrimson, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(entry.weaponName, style = MaterialTheme.typography.labelSmall, color = TacticalAmber, fontSize = 9.sp)
                    if (entry.isHeadshot) {
                        Text("CAPA", style = MaterialTheme.typography.labelSmall, color = CapaCrimson, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(entry.victim, style = MaterialTheme.typography.labelSmall, color = InkWhite, fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable
private fun MinimapRadar(snapshot: HudSnapshot) {
    Canvas(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(Color(0xB8182218))
            .border(1.5.dp, Color(0x88FFFFFF), CircleShape)
    ) {
        // Safe zone circle
        drawCircle(
            color = GlooCyan.copy(alpha = 0.7f),
            radius = snapshot.minimapZoneRadius * size.minDimension,
            center = Offset(snapshot.minimapZoneX * size.width, snapshot.minimapZoneZ * size.height),
            style = Stroke(width = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
        )
        // Central Clock Tower marker
        drawRect(
            color = Color(0x99D8C6A8),
            topLeft = Offset(size.width * 0.43f, size.height * 0.14f),
            size = androidx.compose.ui.geometry.Size(size.width * 0.14f, size.height * 0.14f)
        )
        // Actors
        snapshot.minimapDots.forEach { d ->
            val pos = Offset(d.normX * size.width, d.normZ * size.height)
            val color = when {
                d.isPlayer -> TacticalAmber
                d.team == Team.ALLY -> AllyEmerald
                else -> CapaCrimson
            }
            drawCircle(color = color, radius = if (d.isPlayer) 5f else 3.5f, center = pos)
        }
    }
}

@Composable
private fun PlayerVitalBar(snapshot: HudSnapshot, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .width(196.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xB012161E))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("COLETE ${snapshot.vestLevel}", style = MaterialTheme.typography.labelSmall, color = ArmorBlue, fontSize = 9.sp)
            Text("HP ${snapshot.hp}/${snapshot.maxHp}", style = MaterialTheme.typography.labelSmall, color = InkWhite, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            Text("CAP ${snapshot.helmetLevel}", style = MaterialTheme.typography.labelSmall, color = TacticalAmber, fontSize = 9.sp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF2B313D))
        ) {
            val ratio = (snapshot.hp.toFloat() / snapshot.maxHp.toFloat()).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio)
                    .fillMaxHeight()
                    .background(if (ratio > 0.35f) InkWhite else CapaCrimson)
            )
        }
    }
}

@Composable
private fun CrosshairCanvas(
    locked: Boolean,
    headLocked: Boolean,
    hitmarkerAlpha: Float,
    hitmarkerHeadshot: Boolean,
    hurtDirDeg: Float?,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val color = if (locked) CapaCrimson else Color.White
        val gap = if (locked) 7f else 11f
        val len = 12f
        val stroke = if (locked) 3.4f else 2.6f

        // Outer crosshair ticks
        drawLine(color, Offset(cx - gap - len, cy), Offset(cx - gap, cy), stroke)
        drawLine(color, Offset(cx + gap, cy), Offset(cx + gap + len, cy), stroke)
        drawLine(color, Offset(cx, cy - gap - len), Offset(cx, cy - gap), stroke)
        drawLine(color, Offset(cx, cy + gap), Offset(cx, cy + gap + len), stroke)
        drawCircle(if (headLocked) TacticalAmber else color, radius = if (locked) 3.5f else 2.5f, center = Offset(cx, cy))

        // Hitmarker X flash
        if (hitmarkerAlpha > 0.05f) {
            val hColor = (if (hitmarkerHeadshot) CapaCrimson else Color.White).copy(alpha = hitmarkerAlpha)
            val d1 = 8f
            val d2 = 22f
            drawLine(hColor, Offset(cx - d2, cy - d2), Offset(cx - d1, cy - d1), if (hitmarkerHeadshot) 4.2f else 3f)
            drawLine(hColor, Offset(cx + d1, cy - d1), Offset(cx + d2, cy - d2), if (hitmarkerHeadshot) 4.2f else 3f)
            drawLine(hColor, Offset(cx - d2, cy + d2), Offset(cx - d1, cy + d1), if (hitmarkerHeadshot) 4.2f else 3f)
            drawLine(hColor, Offset(cx + d1, cy + d1), Offset(cx + d2, cy + d2), if (hitmarkerHeadshot) 4.2f else 3f)
        }

        // Hurt directional arc indicator
        if (hurtDirDeg != null) {
            val rad = Math.toRadians((hurtDirDeg - 90f).toDouble())
            val r = 90f
            val ax = cx + (cos(rad) * r).toFloat()
            val ay = cy + (sin(rad) * r).toFloat()
            drawCircle(CapaCrimson.copy(alpha = 0.85f), radius = 10f, center = Offset(ax, ay))
        }
    }
}

@Composable
private fun ScopeOverlay(scope: ScopeType) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = size.height * 0.42f
        drawRect(color = Color(0x9E000000))
        drawCircle(
            color = Color(0xFF0A0D12),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = 16f)
        )
        drawLine(Color(0xCC000000), Offset(cx - radius, cy), Offset(cx + radius, cy), 2f)
        drawLine(Color(0xCC000000), Offset(cx, cy - radius), Offset(cx, cy + radius), 2f)
        if (scope == ScopeType.SCOPE_AWM) {
            drawCircle(CapaCrimson, radius = 4f, center = Offset(cx, cy))
        }
    }
}

@Composable
private fun JoystickControl(
    sizeDp: androidx.compose.ui.unit.Dp,
    alpha: Float,
    modifier: Modifier = Modifier,
    onMove: (Float, Float) -> Unit
) {
    val density = LocalDensity.current
    val maxRadiusPx = with(density) { (sizeDp * 0.36f).toPx() }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(sizeDp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(Color(0x4612161E))
            .border(2.dp, Color(0x70FFFFFF), CircleShape)
            .pointerInput(maxRadiusPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    fun updateKnob(pos: Offset) {
                        val delta = pos - center
                        val dist = sqrt(delta.x * delta.x + delta.y * delta.y)
                        val clamped = if (dist > maxRadiusPx) delta * (maxRadiusPx / dist) else delta
                        knobOffset = clamped
                        onMove(
                            (clamped.x / maxRadiusPx).coerceIn(-1f, 1f),
                            (-clamped.y / maxRadiusPx).coerceIn(-1f, 1f)
                        )
                    }
                    updateKnob(down.position)
                    drag(down.id) { change ->
                        updateKnob(change.position)
                        change.consume()
                    }
                    knobOffset = Offset.Zero
                    onMove(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(sizeDp * 0.40f)
                .clip(CircleShape)
                .background(InkWhite.copy(alpha = 0.78f))
                .border(2.dp, TacticalAmber, CircleShape)
        )
    }
}

@Composable
private fun FireCapaButton(
    sizeDp: androidx.compose.ui.unit.Dp,
    alpha: Float,
    locked: Boolean,
    glooMode: Boolean,
    modifier: Modifier = Modifier,
    onPressed: (Boolean) -> Unit,
    onCapaDrag: (Float, Float) -> Unit
) {
    val scope = rememberCoroutineScope()
    val dragOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var pressed by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val maxTravelPx = with(density) { 118.dp.toPx() }

    Box(
        modifier = modifier
            .size(sizeDp)
            .pointerInput(maxTravelPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var last = down.position
                    pressed = true
                    onPressed(true)
                    try {
                        drag(down.id) { change ->
                            val delta = change.position - last
                            last = change.position
                            val total = change.position - down.position
                            val dist = total.getDistance()
                            val clamped = if (dist > maxTravelPx) total * (maxTravelPx / dist) else total
                            scope.launch { dragOffset.snapTo(clamped) }
                            onCapaDrag(delta.x, delta.y)
                            change.consume()
                        }
                    } finally {
                        pressed = false
                        onPressed(false)
                        scope.launch {
                            dragOffset.animateTo(
                                Offset.Zero,
                                animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f)
                            )
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Ghost home ring + glowing drag trail connecting anchor -> live button!
        if (pressed && (dragOffset.value.getDistance() > 4f)) {
            Canvas(modifier = Modifier.size(sizeDp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                // Home ghost ring
                drawCircle(
                    color = Color(0x48FFFFFF),
                    radius = size.minDimension * 0.48f,
                    center = center,
                    style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                )
                // Drag pull trail
                drawLine(
                    color = if (dragOffset.value.y < -14f) CapaCrimson else TacticalAmber,
                    start = center,
                    end = center + dragOffset.value,
                    strokeWidth = 8f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            }
        }

        // Dynamic button that literally FOLLOWS your thumb during CAPA drag!
        Box(
            modifier = Modifier
                .offset { IntOffset(dragOffset.value.x.roundToInt(), dragOffset.value.y.roundToInt()) }
                .size(sizeDp)
                .alpha(alpha)
                .clip(CircleShape)
                .background(
                    when {
                        glooMode -> GlooCyan.copy(alpha = 0.72f)
                        pressed && locked -> CapaCrimson.copy(alpha = 0.90f)
                        pressed -> TacticalAmber.copy(alpha = 0.76f)
                        locked -> CapaCrimson.copy(alpha = 0.52f)
                        else -> Color(0x6E1C2330)
                    }
                )
                .border(
                    width = if (locked || pressed || glooMode) 3.dp else 2.dp,
                    color = if (glooMode) InkWhite else if (locked || pressed) TacticalAmber else InkWhite.copy(alpha = 0.85f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = if (glooMode) Icons.Default.Shield else Icons.Default.GpsFixed,
                    contentDescription = "Atirar e puxar capa",
                    tint = InkWhite,
                    modifier = Modifier.size(sizeDp * 0.38f)
                )
                Text(
                    if (glooMode) "PLANTAR" else "CAPA ▲",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (glooMode) InkWhite else TacticalAmber,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun GrenadeHoldButton(
    sizeDp: androidx.compose.ui.unit.Dp,
    alpha: Float,
    count: Int,
    aiming: Boolean,
    modifier: Modifier = Modifier,
    onAimingChange: (Boolean) -> Unit
) {
    Box(
        modifier = modifier
            .size(sizeDp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(if (aiming) CapaCrimson.copy(alpha = 0.78f) else Color(0x6E12161E))
            .border(1.8.dp, if (aiming) TacticalAmber else if (count > 0) CapaCrimson else Color(0x50FFFFFF), CircleShape)
            .pointerInput(count) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onAimingChange(true)
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.changes.none { it.pressed }) break
                        }
                    } finally {
                        onAimingChange(false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.LocalFireDepartment, contentDescription = "Arremessar granada", tint = if (count > 0) CapaCrimson else InkMuted, modifier = Modifier.size(20.dp))
            Text("$count", style = MaterialTheme.typography.labelSmall, color = InkWhite, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HudActionButton(
    id: HudControlId,
    layouts: Map<HudControlId, HudControlLayout>,
    widthPx: Float,
    heightPx: Float,
    density: androidx.compose.ui.unit.Density,
    icon: ImageVector,
    tint: Color,
    active: Boolean = false,
    badge: String? = null,
    labelOverride: String? = null,
    onClick: () -> Unit
) {
    val l = layouts[id] ?: return
    val sizeDp = (id.baseSizeDp * l.scale).dp.coerceAtLeast(48.dp)
    val sizePx = with(density) { sizeDp.toPx() }
    Box(
        modifier = Modifier
            .offset {
                IntOffset((l.x * widthPx - sizePx / 2f).roundToInt(), (l.y * heightPx - sizePx / 2f).roundToInt())
            }
            .size(sizeDp)
            .alpha(l.alpha)
            .clip(CircleShape)
            .background(if (active) tint.copy(alpha = 0.28f) else Color(0x6E12161E))
            .border(1.5.dp, if (active) tint else Color(0x70FFFFFF), CircleShape)
            .clickable(onClick = onClick)
            .testTag("hud_${id.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (labelOverride != null) {
                Text(labelOverride, style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            } else {
                Icon(imageVector = icon, contentDescription = id.label, tint = tint, modifier = Modifier.size(20.dp))
            }
            if (badge != null) {
                Text(badge, style = MaterialTheme.typography.labelSmall, color = InkWhite, fontWeight = FontWeight.Bold, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun WeaponSlotChip(
    name: String,
    ammo: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) TacticalAmber.copy(alpha = 0.26f) else Color.Transparent)
            .border(1.dp, if (selected) TacticalAmber else Color.Transparent, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(name, style = MaterialTheme.typography.labelSmall, color = if (selected) TacticalAmber else InkWhite, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
        Text(ammo, style = MaterialTheme.typography.labelSmall, color = InkMuted, fontSize = 9.sp)
    }
}
