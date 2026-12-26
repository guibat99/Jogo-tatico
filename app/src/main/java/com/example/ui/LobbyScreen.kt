package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CharacterModelMode
import com.example.data.CharacterModelSettings
import com.example.data.GameMode
import com.example.data.PlayerStats
import com.example.data.SensitivitySettings
import com.example.ui.theme.AllyEmerald
import com.example.ui.theme.CapaCrimson
import com.example.ui.theme.GlooCyan
import com.example.ui.theme.HairlineSlate
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkWhite
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TacticalAmber

@Composable
fun LobbyScreen(
    stats: PlayerStats,
    settings: SensitivitySettings,
    characterModel: CharacterModelSettings,
    onPlay: (GameMode) -> Unit,
    onOpenSensitivity: () -> Unit,
    onOpenHudEditor: () -> Unit,
    onOpenCharacter: () -> Unit,
    onOpenStats: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(SlateBg)) {
        // Full-bleed golden hour Clock Tower hero art
        Image(
            painter = painterResource(id = R.drawable.img_lobby_bg),
            contentDescription = stringResource(R.string.cd_lobby_background),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Asymmetric dark slate gradient scrim on left side for crisp typography readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xEC0E131B),
                        0.42f to Color(0xB8111722),
                        0.72f to Color(0x38111722),
                        1.0f to Color(0x550D121A)
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Hero & Primary Actions
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(340.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Brand lockup
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_torre_logo),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.5.dp, TacticalAmber.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    )
                    Column {
                        Text(
                            text = "TORRE TÁTICA",
                            style = MaterialTheme.typography.headlineLarge,
                            color = InkWhite,
                            letterSpacing = 2.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(CapaCrimson)
                            )
                            Text(
                                text = "CLOCK TOWER  •  CONTRA-SQUAD 4x4",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Career quick stats bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SlateSurface.copy(alpha = 0.80f))
                        .border(1.dp, HairlineSlate, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MiniStat("VITÓRIAS", "${stats.matchesWon}", AllyEmerald)
                    MiniStat("ABATES", "${stats.totalKills}", InkWhite)
                    MiniStat("CAPAS", "${stats.totalHeadshots}", CapaCrimson)
                    MiniStat("TAXA HS", "${stats.headshotRate}%", TacticalAmber)
                }

                // Primary CTAs
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onPlay(GameMode.CLASH_SQUAD) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TacticalAmber,
                            contentColor = SlateBg
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("play_clash_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "JOGAR CONTRA-SQUAD",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onPlay(GameMode.TRAINING_CAPA) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SlateSurface.copy(alpha = 0.90f),
                                contentColor = InkWhite
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .border(1.dp, CapaCrimson.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                                .testTag("play_training_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.GpsFixed,
                                contentDescription = null,
                                tint = CapaCrimson,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "TREINO CAPA",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        // Active Aim Mode pill
                        Surface(
                            color = SlateSurface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .border(1.dp, HairlineSlate, RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenSensitivity)
                                .padding(horizontal = 12.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("MIRA", style = MaterialTheme.typography.labelSmall, color = InkMuted, fontSize = 9.sp)
                                Text(
                                    settings.aimMode.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlooCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Right Floating Utility Dock
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End
            ) {
                LobbyTileButton(
                    icon = Icons.Default.ViewInAr,
                    label = "PERSONAGEM 3D",
                    sub = if (characterModel.mode == CharacterModelMode.GLB && characterModel.glbFileName.isNotBlank()) {
                        characterModel.glbFileName
                    } else {
                        "Procedural / importar .glb"
                    },
                    accent = GlooCyan,
                    testTag = "open_character_button",
                    onClick = onOpenCharacter
                )
                LobbyTileButton(
                    icon = Icons.Default.Tune,
                    label = "SENSIBILIDADE",
                    sub = "Geral ${settings.general} • Capa ${settings.capaDragBoost}",
                    accent = TacticalAmber,
                    testTag = "open_sensitivity_button",
                    onClick = onOpenSensitivity
                )
                LobbyTileButton(
                    icon = Icons.Default.TouchApp,
                    label = "HUD LIVRE",
                    sub = "Arraste botões e tamanho",
                    accent = GlooCyan,
                    testTag = "open_hud_editor_button",
                    onClick = onOpenHudEditor
                )
                LobbyTileButton(
                    icon = Icons.Default.BarChart,
                    label = "RECORDES",
                    sub = "${stats.matchesPlayed} partidas salvas",
                    accent = AllyEmerald,
                    testTag = "open_stats_button",
                    onClick = onOpenStats
                )
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkMuted, fontSize = 10.sp)
    }
}

@Composable
private fun LobbyTileButton(
    icon: ImageVector,
    label: String,
    sub: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .width(214.dp)
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xD2141A24))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
        }
        Column {
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = InkWhite, maxLines = 1)
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}
