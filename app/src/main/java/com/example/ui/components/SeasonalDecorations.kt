package com.example.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val HolidayGold = Color(0xFFD9A441)
private val HolidayGoldGlow = Color(0xFFF6D379)

/**
 * Reusable hovering Christmas floral garland with poinsettias, holly leaves, berries,
 * pine sprigs, soft ambient golden glow, drop shadow, and twinkling stars.
 */
@Composable
fun FloatingChristmasGarland(
    modifier: Modifier = Modifier,
    height: Dp = 94.dp,
    onDarkSurface: Boolean = isSystemInDarkTheme()
) {
    val infiniteTransition = rememberInfiniteTransition(label = "christmas_garland_hover")

    val hoverOffsetY by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2700, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hover_y"
    )
    val swayDegrees by infiniteTransition.animateFloat(
        initialValue = -1.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hover_sway"
    )
    val breatheScale by infiniteTransition.animateFloat(
        initialValue = 0.99f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3100, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hover_scale"
    )
    val sparklePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sparkle_phase"
    )

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_christmas_flowers)
    } else {
        null
    }

    val glowAlphaCore = if (onDarkSurface) 0.34f else 0.24f
    val glowAlphaEdge = if (onDarkSurface) 0.14f else 0.08f
    val shadowAlpha = if (onDarkSurface) 0.28f else 0.14f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val center = Offset(size.width / 2f, size.height * 0.52f + hoverOffsetY.dp.toPx() * 0.5f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        HolidayGoldGlow.copy(alpha = glowAlphaCore),
                        HolidayGold.copy(alpha = glowAlphaEdge),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.height * 1.6f
                ),
                radius = size.height * 1.6f,
                center = center
            )

            // Soft grounded shadow below the garland so it visually hovers above the title
            val shadowCenter = Offset(size.width / 2f, size.height * 0.90f)
            val shadowScale = 1f - (hoverOffsetY / 42f)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = shadowAlpha * shadowScale),
                        Color.Transparent
                    ),
                    center = shadowCenter,
                    radius = (size.width * 0.36f).coerceAtLeast(1f)
                ),
                topLeft = Offset(size.width * 0.16f, size.height * 0.79f),
                size = Size(size.width * 0.68f, size.height * 0.21f)
            )

            // Twinkling 4-point golden stars orbiting gently around the flowers
            val stars = listOf(
                Triple(0.11f, 0.28f, 0.0f),
                Triple(0.25f, 0.12f, 1.3f),
                Triple(0.74f, 0.13f, 2.5f),
                Triple(0.89f, 0.30f, 3.7f),
                Triple(0.50f, 0.07f, 0.8f),
                Triple(0.19f, 0.78f, 4.8f),
                Triple(0.81f, 0.76f, 5.5f)
            )
            stars.forEach { (fx, fy, phaseOffset) ->
                val pulse = (sin(sparklePhase + phaseOffset) + 1f) / 2f
                val twinkleAlpha = 0.30f + 0.70f * pulse
                val starRadius = (3.4f + 3.0f * pulse).dp.toPx()
                val driftY = (cos(sparklePhase + phaseOffset) * 2.8f).dp.toPx()
                val sx = size.width * fx
                val sy = size.height * fy + driftY
                drawPath(
                    path = buildFourPointStar(sx, sy, starRadius, starRadius * 0.32f),
                    color = if (onDarkSurface) HolidayGoldGlow.copy(alpha = twinkleAlpha)
                    else HolidayGold.copy(alpha = twinkleAlpha)
                )
            }
        }

        AsyncImage(
            model = R.drawable.img_christmas_flowers,
            contentDescription = stringResource(R.string.cd_christmas_garland),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(height - 4.dp)
                .graphicsLayer {
                    translationY = hoverOffsetY.dp.toPx()
                    rotationZ = swayDegrees
                    scaleX = breatheScale
                    scaleY = breatheScale
                }
                .testTag("christmas_flowers_garland")
        )
    }
}

/**
 * Festive Overview Header where the botanical Christmas poinsettia garland
 * hovers directly above and slightly overlaps the ClearSpend logo & title.
 */
@Composable
fun OverviewHolidayHeader(
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp)
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FloatingChristmasGarland(
            height = 96.dp,
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(2f)
        )

        // ClearSpend Title Row tucked right underneath the hovering garland
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-12).dp)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.size(48.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_clearspend_logo),
                    contentDescription = stringResource(R.string.cd_app_logo),
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .alpha(0.95f)
                    .testTag("settings_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

private fun buildFourPointStar(
    cx: Float,
    cy: Float,
    outerR: Float,
    innerR: Float
): Path {
    val path = Path()
    for (i in 0 until 8) {
        val angle = (i * PI / 4.0) - (PI / 2.0)
        val r = if (i % 2 == 0) outerR else innerR
        val x = cx + (cos(angle) * r).toFloat()
        val y = cy + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
