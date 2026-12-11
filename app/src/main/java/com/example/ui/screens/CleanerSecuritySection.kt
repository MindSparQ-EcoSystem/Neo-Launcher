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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.tools.AppRiskLevel
import com.example.tools.DeviceHealthEngine
import com.example.tools.MemoryStorageSnapshot
import com.example.ui.components.NeoButton
import com.example.ui.components.NeoCard
import com.example.ui.components.NeoCircularProgress
import com.example.ui.components.NeoStatusPill
import com.example.ui.components.NeoSurfaceStyle
import com.example.ui.theme.LocalNeoTokens
import com.example.viewmodel.SecurityScanUiState
import kotlin.math.roundToInt

@Composable
fun CleanerSecuritySection(
    snapshot: MemoryStorageSnapshot,
    scanState: SecurityScanUiState,
    onRefreshHealth: () -> Unit,
    onCleanCaches: () -> Unit,
    onRunFullScan: () -> Unit,
    onOpenUsageAccess: () -> Unit = {},
    onOpenSystemStorage: () -> Unit = {},
    onOpenAppInfo: (String) -> Unit,
    onUninstallApp: (String) -> Unit
) {
    val tokens = LocalNeoTokens.current

    LaunchedEffect(Unit) {
        onRefreshHealth()
    }

    val ramPct = (snapshot.ramUsedFraction * 100f).roundToInt()
    val storagePct = (snapshot.storageUsedFraction * 100f).roundToInt()
    val ramAccent = when {
        ramPct >= 85 -> tokens.error
        ramPct >= 68 -> tokens.warning
        else -> tokens.primary
    }
    val storageAccent = when {
        storagePct >= 88 -> tokens.error
        storagePct >= 72 -> tokens.warning
        else -> tokens.secondary
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        // 1. Live Hardware RAM & Storage Monitor
        item {
            NeoCard(style = NeoSurfaceStyle.GLOW_ACCENT, cornerRadius = 24.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Live RAM & Storage Monitor",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = if (snapshot.isLowMemory) "Low memory warning active" else "Real-time Android memory & disk telemetry",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (snapshot.isLowMemory) tokens.error else tokens.textSecondary
                            )
                        }
                        IconButton(
                            onClick = onRefreshHealth,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("cleaner_refresh_health_btn")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh RAM and Storage", tint = tokens.primary)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            NeoCircularProgress(
                                progress = snapshot.ramUsedFraction,
                                centerLabel = "$ramPct%",
                                subLabel = "RAM Used",
                                accentColor = ramAccent,
                                size = 122.dp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${DeviceHealthEngine.formatBytes(snapshot.usedRamBytes)} / ${DeviceHealthEngine.formatBytes(snapshot.totalRamBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "${DeviceHealthEngine.formatBytes(snapshot.availRamBytes)} free",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.success
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            NeoCircularProgress(
                                progress = snapshot.storageUsedFraction,
                                centerLabel = "$storagePct%",
                                subLabel = "Storage",
                                accentColor = storageAccent,
                                size = 122.dp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${DeviceHealthEngine.formatBytes(snapshot.usedStorageBytes)} / ${DeviceHealthEngine.formatBytes(snapshot.totalStorageBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "${DeviceHealthEngine.formatBytes(snapshot.availStorageBytes)} free",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.secondary
                            )
                        }
                    }
                }
            }
        }

        // 2. CCleaner Cache & RAM Optimizer + System Storage Permission Guide
        item {
            NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = tokens.primary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("NEO Junk & Cache Cleaner", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                Text(
                                    text = "NEO Private Cache: ${DeviceHealthEngine.formatBytes(snapshot.appCacheBytes)} (${snapshot.appCacheFileCount} file(s))",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                        NeoStatusPill(
                            label = if (snapshot.appCacheFileCount > 0) "CLEANABLE" else "CLEAN",
                            color = if (snapshot.appCacheFileCount > 0) tokens.warning else tokens.success
                        )
                    }

                    if (!scanState.lastCleanSummary.isNullOrBlank()) {
                        NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 14.dp, contentPadding = PaddingValues(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = tokens.success, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = scanState.lastCleanSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textPrimary
                                )
                            }
                        }
                    }

                    NeoButton(
                        text = if (scanState.isCleaning) "Cleaning Cache & Optimizing RAM…" else "Clean NEO Cache & Boost RAM",
                        icon = Icons.Rounded.Memory,
                        primary = true,
                        onClick = onCleanCaches,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cleaner_boost_btn")
                    )

                    // Transparent Android Device-Wide Cleaner & Usage Access Permission Card
                    NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Device-Wide App Cache Permission",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = tokens.textPrimary
                                )
                                NeoStatusPill(
                                    label = if (snapshot.hasUsageAccess) "GRANTED" else "NEEDS ACCESS",
                                    color = if (snapshot.hasUsageAccess) tokens.success else tokens.warning
                                )
                            }
                            Text(
                                text = "Android isolates other apps' caches for privacy. Grant Usage Access or open Android's Deep Storage Manager below to clear gigabytes of system & third-party app caches.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NeoButton(
                                    text = if (snapshot.hasUsageAccess) "Usage Access" else "Enable Permission",
                                    icon = Icons.Rounded.Settings,
                                    primary = !snapshot.hasUsageAccess,
                                    onClick = onOpenUsageAccess,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("cleaner_usage_access_btn")
                                )
                                NeoButton(
                                    text = "System Storage",
                                    icon = Icons.Rounded.Storage,
                                    primary = false,
                                    onClick = onOpenSystemStorage,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("cleaner_system_storage_btn")
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Antivirus & Full App Security Audit Scanner
        item {
            val report = scanState.report
            NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = tokens.secondary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Antivirus & Privacy Security Guard", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                Text(
                                    text = "Inspects installed apps for high-risk permissions, unknown sources & debug flags",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                        if (report != null) {
                            val scoreColor = when {
                                report.securityScore >= 85 -> tokens.success
                                report.securityScore >= 65 -> tokens.warning
                                else -> tokens.error
                            }
                            NeoStatusPill(label = "${report.securityScore}/100", color = scoreColor)
                        }
                    }

                    if (scanState.isScanning) {
                        val progress = if (scanState.totalCount > 0) {
                            (scanState.scannedCount.toFloat() / scanState.totalCount.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { progress },
                                color = tokens.primary,
                                trackColor = tokens.surfaceInset,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Text(
                                text = "Scanning ${scanState.scannedCount}/${scanState.totalCount}: ${scanState.currentAppLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    NeoButton(
                        text = if (scanState.isScanning) "Scanning Installed Apps…" else "Run Full Security Scan",
                        icon = Icons.Rounded.Security,
                        primary = true,
                        onClick = onRunFullScan,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_full_scan_btn")
                    )

                    if (report != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ScanStatChip("Scanned", "${report.totalScanned}", tokens.primary, Modifier.weight(1f))
                            ScanStatChip("Safe", "${report.safeCount}", tokens.success, Modifier.weight(1f))
                            ScanStatChip("Review", "${report.reviewCount}", tokens.warning, Modifier.weight(1f))
                            ScanStatChip("Risk", "${report.highRiskCount}", tokens.error, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 4. Security Findings & Remediation Actions
        val report = scanState.report
        if (report != null) {
            if (report.findings.isEmpty()) {
                item {
                    NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 18.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = tokens.success, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Device Protected — Zero Threats Flagged", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                                Text(
                                    text = "All ${report.totalScanned} scanned apps passed permission and installer integrity checks.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                }
            } else {
                items(report.findings, key = { it.packageName }) { finding ->
                    val badgeColor = if (finding.riskLevel == AppRiskLevel.HIGH_RISK) tokens.error else tokens.warning
                    NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 18.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = badgeColor, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = finding.label,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Source: ${finding.installerSource}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }
                                NeoStatusPill(label = finding.riskLevel.label, color = badgeColor)
                            }

                            finding.reasons.forEach { reason ->
                                Text(
                                    text = "• $reason",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NeoButton(
                                    text = "App Info",
                                    icon = Icons.Rounded.Info,
                                    primary = false,
                                    onClick = { onOpenAppInfo(finding.packageName) },
                                    modifier = Modifier.weight(1f)
                                )
                                if (!finding.isSystemApp) {
                                    NeoButton(
                                        text = "Uninstall",
                                        icon = Icons.Rounded.DeleteForever,
                                        primary = true,
                                        onClick = { onUninstallApp(finding.packageName) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanStatChip(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    NeoCard(
        style = NeoSurfaceStyle.INSET,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp),
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
        }
    }
}
