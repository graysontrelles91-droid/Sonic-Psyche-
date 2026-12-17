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
import androidx.compose.foundation.border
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberProvisional
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.DustyPink
import com.example.ui.theme.HairlineSilver
import com.example.ui.theme.Lavender
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.ObsidianDepth
import com.example.ui.theme.PlumBorder
import com.example.ui.theme.PlumElevated
import com.example.ui.theme.SageVerified
import com.example.ui.theme.SilverAccent
import com.example.ui.theme.SilverMist
import com.example.ui.theme.SilverMuted
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun ObsidianCard(
    modifier: Modifier = Modifier,
    accentBorder: Boolean = false,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val borderBrush = if (accentBorder) {
        Brush.linearGradient(listOf(Lavender.copy(alpha = 0.55f), DustyPink.copy(alpha = 0.35f)))
    } else {
        Brush.linearGradient(listOf(PlumBorder.copy(alpha = 0.7f), HairlineSilver))
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(BorderStroke(1.dp, borderBrush), MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium,
        color = DeepPlum.copy(alpha = 0.85f),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            PlumElevated.copy(alpha = 0.42f),
                            ObsidianDepth.copy(alpha = 0.92f)
                        )
                    )
                )
                .padding(padding),
            content = content
        )
    }
}

@Composable
fun SectionEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    accentColor: Color = Lavender
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = accentColor
        )
    }
}

@Composable
fun ProvenanceBadge(
    label: String,
    tone: Color = Lavender,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = tone.copy(alpha = 0.14f),
        border = BorderStroke(0.75.dp, tone.copy(alpha = 0.45f))
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = tone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EditorialDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.75.dp,
        color = HairlineSilver
    )
}

@Composable
fun LuxuryTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        placeholder = if (placeholder.isNotEmpty()) {
            { Text(placeholder, color = SilverMuted) }
        } else null,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Lavender,
            unfocusedBorderColor = PlumBorder,
            focusedLabelColor = Lavender,
            unfocusedLabelColor = SilverAccent,
            cursorColor = Lavender,
            focusedContainerColor = MidnightBlack.copy(alpha = 0.65f),
            unfocusedContainerColor = MidnightBlack.copy(alpha = 0.45f),
            focusedTextColor = SilverMist,
            unfocusedTextColor = SilverMist
        )
    )
}

@Composable
fun EmptyLabState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    ObsidianCard(modifier = modifier, padding = 24.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Lavender.copy(alpha = 0.12f))
                    .border(1.dp, Lavender.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Lavender,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = SilverMist
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = SilverAccent
            )
            if (action != null) {
                Spacer(Modifier.height(6.dp))
                action()
            }
        }
    }
}

@Composable
fun AcousticWaveformPulse(
    modifier: Modifier = Modifier,
    barCount: Int = 28
) {
    val transition = rememberInfiniteTransition(label = "acoustic_pulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    Canvas(modifier = modifier) {
        val spacing = size.width / barCount
        val centerY = size.height / 2f
        val maxAmp = size.height * 0.44f
        for (i in 0 until barCount) {
            val normalized = i.toFloat() / barCount
            val envelope = sin(normalized * PI).toFloat()
            val wave = (0.35f + 0.65f * ((sin(phase + i * 0.48f) + 1f) / 2f)) * envelope
            val h = (maxAmp * wave).coerceAtLeast(4f)
            val x = spacing * i + spacing / 2f
            val color = if (i % 2 == 0) Lavender else DustyPink
            drawLine(
                color = color.copy(alpha = 0.4f + 0.6f * envelope),
                start = Offset(x, centerY - h),
                end = Offset(x, centerY + h),
                strokeWidth = (spacing * 0.42f).coerceAtLeast(2.5f),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun ForensicGaugeRing(
    label: String,
    valueFraction: Float,
    accent: Color = Lavender,
    modifier: Modifier = Modifier
) {
    val pct = (valueFraction.coerceIn(0f, 1f) * 100).toInt()
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(72.dp)) {
            Canvas(modifier = Modifier.size(72.dp)) {
                val stroke = 6.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    color = PlumBorder.copy(alpha = 0.55f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * valueFraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = SilverMist
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SilverAccent
        )
    }
}

@Composable
fun HorizontalBarVisualization(
    items: List<Pair<String, Float>>,
    accent: Color = Lavender,
    modifier: Modifier = Modifier
) {
    val maxVal = (items.maxOfOrNull { it.second } ?: 1f).coerceAtLeast(1f)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.forEach { (label, value) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverMist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = value.toInt().toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                ) {
                    drawRoundRect(
                        color = PlumBorder.copy(alpha = 0.45f),
                        size = size,
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    val fillW = (size.width * (value / maxVal).coerceIn(0.04f, 1f))
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(accent, DustyPink)),
                        size = Size(fillW, size.height),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
        }
    }
}

fun parseHexColorSafe(hex: String, fallback: Color = DeepPlum): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        val parsed = when (clean.length) {
            6 -> android.graphics.Color.parseColor("#$clean")
            8 -> android.graphics.Color.parseColor("#$clean")
            else -> return fallback
        }
        Color(parsed)
    } catch (_: Exception) {
        fallback
    }
}

fun sourceToneColor(sourceRaw: String): Color = when (sourceRaw) {
    "EXPLICIT_USER" -> SageVerified
    "SPOTIFY_EVIDENCE", "SPOTIFY_API", "EXTENDED_HISTORY" -> Lavender
    "PINTEREST_EVIDENCE", "PINTEREST_API", "IMPORTED" -> DustyPink
    "QUOTE_EVIDENCE" -> SilverAccent
    else -> AmberProvisional
}
