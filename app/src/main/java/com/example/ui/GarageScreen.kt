package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.CarCustomState
import com.example.game.GameConfig
import com.example.game.GameEngine
import com.example.game.UiState
import com.example.ui.theme.OutlineGlass
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GarageOverlay(
    state: UiState,
    engine: GameEngine
) {
    val accent = MaterialTheme.colorScheme.primary
    val idx = state.garagePreviewCarIndex.coerceIn(0, GameConfig.CARS.lastIndex)
    val car = GameConfig.CARS[idx]
    val carState = state.save.carStates[car.id] ?: CarCustomState(
        unlocked = car.price == 0,
        paintIndex = car.defaultPaintIndex,
        rimIndex = car.defaultRimIndex,
        speedLevel = 0,
        accelLevel = 0,
        nitroLevel = 0,
        handlingLevel = 0
    )
    val isEquipped = state.save.selectedCarId == car.id

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { engine.goToMenu() },
                modifier = Modifier
                    .testTag("garage_back_btn")
                    .clip(CircleShape)
                    .background(PanelDark.copy(alpha = 0.8f))
                    .border(1.dp, OutlineGlass, CircleShape)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = TextPrimary
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = car.name,
                    style = MaterialTheme.typography.headlineSmall.copy(color = TextPrimary)
                )
                Text(
                    text = car.tier,
                    style = MaterialTheme.typography.labelMedium.copy(color = accent)
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(PanelDark.copy(alpha = 0.82f))
                    .border(1.dp, SolarGold.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "$${state.save.cash}",
                    style = MaterialTheme.typography.titleMedium.copy(color = SolarGold)
                )
            }
        }

        // Middle Carousel Controls (leaves center open for live 3D rotating supercar!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { engine.stepGarageCar(-1) },
                modifier = Modifier
                    .testTag("garage_prev_car")
                    .clip(CircleShape)
                    .background(PanelDark.copy(alpha = 0.72f))
                    .border(1.dp, accent.copy(alpha = 0.6f), CircleShape)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_prev_car),
                    tint = accent
                )
            }

            IconButton(
                onClick = { engine.stepGarageCar(1) },
                modifier = Modifier
                    .testTag("garage_next_car")
                    .clip(CircleShape)
                    .background(PanelDark.copy(alpha = 0.72f))
                    .border(1.dp, accent.copy(alpha = 0.6f), CircleShape)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.cd_next_car),
                    tint = accent
                )
            }
        }

        // Bottom Customization Deck
        val deckShape = androidx.compose.foundation.shape.CutCornerShape(topStart = 20.dp, topEnd = 20.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(deckShape)
                .background(PanelDark.copy(alpha = 0.88f))
                .border(1.dp, accent.copy(alpha = 0.45f), deckShape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Paint Swatches
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.label_paint),
                    style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary),
                    modifier = Modifier.width(50.dp)
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GameConfig.PAINT_SWATCHES.forEachIndexed { pIdx, swatch ->
                        val selected = carState.paintIndex == pIdx
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { contentDescription = "Paint ${swatch.name}" }
                                .clickable { engine.setGaragePaint(pIdx) }
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(swatch.argb))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color.White else OutlineGlass,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = if (pIdx == 5) Color.Black else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Rim Swatches
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.label_rims),
                    style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary),
                    modifier = Modifier.width(50.dp)
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GameConfig.RIM_SWATCHES.forEachIndexed { rIdx, swatch ->
                        val selected = carState.rimIndex == rIdx
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { contentDescription = "Rim ${swatch.name}" }
                                .clickable { engine.setGarageRim(rIdx) }
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(swatch.argb))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color.White else OutlineGlass,
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }

            // Stats & Upgrade Grid
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                UpgradeStatRow(
                    label = stringResource(R.string.label_top_speed),
                    baseFraction = (car.baseTopSpeed / 105f).coerceIn(0.2f, 0.9f),
                    level = carState.speedLevel,
                    unlocked = carState.unlocked,
                    cash = state.save.cash,
                    accent = accent,
                    onUpgrade = { engine.upgradeStat("speed") }
                )
                UpgradeStatRow(
                    label = stringResource(R.string.label_accel),
                    baseFraction = (car.baseAccel / 42f).coerceIn(0.2f, 0.9f),
                    level = carState.accelLevel,
                    unlocked = carState.unlocked,
                    cash = state.save.cash,
                    accent = accent,
                    onUpgrade = { engine.upgradeStat("accel") }
                )
                UpgradeStatRow(
                    label = stringResource(R.string.label_nitro),
                    baseFraction = (car.baseNitroPower / 1.85f).coerceIn(0.2f, 0.9f),
                    level = carState.nitroLevel,
                    unlocked = carState.unlocked,
                    cash = state.save.cash,
                    accent = accent,
                    onUpgrade = { engine.upgradeStat("nitro") }
                )
                UpgradeStatRow(
                    label = stringResource(R.string.label_handling),
                    baseFraction = (car.baseHandling / 1.75f).coerceIn(0.2f, 0.9f),
                    level = carState.handlingLevel,
                    unlocked = carState.unlocked,
                    cash = state.save.cash,
                    accent = accent,
                    onUpgrade = { engine.upgradeStat("handling") }
                )
            }

            // Buy / Equip Action Button
            val canAfford = state.save.cash >= car.price
            Button(
                onClick = { engine.buyOrEquipGarageCar() },
                enabled = carState.unlocked || canAfford,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("garage_equip_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = when {
                        isEquipped -> SuccessGreen
                        carState.unlocked -> accent
                        else -> SolarGold
                    },
                    contentColor = Color.Black
                )
            ) {
                if (!carState.unlocked) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = when {
                        isEquipped -> stringResource(R.string.label_equipped)
                        carState.unlocked -> stringResource(R.string.label_equip)
                        else -> "UNLOCK  $${car.price}"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun UpgradeStatRow(
    label: String,
    baseFraction: Float,
    level: Int,
    unlocked: Boolean,
    cash: Int,
    accent: Color,
    onUpgrade: () -> Unit
) {
    val totalFraction = (baseFraction + level * 0.08f).coerceIn(0f, 1f)
    val cost = GameConfig.upgradeCost(level)
    val canUpgrade = unlocked && level < GameConfig.MAX_UPGRADE_LEVEL && cash >= cost

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary),
            modifier = Modifier.width(74.dp)
        )
        LinearProgressIndicator(
            progress = { totalFraction },
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = accent,
            trackColor = Color.White.copy(alpha = 0.14f)
        )
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .background(if (canUpgrade) PanelElevated else Color.White.copy(alpha = 0.06f))
                .border(
                    1.dp,
                    if (canUpgrade) accent else OutlineGlass,
                    RoundedCornerShape(8.dp)
                )
                .clickable(enabled = canUpgrade, onClick = onUpgrade)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (level >= GameConfig.MAX_UPGRADE_LEVEL) {
                    Text(
                        text = "MAX",
                        style = MaterialTheme.typography.labelMedium.copy(color = SuccessGreen)
                    )
                } else {
                    Icon(
                        Icons.Default.Upgrade,
                        contentDescription = "Upgrade $label",
                        tint = if (canUpgrade) accent else TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "$$cost",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (canUpgrade) TextPrimary else TextSecondary
                        )
                    )
                }
            }
        }
    }
}
