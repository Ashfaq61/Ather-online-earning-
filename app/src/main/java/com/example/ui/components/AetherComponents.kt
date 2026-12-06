package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SovereignViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AetherPanelCard(
    modifier: Modifier = Modifier,
    borderColor: Color = BorderGlow,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MidnightNavy.copy(alpha = 0.92f)),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color = ElectricCyan,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    accent: Color = ElectricCyan,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = DeepSlate,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = TextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ProviderStatusBanner(
    noticeText: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = AmberWarning.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = "Direct AI Provider Notice",
                tint = AmberWarning,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = noticeText,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun AnimatedAiBrainCanvas(
    isThinking: Boolean,
    activeCount: Int,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "aether_brain")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isThinking) 2400 else 5500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbital_phase"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_pulse"
    )

    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        SovereignViolet.copy(alpha = 0.22f),
                        ElectricCyan.copy(alpha = 0.08f),
                        MidnightNavy
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val baseRadius = size.minDimension * 0.34f

            drawCircle(
                color = ElectricCyan.copy(alpha = 0.22f),
                radius = baseRadius * 1.15f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = SovereignViolet.copy(alpha = 0.30f),
                radius = baseRadius * 0.78f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.2.dp.toPx())
            )

            val nodeCount = 8
            val outerNodes = (0 until nodeCount).map { idx ->
                val angle = phase + idx * (Math.PI * 2.0 / nodeCount).toFloat()
                Offset(
                    x = cx + cos(angle) * baseRadius * 1.05f,
                    y = cy + sin(angle) * baseRadius * 1.05f
                )
            }

            outerNodes.forEachIndexed { i, pt ->
                drawLine(
                    color = if (i % 2 == 0) ElectricCyan.copy(alpha = 0.45f) else SovereignViolet.copy(alpha = 0.45f),
                    start = Offset(cx, cy),
                    end = pt,
                    strokeWidth = 1.5.dp.toPx()
                )
                val nextPt = outerNodes[(i + 1) % outerNodes.size]
                drawLine(
                    color = ElectricCyan.copy(alpha = 0.18f),
                    start = pt,
                    end = nextPt,
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(
                    color = if (i % 2 == 0) ElectricCyan else SovereignViolet,
                    radius = 4.dp.toPx(),
                    center = pt
                )
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ElectricCyan.copy(alpha = 0.85f * pulse),
                        SovereignViolet.copy(alpha = 0.5f * pulse),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = baseRadius * 0.55f
                ),
                radius = baseRadius * 0.55f,
                center = Offset(cx, cy)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (isThinking) AmberWarning else EmeraldVerified)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isThinking) "CEO REASONING" else "CEO CORE ONLINE",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan
            )
            Text(
                text = "$activeCount active agents",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

fun statusColor(status: String): Color {
    return when (status.uppercase()) {
        "ACTIVE", "COMPLETED", "ONLINE", "PASSED", "APPROVED", "VERIFIED_ELIGIBLE", "INCOME_VERIFIED",
        "PASS", "OK", "OK_FALLBACK", "RESOLVED", "VERIFIED_FACT", "VERIFIED_RECOVERED", "RECONCILED",
        "SUCCEEDED", "AUTHORIZED_API_SESSION", "IMPLEMENTED", "SUCCESS" -> EmeraldVerified
        "RUNNING", "RECOVERING", "QUEUED", "SANDBOX", "IDLE", "READY_FOR_APPROVAL", "SANDBOX_DRAFT",
        "DRAFTED", "NOT_TESTED", "PREPARED", "SUBMITTED", "PROCESSING", "ADAPTED", "ESTIMATE", "PREDICTION" -> ElectricCyan
        "AWAITING_APPROVAL", "AWAITING_USER_APPROVAL", "PENDING", "UNVERIFIED", "KEY_NOT_CONFIGURED",
        "RATE_LIMITED", "MODEL_UNAVAILABLE", "INCOME_PENDING", "NOT_CONFIGURED", "OPEN", "PAUSED",
        "ROLLED_BACK", "SPEND_CAP", "MANUAL_RECORD_ONLY", "PAT_NOT_CONFIGURED", "UNKNOWN",
        "DEGRADED", "NEEDS_AUTHORIZATION", "CONFIG_REQUIRED", "DETECTED" -> AmberWarning
        "FAILED", "BLOCKED", "REJECTED", "RESTRICTED", "ERROR", "AUTH_ERROR", "CREDITS_REQUIRED",
        "PERMISSION_ERROR", "UNREACHABLE", "SERVER_ERROR", "EXPENSE", "TEST_FAILED", "FAIL",
        "REFUND_REVIEW", "ESCALATED_FAILED", "FAILED_ASSUMPTION", "CRITICAL", "UNAUTHORIZED" -> CrimsonAlert
        else -> TextSecondary
    }
}
