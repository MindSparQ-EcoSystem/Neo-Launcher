package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ClockAccentStyle
import com.example.data.local.ClockDesignConfig
import com.example.data.local.ClockLayoutStyle
import com.example.data.local.ClockSizeScale
import com.example.ui.theme.LocalNeoTokens
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CustomizableClockCard(
    nowMillis: Long,
    is24h: Boolean,
    showSeconds: Boolean,
    design: ClockDesignConfig,
    onEditClock: () -> Unit,
    onQuickCycleLayout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }

    val accentColor = when (design.accent) {
        ClockAccentStyle.PRIMARY -> tokens.primary
        ClockAccentStyle.CYAN_GLOW -> tokens.secondary
        ClockAccentStyle.EMERALD -> tokens.success
        ClockAccentStyle.SOLAR_GOLD -> Color(0xFFE6B91E)
        ClockAccentStyle.MONOCHROME -> tokens.textPrimary
    }

    val timePattern = when {
        is24h && showSeconds -> "HH:mm:ss"
        is24h -> "HH:mm"
        showSeconds -> "hh:mm:ss a"
        else -> "hh:mm a"
    }
    val timeText = SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(nowMillis))
    val hourMinOnly = SimpleDateFormat(if (is24h) "HH" else "hh", Locale.getDefault()).format(Date(nowMillis))
    val minOnly = SimpleDateFormat("mm", Locale.getDefault()).format(Date(nowMillis))
    val amPm = if (is24h) "" else SimpleDateFormat("a", Locale.getDefault()).format(Date(nowMillis))
    val dateText = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date(nowMillis))
    val dayProgress = (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)) / 1440f

    val scaleFactor = when (design.sizeScale) {
        ClockSizeScale.COMPACT -> 0.85f
        ClockSizeScale.MEDIUM -> 1.0f
        ClockSizeScale.LARGE -> 1.18f
    }

    NeoCard(
        style = if (design.accent == ClockAccentStyle.MONOCHROME) NeoSurfaceStyle.RAISED else NeoSurfaceStyle.GLOW_ACCENT,
        cornerRadius = if (design.layout == ClockLayoutStyle.COMPACT_PILL) 34.dp else 26.dp,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = if (design.layout == ClockLayoutStyle.COMPACT_PILL) 12.dp else 16.dp),
        onClick = onQuickCycleLayout,
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_clock_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            when (design.layout) {
                ClockLayoutStyle.ANALOG_CLASSIC -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            AnalogClockDialCanvas(
                                hour = cal.get(Calendar.HOUR),
                                minute = cal.get(Calendar.MINUTE),
                                second = cal.get(Calendar.SECOND),
                                showSeconds = showSeconds,
                                accentColor = accentColor,
                                modifier = Modifier.size((114 * scaleFactor).dp)
                            )
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.textPrimary
                                )
                                if (design.showDate) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(dateText, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                }
                                if (design.showDayProgress) {
                                    Spacer(Modifier.height(8.dp))
                                    NeoStatusPill(label = "DAY ${(dayProgress * 100).roundToInt()}%", color = accentColor)
                                }
                            }
                        }
                        ClockEditButton(accentColor, onEditClock)
                    }
                }

                ClockLayoutStyle.SPLIT_DUAL -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NeoStatusPill(label = "DUAL STUDIO", color = accentColor)
                            ClockEditButton(accentColor, onEditClock)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            AnalogClockDialCanvas(
                                hour = cal.get(Calendar.HOUR),
                                minute = cal.get(Calendar.MINUTE),
                                second = cal.get(Calendar.SECOND),
                                showSeconds = showSeconds,
                                accentColor = accentColor,
                                modifier = Modifier.size((98 * scaleFactor).dp)
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontSize = (28 * scaleFactor).sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = accentColor
                                )
                                if (design.showDate) {
                                    Text(dateText, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                }
                                if (design.showDayProgress) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Day ${(dayProgress * 100).roundToInt()}% complete",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                ClockLayoutStyle.BOLD_STACKED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Column {
                                Text(
                                    text = hourMinOnly,
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontSize = (46 * scaleFactor).sp,
                                        lineHeight = (46 * scaleFactor).sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = minOnly,
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontSize = (46 * scaleFactor).sp,
                                        lineHeight = (46 * scaleFactor).sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = accentColor
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.padding(bottom = 6.dp)) {
                                if (showSeconds) {
                                    Text(
                                        text = String.format(":%02d", cal.get(Calendar.SECOND)),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = tokens.textSecondary
                                    )
                                }
                                if (amPm.isNotBlank()) {
                                    Text(amPm, style = MaterialTheme.typography.labelLarge, color = accentColor)
                                }
                                if (design.showDate) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(dateText, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                }
                            }
                        }
                        ClockEditButton(accentColor, onEditClock)
                    }
                }

                ClockLayoutStyle.COMPACT_PILL -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = accentColor)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.textPrimary
                                )
                                if (design.showDate) {
                                    Text(dateText, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (design.showDayProgress) {
                                NeoStatusPill(label = "${(dayProgress * 100).roundToInt()}%", color = accentColor)
                            }
                            ClockEditButton(accentColor, onEditClock)
                        }
                    }
                }

                ClockLayoutStyle.DIGITAL_MINIMAL -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = (38 * scaleFactor).sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = tokens.textPrimary,
                                maxLines = 1
                            )
                            if (design.showDate) {
                                Spacer(Modifier.height(4.dp))
                                Text(dateText, style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (design.showDayProgress) {
                                    NeoStatusPill(label = "DAY ${(dayProgress * 100).roundToInt()}%", color = accentColor)
                                }
                                Text(
                                    text = "Tap to cycle • Edit icon to design",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                        ClockEditButton(accentColor, onEditClock)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockEditButton(accent: Color, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("edit_clock_studio_btn")
    ) {
        Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = "Edit clock design and structure",
            tint = accent
        )
    }
}

@Composable
fun AnalogClockDialCanvas(
    hour: Int,
    minute: Int,
    second: Int,
    showSeconds: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f - 4.dp.toPx()

        drawCircle(color = tokens.surfaceInset, radius = radius, center = center)
        drawCircle(
            color = accentColor.copy(alpha = 0.55f),
            radius = radius,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )

        for (i in 0 until 12) {
            val angle = (i * 30.0 - 90.0) * PI / 180.0
            val inner = if (i % 3 == 0) radius * 0.76f else radius * 0.86f
            val start = Offset(center.x + (inner * cos(angle)).toFloat(), center.y + (inner * sin(angle)).toFloat())
            val end = Offset(center.x + (radius * 0.94f * cos(angle)).toFloat(), center.y + (radius * 0.94f * sin(angle)).toFloat())
            drawLine(
                color = if (i % 3 == 0) accentColor else tokens.textSecondary.copy(alpha = 0.5f),
                start = start,
                end = end,
                strokeWidth = if (i % 3 == 0) 2.5.dp.toPx() else 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        val hourAngle = (((hour % 12) + minute / 60.0) * 30.0 - 90.0) * PI / 180.0
        drawLine(
            color = tokens.textPrimary,
            start = center,
            end = Offset(
                center.x + (radius * 0.52f * cos(hourAngle)).toFloat(),
                center.y + (radius * 0.52f * sin(hourAngle)).toFloat()
            ),
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round
        )

        val minAngle = ((minute + second / 60.0) * 6.0 - 90.0) * PI / 180.0
        drawLine(
            color = accentColor,
            start = center,
            end = Offset(
                center.x + (radius * 0.72f * cos(minAngle)).toFloat(),
                center.y + (radius * 0.72f * sin(minAngle)).toFloat()
            ),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )

        if (showSeconds) {
            val secAngle = (second * 6.0 - 90.0) * PI / 180.0
            drawLine(
                color = tokens.secondary,
                start = center,
                end = Offset(
                    center.x + (radius * 0.82f * cos(secAngle)).toFloat(),
                    center.y + (radius * 0.82f * sin(secAngle)).toFloat()
                ),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        drawCircle(color = accentColor, radius = 4.dp.toPx(), center = center)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClockDesignStudioDialog(
    design: ClockDesignConfig,
    is24h: Boolean,
    showSeconds: Boolean,
    onUpdateDesign: (ClockDesignConfig) -> Unit,
    onUpdateClockFormat: (Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalNeoTokens.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clock Design Studio") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Structure & Layout", style = MaterialTheme.typography.labelLarge, color = tokens.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClockLayoutStyle.entries.forEach { layout ->
                        FilterChip(
                            selected = design.layout == layout,
                            onClick = { onUpdateDesign(design.copy(layout = layout)) },
                            label = { Text(layout.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.primary,
                                selectedLabelColor = if (tokens.isDark) tokens.background else MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                Text("Accent & Dial Palette", style = MaterialTheme.typography.labelLarge, color = tokens.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClockAccentStyle.entries.forEach { accent ->
                        FilterChip(
                            selected = design.accent == accent,
                            onClick = { onUpdateDesign(design.copy(accent = accent)) },
                            label = { Text(accent.label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                Text("Clock Scale", style = MaterialTheme.typography.labelLarge, color = tokens.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClockSizeScale.entries.forEach { scale ->
                        FilterChip(
                            selected = design.sizeScale == scale,
                            onClick = { onUpdateDesign(design.copy(sizeScale = scale)) },
                            label = { Text(scale.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("24-Hour Format", style = MaterialTheme.typography.bodyMedium)
                    NeoSwitch(checked = is24h, onCheckedChange = { onUpdateClockFormat(it, showSeconds) })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show Seconds", style = MaterialTheme.typography.bodyMedium)
                    NeoSwitch(checked = showSeconds, onCheckedChange = { onUpdateClockFormat(is24h, it) })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show Date Line", style = MaterialTheme.typography.bodyMedium)
                    NeoSwitch(
                        checked = design.showDate,
                        onCheckedChange = { onUpdateDesign(design.copy(showDate = it)) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show Day Progress Badge", style = MaterialTheme.typography.bodyMedium)
                    NeoSwitch(
                        checked = design.showDayProgress,
                        onCheckedChange = { onUpdateDesign(design.copy(showDayProgress = it)) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
