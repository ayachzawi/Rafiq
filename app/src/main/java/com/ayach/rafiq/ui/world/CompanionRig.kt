package com.ayach.rafiq.ui.world

import com.ayach.rafiq.Mood
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Scale
import io.github.sceneview.math.Transform
import io.github.sceneview.node.Node
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Holds the companion's scene nodes and drives all of its procedural motion each frame:
 * breathing, blinking, glancing around, the mouth following the voice, listening lean,
 * a squash-and-stretch giggle when poked, and drag-to-spin of the whole island.
 *
 * All methods run on the main thread (SceneView's onFrame / gesture callbacks).
 */
class CompanionRig {
    // ---- nodes, filled by the scene's `apply` blocks ----
    var world: Node? = null
    var body: Node? = null
    var eyeL: Node? = null
    var eyeR: Node? = null
    var mouth: Node? = null
    var sprout: Node? = null

    // ---- rest layout (local to body) ----
    val bodyRestY = 0.46f
    val eyeY = 0.10f
    val eyeZ = 0.41f
    val eyeX = 0.17f
    val mouthY = -0.07f
    val mouthZ = 0.465f

    // ---- state ----
    private var lastNanos = 0L
    private var t = 0f
    private var mouthOpen = 0f
    private var energy = 0f
    private var eyeSize = 1f
    private var lean = 0f
    private var poke = 0f          // 1 → 0 after a poke
    private var spinVelocity = 0f  // degrees / second
    private var spinAngle = 0f
    private var nextBlink = 3f
    private var blinkT = -1f

    // ---- FPS (exposed for the Phase 0 evaluation) ----
    var fps = 0f
        private set
    private var fpsAcc = 0f
    private var fpsFrames = 0

    fun poke() { poke = 1f }

    /** Drag on the scene: spins the island. [dx] in pixels. */
    fun drag(dx: Float) { spinVelocity = 0f; spinAngle -= dx * 0.25f }
    fun fling(vx: Float) { spinVelocity = -vx * 0.05f }

    fun update(frameNanos: Long, mood: Mood, levelIn: Float, levelOut: Float) {
        val dt = if (lastNanos == 0L) 0f else min(0.1f, (frameNanos - lastNanos) / 1e9f)
        lastNanos = frameNanos
        t += dt

        if (dt > 0f) {
            fpsAcc += dt; fpsFrames++
            if (fpsAcc >= 1f) { fps = fpsFrames / fpsAcc; fpsAcc = 0f; fpsFrames = 0 }
        }

        // smooth followers (frame-rate independent)
        fun ease(current: Float, target: Float, rate: Float) = current + (target - current) * (1f - exp(-rate * dt))
        mouthOpen = ease(mouthOpen, min(1f, levelOut * 3.2f), 22f)
        energy = ease(energy, max(levelIn, levelOut), 10f)
        val listening = mood == Mood.Listening && levelIn > 0.06f
        eyeSize = ease(eyeSize, if (listening) 1.18f else 1f, 9f)
        lean = ease(lean, if (listening) 7f else 0f, 5f)
        poke = max(0f, poke - dt * 1.6f)

        // island spin with inertia, drifting back to facing the camera
        spinAngle += spinVelocity * dt
        spinVelocity *= exp(-3f * dt)
        if (kotlin.math.abs(spinVelocity) < 5f) spinAngle = ease(spinAngle, 0f, 1.2f)
        world?.transform = Transform(position = Position(0f, 0f, 0f), rotation = Rotation(0f, spinAngle, 0f), scale = Scale(1f, 1f, 1f))

        // body: breathing + talk bounce + poke squash/stretch + idle glance
        val breathe = sin(t * 2f * PI.toFloat() / 3.4f)
        val wobble = if (poke > 0f) sin((1f - poke) * 26f) * poke else 0f
        val sy = 1f + 0.03f * breathe + 0.10f * wobble + 0.06f * energy
        val sxz = 1f - 0.015f * breathe - 0.07f * wobble
        val hop = energy * 0.05f + (if (mood == Mood.Connecting) 0.06f * kotlin.math.abs(sin(t * 6f)) else 0f) + poke * 0.08f
        val glance = if (mood == Mood.Speaking) 0f else 12f * sin(t * 0.45f) * sin(t * 0.17f + 1f)
        body?.transform = Transform(
            position = Position(0f, bodyRestY + hop, 0f),
            rotation = Rotation(-lean, glance, wobble * 6f),
            scale = Scale(sxz, sy, sxz),
        )

        // blinking (poke = happy squint)
        if (blinkT < 0f && t >= nextBlink) { blinkT = 0f; nextBlink = t + 2.5f + (t * 7.13f % 3f) }
        var lid = 1f
        if (blinkT >= 0f) {
            blinkT += dt
            lid = if (blinkT < 0.07f) 1f - blinkT / 0.07f * 0.9f else if (blinkT < 0.16f) 0.1f + (blinkT - 0.07f) / 0.09f * 0.9f else { blinkT = -1f; 1f }
        }
        if (poke > 0.2f) lid = 0.18f
        val eyeScale = Scale(0.85f * eyeSize, 1.15f * eyeSize * lid, 0.5f)
        eyeL?.transform = Transform(position = Position(-eyeX, eyeY, eyeZ), rotation = Rotation(0f, 0f, 0f), scale = eyeScale)
        eyeR?.transform = Transform(position = Position(eyeX, eyeY, eyeZ), rotation = Rotation(0f, 0f, 0f), scale = eyeScale)

        // mouth: small resting oval, opens tall with the voice, wide grin on poke
        val mw = 1f + poke * 0.6f
        val mh = 0.25f + mouthOpen * 1.6f + poke * 0.5f
        mouth?.transform = Transform(position = Position(0f, mouthY, mouthZ), rotation = Rotation(0f, 0f, 0f), scale = Scale(mw, mh, 0.35f))

        // sprout on the head sways
        val sway = 8f * sin(t * 1.7f) + wobble * 20f + energy * 10f * sin(t * 9f)
        sprout?.transform = Transform(position = Position(0f, 0.47f, -0.02f), rotation = Rotation(0f, 0f, sway), scale = Scale(1f, 1f, 1f))
    }
}
