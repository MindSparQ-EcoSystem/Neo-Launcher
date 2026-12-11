package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.HomeLayoutMode
import com.example.data.model.InstalledApp
import com.example.launcher.LauncherEngine
import com.example.ui.components.NeoCard
import com.example.ui.components.NeoSearchBar
import com.example.ui.components.NeoSectionHeader
import com.example.ui.components.NeoStatusPill
import com.example.ui.components.NeoSurfaceStyle
import com.example.ui.theme.LocalNeoTokens
import com.example.viewmodel.HubTab
import com.example.viewmodel.NeoDestination
import com.example.viewmodel.NeoLauncherViewModel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerScreen(
    viewModel: NeoLauncherViewModel,
    launcherEngine: LauncherEngine,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val hiddenPackages by viewModel.hiddenPackages.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val homeLayout by viewModel.homeLayoutConfig.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedAppForMenu by remember { mutableStateOf<InstalledApp?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showEmptySpacePopup by remember { mutableStateOf(false) }

    val categories = remember(installedApps, hiddenPackages) {
        val cats = installedApps.map { it.category }.distinct().sorted()
        buildList {
            add("All")
            addAll(cats)
            if (hiddenPackages.isNotEmpty()) add("Hidden")
        }
    }

    val filteredApps = remember(installedApps, hiddenPackages, searchQuery, selectedCategory) {
        val base = if (selectedCategory == "Hidden") {
            installedApps.filter { it.packageName in hiddenPackages }
        } else {
            val visible = installedApps.filterNot { it.packageName in hiddenPackages }
            if (selectedCategory == "All") visible else visible.filter { it.category == selectedCategory }
        }
        if (searchQuery.isBlank()) base else launcherEngine.searchAppsRanked(base, searchQuery)
    }

    val emptySpaceInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        NeoSectionHeader(
            title = "App Drawer",
            subtitle = "${filteredApps.size} apps • Tap empty space below for Quick Actions",
            trailing = {
                Row {
                    IconButton(
                        onClick = { showCreateFolderDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("create_folder_btn")
                    ) {
                        Icon(Icons.Rounded.CreateNewFolder, "Create folder", tint = tokens.primary)
                    }
                    IconButton(
                        onClick = { showEmptySpacePopup = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("drawer_quick_menu_btn")
                    ) {
                        Icon(Icons.Rounded.MoreVert, "Drawer quick menu", tint = tokens.textSecondary)
                    }
                }
            }
        )
        Spacer(Modifier.height(12.dp))

        NeoSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search installed apps…",
            onVoiceClick = { viewModel.navigateTo(NeoDestination.AI) },
            modifier = Modifier.testTag("app_drawer_search")
        )

        Spacer(Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { cat ->
                val selected = cat == selectedCategory
                FilterChip(
                    selected = selected,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.primary,
                        selectedLabelColor = if (tokens.isDark) tokens.background else Color.White,
                        containerColor = tokens.surface,
                        labelColor = tokens.textSecondary
                    )
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (filteredApps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .combinedClickable(
                        interactionSource = emptySpaceInteraction,
                        indication = null,
                        onClick = { showEmptySpacePopup = true },
                        onLongClick = { showEmptySpacePopup = true }
                    ),
                contentAlignment = Alignment.Center
            ) {
                NeoCard(style = NeoSurfaceStyle.INSET) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Apps, "No apps", tint = tokens.textSecondary, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("No matching apps found", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                        Text(
                            "Tap empty space for Drawer Actions or clear your filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            val cols = profile.gridColumns.toInt().coerceIn(3, 5)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .combinedClickable(
                        interactionSource = emptySpaceInteraction,
                        indication = null,
                        onClick = { showEmptySpacePopup = true },
                        onLongClick = { showEmptySpacePopup = true }
                    )
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(cols),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .combinedClickable(
                                    onClick = { viewModel.launchApp(app.packageName) },
                                    onLongClick = { selectedAppForMenu = app }
                                )
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                        ) {
                            NeoCard(
                                style = NeoSurfaceStyle.RAISED,
                                cornerRadius = 18.dp,
                                contentPadding = PaddingValues(10.dp),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    if (app.icon != null) {
                                        Image(
                                            bitmap = app.icon,
                                            contentDescription = app.label,
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Apps, app.label, tint = tokens.primary)
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Dedicated Empty-Space Interactive Zone below the app icons
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .combinedClickable(
                                    onClick = { showEmptySpacePopup = true },
                                    onLongClick = { showEmptySpacePopup = true }
                                )
                                .testTag("drawer_empty_space_zone"),
                            contentAlignment = Alignment.Center
                        ) {
                            NeoStatusPill(
                                label = "Tap or Hold Empty Space • Quick Menu",
                                color = tokens.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    // Empty-Space Quick Launcher Popup
    if (showEmptySpacePopup) {
        val currentCols = profile.gridColumns.toInt().coerceIn(3, 5)
        val isClean3D = homeLayout.mode == HomeLayoutMode.CLEAN_3D_MINIMAL
        AlertDialog(
            onDismissRequest = { showEmptySpacePopup = false },
            containerColor = tokens.surface,
            titleContentColor = tokens.textPrimary,
            textContentColor = tokens.textPrimary,
            title = { Text("Drawer Quick Actions") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionOptionRow(Icons.Rounded.CreateNewFolder, "Create Home Folder (All Apps)") {
                        showEmptySpacePopup = false
                        showCreateFolderDialog = true
                    }

                    // Grid column switcher inline
                    NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 14.dp, contentPadding = PaddingValues(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Grid Columns", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(3, 4, 5).forEach { c ->
                                    FilterChip(
                                        selected = currentCols == c,
                                        onClick = { viewModel.updateGridColumns(c) },
                                        label = { Text("$c") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = tokens.primary,
                                            selectedLabelColor = if (tokens.isDark) tokens.background else Color.White,
                                            containerColor = tokens.surface,
                                            labelColor = tokens.textSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }

                    ActionOptionRow(
                        if (isClean3D) Icons.Rounded.Dashboard else Icons.Rounded.Wallpaper,
                        if (isClean3D) "Switch to Full Dashboard Home" else "Switch to Clean 3D Minimal Home"
                    ) {
                        viewModel.updateHomeLayoutConfig(
                            homeLayout.copy(
                                mode = if (isClean3D) HomeLayoutMode.FULL_DASHBOARD else HomeLayoutMode.CLEAN_3D_MINIMAL
                            )
                        )
                        showEmptySpacePopup = false
                        viewModel.navigateTo(NeoDestination.HOME)
                    }

                    ActionOptionRow(Icons.Rounded.CleaningServices, "Open Cleaner, RAM & Security Guard") {
                        showEmptySpacePopup = false
                        viewModel.openHubTab(HubTab.CLEANER_GUARD)
                    }

                    ActionOptionRow(
                        Icons.Rounded.VisibilityOff,
                        if (hiddenPackages.isEmpty()) "Hidden Apps (0 hidden)" else "View Hidden Apps (${hiddenPackages.size})"
                    ) {
                        showEmptySpacePopup = false
                        if (hiddenPackages.isNotEmpty()) {
                            selectedCategory = "Hidden"
                        } else {
                            viewModel.showMessage("Long-press any app icon to hide it from the drawer.")
                        }
                    }

                    ActionOptionRow(Icons.Rounded.Refresh, "Refresh Installed Apps") {
                        viewModel.refreshInstalledApps()
                        showEmptySpacePopup = false
                        viewModel.showMessage("Refreshed app catalog")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showEmptySpacePopup = false }) { Text("Close") }
            }
        )
    }

    // Per-App Long-Press Context Menu
    val menuApp = selectedAppForMenu
    if (menuApp != null) {
        val isHidden = menuApp.packageName in hiddenPackages
        AlertDialog(
            onDismissRequest = { selectedAppForMenu = null },
            containerColor = tokens.surface,
            titleContentColor = tokens.textPrimary,
            textContentColor = tokens.textPrimary,
            title = { Text(menuApp.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(menuApp.packageName, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    ActionOptionRow(Icons.Rounded.PushPin, "Pin to Home & Dock") {
                        viewModel.pinAppToHome(menuApp, inDock = true)
                        selectedAppForMenu = null
                    }
                    ActionOptionRow(
                        if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        if (isHidden) "Restore to Drawer" else "Hide from Drawer"
                    ) {
                        viewModel.toggleHideApp(menuApp.packageName)
                        selectedAppForMenu = null
                    }
                    ActionOptionRow(Icons.Rounded.Info, "Android App Info") {
                        launcherEngine.openAppDetails(menuApp.packageName)
                        selectedAppForMenu = null
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.launchApp(menuApp.packageName)
                        selectedAppForMenu = null
                    }
                ) { Text("Open App") }
            },
            dismissButton = {
                TextButton(onClick = { selectedAppForMenu = null }) { Text("Close") }
            }
        )
    }

    // Fixed & Upgraded Create Home Folder Dialog (Scrollable, Searchable, ALL Apps Selectable)
    if (showCreateFolderDialog) {
        var folderTitle by remember { mutableStateOf("") }
        var appFilter by remember { mutableStateOf("") }
        val pickedPackages = remember { mutableStateListOf<String>() }

        val candidateApps = remember(installedApps, appFilter) {
            if (appFilter.isBlank()) installedApps
            else installedApps.filter {
                it.label.contains(appFilter, ignoreCase = true) ||
                    it.category.contains(appFilter, ignoreCase = true)
            }
        }

        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            containerColor = tokens.surface,
            titleContentColor = tokens.textPrimary,
            textContentColor = tokens.textPrimary,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Create Home Folder")
                    NeoStatusPill(label = "${pickedPackages.size} selected", color = tokens.primary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = folderTitle,
                        onValueChange = { folderTitle = it },
                        label = { Text("Folder name (e.g. Work, Social)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("folder_name_input")
                    )
                    OutlinedTextField(
                        value = appFilter,
                        onValueChange = { appFilter = it },
                        label = { Text("Filter ${installedApps.size} apps…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("folder_app_search_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tap any apps (${candidateApps.size} shown)",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    candidateApps.forEach { app ->
                                        if (app.packageName !in pickedPackages) {
                                            pickedPackages.add(app.packageName)
                                        }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) { Text("Select All") }
                            TextButton(
                                onClick = { pickedPackages.clear() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) { Text("Clear") }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 220.dp, max = 320.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(tokens.surfaceInset)
                            .padding(6.dp)
                            .testTag("folder_app_picker_list"),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(candidateApps, key = { it.packageName }) { app ->
                            val checked = app.packageName in pickedPackages
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (checked) tokens.primary.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable {
                                        if (checked) pickedPackages.remove(app.packageName)
                                        else pickedPackages.add(app.packageName)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isNowChecked ->
                                        if (isNowChecked && app.packageName !in pickedPackages) {
                                            pickedPackages.add(app.packageName)
                                        } else if (!isNowChecked) {
                                            pickedPackages.remove(app.packageName)
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = tokens.primary,
                                        uncheckedColor = tokens.textSecondary
                                    )
                                )
                                if (app.icon != null) {
                                    Image(
                                        bitmap = app.icon,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = folderTitle.isNotBlank() && pickedPackages.isNotEmpty(),
                    onClick = {
                        viewModel.createAppFolder(folderTitle.trim(), pickedPackages.toList())
                        showCreateFolderDialog = false
                    },
                    modifier = Modifier.testTag("confirm_create_folder_btn")
                ) { Text("Create (${pickedPackages.size})") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ActionOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    NeoCard(
        style = NeoSurfaceStyle.RAISED,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(12.dp),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, label, tint = tokens.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
        }
    }
}
