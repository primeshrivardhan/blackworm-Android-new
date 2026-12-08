package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun AnimatedSchedule2DIcon(
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val transition = rememberInfiniteTransition(label = "schedule_2d_anim")
    val handAngle by transition.animateFloat(
        initialValue = -25f,
        targetValue = 335f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "clock_hand"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "schedule_pulse"
    )

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Schedule 2D animated icon" }
    ) {
        val w = this.size.width
        val h = this.size.height

        drawCircle(
            brush = Brush.verticalGradient(listOf(Color(0xFFE0F2FE), Color(0xFFDBEAFE))),
            radius = w * 0.46f,
            center = Offset(w * 0.50f, h * 0.50f)
        )

        // Calendar body
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.22f, h * 0.26f),
            size = Size(w * 0.56f, h * 0.52f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        drawRoundRect(
            color = Color(0xFF1D4ED8),
            topLeft = Offset(w * 0.22f, h * 0.26f),
            size = Size(w * 0.56f, h * 0.16f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        drawRoundRect(
            color = Color(0xFF1E40AF),
            topLeft = Offset(w * 0.22f, h * 0.26f),
            size = Size(w * 0.56f, h * 0.52f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(width = 2.dp.toPx())
        )

        // Binding rings
        drawLine(
            color = Color(0xFF1E3A8A),
            start = Offset(w * 0.36f, h * 0.21f),
            end = Offset(w * 0.36f, h * 0.31f),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFF1E3A8A),
            start = Offset(w * 0.64f, h * 0.21f),
            end = Offset(w * 0.64f, h * 0.31f),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Animated mini clock badge on bottom right
        val clockCenter = Offset(w * 0.68f, h * 0.68f)
        val clockRadius = w * 0.15f * pulse
        drawCircle(color = Color(0xFFF59E0B), radius = clockRadius, center = clockCenter)
        drawCircle(
            color = Color.White,
            radius = clockRadius,
            center = clockCenter,
            style = Stroke(width = 2.dp.toPx())
        )
        rotate(degrees = handAngle, pivot = clockCenter) {
            drawLine(
                color = Color.White,
                start = clockCenter,
                end = Offset(clockCenter.x, clockCenter.y - clockRadius * 0.65f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun AnimatedProduct2DIcon(
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val transition = rememberInfiniteTransition(label = "product_2d_anim")
    val floatOffset by transition.animateFloat(
        initialValue = -0.025f,
        targetValue = 0.025f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_y"
    )
    val leafSway by transition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "leaf_sway"
    )

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Product 2D animated icon" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val dy = floatOffset * h

        drawCircle(
            brush = Brush.verticalGradient(listOf(Color(0xFFFEF3C7), Color(0xFFECFDF5))),
            radius = w * 0.46f,
            center = Offset(w * 0.50f, h * 0.50f)
        )

        // Isometric 2D product box / agro pack
        val boxTop = Path().apply {
            moveTo(w * 0.50f, h * 0.24f + dy)
            lineTo(w * 0.76f, h * 0.36f + dy)
            lineTo(w * 0.50f, h * 0.48f + dy)
            lineTo(w * 0.24f, h * 0.36f + dy)
            close()
        }
        val boxLeft = Path().apply {
            moveTo(w * 0.24f, h * 0.36f + dy)
            lineTo(w * 0.50f, h * 0.48f + dy)
            lineTo(w * 0.50f, h * 0.76f + dy)
            lineTo(w * 0.24f, h * 0.64f + dy)
            close()
        }
        val boxRight = Path().apply {
            moveTo(w * 0.50f, h * 0.48f + dy)
            lineTo(w * 0.76f, h * 0.36f + dy)
            lineTo(w * 0.76f, h * 0.64f + dy)
            lineTo(w * 0.50f, h * 0.76f + dy)
            close()
        }

        drawPath(boxTop, Color(0xFFFBBF24))
        drawPath(boxLeft, Color(0xFFD97706))
        drawPath(boxRight, Color(0xFFB45309))

        // Sprout leaf badge on box
        rotate(degrees = leafSway, pivot = Offset(w * 0.50f, h * 0.34f + dy)) {
            val leaf = Path().apply {
                moveTo(w * 0.44f, h * 0.36f + dy)
                quadraticTo(w * 0.46f, h * 0.20f + dy, w * 0.62f, h * 0.18f + dy)
                quadraticTo(w * 0.58f, h * 0.34f + dy, w * 0.44f, h * 0.36f + dy)
                close()
            }
            drawPath(leaf, Color(0xFF16A34A))
        }
    }
}

@Composable
fun AnimatedDealer2DIcon(
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val transition = rememberInfiniteTransition(label = "dealer_2d_anim")
    val awningPulse by transition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "awning_pulse"
    )
    val glowAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Dealer 2D animated icon" }
    ) {
        val w = this.size.width
        val h = this.size.height

        drawCircle(
            brush = Brush.verticalGradient(listOf(Color(0xFFEDE9FE), Color(0xFFE0E7FF))),
            radius = w * 0.46f,
            center = Offset(w * 0.50f, h * 0.50f)
        )

        // Storefront building
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.23f, h * 0.40f),
            size = Size(w * 0.54f, h * 0.36f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
        )
        drawRoundRect(
            color = Color(0xFF4338CA),
            topLeft = Offset(w * 0.23f, h * 0.40f),
            size = Size(w * 0.54f, h * 0.36f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
            style = Stroke(width = 2.dp.toPx())
        )

        // Awning canopy with gentle breathing motion
        val awningWidth = w * 0.62f * awningPulse
        val awningLeft = (w - awningWidth) * 0.5f
        val awning = Path().apply {
            moveTo(awningLeft + w * 0.06f, h * 0.26f)
            lineTo(awningLeft + awningWidth - w * 0.06f, h * 0.26f)
            lineTo(awningLeft + awningWidth, h * 0.42f)
            lineTo(awningLeft, h * 0.42f)
            close()
        }
        drawPath(awning, Color(0xFF4F46E5))

        // Door & glowing shop window
        drawRoundRect(
            color = Color(0xFF312E81),
            topLeft = Offset(w * 0.31f, h * 0.52f),
            size = Size(w * 0.16f, h * 0.24f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )
        drawRoundRect(
            color = Color(0xFFFBBF24).copy(alpha = glowAlpha),
            topLeft = Offset(w * 0.53f, h * 0.52f),
            size = Size(w * 0.17f, h * 0.15f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )
    }
}

@Composable
fun AnimatedConsultant2DIcon(
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val transition = rememberInfiniteTransition(label = "consultant_2d_anim")
    val bobPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "consultant_bob"
    )
    val badgePulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badge_pulse"
    )

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Consultant 2D animated icon" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val dy = bobPhase * h * 0.018f

        drawCircle(
            brush = Brush.verticalGradient(listOf(Color(0xFFE0F2FE), Color(0xFFF0FDFA))),
            radius = w * 0.46f,
            center = Offset(w * 0.50f, h * 0.50f)
        )

        // Suit torso
        val torso = Path().apply {
            moveTo(w * 0.26f, h * 0.84f)
            quadraticTo(w * 0.30f, h * 0.58f + dy, w * 0.50f, h * 0.58f + dy)
            quadraticTo(w * 0.70f, h * 0.58f + dy, w * 0.74f, h * 0.84f)
            close()
        }
        drawPath(torso, Color(0xFF0B253A))

        // Gold tie / lapel V
        val tie = Path().apply {
            moveTo(w * 0.46f, h * 0.59f + dy)
            lineTo(w * 0.54f, h * 0.59f + dy)
            lineTo(w * 0.50f, h * 0.78f + dy)
            close()
        }
        drawPath(tie, Color(0xFFD4A017))

        // Head
        drawCircle(
            color = Color(0xFFD99B72),
            radius = w * 0.12f,
            center = Offset(w * 0.50f, h * 0.43f + dy)
        )

        // Hair cap
        drawArc(
            color = Color(0xFF1E293B),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(w * 0.38f, h * 0.29f + dy),
            size = Size(w * 0.24f, h * 0.18f)
        )

        // Animated advisor check badge
        val badgeCenter = Offset(w * 0.73f, h * 0.30f)
        drawCircle(
            color = Color(0xFF16A34A),
            radius = w * 0.095f * badgePulse,
            center = badgeCenter
        )
        val check = Path().apply {
            moveTo(badgeCenter.x - w * 0.04f, badgeCenter.y)
            lineTo(badgeCenter.x - w * 0.01f, badgeCenter.y + h * 0.03f)
            lineTo(badgeCenter.x + w * 0.045f, badgeCenter.y - h * 0.03f)
        }
        drawPath(
            path = check,
            color = Color.White,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
