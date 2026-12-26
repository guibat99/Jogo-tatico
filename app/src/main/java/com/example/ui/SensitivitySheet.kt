package com.example.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.data.AimMode
import com.example.data.SensitivitySettings
import com.example.ui.theme.CapaCrimson
import com.example.ui.theme.GlooCyan
import com.example.ui.theme.HairlineSlate
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkWhite
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TacticalAmber

@Composable
fun SensitivitySheet(
    settings: SensitivitySettings,
    onChange: (SensitivitySettings) -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAD090C12))
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.92f)
                .clip(RoundedCornerShape(16.dp))
                .background(SlateBg)
                .border(1.5.dp, TacticalAmber.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("SENSIBILIDADE & MIRA", style = MaterialTheme.typography.headlineSmall, color = InkWhite)
                    Text("Salvo automaticamente no aparelho", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PresetChip("PADRÃO") { onChange(SensitivitySettings.PRESET_DEFAULT.copy(sfxEnabled = settings.sfxEnabled, vibrationEnabled = settings.vibrationEnabled, aimMode = settings.aimMode)) }
                    PresetChip("ALTA MOBILE") { onChange(SensitivitySettings.PRESET_HIGH_MOBILE.copy(sfxEnabled = settings.sfxEnabled, vibrationEnabled = settings.vibrationEnabled, aimMode = settings.aimMode)) }
                    PresetChip("PRO") { onChange(SensitivitySettings.PRESET_PRO_EMULATOR.copy(sfxEnabled = settings.sfxEnabled, vibrationEnabled = settings.vibrationEnabled, aimMode = settings.aimMode)) }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_sensitivity_button")) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar sensibilidade", tint = InkWhite)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left column: Sliders (0..200)
                Column(
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SensSlider("Geral", settings.general, 200f, TacticalAmber) { onChange(settings.copy(general = it)) }
                    SensSlider("Ponto Vermelho", settings.redDot, 200f, CapaCrimson) { onChange(settings.copy(redDot = it)) }
                    SensSlider("Mira 2x", settings.scope2x, 200f, GlooCyan) { onChange(settings.copy(scope2x = it)) }
                    SensSlider("Mira 4x", settings.scope4x, 200f, GlooCyan) { onChange(settings.copy(scope4x = it)) }
                    SensSlider("Luneta AWM", settings.scopeAwm, 200f, TacticalAmber) { onChange(settings.copy(scopeAwm = it)) }
                    SensSlider("Puxada de Capa (Arraste)", settings.capaDragBoost, 200f, CapaCrimson) { onChange(settings.copy(capaDragBoost = it)) }
                    SensSlider("Botão de Atirar (%)", settings.fireButtonSize, 100f, TacticalAmber, min = 25f) { onChange(settings.copy(fireButtonSize = it)) }
                }

                // Right column: Aim mode + audio/haptics
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("PRECISÃO DA MIRA", style = MaterialTheme.typography.labelLarge, color = TacticalAmber)
                    AimMode.entries.forEach { mode ->
                        val selected = settings.aimMode == mode
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) SlateSurfaceHigh else SlateSurface)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) GlooCyan else HairlineSlate,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onChange(settings.copy(aimMode = mode)) }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Text(
                                mode.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) GlooCyan else InkWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(mode.description, style = MaterialTheme.typography.labelSmall, color = InkMuted)
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    ToggleRow("Efeitos Sonoros (Tiros / Capa)", settings.sfxEnabled) {
                        onChange(settings.copy(sfxEnabled = it))
                    }
                    ToggleRow("Vibração ao dar Capa", settings.vibrationEnabled) {
                        onChange(settings.copy(vibrationEnabled = it))
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SlateSurfaceHigh)
            .border(1.dp, HairlineSlate, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalAmber, fontWeight = FontWeight.Bold, fontSize = 10.sp)
    }
}

@Composable
private fun SensSlider(
    label: String,
    value: Int,
    max: Float,
    accent: Color,
    min: Float = 1f,
    onValue: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(SlateSurface)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = InkWhite)
            Text("$value", style = MaterialTheme.typography.labelLarge, color = accent)
        }
        Slider(
            value = value.toFloat().coerceIn(min, max),
            onValueChange = { onValue(it.toInt()) },
            valueRange = min..max,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = HairlineSlate
            ),
            modifier = Modifier.height(30.dp)
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(SlateSurface)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = InkWhite)
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedThumbColor = SlateBg, checkedTrackColor = TacticalAmber)
        )
    }
}
