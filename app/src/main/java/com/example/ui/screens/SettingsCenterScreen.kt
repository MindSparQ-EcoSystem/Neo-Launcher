package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AiProviderKind
import com.example.data.local.HomeLayoutMode
import com.example.data.model.PermissionState
import com.example.data.model.UserProfile
import com.example.ui.components.ByokAiStudioDialog
import com.example.ui.components.Clean3DWallpaperPickerDialog
import com.example.ui.components.NEO_3D_WALLPAPERS
import com.example.ui.components.NeoButton
import com.example.ui.components.NeoCard
import com.example.ui.components.NeoSectionHeader
import com.example.ui.components.NeoStatusPill
import com.example.ui.components.NeoSurfaceStyle
import com.example.ui.components.NeoSwitch
import com.example.ui.theme.LocalNeoTokens
import com.example.ui.theme.NeoThemeMode
import com.example.viewmodel.HubTab
import com.example.viewmodel.NeoLauncherViewModel
import kotlin.math.roundToInt

private data class AutomationTemplate(
    val label: String,
    val name: String,
    val triggerType: String,
    val triggerValue: String,
    val actionType: String,
    val actionValue: String
)

private val STANDARD_AUTOMATION_TEMPLATES = listOf(
    AutomationTemplate("Sunset Dark", "Sunset Obsidian Night", "TIME_SCHEDULE", "19:00", "SET_THEME", "OBSIDIAN_DARK"),
    AutomationTemplate("Morning Light", "Morning Soft Light", "TIME_SCHEDULE", "07:00", "SET_THEME", "SOFT_LIGHT"),
    AutomationTemplate("Focus 25m", "Deep Focus Sprint", "MANUAL_ROUTINE", "One-Tap", "START_TIMER", "25"),
    AutomationTemplate("Cinema Night", "Cinema Ambient Scene", "TIME_SCHEDULE", "21:00", "RUN_SCENE", "CINEMA"),
    AutomationTemplate("Clean Cache", "Daily Cache & RAM Boost", "TIME_SCHEDULE", "08:00", "CLEAN_CACHE", "AUTO"),
    AutomationTemplate("AI Briefing", "Morning AI Briefing", "TIME_SCHEDULE", "07:30", "DAILY_BRIEFING", "SUMMARY")
)

private data class AutomationActionOption(
    val label: String,
    val actionType: String,
    val actionValue: String
)

private val AUTOMATION_ACTION_OPTIONS = listOf(
    AutomationActionOption("Obsidian Dark", "SET_THEME", "OBSIDIAN_DARK"),
    AutomationActionOption("Soft Light", "SET_THEME", "SOFT_LIGHT"),
    AutomationActionOption("Morning Scene", "RUN_SCENE", "MORNING"),
    AutomationActionOption("Deep Focus Scene", "RUN_SCENE", "FOCUS"),
    AutomationActionOption("Cinema Scene", "RUN_SCENE", "CINEMA"),
    AutomationActionOption("Start 25m Timer", "START_TIMER", "25"),
    AutomationActionOption("Clean Cache & RAM", "CLEAN_CACHE", "AUTO"),
    AutomationActionOption("AI Briefing", "DAILY_BRIEFING", "SUMMARY")
)

@Composable
fun SettingsCenterScreen(
    viewModel: NeoLauncherViewModel,
    userEmail: String?,
    onRequestDefaultLauncher: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    val context = LocalContext.current

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val automations by viewModel.automations.collectAsStateWithLifecycle()
    val isDefaultLauncher by viewModel.isDefaultLauncher.collectAsStateWithLifecycle()
    val byokConfig by viewModel.byokConfig.collectAsStateWithLifecycle()
    val remoteModels by viewModel.remoteModels.collectAsStateWithLifecycle()
    val byokLoadingModels by viewModel.byokLoadingModels.collectAsStateWithLifecycle()
    val byokValidationState by viewModel.byokValidationState.collectAsStateWithLifecycle()
    val homeLayout by viewModel.homeLayoutConfig.collectAsStateWithLifecycle()
    val memoryStorage by viewModel.memoryStorage.collectAsStateWithLifecycle()

    var showAutomationDialog by remember { mutableStateOf(false) }
    var showByokDialog by remember { mutableStateOf(false) }
    var showClean3DPicker by remember { mutableStateOf(false) }
    var exportJsonPreview by remember { mutableStateOf<String?>(null) }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = tokens.primary,
        selectedLabelColor = if (tokens.isDark) tokens.background else Color.White,
        containerColor = tokens.surface,
        labelColor = tokens.textSecondary
    )

    val runtimePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshDeviceState()
    }

    val multiPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        viewModel.refreshDeviceState()
        val grantedCount = results.values.count { it }
        viewModel.showMessage("Updated permissions ($grantedCount granted)")
    }

    fun openAppDetailsSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        runCatching { context.startActivity(intent) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        item {
            NeoSectionHeader(
                title = "NEO Settings & Control",
                subtitle = "Theme engine, Clean 3D Home, permissions & automations"
            )
        }

        // 1. Dual Day/Night Theme Engine
        item {
            val activeMode = profile.resolvedThemeMode()
            NeoCard(style = NeoSurfaceStyle.GLOW_ACCENT, cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Day & Night Theme Engine", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                    Text(
                        text = "Switch between Obsidian Dark, Soft Light, System, or an automatic time schedule.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NeoThemeMode.entries) { mode ->
                            val label = when (mode) {
                                NeoThemeMode.OBSIDIAN_DARK -> "Obsidian"
                                NeoThemeMode.SOFT_LIGHT -> "Soft Light"
                                NeoThemeMode.AUTO_SCHEDULE -> "Auto Schedule"
                                NeoThemeMode.SYSTEM -> "System"
                            }
                            FilterChip(
                                selected = activeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(label) },
                                colors = chipColors,
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    if (activeMode == NeoThemeMode.AUTO_SCHEDULE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Day: ${profile.dayStartHour}:00  •  Night: ${profile.nightStartHour}:00",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = {
                                    val nextDay = ((profile.dayStartHour.toInt() + 1) % 12).coerceAtLeast(5)
                                    viewModel.updateThemeSchedule(nextDay, profile.nightStartHour.toInt())
                                }) { Text("Day +1h") }
                                TextButton(onClick = {
                                    val nextNight = if (profile.nightStartHour >= 22L) 17 else profile.nightStartHour.toInt() + 1
                                    viewModel.updateThemeSchedule(profile.dayStartHour.toInt(), nextNight)
                                }) { Text("Night +1h") }
                            }
                        }
                    }
                }
            }
        }

        // 1b. Home Layout Mode & Clean 3D Minimal Wallpaper Gallery
        item {
            val isClean3D = homeLayout.mode == HomeLayoutMode.CLEAN_3D_MINIMAL
            val activeScene = NEO_3D_WALLPAPERS[homeLayout.selectedWallpaperIndex.coerceIn(0, NEO_3D_WALLPAPERS.lastIndex)]
            NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Home Screen Experience", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            Text(
                                text = "Choose a rich Smart Dashboard or an ultra-clean 3D Minimal Wallpaper Home.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                        NeoStatusPill(
                            label = if (isClean3D) "3D CLEAN" else "DASHBOARD",
                            color = if (isClean3D) tokens.secondary else tokens.primary
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isClean3D,
                            onClick = { viewModel.updateHomeLayoutConfig(homeLayout.copy(mode = HomeLayoutMode.FULL_DASHBOARD)) },
                            label = { Text("Full Dashboard") },
                            colors = chipColors,
                            modifier = Modifier.testTag("settings_mode_full_dashboard")
                        )
                        FilterChip(
                            selected = isClean3D,
                            onClick = { viewModel.updateHomeLayoutConfig(homeLayout.copy(mode = HomeLayoutMode.CLEAN_3D_MINIMAL)) },
                            label = { Text("Clean 3D Home") },
                            colors = chipColors,
                            modifier = Modifier.testTag("settings_mode_clean_3d")
                        )
                    }

                    Text(
                        text = if (homeLayout.autoScrollWallpapers) {
                            "3D Gallery: Auto-scrolling all 12 scenes every ${homeLayout.autoScrollIntervalSec}s"
                        } else {
                            "Pinned 3D Scene: ${activeScene.title} (${activeScene.category})"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textSecondary
                    )

                    NeoButton(
                        text = "Customize 3D Gallery & Minimal Widgets",
                        icon = Icons.Rounded.Wallpaper,
                        primary = isClean3D,
                        onClick = { showClean3DPicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_open_3d_gallery_btn")
                    )
                }
            }
        }

        // 2. Default Launcher & Clock Preferences
        item {
            NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Launcher & Clock", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                        NeoStatusPill(
                            label = if (isDefaultLauncher) "Default Home" else "Not Default",
                            color = if (isDefaultLauncher) tokens.success else tokens.warning
                        )
                    }

                    NeoButton(
                        text = if (isDefaultLauncher) "Change Default Home App" else "Set NEO as Default Launcher",
                        icon = Icons.Rounded.Home,
                        primary = !isDefaultLauncher,
                        onClick = onRequestDefaultLauncher,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_default_launcher_btn")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("App Drawer Grid Columns", style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(3, 4, 5).forEach { cols ->
                                FilterChip(
                                    selected = profile.gridColumns.toInt() == cols,
                                    onClick = { viewModel.updateGridColumns(cols) },
                                    label = { Text("$cols") },
                                    colors = chipColors
                                )
                            }
                        }
                    }

                    SettingToggleRow(
                        label = "24-Hour Digital Clock",
                        checked = profile.clock24h,
                        onToggle = { viewModel.updateClockSettings(it, profile.showSeconds, profile.analogClock) }
                    )
                    SettingToggleRow(
                        label = "Show Clock Seconds",
                        checked = profile.showSeconds,
                        onToggle = { viewModel.updateClockSettings(profile.clock24h, it, profile.analogClock) }
                    )
                    SettingToggleRow(
                        label = "Analog Clock Mode",
                        checked = profile.analogClock,
                        onToggle = { viewModel.updateClockSettings(profile.clock24h, profile.showSeconds, it) }
                    )
                    SettingToggleRow(
                        label = "Celsius (°C) Weather Unit",
                        checked = profile.weatherCelsius,
                        onToggle = { viewModel.toggleWeatherUnit() }
                    )
                }
            }
        }

        // 3. Dashboard Card Visibility & Order Editor
        item {
            NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Dashboard Cards & Order", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                    Text(
                        text = "Toggle cards on or off and adjust their order on your Home Dashboard.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    UserProfile.DEFAULT_DASHBOARD_CARDS.forEach { cardKey ->
                        val enabled = cardKey in profile.enabledCards
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = cardKey.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (enabled) {
                                IconButton(onClick = { viewModel.moveDashboardCard(cardKey, -1) }) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move $cardKey up", tint = tokens.textSecondary)
                                }
                                IconButton(onClick = { viewModel.moveDashboardCard(cardKey, 1) }) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move $cardKey down", tint = tokens.textSecondary)
                                }
                            }
                            NeoSwitch(
                                checked = enabled,
                                onCheckedChange = { viewModel.toggleDashboardCard(cardKey) }
                            )
                        }
                    }
                }
            }
        }

        // 4. Smart Permission Center (Voice Control, Camera, Contacts, Phone & System)
        item {
            NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Smart Permission Center", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            Text(
                                text = "Enable permissions for hands-free voice camera, contacts & phone control",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                        IconButton(onClick = { openAppDetailsSettings() }) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Open Android app settings", tint = tokens.textSecondary)
                        }
                    }

                    NeoButton(
                        text = "Grant Voice Control Permissions",
                        icon = Icons.Rounded.Security,
                        primary = true,
                        onClick = {
                            val reqList = buildList {
                                add(Manifest.permission.RECORD_AUDIO)
                                add(Manifest.permission.CAMERA)
                                add(Manifest.permission.READ_CONTACTS)
                                add(Manifest.permission.CALL_PHONE)
                                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                add(Manifest.permission.READ_CALENDAR)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }.toTypedArray()
                            multiPermLauncher.launch(reqList)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_grant_all_voice_perms_btn")
                    )

                    permissions.forEach { perm ->
                        val isGranted = perm.state == PermissionState.GRANTED
                        NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 16.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(perm.title, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                                    NeoStatusPill(
                                        label = if (isGranted) "Granted" else "Not Granted",
                                        color = if (isGranted) tokens.success else tokens.warning
                                    )
                                }
                                Text(perm.purpose, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                if (!isGranted) {
                                    NeoButton(
                                        text = "Grant Access",
                                        primary = false,
                                        onClick = {
                                            when (perm.id) {
                                                "launcher_role" -> onRequestDefaultLauncher()
                                                "camera" -> runtimePermLauncher.launch(Manifest.permission.CAMERA)
                                                "contacts" -> runtimePermLauncher.launch(Manifest.permission.READ_CONTACTS)
                                                "phone" -> runtimePermLauncher.launch(Manifest.permission.CALL_PHONE)
                                                "location" -> runtimePermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                                "microphone" -> runtimePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                "calendar" -> runtimePermLauncher.launch(Manifest.permission.READ_CALENDAR)
                                                "notifications" -> {
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                        runtimePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    } else openAppDetailsSettings()
                                                }
                                                else -> openAppDetailsSettings()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4b. Multi-User BYOK & Live Model Studio Shortcut
        item {
            NeoCard(
                style = NeoSurfaceStyle.GLOW_ACCENT,
                cornerRadius = 20.dp,
                onClick = { showByokDialog = true },
                modifier = Modifier.testTag("settings_byok_card")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = tokens.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("BYOK AI Studio & Open Validation", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                        Text(
                            text = if (byokConfig.activeProvider == AiProviderKind.NEO_CLOUD) {
                                "Active: Built-in NEO Cloud • Add your Gemini, OpenRouter Free, or OpenCode key"
                            } else {
                                "Active: ${byokConfig.activeProvider.label} (${byokConfig.currentModelId()})"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                    NeoStatusPill(label = "KEYS", color = tokens.secondary)
                }
            }
        }

        // 4c. CCleaner, Live RAM & Antivirus Security Guard Shortcut
        item {
            val ramPct = (memoryStorage.ramUsedFraction * 100f).roundToInt()
            NeoCard(
                style = NeoSurfaceStyle.RAISED,
                cornerRadius = 20.dp,
                onClick = { viewModel.openHubTab(HubTab.CLEANER_GUARD) },
                modifier = Modifier.testTag("settings_cleaner_guard_card")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = tokens.secondary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cleaner, Live RAM & Security Guard", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                        Text(
                            text = "Clean junk caches, inspect RAM ($ramPct% used), and run full app security scan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                    NeoStatusPill(label = "SCAN", color = tokens.primary)
                }
            }
        }

        // 5. Standardized Executable AI Automations Studio
        item {
            NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AI Automations Studio", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            Text(
                                text = "Tap a quick preset to add, or press Play to execute any rule immediately.",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                        TextButton(onClick = { showAutomationDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Custom")
                        }
                    }

                    // One-Tap Standard Presets
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(STANDARD_AUTOMATION_TEMPLATES) { tpl ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    viewModel.addAutomation(
                                        name = tpl.name,
                                        triggerType = tpl.triggerType,
                                        triggerValue = tpl.triggerValue,
                                        actionType = tpl.actionType,
                                        actionValue = tpl.actionValue
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                label = { Text(tpl.label) },
                                colors = chipColors
                            )
                        }
                    }

                    if (automations.isEmpty()) {
                        NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 14.dp, contentPadding = PaddingValues(12.dp)) {
                            Text(
                                text = "No rules yet. Tap any preset above (Sunset Dark, Focus 25m, Clean Cache, AI Briefing) to add a ready-to-run automation.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    } else {
                        automations.forEach { rule ->
                            NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 14.dp, contentPadding = PaddingValues(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rule.name, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                                        Text(
                                            text = "${rule.triggerValue} → ${rule.actionType.replace('_', ' ')}: ${rule.actionValue.replace('_', ' ')}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.runAutomationRuleNow(rule) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Run rule now", tint = tokens.success)
                                    }
                                    NeoSwitch(
                                        checked = rule.enabled,
                                        onCheckedChange = { viewModel.toggleAutomation(rule) }
                                    )
                                    IconButton(
                                        onClick = { viewModel.deleteAutomation(rule.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete automation", tint = tokens.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Smart Home Phase 2 Hub Launcher
        item {
            NeoCard(
                style = NeoSurfaceStyle.GLOW_ACCENT,
                cornerRadius = 20.dp,
                onClick = { viewModel.openHubTab(HubTab.SMART_HOME) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = tokens.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Smart Home Hub • Phase 2", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                        Text(
                            text = "Configure Home Assistant / LAN Webhooks, rooms, devices, and one-tap scenes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                    NeoStatusPill(label = "OPEN", color = tokens.success)
                }
            }
        }

        // 7. Account, Export & Sign Out
        item {
            NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Account & Data Privacy", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                    Text(
                        text = "Signed in as ${profile.displayName.ifBlank { "NEO User" }}" +
                            if (!userEmail.isNullOrBlank()) " ($userEmail)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeoButton(
                            text = "Export JSON",
                            icon = Icons.Rounded.Download,
                            primary = false,
                            onClick = { exportJsonPreview = viewModel.buildUserDataExportJson() },
                            modifier = Modifier.weight(1f)
                        )
                        NeoButton(
                            text = "Sign Out",
                            icon = Icons.AutoMirrored.Rounded.Logout,
                            primary = false,
                            onClick = onSignOut,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_sign_out_btn")
                        )
                    }
                }
            }
        }
    }

    // Structured Custom Automation Rule Dialog
    if (showAutomationDialog) {
        var name by remember { mutableStateOf("Evening Focus Routine") }
        var triggerType by remember { mutableStateOf("TIME_SCHEDULE") }
        var triggerValue by remember { mutableStateOf("19:00") }
        var selectedAction by remember { mutableStateOf(AUTOMATION_ACTION_OPTIONS.first()) }

        AlertDialog(
            onDismissRequest = { showAutomationDialog = false },
            containerColor = tokens.surface,
            titleContentColor = tokens.textPrimary,
            textContentColor = tokens.textPrimary,
            title = { Text("Create Automation Rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Rule Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Trigger Type", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(
                            listOf(
                                "TIME_SCHEDULE" to "Time",
                                "BATTERY_LOW" to "Battery Low",
                                "MANUAL_ROUTINE" to "One-Tap"
                            )
                        ) { (code, label) ->
                            FilterChip(
                                selected = triggerType == code,
                                onClick = {
                                    triggerType = code
                                    triggerValue = when (code) {
                                        "BATTERY_LOW" -> "20%"
                                        "MANUAL_ROUTINE" -> "Manual"
                                        else -> "19:00"
                                    }
                                },
                                label = { Text(label) },
                                colors = chipColors
                            )
                        }
                    }

                    OutlinedTextField(
                        value = triggerValue,
                        onValueChange = { triggerValue = it },
                        label = {
                            Text(
                                when (triggerType) {
                                    "BATTERY_LOW" -> "Battery Threshold (e.g. 20%)"
                                    "MANUAL_ROUTINE" -> "Routine Tag (e.g. One-Tap)"
                                    else -> "Schedule Time (HH:mm)"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Action to Execute", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AUTOMATION_ACTION_OPTIONS) { opt ->
                            FilterChip(
                                selected = selectedAction == opt,
                                onClick = { selectedAction = opt },
                                label = { Text(opt.label) },
                                colors = chipColors
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        viewModel.addAutomation(
                            name = name.trim(),
                            triggerType = triggerType,
                            triggerValue = triggerValue.trim().ifBlank { "19:00" },
                            actionType = selectedAction.actionType,
                            actionValue = selectedAction.actionValue
                        )
                        showAutomationDialog = false
                    }
                }) { Text("Save Rule") }
            },
            dismissButton = {
                TextButton(onClick = { showAutomationDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showClean3DPicker) {
        Clean3DWallpaperPickerDialog(
            config = homeLayout,
            onUpdateConfig = { viewModel.updateHomeLayoutConfig(it) },
            onDismiss = { showClean3DPicker = false }
        )
    }

    if (exportJsonPreview != null) {
        AlertDialog(
            onDismissRequest = { exportJsonPreview = null },
            containerColor = tokens.surface,
            titleContentColor = tokens.textPrimary,
            textContentColor = tokens.textPrimary,
            title = { Text("Exported NEO Data (JSON)") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = exportJsonPreview.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { exportJsonPreview = null }) { Text("Close") }
            }
        )
    }

    if (showByokDialog) {
        ByokAiStudioDialog(
            currentConfig = byokConfig,
            remoteModels = remoteModels,
            isLoadingModels = byokLoadingModels,
            validationState = byokValidationState,
            onRefreshModels = { viewModel.refreshByokModels(it) },
            onValidate = { viewModel.validateByokProvider(it) },
            onClearValidation = { viewModel.clearByokValidation() },
            onSave = { viewModel.saveByokConfig(it) },
            onDismiss = { showByokDialog = false }
        )
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val tokens = LocalNeoTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
        NeoSwitch(checked = checked, onCheckedChange = onToggle)
    }
}
