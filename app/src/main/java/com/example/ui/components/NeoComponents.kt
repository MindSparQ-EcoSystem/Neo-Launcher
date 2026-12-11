package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNeoTokens

enum class NeoSurfaceStyle {
    RAISED,
    INSET,
    GLOW_ACCENT
}

@Composable
fun NeoCard(
    modifier: Modifier = Modifier,
    style: NeoSurfaceStyle = NeoSurfaceStyle.RAISED,
    cornerRadius: Dp = 22.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalNeoTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.985f else 1f,
        animationSpec = spring(stiffness = 500f),
        label = "neo_card_scale"
    )
    val shape = RoundedCornerShape(cornerRadius)

    val bgColor = when (style) {
        NeoSurfaceStyle.RAISED -> tokens.surface
        NeoSurfaceStyle.INSET -> tokens.surfaceInset
        NeoSurfaceStyle.GLOW_ACCENT -> tokens.surfaceElevated
    }

    val borderBrush = when (style) {
        NeoSurfaceStyle.RAISED -> Brush.linearGradient(
            colors = listOf(
                tokens.highlightShadow.copy(alpha = if (tokens.isDark) 0.7f else 0.95f),
                tokens.darkShadow.copy(alpha = if (tokens.isDark) 0.85f else 0.65f)
            )
        )
        NeoSurfaceStyle.INSET -> Brush.linearGradient(
            colors = listOf(
                tokens.darkShadow.copy(alpha = if (tokens.isDark) 0.9f else 0.6f),
                tokens.highlightShadow.copy(alpha = if (tokens.isDark) 0.45f else 0.85f)
            )
        )
        NeoSurfaceStyle.GLOW_ACCENT -> Brush.linearGradient(
            colors = listOf(
                tokens.primary.copy(alpha = 0.65f),
                tokens.secondary.copy(alpha = 0.45f)
            )
        )
    }

    Box(
        modifier = modifier
            .scale(scale)
            .drawBehind {
                val radiusPx = cornerRadius.toPx()
                if (style == NeoSurfaceStyle.RAISED || style == NeoSurfaceStyle.GLOW_ACCENT) {
                    // Bottom-right depth shadow
                    drawRoundRect(
                        color = tokens.darkShadow.copy(alpha = if (tokens.isDark) 0.72f else 0.42f),
                        topLeft = Offset(4.dp.toPx(), 5.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                    // Top-left soft highlight bevel
                    drawRoundRect(
                        color = tokens.highlightShadow.copy(alpha = if (tokens.isDark) 0.35f else 0.78f),
                        topLeft = Offset((-3).dp.toPx(), (-3).dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                }
                if (style == NeoSurfaceStyle.GLOW_ACCENT) {
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                tokens.primary.copy(alpha = if (tokens.isDark) 0.22f else 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.2f, size.height * 0.2f),
                            radius = size.maxDimension * 0.9f
                        ),
                        size = size,
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                }
            }
            .clip(shape)
            .background(bgColor)
            .border(width = if (style == NeoSurfaceStyle.GLOW_ACCENT) 1.2.dp else 1.dp, brush = borderBrush, shape = shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(color = tokens.primary),
                        role = Role.Button,
                        onClick = onClick
                    )
                } else Modifier
            )
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun NeoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    enabled: Boolean = true
) {
    val tokens = LocalNeoTokens.current
    val shape = RoundedCornerShape(16.dp)
    val containerColor = when {
        !enabled -> tokens.surfaceInset
        primary -> tokens.primary
        else -> tokens.surfaceElevated
    }
    val contentColor = when {
        !enabled -> tokens.textSecondary
        primary -> if (tokens.isDark) Color(0xFF141122) else Color.White
        else -> tokens.textPrimary
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = if (!primary) BorderStroke(1.dp, tokens.outline.copy(alpha = 0.65f)) else null,
        shadowElevation = if (primary && enabled) 6.dp else 2.dp,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun NeoIconTile(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NeoCard(
            style = if (active) NeoSurfaceStyle.GLOW_ACCENT else NeoSurfaceStyle.RAISED,
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(0.dp),
            onClick = onClick,
            modifier = Modifier
                .size(56.dp)
                .minimumInteractiveComponentSize()
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        if (active) tokens.primary.copy(alpha = if (tokens.isDark) 0.22f else 0.14f)
                        else Color.Transparent
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) tokens.primary else tokens.textPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (active) tokens.primary else tokens.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NeoSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onVoiceClick: (() -> Unit)? = null
) {
    val tokens = LocalNeoTokens.current
    NeoCard(
        style = NeoSurfaceStyle.INSET,
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = placeholder,
                tint = tokens.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = tokens.textPrimary),
                    cursorBrush = SolidColor(tokens.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else if (onVoiceClick != null) {
                IconButton(
                    onClick = onVoiceClick,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Voice search",
                        tint = tokens.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun NeoStatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = if (tokens.isDark) 0.16f else 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
fun NeoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.minimumInteractiveComponentSize(),
        colors = SwitchDefaults.colors(
            checkedThumbColor = if (tokens.isDark) Color(0xFF171923) else Color.White,
            checkedTrackColor = tokens.primary,
            uncheckedThumbColor = tokens.textSecondary,
            uncheckedTrackColor = tokens.surfaceInset,
            uncheckedBorderColor = tokens.outline
        )
    )
}

@Composable
fun NeoSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        modifier = modifier,
        colors = SliderDefaults.colors(
            thumbColor = tokens.primary,
            activeTrackColor = tokens.primary,
            inactiveTrackColor = tokens.surfaceInset
        )
    )
}

@Composable
fun NeoCircularProgress(
    progress: Float,
    centerLabel: String,
    subLabel: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 108.dp
) {
    val tokens = LocalNeoTokens.current
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = 10.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = tokens.surfaceInset,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(accentColor, tokens.secondary, accentColor)
                ),
                startAngle = -90f,
                sweepAngle = 360f * clamped,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = tokens.textPrimary
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary
            )
        }
    }
}

@Composable
fun NeoSectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}
