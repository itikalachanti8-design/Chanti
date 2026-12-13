package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import com.example.model.GameMode
import com.example.model.WrestlerProfile
import com.example.model.WrestlerRoster
import com.example.model.WrestlerSpecies
import com.example.ui.components.WrestlerAvatarBadge
import com.example.ui.theme.ArenaCrimson
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.ArenaSurfaceHigh
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldStamina
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun WrestlerSelectScreen(
    mode: GameMode,
    playerSpecies: WrestlerSpecies,
    partnerSpecies: WrestlerSpecies,
    opponentSpecies: WrestlerSpecies,
    oppPartnerSpecies: WrestlerSpecies,
    onSelectPlayer: (WrestlerSpecies) -> Unit,
    onSelectPartner: (WrestlerSpecies) -> Unit,
    onSelectOpponent: (WrestlerSpecies) -> Unit,
    onSelectOppPartner: (WrestlerSpecies) -> Unit,
    onStartMatch: () -> Unit,
    onBack: () -> Unit
) {
    // Active slot: 0 = Player, 1 = Partner (2v2), 2 = Opponent, 3 = Opp Partner (2v2)
    var activeSlot by remember { mutableIntStateOf(0) }
    val isTag = mode == GameMode.TAG_TEAM_2V2
    val needsOpponent = mode != GameMode.ROYAL_RUMBLE && mode != GameMode.CAREER && mode != GameMode.TOURNAMENT

    val slotLabels = buildList {
        add("YOUR WRESTLER" to WrestlerRoster.byId(playerSpecies))
        if (isTag) add("YOUR PARTNER" to WrestlerRoster.byId(partnerSpecies))
        if (needsOpponent) add("OPPONENT" to WrestlerRoster.byId(opponentSpecies))
        if (isTag) add("OPP PARTNER" to WrestlerRoster.byId(oppPartnerSpecies))
    }

    Scaffold(
        containerColor = ArenaObsidian,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArenaSurface)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = onStartMatch,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChampionshipGold,
                        contentColor = ArenaObsidian
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 54.dp)
                        .testTag("start_match_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "ENTER 3D ARENA • ${mode.title.uppercase()}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("roster_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mode.title.uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = ChampionshipGold
                    )
                    Text(
                        text = "Tap a slot below, then choose from the 10 muscular animal superstars",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            // Slot Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                slotLabels.forEachIndexed { idx, (label, prof) ->
                    val selected = idx == activeSlot
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) ArenaSurfaceHigh else ArenaSurface)
                            .border(
                                1.5.dp,
                                if (selected) ChampionshipGold else OutlineSubtle,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { activeSlot = idx }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) ChampionshipGold else TextSecondary
                        )
                        Text(
                            text = prof.shortName,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                }
            }

            // Full 10 Animal Wrestler Roster List
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(WrestlerRoster.all) { wrestler ->
                    val isAssignedHere = when (activeSlot) {
                        0 -> wrestler.id == playerSpecies
                        1 -> isTag && wrestler.id == partnerSpecies
                        2 -> if (isTag) wrestler.id == opponentSpecies else wrestler.id == opponentSpecies
                        3 -> wrestler.id == oppPartnerSpecies
                        else -> false
                    }
                    WrestlerRosterCard(
                        profile = wrestler,
                        isSelected = isAssignedHere,
                        onClick = {
                            when {
                                activeSlot == 0 -> onSelectPlayer(wrestler.id)
                                activeSlot == 1 && isTag -> onSelectPartner(wrestler.id)
                                (activeSlot == 1 && !isTag) || activeSlot == 2 -> onSelectOpponent(wrestler.id)
                                activeSlot == 3 -> onSelectOppPartner(wrestler.id)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WrestlerRosterCard(
    profile: WrestlerProfile,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isSelected) ArenaSurfaceHigh else ArenaSurfaceElevated)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) ChampionshipGold else OutlineSubtle,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .testTag("wrestler_${profile.id.name.lowercase()}")
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WrestlerAvatarBadge(profile = profile, size = 56.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (profile.isChampionLegend) ChampionshipGold else TextPrimary
                    )
                    if (profile.isChampionLegend) {
                        Text(
                            text = "LEGENDARY CHAMP",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArenaObsidian,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ChampionshipGold)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${profile.title} • ${profile.heightLabel} • ${profile.weightLbs} lbs",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ElectricCyan
                )
            }
        }

        Text(
            text = profile.bio,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        // Stat Bars
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatMiniBar("PWR", profile.power, ArenaCrimson, Modifier.weight(1f))
            StatMiniBar("SPD", profile.speed, ElectricCyan, Modifier.weight(1f))
            StatMiniBar("STM", profile.stamina, EmeraldStamina, Modifier.weight(1f))
            StatMiniBar("CHR", profile.charisma, ChampionshipGold, Modifier.weight(1f))
        }

        // Signature & Finisher Badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SIG: ${profile.signatureMove}",
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary
            )
            Text(
                text = "FIN: ${profile.finisherMove}",
                style = MaterialTheme.typography.labelSmall,
                color = ChampionshipGold
            )
        }
    }
}

@Composable
private fun StatMiniBar(
    label: String,
    value: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(value.toString(), style = MaterialTheme.typography.labelSmall, color = color)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.12f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((value / 100f).coerceIn(0f, 1f))
                    .background(color)
            )
        }
    }
}
