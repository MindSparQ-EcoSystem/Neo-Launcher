package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.tools.CompassReading
import com.example.ui.theme.LocalNeoTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val COMPASS_LABELS = listOf(
    0 to "N",
    45 to "NE",
    90 to "E",
    135 to "SE",
    180 to "S",
    225 to "SW",
    270 to "W",
    315 to "NW"
)

@Composable
fun CompassDialCanvas(
    azimuthDegrees: Float,
    modifier: Modifier = Modifier,
    size: Dp = 140.dp,
    showIntercardinal: Boolean = true
) {
    val tokens = LocalNeoTokens.current
    val cardinalPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val subPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
    }

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = this.size.minDimension / 2f - 4.dp.toPx()

        // Outer metallic ring & dial face
        drawCircle(color = tokens.surfaceInset, radius = radius, center = center)
        drawCircle(
            color = tokens.outline.copy(alpha = 0.75f),
            radius = radius,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(
            color = tokens.outlineSubtle.copy(alpha = 0.6f),
            radius = radius * 0.56f,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )

        // Rotating 360° degree bezel + N/NE/E/SE/S/SW/W/NW labels + needle
        rotate(degrees = -azimuthDegrees, pivot = center) {
            val step = if (this.size.minDimension >= 150.dp.toPx()) 5 else 15
            for (deg in 0 until 360 step step) {
                val rad = (deg - 90.0) * PI / 180.0
                val isCardinal = deg % 90 == 0
                val isInter = deg % 45 == 0
                val isMajor = deg % 30 == 0
                val inner = when {
                    isCardinal -> radius * 0.80f
                    isInter -> radius * 0.84f
                    isMajor -> radius * 0.87f
                    else -> radius * 0.91f
                }
                val start = Offset(center.x + (inner * cos(rad)).toFloat(), center.y + (inner * sin(rad)).toFloat())
                val end = Offset(center.x + (radius * 0.96f * cos(rad)).toFloat(), center.y + (radius * 0.96f * sin(rad)).toFloat())
                drawLine(
                    color = when {
                        deg == 0 -> tokens.error
                        isCardinal -> tokens.primary
                        isInter -> tokens.secondary
                        else -> tokens.textSecondary.copy(alpha = 0.42f)
                    },
                    start = start,
                    end = end,
                    strokeWidth = when {
                        isCardinal -> 2.8.dp.toPx()
                        isInter -> 2.dp.toPx()
                        else -> 1.1.dp.toPx()
                    },
                    cap = StrokeCap.Round
                )
            }

            // Cardinal & Intercardinal direction labels directly on the dial
            val labelRadius = radius * 0.65f
            val largeDial = this.size.minDimension >= 150.dp.toPx()
            cardinalPaint.textSize = if (largeDial) 15.dp.toPx() else 10.dp.toPx()
            subPaint.textSize = if (largeDial) 10.5.dp.toPx() else 7.5.dp.toPx()

            drawIntoCanvas { canvas ->
                COMPASS_LABELS.forEach { (deg, label) ->
                    val isCardinal = deg % 90 == 0
                    if (!isCardinal && (!showIntercardinal || !largeDial)) return@forEach
                    val rad = (deg - 90.0) * PI / 180.0
                    val lx = center.x + (labelRadius * cos(rad)).toFloat()
                    val ly = center.y + (labelRadius * sin(rad)).toFloat()
                    val paint = if (isCardinal) cardinalPaint else subPaint
                    paint.color = when {
                        deg == 0 -> tokens.error.toArgb()
                        isCardinal -> tokens.textPrimary.toArgb()
                        else -> tokens.secondary.toArgb()
                    }
                    val fontMetrics = paint.fontMetrics
                    val baselineOffset = -(fontMetrics.ascent + fontMetrics.descent) / 2f
                    canvas.nativeCanvas.drawText(label, lx, ly + baselineOffset, paint)
                }
            }

            // Crisp North needle (vivid red)
            val needleWidth = (radius * 0.085f).coerceIn(4.dp.toPx(), 8.dp.toPx())
            val northPath = Path().apply {
                moveTo(center.x, center.y - radius * 0.48f)
                lineTo(center.x - needleWidth, center.y)
                lineTo(center.x + needleWidth, center.y)
                close()
            }
            drawPath(northPath, color = tokens.error)

            // Crisp South needle (cool silver)
            val southPath = Path().apply {
                moveTo(center.x, center.y + radius * 0.44f)
                lineTo(center.x - needleWidth, center.y)
                lineTo(center.x + needleWidth, center.y)
                close()
            }
            drawPath(southPath, color = tokens.textSecondary.copy(alpha = 0.6f))
        }

        // Fixed top heading lubber triangle
        val topArrow = Path().apply {
            moveTo(center.x, center.y - radius + 7.dp.toPx())
            lineTo(center.x - 5.dp.toPx(), center.y - radius - 2.dp.toPx())
            lineTo(center.x + 5.dp.toPx(), center.y - radius - 2.dp.toPx())
            close()
        }
        drawPath(topArrow, color = tokens.secondary)

        // Center pivot ring
        drawCircle(color = tokens.surface, radius = 5.dp.toPx(), center = center)
        drawCircle(color = tokens.primary, radius = 3.dp.toPx(), center = center)
    }
}

@Composable
fun QuickUtilityDropdownShade(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    compass: CompassReading,
    torchEnabled: Boolean,
    isRecordingVoice: Boolean,
    isDarkTheme: Boolean,
    onToggleTorch: () -> Unit,
    onOpenCompassFull: () -> Unit,
    onOpenVoiceRecorder: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenSmartHome: () -> Unit,
    onOpenHydration: () -> Unit = {},
    onOpenCleaner: () -> Unit = {},
    onOpenBrowser: () -> Unit = {},
    onOpenCamera: () -> Unit = {},
    onToggleTheme: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current

    Column(modifier = modifier.fillMaxWidth()) {
        // Tactile pull-down bar
        NeoCard(
            style = if (expanded) NeoSurfaceStyle.GLOW_ACCENT else NeoSurfaceStyle.RAISED,
            cornerRadius = 20.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            onClick = onToggleExpanded,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_dropdown_toggle")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = "Quick dropdown tools and compass",
                        tint = tokens.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (compass.sensorAvailable) {
                            "Quick Tools Shade • ${compass.roundedDegrees}° ${compass.cardinalDirection}"
                        } else {
                            "Quick Tools Shade • 12 Utilities"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.textPrimary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isRecordingVoice) {
                        NeoStatusPill(label = "REC", color = tokens.error)
                        Spacer(Modifier.width(6.dp))
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse quick shade" else "Expand quick shade",
                        tint = tokens.primary
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            NeoCard(
                style = NeoSurfaceStyle.RAISED,
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Live Sensor Compass Strip right inside the dropdown
                    NeoCard(
                        style = NeoSurfaceStyle.INSET,
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(10.dp),
                        onClick = onOpenCompassFull,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dropdown_compass_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            CompassDialCanvas(
                                azimuthDegrees = compass.azimuthDegrees,
                                size = 76.dp,
                                showIntercardinal = false
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (compass.sensorAvailable) {
                                        "${compass.roundedDegrees}° ${compass.cardinalDirection}"
                                    } else "Pro Compass",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = if (compass.sensorAvailable) {
                                        "${compass.accuracyLabel} • Tap for full 360° Compass & Level"
                                    } else {
                                        "Tap to inspect Compass & Surface Leveler"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }

                    // Consolidated Row 1: Torch, Recorder, Notes, Calc
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        NeoIconTile(
                            icon = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            label = "Torch",
                            active = torchEnabled,
                            onClick = onToggleTorch,
                            modifier = Modifier.testTag("tool_torch")
                        )
                        NeoIconTile(
                            icon = Icons.Rounded.Mic,
                            label = "Recorder",
                            active = isRecordingVoice,
                            onClick = onOpenVoiceRecorder,
                            modifier = Modifier.testTag("tool_recorder")
                        )
                        NeoIconTile(
                            icon = Icons.Rounded.EditNote,
                            label = "Notes",
                            onClick = onOpenNotes,
                            modifier = Modifier.testTag("tool_notes")
                        )
                        NeoIconTile(
                            icon = Icons.Rounded.Calculate,
                            label = "Calc",
                            onClick = onOpenCalculator,
                            modifier = Modifier.testTag("tool_calc")
                        )
                    }

                    // Consolidated Row 2: Focus Timer, Smart Home, Hydration, Cleaner
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        NeoIconTile(
                            icon = Icons.Rounded.Timer,
                            label = "Focus",
                            onClick = onOpenTimer,
                            modifier = Modifier.testTag("tool_timer")
                        )
                        NeoIconTile(
                            icon = Icons.Rounded.SmartToy,
                            label = "Smart Home",
                            onClick = onOpenSmartHome,
                            modifier = Modifier.testTag("tool_smarthome")
                        )
                        NeoIconTile(
                            icon = Icons.Rounded.WaterDrop,
                            label = "Hydration",
                            onClick = onOpenHydration,
                            modifier = Modifier.testTag("tool_hydration")
                        )
                        NeoIconTile(
                            icon = Icons.Rounded.Security,
                            label = "Cleaner",
                            onClick = onOpenCleaner,
                            modifier = Modifier.testTag("tool_cleaner_guard")
                        )
                    }

                    // Consolidated Row 3: Browser, Camera, Theme, Wi-Fi
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        NeoIconTile(
                            icon = Icons.Rounded.Language,
                            label = "Browser",
                            onClick = onOpenBrowser,
                            modifier = Modifier.testTag("tool_browser")
                        )
                        NeoIconTile(
                            icon = Icons.Rounded.CameraAlt,
                            label = "Camera",
                            onClick = onOpenCamera,
                            modifier = Modifier.testTag("tool_camera")
                        )
                        NeoIconTile(
                            icon = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            label = if (isDarkTheme) "Day Mode" else "Night",
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("tool_theme")
                        )
                        NeoIconTile(
                            icon = Icons.Rounded.Wifi,
                            label = "Wi-Fi",
                            onClick = onOpenWifiSettings,
                            modifier = Modifier.testTag("tool_wifi")
                        )
                    }
                }
            }
        }
    }
}
