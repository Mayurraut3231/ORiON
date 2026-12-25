package raut.mayur.orion.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private const val SNOW_BIN_COUNT = 26

class SnowCapState(
    seedKey: Any,
    initialFill: Float,
    val maxThicknessDp: Dp,
) {
    private val rng = Random(seedKey.hashCode())
    val bins = FloatArray(SNOW_BIN_COUNT)
    private val profileWeights = FloatArray(SNOW_BIN_COUNT)
    private val lastWipedMillis = LongArray(SNOW_BIN_COUNT)
    val speckOffsets = List(10) {
        Triple(
            rng.nextFloat(), // x fraction
            rng.nextFloat(), // y fraction
            rng.nextFloat() * 1.4f + 0.9f, // radius
        )
    }

    var version by mutableLongStateOf(0L)
        private set

    init {
        val base = initialFill.coerceIn(0.35f, 0.92f)
        for (i in 0 until SNOW_BIN_COUNT) {
            val t = i.toFloat() / (SNOW_BIN_COUNT - 1)
            val edgeTaper = sin(t * PI.toFloat()).coerceIn(0.35f, 1f)
            val organic = 0.72f + rng.nextFloat() * 0.45f
            val clump = if (rng.nextFloat() < 0.16f) 0.18f else 0f
            profileWeights[i] = ((organic + clump) * (0.55f + 0.45f * edgeTaper)).coerceIn(0.35f, 1.15f)
            bins[i] = (base * profileWeights[i]).coerceIn(0f, 1f)
        }
    }

    fun wipeRange(
        startFraction: Float,
        endFraction: Float,
        radiusFraction: Float = 0.11f,
    ): Float {
        val minF = minOf(startFraction, endFraction) - radiusFraction
        val maxF = maxOf(startFraction, endFraction) + radiusFraction
        var removedTotal = 0f
        val now = currentTimeMillisCompat()
        for (i in 0 until SNOW_BIN_COUNT) {
            val binF = i.toFloat() / (SNOW_BIN_COUNT - 1)
            if (binF in minF..maxF) {
                val dist =
                    when {
                        binF < minOf(startFraction, endFraction) -> minOf(startFraction, endFraction) - binF
                        binF > maxOf(startFraction, endFraction) -> binF - maxOf(startFraction, endFraction)
                        else -> 0f
                    }
                val falloff = (1f - (dist / radiusFraction)).coerceIn(0f, 1f)
                if (falloff > 0f && bins[i] > 0.02f) {
                    val prev = bins[i]
                    val next = (prev * (1f - falloff * 0.92f)).let { if (it < 0.06f) 0f else it }
                    removedTotal += (prev - next)
                    bins[i] = next
                    lastWipedMillis[i] = now
                }
            }
        }
        if (removedTotal > 0f) {
            version++
        }
        return removedTotal
    }

    fun regenerateStep(dtSeconds: Float) {
        val now = currentTimeMillisCompat()
        var changed = false
        for (i in 0 until SNOW_BIN_COUNT) {
            val target = (0.82f * profileWeights[i]).coerceIn(0.25f, 1f)
            if (bins[i] < target && (now - lastWipedMillis[i]) > 2600L) {
                bins[i] = (bins[i] + dtSeconds * 0.045f).coerceAtMost(target)
                changed = true
            }
        }
        if (changed) {
            version++
        }
    }
}

private var fallbackClockMs = 1_000_000L

private fun currentTimeMillisCompat(): Long {
    // Monotonic tick is sufficient for cooldown timing across KMP targets
    fallbackClockMs += 16L
    return fallbackClockMs
}

@Composable
fun SnowCapBox(
    shape: Shape,
    seedKey: Any,
    modifier: Modifier = Modifier,
    maxSnowHeight: Dp = 12.dp,
    initialFill: Float = 0.78f,
    interactiveWipe: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val isChristmas = LocalChristmasTheme.current
    if (!isChristmas) {
        Box(modifier = modifier, content = content)
        return
    }

    val snowSystem = LocalSnowParticleSystem.current
    val isDark = MaterialTheme.colorScheme.background.luminance() <= 0.5f
    val capState =
        remember(seedKey) {
            SnowCapState(
                seedKey = seedKey,
                initialFill = initialFill,
                maxThicknessDp = maxSnowHeight,
            )
        }

    LaunchedEffect(capState) {
        while (true) {
            delay(350L)
            capState.regenerateStep(0.35f)
        }
    }

    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var lastLocalX by remember { mutableFloatStateOf(-1f) }
    var lastLocalY by remember { mutableFloatStateOf(-1f) }

    val wipeModifier =
        if (interactiveWipe) {
            Modifier.pointerInput(capState, snowSystem) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val active = event.changes.firstOrNull() ?: continue
                        if (active.changedToDownIgnoreConsumed()) {
                            lastLocalX = active.position.x
                            lastLocalY = active.position.y
                            continue
                        }
                        if (!active.pressed) {
                            lastLocalX = -1f
                            lastLocalY = -1f
                            continue
                        }

                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val heightPx = size.height.toFloat().coerceAtLeast(1f)
                        val pos = active.position
                        val prevX = if (lastLocalX >= 0f) lastLocalX else pos.x
                        val prevY = if (lastLocalY >= 0f) lastLocalY else pos.y
                        val dx = pos.x - prevX
                        val dy = pos.y - prevY

                        // Wipe when finger swipes anywhere across the poster/component
                        val inBounds = pos.x in 0f..widthPx && pos.y in 0f..heightPx
                        if (inBounds && (abs(dx) > 1.5f || abs(dy) > 1.5f)) {
                            val startF = (prevX / widthPx).coerceIn(0f, 1f)
                            val endF = (pos.x / widthPx).coerceIn(0f, 1f)
                            val removed = capState.wipeRange(startF, endF, radiusFraction = 0.16f)
                            if (removed > 0.02f && snowSystem != null) {
                                val layoutCoords = coords
                                if (layoutCoords != null && layoutCoords.isAttached) {
                                    val snowEdgeY = (maxSnowHeight.toPx() * 0.6f).coerceIn(0f, heightPx)
                                    val winPos = layoutCoords.localToWindow(Offset(pos.x.coerceIn(0f, widthPx), snowEdgeY))
                                    snowSystem.emitWipedSnow(
                                        windowX = winPos.x,
                                        windowY = winPos.y,
                                        swipeVx = dx * 28f,
                                        swipeVy = dy * 28f,
                                        amount = removed,
                                    )
                                }
                            }
                        }
                        lastLocalX = pos.x
                        lastLocalY = pos.y
                    }
                }
            }
        } else {
            Modifier
        }

    Box(
        modifier =
            modifier
                .onGloballyPositioned { coords = it }
                .then(wipeModifier),
    ) {
        content()

        // Accumulated snow layer clipped to the component's exact shape
        Canvas(
            modifier =
                Modifier
                    .matchParentSize()
                    .clip(shape),
        ) {
            @Suppress("UNUSED_EXPRESSION")
            capState.version

            val w = size.width
            val maxH = capState.maxThicknessDp.toPx().coerceAtMost(size.height * 0.25f)
            if (w <= 0f || maxH <= 0f) return@Canvas

            val snowPath = Path()
            val shadowPath = Path()
            val stepX = w / (SNOW_BIN_COUNT - 1)

            snowPath.moveTo(0f, 0f)
            shadowPath.moveTo(0f, 0f)

            val firstY = capState.bins[0] * maxH
            snowPath.lineTo(0f, firstY)
            shadowPath.lineTo(0f, firstY + if (capState.bins[0] > 0.05f) 2.5f else 0f)

            for (i in 1 until SNOW_BIN_COUNT) {
                val prevX = (i - 1) * stepX
                val prevY = capState.bins[i - 1] * maxH
                val currX = i * stepX
                val currY = capState.bins[i] * maxH
                val midX = (prevX + currX) * 0.5f
                val midY = (prevY + currY) * 0.5f
                snowPath.quadraticTo(prevX, prevY, midX, midY)

                val prevShadowY = prevY + if (capState.bins[i - 1] > 0.05f) 2.6f else 0f
                val currShadowY = currY + if (capState.bins[i] > 0.05f) 2.6f else 0f
                shadowPath.quadraticTo(prevX, prevShadowY, midX, (prevShadowY + currShadowY) * 0.5f)
            }

            val lastY = capState.bins[SNOW_BIN_COUNT - 1] * maxH
            snowPath.lineTo(w, lastY)
            snowPath.lineTo(w, 0f)
            snowPath.close()

            shadowPath.lineTo(w, lastY + if (capState.bins[SNOW_BIN_COUNT - 1] > 0.05f) 2.6f else 0f)
            shadowPath.lineTo(w, 0f)
            shadowPath.close()

            // Soft shadow under accumulated snow
            val shadowColor = if (isDark) Color(0xFF475569).copy(alpha = 0.36f) else Color(0xFF94A3B8).copy(alpha = 0.32f)
            drawPath(path = shadowPath, color = shadowColor)

            // Main fluffy snow cap with subtle top-to-bottom depth gradient
            val topColor = if (isDark) Color(0xFFFFFFFF).copy(alpha = 0.96f) else Color(0xFFFFFFFF).copy(alpha = 0.97f)
            val bottomColor = if (isDark) Color(0xFFE2ECF8).copy(alpha = 0.86f) else Color(0xFFF1F5F9).copy(alpha = 0.88f)
            drawPath(
                path = snowPath,
                brush =
                    Brush.verticalGradient(
                        colors = listOf(topColor, bottomColor),
                        startY = 0f,
                        endY = maxH,
                    ),
            )

            // Tiny resting snow particles/specks near remaining snow
            val speckColor = if (isDark) Color(0xFFF8FAFC) else Color.White
            capState.speckOffsets.forEach { (fx, fy, r) ->
                val binIdx = (fx * (SNOW_BIN_COUNT - 1)).roundToInt().coerceIn(0, SNOW_BIN_COUNT - 1)
                val localLevel = capState.bins[binIdx]
                if (localLevel > 0.18f) {
                    val sx = fx * w
                    val sy = localLevel * maxH + fy * 4.5f + 1.5f
                    drawCircle(
                        color = speckColor.copy(alpha = localLevel * 0.65f),
                        radius = r,
                        center = Offset(sx, sy),
                    )
                }
            }
        }
    }
}
