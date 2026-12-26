package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.HudControlId
import com.example.data.HudControlLayout
import com.example.data.defaultHudLayouts
import com.example.ui.theme.CapaCrimson
import com.example.ui.theme.GlooCyan
import com.example.ui.theme.HairlineSlate
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkWhite
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TacticalAmber
import kotlin.math.roundToInt

/**
 * Interactive drag-and-drop landscape HUD editor allowing players to reposition,
 * resize (55%-175%), and change opacity (20%-100%) of every game button.
 */
@Composable
fun HudEditorScreen(
    initialLayouts: Map<HudControlId, HudControlLayout>,
    onSave: (Map<HudControlId, HudControlLayout>) -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit
) {
    val working = remember(initialLayouts) {
        mutableStateMapOf<HudControlId, HudControlLayout>().apply {
            putAll(defaultHudLayouts())
            putAll(initialLayouts)
        }
    }
    var selected by remember { mutableStateOf(HudControlId.FIRE) }
    val selectedLayout = working[selected] ?: HudControlLayout(selected.name, selected.defaultX, selected.defaultY)
    val density = LocalDensity.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(SlateBg)) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        // Background arena preview
        Image(
            painter = painterResource(id = R.drawable.img_lobby_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.35f)
        )

        // Subtle alignment grid for 2/3/4-finger layouts
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridColor = Color(0x28FFFFFF)
            for (i in 1..7) {
                val x = size.width * (i / 8f)
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f)
            }
            for (j in 1..3) {
                val y = size.height * (j / 4f)
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
            }
        }

        // Draggable controls
        HudControlId.entries.forEach { controlId ->
            val layout = working[controlId] ?: return@forEach
            val isSelected = selected == controlId
            val isWide = controlId == HudControlId.WEAPON_BAR
            val wDp = (controlId.baseSizeDp * layout.scale).dp
            val hDp = ((if (isWide) 48f else controlId.baseSizeDp) * layout.scale).dp
            val wPx = with(density) { wDp.toPx() }
            val hPx = with(density) { hDp.toPx() }

            val cx = layout.x * widthPx
            val cy = layout.y * heightPx

            Box(
                modifier = Modifier
                    .offset { IntOffset((cx - wPx / 2f).roundToInt(), (cy - hPx / 2f).roundToInt()) }
                    .size(width = wDp, height = hDp)
                    .alpha(layout.alpha.coerceIn(0.25f, 1f))
                    .clip(if (isWide) RoundedCornerShape(10.dp) else CircleShape)
                    .background(
                        when {
                            isSelected -> TacticalAmber.copy(alpha = 0.28f)
                            controlId == HudControlId.FIRE -> CapaCrimson.copy(alpha = 0.30f)
                            controlId == HudControlId.GLOO -> GlooCyan.copy(alpha = 0.30f)
                            else -> SlateSurface.copy(alpha = 0.72f)
                        }
                    )
                    .border(
                        width = if (isSelected) 2.5.dp else 1.5.dp,
                        color = if (isSelected) TacticalAmber else InkWhite.copy(alpha = 0.7f),
                        shape = if (isWide) RoundedCornerShape(10.dp) else CircleShape
                    )
                    .pointerInput(controlId) {
                        detectTapGestures { selected = controlId }
                    }
                    .pointerInput(controlId, widthPx, heightPx) {
                        detectDragGestures(
                            onDragStart = { selected = controlId },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val cur = working[controlId] ?: return@detectDragGestures
                                val nextX = (cur.x + dragAmount.x / widthPx).coerceIn(0.05f, 0.95f)
                                val nextY = (cur.y + dragAmount.y / heightPx).coerceIn(0.18f, 0.92f)
                                working[controlId] = cur.copy(x = nextX, y = nextY)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = controlId.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = InkWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = (10f * layout.scale.coerceIn(0.8f, 1.3f)).sp
                )
            }
        }

        // Top floating control inspector bar
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SlateBg.copy(alpha = 0.92f))
                .border(1.dp, HairlineSlate, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.width(88.dp)) {
                Text("SELECIONADO", style = MaterialTheme.typography.labelSmall, color = InkMuted, fontSize = 9.sp)
                Text(selected.label.uppercase(), style = MaterialTheme.typography.labelLarge, color = TacticalAmber)
            }

            Column(modifier = Modifier.width(126.dp)) {
                Text("Tamanho ${(selectedLayout.scale * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = InkWhite, fontSize = 10.sp)
                Slider(
                    value = selectedLayout.scale,
                    onValueChange = { working[selected] = selectedLayout.copy(scale = it) },
                    valueRange = 0.55f..1.75f,
                    colors = SliderDefaults.colors(thumbColor = TacticalAmber, activeTrackColor = TacticalAmber),
                    modifier = Modifier.height(26.dp)
                )
            }

            Column(modifier = Modifier.width(126.dp)) {
                Text("Opacidade ${(selectedLayout.alpha * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = InkWhite, fontSize = 10.sp)
                Slider(
                    value = selectedLayout.alpha,
                    onValueChange = { working[selected] = selectedLayout.copy(alpha = it) },
                    valueRange = 0.25f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = GlooCyan, activeTrackColor = GlooCyan),
                    modifier = Modifier.height(26.dp)
                )
            }

            OutlinedButton(
                onClick = {
                    val defs = defaultHudLayouts()
                    working.clear()
                    working.putAll(defs)
                    onReset()
                },
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.height(48.dp).testTag("hud_reset_button")
            ) {
                Text("RESTAURAR", style = MaterialTheme.typography.labelSmall, color = InkWhite)
            }

            OutlinedButton(
                onClick = onClose,
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.height(48.dp).testTag("hud_cancel_button")
            ) {
                Text("VOLTAR", style = MaterialTheme.typography.labelSmall, color = InkMuted)
            }

            Button(
                onClick = {
                    onSave(working.toMap())
                    onClose()
                },
                colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = SlateBg),
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.height(48.dp).testTag("hud_save_button")
            ) {
                Text("SALVAR HUD", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
