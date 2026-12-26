package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HudSnapshot
import com.example.data.PlayerStats
import com.example.data.Team
import com.example.ui.theme.AllyEmerald
import com.example.ui.theme.CapaCrimson
import com.example.ui.theme.CashGold
import com.example.ui.theme.GlooCyan
import com.example.ui.theme.HairlineSlate
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkWhite
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TacticalAmber

@Composable
fun RoundEndBanner(snapshot: HudSnapshot) {
    val summary = snapshot.roundSummary ?: return
    val won = summary.winner == Team.ALLY
    val accent = if (won) AllyEmerald else CapaCrimson
    Box(
        modifier = Modifier.fillMaxSize().padding(top = 66.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(SlateBg.copy(alpha = 0.90f))
                .border(2.dp, accent, RoundedCornerShape(14.dp))
                .padding(horizontal = 32.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (won) "VITÓRIA NA RODADA" else "DERROTA NA RODADA",
                style = MaterialTheme.typography.headlineLarge,
                color = accent,
                letterSpacing = 1.5.sp
            )
            Text(summary.reason, style = MaterialTheme.typography.bodyMedium, color = InkMuted)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text("Abates: ${summary.killsThisRound}", style = MaterialTheme.typography.labelLarge, color = InkWhite)
                Text("Capas: ${summary.headshotsThisRound}", style = MaterialTheme.typography.labelLarge, color = CapaCrimson)
                Text("+$${summary.cashEarned}", style = MaterialTheme.typography.labelLarge, color = CashGold)
            }
        }
    }
}

@Composable
fun PauseOverlay(
    onResume: () -> Unit,
    onOpenSensitivity: () -> Unit,
    onOpenHudEditor: () -> Unit,
    onExitToLobby: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xA80B0F16)).safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(340.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SlateBg)
                .border(1.5.dp, TacticalAmber.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("PAUSA", style = MaterialTheme.typography.headlineLarge, color = InkWhite)
            Button(
                onClick = onResume,
                colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = SlateBg),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_button")
            ) {
                Text("CONTINUAR PARTIDA", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onOpenSensitivity,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("SENSIBILIDADE & MIRA", style = MaterialTheme.typography.labelLarge, color = InkWhite)
            }
            OutlinedButton(
                onClick = onOpenHudEditor,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("EDITAR HUD LIVRE", style = MaterialTheme.typography.labelLarge, color = GlooCyan)
            }
            OutlinedButton(
                onClick = onExitToLobby,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("SAIR PARA O LOBBY", style = MaterialTheme.typography.labelLarge, color = CapaCrimson)
            }
        }
    }
}

@Composable
fun MatchOverOverlay(
    snapshot: HudSnapshot,
    onPlayAgain: () -> Unit,
    onBackToLobby: () -> Unit
) {
    val accent = if (snapshot.matchWon) TacticalAmber else CapaCrimson
    val hsRate = if (snapshot.matchKills == 0) 0 else (snapshot.matchHeadshots * 100 / snapshot.matchKills)
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xC2090D14)).safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(SlateBg)
                .border(2.dp, accent, RoundedCornerShape(18.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (snapshot.matchWon) "BOOYAH!" else "DERROTA",
                style = MaterialTheme.typography.displayLarge,
                color = accent
            )
            Text(
                text = "PLACAR FINAL  ${snapshot.allyRoundsWon}  ×  ${snapshot.enemyRoundsWon}",
                style = MaterialTheme.typography.titleMedium,
                color = InkWhite
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SlateSurface)
                    .padding(vertical = 12.dp, horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SummaryStat("ABATES", "${snapshot.matchKills}", InkWhite)
                SummaryStat("CAPAS", "${snapshot.matchHeadshots}", CapaCrimson)
                SummaryStat("TAXA HS", "$hsRate%", TacticalAmber)
                SummaryStat("DANO", "${snapshot.matchDamage}", GlooCyan)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onBackToLobby,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("LOBBY", style = MaterialTheme.typography.labelLarge, color = InkWhite)
                }
                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = SlateBg),
                    modifier = Modifier.weight(1.3f).height(48.dp).testTag("play_again_button")
                ) {
                    Text("JOGAR NOVAMENTE", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun StatsModal(stats: PlayerStats, onClose: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xB3090C12)).safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(440.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SlateBg)
                .border(1.5.dp, AllyEmerald.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("RECORDES LOCAIS", style = MaterialTheme.typography.headlineSmall, color = InkWhite)
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SlateSurface).padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryStat("PARTIDAS", "${stats.matchesPlayed}", InkWhite)
                SummaryStat("VITÓRIAS", "${stats.matchesWon}", AllyEmerald)
                SummaryStat("RODADAS", "${stats.roundsWon}", GlooCyan)
            }
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SlateSurface).padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryStat("ABATES", "${stats.totalKills}", InkWhite)
                SummaryStat("CAPAS", "${stats.totalHeadshots}", CapaCrimson)
                SummaryStat("TAXA HS", "${stats.headshotRate}%", TacticalAmber)
            }
            Text("Dano total acumulado: ${stats.totalDamage}", style = MaterialTheme.typography.labelSmall, color = InkMuted)
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = SlateBg),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("FECHAR", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkMuted, fontSize = 10.sp)
    }
}
