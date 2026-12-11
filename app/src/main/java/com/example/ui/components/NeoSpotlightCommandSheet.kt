package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.QuickNoteEntity
import com.example.data.model.InstalledApp
import com.example.ui.theme.LocalNeoTokens
import java.util.Locale
import kotlin.math.abs

private data class SpotlightActionItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val command: String
)

private val SPOTLIGHT_SYSTEM_ACTIONS = listOf(
    SpotlightActionItem("Zen Focus Mode", "Minimal 3D + 25m timer + focus audio", Icons.Rounded.SelfImprovement, "Zen Focus mode"),
    SpotlightActionItem("Wi-Fi & Internet", "Open Android connectivity panel", Icons.Rounded.Wifi, "Open Wi-Fi"),
    SpotlightActionItem("Bluetooth", "Manage paired audio & devices", Icons.Rounded.Bluetooth, "Open Bluetooth"),
    SpotlightActionItem("Display & Brightness", "Adjust screen brightness & display", Icons.Rounded.Brightness6, "Open brightness"),
    SpotlightActionItem("Silent / Vibrate", "Quickly silence phone ringer", Icons.Rounded.NotificationsOff, "Silent mode"),
    SpotlightActionItem("Flashlight Toggle", "Turn device torch ON", Icons.Rounded.FlashlightOn, "Turn on flashlight"),
    SpotlightActionItem("Clean Cache & RAM", "Free junk cache and trim memory", Icons.Rounded.CleaningServices, "Clean cache"),
    SpotlightActionItem("Full Security Scan", "Audit installed apps & permissions", Icons.Rounded.Shield, "Security scan"),
    SpotlightActionItem("Voice Camera Shutter", "Open camera and snap photo", Icons.Rounded.CameraAlt, "Open camera and click"),
    SpotlightActionItem("Set Morning Alarm", "Schedule 6:30 AM system alarm", Icons.Rounded.Alarm, "Set alarm 6:30 AM")
)

@Composable
fun NeoSpotlightCommandSheet(
    installedApps: List<InstalledApp>,
    notes: List<QuickNoteEntity>,
    onLaunchApp: (String) -> Unit,
    onRunCommand: (String) -> Unit,
    onOpenLiveVoice: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    var query by remember { mutableStateOf("") }

    val quickMathResult = remember(query) { evaluateQuickMath(query) }

    val matchedApps = remember(installedApps, query) {
        if (query.isBlank()) installedApps.take(10)
        else installedApps.filter {
            it.label.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true)
        }.take(12)
    }

    val matchedActions = remember(query) {
        if (query.isBlank()) SPOTLIGHT_SYSTEM_ACTIONS.take(6)
        else SPOTLIGHT_SYSTEM_ACTIONS.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.subtitle.contains(query, ignoreCase = true) ||
                it.command.contains(query, ignoreCase = true)
        }
    }

    val matchedNotes = remember(notes, query) {
        if (query.isBlank()) emptyList()
        else notes.filter {
            it.title.contains(query, ignoreCase = true) || it.body.contains(query, ignoreCase = true)
        }.take(4)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.background.copy(alpha = 0.96f))
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Spotlight Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tokens.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "NEO Spotlight",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "Apps • Settings • Math • Notes • Web • Voice OS",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                onDismiss()
                                onOpenLiveVoice()
                            },
                            modifier = Modifier.testTag("spotlight_live_voice_btn")
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = "Open Live Voice", tint = tokens.primary)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("spotlight_close_btn")) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Spotlight", tint = tokens.textSecondary)
                        }
                    }
                }

                // Universal Search Input
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search apps, settings, 24*15, or command…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = tokens.primary) },
                    trailingIcon = {
                        if (query.isNotBlank()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("spotlight_search_input")
                )

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    // Instant Math Result Card
                    if (quickMathResult != null) {
                        item {
                            NeoCard(style = NeoSurfaceStyle.GLOW_ACCENT, cornerRadius = 18.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Calculate, contentDescription = null, tint = tokens.primary)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(query.trim(), style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                                        Text(
                                            text = "= $quickMathResult",
                                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                            color = tokens.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Matching Apps Strip
                    if (matchedApps.isNotEmpty()) {
                        item {
                            Text(
                                text = if (query.isBlank()) "Quick Apps" else "Apps (${matchedApps.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textSecondary
                            )
                            Spacer(Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(matchedApps, key = { it.packageName }) { app ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(66.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                onDismiss()
                                                onLaunchApp(app.packageName)
                                            }
                                            .padding(vertical = 6.dp)
                                    ) {
                                        NeoCard(
                                            style = NeoSurfaceStyle.RAISED,
                                            cornerRadius = 16.dp,
                                            contentPadding = PaddingValues(8.dp),
                                            modifier = Modifier.size(50.dp)
                                        ) {
                                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                if (app.icon != null) {
                                                    Image(
                                                        bitmap = app.icon,
                                                        contentDescription = app.label,
                                                        modifier = Modifier
                                                            .size(32.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                    )
                                                } else {
                                                    Icon(Icons.Rounded.Apps, app.label, tint = tokens.primary)
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Instant Query Commands (Ask AI / Google / YouTube / Maps)
                    if (query.isNotBlank()) {
                        item {
                            Text("Run Anywhere", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                            Spacer(Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SpotlightRow(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "Ask NEO AI: \"${query.trim()}\"",
                                    subtitle = "Execute voice/device intent or answer with Gemini",
                                    accent = tokens.primary
                                ) {
                                    onDismiss()
                                    onRunCommand(query.trim())
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    NeoButton(
                                        text = "Google",
                                        icon = Icons.Rounded.Public,
                                        primary = false,
                                        onClick = {
                                            onDismiss()
                                            onRunCommand("search google for ${query.trim()}")
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    NeoButton(
                                        text = "YouTube",
                                        icon = Icons.Rounded.PlayCircle,
                                        primary = false,
                                        onClick = {
                                            onDismiss()
                                            onRunCommand("search youtube for ${query.trim()}")
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    NeoButton(
                                        text = "Maps",
                                        icon = Icons.Rounded.Map,
                                        primary = false,
                                        onClick = {
                                            onDismiss()
                                            onRunCommand("navigate to ${query.trim()}")
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Matching Notes
                    if (matchedNotes.isNotEmpty()) {
                        item {
                            Text("Matching Notes", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                        }
                        items(matchedNotes, key = { it.id }) { note ->
                            SpotlightRow(
                                icon = Icons.Rounded.EditNote,
                                title = note.title,
                                subtitle = note.body.ifBlank { "Open Notes Studio" },
                                accent = tokens.secondary
                            ) {
                                onDismiss()
                                onRunCommand("open notes")
                            }
                        }
                    }

                    // System Controls & Settings Sectors
                    if (matchedActions.isNotEmpty()) {
                        item {
                            Text("System Controls & Quick Sectors", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                        }
                        items(matchedActions) { act ->
                            SpotlightRow(
                                icon = act.icon,
                                title = act.title,
                                subtitle = act.subtitle,
                                accent = tokens.primary
                            ) {
                                onDismiss()
                                onRunCommand(act.command)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    NeoCard(
        style = NeoSurfaceStyle.RAISED,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun evaluateQuickMath(raw: String): String? {
    val expr = raw.trim().replace(" ", "").replace("×", "*").replace("÷", "/")
    val match = Regex("^(-?\\d+(?:\\.\\d+)?)([+\\-*/])(-?\\d+(?:\\.\\d+)?)$").matchEntire(expr) ?: return null
    val a = match.groupValues[1].toDoubleOrNull() ?: return null
    val op = match.groupValues[2]
    val b = match.groupValues[3].toDoubleOrNull() ?: return null
    val res = when (op) {
        "+" -> a + b
        "-" -> a - b
        "*" -> a * b
        "/" -> if (b != 0.0) a / b else return null
        else -> return null
    }
    return if (res % 1.0 == 0.0 && abs(res) < 1e12) {
        res.toLong().toString()
    } else {
        String.format(Locale.US, "%.4f", res).trimEnd('0').trimEnd('.')
    }
}
