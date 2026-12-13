package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsKabaddi
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.GameMode
import com.example.model.GraphicsQuality
import com.example.model.UserProgress
import com.example.model.WrestlerProfile
import com.example.model.WrestlerRoster
import com.example.ui.components.WrestlerAvatarBadge
import com.example.ui.theme.ArenaCrimson
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.ArenaSurfaceHigh
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    progress: UserProgress,
    onQuickLaunchMode: (GameMode) -> Unit,
    onConfigureMode: (GameMode) -> Unit,
    onOpenRoster: () -> Unit,
    onToggleSound: () -> Unit,
    onSelectQuality: (GraphicsQuality) -> Unit
) {
    var showSettings by remember { mutableStateOf(false) }
    val featuredModes = remember { GameMode.entries.filter { it.isFeaturedRivalry } }
    val standardModes = remember { GameMode.entries.filter { !it.isFeaturedRivalry } }

    Scaffold(
        containerColor = ArenaObsidian,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Epic 4K Hero Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_arena_hero),
                        contentDescription = "Animal Wrestling World Stadium Hero",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        ArenaObsidian.copy(alpha = 0.45f),
                                        ArenaObsidian.copy(alpha = 0.25f),
                                        ArenaObsidian.copy(alpha = 0.92f),
                                        ArenaObsidian
                                    )
                                )
                            )
                    )

                    // Top bar controls (4K badge, Wins, Mute, Settings)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusChip(
                                label = progress.graphicsQuality.label.uppercase(),
                                color = ElectricCyan
                            )
                            StatusChip(
                                label = "${progress.totalWins} WINS • ${progress.championshipBeltsWon} BELTS",
                                color = ChampionshipGold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onToggleSound,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(ArenaObsidian.copy(alpha = 0.65f))
                                    .testTag("home_sound_button")
                            ) {
                                Icon(
                                    imageVector = if (progress.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                    contentDescription = "Toggle Audio",
                                    tint = ChampionshipGold
                                )
                            }
                            IconButton(
                                onClick = { showSettings = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(ArenaObsidian.copy(alpha = 0.65f))
                                    .testTag("home_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Graphics & Controls Settings",
                                    tint = TextPrimary
                                )
                            }
                        }
                    }

                    // Bottom Title & Quick Play CTA
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.subtitle_4k_arena),
                            style = MaterialTheme.typography.labelMedium,
                            color = ChampionshipGold
                        )
                        Text(
                            text = stringResource(R.string.title_stadium_hub),
                            style = MaterialTheme.typography.displayLarge,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onQuickLaunchMode(GameMode.HIPPO_VS_TIGER) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ChampionshipGold,
                                    contentColor = ArenaObsidian
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("hero_play_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "SHARUKH BHAI vs TIGER",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Button(
                                onClick = onOpenRoster,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArenaSurfaceHigh.copy(alpha = 0.9f),
                                    contentColor = TextPrimary
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("hero_roster_button")
                            ) {
                                Text(
                                    text = "10 ROSTER",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            // Featured Rivalries (1-tap launch)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.section_featured_rivalries),
                        subtitle = "Instant 3D Main Event with Grand Entrances"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(featuredModes) { mode ->
                            FeaturedRivalryCard(
                                mode = mode,
                                onClick = { onQuickLaunchMode(mode) }
                            )
                        }
                    }
                }
            }

            // All Championship Game Modes
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader(
                        title = stringResource(R.string.section_game_modes),
                        subtitle = "9 Playable Modes • Mobile Touch & PC WASD",
                        horizontalPadding = 0.dp
                    )
                    standardModes.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { mode ->
                                GameModeCard(
                                    mode = mode,
                                    icon = modeIcon(mode),
                                    modifier = Modifier.weight(1f),
                                    onClick = { onConfigureMode(mode) }
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // All 10 Superstars Showcase
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.section_superstars),
                        subtitle = "Muscular 3D Builds • Six-Pack Abs • Unique Finishers"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(WrestlerRoster.all) { wrestler ->
                            SuperstarPreviewCard(
                                profile = wrestler,
                                onClick = onOpenRoster
                            )
                        }
                    }
                }
            }

            // PC / Web Controls Strip
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ArenaSurface)
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.label_pc_controls),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            containerColor = ArenaSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "ARENA GRAPHICS & AUDIO",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ChampionshipGold
                )
                GraphicsQuality.entries.forEach { quality ->
                    val selected = quality == progress.graphicsQuality
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) ArenaSurfaceHigh else ArenaSurfaceElevated)
                            .border(
                                1.5.dp,
                                if (selected) ChampionshipGold else OutlineSubtle,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectQuality(quality) }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = quality.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) ChampionshipGold else TextPrimary
                            )
                            Text(
                                text = quality.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = "${quality.crowdCount} FANS",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun StatusChip(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(ArenaObsidian.copy(alpha = 0.78f))
            .border(1.dp, color.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String,
    horizontalPadding: androidx.compose.ui.unit.Dp = 20.dp
) {
    Column(modifier = Modifier.padding(horizontal = horizontalPadding)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}

@Composable
private fun FeaturedRivalryCard(mode: GameMode, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(248.dp)
            .clickable(onClick = onClick)
            .testTag("featured_${mode.name.lowercase()}"),
        colors = CardDefaults.cardColors(containerColor = ArenaSurfaceElevated),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, ChampionshipGold.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = mode.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = ArenaObsidian,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(ChampionshipGold)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Launch Match",
                    tint = ChampionshipGold,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = mode.title,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                text = mode.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GameModeCard(
    mode: GameMode,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .defaultMinSize(minHeight = 132.dp)
            .clickable(onClick = onClick)
            .testTag("mode_${mode.name.lowercase()}"),
        colors = CardDefaults.cardColors(containerColor = ArenaSurface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = mode.title,
                    tint = ChampionshipGold,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = mode.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = ArenaCrimson
                )
            }
            Text(
                text = mode.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = mode.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SuperstarPreviewCard(profile: WrestlerProfile, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(148.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ArenaSurfaceElevated)
            .border(
                1.dp,
                if (profile.isChampionLegend) ChampionshipGold else OutlineSubtle,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        WrestlerAvatarBadge(profile = profile, size = 56.dp)
        Text(
            text = profile.name,
            style = MaterialTheme.typography.titleMedium,
            color = if (profile.isChampionLegend) ChampionshipGold else TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${profile.weightLbs} lbs • PWR ${profile.power}",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        if (profile.isChampionLegend) {
            Text(
                text = "CHAMPION",
                style = MaterialTheme.typography.labelSmall,
                color = ArenaObsidian,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ChampionshipGold)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

private fun modeIcon(mode: GameMode): ImageVector = when (mode) {
    GameMode.ONE_VS_ONE_CHAMPIONSHIP -> Icons.Default.EmojiEvents
    GameMode.TAG_TEAM_2V2 -> Icons.Default.Groups
    GameMode.ROYAL_RUMBLE -> Icons.Default.SportsKabaddi
    GameMode.TOURNAMENT -> Icons.Default.MilitaryTech
    GameMode.CAREER -> Icons.Default.Star
    GameMode.PRACTICE -> Icons.Default.FitnessCenter
    else -> Icons.Default.SportsMma
}
