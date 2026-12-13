package com.example.game

import com.example.audio.ArenaAudioEngine
import com.example.engine3d.Math3D
import com.example.model.AnimAction
import com.example.model.GameMode
import com.example.model.MatchHudSnapshot
import com.example.model.MatchPhase
import com.example.model.MatchSetup
import com.example.model.WrestlerProfile
import com.example.model.WrestlerRoster
import com.example.model.WrestlerRuntime
import com.example.model.WrestlerSpecies
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class CombatInput {
    PUNCH,
    KICK,
    JUMP,
    BLOCK_DOWN,
    BLOCK_UP,
    DODGE,
    GRAPPLE,
    FINISHER,
    PIN,
    TAG
}

class WrestlingSimulation(
    private val audio: ArenaAudioEngine,
    private val onImpactVisual: (Float, Float, Float, Boolean) -> Unit,
    private val onMatchFinished: (winnerTeam: Int, winnerName: String, isChampionship: Boolean) -> Unit
) {
    private val lock = Any()
    private var setup = MatchSetup(
        mode = GameMode.HIPPO_VS_TIGER,
        playerTeam = listOf(WrestlerSpecies.HIPPO),
        opponentTeam = listOf(WrestlerSpecies.TIGER),
        isChampionshipMatch = true
    )

    private var phase = MatchPhase.ENTRANCE
    private var wrestlers = mutableListOf<WrestlerRuntime>()
    private var rumbleQueue = mutableListOf<WrestlerProfile>()

    private var entranceQueue = mutableListOf<Int>() // slotIds
    private var entranceCursor = 0
    private var entranceTimer = 0f

    private var matchTimeSec = 0f
    private var crowdHype = 0.7f
    private var commentary = "WELCOME TO ANIMAL WRESTLING WORLD!"
    private var announcerBanner = ""

    private var pinAttackerSlot = -1
    private var pinTargetSlot = -1
    private var pinTimer = 0f
    private var pinCount = 0

    private var winnerTeam: Int? = null
    private var winnerName: String? = null
    private var isPaused = false
    private var matchResultReported = false

    // Live player movement input (-1..1)
    @Volatile
    var moveX = 0f
    @Volatile
    var moveZ = 0f
    @Volatile
    var isSprinting = false
    @Volatile
    private var blockHeld = false

    fun startMatch(newSetup: MatchSetup) {
        synchronized(lock) {
            setup = newSetup
            wrestlers.clear()
            rumbleQueue.clear()
            entranceQueue.clear()
            entranceCursor = 0
            entranceTimer = 0f
            matchTimeSec = 0f
            pinTimer = 0f
            pinCount = 0
            pinAttackerSlot = -1
            pinTargetSlot = -1
            winnerTeam = null
            winnerName = null
            isPaused = false
            matchResultReported = false
            blockHeld = false

            var slot = 0
            // Build Team 0 (Player)
            newSetup.playerTeam.forEachIndexed { idx, species ->
                val prof = WrestlerRoster.byId(species)
                val maxHp = 100f + prof.stamina * 0.45f
                val onApron = idx > 0
                wrestlers.add(
                    WrestlerRuntime(
                        slotId = slot++,
                        profile = prof,
                        team = 0,
                        isPlayerControlled = idx == 0,
                        isOnApron = onApron,
                        x = if (onApron) -3.45f else -1.6f,
                        y = 0.90f,
                        z = if (onApron) -1.2f else 0f,
                        facingYaw = 1.57f,
                        hp = maxHp,
                        maxHp = maxHp,
                        specialMeter = if (newSetup.mode == GameMode.PRACTICE) 100f else 25f,
                        hasChampionBelt = prof.isChampionLegend || newSetup.isChampionshipMatch && idx == 0
                    )
                )
            }

            // Build Team 1 (Opponents)
            if (newSetup.mode == GameMode.ROYAL_RUMBLE) {
                val others = WrestlerRoster.all.filter { it.id != newSetup.playerTeam.first() }.shuffled()
                val firstOpp = others.first()
                rumbleQueue.addAll(others.drop(1))
                val maxHp = 95f + firstOpp.stamina * 0.35f
                wrestlers.add(
                    WrestlerRuntime(
                        slotId = slot++,
                        profile = firstOpp,
                        team = 1,
                        isPlayerControlled = false,
                        x = 1.6f,
                        y = 0.90f,
                        z = 0f,
                        facingYaw = -1.57f,
                        hp = maxHp,
                        maxHp = maxHp
                    )
                )
            } else {
                newSetup.opponentTeam.forEachIndexed { idx, species ->
                    val prof = WrestlerRoster.byId(species)
                    val maxHp = 100f + prof.stamina * 0.45f
                    val onApron = idx > 0
                    wrestlers.add(
                        WrestlerRuntime(
                            slotId = slot++,
                            profile = prof,
                            team = 1,
                            isPlayerControlled = false,
                            isOnApron = onApron,
                            x = if (onApron) 3.45f else 1.6f,
                            y = 0.90f,
                            z = if (onApron) 1.2f else 0f,
                            facingYaw = -1.57f,
                            hp = maxHp,
                            maxHp = maxHp,
                            hasChampionBelt = prof.isChampionLegend
                        )
                    )
                }
            }

            if (newSetup.skipEntrance || newSetup.mode == GameMode.PRACTICE) {
                beginFighting()
            } else {
                // Queue active starters for grand stadium entrance!
                wrestlers.filter { !it.isOnApron }.forEach { entranceQueue.add(it.slotId) }
                phase = MatchPhase.ENTRANCE
                startEntranceForSlot(entranceQueue.first())
            }
        }
    }

    private fun startEntranceForSlot(slotId: Int) {
        val idx = wrestlers.indexOfFirst { it.slotId == slotId }
        if (idx < 0) return
        val w = wrestlers[idx]
        wrestlers[idx] = w.copy(
            x = 0f,
            y = 1.45f,
            z = -17.0f,
            facingYaw = 0f,
            action = AnimAction.ENTRANCE_WALK,
            actionTime = 0f,
            actionDuration = 3.8f
        )
        entranceTimer = 0f
        crowdHype = if (w.profile.isChampionLegend) 1.0f else 0.85f
        announcerBanner = if (w.profile.isChampionLegend) {
            "LEGENDARY CHAMPION ENTRANCE: ${w.profile.name.uppercase()}!"
        } else {
            "ENTERING THE ARENA: ${w.profile.name.uppercase()} (${w.profile.weightLbs} LBS)"
        }
        commentary = if (w.profile.isChampionLegend) {
            "Listen to this stadium erupt! Sharukh Bhai the Hippo Champion enters with golden pyro!"
        } else {
            "${w.profile.name} marches down the illuminated ramp to thunderous cheers!"
        }
        audio.startEntranceTheme(w.profile.isChampionLegend)
        audio.playCrowdRoar(1.1f)
    }

    fun skipEntrance() {
        synchronized(lock) {
            if (phase == MatchPhase.ENTRANCE) {
                beginFighting()
            }
        }
    }

    private fun beginFighting() {
        audio.stopEntranceTheme()
        audio.playBell(2)
        phase = MatchPhase.FIGHTING
        crowdHype = 0.72f
        announcerBanner = "RING THE BELL! ${setup.mode.title.uppercase()}"
        commentary = "The bell rings! Both superstars lock eyes in the center of the ring!"

        // Place active wrestlers cleanly inside ring corners
        wrestlers.forEachIndexed { i, w ->
            if (!w.isOnApron) {
                val sideX = if (w.team == 0) -1.5f else 1.5f
                val sideZ = if (i % 2 == 0) 0.1f else -0.4f
                wrestlers[i] = w.copy(
                    x = sideX,
                    y = 0.90f,
                    z = sideZ,
                    facingYaw = if (w.team == 0) 1.57f else -1.57f,
                    action = AnimAction.IDLE,
                    actionTime = 0f
                )
            } else {
                val apronX = if (w.team == 0) -3.45f else 3.45f
                wrestlers[i] = w.copy(
                    x = apronX,
                    y = 0.90f,
                    z = -1.4f,
                    facingYaw = if (w.team == 0) 1.57f else -1.57f,
                    action = AnimAction.TAG_APRON
                )
            }
        }
    }

    fun togglePause() {
        synchronized(lock) {
            isPaused = !isPaused
            if (isPaused) audio.stopEntranceTheme()
        }
    }

    fun handleInput(input: CombatInput) {
        synchronized(lock) {
            if (isPaused) return
            if (phase == MatchPhase.ENTRANCE) {
                if (input == CombatInput.JUMP || input == CombatInput.PUNCH) {
                    skipEntrance()
                }
                return
            }
            if (phase != MatchPhase.FIGHTING) return

            val pIdx = wrestlers.indexOfFirst { it.isPlayerControlled && !it.isOnApron && !it.isEliminated }
            if (pIdx < 0) return
            val player = wrestlers[pIdx]

            if (input == CombatInput.BLOCK_DOWN) {
                blockHeld = true
                if (player.action == AnimAction.IDLE || player.action == AnimAction.WALK || player.action == AnimAction.RUN) {
                    wrestlers[pIdx] = player.copy(action = AnimAction.BLOCK, actionTime = 0f, actionDuration = 0.5f)
                }
                return
            }
            if (input == CombatInput.BLOCK_UP) {
                blockHeld = false
                if (player.action == AnimAction.BLOCK) {
                    wrestlers[pIdx] = player.copy(action = AnimAction.IDLE, actionTime = 0f)
                }
                return
            }

            if (input == CombatInput.TAG) {
                attemptTag(team = 0)
                return
            }

            if (input == CombatInput.PIN) {
                attemptPin(pIdx)
                return
            }

            // Can only initiate attacks when not stunned/knocked down/mid-attack
            val busy = player.action in setOf(
                AnimAction.PUNCH, AnimAction.KICK, AnimAction.GRAPPLE,
                AnimAction.SLAM_ATTACK, AnimAction.FINISHER_ATTACK,
                AnimAction.HIT_STUN, AnimAction.KNOCKDOWN, AnimAction.PIN_HOLD
            )
            if (busy) return

            when (input) {
                CombatInput.JUMP -> {
                    if (player.y <= 0.93f) {
                        wrestlers[pIdx] = player.copy(
                            vy = 7.4f,
                            action = AnimAction.JUMP,
                            actionTime = 0f,
                            actionDuration = 0.72f
                        )
                    }
                }
                CombatInput.PUNCH -> {
                    if (player.stamina >= 6f) {
                        faceNearestOpponent(pIdx)
                        wrestlers[pIdx] = wrestlers[pIdx].copy(
                            stamina = (player.stamina - 6f).coerceAtLeast(0f),
                            action = AnimAction.PUNCH,
                            actionTime = 0f,
                            actionDuration = 0.36f,
                            expression = 1
                        )
                    }
                }
                CombatInput.KICK -> {
                    if (player.stamina >= 10f) {
                        faceNearestOpponent(pIdx)
                        wrestlers[pIdx] = wrestlers[pIdx].copy(
                            stamina = (player.stamina - 10f).coerceAtLeast(0f),
                            action = AnimAction.KICK,
                            actionTime = 0f,
                            actionDuration = 0.46f,
                            expression = 1
                        )
                    }
                }
                CombatInput.DODGE -> {
                    if (player.stamina >= 12f) {
                        val dx = if (kotlin.math.abs(moveX) > 0.1f) moveX else -sin(player.facingYaw)
                        val dz = if (kotlin.math.abs(moveZ) > 0.1f) moveZ else -cos(player.facingYaw)
                        wrestlers[pIdx] = player.copy(
                            vx = dx * 6.5f,
                            vz = dz * 6.5f,
                            stamina = (player.stamina - 12f).coerceAtLeast(0f),
                            action = AnimAction.DODGE,
                            actionTime = 0f,
                            actionDuration = 0.38f
                        )
                    }
                }
                CombatInput.GRAPPLE -> {
                    if (player.stamina >= 16f) {
                        faceNearestOpponent(pIdx)
                        wrestlers[pIdx] = wrestlers[pIdx].copy(
                            stamina = (player.stamina - 16f).coerceAtLeast(0f),
                            action = AnimAction.GRAPPLE,
                            actionTime = 0f,
                            actionDuration = 0.45f,
                            expression = 1
                        )
                    }
                }
                CombatInput.FINISHER -> {
                    if (player.specialMeter >= 100f || setup.mode == GameMode.PRACTICE) {
                        faceNearestOpponent(pIdx)
                        wrestlers[pIdx] = wrestlers[pIdx].copy(
                            specialMeter = if (setup.mode == GameMode.PRACTICE) 100f else 0f,
                            action = AnimAction.FINISHER_ATTACK,
                            actionTime = 0f,
                            actionDuration = 0.85f,
                            expression = 1
                        )
                        commentary = "${player.profile.name} unleashes ${player.profile.finisherMove}!!"
                        crowdHype = 1.0f
                        audio.playCrowdRoar(0.8f)
                    }
                }
                else -> {}
            }
        }
    }

    private fun faceNearestOpponent(idx: Int) {
        val me = wrestlers[idx]
        val opp = wrestlers.filter { it.team != me.team && !it.isOnApron && !it.isEliminated }
            .minByOrNull { Math3D.distance2D(me.x, me.z, it.x, it.z) } ?: return
        val yaw = atan2(opp.x - me.x, opp.z - me.z)
        wrestlers[idx] = me.copy(facingYaw = yaw)
    }

    private fun attemptTag(team: Int) {
        if (setup.mode != GameMode.TAG_TEAM_2V2) return
        val activeIdx = wrestlers.indexOfFirst { it.team == team && !it.isOnApron && !it.isEliminated }
        val partnerIdx = wrestlers.indexOfFirst { it.team == team && it.isOnApron && !it.isEliminated && it.hp > 5f }
        if (activeIdx < 0 || partnerIdx < 0) return

        val active = wrestlers[activeIdx]
        val partner = wrestlers[partnerIdx]
        val apronX = if (team == 0) -3.45f else 3.45f

        wrestlers[activeIdx] = active.copy(
            isOnApron = true,
            isPlayerControlled = false,
            x = apronX,
            z = -1.4f,
            action = AnimAction.TAG_APRON
        )
        wrestlers[partnerIdx] = partner.copy(
            isOnApron = false,
            isPlayerControlled = team == 0,
            x = active.x.coerceIn(-2.5f, 2.5f),
            z = active.z.coerceIn(-2.5f, 2.5f),
            stamina = partner.maxStamina,
            action = AnimAction.IDLE,
            actionTime = 0f
        )
        commentary = "HOT TAG! ${partner.profile.name} storms into the ring!"
        crowdHype = 0.92f
        audio.playCrowdRoar(0.6f)
    }

    private fun attemptPin(attackerIdx: Int) {
        val att = wrestlers[attackerIdx]
        val oppIdx = wrestlers.indexOfFirst {
            it.team != att.team && !it.isOnApron && !it.isEliminated &&
                Math3D.distance2D(att.x, att.z, it.x, it.z) < 2.2f &&
                (it.hp <= it.maxHp * 0.34f || it.action == AnimAction.KNOCKDOWN)
        }
        if (oppIdx < 0) return
        val opp = wrestlers[oppIdx]
        phase = MatchPhase.PIN_ATTEMPT
        pinAttackerSlot = att.slotId
        pinTargetSlot = opp.slotId
        pinTimer = 0f
        pinCount = 0
        wrestlers[attackerIdx] = att.copy(
            x = opp.x - 0.35f,
            z = opp.z,
            facingYaw = 1.57f,
            action = AnimAction.PIN_HOLD,
            actionTime = 0f,
            actionDuration = 4.0f
        )
        wrestlers[oppIdx] = opp.copy(action = AnimAction.PINNED, actionTime = 0f, actionDuration = 4.0f)
        commentary = "${att.profile.name} hooks the leg for the cover! Referee drops for the count!"
    }

    fun step(dt: Float) {
        synchronized(lock) {
            if (isPaused) return
            when (phase) {
                MatchPhase.ENTRANCE -> stepEntrance(dt)
                MatchPhase.FIGHTING -> stepFighting(dt)
                MatchPhase.PIN_ATTEMPT -> stepPinAttempt(dt)
                MatchPhase.VICTORY -> stepVictory(dt)
            }
        }
    }

    private fun stepEntrance(dt: Float) {
        val activeSlot = entranceQueue.getOrNull(entranceCursor) ?: run {
            beginFighting()
            return
        }
        val idx = wrestlers.indexOfFirst { it.slotId == activeSlot }
        if (idx < 0) {
            beginFighting()
            return
        }
        val w = wrestlers[idx]
        entranceTimer += dt
        val walkDuration = if (w.profile.isChampionLegend) 4.2f else 3.2f
        val poseDuration = if (w.profile.isChampionLegend) 2.8f else 2.0f

        if (entranceTimer < walkDuration) {
            val t = (entranceTimer / walkDuration).coerceIn(0f, 1f)
            val newZ = Math3D.lerp(-17.0f, -0.8f, t)
            val newY = if (newZ < -3.6f) Math3D.lerp(1.45f, 0.95f, (newZ + 17f) / 13.4f) else 0.90f
            wrestlers[idx] = w.copy(
                z = newZ,
                y = newY,
                action = AnimAction.ENTRANCE_WALK,
                actionTime = entranceTimer
            )
        } else if (entranceTimer < walkDuration + poseDuration) {
            wrestlers[idx] = w.copy(
                z = -0.6f,
                y = 0.90f,
                action = AnimAction.ENTRANCE_POSE,
                actionTime = entranceTimer - walkDuration,
                expression = 1
            )
        } else {
            // Place finished entrant in corner & move to next
            val sideX = if (w.team == 0) -2.1f else 2.1f
            wrestlers[idx] = w.copy(
                x = sideX,
                y = 0.90f,
                z = 0f,
                facingYaw = if (w.team == 0) 1.57f else -1.57f,
                action = AnimAction.IDLE,
                expression = 0
            )
            entranceCursor++
            if (entranceCursor >= entranceQueue.size) {
                beginFighting()
            } else {
                startEntranceForSlot(entranceQueue[entranceCursor])
            }
        }
    }

    private fun stepFighting(dt: Float) {
        matchTimeSec += dt
        crowdHype = (crowdHype - dt * 0.05f).coerceAtLeast(0.50f)

        // Update player & AI movement + action timers
        for (i in wrestlers.indices) {
            var w = wrestlers[i]
            if (w.isEliminated) continue
            if (w.isOnApron) {
                // Slow stamina/HP recovery while resting on tag apron
                w = w.copy(
                    hp = (w.hp + dt * 3.5f).coerceAtMost(w.maxHp),
                    stamina = (w.stamina + dt * 12f).coerceAtMost(w.maxStamina)
                )
                wrestlers[i] = w
                continue
            }

            // Stamina regen
            val regen = if (w.action == AnimAction.IDLE || w.action == AnimAction.WALK) 16f else 4f
            var newStamina = (w.stamina + regen * dt).coerceAtMost(w.maxStamina)
            var newHp = w.hp
            var newSpecial = w.specialMeter
            if (setup.mode == GameMode.PRACTICE) {
                newHp = (newHp + dt * 22f).coerceAtMost(w.maxHp)
                newSpecial = (newSpecial + dt * 35f).coerceAtMost(100f)
            }

            var newAction = w.action
            var newActionTime = w.actionTime + dt
            var newExpr = w.expression

            // Action completion check
            if (newAction !in setOf(AnimAction.IDLE, AnimAction.WALK, AnimAction.RUN, AnimAction.BLOCK)) {
                if (newActionTime >= w.actionDuration) {
                    // Check if grapple transitioned into slam!
                    if (newAction == AnimAction.GRAPPLE) {
                        val slamConnected = tryExecuteSlam(i)
                        if (slamConnected) {
                            newAction = AnimAction.SLAM_ATTACK
                            newActionTime = 0f
                            wrestlers[i] = w.copy(
                                action = newAction,
                                actionTime = 0f,
                                actionDuration = 0.65f,
                                stamina = newStamina,
                                hp = newHp,
                                specialMeter = newSpecial
                            )
                            continue
                        }
                    }
                    newAction = AnimAction.IDLE
                    newActionTime = 0f
                    newExpr = 0
                }
            }

            // Mid-attack hit check window
            val prevNorm = w.actionTime / w.actionDuration.coerceAtLeast(0.05f)
            val currNorm = newActionTime / w.actionDuration.coerceAtLeast(0.05f)
            if (prevNorm < 0.48f && currNorm >= 0.48f) {
                when (newAction) {
                    AnimAction.PUNCH -> resolveMeleeHit(i, damage = 9f + w.profile.power * 0.08f, range = 1.45f, knockback = 3.4f, isFinisher = false)
                    AnimAction.KICK -> resolveMeleeHit(i, damage = 13f + w.profile.power * 0.10f, range = 1.65f, knockback = 5.0f, isFinisher = false)
                    AnimAction.SLAM_ATTACK -> resolveMeleeHit(i, damage = 20f + w.profile.power * 0.14f, range = 1.75f, knockback = 6.2f, isFinisher = false, knockdown = true)
                    AnimAction.FINISHER_ATTACK -> resolveMeleeHit(i, damage = 32f + w.profile.power * 0.20f, range = 2.15f, knockback = 8.5f, isFinisher = true, knockdown = true)
                    else -> {}
                }
            }

            // Re-read w in case hit modified combo/special
            w = wrestlers[i].copy(
                stamina = newStamina,
                hp = newHp,
                specialMeter = newSpecial,
                action = newAction,
                actionTime = newActionTime,
                expression = newExpr
            )

            // Movement & AI steering
            if (w.isPlayerControlled) {
                w = stepPlayerMovement(w, dt)
            } else {
                w = stepAiWrestler(w, dt)
            }

            // Physics integration (gravity + ring bounds)
            var ny = w.y + w.vy * dt
            var nvy = w.vy - 19f * dt
            if (ny <= 0.90f) {
                ny = 0.90f
                nvy = 0f
                if (w.action == AnimAction.JUMP) {
                    w = w.copy(action = AnimAction.IDLE, actionTime = 0f)
                }
            }
            val nx = (w.x + w.vx * dt).coerceIn(-3.05f, 3.05f)
            val nz = (w.z + w.vz * dt).coerceIn(-3.05f, 3.05f)
            val damp = (1f - dt * 7f).coerceIn(0f, 1f)

            wrestlers[i] = w.copy(
                x = nx,
                y = ny,
                z = nz,
                vx = w.vx * damp,
                vy = nvy,
                vz = w.vz * damp
            )
        }

        // Prevent wrestlers from overlapping physically
        resolveBodySeparation()

        // Check knockouts / Royal Rumble eliminations
        checkMatchProgress()
    }

    private fun stepPlayerMovement(w: WrestlerRuntime, dt: Float): WrestlerRuntime {
        if (blockHeld && w.action == AnimAction.IDLE) {
            return w.copy(action = AnimAction.BLOCK)
        }
        val canMove = w.action in setOf(AnimAction.IDLE, AnimAction.WALK, AnimAction.RUN, AnimAction.JUMP)
        if (!canMove) return w

        val mag = sqrt(moveX * moveX + moveZ * moveZ)
        if (mag > 0.12f) {
            val baseSpeed = 2.4f + (w.profile.speed / 100f) * 1.9f
            val speed = if (isSprinting || mag > 0.85f) baseSpeed * 1.38f else baseSpeed
            val nx = moveX / mag.coerceAtLeast(1f)
            val nz = moveZ / mag.coerceAtLeast(1f)
            val targetYaw = atan2(nx, nz)
            val nextYaw = Math3D.lerpAngleRad(w.facingYaw, targetYaw, dt * 12f)
            val act = if (w.action == AnimAction.JUMP) AnimAction.JUMP else if (mag > 0.82f) AnimAction.RUN else AnimAction.WALK
            return w.copy(
                vx = nx * speed,
                vz = nz * speed,
                facingYaw = nextYaw,
                action = act
            )
        } else if (w.action == AnimAction.WALK || w.action == AnimAction.RUN) {
            return w.copy(action = AnimAction.IDLE)
        }
        return w
    }

    private fun stepAiWrestler(w: WrestlerRuntime, dt: Float): WrestlerRuntime {
        if (setup.mode == GameMode.PRACTICE) {
            // Practice sparring dummy stands ready and occasionally blocks
            val yaw = wrestlers.firstOrNull { it.isPlayerControlled }?.let { atan2(it.x - w.x, it.z - w.z) } ?: w.facingYaw
            return w.copy(facingYaw = yaw)
        }

        val target = wrestlers.filter { it.team != w.team && !it.isOnApron && !it.isEliminated }
            .minByOrNull { Math3D.distance2D(w.x, w.z, it.x, it.z) } ?: return w

        val canAct = w.action in setOf(AnimAction.IDLE, AnimAction.WALK, AnimAction.RUN)
        if (!canAct) return w

        val dx = target.x - w.x
        val dz = target.z - w.z
        val dist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.001f)
        val yaw = atan2(dx, dz)

        // If opponent is almost knocked out, AI may attempt pin in 1v1/2v2
        if (setup.mode != GameMode.ROYAL_RUMBLE && target.hp < target.maxHp * 0.22f && dist < 1.6f && Random.nextFloat() < 0.04f) {
            val myIdx = wrestlers.indexOfFirst { it.slotId == w.slotId }
            if (myIdx >= 0) attemptPin(myIdx)
            return wrestlers[myIdx]
        }

        if (dist > 1.38f) {
            val spd = 1.9f + (w.profile.speed / 100f) * 1.6f
            return w.copy(
                vx = (dx / dist) * spd,
                vz = (dz / dist) * spd,
                facingYaw = Math3D.lerpAngleRad(w.facingYaw, yaw, dt * 8f),
                action = if (dist > 2.6f) AnimAction.RUN else AnimAction.WALK
            )
        } else {
            // In melee range: choose smart attack or block
            val roll = Random.nextFloat()
            return when {
                w.specialMeter >= 100f && roll < 0.16f -> {
                    commentary = "WATCH OUT! ${w.profile.name} winds up ${w.profile.finisherMove}!"
                    w.copy(facingYaw = yaw, specialMeter = 0f, action = AnimAction.FINISHER_ATTACK, actionTime = 0f, actionDuration = 0.85f, expression = 1)
                }
                roll < 0.055f && w.stamina >= 8f -> w.copy(facingYaw = yaw, stamina = w.stamina - 8f, action = AnimAction.PUNCH, actionTime = 0f, actionDuration = 0.42f, expression = 1)
                roll < 0.095f && w.stamina >= 12f -> w.copy(facingYaw = yaw, stamina = w.stamina - 12f, action = AnimAction.KICK, actionTime = 0f, actionDuration = 0.50f, expression = 1)
                roll < 0.115f && w.stamina >= 16f -> w.copy(facingYaw = yaw, stamina = w.stamina - 16f, action = AnimAction.GRAPPLE, actionTime = 0f, actionDuration = 0.48f, expression = 1)
                roll < 0.135f -> w.copy(facingYaw = yaw, action = AnimAction.BLOCK, actionTime = 0f, actionDuration = 0.55f)
                else -> w.copy(facingYaw = yaw, action = AnimAction.IDLE)
            }
        }
    }

    private fun tryExecuteSlam(attackerIdx: Int): Boolean {
        val att = wrestlers[attackerIdx]
        val oppIdx = wrestlers.indexOfFirst {
            it.team != att.team && !it.isOnApron && !it.isEliminated &&
                Math3D.distance2D(att.x, att.z, it.x, it.z) < 1.75f &&
                it.action != AnimAction.DODGE
        }
        if (oppIdx < 0) return false
        val opp = wrestlers[oppIdx]
        wrestlers[oppIdx] = opp.copy(
            x = att.x + sin(att.facingYaw) * 0.8f,
            z = att.z + cos(att.facingYaw) * 0.8f,
            action = AnimAction.HIT_STUN,
            actionTime = 0f,
            actionDuration = 0.7f
        )
        commentary = "${att.profile.name} hooks ${opp.profile.name} for ${att.profile.signatureMove}!"
        return true
    }

    private fun resolveMeleeHit(
        attackerIdx: Int,
        damage: Float,
        range: Float,
        knockback: Float,
        isFinisher: Boolean,
        knockdown: Boolean = false
    ) {
        val att = wrestlers[attackerIdx]
        val fx = sin(att.facingYaw)
        val fz = cos(att.facingYaw)

        for (j in wrestlers.indices) {
            if (j == attackerIdx) continue
            val def = wrestlers[j]
            if (def.team == att.team || def.isOnApron || def.isEliminated) continue
            if (def.action == AnimAction.DODGE || def.action == AnimAction.KNOCKDOWN) continue

            val dx = def.x - att.x
            val dz = def.z - att.z
            val dist = sqrt(dx * dx + dz * dz)
            if (dist > range) continue

            val dot = (dx * fx + dz * fz) / dist.coerceAtLeast(0.01f)
            if (dot < 0.15f && dist > 0.7f) continue

            val blocked = def.action == AnimAction.BLOCK && !isFinisher
            val finalDamage = if (blocked) damage * 0.20f else damage
            val newHp = (def.hp - finalDamage).coerceAtLeast(0f)

            val kbScale = if (blocked) 0.35f else 1.0f
            val kbX = (dx / dist.coerceAtLeast(0.1f)) * knockback * kbScale
            val kbZ = (dz / dist.coerceAtLeast(0.1f)) * knockback * kbScale

            val shouldKnockdown = !blocked && (knockdown || newHp <= 0f)
            wrestlers[j] = def.copy(
                hp = newHp,
                vx = kbX,
                vz = kbZ,
                vy = if (shouldKnockdown) 3.2f else 0f,
                action = if (blocked) AnimAction.BLOCK else if (shouldKnockdown) AnimAction.KNOCKDOWN else AnimAction.HIT_STUN,
                actionTime = 0f,
                actionDuration = if (shouldKnockdown) 1.65f else 0.35f,
                expression = if (blocked) 0 else 2,
                specialMeter = (def.specialMeter + 8f).coerceAtMost(100f)
            )

            // Reward attacker Special Meter & Combo
            val curAtt = wrestlers[attackerIdx]
            wrestlers[attackerIdx] = curAtt.copy(
                specialMeter = (curAtt.specialMeter + (if (isFinisher) 0f else 16f)).coerceAtMost(100f),
                comboCount = curAtt.comboCount + 1
            )

            onImpactVisual(def.x, def.y + 1.35f, def.z, isFinisher)
            audio.playImpact(heavy = isFinisher || knockdown)
            if (isFinisher || knockdown) {
                crowdHype = 1.0f
                audio.playCrowdRoar(0.75f)
            } else {
                crowdHype = (crowdHype + 0.08f).coerceAtMost(0.95f)
            }
        }
    }

    private fun resolveBodySeparation() {
        val minDist = 0.88f
        for (i in wrestlers.indices) {
            val a = wrestlers[i]
            if (a.isOnApron || a.isEliminated) continue
            for (j in i + 1 until wrestlers.size) {
                val b = wrestlers[j]
                if (b.isOnApron || b.isEliminated) continue
                val dx = b.x - a.x
                val dz = b.z - a.z
                val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.001f)
                if (d < minDist) {
                    val push = (minDist - d) * 0.5f
                    val px = (dx / d) * push
                    val pz = (dz / d) * push
                    wrestlers[i] = wrestlers[i].copy(x = (a.x - px).coerceIn(-3.05f, 3.05f), z = (a.z - pz).coerceIn(-3.05f, 3.05f))
                    wrestlers[j] = wrestlers[j].copy(x = (b.x + px).coerceIn(-3.05f, 3.05f), z = (b.z + pz).coerceIn(-3.05f, 3.05f))
                }
            }
        }
    }

    private fun checkMatchProgress() {
        if (setup.mode == GameMode.PRACTICE) return

        if (setup.mode == GameMode.ROYAL_RUMBLE) {
            // Check eliminations (0 HP or knocked into ropes while stunned/low)
            for (i in wrestlers.indices) {
                val w = wrestlers[i]
                if (w.isEliminated) continue
                val ropeOut = (kotlin.math.abs(w.x) > 2.95f || kotlin.math.abs(w.z) > 2.95f) &&
                    w.hp < w.maxHp * 0.35f && (w.action == AnimAction.HIT_STUN || w.action == AnimAction.KNOCKDOWN)
                if (w.hp <= 0f || ropeOut) {
                    wrestlers[i] = w.copy(isEliminated = true, hp = 0f)
                    audio.playCrowdRoar(0.8f)
                    if (w.team == 0) {
                        declareVictory(winnerTeam = 1, name = wrestlers.firstOrNull { it.team == 1 && !it.isEliminated }?.profile?.name ?: "Challenger")
                        return
                    } else {
                        commentary = "${w.profile.name} IS ELIMINATED FROM THE ROYAL RUMBLE!"
                        if (rumbleQueue.isNotEmpty()) {
                            val nextProf = rumbleQueue.removeAt(0)
                            val newSlot = (wrestlers.maxOfOrNull { it.slotId } ?: 0) + 1
                            val maxHp = 95f + nextProf.stamina * 0.35f
                            wrestlers.add(
                                WrestlerRuntime(
                                    slotId = newSlot,
                                    profile = nextProf,
                                    team = 1,
                                    isPlayerControlled = false,
                                    x = 0f,
                                    y = 0.90f,
                                    z = -2.8f,
                                    hp = maxHp,
                                    maxHp = maxHp
                                )
                            )
                            announcerBanner = "NEW CHALLENGER ENTERS: ${nextProf.name.uppercase()}!"
                        } else {
                            val player = wrestlers.first { it.team == 0 }
                            declareVictory(winnerTeam = 0, name = player.profile.name)
                            return
                        }
                    }
                }
            }
            return
        }

        // Standard / Championship / 2v2 Tag Team: KO at 0 HP or auto-prompt pin
        for (i in wrestlers.indices) {
            val w = wrestlers[i]
            if (w.isOnApron || w.isEliminated) continue
            if (w.hp <= 0f) {
                // If 2v2 and teammate is still healthy, teammate tags in!
                if (setup.mode == GameMode.TAG_TEAM_2V2) {
                    val partner = wrestlers.indexOfFirst { it.team == w.team && it.isOnApron && !it.isEliminated && it.hp > 5f }
                    if (partner >= 0) {
                        wrestlers[i] = w.copy(isEliminated = true, hp = 0f)
                        wrestlers[partner] = wrestlers[partner].copy(
                            isOnApron = false,
                            isPlayerControlled = w.team == 0,
                            x = if (w.team == 0) -1.5f else 1.5f,
                            z = 0f,
                            action = AnimAction.IDLE
                        )
                        commentary = "${w.profile.name} is down! ${wrestlers[partner].profile.name} rushes in to save the team!"
                        return
                    }
                }
                // Knockout victory!
                val winTeam = if (w.team == 0) 1 else 0
                val champName = wrestlers.firstOrNull { it.team == winTeam && !it.isEliminated }?.profile?.name ?: "Champion"
                declareVictory(winTeam, champName)
                return
            }
        }
    }

    private fun stepPinAttempt(dt: Float) {
        pinTimer += dt
        val newCount = when {
            pinTimer >= 2.7f -> 3
            pinTimer >= 1.8f -> 2
            pinTimer >= 0.9f -> 1
            else -> 0
        }
        if (newCount > pinCount) {
            pinCount = newCount
            audio.playCountBeep(pinCount)
            commentary = "REFEREE COUNT: $pinCount!!"
            if (pinCount == 2) {
                // Dramatic kick-out if defender still has > 18% HP
                val defIdx = wrestlers.indexOfFirst { it.slotId == pinTargetSlot }
                if (defIdx >= 0 && wrestlers[defIdx].hp > wrestlers[defIdx].maxHp * 0.18f) {
                    wrestlers[defIdx] = wrestlers[defIdx].copy(
                        action = AnimAction.HIT_STUN,
                        actionTime = 0f,
                        actionDuration = 0.5f,
                        vy = 2.5f
                    )
                    val attIdx = wrestlers.indexOfFirst { it.slotId == pinAttackerSlot }
                    if (attIdx >= 0) wrestlers[attIdx] = wrestlers[attIdx].copy(action = AnimAction.IDLE)
                    phase = MatchPhase.FIGHTING
                    commentary = "KICK OUT AT TWO!! Unbelievable resilience!"
                    crowdHype = 0.95f
                    audio.playCrowdRoar(0.8f)
                    return
                }
            }
            if (pinCount >= 3) {
                val att = wrestlers.firstOrNull { it.slotId == pinAttackerSlot }
                if (att != null) {
                    declareVictory(att.team, att.profile.name)
                }
            }
        }
    }

    private fun declareVictory(winnerTeam: Int, name: String) {
        if (matchResultReported) return
        matchResultReported = true
        phase = MatchPhase.VICTORY
        this.winnerTeam = winnerTeam
        this.winnerName = name
        crowdHype = 1.0f
        audio.playBell(3)
        audio.playCrowdRoar(1.4f)
        announcerBanner = "HERE IS YOUR WINNER: ${name.uppercase()}!"
        commentary = "$name wins the match! The stadium goes wild!"

        for (i in wrestlers.indices) {
            val w = wrestlers[i]
            if (w.team == winnerTeam && !w.isEliminated) {
                wrestlers[i] = w.copy(
                    isOnApron = false,
                    action = AnimAction.VICTORY_CELEBRATE,
                    actionTime = 0f,
                    expression = 3,
                    hasChampionBelt = w.hasChampionBelt || setup.isChampionshipMatch
                )
            }
        }
        onMatchFinished(winnerTeam, name, setup.isChampionshipMatch)
    }

    private fun stepVictory(dt: Float) {
        for (i in wrestlers.indices) {
            val w = wrestlers[i]
            if (w.team == winnerTeam && !w.isEliminated) {
                wrestlers[i] = w.copy(actionTime = w.actionTime + dt)
            }
        }
    }

    fun snapshot(): MatchHudSnapshot {
        synchronized(lock) {
            val player = wrestlers.firstOrNull { it.isPlayerControlled && !it.isEliminated }
                ?: wrestlers.firstOrNull { it.team == 0 && !it.isEliminated }
            val opponent = wrestlers.firstOrNull { it.team != (player?.team ?: 0) && !it.isOnApron && !it.isEliminated }
                ?: wrestlers.firstOrNull { it.team == 1 }
            val canPin = phase == MatchPhase.FIGHTING && player != null && opponent != null &&
                setup.mode != GameMode.ROYAL_RUMBLE && setup.mode != GameMode.PRACTICE &&
                Math3D.distance2D(player.x, player.z, opponent.x, opponent.z) < 2.2f &&
                (opponent.hp <= opponent.maxHp * 0.34f || opponent.action == AnimAction.KNOCKDOWN)
            val canTag = phase == MatchPhase.FIGHTING && setup.mode == GameMode.TAG_TEAM_2V2 &&
                wrestlers.any { it.team == 0 && it.isOnApron && !it.isEliminated && it.hp > 5f }
            val entWrestler = if (phase == MatchPhase.ENTRANCE) {
                val sid = entranceQueue.getOrNull(entranceCursor)
                wrestlers.firstOrNull { it.slotId == sid }?.profile
            } else null

            return MatchHudSnapshot(
                mode = setup.mode,
                phase = phase,
                entranceWrestler = entWrestler,
                entranceStageIndex = entranceCursor,
                entranceTotalStages = entranceQueue.size.coerceAtLeast(1),
                entranceProgress = (entranceTimer / 6.0f).coerceIn(0f, 1f),
                matchTimerSeconds = matchTimeSec.toInt(),
                commentaryLine = commentary,
                announcerBanner = announcerBanner,
                crowdHype = crowdHype,
                pinCount = pinCount,
                pinTargetSlot = pinTargetSlot,
                playerWrestler = player,
                opponentWrestler = opponent,
                allWrestlers = wrestlers.toList(),
                winnerTeam = winnerTeam,
                winnerName = winnerName,
                rumbleRemaining = rumbleQueue.size + wrestlers.count { it.team == 1 && !it.isEliminated },
                canPinOpponent = canPin,
                canTagPartner = canTag,
                isPaused = isPaused
            )
        }
    }
}
