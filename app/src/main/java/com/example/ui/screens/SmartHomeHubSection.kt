package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.SmartBridgeConfig
import com.example.data.local.SmartDeviceEntity
import com.example.ui.components.NeoButton
import com.example.ui.components.NeoCard
import com.example.ui.components.NeoSlider
import com.example.ui.components.NeoStatusPill
import com.example.ui.components.NeoSurfaceStyle
import com.example.ui.components.NeoSwitch
import com.example.ui.theme.LocalNeoTokens
import kotlin.math.roundToInt

@Composable
fun SmartHomeHubSection(
    devices: List<SmartDeviceEntity>,
    bridgeConfig: SmartBridgeConfig,
    bridgeStatus: String?,
    activeScene: String?,
    onSaveBridge: (name: String, url: String, token: String) -> Unit,
    onTestBridge: () -> Unit,
    onAddDevice: (name: String, room: String, type: String, haEntity: String, webhookOn: String, webhookOff: String) -> Unit,
    onToggleDevice: (SmartDeviceEntity) -> Unit,
    onUpdateLevel: (SmartDeviceEntity, Int) -> Unit,
    onDeleteDevice: (Long) -> Unit,
    onRunScene: (String) -> Unit
) {
    val tokens = LocalNeoTokens.current
    var selectedRoom by remember { mutableStateOf("All") }
    var showBridgeDialog by remember { mutableStateOf(false) }
    var showAddDeviceDialog by remember { mutableStateOf(false) }

    val rooms = remember(devices) {
        listOf("All") + devices.map { it.room }.distinct().sorted()
    }
    val visibleDevices = remember(devices, selectedRoom) {
        if (selectedRoom == "All") devices else devices.filter { it.room == selectedRoom }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        // 1. Phase 2 Real Bridge Status & Config Card
        item {
            NeoCard(style = NeoSurfaceStyle.GLOW_ACCENT, cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Router, contentDescription = null, tint = tokens.primary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(bridgeConfig.bridgeName, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                Text(
                                    text = if (bridgeConfig.isConfigured) bridgeConfig.baseUrl else "No Home Assistant / LAN bridge URL configured",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                        NeoStatusPill(
                            label = if (bridgeConfig.isConfigured) "BRIDGE SET" else "LOCAL",
                            color = if (bridgeConfig.isConfigured) tokens.success else tokens.secondary
                        )
                    }

                    if (!bridgeStatus.isNullOrBlank()) {
                        Text(bridgeStatus, style = MaterialTheme.typography.labelMedium, color = tokens.primary)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeoButton(
                            text = "Configure Bridge",
                            icon = Icons.Rounded.Tune,
                            primary = false,
                            onClick = { showBridgeDialog = true },
                            modifier = Modifier.weight(1f).testTag("smart_config_bridge_btn")
                        )
                        if (bridgeConfig.isConfigured) {
                            NeoButton(
                                text = "Test Link",
                                primary = true,
                                onClick = onTestBridge,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 2. One-Tap Smart Scenes
        item {
            NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 20.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("One-Tap Smart Scenes", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                        if (!activeScene.isNullOrBlank()) {
                            NeoStatusPill(label = activeScene, color = tokens.success)
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                "MORNING" to "Morning Wakeup",
                                "FOCUS" to "Deep Focus",
                                "CINEMA" to "Cinema Night",
                                "AWAY" to "Away Guard"
                            )
                        ) { (key, label) ->
                            NeoButton(
                                text = label,
                                primary = activeScene == label,
                                onClick = { onRunScene(key) },
                                modifier = Modifier.testTag("scene_${key.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // 3. Room Filter + Add Device Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(rooms) { room ->
                        FilterChip(
                            selected = room == selectedRoom,
                            onClick = { selectedRoom = room },
                            label = { Text(room) }
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                NeoButton(
                    text = "Add",
                    icon = Icons.Rounded.Add,
                    onClick = { showAddDeviceDialog = true },
                    modifier = Modifier.testTag("smart_add_device_btn")
                )
            }
        }

        if (visibleDevices.isEmpty()) {
            item {
                NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 18.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No Smart Devices Added Yet", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                        Text(
                            text = "Tap Add to register a Home Assistant entity (e.g. light.living_room) or any Tasmota / Shelly / ESPHome LAN webhook URL.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                }
            }
        }

        // 4. Smart Device Cards
        items(visibleDevices, key = { it.id }) { device ->
            val icon = when (device.deviceType) {
                "LIGHT" -> Icons.Rounded.Lightbulb
                "AC" -> Icons.Rounded.AcUnit
                "FAN" -> Icons.Rounded.Air
                "LOCK" -> Icons.Rounded.Lock
                else -> Icons.Rounded.Power
            }
            NeoCard(
                style = if (device.isOn) NeoSurfaceStyle.GLOW_ACCENT else NeoSurfaceStyle.RAISED,
                cornerRadius = 20.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = device.deviceType,
                            tint = if (device.isOn) tokens.primary else tokens.textSecondary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(device.name, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            Text(
                                text = "${device.room} • ${device.lastSyncedStatus}",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                        NeoSwitch(
                            checked = device.isOn,
                            onCheckedChange = { onToggleDevice(device) }
                        )
                        IconButton(onClick = { onDeleteDevice(device.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete device", tint = tokens.error)
                        }
                    }

                    if (device.deviceType == "LIGHT" || device.deviceType == "AC" || device.deviceType == "FAN") {
                        val isAc = device.deviceType == "AC"
                        val minV = if (isAc) 16f else 5f
                        val maxV = if (isAc) 30f else 100f
                        val label = if (isAc) "Target: ${device.levelValue}°C" else "Level: ${device.levelValue}%"
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                            Spacer(Modifier.width(10.dp))
                            NeoSlider(
                                value = device.levelValue.toFloat().coerceIn(minV, maxV),
                                valueRange = minV..maxV,
                                onValueChange = { onUpdateLevel(device, it.roundToInt()) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBridgeDialog) {
        var bName by remember { mutableStateOf(bridgeConfig.bridgeName) }
        var bUrl by remember { mutableStateOf(bridgeConfig.baseUrl) }
        var bToken by remember { mutableStateOf(bridgeConfig.accessToken) }

        AlertDialog(
            onDismissRequest = { showBridgeDialog = false },
            title = { Text("Home Assistant / LAN Bridge") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bName,
                        onValueChange = { bName = it },
                        label = { Text("Bridge Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = bUrl,
                        onValueChange = { bUrl = it },
                        label = { Text("Base URL (e.g. http://192.168.1.50:8123)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = bToken,
                        onValueChange = { bToken = it },
                        label = { Text("Long-Lived Access Token (optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveBridge(bName, bUrl, bToken)
                    showBridgeDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showBridgeDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAddDeviceDialog) {
        var devName by remember { mutableStateOf("") }
        var devRoom by remember { mutableStateOf("Living Room") }
        var devType by remember { mutableStateOf("LIGHT") }
        var haEntity by remember { mutableStateOf("") }
        var webhookOn by remember { mutableStateOf("") }
        var webhookOff by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDeviceDialog = false },
            title = { Text("Add Smart Home Device") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = devName,
                        onValueChange = { devName = it },
                        label = { Text("Device Name (e.g. Desk Lamp)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = devRoom,
                        onValueChange = { devRoom = it },
                        label = { Text("Room (Living Room, Bedroom, Office)") },
                        singleLine = true
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("LIGHT", "AC", "PLUG", "FAN", "LOCK")) { t ->
                            FilterChip(
                                selected = devType == t,
                                onClick = { devType = t },
                                label = { Text(t) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = haEntity,
                        onValueChange = { haEntity = it },
                        label = { Text("HA Entity ID (optional, e.g. light.desk)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = webhookOn,
                        onValueChange = { webhookOn = it },
                        label = { Text("LAN Webhook ON URL (optional)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = webhookOff,
                        onValueChange = { webhookOff = it },
                        label = { Text("LAN Webhook OFF URL (optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (devName.isNotBlank()) {
                        onAddDevice(devName, devRoom, devType, haEntity, webhookOn, webhookOff)
                        showAddDeviceDialog = false
                    }
                }) { Text("Add Device") }
            },
            dismissButton = { TextButton(onClick = { showAddDeviceDialog = false }) { Text("Cancel") } }
        )
    }
}
