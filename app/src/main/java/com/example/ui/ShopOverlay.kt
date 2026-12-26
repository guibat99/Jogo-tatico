package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameMode
import com.example.data.HudSnapshot
import com.example.data.MatchPhase
import com.example.data.WeaponCatalog
import com.example.data.WeaponSpec
import com.example.ui.theme.AllyEmerald
import com.example.ui.theme.ArmorBlue
import com.example.ui.theme.CapaCrimson
import com.example.ui.theme.CashGold
import com.example.ui.theme.GlooCyan
import com.example.ui.theme.HairlineSlate
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkWhite
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TacticalAmber

@Composable
fun ShopOverlay(
    snapshot: HudSnapshot,
    onBuyWeapon: (String) -> Unit,
    onBuyArmor: (String) -> Unit,
    onReadyOrClose: (endBuyPhase: Boolean) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val isTraining = snapshot.mode == GameMode.TRAINING_CAPA

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9A0A0E14))
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(16.dp))
                .background(SlateBg.copy(alpha = 0.96f))
                .border(1.5.dp, TacticalAmber.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isTraining) "ARMARIA DE TREINO" else "LOJA TÁTICA • RODADA ${snapshot.roundNumber}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkWhite
                    )
                    if (!isTraining && snapshot.phase == MatchPhase.BUY_PHASE) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(CapaCrimson.copy(alpha = 0.22f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                "${snapshot.timerSeconds}s",
                                style = MaterialTheme.typography.labelLarge,
                                color = CapaCrimson
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(SlateSurfaceHigh)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.AttachMoney, contentDescription = null, tint = CashGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (isTraining) "LIVRE" else "${snapshot.cash}",
                            style = MaterialTheme.typography.titleMedium,
                            color = CashGold,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = { onReadyOrClose(snapshot.phase == MatchPhase.BUY_PHASE) },
                        colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = SlateBg),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("shop_ready_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (snapshot.phase == MatchPhase.BUY_PHASE) "PRONTO" else "FECHAR", style = MaterialTheme.typography.labelLarge)
                    }

                    IconButton(onClick = { onReadyOrClose(false) }) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar loja", tint = InkMuted)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Tabs
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShopTab("ARMAS", selected = selectedTab == 0) { selectedTab = 0 }
                ShopTab("COLETE & GELO", selected = selectedTab == 1) { selectedTab = 1 }
            }

            Spacer(Modifier.height(10.dp))

            if (selectedTab == 0) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(WeaponCatalog.all, key = { it.id }) { weapon ->
                        val equipped = snapshot.primaryWeaponId == weapon.id || snapshot.secondaryWeaponId == weapon.id
                        val canAfford = isTraining || snapshot.cash >= weapon.price
                        WeaponShopCard(
                            weapon = weapon,
                            equipped = equipped,
                            canAfford = canAfford,
                            isTraining = isTraining,
                            onBuy = { onBuyWeapon(weapon.id) }
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        UtilityCard(
                            title = "Colete Nv. 2",
                            subtitle = "-24% dano no corpo",
                            price = WeaponCatalog.PRICE_VEST_2,
                            badge = if (snapshot.vestLevel >= 2) "NV ${snapshot.vestLevel}" else null,
                            accent = ArmorBlue,
                            enabled = isTraining || snapshot.cash >= WeaponCatalog.PRICE_VEST_2,
                            isTraining = isTraining,
                            onClick = { onBuyArmor("vest2") }
                        )
                    }
                    item {
                        UtilityCard(
                            title = "Colete Nv. 3",
                            subtitle = "-36% dano no corpo",
                            price = WeaponCatalog.PRICE_VEST_3,
                            badge = if (snapshot.vestLevel >= 3) "NV 3" else null,
                            accent = ArmorBlue,
                            enabled = isTraining || snapshot.cash >= WeaponCatalog.PRICE_VEST_3,
                            isTraining = isTraining,
                            onClick = { onBuyArmor("vest3") }
                        )
                    }
                    item {
                        UtilityCard(
                            title = "Capacete Nv. 2",
                            subtitle = "-22% dano de capa",
                            price = WeaponCatalog.PRICE_HELMET_2,
                            badge = if (snapshot.helmetLevel >= 2) "NV ${snapshot.helmetLevel}" else null,
                            accent = TacticalAmber,
                            enabled = isTraining || snapshot.cash >= WeaponCatalog.PRICE_HELMET_2,
                            isTraining = isTraining,
                            onClick = { onBuyArmor("helmet2") }
                        )
                    }
                    item {
                        UtilityCard(
                            title = "Capacete Nv. 3",
                            subtitle = "-34% dano de capa",
                            price = WeaponCatalog.PRICE_HELMET_3,
                            badge = if (snapshot.helmetLevel >= 3) "NV 3" else null,
                            accent = TacticalAmber,
                            enabled = isTraining || snapshot.cash >= WeaponCatalog.PRICE_HELMET_3,
                            isTraining = isTraining,
                            onClick = { onBuyArmor("helmet3") }
                        )
                    }
                    item {
                        UtilityCard(
                            title = "Parede de Gelo",
                            subtitle = "Cobertura 3D curva (${snapshot.glooCount}/${WeaponCatalog.MAX_GLOO})",
                            price = WeaponCatalog.PRICE_GLOO,
                            badge = "x${snapshot.glooCount}",
                            accent = GlooCyan,
                            enabled = snapshot.glooCount < WeaponCatalog.MAX_GLOO && (isTraining || snapshot.cash >= WeaponCatalog.PRICE_GLOO),
                            isTraining = isTraining,
                            onClick = { onBuyArmor("gloo") }
                        )
                    }
                    item {
                        UtilityCard(
                            title = "Kit Médico",
                            subtitle = "Recupera +75 HP (${snapshot.medkitCount}/${WeaponCatalog.MAX_MEDKIT})",
                            price = WeaponCatalog.PRICE_MEDKIT,
                            badge = "x${snapshot.medkitCount}",
                            accent = AllyEmerald,
                            enabled = snapshot.medkitCount < WeaponCatalog.MAX_MEDKIT && (isTraining || snapshot.cash >= WeaponCatalog.PRICE_MEDKIT),
                            isTraining = isTraining,
                            onClick = { onBuyArmor("medkit") }
                        )
                    }
                    item {
                        UtilityCard(
                            title = "Granada",
                            subtitle = "Explosão em área (${snapshot.grenadeCount}/${WeaponCatalog.MAX_GRENADE})",
                            price = WeaponCatalog.PRICE_GRENADE,
                            badge = "x${snapshot.grenadeCount}",
                            accent = CapaCrimson,
                            enabled = snapshot.grenadeCount < WeaponCatalog.MAX_GRENADE && (isTraining || snapshot.cash >= WeaponCatalog.PRICE_GRENADE),
                            isTraining = isTraining,
                            onClick = { onBuyArmor("grenade") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShopTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) TacticalAmber else SlateSurface)
            .border(1.dp, if (selected) TacticalAmber else HairlineSlate, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) SlateBg else InkMuted
        )
    }
}

@Composable
private fun WeaponShopCard(
    weapon: WeaponSpec,
    equipped: Boolean,
    canAfford: Boolean,
    isTraining: Boolean,
    onBuy: () -> Unit
) {
    val accent = Color(weapon.accentColorHex)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (equipped) SlateSurfaceHigh else SlateSurface)
            .border(
                width = if (equipped) 1.5.dp else 1.dp,
                color = if (equipped) AllyEmerald else if (canAfford) HairlineSlate else Color(0xFF282E3A),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(enabled = canAfford && !equipped, onClick = onBuy)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                weapon.category.label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontSize = 10.sp
            )
            Text(
                text = when {
                    equipped -> "EQUIPADA"
                    isTraining || weapon.price == 0 -> "GRÁTIS"
                    else -> "$${weapon.price}"
                },
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    equipped -> AllyEmerald
                    canAfford -> CashGold
                    else -> InkMuted
                },
                fontSize = 12.sp
            )
        }
        Text(weapon.name, style = MaterialTheme.typography.titleMedium, color = InkWhite, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Corpo ${weapon.bodyDamage}", style = MaterialTheme.typography.labelSmall, color = InkMuted)
            Text("Capa ${weapon.headDamage}", style = MaterialTheme.typography.labelSmall, color = CapaCrimson, fontWeight = FontWeight.Bold)
        }
        // Capa Rating Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(SlateBg)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(weapon.capaRating / 100f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(accent)
            )
        }
    }
}

@Composable
private fun UtilityCard(
    title: String,
    subtitle: String,
    price: Int,
    badge: String?,
    accent: Color,
    enabled: Boolean,
    isTraining: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SlateSurface)
            .border(1.dp, if (enabled) accent.copy(alpha = 0.55f) else HairlineSlate, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (title.contains("Kit")) Icons.Default.Favorite else Icons.Default.Shield,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            if (badge != null) {
                Text(badge, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
            }
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = InkWhite)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = InkMuted)
        Text(
            text = if (isTraining) "GRÁTIS" else "$$price",
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) CashGold else InkMuted
        )
    }
}
