package raut.mayur.orion.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

val LocalSnowParticleSystem = staticCompositionLocalOf<SnowParticleSystem?> { null }

private data class AmbientFlake(
    var x: Float,
    var y: Float,
    val radius: Float,
    val speedY: Float,
    val baseVx: Float,
    val driftAmplitude: Float,
    val driftFrequency: Float,
    val driftPhase: Float,
    var rotation: Float,
    val rotationSpeed: Float,
    val alpha: Float,
    val depthLayer: Int, // 0 = far background, 1 = mid, 2 = foreground soft bokeh
    val isCrystal: Boolean,
)

private data class DetachedSnowParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var rotation: Float,
    val rotationSpeed: Float,
    var alpha: Float,
    var life: Float,
    val maxLife: Float,
    val isClump: Boolean,
    var canSplit: Boolean,
)

private data class WipeTrailPoint(
    val x: Float,
    val y: Float,
    var alpha: Float,
    var radius: Float,
)

class SnowParticleSystem {
    private val rng = Random(20261225)
    private val ambientFlakes = ArrayList<AmbientFlake>(72)
    private val detachedParticles = ArrayList<DetachedSnowParticle>(160)
    private val wipeTrail = ArrayList<WipeTrailPoint>(48)

    private var viewportWidth = 0f
    private var viewportHeight = 0f
    private var elapsedSeconds = 0f
    private var initialized = false

    var frameTick by mutableLongStateOf(0L)
        private set

    fun updateViewport(width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        val sizeChanged = !initialized || kotlin.math.abs(width - viewportWidth) > 32f
        viewportWidth = width
        viewportHeight = height
        if (!initialized) {
            initialized = true
            populateAmbientFlakes(width, height)
        } else if (sizeChanged) {
            ambientFlakes.forEach { flake ->
                flake.x = flake.x.coerceIn(0f, width)
                flake.y = flake.y.coerceIn(0f, height)
            }
        }
    }

    private fun populateAmbientFlakes(width: Float, height: Float) {
        ambientFlakes.clear()
        val count = 68
        for (i in 0 until count) {
            val layerRoll = rng.nextFloat()
            val layer =
                when {
                    layerRoll < 0.48f -> 0
                    layerRoll < 0.86f -> 1
                    else -> 2
                }
            ambientFlakes.add(createAmbientFlake(width, rng.nextFloat() * height, layer))
        }
    }

    private fun createAmbientFlake(
        width: Float,
        startY: Float,
        layer: Int,
    ): AmbientFlake {
        val radius =
            when (layer) {
                0 -> rng.nextFloat() * 1.8f + 1.4f
                1 -> rng.nextFloat() * 2.5f + 2.6f
                else -> rng.nextFloat() * 3.8f + 4.8f
            }
        val speedY =
            when (layer) {
                0 -> rng.nextFloat() * 26f + 28f
                1 -> rng.nextFloat() * 38f + 52f
                else -> rng.nextFloat() * 44f + 78f
            }
        val alpha =
            when (layer) {
                0 -> rng.nextFloat() * 0.22f + 0.18f
                1 -> rng.nextFloat() * 0.28f + 0.42f
                else -> rng.nextFloat() * 0.20f + 0.24f
            }
        return AmbientFlake(
            x = rng.nextFloat() * width,
            y = startY,
            radius = radius,
            speedY = speedY,
            baseVx = (rng.nextFloat() - 0.45f) * 14f,
            driftAmplitude = rng.nextFloat() * 24f + 10f,
            driftFrequency = rng.nextFloat() * 0.9f + 0.45f,
            driftPhase = rng.nextFloat() * (2f * PI.toFloat()),
            rotation = rng.nextFloat() * 360f,
            rotationSpeed = (rng.nextFloat() - 0.5f) * 48f,
            alpha = alpha,
            depthLayer = layer,
            isCrystal = layer == 1 && rng.nextFloat() < 0.22f,
        )
    }

    fun emitWipedSnow(
        windowX: Float,
        windowY: Float,
        swipeVx: Float,
        swipeVy: Float,
        amount: Float,
    ) {
        if (viewportWidth <= 0f || viewportHeight <= 0f) return
        // Subtle finger-wipe trail
        if (wipeTrail.size < 48) {
            wipeTrail.add(
                WipeTrailPoint(
                    x = windowX,
                    y = windowY,
                    alpha = 0.34f,
                    radius = 12f + rng.nextFloat() * 8f,
                ),
            )
        }

        val count = (2 + (amount * 5f).toInt()).coerceIn(2, 7)
        for (i in 0 until count) {
            if (detachedParticles.size >= 160) {
                detachedParticles.removeAt(0)
            }
            val isClump = i == 0 && amount > 0.45f && rng.nextFloat() < 0.35f
            val scatterAngle = (rng.nextFloat() - 0.5f) * 2.2f
            val vx = (swipeVx * 0.18f).coerceIn(-160f, 160f) + sin(scatterAngle) * (35f + rng.nextFloat() * 55f)
            val vy = (swipeVy * 0.12f).coerceIn(-60f, 120f) - rng.nextFloat() * 48f + 18f
            detachedParticles.add(
                DetachedSnowParticle(
                    x = windowX + (rng.nextFloat() - 0.5f) * 18f,
                    y = windowY + (rng.nextFloat() - 0.5f) * 10f,
                    vx = vx,
                    vy = vy,
                    radius = if (isClump) rng.nextFloat() * 2.8f + 3.6f else rng.nextFloat() * 2.2f + 1.4f,
                    rotation = rng.nextFloat() * 360f,
                    rotationSpeed = (rng.nextFloat() - 0.5f) * 240f,
                    alpha = if (isClump) 0.92f else 0.78f + rng.nextFloat() * 0.2f,
                    life = 0f,
                    maxLife = 1.6f + rng.nextFloat() * 1.4f,
                    isClump = isClump,
                    canSplit = isClump,
                ),
            )
        }
    }

    fun step(dtSeconds: Float) {
        val dt = dtSeconds.coerceIn(0.001f, 0.05f)
        elapsedSeconds += dt
        val w = viewportWidth
        val h = viewportHeight
        if (w <= 0f || h <= 0f) return

        val globalWind = sin(elapsedSeconds * 0.35f) * 12f + 6f

        for (i in 0 until ambientFlakes.size) {
            val f = ambientFlakes[i]
            val sway = sin(elapsedSeconds * f.driftFrequency + f.driftPhase) * f.driftAmplitude
            f.x += (f.baseVx + globalWind + sway) * dt
            f.y += f.speedY * dt
            f.rotation = (f.rotation + f.rotationSpeed * dt) % 360f

            if (f.x < -20f) f.x = w + 16f
            if (f.x > w + 20f) f.x = -16f

            if (f.y > h + 24f) {
                ambientFlakes[i] = createAmbientFlake(w, -16f - rng.nextFloat() * 30f, f.depthLayer)
            }
        }

        val gravity = 520f
        var idx = detachedParticles.size - 1
        while (idx >= 0) {
            val p = detachedParticles[idx]
            p.life += dt
            p.vy += gravity * dt
            // Air drag
            p.vx *= (1f - 1.4f * dt).coerceAtLeast(0.8f)
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.rotation = (p.rotation + p.rotationSpeed * dt) % 360f

            // Occasional natural clump breakup mid-fall
            if (p.canSplit && p.life > 0.22f && p.vy > 80f && rng.nextFloat() < 0.06f) {
                p.canSplit = false
                p.radius *= 0.65f
                if (detachedParticles.size < 160) {
                    detachedParticles.add(
                        DetachedSnowParticle(
                            x = p.x + 4f,
                            y = p.y + 2f,
                            vx = p.vx + (rng.nextFloat() - 0.5f) * 65f,
                            vy = p.vy * 0.8f - 18f,
                            radius = (p.radius * 0.85f).coerceAtLeast(1.4f),
                            rotation = rng.nextFloat() * 360f,
                            rotationSpeed = -p.rotationSpeed,
                            alpha = p.alpha * 0.9f,
                            life = p.life,
                            maxLife = p.maxLife,
                            isClump = false,
                            canSplit = false,
                        ),
                    )
                }
            }

            if (p.life >= p.maxLife || p.y > h + 24f) {
                detachedParticles.removeAt(idx)
            }
            idx--
        }

        var trailIdx = wipeTrail.size - 1
        while (trailIdx >= 0) {
            val t = wipeTrail[trailIdx]
            t.alpha -= dt * 1.4f
            t.radius += dt * 10f
            if (t.alpha <= 0f) {
                wipeTrail.removeAt(trailIdx)
            }
            trailIdx--
        }

        frameTick++
    }

    fun draw(scope: DrawScope, isLightScheme: Boolean) {
        // Read frameTick so Compose invalidates draw on each frame
        @Suppress("UNUSED_EXPRESSION")
        frameTick
        with(scope) {
            updateViewport(size.width, size.height)

            val snowColor = if (isLightScheme) Color(0xFFFFFFFF) else Color(0xFFF3F7FC)
            val shadowTint = if (isLightScheme) Color(0xFF94A3B8) else Color(0xFF64748B)

            // 1. Ambient snowfall
            for (i in 0 until ambientFlakes.size) {
                val f = ambientFlakes[i]
                val center = Offset(f.x, f.y)
                if (f.depthLayer == 2) {
                    drawCircle(
                        brush =
                            Brush.radialGradient(
                                colors =
                                    listOf(
                                        snowColor.copy(alpha = f.alpha),
                                        snowColor.copy(alpha = f.alpha * 0.45f),
                                        Color.Transparent,
                                    ),
                                center = center,
                                radius = f.radius * 1.7f,
                            ),
                        radius = f.radius * 1.7f,
                        center = center,
                    )
                } else if (f.isCrystal) {
                    drawMiniCrystal(center, f.radius * 1.35f, f.rotation, snowColor.copy(alpha = f.alpha))
                } else {
                    if (isLightScheme && f.depthLayer == 1) {
                        drawCircle(
                            color = shadowTint.copy(alpha = f.alpha * 0.28f),
                            radius = f.radius + 0.6f,
                            center = Offset(center.x + 0.5f, center.y + 0.8f),
                        )
                    }
                    drawCircle(
                        color = snowColor.copy(alpha = f.alpha),
                        radius = f.radius,
                        center = center,
                    )
                }
            }

            // 2. Subtle finger-wipe trail
            for (i in 0 until wipeTrail.size) {
                val t = wipeTrail[i]
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            colors =
                                listOf(
                                    snowColor.copy(alpha = t.alpha * 0.5f),
                                    Color.Transparent,
                                ),
                            center = Offset(t.x, t.y),
                            radius = t.radius,
                        ),
                    radius = t.radius,
                    center = Offset(t.x, t.y),
                )
            }

            // 3. Detached wiped snow particles & clumps
            for (i in 0 until detachedParticles.size) {
                val p = detachedParticles[i]
                val fade = (1f - (p.life / p.maxLife)).coerceIn(0f, 1f)
                val alpha = p.alpha * fade
                val center = Offset(p.x, p.y)
                if (p.isClump) {
                    withTransform({
                        rotate(degrees = p.rotation, pivot = center)
                    }) {
                        drawCircle(
                            color = shadowTint.copy(alpha = alpha * 0.3f),
                            radius = p.radius * 1.05f,
                            center = Offset(center.x + 1f, center.y + 1.5f),
                        )
                        drawCircle(
                            color = snowColor.copy(alpha = alpha),
                            radius = p.radius,
                            center = center,
                        )
                        drawCircle(
                            color = snowColor.copy(alpha = alpha * 0.88f),
                            radius = p.radius * 0.72f,
                            center = Offset(center.x - p.radius * 0.45f, center.y + p.radius * 0.2f),
                        )
                    }
                } else {
                    drawCircle(
                        color = snowColor.copy(alpha = alpha),
                        radius = p.radius,
                        center = center,
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawMiniCrystal(
    center: Offset,
    radius: Float,
    rotation: Float,
    color: Color,
) {
    withTransform({
        rotate(degrees = rotation, pivot = center)
    }) {
        val stroke = (radius * 0.28f).coerceAtLeast(1f)
        for (arm in 0 until 3) {
            val angle = arm * (PI.toFloat() / 3f)
            val dx = cos(angle) * radius
            val dy = sin(angle) * radius
            drawLine(
                color = color,
                start = Offset(center.x - dx, center.y - dy),
                end = Offset(center.x + dx, center.y + dy),
                strokeWidth = stroke,
            )
        }
    }
}

@Composable
fun GlobalSnowfallOverlay(
    system: SnowParticleSystem,
    isLightScheme: Boolean,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(system) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = (frameNanos - lastNanos) / 1_000_000_000f
                    system.step(dt)
                }
                lastNanos = frameNanos
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        system.draw(this, isLightScheme = isLightScheme)
    }
}
