package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GameEngine
import com.example.game.UiState
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PanelDark
import com.example.ui.theme.SolarGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Asphalt-grade minimalist motorsport HUD overlay with chamfered telemetry plates,
 * signature top-center nitro shockwave bar, speed lines, and precision touch triggers.
 */
@Composable
fun RaceHudOverlay(
    state: UiState,
    engine: GameEngine
) {
    val accent = MaterialTheme.colorScheme.primary
    val plateShape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle radial nitro speed lines & takedown shock vignette
        if (state.nitroActive || state.slowMoActive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.50f
                val lineColor = if (state.slowMoActive) Color(0x66FF4228) else accent.copy(alpha = 0.24f)
                for (i in 0 until 20) {
                    val angle = (i / 20f) * (Math.PI * 2.0)
                    val sx = cx + Math.cos(angle).toFloat() * size.minDimension * 0.36f
                    val sy = cy + Math.sin(angle).toFloat() * size.minDimension * 0.36f
                    val ex = cx + Math.cos(angle).toFloat() * size.maxDimension * 0.78f
                    val ey = cy + Math.sin(angle).toFloat() * size.maxDimension * 0.78f
                    drawLine(lineColor, Offset(sx, sy), Offset(ex, ey), strokeWidth = 2.5f, cap = StrokeCap.Round)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // --- Top Asphalt Telemetry Bar ---
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    // Digital Speedometer + Distance Plate
                    Row(
                        modifier = Modifier
                            .clip(plateShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(PanelDark.copy(alpha = 0.86f), PanelDark.copy(alpha = 0.55f))
                                )
                            )
                            .border(1.dp, accent.copy(alpha = 0.65f), plateShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = state.speedKmh.toString().padStart(3, '0'),
                            style = MaterialTheme.typography.displayMedium.copy(
                                color = if (state.nitroActive) accent else TextPrimary,
                                fontStyle = FontStyle.Italic,
                                fontSize = 34.sp
                            )
                        )
                        Column(modifier = Modifier.padding(bottom = 3.dp)) {
                            Text(
                                text = stringResource(R.string.label_kmh),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = accent,
                                    fontSize = 10.sp,
                                    letterSpacing = 1.6.sp
                                )
                            )
                            Text(
                                text = "${state.distanceM}M",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            )
                        }
                    }

                    // Top-Center Cash + Heat + Pause cluster
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.policeHeatActive) {
                            Row(
                                modifier = Modifier
                                    .clip(CutCornerShape(6.dp))
                                    .background(DangerRed.copy(alpha = 0.90f))
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.LocalPolice,
                                    contentDescription = stringResource(R.string.label_police_heat),
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "HEAT ${state.policeHeatSec.toInt()}S",
                                    style = MaterialTheme.typography.labelMedium.copy(color = Color.White)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(plateShape)
                                .background(PanelDark.copy(alpha = 0.78f))
                                .border(1.dp, SolarGold.copy(alpha = 0.65f), plateShape)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "$${state.runCash}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = SolarGold,
                                    fontStyle = FontStyle.Italic
                                )
                            )
                        }

                        IconButton(
                            onClick = { engine.togglePause() },
                            modifier = Modifier
                                .testTag("hud_pause_button")
                                .clip(CutCornerShape(8.dp))
                                .background(PanelDark.copy(alpha = 0.78f))
                                .border(1.dp, Color.White.copy(alpha = 0.28f), CutCornerShape(8.dp))
                        ) {
                            Icon(
                                Icons.Default.Pause,
                                contentDescription = stringResource(R.string.cd_pause),
                                tint = TextPrimary
                            )
                        }
                    }
                }

                // Signature Asphalt 9 Top-Center Segmented Nitro Shockwave Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CutCornerShape(3.dp))
                        .background(PanelDark.copy(alpha = 0.80f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.26f), CutCornerShape(3.dp))
                ) {
                    val fill = (state.nitroPct / 100f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fill)
                            .height(8.dp)
                            .background(
                                Brush.horizontalGradient(
                                    if (state.nitroActive) {
                                        listOf(accent, Color.White, SolarGold, Color(0xFFFF4228))
                                    } else {
                                        listOf(accent.copy(alpha = 0.55f), accent)
                                    }
                                )
                            )
                    )
                }

                // Compact Active Mission Progress Strip
                state.activeMission?.let { mission ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .clip(CutCornerShape(6.dp))
                            .background(PanelDark.copy(alpha = 0.62f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = mission.description.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = TextPrimary,
                                fontSize = 10.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = state.activeMissionText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = accent,
                                fontSize = 10.sp
                            )
                        )
                    }
                    LinearProgressIndicator(
                        progress = { state.activeMissionProgress01 },
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(2.dp),
                        color = accent,
                        trackColor = Color.White.copy(alpha = 0.12f)
                    )
                }
            }

            // --- Center Floating Event Banner ---
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                contentAlignment = Alignment.Center
            ) {
                state.popup?.let { popup ->
                    val popColor = Color(popup.accentHex)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp))
                            .background(PanelDark.copy(alpha = 0.84f))
                            .border(1.5.dp, popColor, CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp))
                            .padding(horizontal = 24.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = popup.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                color = popColor,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp
                            )
                        )
                        if (popup.subtitle.isNotBlank()) {
                            Text(
                                text = popup.subtitle,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = TextPrimary,
                                    letterSpacing = 1.4.sp
                                )
                            )
                        }
                    }
                }
            }

            // --- Sleek Minimal Precision Touch Controls ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TacticalPad(
                        label = stringResource(R.string.cd_steer_left),
                        tag = "steer_left_btn",
                        accent = accent,
                        modifier = Modifier.size(width = 74.dp, height = 60.dp),
                        onDownChange = { engine.setSteerLeft(it) }
                    ) { pressed ->
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = null,
                            tint = if (pressed) Color.Black else Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    TacticalPad(
                        label = stringResource(R.string.cd_steer_right),
                        tag = "steer_right_btn",
                        accent = accent,
                        modifier = Modifier.size(width = 74.dp, height = 60.dp),
                        onDownChange = { engine.setSteerRight(it) }
                    ) { pressed ->
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = if (pressed) Color.Black else Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TacticalPad(
                        label = stringResource(R.string.cd_drift),
                        tag = "drift_btn",
                        accent = SolarGold,
                        modifier = Modifier.size(width = 78.dp, height = 60.dp),
                        onDownChange = { engine.setDrift(it) }
                    ) { pressed ->
                        Text(
                            text = stringResource(R.string.label_drift),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = if (pressed) Color.Black else SolarGold,
                                fontStyle = FontStyle.Italic,
                                letterSpacing = 1.4.sp
                            )
                        )
                    }

                    TacticalPad(
                        label = stringResource(R.string.cd_nitro),
                        tag = "nitro_btn",
                        accent = accent,
                        modifier = Modifier.size(width = 88.dp, height = 68.dp),
                        onDownChange = { engine.setNitro(it) }
                    ) { pressed ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.Bolt,
                                contentDescription = null,
                                tint = if (pressed) Color.Black else accent,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = stringResource(R.string.label_nitro),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (pressed) Color.Black else accent,
                                    fontStyle = FontStyle.Italic,
                                    letterSpacing = 1.4.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TacticalPad(
    label: String,
    tag: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onDownChange: (Boolean) -> Unit,
    content: @Composable (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val shape = CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp)

    Box(
        modifier = modifier
            .testTag(tag)
            .semantics { contentDescription = label }
            .clip(shape)
            .background(if (pressed) accent else PanelDark.copy(alpha = 0.56f))
            .border(
                width = if (pressed) 2.dp else 1.25.dp,
                color = if (pressed) Color.White else accent.copy(alpha = 0.72f),
                shape = shape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onDownChange(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onDownChange(false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        content(pressed)
    }
}
