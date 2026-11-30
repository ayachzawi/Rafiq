package com.ayach.rafiq.ui.world

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ayach.rafiq.Mood
import com.ayach.rafiq.ui.C
import io.github.sceneview.RenderQuality
import io.github.sceneview.SceneScope
import io.github.sceneview.SceneView
import io.github.sceneview.SurfaceType
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Scale
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberEnvironment
import io.github.sceneview.rememberEnvironmentLoader
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberOnGestureListener
import kotlinx.coroutines.delay
import com.google.android.filament.MaterialInstance

/** Colours of the placeholder world and companion (until Ayach's final character design). */
private object W {
    val Blob = Color(0xFF5CC8EF)
    val Face = Color(0xFF1B1D26)
    val Cheek = Color(0xFFFF9FB8)
    val White = Color(0xFFFFFFFF)
    val Grass = Color(0xFF8ED081)
    val GrassDark = Color(0xFF6DBB6A)
    val Soil = Color(0xFFC08A5B)
    val Trunk = Color(0xFF9A6A43)
    val Leaves = Color(0xFF5DB87A)
    val Rock = Color(0xFFD9D3C7)
    val Flower1 = Color(0xFFFFC94D)
    val Flower2 = Color(0xFFFF8FAB)
    val Lantern = Color(0xFFFFC46B)
    val Brass = Color(0xFFB8893E)
}

/**
 * Rafiq's 3D "place": a floating island under a sky that follows the user's real time of day,
 * with the companion sitting on it. Tap Rafiq to make him giggle; drag to spin the island.
 */
@Composable
fun RafiqWorld(
    mood: () -> Mood,
    levels: () -> Pair<Float, Float>,
    modifier: Modifier = Modifier,
    onPoke: () -> Unit = {},
    onFps: (Float) -> Unit = {},
    showFps: Boolean = true,
) {
    var sky by remember { mutableStateOf(WorldClock.look()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); sky = WorldClock.look() } }
    val rig = remember { CompanionRig() }
    var fps by remember { mutableFloatStateOf(0f) }

    Box(modifier.background(Brush.verticalGradient(listOf(sky.top, sky.bottom)))) {
        val engine = rememberEngine()
        val materialLoader = rememberMaterialLoader(engine)
        val environmentLoader = rememberEnvironmentLoader(engine)
        SceneView(
            modifier = Modifier.fillMaxSize(),
            surfaceType = SurfaceType.TextureSurface, // lets the Compose sky show through
            engine = engine,
            materialLoader = materialLoader,
            environmentLoader = environmentLoader,
            isOpaque = false,
            environment = rememberEnvironment(environmentLoader, isOpaque = false),
            renderQuality = RenderQuality.Default,
            autoCenterContent = false,
            cameraNode = rememberCameraNode(engine) {
                position = Position(0f, 1.15f, 3.7f)
                lookAt(Position(0f, 0.32f, 0f))
            },
            cameraManipulator = null,
            mainLightNode = rememberMainLightNode(engine) { intensity = sky.sunLux },
            onGestureListener = rememberOnGestureListener(
                onSingleTapConfirmed = { _, _ -> rig.poke(); onPoke() },
                onScroll = { _, _, _, distance -> rig.drag(distance.x) },
                onFling = { _, _, _, velocity -> rig.fling(velocity.x) },
            ),
            onFrame = { nanos ->
                val (inL, outL) = levels()
                rig.update(nanos, mood(), inL, outL)
                if (kotlin.math.abs(rig.fps - fps) >= 1f) { fps = rig.fps; onFps(fps) }
            },
        ) {
            val m = remember(materialLoader) { Mats(materialLoader) }
            Node(apply = { rig.world = this }) {
                Island(m)
                Tree(m, Position(-1.0f, 0f, -0.5f), 1.0f)
                Tree(m, Position(0.95f, 0f, -0.7f), 0.8f)
                Lantern(m, Position(0.95f, 0f, 0.45f), glowing = sky.isNight)
                Rock(m, Position(-0.75f, 0.02f, 0.65f), 0.13f)
                Rock(m, Position(-0.55f, 0.01f, 0.85f), 0.08f)
                Flower(m.flower1, Position(0.45f, 0f, 0.95f))
                Flower(m.flower2, Position(0.62f, 0f, 0.82f))
                Flower(m.flower1, Position(-1.15f, 0f, 0.25f))
                Flower(m.flower2, Position(-0.35f, 0f, -1.05f))
                RafiqBody(m, rig)
            }
        }
        if (showFps && fps > 0f) {
            Text(
                "${fps.toInt()} fps",
                style = MaterialTheme.typography.labelMedium.copy(color = C.Ink.copy(alpha = 0.55f)),
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
            )
        }
    }
}

/** All materials, created once on the main thread. */
private class Mats(ml: io.github.sceneview.loaders.MaterialLoader) {
    val blob: MaterialInstance = ml.createColorInstance(W.Blob, metallic = 0f, roughness = 0.45f)
    val face: MaterialInstance = ml.createColorInstance(W.Face, metallic = 0f, roughness = 0.25f)
    val cheek: MaterialInstance = ml.createColorInstance(W.Cheek, metallic = 0f, roughness = 0.8f)
    val white: MaterialInstance = ml.createUnlitColorInstance(W.White)
    val grass: MaterialInstance = ml.createColorInstance(W.Grass, metallic = 0f, roughness = 0.95f)
    val grassDark: MaterialInstance = ml.createColorInstance(W.GrassDark, metallic = 0f, roughness = 0.95f)
    val soil: MaterialInstance = ml.createColorInstance(W.Soil, metallic = 0f, roughness = 1f)
    val trunk: MaterialInstance = ml.createColorInstance(W.Trunk, metallic = 0f, roughness = 0.9f)
    val leaves: MaterialInstance = ml.createColorInstance(W.Leaves, metallic = 0f, roughness = 0.85f)
    val rock: MaterialInstance = ml.createColorInstance(W.Rock, metallic = 0f, roughness = 0.9f)
    val flower1: MaterialInstance = ml.createColorInstance(W.Flower1, metallic = 0f, roughness = 0.7f)
    val flower2: MaterialInstance = ml.createColorInstance(W.Flower2, metallic = 0f, roughness = 0.7f)
    val brass: MaterialInstance = ml.createColorInstance(W.Brass, metallic = 0.6f, roughness = 0.4f)
    val lanternOff: MaterialInstance = ml.createColorInstance(W.Lantern.copy(alpha = 1f), metallic = 0f, roughness = 0.5f)
    val lanternOn: MaterialInstance = ml.createUnlitColorInstance(W.Lantern)
}

@Composable
private fun SceneScope.Island(m: Mats) {
    // grassy top
    CylinderNode(
        radius = 1.5f, height = 0.22f, materialInstance = m.grass, position = Position(0f, -0.11f, 0f),
        apply = { isShadowReceiver = true },
    )
    // a soft lip of darker grass
    CylinderNode(radius = 1.53f, height = 0.08f, materialInstance = m.grassDark, position = Position(0f, -0.2f, 0f))
    // earthy underside, apex pointing down
    ConeNode(
        radius = 1.5f, height = 1.1f, materialInstance = m.soil,
        position = Position(0f, -0.79f, 0f), rotation = Rotation(180f, 0f, 0f),
    )
}

@Composable
private fun SceneScope.Tree(m: Mats, at: Position, size: Float) {
    Node(position = at, scale = Scale(size, size, size)) {
        CylinderNode(radius = 0.06f, height = 0.5f, materialInstance = m.trunk, position = Position(0f, 0.25f, 0f), apply = { isShadowCaster = true })
        SphereNode(radius = 0.32f, materialInstance = m.leaves, position = Position(0f, 0.68f, 0f), apply = { isShadowCaster = true })
        SphereNode(radius = 0.22f, materialInstance = m.leaves, position = Position(0.2f, 0.52f, 0.08f), apply = { isShadowCaster = true })
    }
}

@Composable
private fun SceneScope.Lantern(m: Mats, at: Position, glowing: Boolean) {
    Node(position = at) {
        CylinderNode(radius = 0.025f, height = 0.55f, materialInstance = m.brass, position = Position(0f, 0.275f, 0f), apply = { isShadowCaster = true })
        CylinderNode(radius = 0.09f, height = 0.025f, materialInstance = m.brass, position = Position(0f, 0.56f, 0f))
        SphereNode(
            radius = 0.075f, materialInstance = if (glowing) m.lanternOn else m.lanternOff,
            position = Position(0f, 0.64f, 0f), scale = Scale(1f, 1.3f, 1f),
        )
        ConeNode(radius = 0.09f, height = 0.09f, materialInstance = m.brass, position = Position(0f, 0.76f, 0f))
    }
}

@Composable
private fun SceneScope.Rock(m: Mats, at: Position, r: Float) {
    SphereNode(radius = r, materialInstance = m.rock, position = at, scale = Scale(1.3f, 0.6f, 1f), apply = { isShadowCaster = true })
}

@Composable
private fun SceneScope.Flower(mat: MaterialInstance, at: Position) {
    SphereNode(radius = 0.045f, materialInstance = mat, position = Position(at.x, 0.06f, at.z))
}

@Composable
private fun SceneScope.RafiqBody(m: Mats, rig: CompanionRig) {
    SphereNode(
        radius = 0.5f, materialInstance = m.blob, position = Position(0f, rig.bodyRestY, 0f),
        stacks = 32, slices = 32,
        apply = { rig.body = this; isShadowCaster = true },
    ) {
        // eyes with a little highlight
        SphereNode(radius = 0.075f, materialInstance = m.face, position = Position(-rig.eyeX, rig.eyeY, rig.eyeZ), apply = { rig.eyeL = this }) {
            SphereNode(radius = 0.024f, materialInstance = m.white, position = Position(0.025f, 0.035f, 0.06f))
        }
        SphereNode(radius = 0.075f, materialInstance = m.face, position = Position(rig.eyeX, rig.eyeY, rig.eyeZ), apply = { rig.eyeR = this }) {
            SphereNode(radius = 0.024f, materialInstance = m.white, position = Position(0.025f, 0.035f, 0.06f))
        }
        // cheeks
        SphereNode(radius = 0.06f, materialInstance = m.cheek, position = Position(-0.27f, -0.03f, 0.385f), scale = Scale(1f, 0.6f, 0.4f))
        SphereNode(radius = 0.06f, materialInstance = m.cheek, position = Position(0.27f, -0.03f, 0.385f), scale = Scale(1f, 0.6f, 0.4f))
        // mouth
        SphereNode(radius = 0.06f, materialInstance = m.face, position = Position(0f, rig.mouthY, rig.mouthZ), apply = { rig.mouth = this })
        // sprout on the head
        Node(position = Position(0f, 0.47f, -0.02f), apply = { rig.sprout = this }) {
            CylinderNode(radius = 0.014f, height = 0.13f, materialInstance = m.leaves, position = Position(0f, 0.065f, 0f))
            SphereNode(radius = 0.06f, materialInstance = m.leaves, position = Position(0.06f, 0.14f, 0f), rotation = Rotation(0f, 0f, -25f), scale = Scale(1.4f, 0.5f, 0.8f))
            SphereNode(radius = 0.05f, materialInstance = m.leaves, position = Position(-0.05f, 0.12f, 0f), rotation = Rotation(0f, 0f, 25f), scale = Scale(1.4f, 0.5f, 0.8f))
        }
        // little feet
        SphereNode(radius = 0.11f, materialInstance = m.blob, position = Position(-0.2f, -0.43f, 0.12f), scale = Scale(1f, 0.55f, 1.25f))
        SphereNode(radius = 0.11f, materialInstance = m.blob, position = Position(0.2f, -0.43f, 0.12f), scale = Scale(1f, 0.55f, 1.25f))
    }
}
