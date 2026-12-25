package raut.mayur.orion.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import org.jetbrains.compose.resources.painterResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.christmas_bg_dark
import simpmusic.composeapp.generated.resources.christmas_bg_light

val LocalChristmasTheme = staticCompositionLocalOf { false }

@Composable
fun ChristmasBackground(
    isLightScheme: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(if (isLightScheme) Res.drawable.christmas_bg_light else Res.drawable.christmas_bg_dark),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        if (isLightScheme) {
                            Color.White.copy(alpha = 0.08f)
                        } else {
                            Color.Black.copy(alpha = 0.14f)
                        },
                    ),
        )
    }
}

@Composable
fun SantaHatOverlay(
    modifier: Modifier = Modifier,
    tiltDegrees: Float = -18f,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        withTransform({
            rotate(degrees = tiltDegrees, pivot = Offset(w * 0.5f, h * 0.6f))
        }) {
            // Red cone body with curved tip to the right
            val hatPath =
                Path().apply {
                    moveTo(w * 0.14f, h * 0.72f)
                    cubicTo(
                        w * 0.25f,
                        h * 0.18f,
                        w * 0.62f,
                        h * 0.06f,
                        w * 0.86f,
                        h * 0.36f,
                    )
                    cubicTo(
                        w * 0.74f,
                        h * 0.42f,
                        w * 0.72f,
                        h * 0.58f,
                        w * 0.82f,
                        h * 0.72f,
                    )
                    close()
                }
            drawPath(hatPath, color = Color(0xFFD62828))

            // Subtle highlight on left side of the cone
            val highlightPath =
                Path().apply {
                    moveTo(w * 0.22f, h * 0.66f)
                    cubicTo(
                        w * 0.29f,
                        h * 0.32f,
                        w * 0.45f,
                        h * 0.20f,
                        w * 0.58f,
                        h * 0.22f,
                    )
                    cubicTo(
                        w * 0.44f,
                        h * 0.30f,
                        w * 0.35f,
                        h * 0.48f,
                        w * 0.32f,
                        h * 0.66f,
                    )
                    close()
                }
            drawPath(highlightPath, color = Color(0xFFEF4444).copy(alpha = 0.65f))

            // White fluffy brim
            drawRoundRect(
                color = Color(0xFFFDFCFB),
                topLeft = Offset(w * 0.08f, h * 0.66f),
                size = Size(w * 0.80f, h * 0.22f),
                cornerRadius = CornerRadius(h * 0.11f, h * 0.11f),
            )

            // White pom-pom at the tip
            drawCircle(
                color = Color(0xFFFDFCFB),
                radius = w * 0.13f,
                center = Offset(w * 0.87f, h * 0.38f),
            )
        }
    }
}

@Composable
fun HollyBerryOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Left green holly leaf
        val leftLeaf =
            Path().apply {
                moveTo(w * 0.52f, h * 0.50f)
                quadraticTo(w * 0.18f, h * 0.15f, w * 0.06f, h * 0.45f)
                quadraticTo(w * 0.22f, h * 0.78f, w * 0.52f, h * 0.50f)
                close()
            }
        drawPath(leftLeaf, color = Color(0xFF1F7A3E))

        // Right green holly leaf
        val rightLeaf =
            Path().apply {
                moveTo(w * 0.50f, h * 0.52f)
                quadraticTo(w * 0.68f, h * 0.10f, w * 0.94f, h * 0.28f)
                quadraticTo(w * 0.82f, h * 0.68f, w * 0.50f, h * 0.52f)
                close()
            }
        drawPath(rightLeaf, color = Color(0xFF166534))

        // Three bright red berries
        val berryColor = Color(0xFFDC2626)
        val berryRadius = w * 0.11f
        drawCircle(berryColor, radius = berryRadius, center = Offset(w * 0.46f, h * 0.46f))
        drawCircle(berryColor, radius = berryRadius, center = Offset(w * 0.59f, h * 0.54f))
        drawCircle(berryColor, radius = berryRadius, center = Offset(w * 0.43f, h * 0.62f))
    }
}
