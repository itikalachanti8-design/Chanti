package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SportsKabaddi
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.CombatInput
import com.example.ui.theme.ArenaCrimson
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldStamina
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    outerSize: Dp = 132.dp,
    knobSize: Dp = 54.dp
) {
    val density = LocalDensity.current
    val maxRadiusPx = with(density) { ((outerSize - knobSize) * 0.5f).toPx() }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(outerSize)
            .testTag("virtual_joystick")
            .pointerInput(maxRadiusPx) {
                detectDragGestures(
                    onDragStart = { start ->
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        val delta = start - center
                        val dist = sqrt(delta.x * delta.x + delta.y * delta.y).coerceAtLeast(1f)
                        val clamped = if (dist > maxRadiusPx) delta * (maxRadiusPx / dist) else delta
                        knobOffset = clamped
                        onMove(clamped.x / maxRadiusPx, clamped.y / maxRadiusPx)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val raw = knobOffset + dragAmount
                        val dist = sqrt(raw.x * raw.x + raw.y * raw.y).coerceAtLeast(1f)
                        val clamped = if (dist > maxRadiusPx) raw * (maxRadiusPx / dist) else raw
                        knobOffset = clamped
                        onMove(clamped.x / maxRadiusPx, clamped.y / maxRadiusPx)
                    },
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val r = size.minDimension * 0.48f
            drawCircle(
                color = Color(0x5512101C),
                radius = r
            )
            drawCircle(
                color = ChampionshipGold.copy(alpha = 0.45f),
                radius = r,
                style = Stroke(width = 3f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = r * 0.55f,
                style = Stroke(width = 1.5f)
            )
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(knobSize)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(ChampionshipGold, Color(0xFFB27900))
                    )
                )
                .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
        )
    }
}

@Composable
fun CombatActionCluster(
    finisherReady: Boolean,
    finisherName: String,
    canPin: Boolean,
    canTag: Boolean,
    onAction: (CombatInput) -> Unit,
    modifier: Modifier = Modifier
) {
    val pulse = rememberInfiniteTransition(label = "finisher_pulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (finisherReady) 1.09f else 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "finisher_scale"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Contextual Pin / Tag / Finisher Special Row
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(visible = canTag) {
                ActionPillButton(
                    label = "TAG",
                    icon = Icons.Default.SwapHoriz,
                    color = ElectricCyan,
                    testTag = "btn_tag",
                    onClick = { onAction(CombatInput.TAG) }
                )
            }
            AnimatedVisibility(visible = canPin) {
                ActionPillButton(
                    label = "PIN 1-2-3!",
                    icon = Icons.Default.SportsKabaddi,
                    color = EmeraldStamina,
                    testTag = "btn_pin",
                    onClick = { onAction(CombatInput.PIN) }
                )
            }
            if (finisherReady) {
                Box(
                    modifier = Modifier
                        .scale(scale)
                        .defaultMinSize(minWidth = 112.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(ChampionshipGold, ArenaCrimson)
                            )
                        )
                        .border(2.dp, Color.White, RoundedCornerShape(24.dp))
                        .clickable { onAction(CombatInput.FINISHER) }
                        .testTag("btn_finisher")
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Special Finisher",
                            tint = ArenaObsidian,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "SPECIAL",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ArenaObsidian
                        )
                    }
                }
            }
        }

        // Top tactical row: Dodge, Block (holdable), Jump
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArcadeCircleButton(
                label = "DODGE",
                icon = Icons.Default.DirectionsRun,
                accent = ElectricCyan,
                size = 52.dp,
                testTag = "btn_dodge",
                onClick = { onAction(CombatInput.DODGE) }
            )
            // Holdable Block button
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color(0xBB1B2838))
                    .border(2.dp, Color(0xFF64B5F6), CircleShape)
                    .testTag("btn_block")
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onAction(CombatInput.BLOCK_DOWN)
                                tryAwaitRelease()
                                onAction(CombatInput.BLOCK_UP)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "Block",
                        tint = Color(0xFF90CAF9),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "BLK",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
            ArcadeCircleButton(
                label = "JUMP",
                icon = Icons.Default.KeyboardArrowUp,
                accent = Color(0xFFAB47BC),
                size = 52.dp,
                testTag = "btn_jump",
                onClick = { onAction(CombatInput.JUMP) }
            )
        }

        // Bottom primary strike row: Grapple, Kick, Punch
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArcadeCircleButton(
                label = "GRAPPLE",
                icon = Icons.Default.FitnessCenter,
                accent = Color(0xFFFF7043),
                size = 58.dp,
                testTag = "btn_grapple",
                onClick = { onAction(CombatInput.GRAPPLE) }
            )
            ArcadeCircleButton(
                label = "KICK",
                icon = Icons.Default.SportsKabaddi,
                accent = ChampionshipGold,
                size = 60.dp,
                testTag = "btn_kick",
                onClick = { onAction(CombatInput.KICK) }
            )
            ArcadeCircleButton(
                label = "PUNCH",
                icon = Icons.Default.SportsMma,
                accent = ArenaCrimson,
                size = 66.dp,
                testTag = "btn_punch",
                onClick = { onAction(CombatInput.PUNCH) }
            )
        }

        if (finisherReady) {
            Text(
                text = finisherName.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = ChampionshipGold
            )
        }
    }
}

@Composable
private fun ArcadeCircleButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    size: Dp,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.35f), Color(0xCC12101A))
                )
            )
            .border(2.dp, accent.copy(alpha = 0.9f), CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(if (size >= 62.dp) 22.dp else 18.dp)
            )
            Text(
                text = label.take(5),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun ActionPillButton(
    label: String,
    icon: ImageVector,
    color: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(color.copy(alpha = 0.92f))
            .border(1.5.dp, Color.White, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = ArenaObsidian, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = ArenaObsidian
        )
    }
}
