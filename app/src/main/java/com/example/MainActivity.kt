package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.game.GameConfig
import com.example.game.GameEngine
import com.example.game.GameMode
import com.example.game.HighwayRenderer
import com.example.game.UiState
import com.example.ui.GarageOverlay
import com.example.ui.MissionsOverlay
import com.example.ui.RaceHudOverlay
import com.example.ui.theme.ApexVelocityTheme
import com.example.ui.theme.DangerRed
import com.example.ui.theme.OutlineGlass
import com.example.ui.theme.PanelDark
import com.example.ui.theme.SolarGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {

    private lateinit var engine: GameEngine
    private var glView: GLSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        engine = GameEngine(applicationContext)

        setContent {
            val uiState by engine.uiState.collectAsState()
            val theme = GameConfig.THEMES[uiState.save.selectedTheme]
                ?: GameConfig.THEMES.values.first()

            ApexVelocityTheme(
                accentColor = Color(theme.accentHex),
                secondaryColor = Color(theme.secondaryHex)
            ) {
                BackHandler(enabled = uiState.mode != GameMode.MENU) {
                    when (uiState.mode) {
                        GameMode.PLAYING -> engine.togglePause()
                        GameMode.PAUSED -> engine.goToMenu()
                        GameMode.GARAGE, GameMode.MISSIONS, GameMode.GAME_OVER -> engine.goToMenu()
                        GameMode.MENU -> Unit
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Always-live 3D OpenGL ES 2.0 Highway & Garage Turntable
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                preserveEGLContextOnPause = true
                                setRenderer(HighwayRenderer(engine))
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                glView = this
                            }
                        }
                    )

                    when (uiState.mode) {
                        GameMode.MENU -> MenuOverlay(uiState, engine)
                        GameMode.GARAGE -> GarageOverlay(uiState, engine)
                        GameMode.MISSIONS -> MissionsOverlay(uiState, engine)
                        GameMode.PLAYING -> RaceHudOverlay(uiState, engine)
                        GameMode.PAUSED -> {
                            RaceHudOverlay(uiState, engine)
                            PauseOverlay(engine)
                        }
                        GameMode.GAME_OVER -> GameOverOverlay(uiState, engine)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
        engine.onResume()
    }

    override fun onPause() {
        super.onPause()
        engine.onPause()
        glView?.onPause()
    }

    // Desktop / Hardware Keyboard controls (Arrow/WASD + Spacebar nitro + Shift drift)
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> {
                engine.setSteerLeft(true); return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
                engine.setSteerRight(true); return true
            }
            KeyEvent.KEYCODE_SPACE -> {
                engine.setNitro(true); return true
            }
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT, KeyEvent.KEYCODE_S -> {
                engine.setDrift(true); return true
            }
            KeyEvent.KEYCODE_P -> {
                if (engine.mode == GameMode.PLAYING || engine.mode == GameMode.PAUSED) {
                    engine.togglePause(); return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> {
                engine.setSteerLeft(false); return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
                engine.setSteerRight(false); return true
            }
            KeyEvent.KEYCODE_SPACE -> {
                engine.setNitro(false); return true
            }
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT, KeyEvent.KEYCODE_S -> {
                engine.setDrift(false); return true
            }
        }
        return super.onKeyUp(keyCode, event)
    }
}

@Composable
private fun MenuOverlay(
    state: UiState,
    engine: GameEngine
) {
    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0x99070A14), Color(0x11070A14), Color(0xCC070A14))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Utility Bar (Cash + Best + Audio Mute)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(PanelDark.copy(alpha = 0.80f))
                        .border(1.dp, SolarGold.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "$${state.save.cash}",
                        style = MaterialTheme.typography.titleMedium.copy(color = SolarGold)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(PanelDark.copy(alpha = 0.72f))
                        .border(1.dp, OutlineGlass, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "BEST ${state.save.bestDistanceM}M",
                        style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary)
                    )
                }
            }

            IconButton(
                onClick = { engine.toggleMute() },
                modifier = Modifier
                    .testTag("menu_mute_btn")
                    .clip(CircleShape)
                    .background(PanelDark.copy(alpha = 0.8f))
                    .border(1.dp, OutlineGlass, CircleShape)
            ) {
                Icon(
                    imageVector = if (state.save.muted) Icons.AutoMirrored.Filled.VolumeOff
                    else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = stringResource(R.string.cd_mute),
                    tint = if (state.save.muted) TextSecondary else accent
                )
            }
        }

        // Hero Title floating cleanly above gleaming 3D showroom supercar
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "APEX VELOCITY",
                style = MaterialTheme.typography.displayLarge.copy(
                    color = TextPrimary,
                    fontStyle = FontStyle.Italic,
                    fontSize = 38.sp,
                    letterSpacing = 4.sp
                )
            )
            Text(
                text = "HIGHWAY LEGENDS",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = accent,
                    letterSpacing = 5.sp
                )
            )
            Spacer(Modifier.height(10.dp))
            // Sleek Angled Theme Switcher Chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GameConfig.ThemeId.entries.forEach { tId ->
                    val active = state.save.selectedTheme == tId
                    val tColor = Color(GameConfig.THEMES[tId]?.accentHex ?: 0xFF0DF2FFL)
                    val chipShape = androidx.compose.foundation.shape.CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("theme_chip_${tId.name.lowercase()}")
                            .clip(chipShape)
                            .background(if (active) tColor else PanelDark.copy(alpha = 0.72f))
                            .border(1.dp, if (active) Color.White else OutlineGlass, chipShape)
                            .clickable { engine.setTheme(tId) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = tId.shortLabel.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (active) Color.Black else TextPrimary,
                                fontStyle = FontStyle.Italic,
                                letterSpacing = 1.4.sp
                            )
                        )
                    }
                }
            }
        }

        // Bottom Launch Deck
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.activeMission?.let { mission ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(PanelDark.copy(alpha = 0.80f))
                        .border(1.dp, secondary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .clickable { engine.openMissions() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Flag, contentDescription = null, tint = secondary)
                        Column {
                            Text(
                                text = "NEXT MISSION: ${mission.title}",
                                style = MaterialTheme.typography.labelMedium.copy(color = secondary)
                            )
                            Text(
                                text = mission.description,
                                style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary)
                            )
                        }
                    }
                    Text(
                        text = "+$${mission.rewardCash}",
                        style = MaterialTheme.typography.titleMedium.copy(color = SolarGold)
                    )
                }
            }

            Button(
                onClick = { engine.startRace() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("start_race_btn"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.label_race),
                    style = MaterialTheme.typography.headlineSmall
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { engine.openGarage() },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("open_garage_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = PanelDark.copy(alpha = 0.72f),
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.label_garage), style = MaterialTheme.typography.titleMedium)
                }

                OutlinedButton(
                    onClick = { engine.openMissions() },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("open_missions_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = PanelDark.copy(alpha = 0.72f),
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.label_missions), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun PauseOverlay(engine: GameEngine) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA070A14)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .clip(RoundedCornerShape(22.dp))
                .background(PanelDark.copy(alpha = 0.94f))
                .border(1.5.dp, accent, RoundedCornerShape(22.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.label_paused),
                style = MaterialTheme.typography.displayMedium.copy(color = TextPrimary)
            )
            Button(
                onClick = { engine.togglePause() },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("resume_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
            ) {
                Text(stringResource(R.string.label_resume), style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton(
                onClick = { engine.startRace() },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pause_retry_btn"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.label_retry), style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton(
                onClick = { engine.goToMenu() },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pause_menu_btn"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.label_menu), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun GameOverOverlay(
    state: UiState,
    engine: GameEngine
) {
    val accent = MaterialTheme.colorScheme.primary
    val s = state.lastSummary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC2070A14))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(PanelDark.copy(alpha = 0.94f))
                .border(1.5.dp, DangerRed, RoundedCornerShape(22.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Default.Speed,
                contentDescription = null,
                tint = DangerRed,
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = stringResource(R.string.label_wrecked),
                style = MaterialTheme.typography.displayMedium.copy(color = DangerRed)
            )

            // Stats Card Grid
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryRow(stringResource(R.string.label_distance), "${s.distanceM} M", TextPrimary)
                SummaryRow("TOP SPEED", "${s.topSpeedKmh} KM/H", accent)
                SummaryRow(stringResource(R.string.label_near_misses), "${s.nearMisses}", TextPrimary)
                SummaryRow(stringResource(R.string.label_takedowns), "${s.takedowns}", DangerRed)
                SummaryRow(stringResource(R.string.label_earned), "+$${s.cashEarned}", SolarGold)
            }

            if (!s.reviveUsed) {
                Button(
                    onClick = { engine.reviveRace() },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("revive_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = Color.Black)
                ) {
                    Text("REVIVE WITH NITRO", style = MaterialTheme.typography.titleMedium)
                }
            }

            if (!s.doubledCash && s.cashEarned > 0) {
                OutlinedButton(
                    onClick = { engine.doubleLastRaceCash() },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("double_cash_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("CLAIM 2X CASH BONUS", style = MaterialTheme.typography.titleMedium.copy(color = SolarGold))
                }
            }

            Button(
                onClick = { engine.startRace() },
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("gameover_retry_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.label_retry), style = MaterialTheme.typography.titleMedium)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { engine.openGarage() },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("gameover_garage_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.label_garage), style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(
                    onClick = { engine.goToMenu() },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("gameover_menu_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.label_menu), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary))
        Text(text = value, style = MaterialTheme.typography.titleMedium.copy(color = valueColor))
    }
}
