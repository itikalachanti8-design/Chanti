package com.example.ui.screens

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.CombatInput
import com.example.game.GameViewModel
import com.example.model.GameMode
import com.example.model.MatchPhase
import com.example.ui.components.CombatActionCluster
import com.example.ui.components.MatchBroadcastHud
import com.example.ui.components.VirtualJoystick
import com.example.ui.theme.ArenaCrimson
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceHigh
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldStamina
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ArenaGameScreen(
    viewModel: GameViewModel,
    onExitToHub: () -> Unit,
    onContinueTournament: () -> Unit
) {
    val hud by viewModel.hudState.collectAsStateWithLifecycle()
    val progress by viewModel.userProgress.collectAsStateWithLifecycle()

    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    val focusRequester = remember { FocusRequester() }

    // Track WASD keyboard movement state
    val pressedKeys = remember { mutableSetOf<Key>() }

    fun syncKeyboardMovement() {
        var kx = 0f
        var kz = 0f
        if (Key.A in pressedKeys || Key.DirectionLeft in pressedKeys) kx -= 1f
        if (Key.D in pressedKeys || Key.DirectionRight in pressedKeys) kx += 1f
        if (Key.W in pressedKeys || Key.DirectionUp in pressedKeys) kz -= 1f
        if (Key.S in pressedKeys || Key.DirectionDown in pressedKeys) kz += 1f
        viewModel.simulation.moveX = kx
        viewModel.simulation.moveZ = kz
        viewModel.simulation.isSprinting = Key.ShiftLeft in pressedKeys || Key.ShiftRight in pressedKeys
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    DisposableEffect(Unit) {
        onDispose {
            glViewRef?.onPause()
            viewModel.stopMatch()
        }
    }

    BackHandler {
        if (hud.phase == MatchPhase.VICTORY) {
            onExitToHub()
        } else {
            viewModel.simulation.togglePause()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArenaObsidian)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                val isDown = event.type == KeyEventType.KeyDown
                val isUp = event.type == KeyEventType.KeyUp
                when (event.key) {
                    Key.W, Key.A, Key.S, Key.D,
                    Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight,
                    Key.ShiftLeft, Key.ShiftRight -> {
                        if (isDown) pressedKeys.add(event.key) else if (isUp) pressedKeys.remove(event.key)
                        syncKeyboardMovement()
                        true
                    }
                    Key.J -> { if (isDown) viewModel.simulation.handleInput(CombatInput.PUNCH); true }
                    Key.K -> { if (isDown) viewModel.simulation.handleInput(CombatInput.KICK); true }
                    Key.Spacebar -> { if (isDown) viewModel.simulation.handleInput(CombatInput.JUMP); true }
                    Key.L -> {
                        if (isDown) viewModel.simulation.handleInput(CombatInput.BLOCK_DOWN)
                        else if (isUp) viewModel.simulation.handleInput(CombatInput.BLOCK_UP)
                        true
                    }
                    Key.Q, Key.E -> { if (isDown) viewModel.simulation.handleInput(CombatInput.DODGE); true }
                    Key.U -> { if (isDown) viewModel.simulation.handleInput(CombatInput.GRAPPLE); true }
                    Key.I, Key.Enter -> { if (isDown) viewModel.simulation.handleInput(CombatInput.FINISHER); true }
                    Key.P -> { if (isDown) viewModel.simulation.handleInput(CombatInput.PIN); true }
                    Key.T -> { if (isDown) viewModel.simulation.handleInput(CombatInput.TAG); true }
                    Key.Escape -> { if (isDown) viewModel.simulation.togglePause(); true }
                    else -> false
                }
            }
    ) {
        // Real-Time 4K OpenGL ES 3.0 3D Stadium Viewport + Mouse/Touch Camera Orbit
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                    preserveEGLContextOnPause = true
                    setRenderer(viewModel.arenaRenderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef = this
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        viewModel.arenaRenderer.cameraYawOffset -= dragAmount.x * 0.0055f
                        viewModel.arenaRenderer.cameraPitchOffset =
                            (viewModel.arenaRenderer.cameraPitchOffset + dragAmount.y * 0.003f).coerceIn(-0.25f, 0.55f)
                    }
                }
        )

        // Top Broadcast HUD
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        ) {
            MatchBroadcastHud(
                hud = hud,
                soundEnabled = progress.soundEnabled,
                onToggleSound = { viewModel.setSoundEnabled(!progress.soundEnabled) },
                onPause = { viewModel.simulation.togglePause() }
            )
        }

        // Grand Entrance TitanTron Overlay
        AnimatedVisibility(
            visible = hud.phase == MatchPhase.ENTRANCE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(18.dp)
        ) {
            val entrant = hud.entranceWrestler
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(ArenaObsidian.copy(alpha = 0.92f), ArenaSurface.copy(alpha = 0.88f))
                        )
                    )
                    .border(2.dp, ChampionshipGold, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (entrant?.isChampionLegend == true) "LEGENDARY CHAMPION ENTRANCE" else "SUPERSTAR ENTRANCE",
                            style = MaterialTheme.typography.labelMedium,
                            color = ChampionshipGold
                        )
                        Text(
                            text = entrant?.name?.uppercase() ?: "",
                            style = MaterialTheme.typography.displayLarge,
                            fontSize = 30.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "${entrant?.title ?: ""} • Theme: ${entrant?.entranceThemeName ?: ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ElectricCyan
                        )
                    }
                    Button(
                        onClick = { viewModel.simulation.skipEntrance() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampionshipGold,
                            contentColor = ArenaObsidian
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("skip_entrance_button")
                    ) {
                        Icon(Icons.Default.FastForward, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_skip_entrance), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Pinfall 1-2-3 Referee Count Overlay
        AnimatedVisibility(
            visible = hud.phase == MatchPhase.PIN_ATTEMPT && hud.pinCount > 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(ArenaObsidian.copy(alpha = 0.88f))
                    .border(3.dp, ChampionshipGold, RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = hud.pinCount.toString(),
                    style = MaterialTheme.typography.displayLarge,
                    fontSize = 68.sp,
                    color = ChampionshipGold
                )
            }
        }

        // Mobile Touch Gameplay Controls (Joystick + Action Cluster)
        if (hud.phase == MatchPhase.FIGHTING && !hud.isPaused) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                VirtualJoystick(
                    onMove = { dx, dz ->
                        viewModel.simulation.moveX = dx
                        viewModel.simulation.moveZ = dz
                    }
                )

                val p = hud.playerWrestler
                val finisherReady = (p?.specialMeter ?: 0f) >= 100f || hud.mode == GameMode.PRACTICE
                CombatActionCluster(
                    finisherReady = finisherReady,
                    finisherName = p?.profile?.finisherMove ?: "FINISHER",
                    canPin = hud.canPinOpponent,
                    canTag = hud.canTagPartner,
                    onAction = { input -> viewModel.simulation.handleInput(input) }
                )
            }
        }

        // Practice Mode Move Coach Strip
        if (hud.mode == GameMode.PRACTICE && hud.phase == MatchPhase.FIGHTING && !hud.isPaused) {
            Text(
                text = "PRACTICE RING: Drag viewport to orbit camera • Special Finisher always ready!",
                style = MaterialTheme.typography.labelSmall,
                color = ChampionshipGold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 96.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ArenaObsidian.copy(alpha = 0.72f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        // Pause Overlay
        if (hud.isPaused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ArenaObsidian.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(ArenaSurface)
                        .border(2.dp, ChampionshipGold, RoundedCornerShape(22.dp))
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "MATCH PAUSED",
                        style = MaterialTheme.typography.headlineLarge,
                        color = ChampionshipGold
                    )
                    Text(
                        text = stringResource(R.string.label_pc_controls),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Button(
                        onClick = { viewModel.simulation.togglePause() },
                        colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold, contentColor = ArenaObsidian),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("RESUME MATCH", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.arenaRenderer.cameraYawOffset = 0f
                            viewModel.arenaRenderer.cameraPitchOffset = 0f
                            viewModel.simulation.togglePause()
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("RESET 3D CAMERA", color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = onExitToHub,
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Home, contentDescription = null, tint = ArenaCrimson)
                        Spacer(Modifier.width(6.dp))
                        Text("EXIT TO STADIUM HUB", color = ArenaCrimson)
                    }
                }
            }
        }

        // Victory Celebration Overlay
        if (hud.phase == MatchPhase.VICTORY) {
            val playerWon = hud.winnerTeam == 0
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(ArenaSurface.copy(alpha = 0.94f))
                        .border(2.dp, ChampionshipGold, RoundedCornerShape(22.dp))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_championship_belt),
                            contentDescription = "Championship Belt",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (playerWon) "VICTORY! NEW RING LEGEND" else "MATCH COMPLETE",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (playerWon) EmeraldStamina else ArenaCrimson
                            )
                            Text(
                                text = "${hud.winnerName?.uppercase() ?: "CHAMPION"} WINS!",
                                style = MaterialTheme.typography.headlineLarge,
                                color = ChampionshipGold
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = ChampionshipGold,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (hud.mode == GameMode.TOURNAMENT) {
                            Button(
                                onClick = onContinueTournament,
                                colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold, contentColor = ArenaObsidian),
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("BRACKET", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = { viewModel.launchConfiguredMatch() },
                                colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold, contentColor = ArenaObsidian),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("victory_rematch")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.action_rematch), fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = onExitToHub,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("victory_hub")
                        ) {
                            Icon(Icons.Default.Home, contentDescription = null, tint = TextPrimary)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.action_back_hub), color = TextPrimary)
                        }
                    }
                }
            }
        }
    }
}
