package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DurvaEmerald
import com.example.ui.theme.DurvaGold
import com.example.ui.theme.DurvaSuccess
import com.example.ui.theme.DurvaWarning

/**
 * Pure alpha-transparent vector brand emblem so there are never white-box border glitches
 * across light, dark, or vertical-colored surfaces.
 */
@Composable
fun DurvaKavachLogo(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    shieldTint: Color = DurvaGold,
    leafTint: Color = Color(0xFF2EA44F)
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "PS Durva Kavach transparent brand emblem" }
    ) {
        val w = this.size.width
        val h = this.size.height

        val shieldPath = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.86f, h * 0.22f)
            quadraticTo(w * 0.86f, h * 0.64f, w * 0.50f, h * 0.92f)
            quadraticTo(w * 0.14f, h * 0.64f, w * 0.14f, h * 0.22f)
            close()
        }

        drawPath(
            path = shieldPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    shieldTint.copy(alpha = 0.22f),
                    leafTint.copy(alpha = 0.14f)
                )
            )
        )
        drawPath(
            path = shieldPath,
            color = shieldTint,
            style = Stroke(width = w * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Inner leaf / sprout motif
        val leafPath = Path().apply {
            moveTo(w * 0.34f, h * 0.66f)
            quadraticTo(w * 0.36f, h * 0.36f, w * 0.66f, h * 0.30f)
            quadraticTo(w * 0.64f, h * 0.58f, w * 0.34f, h * 0.66f)
            close()
        }
        drawPath(path = leafPath, color = leafTint.copy(alpha = 0.88f))
        drawLine(
            color = shieldTint,
            start = Offset(w * 0.34f, h * 0.66f),
            end = Offset(w * 0.58f, h * 0.38f),
            strokeWidth = w * 0.045f,
            cap = StrokeCap.Round
        )

        // Route / telemetry nodes
        drawCircle(color = shieldTint, radius = w * 0.055f, center = Offset(w * 0.32f, h * 0.34f))
        drawCircle(color = shieldTint, radius = w * 0.055f, center = Offset(w * 0.68f, h * 0.60f))
    }
}

@Composable
fun EditableFieldLabel(
    text: String,
    fieldKey: String,
    editModeEnabled: Boolean,
    style: TextStyle,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxLines: Int = 1,
    onEditRequested: (fieldKey: String, currentText: String) -> Unit
) {
    if (!editModeEnabled) {
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    } else {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = DurvaGold.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, DurvaGold),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onEditRequested(fieldKey, text) }
                .testTag("edit_label_$fieldKey")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = text,
                    style = style,
                    color = color,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Edit $fieldKey label",
                    tint = DurvaGold,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun FieldLabelEditDialog(
    fieldKey: String,
    initialLabel: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onReset: () -> Unit
) {
    var value by remember(fieldKey, initialLabel) { mutableStateOf(initialLabel) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("No-Code UI Override") },
        text = {
            Column {
                Text(
                    "Editing field '$fieldKey'. Changes sync globally across active sessions and offline cache.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it.take(80) },
                    label = { Text("Display Label") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("override_label_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (value.isNotBlank()) onSave(value.trim()) },
                enabled = value.isNotBlank(),
                modifier = Modifier.testTag("save_override_button")
            ) {
                Text("Sync Label")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onReset) { Text("Reset") }
                OutlinedButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun FailoverStatusStrip(
    isOnline: Boolean,
    isReadOnlyFailover: Boolean,
    isSyncing: Boolean,
    pendingCount: Int,
    onSyncClick: () -> Unit
) {
    val bgColor = when {
        !isOnline || isReadOnlyFailover -> DurvaWarning.copy(alpha = 0.14f)
        pendingCount > 0 -> MaterialTheme.colorScheme.primaryContainer
        else -> DurvaSuccess.copy(alpha = 0.12f)
    }
    val fgColor = when {
        !isOnline || isReadOnlyFailover -> DurvaWarning
        pendingCount > 0 -> MaterialTheme.colorScheme.primary
        else -> DurvaEmerald
    }
    val label = when {
        !isOnline -> "Offline Failover (SQLite Cache Active • $pendingCount queued)"
        isReadOnlyFailover -> "Read-Only Secondary Cache (Reconnecting Primary)"
        isSyncing -> "Incremental Delta Sync in progress..."
        pendingCount > 0 -> "$pendingCount pending offline write(s) • Tap to sync"
        else -> "Primary Cloud Connected • Zero Data Loss"
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isOnline && !isSyncing) { onSyncClick() }
            .testTag("failover_status_strip")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(fgColor)
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = when {
                    !isOnline || isReadOnlyFailover -> DurvaIcons.CloudOff
                    isSyncing -> DurvaIcons.Sync
                    else -> DurvaIcons.CloudDone
                },
                contentDescription = "Sync status",
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            AnimatedVisibility(visible = isOnline && !isSyncing) {
                Text(
                    text = "SYNC",
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor
                )
            }
        }
    }
}

@Composable
fun AnimatedFarmer2DIcon(
    modifier: Modifier = Modifier,
    size: Dp = 176.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "farmer_2d_anim")
    val swayPhase by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sway"
    )
    val bobPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bob"
    )
    val sunPulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sun_pulse"
    )

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Farmer 2D animated icon" }
            .testTag("consulting_farmer_icon")
    ) {
        val w = this.size.width
        val h = this.size.height
        val bobY = bobPhase * h * 0.018f

        // Circular 2D sky & field medallion background
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFE0F2FE), Color(0xFFECFDF5))
            ),
            radius = w * 0.47f,
            center = Offset(w * 0.50f, h * 0.50f)
        )
        drawCircle(
            color = Color(0xFF16A34A).copy(alpha = 0.25f),
            radius = w * 0.47f,
            center = Offset(w * 0.50f, h * 0.50f),
            style = Stroke(width = 3.dp.toPx())
        )

        // Pulsing golden sun
        drawCircle(
            color = Color(0xFFFDE68A).copy(alpha = 0.55f),
            radius = w * 0.095f * sunPulse,
            center = Offset(w * 0.74f, h * 0.26f)
        )
        drawCircle(
            color = Color(0xFFF59E0B),
            radius = w * 0.055f,
            center = Offset(w * 0.74f, h * 0.26f)
        )

        // Rolling green farm hill
        val hillPath = Path().apply {
            moveTo(w * 0.08f, h * 0.74f)
            quadraticTo(w * 0.35f, h * 0.62f, w * 0.62f, h * 0.72f)
            quadraticTo(w * 0.80f, h * 0.78f, w * 0.92f, h * 0.70f)
            quadraticTo(w * 0.78f, h * 0.95f, w * 0.50f, h * 0.95f)
            quadraticTo(w * 0.22f, h * 0.95f, w * 0.08f, h * 0.74f)
            close()
        }
        drawPath(path = hillPath, color = Color(0xFF2E7D32))

        // Swaying wheat stalks (left & right)
        rotate(degrees = swayPhase * 6f, pivot = Offset(w * 0.22f, h * 0.78f)) {
            drawLine(
                color = Color(0xFF65A30D),
                start = Offset(w * 0.22f, h * 0.78f),
                end = Offset(w * 0.19f, h * 0.54f),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawOval(
                color = Color(0xFFEAB308),
                topLeft = Offset(w * 0.155f, h * 0.47f),
                size = Size(w * 0.065f, h * 0.11f)
            )
        }
        rotate(degrees = -swayPhase * 6f, pivot = Offset(w * 0.78f, h * 0.78f)) {
            drawLine(
                color = Color(0xFF65A30D),
                start = Offset(w * 0.78f, h * 0.78f),
                end = Offset(w * 0.81f, h * 0.54f),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawOval(
                color = Color(0xFFEAB308),
                topLeft = Offset(w * 0.775f, h * 0.47f),
                size = Size(w * 0.065f, h * 0.11f)
            )
        }

        // Farmer torso / kurta shoulders (with gentle 2D breathing bob)
        val bodyPath = Path().apply {
            moveTo(w * 0.28f, h * 0.86f)
            quadraticTo(w * 0.30f, h * 0.60f + bobY, w * 0.50f, h * 0.60f + bobY)
            quadraticTo(w * 0.70f, h * 0.60f + bobY, w * 0.72f, h * 0.86f)
            close()
        }
        drawPath(path = bodyPath, color = Color(0xFFF8FAFC))
        drawPath(
            path = bodyPath,
            color = Color(0xFF0F766E),
            style = Stroke(width = 2.5.dp.toPx(), join = StrokeJoin.Round)
        )

        // Traditional green shoulder scarf (gamcha)
        val scarfPath = Path().apply {
            moveTo(w * 0.38f, h * 0.61f + bobY)
            lineTo(w * 0.45f, h * 0.84f)
            lineTo(w * 0.55f, h * 0.84f)
            lineTo(w * 0.62f, h * 0.61f + bobY)
            close()
        }
        drawPath(path = scarfPath, color = Color(0xFF15803D))

        // Neck & head
        drawCircle(
            color = Color(0xFFD99B72),
            radius = w * 0.115f,
            center = Offset(w * 0.50f, h * 0.48f + bobY)
        )

        // Eyes & friendly smile
        drawCircle(
            color = Color(0xFF1E293B),
            radius = w * 0.014f,
            center = Offset(w * 0.455f, h * 0.48f + bobY)
        )
        drawCircle(
            color = Color(0xFF1E293B),
            radius = w * 0.014f,
            center = Offset(w * 0.545f, h * 0.48f + bobY)
        )
        drawArc(
            color = Color(0xFF7C2D12),
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(w * 0.45f, h * 0.505f + bobY),
            size = Size(w * 0.10f, h * 0.055f),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )

        // Traditional farmer turban (Pheta) with golden-saffron wrap
        val turbanMain = Path().apply {
            moveTo(w * 0.35f, h * 0.43f + bobY)
            quadraticTo(w * 0.35f, h * 0.25f + bobY, w * 0.50f, h * 0.25f + bobY)
            quadraticTo(w * 0.65f, h * 0.25f + bobY, w * 0.65f, h * 0.43f + bobY)
            quadraticTo(w * 0.50f, h * 0.39f + bobY, w * 0.35f, h * 0.43f + bobY)
            close()
        }
        drawPath(path = turbanMain, color = Color(0xFFD97706))
        drawArc(
            color = Color(0xFFFBBF24),
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(w * 0.37f, h * 0.28f + bobY),
            size = Size(w * 0.26f, h * 0.14f),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
        // Pheta crest accent
        drawCircle(
            color = Color(0xFFFEF3C7),
            radius = w * 0.024f,
            center = Offset(w * 0.50f, h * 0.32f + bobY)
        )
    }
}

