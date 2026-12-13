package com.example.engine3d

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.model.AnimAction
import com.example.model.GraphicsQuality
import com.example.model.MatchHudSnapshot
import com.example.model.MatchPhase
import com.example.model.WrestlerProfile
import com.example.model.WrestlerRuntime
import com.example.model.WrestlerSpecies
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private data class PyroParticle(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var r: Float = 1f,
    var g: Float = 0.8f,
    var b: Float = 0.2f,
    var size: Float = 24f,
    var life: Float = 0f,
    var maxLife: Float = 1f,
    var gravity: Float = -6f
)

class ArenaRenderer(
    private val stateProvider: () -> MatchHudSnapshot,
    private val qualityProvider: () -> GraphicsQuality
) : GLSurfaceView.Renderer {

    private var mainProgram = 0
    private var crowdProgram = 0
    private var particleProgram = 0
    private var beamProgram = 0

    // Reusable GPU meshes
    private lateinit var boxMesh: GpuMesh
    private lateinit var sphereMesh: GpuMesh
    private lateinit var torsoMesh: GpuMesh
    private lateinit var upperArmMesh: GpuMesh
    private lateinit var forearmMesh: GpuMesh
    private lateinit var thighMesh: GpuMesh
    private lateinit var calfMesh: GpuMesh
    private lateinit var cylinderMesh: GpuMesh
    private lateinit var coneMesh: GpuMesh
    private lateinit var beamConeMesh: GpuMesh

    // Instanced Crowd VAOs
    private var crowdPlainVao = 0
    private var crowdPlainIndexCount = 0
    private var crowdPlainInstances = 0
    private var crowdBannerVao = 0
    private var crowdBannerIndexCount = 0
    private var crowdBannerInstances = 0

    // Dynamic Particle Buffer
    private val maxParticles = 560
    private val particles = Array(maxParticles) { PyroParticle() }
    private var particleCursor = 0
    private val particleData = FloatArray(maxParticles * 8) // x,y,z, r,g,b,a, size
    private var particleVao = 0
    private var particleVbo = 0
    private lateinit var particleBuffer: FloatBuffer

    // Matrices & Temp buffers
    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val viewProjMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val normalMatrix = FloatArray(9)
    private val scratchMat = FloatArray(16)
    private val scratchMat2 = FloatArray(16)

    // Camera state
    @Volatile
    var cameraYawOffset = 0f
    @Volatile
    var cameraPitchOffset = 0f
    @Volatile
    var cameraZoomOffset = 0f

    private var camX = 0f
    private var camY = 5.5f
    private var camZ = 10.5f
    private var lookX = 0f
    private var lookY = 2.0f
    private var lookZ = 0f

    private var viewportWidth = 1280
    private var viewportHeight = 720
    private var lastFrameNanos = System.nanoTime()
    private var elapsedTime = 0f
    private var pyroAccumulator = 0f
    private var smokeAccumulator = 0f
    private var lastImpactPulse = 0f

    // Cached uniform locations (main program)
    private var uMVP = 0
    private var uModel = 0
    private var uNormalMatrix = 0
    private var uCameraPos = 0
    private var uPrimaryColor = 0
    private var uSecondaryColor = 0
    private var uRoughness = 0
    private var uMetallic = 0
    private var uPatternType = 0
    private var uTime = 0
    private var uEmissive = 0
    private var uSpot1Pos = 0
    private var uSpot1Color = 0
    private var uSpot2Pos = 0
    private var uSpot2Color = 0
    private var uCrowdHype = 0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.03f, 0.025f, 0.055f, 1.0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        mainProgram = ArenaShaders.compileProgram(ArenaShaders.MAIN_VERTEX_SHADER, ArenaShaders.MAIN_FRAGMENT_SHADER)
        crowdProgram = ArenaShaders.compileProgram(ArenaShaders.CROWD_VERTEX_SHADER, ArenaShaders.CROWD_FRAGMENT_SHADER)
        particleProgram = ArenaShaders.compileProgram(ArenaShaders.PARTICLE_VERTEX_SHADER, ArenaShaders.PARTICLE_FRAGMENT_SHADER)
        beamProgram = ArenaShaders.compileProgram(ArenaShaders.BEAM_VERTEX_SHADER, ArenaShaders.BEAM_FRAGMENT_SHADER)

        cacheMainUniforms()

        boxMesh = MeshBuilder.createBox(1f, 1f, 1f)
        sphereMesh = MeshBuilder.createSphere(18, 22, 1f, 1f, 1f)
        torsoMesh = MeshBuilder.createMuscularTorso()
        upperArmMesh = MeshBuilder.createMuscularLimb(0.095f, 0.125f, 0.082f, 0.34f, 0.45f)
        forearmMesh = MeshBuilder.createMuscularLimb(0.082f, 0.092f, 0.060f, 0.32f, 0.30f)
        thighMesh = MeshBuilder.createMuscularLimb(0.145f, 0.165f, 0.105f, 0.44f, 0.42f)
        calfMesh = MeshBuilder.createMuscularLimb(0.102f, 0.118f, 0.072f, 0.42f, 0.32f)
        cylinderMesh = MeshBuilder.createCylinder(1f, 1f, 1f, 16)
        coneMesh = MeshBuilder.createCone(1f, 1f, 14)
        beamConeMesh = MeshBuilder.createCone(1f, 1f, 18)

        setupInstancedCrowd()
        setupParticleBuffer()
        lastFrameNanos = System.nanoTime()
    }

    private fun cacheMainUniforms() {
        uMVP = GLES30.glGetUniformLocation(mainProgram, "uMVP")
        uModel = GLES30.glGetUniformLocation(mainProgram, "uModel")
        uNormalMatrix = GLES30.glGetUniformLocation(mainProgram, "uNormalMatrix")
        uCameraPos = GLES30.glGetUniformLocation(mainProgram, "uCameraPos")
        uPrimaryColor = GLES30.glGetUniformLocation(mainProgram, "uPrimaryColor")
        uSecondaryColor = GLES30.glGetUniformLocation(mainProgram, "uSecondaryColor")
        uRoughness = GLES30.glGetUniformLocation(mainProgram, "uRoughness")
        uMetallic = GLES30.glGetUniformLocation(mainProgram, "uMetallic")
        uPatternType = GLES30.glGetUniformLocation(mainProgram, "uPatternType")
        uTime = GLES30.glGetUniformLocation(mainProgram, "uTime")
        uEmissive = GLES30.glGetUniformLocation(mainProgram, "uEmissive")
        uSpot1Pos = GLES30.glGetUniformLocation(mainProgram, "uSpot1Pos")
        uSpot1Color = GLES30.glGetUniformLocation(mainProgram, "uSpot1Color")
        uSpot2Pos = GLES30.glGetUniformLocation(mainProgram, "uSpot2Pos")
        uSpot2Color = GLES30.glGetUniformLocation(mainProgram, "uSpot2Color")
        uCrowdHype = GLES30.glGetUniformLocation(mainProgram, "uCrowdHype")
    }

    private fun setupInstancedCrowd() {
        val totalSpecs = 2400
        val plainList = ArrayList<Float>()
        val bannerList = ArrayList<Float>()
        val rng = Random(2026)

        // Generate 4 stadium tiers wrapping around the arena (leaving ramp aisle -Z clear)
        for (i in 0 until totalSpecs) {
            val tier = i % 4
            val radius = 8.4f + tier * 2.5f + rng.nextFloat() * 1.1f
            val angle = (i.toFloat() / totalSpecs) * 2f * PI.toFloat() + rng.nextFloat() * 0.04f
            val x = cos(angle) * radius * 1.15f
            val z = sin(angle) * radius
            // Leave entrance ramp corridor open on -Z side
            if (z < -5.2f && kotlin.math.abs(x) < 3.6f) continue

            val y = 0.25f + tier * 1.35f
            val yaw = atan2(-x, -z)
            val hue = rng.nextFloat()
            val phase = rng.nextFloat() * 6.28f
            val hasBanner = if (rng.nextFloat() < 0.22f) 1f else 0f
            val scale = 0.88f + rng.nextFloat() * 0.22f

            val target = if (hasBanner > 0.5f) bannerList else plainList
            target.add(x); target.add(y); target.add(z); target.add(yaw)
            target.add(hue); target.add(phase); target.add(hasBanner); target.add(scale)
        }

        val plainRes = buildCrowdVao(withBanner = false, instanceFloats = plainList.toFloatArray())
        crowdPlainVao = plainRes.first
        crowdPlainIndexCount = plainRes.second
        crowdPlainInstances = plainList.size / 8

        val bannerRes = buildCrowdVao(withBanner = true, instanceFloats = bannerList.toFloatArray())
        crowdBannerVao = bannerRes.first
        crowdBannerIndexCount = bannerRes.second
        crowdBannerInstances = bannerList.size / 8
    }

    private fun buildCrowdVao(withBanner: Boolean, instanceFloats: FloatArray): Pair<Int, Int> {
        val (verts, inds) = MeshBuilder.createCrowdSpectatorGeometry(withBanner)
        val vaos = IntArray(1)
        val bufs = IntArray(3)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(3, bufs, 0)

        val vBuf = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(verts); position(0)
        }
        val iBuf = ByteBuffer.allocateDirect(inds.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply {
            put(inds); position(0)
        }
        val instBuf = ByteBuffer.allocateDirect(instanceFloats.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(instanceFloats); position(0)
        }

        GLES30.glBindVertexArray(vaos[0])

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bufs[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, vBuf, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 6 * 4, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 6 * 4, 3 * 4)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, bufs[1])
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, inds.size * 2, iBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bufs[2])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, instanceFloats.size * 4, instBuf, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 4, GLES30.GL_FLOAT, false, 8 * 4, 0)
        GLES30.glVertexAttribDivisor(2, 1)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 4, GLES30.GL_FLOAT, false, 8 * 4, 4 * 4)
        GLES30.glVertexAttribDivisor(3, 1)

        GLES30.glBindVertexArray(0)
        return vaos[0] to inds.size
    }

    private fun setupParticleBuffer() {
        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        particleVao = vaos[0]
        particleVbo = vbos[0]

        particleBuffer = ByteBuffer.allocateDirect(particleData.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()

        GLES30.glBindVertexArray(particleVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, particleData.size * 4, null, GLES30.GL_DYNAMIC_DRAW)

        val stride = 8 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, stride, 7 * 4)

        GLES30.glBindVertexArray(0)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 48f, aspect, 0.3f, 120f)
    }

    fun triggerImpactBurst(x: Float, y: Float, z: Float, isFinisher: Boolean) {
        lastImpactPulse = if (isFinisher) 1.0f else 0.45f
        val count = if (isFinisher) 46 else 18
        for (i in 0 until count) {
            spawnParticle(
                x = x + (Random.nextFloat() - 0.5f) * 0.4f,
                y = y + (Random.nextFloat() - 0.3f) * 0.4f,
                z = z + (Random.nextFloat() - 0.5f) * 0.4f,
                vx = (Random.nextFloat() - 0.5f) * (if (isFinisher) 8f else 4.5f),
                vy = 1.8f + Random.nextFloat() * (if (isFinisher) 6f else 3f),
                vz = (Random.nextFloat() - 0.5f) * (if (isFinisher) 8f else 4.5f),
                r = 1.0f,
                g = if (isFinisher) 0.78f else 0.92f,
                b = if (isFinisher) 0.15f else 0.45f,
                size = if (isFinisher) 48f else 28f,
                maxLife = if (isFinisher) 0.95f else 0.45f,
                gravity = -8f
            )
        }
    }

    private fun spawnParticle(
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        r: Float, g: Float, b: Float,
        size: Float, maxLife: Float, gravity: Float
    ) {
        val p = particles[particleCursor]
        particleCursor = (particleCursor + 1) % maxParticles
        p.x = x; p.y = y; p.z = z
        p.vx = vx; p.vy = vy; p.vz = vz
        p.r = r; p.g = g; p.b = b
        p.size = size; p.life = maxLife; p.maxLife = maxLife; p.gravity = gravity
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now
        elapsedTime += dt
        lastImpactPulse = (lastImpactPulse - dt * 2.4f).coerceAtLeast(0f)

        val state = stateProvider()
        val quality = qualityProvider()

        updateCamera(state, dt)
        updateParticles(state, quality, dt)

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(viewProjMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // 1. Draw Stadium, Ring, Ramp, TitanTron, Announcer Desk
        GLES30.glUseProgram(mainProgram)
        setFrameUniforms(state)
        drawStadiumEnvironment(state)

        // 2. Draw Referee inside the ring
        drawReferee(state)

        // 3. Draw all active Animal Wrestlers with full muscular anatomy & animal heads
        for (w in state.allWrestlers) {
            if (!w.isEliminated) {
                drawWrestler(w, state)
            }
        }

        // 4. Draw Thousands of Cheering Crowd Spectators (Instanced)
        drawCrowd(state, quality)

        // 5. Draw Additive Spotlight Beams & Pyro Fireworks/Smoke
        drawSpotBeams(state)
        drawParticles()
    }

    private fun updateCamera(state: MatchHudSnapshot, dt: Float) {
        var targetCamX = 0f
        var targetCamY = 5.2f
        var targetCamZ = 9.2f
        var targetLookX = 0f
        var targetLookY = 2.0f
        var targetLookZ = 0f

        when (state.phase) {
            MatchPhase.ENTRANCE -> {
                val activeEntrant = state.allWrestlers.firstOrNull {
                    it.action == AnimAction.ENTRANCE_WALK || it.action == AnimAction.ENTRANCE_POSE
                } ?: state.playerWrestler
                if (activeEntrant != null) {
                    val isPose = activeEntrant.action == AnimAction.ENTRANCE_POSE
                    val isLegend = activeEntrant.profile.isChampionLegend
                    val sweep = if (isPose) sin(elapsedTime * 0.9f) * 2.2f else sin(elapsedTime * 0.55f) * 2.8f
                    targetCamX = activeEntrant.x + sweep + (if (isLegend) 1.4f else 0f)
                    targetCamY = activeEntrant.y + (if (isPose) 2.2f else 2.7f)
                    targetCamZ = activeEntrant.z + (if (isPose) 4.2f else 5.2f)
                    targetLookX = activeEntrant.x
                    targetLookY = activeEntrant.y + 1.45f
                    targetLookZ = activeEntrant.z - 0.5f
                }
            }

            MatchPhase.FIGHTING, MatchPhase.PIN_ATTEMPT -> {
                val activeRing = state.allWrestlers.filter { !it.isOnApron && !it.isEliminated }
                if (activeRing.isNotEmpty()) {
                    var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
                    var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
                    var avgX = 0f; var avgZ = 0f
                    for (w in activeRing) {
                        minX = min(minX, w.x); maxX = max(maxX, w.x)
                        minZ = min(minZ, w.z); maxZ = max(maxZ, w.z)
                        avgX += w.x; avgZ += w.z
                    }
                    avgX /= activeRing.size; avgZ /= activeRing.size
                    val spread = max(maxX - minX, maxZ - minZ).coerceAtLeast(2.6f)
                    val dist = (6.8f + spread * 0.72f + cameraZoomOffset).coerceIn(4.5f, 14f)
                    val yaw = cameraYawOffset
                    val pitch = (0.36f + cameraPitchOffset).coerceIn(0.12f, 0.85f)
                    targetLookX = avgX
                    targetLookY = 1.9f
                    targetLookZ = avgZ
                    targetCamX = avgX + sin(yaw) * cos(pitch) * dist
                    targetCamY = 2.0f + sin(pitch) * dist
                    targetCamZ = avgZ + cos(yaw) * cos(pitch) * dist
                }
            }

            MatchPhase.VICTORY -> {
                val winner = state.allWrestlers.firstOrNull { it.team == state.winnerTeam && !it.isEliminated }
                    ?: state.playerWrestler
                if (winner != null) {
                    val angle = elapsedTime * 0.65f + cameraYawOffset
                    targetLookX = winner.x
                    targetLookY = winner.y + 1.45f
                    targetLookZ = winner.z
                    targetCamX = winner.x + sin(angle) * 3.8f
                    targetCamY = winner.y + 2.3f
                    targetCamZ = winner.z + cos(angle) * 3.8f
                }
            }
        }

        // Camera impact shake
        val shake = lastImpactPulse * 0.14f
        val sx = if (shake > 0.01f) (Random.nextFloat() - 0.5f) * shake else 0f
        val sy = if (shake > 0.01f) (Random.nextFloat() - 0.5f) * shake else 0f

        val smooth = (dt * 6.5f).coerceIn(0.05f, 1f)
        camX = Math3D.lerp(camX, targetCamX, smooth) + sx
        camY = Math3D.lerp(camY, targetCamY, smooth) + sy
        camZ = Math3D.lerp(camZ, targetCamZ, smooth)
        lookX = Math3D.lerp(lookX, targetLookX, smooth)
        lookY = Math3D.lerp(lookY, targetLookY, smooth)
        lookZ = Math3D.lerp(lookZ, targetLookZ, smooth)
    }

    private fun updateParticles(state: MatchHudSnapshot, quality: GraphicsQuality, dt: Float) {
        val mult = quality.particleMultiplier
        // Entrance & Victory pyro + smoke
        if (state.phase == MatchPhase.ENTRANCE || state.phase == MatchPhase.VICTORY) {
            val isSharukh = state.entranceWrestler?.isChampionLegend == true ||
                (state.phase == MatchPhase.VICTORY && state.playerWrestler?.profile?.isChampionLegend == true)

            pyroAccumulator += dt * (if (isSharukh) 36f else 22f) * mult
            while (pyroAccumulator >= 1f) {
                pyroAccumulator -= 1f
                val side = if (Random.nextBoolean()) 1f else -1f
                val baseX = if (state.phase == MatchPhase.ENTRANCE) side * 2.2f else side * 3.4f
                val baseZ = if (state.phase == MatchPhase.ENTRANCE) -15.5f else -3.4f
                val baseY = if (state.phase == MatchPhase.ENTRANCE) 1.55f else 2.65f
                val goldBias = isSharukh || Random.nextFloat() < 0.55f
                spawnParticle(
                    x = baseX + (Random.nextFloat() - 0.5f) * 0.35f,
                    y = baseY,
                    z = baseZ + (Random.nextFloat() - 0.5f) * 0.35f,
                    vx = side * (0.4f + Random.nextFloat() * 1.8f),
                    vy = 5.5f + Random.nextFloat() * 4.5f,
                    vz = (Random.nextFloat() - 0.5f) * 2.2f,
                    r = if (goldBias) 1.0f else 0.95f,
                    g = if (goldBias) (0.65f + Random.nextFloat() * 0.3f) else 0.25f,
                    b = if (goldBias) 0.15f else (0.3f + Random.nextFloat() * 0.6f),
                    size = if (isSharukh) 42f else 32f,
                    maxLife = 1.25f,
                    gravity = -4.8f
                )
            }

            smokeAccumulator += dt * 16f * mult
            while (smokeAccumulator >= 1f) {
                smokeAccumulator -= 1f
                spawnParticle(
                    x = (Random.nextFloat() - 0.5f) * 3.6f,
                    y = 1.3f,
                    z = -14f + Random.nextFloat() * 8f,
                    vx = (Random.nextFloat() - 0.5f) * 0.6f,
                    vy = 0.7f + Random.nextFloat() * 0.7f,
                    vz = (Random.nextFloat() - 0.5f) * 0.6f,
                    r = 0.72f, g = 0.74f, b = 0.85f,
                    size = 95f,
                    maxLife = 2.1f,
                    gravity = 0.15f
                )
            }
        }

        for (p in particles) {
            if (p.life > 0f) {
                p.life -= dt
                p.vy += p.gravity * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
            }
        }
    }

    private fun setFrameUniforms(state: MatchHudSnapshot) {
        GLES30.glUniform3f(uCameraPos, camX, camY, camZ)
        GLES30.glUniform1f(uTime, elapsedTime)
        GLES30.glUniform1f(uCrowdHype, state.crowdHype)

        val sweep1 = sin(elapsedTime * 1.1f) * 4.5f
        val sweep2 = cos(elapsedTime * 0.9f) * 4.5f
        val entrantColor = state.entranceWrestler?.let { Math3D.hexToRgb(it.costumeAccent) }
        val c1 = if (state.phase == MatchPhase.ENTRANCE && entrantColor != null) entrantColor else floatArrayOf(1.0f, 0.78f, 0.28f)
        val c2 = if (state.phase == MatchPhase.ENTRANCE) floatArrayOf(0.95f, 0.22f, 0.28f) else floatArrayOf(0.28f, 0.65f, 1.0f)

        GLES30.glUniform3f(uSpot1Pos, sweep1, 9.5f, -2.5f)
        GLES30.glUniform3f(uSpot1Color, c1[0], c1[1], c1[2])
        GLES30.glUniform3f(uSpot2Pos, sweep2, 9.5f, 2.5f)
        GLES30.glUniform3f(uSpot2Color, c2[0], c2[1], c2[2])
    }

    private fun drawMesh(
        mesh: GpuMesh,
        primaryR: Float, primaryG: Float, primaryB: Float,
        secR: Float = primaryR, secG: Float = primaryG, secB: Float = primaryB,
        roughness: Float = 0.55f,
        metallic: Float = 0.1f,
        patternType: Int = 0,
        emissive: Float = 0f
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, viewProjMatrix, 0, modelMatrix, 0)
        // Normal matrix = upper 3x3 inverse transpose (or upper 3x3 for uniform/near-uniform, compute proper inverse-transpose)
        Matrix.invertM(scratchMat, 0, modelMatrix, 0)
        Matrix.transposeM(scratchMat2, 0, scratchMat, 0)
        normalMatrix[0] = scratchMat2[0]; normalMatrix[1] = scratchMat2[1]; normalMatrix[2] = scratchMat2[2]
        normalMatrix[3] = scratchMat2[4]; normalMatrix[4] = scratchMat2[5]; normalMatrix[5] = scratchMat2[6]
        normalMatrix[6] = scratchMat2[8]; normalMatrix[7] = scratchMat2[9]; normalMatrix[8] = scratchMat2[10]

        GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix3fv(uNormalMatrix, 1, false, normalMatrix, 0)
        GLES30.glUniform3f(uPrimaryColor, primaryR, primaryG, primaryB)
        GLES30.glUniform3f(uSecondaryColor, secR, secG, secB)
        GLES30.glUniform1f(uRoughness, roughness)
        GLES30.glUniform1f(uMetallic, metallic)
        GLES30.glUniform1i(uPatternType, patternType)
        GLES30.glUniform1f(uEmissive, emissive)
        mesh.draw()
    }

    private fun drawStadiumEnvironment(state: MatchHudSnapshot) {
        // Stadium floor
        Math3D.setIdentity(modelMatrix)
        Math3D.translate(modelMatrix, 0f, -0.15f, 0f)
        Math3D.scale(modelMatrix, 68f, 0.3f, 68f)
        drawMesh(boxMesh, 0.08f, 0.08f, 0.11f, roughness = 0.7f)

        // Ring Apron / Base
        Math3D.setIdentity(modelMatrix)
        Math3D.translate(modelMatrix, 0f, 0.42f, 0f)
        Math3D.scale(modelMatrix, 7.1f, 0.84f, 7.1f)
        drawMesh(boxMesh, 0.11f, 0.09f, 0.14f, roughness = 0.5f)

        // Ring Canvas Mat (top at y = 0.90f)
        Math3D.setIdentity(modelMatrix)
        Math3D.translate(modelMatrix, 0f, 0.87f, 0f)
        Math3D.scale(modelMatrix, 6.8f, 0.06f, 6.8f)
        drawMesh(boxMesh, 0.16f, 0.22f, 0.34f, 0.88f, 0.18f, 0.20f, roughness = 0.65f, patternType = 6)

        // Ring Skirt LED trim
        for (side in 0..3) {
            Math3D.setIdentity(modelMatrix)
            Math3D.rotateY(modelMatrix, side * 90f)
            Math3D.translate(modelMatrix, 0f, 0.68f, 3.58f)
            Math3D.scale(modelMatrix, 6.9f, 0.14f, 0.08f)
            drawMesh(boxMesh, 0.88f, 0.14f, 0.16f, 1.0f, 0.78f, 0.18f, patternType = 8, emissive = 0.6f)
        }

        // 4 Corner Steel Ring Posts + Turnbuckles
        val corner = 3.45f
        val postPositions = arrayOf(
            floatArrayOf(-corner, -corner),
            floatArrayOf(corner, -corner),
            floatArrayOf(corner, corner),
            floatArrayOf(-corner, corner)
        )
        for ((idx, pos) in postPositions.withIndex()) {
            Math3D.setIdentity(modelMatrix)
            Math3D.translate(modelMatrix, pos[0], 1.55f, pos[1])
            Math3D.scale(modelMatrix, 0.11f, 2.3f, 0.11f)
            drawMesh(cylinderMesh, 0.78f, 0.80f, 0.86f, roughness = 0.22f, metallic = 0.85f)

            // Turnbuckle pads (3 heights)
            for (h in arrayOf(1.38f, 1.84f, 2.30f)) {
                Math3D.setIdentity(modelMatrix)
                Math3D.translate(modelMatrix, pos[0] * 0.94f, h, pos[1] * 0.94f)
                Math3D.scale(modelMatrix, 0.18f, 0.14f, 0.18f)
                val isRed = idx % 2 == 0
                drawMesh(boxMesh, if (isRed) 0.85f else 0.12f, 0.14f, if (isRed) 0.14f else 0.75f, roughness = 0.45f)
            }
        }

        // 12 Ring Ropes (Red, White, Gold Championship trim)
        val ropeHeights = floatArrayOf(1.38f, 1.84f, 2.30f)
        val ropeColors = arrayOf(
            floatArrayOf(0.88f, 0.15f, 0.16f),
            floatArrayOf(0.95f, 0.95f, 0.96f),
            floatArrayOf(0.98f, 0.78f, 0.20f)
        )
        for ((rIdx, h) in ropeHeights.withIndex()) {
            val col = ropeColors[rIdx]
            for (side in 0..3) {
                Math3D.setIdentity(modelMatrix)
                Math3D.rotateY(modelMatrix, side * 90f)
                Math3D.translate(modelMatrix, 0f, h, corner)
                Math3D.rotateZ(modelMatrix, 90f)
                Math3D.scale(modelMatrix, 0.032f, corner * 2f, 0.032f)
                drawMesh(cylinderMesh, col[0], col[1], col[2], roughness = 0.4f)
            }
        }

        // Corner Steel Steps
        Math3D.setIdentity(modelMatrix)
        Math3D.translate(modelMatrix, -3.95f, 0.30f, 3.1f)
        Math3D.scale(modelMatrix, 0.75f, 0.6f, 0.95f)
        drawMesh(boxMesh, 0.60f, 0.63f, 0.68f, roughness = 0.3f, metallic = 0.8f)

        // Entrance Ramp & Championship Stage
        Math3D.setIdentity(modelMatrix)
        Math3D.translate(modelMatrix, 0f, 0.90f, -10.8f)
        Math3D.rotateX(modelMatrix, -4.5f)
        Math3D.scale(modelMatrix, 3.4f, 0.25f, 14.8f)
        drawMesh(boxMesh, 0.14f, 0.14f, 0.19f, 0.98f, 0.76f, 0.20f, roughness = 0.25f, patternType = 8)

        // Stage Platform
        Math3D.setIdentity(modelMatrix)
        Math3D.translate(modelMatrix, 0f, 0.85f, -18.5f)
        Math3D.scale(modelMatrix, 13.0f, 1.7f, 4.4f)
        drawMesh(boxMesh, 0.10f, 0.09f, 0.14f, roughness = 0.4f)

        // Giant LED TitanTron Screen
        val ledP = state.entranceWrestler?.let { Math3D.hexToRgb(it.costumePrimary) } ?: floatArrayOf(0.75f, 0.12f, 0.15f)
        val ledS = state.entranceWrestler?.let { Math3D.hexToRgb(it.costumeAccent) } ?: floatArrayOf(1.0f, 0.80f, 0.22f)
        Math3D.setIdentity(modelMatrix)
        Math3D.translate(modelMatrix, 0f, 5.1f, -19.8f)
        Math3D.scale(modelMatrix, 12.6f, 5.8f, 0.35f)
        drawMesh(boxMesh, ledP[0], ledP[1], ledP[2], ledS[0], ledS[1], ledS[2], patternType = 7, emissive = 1.1f)

        // TitanTron Gold Frame Pillars
        for (px in arrayOf(-6.45f, 6.45f)) {
            Math3D.setIdentity(modelMatrix)
            Math3D.translate(modelMatrix, px, 4.8f, -19.7f)
            Math3D.scale(modelMatrix, 0.45f, 6.4f, 0.55f)
            drawMesh(boxMesh, 0.90f, 0.72f, 0.22f, roughness = 0.25f, metallic = 0.85f)
        }

        // Overhead Stadium Lighting Rig
        for (side in arrayOf(-4.5f, 4.5f)) {
            Math3D.setIdentity(modelMatrix)
            Math3D.translate(modelMatrix, side, 9.5f, 0f)
            Math3D.scale(modelMatrix, 0.28f, 0.28f, 11.0f)
            drawMesh(boxMesh, 0.28f, 0.30f, 0.34f, metallic = 0.8f)
        }

        // Ringside Announcer Desk + Commentators
        Math3D.setIdentity(modelMatrix)
        Math3D.translate(modelMatrix, -1.6f, 0.50f, 5.4f)
        Math3D.scale(modelMatrix, 2.6f, 1.0f, 0.95f)
        drawMesh(boxMesh, 0.16f, 0.14f, 0.20f, roughness = 0.35f)
        // Two ringside announcers seated behind desk
        for (ax in arrayOf(-2.15f, -1.05f)) {
            Math3D.setIdentity(modelMatrix)
            Math3D.translate(modelMatrix, ax, 0.95f, 6.0f)
            Math3D.scale(modelMatrix, 0.42f, 0.55f, 0.26f)
            drawMesh(boxMesh, 0.14f, 0.16f, 0.24f)
            Math3D.setIdentity(modelMatrix)
            Math3D.translate(modelMatrix, ax, 1.40f, 6.0f)
            Math3D.scale(modelMatrix, 0.16f, 0.18f, 0.16f)
            drawMesh(sphereMesh, 0.78f, 0.58f, 0.46f)
        }

        // Tiered Stadium Bleachers behind crowd
        for (tier in 0..3) {
            Math3D.setIdentity(modelMatrix)
            Math3D.translate(modelMatrix, 0f, -0.3f + tier * 1.35f, 0f)
            Math3D.scale(modelMatrix, 22f + tier * 5.2f, 0.4f, 20f + tier * 5.0f)
            // Only draw perimeter ring illusion via corner/side stands
        }
        // Stadium dark bowl walls
        for (side in 0..3) {
            if (side == 2) continue // Leave behind-stage clear
            Math3D.setIdentity(modelMatrix)
            Math3D.rotateY(modelMatrix, side * 90f)
            Math3D.translate(modelMatrix, 0f, 3.2f, 17.5f)
            Math3D.scale(modelMatrix, 38f, 8.5f, 1.2f)
            drawMesh(boxMesh, 0.06f, 0.055f, 0.09f, roughness = 0.8f)
        }
    }

    private fun drawReferee(state: MatchHudSnapshot) {
        if (state.phase == MatchPhase.ENTRANCE) return
        val target = state.opponentWrestler ?: state.playerWrestler
        val refX = if (state.phase == MatchPhase.PIN_ATTEMPT && target != null) target.x + 0.85f else -2.1f
        val refZ = if (state.phase == MatchPhase.PIN_ATTEMPT && target != null) target.z + 0.4f else -2.0f
        val refYaw = if (target != null) atan2(target.x - refX, target.z - refZ) * 57.3f else 25f
        val isCounting = state.phase == MatchPhase.PIN_ATTEMPT

        val rootY = 0.90f
        val dropY = if (isCounting) -0.45f else 0f
        val slap = if (isCounting) kotlin.math.abs(sin(elapsedTime * 7.5f)) * 55f else 0f

        Math3D.setIdentity(modelMatrix)
        Math3D.translate(modelMatrix, refX, rootY + 0.82f + dropY, refZ)
        Math3D.rotateY(modelMatrix, refYaw)
        Math3D.scale(modelMatrix, 0.82f, 0.82f, 0.82f)

        val base = modelMatrix.copyOf()
        // Striped Referee Shirt
        Math3D.translate(modelMatrix, 0f, 0.05f, 0f)
        Math3D.scale(modelMatrix, 0.88f, 0.95f, 0.88f)
        drawMesh(torsoMesh, 0.95f, 0.95f, 0.95f, patternType = 9)

        // Head
        Math3D.copy(base, modelMatrix)
        Math3D.translate(modelMatrix, 0f, 0.80f, 0f)
        Math3D.scale(modelMatrix, 0.14f, 0.16f, 0.14f)
        drawMesh(sphereMesh, 0.78f, 0.60f, 0.48f)

        // Slapping arm
        Math3D.copy(base, modelMatrix)
        Math3D.translate(modelMatrix, 0.28f, 0.56f, 0f)
        Math3D.rotateX(modelMatrix, -75f + slap)
        drawMesh(upperArmMesh, 0.95f, 0.95f, 0.95f, patternType = 9)

        // Left arm
        Math3D.copy(base, modelMatrix)
        Math3D.translate(modelMatrix, -0.28f, 0.56f, 0f)
        Math3D.rotateX(modelMatrix, -25f)
        drawMesh(upperArmMesh, 0.95f, 0.95f, 0.95f, patternType = 9)

        // Trousers
        for (lx in arrayOf(-0.14f, 0.14f)) {
            Math3D.copy(base, modelMatrix)
            Math3D.translate(modelMatrix, lx, 0f, 0f)
            Math3D.rotateX(modelMatrix, if (isCounting) -55f else 0f)
            drawMesh(thighMesh, 0.10f, 0.10f, 0.12f)
            Math3D.translate(modelMatrix, 0f, -0.42f, 0f)
            Math3D.rotateX(modelMatrix, if (isCounting) 85f else 0f)
            drawMesh(calfMesh, 0.10f, 0.10f, 0.12f)
        }
    }

    private fun drawWrestler(w: WrestlerRuntime, state: MatchHudSnapshot) {
        val prof = w.profile
        val pose = WrestlerAnimator.computePose(w, elapsedTime)

        val fur1 = Math3D.hexToRgb(prof.furPrimary)
        val fur2 = Math3D.hexToRgb(prof.furSecondary)
        val cost1 = Math3D.hexToRgb(prof.costumePrimary)
        val cost2 = Math3D.hexToRgb(prof.costumeAccent)

        val pattern = when (prof.id) {
            WrestlerSpecies.TIGER -> 1
            WrestlerSpecies.GORILLA -> 2
            WrestlerSpecies.WOLF -> 3
            WrestlerSpecies.CROCODILE -> 4
            WrestlerSpecies.PANDA -> 5
            else -> 0
        }

        // Ground shadow disc directly on floor/ring beneath wrestler
        val groundY = if (w.z < -3.55f) 0.95f else 0.905f
        Math3D.setIdentity(modelMatrix)
        Math3D.translate(modelMatrix, w.x, groundY, w.z)
        Math3D.scale(modelMatrix, 0.72f * prof.scaleBulk, 0.015f, 0.72f * prof.scaleBulk)
        drawMesh(cylinderMesh, 0.02f, 0.02f, 0.03f, roughness = 1f)

        // Root pelvis transform
        val rootMat = FloatArray(16)
        Math3D.setIdentity(rootMat)
        Math3D.translate(rootMat, w.x, w.y + 0.88f * prof.scaleHeight + pose.rootOffsetY, w.z)
        Math3D.rotateY(rootMat, w.facingYaw * 57.2958f)
        Math3D.rotateX(rootMat, pose.rootPitch)
        Math3D.rotateZ(rootMat, pose.rootRoll)
        Math3D.scale(rootMat, prof.scaleBulk, prof.scaleHeight, prof.scaleBulk)

        // 1. Pelvis / Wrestling Trunks
        Math3D.copy(rootMat, modelMatrix)
        Math3D.scale(modelMatrix, 0.42f, 0.24f, 0.30f)
        drawMesh(boxMesh, cost1[0], cost1[1], cost1[2], roughness = 0.42f)

        // Trunks Belt Trim
        Math3D.copy(rootMat, modelMatrix)
        Math3D.translate(modelMatrix, 0f, 0.11f, 0f)
        Math3D.scale(modelMatrix, 0.44f, 0.06f, 0.32f)
        drawMesh(boxMesh, cost2[0], cost2[1], cost2[2], roughness = 0.28f, metallic = 0.7f)

        // Championship Gold Belt (for Sharukh Bhai / Title Holders!)
        if (w.hasChampionBelt) {
            Math3D.copy(rootMat, modelMatrix)
            Math3D.translate(modelMatrix, 0f, 0.12f, 0f)
            Math3D.scale(modelMatrix, 0.46f, 0.10f, 0.34f)
            drawMesh(boxMesh, 0.12f, 0.09f, 0.08f, roughness = 0.4f)
            // Main Gold Plate
            Math3D.copy(rootMat, modelMatrix)
            Math3D.translate(modelMatrix, 0f, 0.12f, 0.18f)
            Math3D.scale(modelMatrix, 0.22f, 0.16f, 0.04f)
            drawMesh(sphereMesh, 1.0f, 0.82f, 0.22f, roughness = 0.18f, metallic = 0.92f)
            // Ruby Gem
            Math3D.copy(rootMat, modelMatrix)
            Math3D.translate(modelMatrix, 0f, 0.12f, 0.205f)
            Math3D.scale(modelMatrix, 0.05f, 0.05f, 0.025f)
            drawMesh(sphereMesh, 0.95f, 0.08f, 0.18f, roughness = 0.1f, emissive = 0.35f)
        }

        // 2. Legs (Thigh -> Knee Pad -> Calf -> Laced Boot)
        for (side in -1..1 step 2) {
            val hip = if (side < 0) pose.lHip else pose.rHip
            val knee = if (side < 0) pose.lKneeFlex else pose.rKneeFlex
            val legMat = FloatArray(16)
            Math3D.copy(rootMat, legMat)
            Math3D.translate(legMat, side * 0.145f, -0.04f, 0f)
            Math3D.rotateX(legMat, hip.rx)
            Math3D.rotateY(legMat, hip.ry)
            Math3D.rotateZ(legMat, hip.rz)

            // Thigh
            Math3D.copy(legMat, modelMatrix)
            drawMesh(thighMesh, fur1[0], fur1[1], fur1[2], fur2[0], fur2[1], fur2[2], roughness = 0.5f, patternType = pattern)

            // Knee joint & Wrestling Knee Pad
            Math3D.translate(legMat, 0f, -0.43f, 0f)
            Math3D.rotateX(legMat, knee)
            Math3D.copy(legMat, modelMatrix)
            Math3D.scale(modelMatrix, 0.115f, 0.13f, 0.125f)
            drawMesh(boxMesh, cost1[0], cost1[1], cost1[2], roughness = 0.45f)

            // Muscular Calf
            Math3D.copy(legMat, modelMatrix)
            drawMesh(calfMesh, fur1[0], fur1[1], fur1[2], fur2[0], fur2[1], fur2[2], roughness = 0.5f, patternType = pattern)

            // Wrestling Boot
            Math3D.copy(legMat, modelMatrix)
            Math3D.translate(modelMatrix, 0f, -0.34f, 0.04f)
            Math3D.scale(modelMatrix, 0.14f, 0.22f, 0.22f)
            drawMesh(boxMesh, cost1[0], cost1[1], cost1[2], roughness = 0.35f)
            // Boot accent trim
            Math3D.copy(legMat, modelMatrix)
            Math3D.translate(modelMatrix, 0f, -0.24f, 0.03f)
            Math3D.scale(modelMatrix, 0.148f, 0.05f, 0.18f)
            drawMesh(boxMesh, cost2[0], cost2[1], cost2[2], metallic = 0.5f)
        }

        // 3. Spine / Sculpted Muscular Torso + Visible Six-Pack Abs!
        val spineMat = FloatArray(16)
        Math3D.copy(rootMat, spineMat)
        Math3D.translate(spineMat, 0f, 0.12f, 0f)
        Math3D.rotateX(spineMat, pose.spine.rx)
        Math3D.rotateY(spineMat, pose.spine.ry)
        Math3D.rotateZ(spineMat, pose.spine.rz)

        Math3D.copy(spineMat, modelMatrix)
        drawMesh(torsoMesh, fur1[0], fur1[1], fur1[2], fur2[0], fur2[1], fur2[2], roughness = 0.42f, patternType = pattern)

        // Sculpted Six-Pack Abdominal Muscles (3 rows x 2 columns on front abdomen)
        for (row in 0..2) {
            val abY = 0.08f + row * 0.095f
            val abZ = 0.145f + row * 0.014f
            for (col in -1..1 step 2) {
                Math3D.copy(spineMat, modelMatrix)
                Math3D.translate(modelMatrix, col * 0.062f, abY, abZ)
                Math3D.scale(modelMatrix, 0.058f, 0.042f, 0.036f)
                drawMesh(sphereMesh, fur2[0] * 0.92f, fur2[1] * 0.92f, fur2[2] * 0.92f, roughness = 0.32f, patternType = pattern)
            }
        }

        // Singlet straps for Tiger / Bear / Panda flair
        if (prof.id == WrestlerSpecies.TIGER || prof.id == WrestlerSpecies.PANDA) {
            for (side in -1..1 step 2) {
                Math3D.copy(spineMat, modelMatrix)
                Math3D.translate(modelMatrix, side * 0.14f, 0.34f, 0.02f)
                Math3D.rotateZ(modelMatrix, side * -10f)
                Math3D.scale(modelMatrix, 0.09f, 0.54f, 0.36f)
                drawMesh(boxMesh, cost1[0], cost1[1], cost1[2], roughness = 0.4f)
            }
        }

        // Crocodile Dorsal Back Plates / Armored Rhino Shoulder Plates
        if (prof.id == WrestlerSpecies.CROCODILE) {
            for (i in 0..3) {
                Math3D.copy(spineMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, 0.14f + i * 0.12f, -0.20f)
                Math3D.rotateX(modelMatrix, -75f)
                Math3D.scale(modelMatrix, 0.05f, 0.11f, 0.06f)
                drawMesh(coneMesh, fur2[0], fur2[1], fur2[2], roughness = 0.35f)
            }
        }

        // Muscular Tail for Crocodile, Wolf, Tiger, Lion
        if (prof.id == WrestlerSpecies.CROCODILE || prof.id == WrestlerSpecies.WOLF ||
            prof.id == WrestlerSpecies.TIGER || prof.id == WrestlerSpecies.LION
        ) {
            Math3D.copy(rootMat, modelMatrix)
            Math3D.translate(modelMatrix, 0f, 0.02f, -0.15f)
            Math3D.rotateY(modelMatrix, pose.tailWave)
            Math3D.rotateX(modelMatrix, -118f)
            val tailThick = if (prof.id == WrestlerSpecies.CROCODILE) 0.11f else 0.055f
            val tailLen = if (prof.id == WrestlerSpecies.CROCODILE) 0.78f else 0.56f
            Math3D.scale(modelMatrix, tailThick, tailLen, tailThick)
            drawMesh(coneMesh, fur1[0], fur1[1], fur1[2], fur2[0], fur2[1], fur2[2], patternType = pattern)
        }

        // 4. Muscular Arms (Deltoid -> Upper Arm -> Forearm -> Wrist Tape -> Fist)
        for (side in -1..1 step 2) {
            val sh = if (side < 0) pose.lShoulder else pose.rShoulder
            val elb = if (side < 0) pose.lElbowFlex else pose.rElbowFlex
            val armMat = FloatArray(16)
            Math3D.copy(spineMat, armMat)
            Math3D.translate(armMat, side * 0.37f, 0.53f, 0f)

            // Broad Deltoid Shoulder Cap
            Math3D.copy(armMat, modelMatrix)
            Math3D.scale(modelMatrix, 0.135f, 0.135f, 0.135f)
            drawMesh(sphereMesh, fur1[0], fur1[1], fur1[2], fur2[0], fur2[1], fur2[2], roughness = 0.42f, patternType = pattern)

            Math3D.rotateX(armMat, sh.rx)
            Math3D.rotateY(armMat, sh.ry)
            Math3D.rotateZ(armMat, sh.rz)

            // Bicep / Upper Arm
            Math3D.copy(armMat, modelMatrix)
            drawMesh(upperArmMesh, fur1[0], fur1[1], fur1[2], fur2[0], fur2[1], fur2[2], roughness = 0.42f, patternType = pattern)

            // Elbow -> Forearm
            Math3D.translate(armMat, 0f, -0.33f, 0f)
            Math3D.rotateX(armMat, -elb)
            Math3D.copy(armMat, modelMatrix)
            drawMesh(forearmMesh, fur1[0], fur1[1], fur1[2], fur2[0], fur2[1], fur2[2], roughness = 0.42f, patternType = pattern)

            // Wrist Tape
            Math3D.copy(armMat, modelMatrix)
            Math3D.translate(modelMatrix, 0f, -0.26f, 0f)
            Math3D.scale(modelMatrix, 0.13f, 0.11f, 0.13f)
            drawMesh(boxMesh, cost2[0], cost2[1], cost2[2], roughness = 0.55f)

            // Clenched Wrestling Fist
            Math3D.copy(armMat, modelMatrix)
            Math3D.translate(modelMatrix, 0f, -0.34f, 0.01f)
            Math3D.scale(modelMatrix, 0.095f, 0.10f, 0.105f)
            drawMesh(sphereMesh, fur2[0], fur2[1], fur2[2], roughness = 0.45f)
        }

        // 5. Neck & Unique Detailed 3D Animal Head
        val headMat = FloatArray(16)
        Math3D.copy(spineMat, headMat)
        Math3D.translate(headMat, 0f, 0.64f, 0.02f)

        // Thick wrestler traps / neck
        Math3D.copy(headMat, modelMatrix)
        Math3D.translate(modelMatrix, 0f, -0.02f, 0f)
        Math3D.scale(modelMatrix, 0.15f, 0.18f, 0.15f)
        drawMesh(cylinderMesh, fur1[0], fur1[1], fur1[2], patternType = pattern)

        Math3D.translate(headMat, 0f, 0.12f, 0f)
        Math3D.rotateX(headMat, pose.head.rx)
        Math3D.rotateY(headMat, pose.head.ry)
        Math3D.rotateZ(headMat, pose.head.rz)

        drawAnimalHead(prof, headMat, pose.jawOpenDeg, fur1, fur2, cost2, pattern)
    }

    private fun drawAnimalHead(
        prof: WrestlerProfile,
        headMat: FloatArray,
        jawOpenDeg: Float,
        fur1: FloatArray,
        fur2: FloatArray,
        accent: FloatArray,
        pattern: Int
    ) {
        // Cranium
        Math3D.copy(headMat, modelMatrix)
        val headScale = when (prof.id) {
            WrestlerSpecies.HIPPO, WrestlerSpecies.ELEPHANT, WrestlerSpecies.RHINO -> floatArrayOf(0.22f, 0.21f, 0.23f)
            WrestlerSpecies.CROCODILE -> floatArrayOf(0.18f, 0.15f, 0.24f)
            else -> floatArrayOf(0.19f, 0.20f, 0.20f)
        }
        Math3D.scale(modelMatrix, headScale[0], headScale[1], headScale[2])
        drawMesh(sphereMesh, fur1[0], fur1[1], fur1[2], fur2[0], fur2[1], fur2[2], roughness = 0.45f, patternType = pattern)

        // Fierce Glowing / Expressive Eyes + Brow Ridge
        for (side in -1..1 step 2) {
            Math3D.copy(headMat, modelMatrix)
            Math3D.translate(modelMatrix, side * 0.082f, 0.045f, 0.165f)
            Math3D.scale(modelMatrix, 0.032f, 0.026f, 0.025f)
            drawMesh(sphereMesh, 1.0f, 0.88f, 0.25f, emissive = 0.45f)

            // Panda dark eye patch
            if (prof.id == WrestlerSpecies.PANDA) {
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, side * 0.085f, 0.045f, 0.145f)
                Math3D.scale(modelMatrix, 0.062f, 0.055f, 0.035f)
                drawMesh(sphereMesh, 0.07f, 0.07f, 0.09f)
            }
        }

        // Species-specific sculpted animal face, snout, jaw, tusks, trunk, mane, ears, horns & crown
        when (prof.id) {
            WrestlerSpecies.HIPPO -> {
                // Massive broad hippo snout & nostrils
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, -0.02f, 0.21f)
                Math3D.scale(modelMatrix, 0.21f, 0.13f, 0.18f)
                drawMesh(sphereMesh, fur2[0], fur2[1], fur2[2], roughness = 0.35f)
                // Lower articulated jaw
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, -0.10f, 0.15f)
                Math3D.rotateX(modelMatrix, jawOpenDeg)
                Math3D.scale(modelMatrix, 0.18f, 0.07f, 0.17f)
                drawMesh(sphereMesh, fur2[0], fur2[1], fur2[2])
                // Twin Hippo Tusks
                for (side in -1..1 step 2) {
                    Math3D.copy(headMat, modelMatrix)
                    Math3D.translate(modelMatrix, side * 0.11f, -0.06f, 0.29f)
                    Math3D.rotateX(modelMatrix, 14f)
                    Math3D.scale(modelMatrix, 0.025f, 0.08f, 0.025f)
                    drawMesh(coneMesh, 0.98f, 0.96f, 0.86f, roughness = 0.2f)
                    // Small rounded hippo ears
                    Math3D.copy(headMat, modelMatrix)
                    Math3D.translate(modelMatrix, side * 0.16f, 0.18f, -0.02f)
                    Math3D.scale(modelMatrix, 0.045f, 0.055f, 0.03f)
                    drawMesh(sphereMesh, fur1[0], fur1[1], fur1[2])
                }
                // Sharukh Bhai Royal Golden Crown!
                if (prof.isChampionLegend) {
                    Math3D.copy(headMat, modelMatrix)
                    Math3D.translate(modelMatrix, 0f, 0.22f, 0f)
                    Math3D.scale(modelMatrix, 0.14f, 0.09f, 0.14f)
                    drawMesh(cylinderMesh, 1.0f, 0.82f, 0.20f, roughness = 0.16f, metallic = 0.95f)
                    for (p in 0..4) {
                        val a = p * 72f
                        Math3D.copy(headMat, modelMatrix)
                        Math3D.rotateY(modelMatrix, a)
                        Math3D.translate(modelMatrix, 0f, 0.26f, 0.12f)
                        Math3D.scale(modelMatrix, 0.032f, 0.11f, 0.032f)
                        drawMesh(coneMesh, 1.0f, 0.85f, 0.22f, roughness = 0.16f, metallic = 0.95f)
                    }
                }
            }

            WrestlerSpecies.TIGER -> {
                // Feline muzzle & nose
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, -0.03f, 0.19f)
                Math3D.scale(modelMatrix, 0.12f, 0.09f, 0.12f)
                drawMesh(sphereMesh, fur2[0], fur2[1], fur2[2], patternType = 1)
                // Jaw
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, -0.09f, 0.14f)
                Math3D.rotateX(modelMatrix, jawOpenDeg)
                Math3D.scale(modelMatrix, 0.10f, 0.05f, 0.11f)
                drawMesh(sphereMesh, fur2[0], fur2[1], fur2[2])
                // Pointed Tiger Ears
                for (side in -1..1 step 2) {
                    Math3D.copy(headMat, modelMatrix)
                    Math3D.translate(modelMatrix, side * 0.14f, 0.16f, 0f)
                    Math3D.rotateZ(modelMatrix, side * -24f)
                    Math3D.scale(modelMatrix, 0.055f, 0.11f, 0.045f)
                    drawMesh(coneMesh, fur1[0], fur1[1], fur1[2], patternType = 1)
                }
            }

            WrestlerSpecies.LION -> {
                // Voluminous Golden Lion Mane Ring
                for (i in 0 until 12) {
                    val ang = i * 30f
                    Math3D.copy(headMat, modelMatrix)
                    Math3D.rotateZ(modelMatrix, ang)
                    Math3D.translate(modelMatrix, 0f, 0.20f, -0.03f)
                    Math3D.scale(modelMatrix, 0.13f, 0.16f, 0.16f)
                    drawMesh(coneMesh, 0.56f, 0.30f, 0.08f, 0.78f, 0.48f, 0.15f, roughness = 0.65f)
                }
                // Feline muzzle
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, -0.03f, 0.19f)
                Math3D.scale(modelMatrix, 0.12f, 0.09f, 0.12f)
                drawMesh(sphereMesh, fur2[0], fur2[1], fur2[2])
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, -0.09f, 0.14f)
                Math3D.rotateX(modelMatrix, jawOpenDeg)
                Math3D.scale(modelMatrix, 0.10f, 0.055f, 0.12f)
                drawMesh(sphereMesh, fur2[0], fur2[1], fur2[2])
            }

            WrestlerSpecies.GORILLA -> {
                // Heavy ape brow ridge & broad jaw
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, 0.08f, 0.15f)
                Math3D.scale(modelMatrix, 0.24f, 0.06f, 0.10f)
                drawMesh(boxMesh, fur1[0], fur1[1], fur1[2])
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, -0.06f, 0.15f)
                Math3D.rotateX(modelMatrix, jawOpenDeg * 0.7f)
                Math3D.scale(modelMatrix, 0.15f, 0.10f, 0.13f)
                drawMesh(sphereMesh, 0.16f, 0.16f, 0.18f)
            }

            WrestlerSpecies.ELEPHANT -> {
                // Large Flared Elephant Ears
                for (side in -1..1 step 2) {
                    Math3D.copy(headMat, modelMatrix)
                    Math3D.translate(modelMatrix, side * 0.24f, 0.04f, -0.04f)
                    Math3D.rotateY(modelMatrix, side * -28f)
                    Math3D.scale(modelMatrix, 0.22f, 0.26f, 0.05f)
                    drawMesh(sphereMesh, fur1[0], fur1[1], fur1[2])
                    // Curved Ivory Tusks
                    Math3D.copy(headMat, modelMatrix)
                    Math3D.translate(modelMatrix, side * 0.11f, -0.08f, 0.24f)
                    Math3D.rotateX(modelMatrix, 68f)
                    Math3D.scale(modelMatrix, 0.032f, 0.26f, 0.032f)
                    drawMesh(coneMesh, 0.98f, 0.96f, 0.86f, roughness = 0.2f)
                }
                // Articulated Curved Trunk
                val trunkWave = sin(elapsedTime * 3.5f) * 10f
                val trunkMat = FloatArray(16)
                Math3D.copy(headMat, trunkMat)
                Math3D.translate(trunkMat, 0f, -0.02f, 0.20f)
                for (seg in 0..3) {
                    Math3D.rotateX(trunkMat, 22f + trunkWave * 0.35f)
                    Math3D.copy(trunkMat, modelMatrix)
                    val r = 0.075f - seg * 0.012f
                    Math3D.scale(modelMatrix, r, 0.14f, r)
                    drawMesh(cylinderMesh, fur1[0], fur1[1], fur1[2])
                    Math3D.translate(trunkMat, 0f, -0.11f, 0f)
                }
            }

            WrestlerSpecies.BEAR -> {
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, -0.03f, 0.19f)
                Math3D.scale(modelMatrix, 0.13f, 0.10f, 0.14f)
                drawMesh(sphereMesh, fur2[0], fur2[1], fur2[2])
                for (side in -1..1 step 2) {
                    Math3D.copy(headMat, modelMatrix)
                    Math3D.translate(modelMatrix, side * 0.16f, 0.18f, -0.01f)
                    Math3D.scale(modelMatrix, 0.065f, 0.065f, 0.04f)
                    drawMesh(sphereMesh, fur1[0], fur1[1], fur1[2])
                }
            }

            WrestlerSpecies.WOLF -> {
                // Elongated Wolf Snout
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, -0.02f, 0.24f)
                Math3D.rotateX(modelMatrix, 88f)
                Math3D.scale(modelMatrix, 0.10f, 0.24f, 0.09f)
                drawMesh(coneMesh, fur2[0], fur2[1], fur2[2], patternType = 3)
                for (side in -1..1 step 2) {
                    Math3D.copy(headMat, modelMatrix)
                    Math3D.translate(modelMatrix, side * 0.12f, 0.19f, -0.02f)
                    Math3D.rotateZ(modelMatrix, side * -18f)
                    Math3D.scale(modelMatrix, 0.055f, 0.16f, 0.045f)
                    drawMesh(coneMesh, fur1[0], fur1[1], fur1[2])
                }
            }

            WrestlerSpecies.CROCODILE -> {
                // Elongated Toothy Reptile Snout + Jaw
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, 0.01f, 0.28f)
                Math3D.scale(modelMatrix, 0.24f, 0.09f, 0.36f)
                drawMesh(boxMesh, fur1[0], fur1[1], fur1[2], fur2[0], fur2[1], fur2[2], patternType = 4)

                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, -0.06f, 0.25f)
                Math3D.rotateX(modelMatrix, jawOpenDeg)
                Math3D.scale(modelMatrix, 0.21f, 0.06f, 0.32f)
                drawMesh(boxMesh, fur2[0], fur2[1], fur2[2], patternType = 4)

                // Visible White Reptile Teeth
                for (side in -1..1 step 2) {
                    for (t in 0..2) {
                        Math3D.copy(headMat, modelMatrix)
                        Math3D.translate(modelMatrix, side * 0.095f, -0.03f, 0.20f + t * 0.09f)
                        Math3D.rotateX(modelMatrix, 180f)
                        Math3D.scale(modelMatrix, 0.018f, 0.045f, 0.018f)
                        drawMesh(coneMesh, 0.98f, 0.98f, 0.95f)
                    }
                }
            }

            WrestlerSpecies.RHINO -> {
                // Snout + Iconic Front & Rear Nasal Horns
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, -0.02f, 0.22f)
                Math3D.scale(modelMatrix, 0.15f, 0.12f, 0.16f)
                drawMesh(sphereMesh, fur1[0], fur1[1], fur1[2])
                // Primary Horn
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, 0.05f, 0.30f)
                Math3D.rotateX(modelMatrix, 26f)
                Math3D.scale(modelMatrix, 0.055f, 0.24f, 0.065f)
                drawMesh(coneMesh, 0.85f, 0.84f, 0.78f, roughness = 0.25f)
                // Secondary Horn
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, 0.09f, 0.20f)
                Math3D.rotateX(modelMatrix, 16f)
                Math3D.scale(modelMatrix, 0.04f, 0.12f, 0.045f)
                drawMesh(coneMesh, 0.82f, 0.80f, 0.75f)
            }

            WrestlerSpecies.PANDA -> {
                // Cute/fierce snout + iconic Black Panda Ears
                Math3D.copy(headMat, modelMatrix)
                Math3D.translate(modelMatrix, 0f, -0.03f, 0.18f)
                Math3D.scale(modelMatrix, 0.12f, 0.09f, 0.11f)
                drawMesh(sphereMesh, 0.95f, 0.95f, 0.95f)
                for (side in -1..1 step 2) {
                    Math3D.copy(headMat, modelMatrix)
                    Math3D.translate(modelMatrix, side * 0.16f, 0.18f, 0f)
                    Math3D.scale(modelMatrix, 0.072f, 0.072f, 0.045f)
                    drawMesh(sphereMesh, 0.07f, 0.07f, 0.09f)
                }
            }
        }
        // Keep accent referenced cleanly
        if (accent[0] < -1f) GLES30.glFlush()
    }

    private fun drawCrowd(state: MatchHudSnapshot, quality: GraphicsQuality) {
        GLES30.glUseProgram(crowdProgram)
        val uVP = GLES30.glGetUniformLocation(crowdProgram, "uViewProj")
        val uT = GLES30.glGetUniformLocation(crowdProgram, "uTime")
        val uH = GLES30.glGetUniformLocation(crowdProgram, "uCrowdHype")
        GLES30.glUniformMatrix4fv(uVP, 1, false, viewProjMatrix, 0)
        GLES30.glUniform1f(uT, elapsedTime)
        GLES30.glUniform1f(uH, state.crowdHype)

        val ratio = (quality.crowdCount / 2400f).coerceIn(0.3f, 1.0f)
        val plainCount = (crowdPlainInstances * ratio).toInt().coerceAtLeast(1)
        val bannerCount = (crowdBannerInstances * ratio).toInt().coerceAtLeast(1)

        GLES30.glBindVertexArray(crowdPlainVao)
        GLES30.glDrawElementsInstanced(GLES30.GL_TRIANGLES, crowdPlainIndexCount, GLES30.GL_UNSIGNED_SHORT, 0, plainCount)

        GLES30.glBindVertexArray(crowdBannerVao)
        GLES30.glDrawElementsInstanced(GLES30.GL_TRIANGLES, crowdBannerIndexCount, GLES30.GL_UNSIGNED_SHORT, 0, bannerCount)

        GLES30.glBindVertexArray(0)
    }

    private fun drawSpotBeams(state: MatchHudSnapshot) {
        GLES30.glUseProgram(beamProgram)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        val uB_MVP = GLES30.glGetUniformLocation(beamProgram, "uMVP")
        val uB_Col = GLES30.glGetUniformLocation(beamProgram, "uBeamColor")

        val isEntrance = state.phase == MatchPhase.ENTRANCE
        val sweep = sin(elapsedTime * 1.15f) * 20f
        val beamSpecs = arrayOf(
            floatArrayOf(-4.5f, 9.5f, -3.5f, sweep, 1.0f, 0.80f, 0.25f),
            floatArrayOf(4.5f, 9.5f, -3.5f, -sweep, 0.95f, 0.22f, 0.25f),
            floatArrayOf(-4.5f, 9.5f, 3.5f, -sweep * 0.7f, 0.25f, 0.65f, 1.0f),
            floatArrayOf(4.5f, 9.5f, 3.5f, sweep * 0.7f, 1.0f, 0.85f, 0.45f)
        )
        for (b in beamSpecs) {
            Math3D.setIdentity(modelMatrix)
            Math3D.translate(modelMatrix, b[0], b[1], b[2])
            Math3D.rotateZ(modelMatrix, b[3])
            Math3D.rotateX(modelMatrix, if (isEntrance) -24f else 18f)
            Math3D.translate(modelMatrix, 0f, -10f, 0f)
            Math3D.scale(modelMatrix, 2.2f, 10.5f, 2.2f)
            Matrix.multiplyMM(mvpMatrix, 0, viewProjMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uB_MVP, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(uB_Col, b[4], b[5], b[6], if (isEntrance) 0.16f else 0.08f)
            beamConeMesh.draw()
        }

        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawParticles() {
        var count = 0
        for (p in particles) {
            if (p.life > 0f) {
                val base = count * 8
                val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                particleData[base] = p.x
                particleData[base + 1] = p.y
                particleData[base + 2] = p.z
                particleData[base + 3] = p.r
                particleData[base + 4] = p.g
                particleData[base + 5] = p.b
                particleData[base + 6] = alpha * 0.85f
                particleData[base + 7] = p.size
                count++
            }
        }
        if (count == 0) return

        GLES30.glUseProgram(particleProgram)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glDepthMask(false)

        val uP_VP = GLES30.glGetUniformLocation(particleProgram, "uViewProj")
        val uP_Scale = GLES30.glGetUniformLocation(particleProgram, "uPixelScale")
        GLES30.glUniformMatrix4fv(uP_VP, 1, false, viewProjMatrix, 0)
        GLES30.glUniform1f(uP_Scale, viewportHeight * 0.35f)

        particleBuffer.clear()
        particleBuffer.put(particleData, 0, count * 8)
        particleBuffer.position(0)

        GLES30.glBindVertexArray(particleVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, count * 8 * 4, particleBuffer)
        GLES30.glDrawArrays(GLES30.GL_POINTS, 0, count)
        GLES30.glBindVertexArray(0)

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }
}
