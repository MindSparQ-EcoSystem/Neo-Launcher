package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.HomeLayoutConfig
import com.example.data.local.HomeLayoutMode
import com.example.data.model.HomeShortcut
import com.example.data.model.InstalledApp
import com.example.data.model.WeatherSnapshot
import com.example.ui.theme.LocalNeoTokens
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class ThreeDWallpaperScene(
    val index: Int,
    val title: String,
    val category: String,
    @DrawableRes val drawableRes: Int? = null,
    val primaryHex: Long = 0xFF9D82FF,
    val secondaryHex: Long = 0xFF5CE1E6,
    val bgTopHex: Long = 0xFF0E0E18,
    val bgBottomHex: Long = 0xFF1A162D
)

val NEO_3D_WALLPAPERS: List<ThreeDWallpaperScene> = listOf(
    ThreeDWallpaperScene(0, "Obsidian Prisms", "3D Render", R.drawable.img_3d_obsidian_prism_1796905963061),
    ThreeDWallpaperScene(1, "Aurora Ribbons", "3D Render", R.drawable.img_3d_aurora_spheres_1796905963946),
    ThreeDWallpaperScene(2, "Porcelain Monolith", "3D Render", R.drawable.img_3d_golden_monolith_1796905962626),
    ThreeDWallpaperScene(3, "Silky Cyber Waves", "3D Render", R.drawable.img_3d_cyber_waves_1796905964559),
    ThreeDWallpaperScene(4, "Himalaya Crystal", "3D Render", R.drawable.img_3d_himalaya_crystal_1796905989080),
    ThreeDWallpaperScene(5, "Orbital Neon Rings", "3D Live", null, 0xFF9D82FF, 0xFF5CE1E6, 0xFF0D0F1C, 0xFF1E1736),
    ThreeDWallpaperScene(6, "Amethyst Tide", "3D Live", null, 0xFFC58AF9, 0xFFF48FB1, 0xFF140D22, 0xFF28183D),
    ThreeDWallpaperScene(7, "Emerald Matrix", "3D Live", null, 0xFF4CE0A8, 0xFF26C6DA, 0xFF0A191A, 0xFF112C2E),
    ThreeDWallpaperScene(8, "Solar Horizon", "3D Live", null, 0xFFFFC857, 0xFFFF7A59, 0xFF1A1216, 0xFF331D1E),
    ThreeDWallpaperScene(9, "Cosmic Lattice", "3D Live", null, 0xFF64B5F6, 0xFF9D82FF, 0xFF091124, 0xFF182247),
    ThreeDWallpaperScene(10, "Arctic Glass", "3D Live", null, 0xFF80DEEA, 0xFFE0F7FA, 0xFF0C1C26, 0xFF1C3847),
    ThreeDWallpaperScene(11, "Zen Gravity Orbs", "3D Live", null, 0xFFF2B705, 0xFF4F6DF5, 0xFF121526, 0xFF232948)
)

@Composable
fun Clean3DHomeScreen(
    layoutConfig: HomeLayoutConfig,
    nowMillis: Long,
    is24h: Boolean,
    weather: WeatherSnapshot?,
    isCelsius: Boolean,
    shortcuts: List<HomeShortcut>,
    installedApps: List<InstalledApp>,
    onUpdateLayout: (HomeLayoutConfig) -> Unit,
    onEditClock: () -> Unit,
    onEditCity: () -> Unit,
    onOpenAi: () -> Unit,
    onOpenApps: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpenFolder: (HomeShortcut) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    var showGalleryPicker by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(
        initialPage = layoutConfig.selectedWallpaperIndex.coerceIn(0, NEO_3D_WALLPAPERS.lastIndex),
        pageCount = { NEO_3D_WALLPAPERS.size }
    )

    // Keep pager aligned when user pins a specific wallpaper from picker
    LaunchedEffect(layoutConfig.selectedWallpaperIndex) {
        val target = layoutConfig.selectedWallpaperIndex.coerceIn(0, NEO_3D_WALLPAPERS.lastIndex)
        if (pagerState.currentPage != target && !layoutConfig.autoScrollWallpapers) {
            pagerState.animateScrollToPage(target)
        }
    }

    // Smooth auto-scrolling 3D gallery carousel when enabled
    LaunchedEffect(layoutConfig.autoScrollWallpapers, layoutConfig.autoScrollIntervalSec) {
        if (layoutConfig.autoScrollWallpapers) {
            while (true) {
                delay(layoutConfig.autoScrollIntervalSec * 1000L)
                val nextPage = (pagerState.currentPage + 1) % NEO_3D_WALLPAPERS.size
                pagerState.animateScrollToPage(nextPage)
            }
        }
    }

    val appByPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
    val dockItems = remember(shortcuts, installedApps) {
        if (shortcuts.isNotEmpty()) shortcuts.take(4) else emptyList()
    }
    val fallbackDockApps = remember(installedApps) { installedApps.take(4) }

    Box(modifier = modifier.fillMaxSize()) {
        // Full-bleed 3D Wallpaper Pager
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            ThreeDSceneBackdrop(
                scene = NEO_3D_WALLPAPERS[page],
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle readability scrim at top and bottom so text is always crisp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.45f),
                        0.35f to Color.Transparent,
                        0.68f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.62f)
                    )
                )
        )

        // Minimal Floating Foreground UI
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Controls: Scene label + Auto-scroll toggle + Gallery Picker + Switch to Dashboard
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.Black.copy(alpha = 0.42f))
                            .clickable { showGalleryPicker = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("clean_3d_gallery_btn")
                    ) {
                        Icon(Icons.Rounded.Wallpaper, contentDescription = "3D Gallery", tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${NEO_3D_WALLPAPERS[pagerState.currentPage].title} (${pagerState.currentPage + 1}/${NEO_3D_WALLPAPERS.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f))
                                .clickable {
                                    onUpdateLayout(
                                        layoutConfig.copy(
                                            autoScrollWallpapers = !layoutConfig.autoScrollWallpapers,
                                            selectedWallpaperIndex = pagerState.currentPage
                                        )
                                    )
                                }
                                .testTag("clean_3d_autoscroll_toggle")
                        ) {
                            Icon(
                                imageVector = if (layoutConfig.autoScrollWallpapers) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Toggle 3D auto-scroll",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black.copy(alpha = 0.48f))
                                .clickable {
                                    onUpdateLayout(layoutConfig.copy(mode = HomeLayoutMode.FULL_DASHBOARD))
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("switch_to_full_dashboard_btn")
                        ) {
                            Icon(Icons.Rounded.Dashboard, contentDescription = "Full Dashboard", tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Dashboard", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }

                // Minimal Floating Glass Clock
                if (layoutConfig.showMinimalClock) {
                    val timeFmt = remember(is24h) {
                        SimpleDateFormat(if (is24h) "HH:mm" else "h:mm", Locale.getDefault())
                    }
                    val dateFmt = remember { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()) }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onEditClock)
                            .padding(top = 8.dp)
                    ) {
                        Text(
                            text = timeFmt.format(Date(nowMillis)),
                            style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Light),
                            color = Color.White
                        )
                        Text(
                            text = dateFmt.format(Date(nowMillis)),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                // Optional Minimal Weather Pill
                if (layoutConfig.showMinimalWeather) {
                    val tempStr = if (weather != null) {
                        val v = if (isCelsius) weather.temperatureC else (weather.temperatureC * 9.0 / 5.0 + 32.0)
                        "${v.roundToInt()}°${if (isCelsius) "C" else "F"} • ${weather.conditionLabel}"
                    } else "Tap to set city"

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.Black.copy(alpha = 0.38f))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
                                .clickable(onClick = onEditCity)
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = "Change city", tint = tokens.secondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "${weather?.cityName ?: "Weather"}  |  $tempStr",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Bottom Minimal Controls: AI Bar + Pinned Dock + Page Dots
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Carousel Page Indicator Dots
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    NEO_3D_WALLPAPERS.forEachIndexed { idx, _ ->
                        val active = idx == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (active) 18.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.White.copy(alpha = 0.35f))
                        )
                    }
                }

                if (layoutConfig.showMinimalAiBar) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.Black.copy(alpha = 0.48f))
                            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(24.dp))
                            .clickable(onClick = onOpenAi)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Ask NEO", tint = tokens.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Ask NEO AI or speak a voice command...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Rounded.Mic, contentDescription = "Voice", tint = tokens.secondary, modifier = Modifier.size(20.dp))
                    }
                }

                if (layoutConfig.showMinimalDock) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(Color.Black.copy(alpha = 0.48f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(26.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (dockItems.isNotEmpty()) {
                            dockItems.forEach { sc ->
                                val app = appByPkg[sc.packageName]
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable {
                                            if (sc.itemType == "FOLDER") onOpenFolder(sc) else onLaunchApp(sc.packageName)
                                        }
                                ) {
                                    when {
                                        sc.itemType == "FOLDER" -> Icon(Icons.Rounded.Folder, sc.label, tint = Color.White)
                                        app?.icon != null -> Image(app.icon, sc.label, modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)))
                                        else -> Icon(Icons.Rounded.Home, sc.label, tint = Color.White)
                                    }
                                }
                            }
                        } else {
                            fallbackDockApps.forEach { app ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable { onLaunchApp(app.packageName) }
                                ) {
                                    if (app.icon != null) {
                                        Image(app.icon, app.label, modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)))
                                    } else {
                                        Icon(Icons.Rounded.Home, app.label, tint = Color.White)
                                    }
                                }
                            }
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(tokens.primary.copy(alpha = 0.85f))
                                .clickable(onClick = onOpenApps)
                        ) {
                            Icon(Icons.Rounded.Apps, contentDescription = "Open App Drawer", tint = Color.White)
                        }
                    }
                }
            }
        }
    }

    if (showGalleryPicker) {
        Clean3DWallpaperPickerDialog(
            config = layoutConfig,
            onUpdateConfig = onUpdateLayout,
            onDismiss = { showGalleryPicker = false }
        )
    }
}

@Composable
fun ThreeDSceneBackdrop(
    scene: ThreeDWallpaperScene,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "bg_3d_${scene.index}")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bg_drift"
    )

    if (scene.drawableRes != null) {
        Image(
            painter = painterResource(id = scene.drawableRes),
            contentDescription = scene.title,
            contentScale = ContentScale.Crop,
            modifier = modifier.graphicsLayer {
                val zoom = 1.03f + drift * 0.05f
                scaleX = zoom
                scaleY = zoom
                translationY = (drift - 0.5f) * 18f
            }
        )
    } else {
        val c1 = Color(scene.primaryHex)
        val c2 = Color(scene.secondaryHex)
        val bgTop = Color(scene.bgTopHex)
        val bgBot = Color(scene.bgBottomHex)

        Canvas(modifier = modifier) {
            drawRect(Brush.verticalGradient(listOf(bgTop, bgBot)))
            val w = size.width
            val h = size.height
            val phase = drift * 2f * PI.toFloat()

            // Glowing depth sphere 1
            val cx1 = w * (0.3f + 0.16f * cos(phase))
            val cy1 = h * (0.36f + 0.08f * sin(phase))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = 0.72f), c1.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(cx1, cy1),
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = Offset(cx1, cy1)
            )

            // Glowing depth sphere 2
            val cx2 = w * (0.72f - 0.18f * sin(phase))
            val cy2 = h * (0.62f + 0.09f * cos(phase))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c2.copy(alpha = 0.65f), c2.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(cx2, cy2),
                    radius = w * 0.52f
                ),
                radius = w * 0.52f,
                center = Offset(cx2, cy2)
            )

            // Layered 3D orbital rings / waves depending on scene index
            when (scene.index % 3) {
                0 -> {
                    for (r in 1..4) {
                        val radius = w * (0.14f * r) + sin(phase + r) * 14f
                        drawCircle(
                            color = Color.White.copy(alpha = 0.16f / r + 0.06f),
                            radius = radius,
                            center = Offset(w * 0.5f, h * 0.48f),
                            style = Stroke(width = (3.5f - r * 0.5f).dp.toPx())
                        )
                    }
                }
                1 -> {
                    for (wave in 0..4) {
                        val path = Path()
                        val baseY = h * (0.52f + wave * 0.075f)
                        path.moveTo(0f, baseY)
                        val steps = 16
                        for (s in 1..steps) {
                            val x = w * s / steps
                            val y = baseY + sin(phase + s * 0.55f + wave * 0.9f) * (24f + wave * 6f)
                            path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = if (wave % 2 == 0) c1.copy(alpha = 0.32f) else c2.copy(alpha = 0.28f),
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                    }
                }
                else -> {
                    // Floating 3D glossy glass spheres with specular highlight
                    val orbs = listOf(
                        Triple(0.28f, 0.46f, 0.13f),
                        Triple(0.68f, 0.42f, 0.17f),
                        Triple(0.48f, 0.65f, 0.11f)
                    )
                    orbs.forEachIndexed { idx, (fx, fy, fr) ->
                        val ox = w * fx + cos(phase + idx * 2f) * 18f
                        val oy = h * fy + sin(phase + idx * 1.6f) * 22f
                        val rad = w * fr
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.78f), c1.copy(alpha = 0.6f), bgTop.copy(alpha = 0.85f)),
                                center = Offset(ox - rad * 0.3f, oy - rad * 0.3f),
                                radius = rad * 1.25f
                            ),
                            radius = rad,
                            center = Offset(ox, oy)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Clean3DWallpaperPickerDialog(
    config: HomeLayoutConfig,
    onUpdateConfig: (HomeLayoutConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    var draft by remember(config) { mutableStateOf(config) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        NeoCard(
            style = NeoSurfaceStyle.RAISED,
            cornerRadius = 26.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Clean 3D Home Studio",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "12 curated 3D wallpapers • Auto-scroll or pin your favorite",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = tokens.textSecondary)
                    }
                }

                // Auto-Scroll Toggle & Speed
                NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-Scroll 3D Gallery", style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                                Text("Smoothly cycles across all 12 3D scenes", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                            }
                            NeoSwitch(
                                checked = draft.autoScrollWallpapers,
                                onCheckedChange = { draft = draft.copy(autoScrollWallpapers = it) }
                            )
                        }
                        if (draft.autoScrollWallpapers) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(5, 8, 15).forEach { sec ->
                                    FilterChip(
                                        selected = draft.autoScrollIntervalSec == sec,
                                        onClick = { draft = draft.copy(autoScrollIntervalSec = sec) },
                                        label = { Text("${sec}s") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = tokens.primary,
                                            selectedLabelColor = if (tokens.isDark) tokens.background else Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // 12-Wallpaper Visual Grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) {
                    items(NEO_3D_WALLPAPERS, key = { it.index }) { scene ->
                        val selected = draft.selectedWallpaperIndex == scene.index
                        Box(
                            modifier = Modifier
                                .height(112.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) tokens.primary else tokens.outline.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    draft = draft.copy(
                                        selectedWallpaperIndex = scene.index,
                                        autoScrollWallpapers = false
                                    )
                                }
                        ) {
                            ThreeDSceneBackdrop(scene = scene, modifier = Modifier.fillMaxSize())
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.22f))
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = tokens.primary,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(18.dp)
                                )
                            }
                            Text(
                                text = scene.title,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp)
                            )
                        }
                    }
                }

                // Minimal Widgets Visibility Toggles
                Text("Minimal Home Widgets", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = draft.showMinimalClock,
                        onClick = { draft = draft.copy(showMinimalClock = !draft.showMinimalClock) },
                        label = { Text("Clock") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.primary,
                            selectedLabelColor = if (tokens.isDark) tokens.background else Color.White
                        )
                    )
                    FilterChip(
                        selected = draft.showMinimalWeather,
                        onClick = { draft = draft.copy(showMinimalWeather = !draft.showMinimalWeather) },
                        label = { Text("Weather") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.primary,
                            selectedLabelColor = if (tokens.isDark) tokens.background else Color.White
                        )
                    )
                    FilterChip(
                        selected = draft.showMinimalAiBar,
                        onClick = { draft = draft.copy(showMinimalAiBar = !draft.showMinimalAiBar) },
                        label = { Text("AI Bar") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.primary,
                            selectedLabelColor = if (tokens.isDark) tokens.background else Color.White
                        )
                    )
                    FilterChip(
                        selected = draft.showMinimalDock,
                        onClick = { draft = draft.copy(showMinimalDock = !draft.showMinimalDock) },
                        label = { Text("Dock") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.primary,
                            selectedLabelColor = if (tokens.isDark) tokens.background else Color.White
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    NeoButton(
                        text = "Apply 3D Home",
                        primary = true,
                        onClick = {
                            onUpdateConfig(draft.copy(mode = HomeLayoutMode.CLEAN_3D_MINIMAL))
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}
