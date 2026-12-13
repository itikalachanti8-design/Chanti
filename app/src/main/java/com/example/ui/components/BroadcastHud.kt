package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GameMode
import com.example.model.MatchHudSnapshot
import com.example.model.WrestlerProfile
import com.example.model.WrestlerRuntime
import com.example.ui.theme.ArenaCrimson
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldStamina
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun WrestlerAvatarBadge(
    profile: WrestlerProfile,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val bg = Color(profile.costumePrimary)
    val accent = Color(profile.costumeAccent)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(bg, ArenaObsidian)))
            .border(2.dp, accent, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = profile.shortName.take(2),
            style = MaterialTheme.typography.headlineMedium,
            fontSize = (size.value * 0.36f).sp,
            color = accent,
            fontWeight = FontWeight.Bold
        )
        if (profile.isChampionLegend) {
            Icon(
                imageVector = Icons.Default.EmojiEvents,
                contentDescription = "World Champion",
                tint = ChampionshipGold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(size * 0.34f)
            )
        }
    }
}

@Composable
fun MatchBroadcastHud(
    hud: MatchHudSnapshot,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Player Health / Stamina / Finisher Bar
            hud.playerWrestler?.let { p ->
                WrestlerMeterPanel(
                    wrestler = p,
                    alignRight = false,
                    modifier = Modifier.weight(1f)
                )
            } ?: Spacer(Modifier.weight(1f))

            // Center Broadcast Clock + Controls
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(ArenaObsidian.copy(alpha = 0.85f))
                        .border(1.dp, ChampionshipGold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("hud_mute_button")
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Toggle Sound",
                            tint = ChampionshipGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    val mins = hud.matchTimerSeconds / 60
                    val secs = hud.matchTimerSeconds % 60
                    Text(
                        text = String.format("%02d:%02d", mins, secs),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    IconButton(
                        onClick = onPause,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("hud_pause_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = "Pause Match",
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (hud.mode == GameMode.ROYAL_RUMBLE) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "REMAINING: ${hud.rumbleRemaining}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampionshipGold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ArenaCrimson.copy(alpha = 0.85f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            // Opponent Health / Stamina / Finisher Bar
            hud.opponentWrestler?.let { o ->
                WrestlerMeterPanel(
                    wrestler = o,
                    alignRight = true,
                    modifier = Modifier.weight(1f)
                )
            } ?: Spacer(Modifier.weight(1f))
        }

        // Ringside Commentary Ticker
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clip(RoundedCornerShape(10.dp))
                .background(ArenaSurface.copy(alpha = 0.78f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(
                text = hud.commentaryLine,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WrestlerMeterPanel(
    wrestler: WrestlerRuntime,
    alignRight: Boolean,
    modifier: Modifier = Modifier
) {
    val hpFrac = (wrestler.hp / wrestler.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val stamFrac = (wrestler.stamina / wrestler.maxStamina.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val specFrac = (wrestler.specialMeter / 100f).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ArenaObsidian.copy(alpha = 0.82f))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = if (alignRight) Alignment.End else Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!alignRight) {
                WrestlerAvatarBadge(wrestler.profile, size = 28.dp)
            }
            Column(horizontalAlignment = if (alignRight) Alignment.End else Alignment.Start) {
                Text(
                    text = wrestler.profile.name.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (wrestler.profile.isChampionLegend) ChampionshipGold else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (wrestler.comboCount > 1) {
                    Text(
                        text = "${wrestler.comboCount}x COMBO",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }
            }
            if (alignRight) {
                WrestlerAvatarBadge(wrestler.profile, size = 28.dp)
            }
        }

        Spacer(Modifier.height(4.dp))

        // HP Bar
        MeterBar(
            fraction = hpFrac,
            color = if (hpFrac > 0.35f) EmeraldStamina else ArenaCrimson,
            height = 8.dp,
            reverse = alignRight
        )
        Spacer(Modifier.height(3.dp))
        // Stamina + Special Bars
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MeterBar(
                fraction = stamFrac,
                color = ElectricCyan,
                height = 4.dp,
                reverse = alignRight,
                modifier = Modifier.weight(1f)
            )
            MeterBar(
                fraction = specFrac,
                color = ChampionshipGold,
                height = 4.dp,
                reverse = alignRight,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MeterBar(
    fraction: Float,
    color: Color,
    height: Dp,
    reverse: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.White.copy(alpha = 0.14f))
    ) {
        Box(
            modifier = Modifier
                .align(if (reverse) Alignment.CenterEnd else Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .background(color)
        )
    }
}
