package com.example.model

enum class GraphicsQuality(
    val label: String,
    val description: String,
    val crowdCount: Int,
    val particleMultiplier: Float,
    val resolutionScale: Float
) {
    ULTRA_4K(
        label = "4K Ultra",
        description = "Max stadium crowd, full pyro & 4K crisp shaders",
        crowdCount = 2400,
        particleMultiplier = 1.4f,
        resolutionScale = 1.0f
    ),
    HIGH(
        label = "High HD",
        description = "Dense cheering crowd & dynamic spotlights",
        crowdCount = 1600,
        particleMultiplier = 1.0f,
        resolutionScale = 0.85f
    ),
    BALANCED(
        label = "Balanced",
        description = "60 FPS priority for older devices & browsers",
        crowdCount = 900,
        particleMultiplier = 0.7f,
        resolutionScale = 0.75f
    )
}

enum class MatchPhase {
    ENTRANCE,
    FIGHTING,
    PIN_ATTEMPT,
    VICTORY
}

enum class AnimAction {
    IDLE,
    WALK,
    RUN,
    JUMP,
    PUNCH,
    KICK,
    BLOCK,
    DODGE,
    GRAPPLE,
    SLAM_ATTACK,
    FINISHER_ATTACK,
    HIT_STUN,
    KNOCKDOWN,
    PIN_HOLD,
    PINNED,
    ENTRANCE_WALK,
    ENTRANCE_POSE,
    VICTORY_CELEBRATE,
    TAG_APRON
}

data class WrestlerRuntime(
    val slotId: Int,
    val profile: WrestlerProfile,
    val team: Int,
    val isPlayerControlled: Boolean,
    val isOnApron: Boolean = false,
    val isEliminated: Boolean = false,
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val vz: Float = 0f,
    val facingYaw: Float = 0f,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val stamina: Float = 100f,
    val maxStamina: Float = 100f,
    val specialMeter: Float = 0f,
    val action: AnimAction = AnimAction.IDLE,
    val actionTime: Float = 0f,
    val actionDuration: Float = 0.5f,
    val expression: Int = 0, // 0 = fierce, 1 = roar, 2 = hit, 3 = victory grin
    val hasChampionBelt: Boolean = false,
    val comboCount: Int = 0
)

data class MatchHudSnapshot(
    val mode: GameMode = GameMode.HIPPO_VS_TIGER,
    val phase: MatchPhase = MatchPhase.ENTRANCE,
    val entranceWrestler: WrestlerProfile? = null,
    val entranceStageIndex: Int = 0,
    val entranceTotalStages: Int = 2,
    val entranceProgress: Float = 0f,
    val matchTimerSeconds: Int = 0,
    val commentaryLine: String = "WELCOME TO ANIMAL WRESTLING WORLD!",
    val announcerBanner: String = "",
    val crowdHype: Float = 0.65f,
    val pinCount: Int = 0,
    val pinTargetSlot: Int = -1,
    val playerWrestler: WrestlerRuntime? = null,
    val opponentWrestler: WrestlerRuntime? = null,
    val allWrestlers: List<WrestlerRuntime> = emptyList(),
    val winnerTeam: Int? = null,
    val winnerName: String? = null,
    val rumbleRemaining: Int = 0,
    val canPinOpponent: Boolean = false,
    val canTagPartner: Boolean = false,
    val isPaused: Boolean = false
)

data class MatchSetup(
    val mode: GameMode,
    val playerTeam: List<WrestlerSpecies>,
    val opponentTeam: List<WrestlerSpecies>,
    val isChampionshipMatch: Boolean = false,
    val skipEntrance: Boolean = false
)

data class TournamentMatch(
    val matchIndex: Int,
    val round: Int, // 0 = Quarterfinal, 1 = Semifinal, 2 = Final
    val fighterA: WrestlerSpecies?,
    val fighterB: WrestlerSpecies?,
    val winner: WrestlerSpecies? = null
)

data class TournamentState(
    val playerWrestler: WrestlerSpecies,
    val matches: List<TournamentMatch>,
    val activeMatchIndex: Int,
    val champion: WrestlerSpecies? = null
)

data class CareerChapter(
    val chapterNumber: Int,
    val title: String,
    val opponent: WrestlerSpecies,
    val stipulation: String,
    val beltName: String
)

object CareerLadder {
    val chapters: List<CareerChapter> = listOf(
        CareerChapter(1, "Stadium Debut", WrestlerSpecies.WOLF, "Proving Grounds Match", "Rookie Contender Medal"),
        CareerChapter(2, "Bamboo Showdown", WrestlerSpecies.PANDA, "Crowd Charisma Clash", "Fan Favorite Trophy"),
        CareerChapter(3, "Swamp Ambush", WrestlerSpecies.CROCODILE, "No-Holds-Barred Brawl", "Apex Challenger Ring"),
        CareerChapter(4, "Iron Stampede", WrestlerSpecies.RHINO, "Super-Heavyweight Test", "Heavyweight Contender Crown"),
        CareerChapter(5, "Royal Rumble Qualifier", WrestlerSpecies.LION, "Number 1 Contender Bout", "Golden Mane Championship"),
        CareerChapter(6, "Main Event Legend", WrestlerSpecies.HIPPO, "Undisputed World Title vs Sharukh Bhai", "Animal Wrestling World Belt")
    )
}

data class UserProgress(
    val careerChapterUnlocked: Int = 1,
    val totalWins: Int = 0,
    val championshipBeltsWon: Int = 0,
    val soundEnabled: Boolean = true,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.ULTRA_4K,
    val favoriteWrestler: WrestlerSpecies = WrestlerSpecies.HIPPO
)
