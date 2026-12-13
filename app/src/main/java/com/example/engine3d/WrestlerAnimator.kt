package com.example.engine3d

import com.example.model.AnimAction
import com.example.model.WrestlerRuntime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class JointAngles(
    var rx: Float = 0f,
    var ry: Float = 0f,
    var rz: Float = 0f
)

data class WrestlerPose(
    var rootOffsetY: Float = 0f,
    var rootPitch: Float = 0f,
    var rootRoll: Float = 0f,
    val spine: JointAngles = JointAngles(),
    val head: JointAngles = JointAngles(),
    var jawOpenDeg: Float = 4f,
    val lShoulder: JointAngles = JointAngles(),
    var lElbowFlex: Float = 25f,
    val rShoulder: JointAngles = JointAngles(),
    var rElbowFlex: Float = 25f,
    val lHip: JointAngles = JointAngles(),
    var lKneeFlex: Float = 12f,
    val rHip: JointAngles = JointAngles(),
    var rKneeFlex: Float = 12f,
    var tailWave: Float = 0f
)

object WrestlerAnimator {

    fun computePose(w: WrestlerRuntime, globalTime: Float): WrestlerPose {
        val pose = WrestlerPose()
        val p = (w.actionTime / w.actionDuration.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
        val breath = sin(globalTime * 3.4f + w.slotId * 1.3f)

        when (w.action) {
            AnimAction.IDLE -> {
                // Athletic wrestling guard stance with subtle breathing & weight shift
                val bob = breath * 0.022f
                pose.rootOffsetY = -0.05f + bob
                pose.spine.rx = 10f + breath * 2f
                pose.spine.ry = -12f
                pose.head.rx = -6f
                pose.head.ry = 10f
                pose.jawOpenDeg = if (w.expression == 1) 24f else 4f
                pose.lShoulder.rx = -52f; pose.lShoulder.rz = -18f; pose.lElbowFlex = 82f
                pose.rShoulder.rx = -58f; pose.rShoulder.rz = 18f; pose.rElbowFlex = 88f
                pose.lHip.rx = -18f; pose.lHip.rz = -10f; pose.lKneeFlex = 24f
                pose.rHip.rx = 14f; pose.rHip.rz = 10f; pose.rKneeFlex = 22f
                pose.tailWave = sin(globalTime * 2.5f) * 14f
            }

            AnimAction.WALK -> {
                val stride = sin(globalTime * 7.5f)
                val cosStride = cos(globalTime * 7.5f)
                pose.rootOffsetY = kotlin.math.abs(cosStride) * 0.03f
                pose.spine.rx = 8f
                pose.spine.ry = stride * 9f
                pose.lShoulder.rx = -stride * 34f - 10f; pose.lShoulder.rz = -14f; pose.lElbowFlex = 42f
                pose.rShoulder.rx = stride * 34f - 10f; pose.rShoulder.rz = 14f; pose.rElbowFlex = 42f
                pose.lHip.rx = stride * 34f; pose.lKneeFlex = kotlin.math.max(0f, -cosStride * 38f) + 10f
                pose.rHip.rx = -stride * 34f; pose.rKneeFlex = kotlin.math.max(0f, cosStride * 38f) + 10f
                pose.tailWave = stride * 20f
            }

            AnimAction.RUN -> {
                val stride = sin(globalTime * 13f)
                val cosStride = cos(globalTime * 13f)
                pose.rootOffsetY = -0.04f + kotlin.math.abs(cosStride) * 0.06f
                pose.spine.rx = 22f
                pose.spine.ry = stride * 16f
                pose.head.rx = -14f
                pose.lShoulder.rx = -stride * 62f; pose.lShoulder.rz = -15f; pose.lElbowFlex = 85f
                pose.rShoulder.rx = stride * 62f; pose.rShoulder.rz = 15f; pose.rElbowFlex = 85f
                pose.lHip.rx = stride * 56f; pose.lKneeFlex = kotlin.math.max(0f, -cosStride * 65f) + 14f
                pose.rHip.rx = -stride * 56f; pose.rKneeFlex = kotlin.math.max(0f, cosStride * 65f) + 14f
                pose.tailWave = stride * 28f
            }

            AnimAction.JUMP -> {
                pose.rootOffsetY = 0.04f
                pose.spine.rx = 16f
                pose.lShoulder.rx = -125f; pose.lShoulder.rz = -35f; pose.lElbowFlex = 30f
                pose.rShoulder.rx = -125f; pose.rShoulder.rz = 35f; pose.rElbowFlex = 30f
                pose.lHip.rx = -48f; pose.lKneeFlex = 72f
                pose.rHip.rx = -36f; pose.rKneeFlex = 60f
                pose.jawOpenDeg = 18f
            }

            AnimAction.PUNCH -> {
                // Explosive right cross / haymaker punch with full torso torque
                val strike = sin(p * PI.toFloat())
                pose.rootOffsetY = -0.06f
                pose.spine.rx = 14f * strike
                pose.spine.ry = 48f * strike
                pose.head.ry = -30f * strike
                pose.jawOpenDeg = 20f * strike
                pose.rShoulder.rx = -92f * strike - 20f * (1f - strike)
                pose.rShoulder.rz = 12f
                pose.rElbowFlex = 8f + 70f * (1f - strike)
                pose.lShoulder.rx = -48f; pose.lShoulder.rz = -24f; pose.lElbowFlex = 95f
                pose.lHip.rx = -22f; pose.lKneeFlex = 28f
                pose.rHip.rx = 22f; pose.rKneeFlex = 20f
            }

            AnimAction.KICK -> {
                // High roundhouse / superkick
                val kickCurve = sin(p * PI.toFloat())
                pose.rootOffsetY = -0.03f
                pose.spine.rx = -18f * kickCurve
                pose.spine.rz = -26f * kickCurve
                pose.spine.ry = -34f * kickCurve
                pose.jawOpenDeg = 22f * kickCurve
                pose.rHip.rx = -98f * kickCurve
                pose.rHip.rz = 32f * kickCurve
                pose.rKneeFlex = 10f + 50f * (1f - kickCurve)
                pose.lHip.rx = 10f; pose.lKneeFlex = 14f
                pose.lShoulder.rx = -45f; pose.lShoulder.rz = -45f * kickCurve; pose.lElbowFlex = 65f
                pose.rShoulder.rx = -35f; pose.rShoulder.rz = 40f * kickCurve; pose.rElbowFlex = 70f
            }

            AnimAction.BLOCK -> {
                // Tight high guard forearms shielding face & chest
                pose.rootOffsetY = -0.10f
                pose.spine.rx = 16f
                pose.head.rx = 12f
                pose.lShoulder.rx = -88f; pose.lShoulder.ry = 26f; pose.lShoulder.rz = -10f; pose.lElbowFlex = 112f
                pose.rShoulder.rx = -88f; pose.rShoulder.ry = -26f; pose.rShoulder.rz = 10f; pose.rElbowFlex = 112f
                pose.lHip.rx = -28f; pose.lKneeFlex = 42f
                pose.rHip.rx = 18f; pose.rKneeFlex = 36f
            }

            AnimAction.DODGE -> {
                val roll = sin(p * PI.toFloat())
                pose.rootOffsetY = -0.12f * roll
                pose.rootRoll = 26f * roll
                pose.spine.rx = 24f * roll
                pose.lShoulder.rx = -40f; pose.lElbowFlex = 75f
                pose.rShoulder.rx = -40f; pose.rElbowFlex = 75f
                pose.lHip.rx = -35f; pose.lKneeFlex = 50f
                pose.rHip.rx = 20f; pose.rKneeFlex = 40f
            }

            AnimAction.GRAPPLE -> {
                val reach = sin(p * PI.toFloat())
                pose.rootOffsetY = -0.07f
                pose.spine.rx = 18f
                pose.jawOpenDeg = 22f
                pose.lShoulder.rx = -86f - 18f * reach; pose.lShoulder.ry = 22f; pose.lShoulder.rz = -26f; pose.lElbowFlex = 45f
                pose.rShoulder.rx = -86f - 18f * reach; pose.rShoulder.ry = -22f; pose.rShoulder.rz = 26f; pose.rElbowFlex = 45f
                pose.lHip.rx = -22f; pose.lKneeFlex = 32f
                pose.rHip.rx = 16f; pose.rKneeFlex = 24f
            }

            AnimAction.SLAM_ATTACK -> {
                // Lifting body slam / spinebuster arc
                val lift = if (p < 0.5f) p * 2f else 1f - (p - 0.5f) * 2f
                pose.rootOffsetY = -0.08f + lift * 0.14f
                pose.spine.rx = -24f * lift + 36f * (if (p > 0.55f) (p - 0.55f) * 2.2f else 0f)
                pose.jawOpenDeg = 30f
                pose.lShoulder.rx = -145f * lift - 40f * (1f - lift); pose.lElbowFlex = 35f
                pose.rShoulder.rx = -145f * lift - 40f * (1f - lift); pose.rElbowFlex = 35f
                pose.lHip.rx = -28f; pose.lKneeFlex = 40f
                pose.rHip.rx = 22f; pose.rKneeFlex = 34f
            }

            AnimAction.FINISHER_ATTACK -> {
                // Signature airborne powerbomb / crown splash / tornado finisher!
                val arc = sin(p * PI.toFloat())
                pose.rootOffsetY = arc * 0.85f - 0.08f
                pose.rootPitch = if (p < 0.7f) -18f * arc else 55f * ((p - 0.7f) / 0.3f)
                pose.spine.rx = 26f * arc
                pose.jawOpenDeg = 34f
                pose.lShoulder.rx = -155f * arc; pose.lShoulder.rz = -40f * arc; pose.lElbowFlex = 24f
                pose.rShoulder.rx = -155f * arc; pose.rShoulder.rz = 40f * arc; pose.rElbowFlex = 24f
                pose.lHip.rx = -48f * arc; pose.lKneeFlex = 58f * arc
                pose.rHip.rx = -48f * arc; pose.rKneeFlex = 58f * arc
            }

            AnimAction.HIT_STUN -> {
                val recoil = sin(p * PI.toFloat())
                pose.spine.rx = -28f * recoil
                pose.head.rx = -26f * recoil
                pose.jawOpenDeg = 28f * recoil
                pose.lShoulder.rx = -25f; pose.lShoulder.rz = -44f * recoil; pose.lElbowFlex = 35f
                pose.rShoulder.rx = -25f; pose.rShoulder.rz = 44f * recoil; pose.rElbowFlex = 35f
            }

            AnimAction.KNOCKDOWN, AnimAction.PINNED -> {
                // Flat on mat
                pose.rootOffsetY = -0.82f
                pose.rootPitch = -88f
                pose.spine.rx = 6f
                pose.lShoulder.rx = -10f; pose.lShoulder.rz = -52f; pose.lElbowFlex = 18f
                pose.rShoulder.rx = -10f; pose.rShoulder.rz = 52f; pose.rElbowFlex = 18f
                pose.lHip.rx = -8f; pose.lHip.rz = -12f; pose.lKneeFlex = 15f
                pose.rHip.rx = -8f; pose.rHip.rz = 12f; pose.rKneeFlex = 15f
                pose.jawOpenDeg = 12f
            }

            AnimAction.PIN_HOLD -> {
                pose.rootOffsetY = -0.58f
                pose.rootPitch = 62f
                pose.spine.rx = 22f
                pose.lShoulder.rx = -65f; pose.lElbowFlex = 55f
                pose.rShoulder.rx = -65f; pose.rElbowFlex = 55f
                pose.lHip.rx = -40f; pose.lKneeFlex = 75f
                pose.rHip.rx = -32f; pose.rKneeFlex = 70f
            }

            AnimAction.ENTRANCE_WALK -> {
                // Confident superstar swagger down the entrance ramp
                val stride = sin(globalTime * 4.8f)
                pose.rootOffsetY = kotlin.math.abs(cos(globalTime * 4.8f)) * 0.025f
                pose.spine.rx = -6f
                pose.spine.ry = stride * 10f
                pose.head.ry = sin(globalTime * 1.5f) * 20f
                pose.jawOpenDeg = if (w.profile.isChampionLegend) 14f else 6f
                pose.lShoulder.rx = -stride * 26f; pose.lShoulder.rz = -26f; pose.lElbowFlex = 28f
                pose.rShoulder.rx = stride * 26f; pose.rShoulder.rz = 26f; pose.rElbowFlex = 28f
                pose.lHip.rx = stride * 26f; pose.lKneeFlex = 14f
                pose.rHip.rx = -stride * 26f; pose.rKneeFlex = 14f
                pose.tailWave = stride * 18f
            }

            AnimAction.ENTRANCE_POSE -> {
                // Iconic double-bicep flex / roar / Sharukh Bhai royal arms-open stadium salute!
                val pulse = sin(globalTime * 4.0f) * 6f
                if (w.profile.isChampionLegend) {
                    // Sharukh Bhai signature open-arms royal champion salute!
                    pose.rootOffsetY = 0.02f
                    pose.spine.rx = -12f
                    pose.head.rx = -16f
                    pose.jawOpenDeg = 28f
                    pose.lShoulder.rx = -95f; pose.lShoulder.rz = -75f - pulse; pose.lElbowFlex = 18f
                    pose.rShoulder.rx = -95f; pose.rShoulder.rz = 75f + pulse; pose.rElbowFlex = 18f
                } else {
                    pose.rootOffsetY = -0.04f
                    pose.spine.rx = -10f
                    pose.head.rx = -12f
                    pose.jawOpenDeg = 26f
                    pose.lShoulder.rx = -96f; pose.lShoulder.rz = -66f; pose.lElbowFlex = 104f + pulse
                    pose.rShoulder.rx = -96f; pose.rShoulder.rz = 66f; pose.rElbowFlex = 104f + pulse
                }
                pose.lHip.rz = -14f; pose.lKneeFlex = 18f
                pose.rHip.rz = 14f; pose.rKneeFlex = 18f
            }

            AnimAction.VICTORY_CELEBRATE -> {
                val pump = sin(globalTime * 5.2f)
                pose.rootOffsetY = kotlin.math.max(0f, pump) * 0.08f
                pose.spine.rx = -8f
                pose.head.rx = -14f
                pose.jawOpenDeg = 28f
                pose.lShoulder.rx = -150f + pump * 12f; pose.lShoulder.rz = -30f; pose.lElbowFlex = 20f
                pose.rShoulder.rx = -150f - pump * 12f; pose.rShoulder.rz = 30f; pose.rElbowFlex = 20f
                pose.lHip.rz = -10f; pose.lKneeFlex = 12f
                pose.rHip.rz = 10f; pose.rKneeFlex = 12f
            }

            AnimAction.TAG_APRON -> {
                pose.rootOffsetY = -0.02f
                pose.spine.rx = 6f
                pose.lShoulder.rx = -70f; pose.lElbowFlex = 55f
                pose.rShoulder.rx = -110f + sin(globalTime * 5f) * 18f; pose.rElbowFlex = 25f
                pose.lHip.rx = -10f; pose.lKneeFlex = 16f
                pose.rHip.rx = 10f; pose.rKneeFlex = 16f
            }
        }
        return pose
    }
}
