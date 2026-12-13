package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ArenaAudioEngine
import com.example.data.GamePreferencesRepository
import com.example.engine3d.ArenaRenderer
import com.example.model.CareerLadder
import com.example.model.GameMode
import com.example.model.GraphicsQuality
import com.example.model.MatchHudSnapshot
import com.example.model.MatchSetup
import com.example.model.TournamentMatch
import com.example.model.TournamentState
import com.example.model.UserProgress
import com.example.model.WrestlerRoster
import com.example.model.WrestlerSpecies
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = GamePreferencesRepository(application.applicationContext)
    val audioEngine = ArenaAudioEngine()

    val userProgress: StateFlow<UserProgress> = prefsRepo.userProgress
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserProgress())

    private val _hudState = MutableStateFlow(MatchHudSnapshot())
    val hudState: StateFlow<MatchHudSnapshot> = _hudState.asStateFlow()

    private val _selectedMode = MutableStateFlow(GameMode.HIPPO_VS_TIGER)
    val selectedMode: StateFlow<GameMode> = _selectedMode.asStateFlow()

    private val _selectedPlayer = MutableStateFlow(WrestlerSpecies.HIPPO)
    val selectedPlayer: StateFlow<WrestlerSpecies> = _selectedPlayer.asStateFlow()

    private val _selectedPartner = MutableStateFlow(WrestlerSpecies.LION)
    val selectedPartner: StateFlow<WrestlerSpecies> = _selectedPartner.asStateFlow()

    private val _selectedOpponent = MutableStateFlow(WrestlerSpecies.TIGER)
    val selectedOpponent: StateFlow<WrestlerSpecies> = _selectedOpponent.asStateFlow()

    private val _selectedOppPartner = MutableStateFlow(WrestlerSpecies.GORILLA)
    val selectedOppPartner: StateFlow<WrestlerSpecies> = _selectedOppPartner.asStateFlow()

    private val _tournamentState = MutableStateFlow<TournamentState?>(null)
    val tournamentState: StateFlow<TournamentState?> = _tournamentState.asStateFlow()

    private var activeCareerChapter: Int? = null
    private var simLoopJob: Job? = null

    lateinit var arenaRenderer: ArenaRenderer
        private set

    val simulation = WrestlingSimulation(
        audio = audioEngine,
        onImpactVisual = { x, y, z, finisher ->
            if (::arenaRenderer.isInitialized) {
                arenaRenderer.triggerImpactBurst(x, y, z, finisher)
            }
        },
        onMatchFinished = { winnerTeam, _, isChampionship ->
            if (winnerTeam == 0) {
                viewModelScope.launch {
                    prefsRepo.recordMatchWin(
                        wonChampionship = isChampionship,
                        careerChapterCompleted = activeCareerChapter
                    )
                    advanceTournamentIfActive(playerWon = true)
                }
            } else {
                advanceTournamentIfActive(playerWon = false)
            }
        }
    )

    init {
        arenaRenderer = ArenaRenderer(
            stateProvider = { simulation.snapshot() },
            qualityProvider = { userProgress.value.graphicsQuality }
        )
        viewModelScope.launch {
            userProgress.collect { progress ->
                audioEngine.isMuted = !progress.soundEnabled
            }
        }
    }

    fun selectMode(mode: GameMode) {
        _selectedMode.value = mode
        when (mode) {
            GameMode.HIPPO_VS_TIGER -> {
                _selectedPlayer.value = WrestlerSpecies.HIPPO
                _selectedOpponent.value = WrestlerSpecies.TIGER
            }
            GameMode.LION_VS_GORILLA -> {
                _selectedPlayer.value = WrestlerSpecies.LION
                _selectedOpponent.value = WrestlerSpecies.GORILLA
            }
            GameMode.ELEPHANT_VS_RHINO -> {
                _selectedPlayer.value = WrestlerSpecies.ELEPHANT
                _selectedOpponent.value = WrestlerSpecies.RHINO
            }
            else -> {}
        }
    }

    fun selectPlayer(species: WrestlerSpecies) {
        _selectedPlayer.value = species
        viewModelScope.launch { prefsRepo.setFavoriteWrestler(species) }
    }

    fun selectPartner(species: WrestlerSpecies) { _selectedPartner.value = species }
    fun selectOpponent(species: WrestlerSpecies) { _selectedOpponent.value = species }
    fun selectOppPartner(species: WrestlerSpecies) { _selectedOppPartner.value = species }

    fun setSoundEnabled(enabled: Boolean) {
        audioEngine.isMuted = !enabled
        viewModelScope.launch { prefsRepo.setSoundEnabled(enabled) }
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        viewModelScope.launch { prefsRepo.setGraphicsQuality(quality) }
    }

    fun createTournament(playerSpecies: WrestlerSpecies) {
        val others = WrestlerRoster.all.map { it.id }.filter { it != playerSpecies }.shuffled().take(7)
        val pool = listOf(playerSpecies) + others
        val qf = listOf(
            TournamentMatch(0, 0, pool[0], pool[1]),
            TournamentMatch(1, 0, pool[2], pool[3]),
            TournamentMatch(2, 0, pool[4], pool[5]),
            TournamentMatch(3, 0, pool[6], pool[7])
        )
        val sf = listOf(
            TournamentMatch(4, 1, null, null),
            TournamentMatch(5, 1, null, null)
        )
        val fin = listOf(TournamentMatch(6, 2, null, null))
        _tournamentState.value = TournamentState(
            playerWrestler = playerSpecies,
            matches = qf + sf + fin,
            activeMatchIndex = 0
        )
    }

    fun startCurrentTournamentMatch() {
        val state = _tournamentState.value ?: return
        val match = state.matches.getOrNull(state.activeMatchIndex) ?: return
        val opp = if (match.fighterA == state.playerWrestler) match.fighterB else match.fighterA
        activeCareerChapter = null
        launchMatch(
            MatchSetup(
                mode = GameMode.TOURNAMENT,
                playerTeam = listOf(state.playerWrestler),
                opponentTeam = listOf(opp ?: WrestlerSpecies.TIGER),
                isChampionshipMatch = match.round == 2
            )
        )
    }

    private fun advanceTournamentIfActive(playerWon: Boolean) {
        if (_hudState.value.mode != GameMode.TOURNAMENT) return
        val tState = _tournamentState.value ?: return
        val idx = tState.activeMatchIndex
        val list = tState.matches.toMutableList()
        val cur = list.getOrNull(idx) ?: return

        val player = tState.playerWrestler
        val opp = if (cur.fighterA == player) cur.fighterB else cur.fighterA
        val curWinner = if (playerWon) player else opp
        list[idx] = cur.copy(winner = curWinner)

        // Simulate remaining matches in the same round
        val roundMatches = list.filter { it.round == cur.round && it.winner == null }
        for (rm in roundMatches) {
            val w = if (Random.nextBoolean()) rm.fighterA else rm.fighterB
            list[rm.matchIndex] = rm.copy(winner = w)
        }

        // Populate next round slots
        if (cur.round == 0) {
            list[4] = list[4].copy(fighterA = list[0].winner, fighterB = list[1].winner)
            list[5] = list[5].copy(fighterA = list[2].winner, fighterB = list[3].winner)
            val nextIdx = if (list[4].fighterA == player || list[4].fighterB == player) 4 else 5
            _tournamentState.value = tState.copy(matches = list, activeMatchIndex = if (playerWon) nextIdx else idx)
        } else if (cur.round == 1) {
            list[6] = list[6].copy(fighterA = list[4].winner, fighterB = list[5].winner)
            _tournamentState.value = tState.copy(matches = list, activeMatchIndex = if (playerWon) 6 else idx)
        } else {
            _tournamentState.value = tState.copy(matches = list, champion = curWinner)
        }
    }

    fun startCareerChapter(chapterNumber: Int) {
        val chapter = CareerLadder.chapters.firstOrNull { it.chapterNumber == chapterNumber } ?: return
        activeCareerChapter = chapterNumber
        launchMatch(
            MatchSetup(
                mode = GameMode.CAREER,
                playerTeam = listOf(_selectedPlayer.value),
                opponentTeam = listOf(chapter.opponent),
                isChampionshipMatch = chapterNumber == 6
            )
        )
    }

    fun launchConfiguredMatch() {
        activeCareerChapter = null
        val mode = _selectedMode.value
        val p1 = _selectedPlayer.value
        val o1 = if (_selectedOpponent.value == p1 && mode != GameMode.PRACTICE) {
            WrestlerRoster.all.first { it.id != p1 }.id
        } else _selectedOpponent.value

        val setup = when (mode) {
            GameMode.HIPPO_VS_TIGER -> MatchSetup(mode, listOf(WrestlerSpecies.HIPPO), listOf(WrestlerSpecies.TIGER), isChampionshipMatch = true)
            GameMode.LION_VS_GORILLA -> MatchSetup(mode, listOf(WrestlerSpecies.LION), listOf(WrestlerSpecies.GORILLA))
            GameMode.ELEPHANT_VS_RHINO -> MatchSetup(mode, listOf(WrestlerSpecies.ELEPHANT), listOf(WrestlerSpecies.RHINO))
            GameMode.TAG_TEAM_2V2 -> MatchSetup(
                mode,
                playerTeam = listOf(p1, _selectedPartner.value),
                opponentTeam = listOf(o1, _selectedOppPartner.value)
            )
            GameMode.ROYAL_RUMBLE -> MatchSetup(mode, listOf(p1), listOf(o1), isChampionshipMatch = true)
            GameMode.ONE_VS_ONE_CHAMPIONSHIP -> MatchSetup(mode, listOf(p1), listOf(o1), isChampionshipMatch = true)
            GameMode.PRACTICE -> MatchSetup(mode, listOf(p1), listOf(o1), skipEntrance = true)
            else -> MatchSetup(mode, listOf(p1), listOf(o1))
        }
        launchMatch(setup)
    }

    fun launchMatch(setup: MatchSetup) {
        arenaRenderer.cameraYawOffset = 0f
        arenaRenderer.cameraPitchOffset = 0f
        arenaRenderer.cameraZoomOffset = 0f
        simulation.startMatch(setup)
        _hudState.value = simulation.snapshot()
        startSimLoop()
    }

    private fun startSimLoop() {
        simLoopJob?.cancel()
        simLoopJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (true) {
                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.005f, 0.04f)
                lastNs = now
                simulation.step(dt)
                _hudState.value = simulation.snapshot()
                delay(16L)
            }
        }
    }

    fun stopMatch() {
        simLoopJob?.cancel()
        simLoopJob = null
        audioEngine.stopEntranceTheme()
    }

    override fun onCleared() {
        super.onCleared()
        stopMatch()
    }
}
