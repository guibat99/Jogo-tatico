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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CharacterModelMode
import com.example.data.CharacterModelSettings
import com.example.data.GlbModelInfo
import com.example.data.GlbTargetScope
import com.example.ui.theme.AllyEmerald
import com.example.ui.theme.CapaCrimson
import com.example.ui.theme.GlooCyan
import com.example.ui.theme.HairlineSlate
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkWhite
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TacticalAmber
import kotlin.math.roundToInt

@Composable
fun CharacterModelSheet(
    settings: CharacterModelSettings,
    glbInfo: GlbModelInfo?,
    loading: Boolean,
    errorMessage: String?,
    onChange: (CharacterModelSettings) -> Unit,
    onImportGlb: () -> Unit,
    onRemoveGlb: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB3090C12))
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.92f)
                .clip(RoundedCornerShape(16.dp))
                .background(SlateBg)
                .border(1.5.dp, GlooCyan.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("PERSONAGEM 3D (.GLB)", style = MaterialTheme.typography.headlineSmall, color = InkWhite)
                    Text("Use o visual procedural ou importe um modelo glTF 2.0", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_character_modal_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Fechar seletor de personagem", tint = InkWhite)
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Left column: Mode toggle + Import + Status
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("MODELO ATIVO", style = MaterialTheme.typography.labelLarge, color = TacticalAmber)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ModelModeCard(
                            icon = Icons.Default.Person,
                            title = "Procedural",
                            sub = "Estilo urbano",
                            selected = settings.mode == CharacterModelMode.PROCEDURAL,
                            accent = TacticalAmber,
                            modifier = Modifier.weight(1f),
                            testTag = "select_mode_procedural"
                        ) {
                            onChange(settings.copy(mode = CharacterModelMode.PROCEDURAL))
                        }
                        ModelModeCard(
                            icon = Icons.Default.ViewInAr,
                            title = "Arquivo .glb",
                            sub = if (glbInfo != null) "Pronto" else "Importar",
                            selected = settings.mode == CharacterModelMode.GLB,
                            accent = GlooCyan,
                            modifier = Modifier.weight(1f),
                            testTag = "select_mode_glb"
                        ) {
                            if (glbInfo != null) {
                                onChange(settings.copy(mode = CharacterModelMode.GLB))
                            } else {
                                onImportGlb()
                            }
                        }
                    }

                    // Active GLB info / error card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SlateSurface)
                            .border(1.dp, HairlineSlate, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (loading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = GlooCyan
                                )
                                Text("Lendo malha e texturas do .glb...", style = MaterialTheme.typography.bodySmall, color = InkWhite)
                            }
                        } else if (glbInfo != null) {
                            Text(
                                text = glbInfo.fileName,
                                style = MaterialTheme.typography.titleSmall,
                                color = AllyEmerald,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${glbInfo.triangleCount} triângulos • ${glbInfo.primitiveCount} partes • ${glbInfo.textureCount} texturas",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted
                            )
                        } else {
                            Text(
                                text = "Nenhum .glb importado ainda",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkWhite
                            )
                            Text(
                                text = "Importe um personagem .glb (glTF 2.0, máx. 35 MB) do seu aparelho ou coloque em assets/character.glb.",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted
                            )
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = CapaCrimson
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onImportGlb,
                            enabled = !loading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GlooCyan,
                                contentColor = SlateBg
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_glb_button")
                        ) {
                            Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (glbInfo == null) "IMPORTAR .GLB" else "TROCAR .GLB",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (glbInfo != null && !glbInfo.isBundledAsset) {
                            OutlinedButton(
                                onClick = onRemoveGlb,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("remove_glb_button")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Remover arquivo .glb", tint = CapaCrimson, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Right column: Orientation, Scope & Scale
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("ROTAÇÃO FRONTAL", style = MaterialTheme.typography.labelLarge, color = TacticalAmber)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0f, 90f, 180f, 270f).forEach { deg ->
                            val selected = settings.glbYawOffsetDeg.roundToInt() == deg.roundToInt()
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) GlooCyan.copy(alpha = 0.24f) else SlateSurface)
                                    .border(1.dp, if (selected) GlooCyan else HairlineSlate, RoundedCornerShape(8.dp))
                                    .clickable { onChange(settings.copy(glbYawOffsetDeg = deg)) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "${deg.toInt()}°",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) GlooCyan else InkWhite,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Text("APLICAR MODELO EM", style = MaterialTheme.typography.labelLarge, color = TacticalAmber)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GlbTargetScope.entries.forEach { scope ->
                            val selected = settings.targetScope == scope
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) TacticalAmber.copy(alpha = 0.22f) else SlateSurface)
                                    .border(1.dp, if (selected) TacticalAmber else HairlineSlate, RoundedCornerShape(8.dp))
                                    .clickable { onChange(settings.copy(targetScope = scope)) }
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    scope.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) TacticalAmber else InkWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(SlateSurface)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Escala do modelo", style = MaterialTheme.typography.labelSmall, color = InkWhite)
                            Text("${(settings.glbScaleMultiplier * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = GlooCyan)
                        }
                        Slider(
                            value = settings.glbScaleMultiplier.coerceIn(0.65f, 1.45f),
                            onValueChange = { onChange(settings.copy(glbScaleMultiplier = it)) },
                            valueRange = 0.65f..1.45f,
                            colors = SliderDefaults.colors(
                                thumbColor = GlooCyan,
                                activeTrackColor = GlooCyan,
                                inactiveTrackColor = HairlineSlate
                            ),
                            modifier = Modifier.height(30.dp)
                        )
                    }

                    Text(
                        text = "Dica: a altura é ajustada automaticamente (~1,78 m) e o giro de 180° costuma alinhar modelos exportados do Blender, Mixamo e Ready Player Me.",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelModeCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    sub: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) SlateSurfaceHigh else SlateSurface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else HairlineSlate,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) accent else InkMuted, modifier = Modifier.size(20.dp))
        Text(title, style = MaterialTheme.typography.labelLarge, color = if (selected) accent else InkWhite, maxLines = 1)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = InkMuted, fontSize = 9.sp, maxLines = 1)
    }
}
