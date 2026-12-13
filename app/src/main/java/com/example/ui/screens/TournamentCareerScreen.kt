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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CareerLadder
import com.example.model.TournamentMatch
import com.example.model.TournamentState
import com.example.model.UserProgress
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
fun TournamentScreen(
    tournamentState: TournamentState?,
    selectedPlayer: WrestlerSpecies,
    onCreateTournament: (WrestlerSpecies) -> Unit,
    onStartMatch: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = ArenaObsidian,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tournament_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Text(
                        text = "8-SUPERSTAR TOURNAMENT",
                        style = MaterialTheme.typography.headlineLarge,
                        color = ChampionshipGold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onCreateTournament(selectedPlayer) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset Bracket", tint = TextPrimary)
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_championship_belt),
                        contentDescription = "World Heavyweight Championship Belt",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(ArenaObsidian.copy(alpha = 0.88f), ArenaObsidian.copy(alpha = 0.2f))
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(modifier = Modifier.align(Alignment.CenterStart)) {
                            Text(
                                text = "KNOCKOUT BRACKET",
                                style = MaterialTheme.typography.labelMedium,
                                color = ChampionshipGold
                            )
                            Text(
                                text = "3 ROUNDS TO IMMORTALITY",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary
                            )
                            if (tournamentState?.champion != null) {
                                Text(
                                    text = "CHAMPION: ${WrestlerRoster.byId(tournamentState.champion).name.uppercase()}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EmeraldStamina
                                )
                            }
                        }
                    }
                }
            }

            if (tournamentState == null) {
                item {
                    Text(
                        text = "Choose your wrestler to seed the 8-animal knockout bracket:",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(WrestlerRoster.all) { w ->
                            Column(
                                modifier = Modifier
                                    .width(120.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (w.id == selectedPlayer) ArenaSurfaceHigh else ArenaSurface)
                                    .border(
                                        1.5.dp,
                                        if (w.id == selectedPlayer) ChampionshipGold else OutlineSubtle,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onCreateTournament(w.id) }
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WrestlerAvatarBadge(w, size = 48.dp)
                                Text(w.shortName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                        }
                    }
                }
            } else {
                val roundNames = listOf("QUARTERFINALS", "SEMIFINALS", "GRAND FINAL")
                for (round in 0..2) {
                    val matches = tournamentState.matches.filter { it.round == round }
                    item {
                        Text(
                            text = roundNames[round],
                            style = MaterialTheme.typography.labelMedium,
                            color = ChampionshipGold
                        )
                    }
                    items(matches) { m ->
                        BracketMatchCard(
                            match = m,
                            isActive = m.matchIndex == tournamentState.activeMatchIndex && tournamentState.champion == null
                        )
                    }
                }

                item {
                    if (tournamentState.champion == null) {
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
                                .testTag("tournament_fight_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "FIGHT NEXT BRACKET MATCH",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Button(
                            onClick = { onCreateTournament(selectedPlayer) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldStamina,
                                contentColor = ArenaObsidian
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                        ) {
                            Text("START NEW TOURNAMENT", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BracketMatchCard(match: TournamentMatch, isActive: Boolean) {
    val aName = match.fighterA?.let { WrestlerRoster.byId(it).name } ?: "TBD"
    val bName = match.fighterB?.let { WrestlerRoster.byId(it).name } ?: "TBD"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isActive) ArenaSurfaceHigh else ArenaSurfaceElevated)
            .border(
                1.5.dp,
                if (isActive) ChampionshipGold else OutlineSubtle,
                RoundedCornerShape(14.dp)
            )
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = aName,
            style = MaterialTheme.typography.titleMedium,
            color = if (match.winner == match.fighterA && match.winner != null) ChampionshipGold else TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (isActive) "NEXT" else "VS",
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) ArenaObsidian else ArenaCrimson,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(if (isActive) ChampionshipGold else ArenaObsidian)
                .padding(horizontal = 8.dp, vertical = 3.dp)
        )
        Text(
            text = bName,
            style = MaterialTheme.typography.titleMedium,
            color = if (match.winner == match.fighterB && match.winner != null) ChampionshipGold else TextPrimary,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
    }
}

@Composable
fun CareerScreen(
    progress: UserProgress,
    selectedPlayer: WrestlerSpecies,
    onSelectPlayer: (WrestlerSpecies) -> Unit,
    onStartChapter: (Int) -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = ArenaObsidian,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("career_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CAREER CHAMPIONSHIP",
                            style = MaterialTheme.typography.headlineLarge,
                            color = ChampionshipGold
                        )
                        Text(
                            text = "Chapter ${progress.careerChapterUnlocked.coerceAtMost(6)} of 6 • ${progress.championshipBeltsWon} Belts Earned",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            item {
                Text(
                    text = "YOUR CAREER SUPERSTAR",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(WrestlerRoster.all) { w ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (w.id == selectedPlayer) ArenaSurfaceHigh else ArenaSurface)
                                .border(
                                    1.5.dp,
                                    if (w.id == selectedPlayer) ChampionshipGold else OutlineSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectPlayer(w.id) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WrestlerAvatarBadge(w, size = 34.dp)
                            Text(w.shortName, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                }
            }

            items(CareerLadder.chapters) { chapter ->
                val unlocked = chapter.chapterNumber <= progress.careerChapterUnlocked
                val completed = chapter.chapterNumber < progress.careerChapterUnlocked
                val opp = WrestlerRoster.byId(chapter.opponent)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (unlocked) ArenaSurfaceElevated else ArenaSurface)
                        .border(
                            1.5.dp,
                            when {
                                completed -> EmeraldStamina.copy(alpha = 0.6f)
                                unlocked -> ChampionshipGold
                                else -> OutlineSubtle
                            },
                            RoundedCornerShape(16.dp)
                        )
                        .clickable(enabled = unlocked) { onStartChapter(chapter.chapterNumber) }
                        .testTag("career_chapter_${chapter.chapterNumber}")
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WrestlerAvatarBadge(opp, size = 50.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CHAPTER ${chapter.chapterNumber} • ${chapter.title.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (unlocked) ChampionshipGold else TextSecondary
                        )
                        Text(
                            text = "vs ${opp.name}",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "${chapter.stipulation} • Reward: ${chapter.beltName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    if (!unlocked) {
                        Icon(Icons.Default.Lock, contentDescription = "Locked", tint = TextSecondary)
                    } else if (completed) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = "Completed", tint = EmeraldStamina)
                    } else {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play Chapter", tint = ChampionshipGold)
                    }
                }
            }
        }
    }
}
