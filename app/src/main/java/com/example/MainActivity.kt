package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.game.GameViewModel
import com.example.model.GameMode
import com.example.ui.screens.ArenaGameScreen
import com.example.ui.screens.CareerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.TournamentScreen
import com.example.ui.screens.WrestlerSelectScreen
import com.example.ui.theme.AnimalWrestlingTheme

object Routes {
    const val HOME = "home"
    const val ROSTER = "roster"
    const val TOURNAMENT = "tournament"
    const val CAREER = "career"
    const val ARENA = "arena"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AnimalWrestlingTheme {
                val vm: GameViewModel = viewModel()
                val navController = rememberNavController()
                val progress by vm.userProgress.collectAsStateWithLifecycle()
                val selectedMode by vm.selectedMode.collectAsStateWithLifecycle()
                val selectedPlayer by vm.selectedPlayer.collectAsStateWithLifecycle()
                val selectedPartner by vm.selectedPartner.collectAsStateWithLifecycle()
                val selectedOpponent by vm.selectedOpponent.collectAsStateWithLifecycle()
                val selectedOppPartner by vm.selectedOppPartner.collectAsStateWithLifecycle()
                val tournamentState by vm.tournamentState.collectAsStateWithLifecycle()

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            progress = progress,
                            onQuickLaunchMode = { mode ->
                                vm.selectMode(mode)
                                vm.launchConfiguredMatch()
                                navController.navigate(Routes.ARENA)
                            },
                            onConfigureMode = { mode ->
                                vm.selectMode(mode)
                                when (mode) {
                                    GameMode.TOURNAMENT -> {
                                        if (tournamentState == null) vm.createTournament(selectedPlayer)
                                        navController.navigate(Routes.TOURNAMENT)
                                    }
                                    GameMode.CAREER -> navController.navigate(Routes.CAREER)
                                    else -> navController.navigate(Routes.ROSTER)
                                }
                            },
                            onOpenRoster = {
                                vm.selectMode(GameMode.ONE_VS_ONE_CHAMPIONSHIP)
                                navController.navigate(Routes.ROSTER)
                            },
                            onToggleSound = { vm.setSoundEnabled(!progress.soundEnabled) },
                            onSelectQuality = { vm.setGraphicsQuality(it) }
                        )
                    }

                    composable(Routes.ROSTER) {
                        WrestlerSelectScreen(
                            mode = selectedMode,
                            playerSpecies = selectedPlayer,
                            partnerSpecies = selectedPartner,
                            opponentSpecies = selectedOpponent,
                            oppPartnerSpecies = selectedOppPartner,
                            onSelectPlayer = { vm.selectPlayer(it) },
                            onSelectPartner = { vm.selectPartner(it) },
                            onSelectOpponent = { vm.selectOpponent(it) },
                            onSelectOppPartner = { vm.selectOppPartner(it) },
                            onStartMatch = {
                                vm.launchConfiguredMatch()
                                navController.navigate(Routes.ARENA)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.TOURNAMENT) {
                        TournamentScreen(
                            tournamentState = tournamentState,
                            selectedPlayer = selectedPlayer,
                            onCreateTournament = { vm.createTournament(it) },
                            onStartMatch = {
                                vm.startCurrentTournamentMatch()
                                navController.navigate(Routes.ARENA)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.CAREER) {
                        CareerScreen(
                            progress = progress,
                            selectedPlayer = selectedPlayer,
                            onSelectPlayer = { vm.selectPlayer(it) },
                            onStartChapter = { chapter ->
                                vm.startCareerChapter(chapter)
                                navController.navigate(Routes.ARENA)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.ARENA) {
                        ArenaGameScreen(
                            viewModel = vm,
                            onExitToHub = {
                                vm.stopMatch()
                                navController.popBackStack(Routes.HOME, inclusive = false)
                            },
                            onContinueTournament = {
                                vm.stopMatch()
                                navController.popBackStack(Routes.TOURNAMENT, inclusive = false)
                            }
                        )
                    }
                }
            }
        }
    }
}
