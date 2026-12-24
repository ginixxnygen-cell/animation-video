package com.example.coreui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SecondaryLavender
import com.example.ui.theme.SoftLavenderTint
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBackgroundSecondary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardElevated

@Composable
fun StudioTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("top_bar_back"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            actions()
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color = SecondaryLavender,
    backgroundColor: Color = SoftLavenderTint,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = backgroundColor,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.28f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

@Composable
fun StudioLabeledSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    valueText: String,
    modifier: Modifier = Modifier,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryLavender,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = PrimaryPurple,
                inactiveTrackColor = StudioCardElevated,
            ),
        )
    }
}

@Composable
fun BundledFeatureImage(
    drawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(drawableRes)
    } else {
        null
    }
    AsyncImage(
        model = drawableRes,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
fun FeatureCardFrame(
    title: String,
    description: String,
    badge: String? = null,
    badgeColor: Color = SecondaryLavender,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    visual: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = StudioCard,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .background(StudioBackgroundSecondary),
            ) {
                visual()
                if (badge != null) {
                    StatusPill(
                        text = badge,
                        color = badgeColor,
                        backgroundColor = StudioBackground.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Crisp bundled Compose Canvas artwork for the Video Editor card.
 */
@Composable
fun VideoEditorArtwork(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(StudioBackground, Color(0xFF1A1533), StudioBackgroundSecondary),
                ),
            ),
    ) {
        val w = size.width
        val h = size.height
        // Mini preview window
        drawRoundRect(
            color = Color(0xFF231D42),
            topLeft = Offset(w * 0.10f, h * 0.12f),
            size = Size(w * 0.80f, h * 0.44f),
            cornerRadius = CornerRadius(12f, 12f),
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(PrimaryPurple.copy(alpha = 0.55f), Color(0xFF312E81).copy(alpha = 0.65f)),
            ),
            topLeft = Offset(w * 0.12f, h * 0.15f),
            size = Size(w * 0.76f, h * 0.38f),
            cornerRadius = CornerRadius(10f, 10f),
        )
        // Mini play triangle
        val cx = w * 0.5f
        val cy = h * 0.34f
        val playPath = Path().apply {
            moveTo(cx - 10f, cy - 12f)
            lineTo(cx + 14f, cy)
            lineTo(cx - 10f, cy + 12f)
            close()
        }
        drawPath(playPath, color = Color.White.copy(alpha = 0.9f))

        // Multi-track timeline bars
        val trackColors = listOf(PrimaryPurple, SecondaryLavender.copy(alpha = 0.85f), StatusSuccess.copy(alpha = 0.75f))
        val trackOffsets = listOf(0.10f to 0.72f, 0.22f to 0.58f, 0.14f to 0.44f)
        trackColors.forEachIndexed { idx, col ->
            val y = h * (0.64f + idx * 0.10f)
            val (start, widthFrac) = trackOffsets[idx]
            drawRoundRect(
                color = StudioCardElevated,
                topLeft = Offset(w * 0.08f, y),
                size = Size(w * 0.84f, h * 0.065f),
                cornerRadius = CornerRadius(6f, 6f),
            )
            drawRoundRect(
                color = col,
                topLeft = Offset(w * start, y),
                size = Size(w * widthFrac, h * 0.065f),
                cornerRadius = CornerRadius(6f, 6f),
            )
        }
        // Playhead
        drawLine(
            color = Color.White,
            start = Offset(w * 0.48f, h * 0.60f),
            end = Offset(w * 0.48f, h * 0.93f),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = SecondaryLavender,
            radius = 6f,
            center = Offset(w * 0.48f, h * 0.60f),
        )
    }
}

/**
 * Crisp bundled Compose Canvas artwork for the AI Assistant card.
 */
@Composable
fun AiAssistantArtwork(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF311F61), StudioBackground),
                ),
            ),
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.48f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(PrimaryPurple.copy(alpha = 0.42f), Color.Transparent),
                center = Offset(cx, cy),
                radius = w * 0.42f,
            ),
            radius = w * 0.42f,
            center = Offset(cx, cy),
        )
        // Concentric studio rings
        drawCircle(
            color = SecondaryLavender.copy(alpha = 0.25f),
            radius = minOf(w, h) * 0.34f,
            center = Offset(cx, cy),
            style = Stroke(width = 2f),
        )
        drawCircle(
            color = PrimaryPurple.copy(alpha = 0.45f),
            radius = minOf(w, h) * 0.22f,
            center = Offset(cx, cy),
            style = Stroke(width = 2.5f),
        )
        // Four-point star sparkle
        val r = minOf(w, h) * 0.16f
        val star = Path().apply {
            moveTo(cx, cy - r)
            quadraticTo(cx, cy, cx + r, cy)
            quadraticTo(cx, cy, cx, cy + r)
            quadraticTo(cx, cy, cx - r, cy)
            quadraticTo(cx, cy, cx, cy - r)
            close()
        }
        drawPath(
            path = star,
            brush = Brush.linearGradient(colors = listOf(Color.White, SecondaryLavender, PrimaryPurple)),
        )
        // Satellite workflow nodes
        val nodes = listOf(
            Offset(w * 0.20f, h * 0.30f),
            Offset(w * 0.80f, h * 0.32f),
            Offset(w * 0.26f, h * 0.72f),
            Offset(w * 0.76f, h * 0.74f),
        )
        nodes.forEach { n ->
            drawLine(
                color = SecondaryLavender.copy(alpha = 0.35f),
                start = Offset(cx, cy),
                end = n,
                strokeWidth = 2f,
            )
            drawCircle(color = StudioBackground, radius = 9f, center = n)
            drawCircle(color = SecondaryLavender, radius = 6f, center = n)
        }
    }
}

/**
 * Crisp bundled Compose Canvas artwork for the Export Studio card.
 */
@Composable
fun ExportStudioArtwork(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(StudioBackground, Color(0xFF1D1638), StudioBackgroundSecondary),
                ),
            ),
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val radius = minOf(w, h) * 0.31f

        drawCircle(
            color = StudioCardElevated,
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = 14f),
        )
        drawArc(
            brush = Brush.sweepGradient(
                colors = listOf(PrimaryPurple, SecondaryLavender, StatusWarning, PrimaryPurple),
            ),
            startAngle = -90f,
            sweepAngle = 275f,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(width = 14f, cap = StrokeCap.Round),
        )
        // Upward render arrow
        val arrow = Path().apply {
            moveTo(cx, cy - radius * 0.42f)
            lineTo(cx + radius * 0.30f, cy - radius * 0.05f)
            lineTo(cx + radius * 0.11f, cy - radius * 0.05f)
            lineTo(cx + radius * 0.11f, cy + radius * 0.36f)
            lineTo(cx - radius * 0.11f, cy + radius * 0.36f)
            lineTo(cx - radius * 0.11f, cy - radius * 0.05f)
            lineTo(cx - radius * 0.30f, cy - radius * 0.05f)
            close()
        }
        drawPath(
            path = arrow,
            brush = Brush.verticalGradient(colors = listOf(Color.White, SecondaryLavender)),
        )
    }
}

@Composable
fun EmptyMediaStateCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = StudioCard,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(SoftLavenderTint, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = SecondaryLavender,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            androidx.compose.material3.Button(
                onClick = onAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_state_primary_action"),
                shape = RoundedCornerShape(999.dp),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
            if (secondaryLabel != null && onSecondaryAction != null) {
                androidx.compose.material3.OutlinedButton(
                    onClick = onSecondaryAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("empty_state_secondary_action"),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, StudioBorder),
                ) {
                    Text(secondaryLabel, style = MaterialTheme.typography.labelLarge, color = SecondaryLavender)
                }
            }
        }
    }
}
