package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.GameConfig
import com.example.game.GameEngine
import com.example.game.UiState
import com.example.ui.theme.OutlineGlass
import com.example.ui.theme.PanelDark
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MissionsOverlay(
    state: UiState,
    engine: GameEngine
) {
    val accent = MaterialTheme.colorScheme.primary
    val doneCount = state.save.completedMissionIds.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC2070A14))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { engine.goToMenu() },
                modifier = Modifier
                    .testTag("missions_back_btn")
                    .clip(CircleShape)
                    .background(PanelDark.copy(alpha = 0.85f))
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
                    text = stringResource(R.string.label_missions),
                    style = MaterialTheme.typography.headlineSmall.copy(color = TextPrimary)
                )
                Text(
                    text = "$doneCount / ${GameConfig.MISSIONS.size} COMPLETED",
                    style = MaterialTheme.typography.labelMedium.copy(color = accent)
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(PanelDark.copy(alpha = 0.85f))
                    .border(1.dp, SolarGold.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "$${state.save.cash}",
                    style = MaterialTheme.typography.titleMedium.copy(color = SolarGold)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(GameConfig.MISSIONS, key = { it.id }) { mission ->
                val completed = mission.id in state.save.completedMissionIds
                val progressVal = state.save.missionProgress[mission.id] ?: 0f
                val progress01 = if (completed) 1f else (progressVal / mission.target).coerceIn(0f, 1f)
                val isCurrent = state.activeMission?.id == mission.id

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(PanelDark.copy(alpha = if (isCurrent) 0.94f else 0.78f))
                        .border(
                            width = if (isCurrent) 1.5.dp else 1.dp,
                            color = when {
                                completed -> SuccessGreen.copy(alpha = 0.6f)
                                isCurrent -> accent
                                else -> OutlineGlass
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (completed) Icons.Default.CheckCircle else Icons.Default.Flag,
                        contentDescription = null,
                        tint = when {
                            completed -> SuccessGreen
                            isCurrent -> accent
                            else -> TextSecondary
                        },
                        modifier = Modifier.size(26.dp)
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${mission.id}. ${mission.title}",
                            style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary)
                        )
                        Text(
                            text = mission.description,
                            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { progress01 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (completed) SuccessGreen else accent,
                            trackColor = Color.White.copy(alpha = 0.14f)
                        )
                    }

                    Text(
                        text = if (completed) "DONE" else "+$${mission.rewardCash}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = if (completed) SuccessGreen else SolarGold
                        )
                    )
                }
            }
        }
    }
}
