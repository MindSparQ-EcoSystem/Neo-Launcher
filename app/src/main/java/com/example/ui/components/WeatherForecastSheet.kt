package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.WeatherForecastDay
import com.example.data.model.WeatherSnapshot
import com.example.ui.theme.LocalNeoTokens
import kotlin.math.roundToInt

private enum class WeatherForecastTab(val label: String) {
    TODAY("Today (24h)"),
    WEEKLY("Weekly (7d)"),
    EXTENDED("16-Day Outlook")
}

@Composable
fun WeatherForecastSheet(
    weather: WeatherSnapshot,
    isCelsius: Boolean,
    onToggleUnit: () -> Unit,
    onUseGps: () -> Unit,
    onOpenMaps: () -> Unit,
    onEditCity: () -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    var activeTab by remember { mutableStateOf(WeatherForecastTab.TODAY) }

    fun fmtTemp(c: Double): String {
        val v = if (isCelsius) c else (c * 9.0 / 5.0 + 32.0)
        return "${v.roundToInt()}°${if (isCelsius) "C" else "F"}"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(tokens.background, tokens.surface, tokens.background)
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = tokens.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text(
                                text = weather.cityName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (weather.latitude != 0.0 || weather.longitude != 0.0) {
                                Text(
                                    text = String.format("%.3f°N, %.3f°E • Open-Meteo Live", weather.latitude, weather.longitude),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                    Row {
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh weather", tint = tokens.primary)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("weather_sheet_close")) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close forecast", tint = tokens.textSecondary)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Quick Location & Map Controls
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        NeoButton(
                            text = "Live GPS",
                            icon = Icons.Rounded.MyLocation,
                            primary = true,
                            onClick = onUseGps,
                            modifier = Modifier.testTag("weather_sheet_gps_btn")
                        )
                    }
                    item {
                        NeoButton(
                            text = "Open in Maps",
                            icon = Icons.Rounded.Map,
                            primary = false,
                            onClick = onOpenMaps,
                            modifier = Modifier.testTag("weather_sheet_maps_btn")
                        )
                    }
                    item {
                        NeoButton(
                            text = "Change City",
                            icon = Icons.Rounded.EditLocationAlt,
                            primary = false,
                            onClick = onEditCity,
                            modifier = Modifier.testTag("weather_sheet_city_btn")
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Current Weather Hero Card
                NeoCard(style = NeoSurfaceStyle.GLOW_ACCENT, cornerRadius = 22.dp, onClick = onToggleUnit) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (weather.weatherCode <= 1) Icons.Rounded.WbSunny else Icons.Rounded.WbCloudy,
                                contentDescription = weather.conditionLabel,
                                tint = tokens.secondary,
                                modifier = Modifier.size(46.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = fmtTemp(weather.temperatureC),
                                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "${weather.conditionLabel} • Feels ${fmtTemp(weather.feelsLikeC)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WaterDrop, null, tint = tokens.secondary, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("${weather.humidityPercent}%", style = MaterialTheme.typography.labelMedium, color = tokens.textPrimary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Air, null, tint = tokens.primary, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("${weather.windKmh.roundToInt()} km/h", style = MaterialTheme.typography.labelMedium, color = tokens.textPrimary)
                            }
                            Text(
                                text = "☀ ${weather.sunrise}  ☾ ${weather.sunset}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                            if (weather.uvIndexMax > 0.0) {
                                Text(
                                    text = "UV Max ${String.format("%.1f", weather.uvIndexMax)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.warning
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Today / Weekly / 16-Day Monthly Outlook Tab Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WeatherForecastTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        Surface(
                            onClick = { activeTab = tab },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) tokens.primary else tokens.surface,
                            border = BorderStroke(1.dp, if (selected) tokens.primary else tokens.outlineSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("weather_tab_${tab.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp)
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) {
                                        if (tokens.isDark) tokens.background else Color.White
                                    } else {
                                        tokens.textSecondary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Tab Content
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    when (activeTab) {
                        WeatherForecastTab.TODAY -> {
                            item {
                                Text(
                                    text = "Next 24 Hours",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = tokens.textPrimary
                                )
                            }
                            if (weather.hourly.isEmpty()) {
                                item {
                                    NeoCard(style = NeoSurfaceStyle.INSET) {
                                        Text(
                                            "Tap Refresh to load 24-hour live temperature and rain probability.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }
                            } else {
                                item {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(weather.hourly) { pt ->
                                            NeoCard(
                                                style = NeoSurfaceStyle.RAISED,
                                                cornerRadius = 16.dp,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(pt.timeLabel, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                                    Spacer(Modifier.height(6.dp))
                                                    Icon(
                                                        imageVector = if (pt.weatherCode <= 1) Icons.Rounded.WbSunny else Icons.Rounded.WbCloudy,
                                                        contentDescription = null,
                                                        tint = if (pt.weatherCode <= 1) tokens.warning else tokens.secondary,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                    Spacer(Modifier.height(6.dp))
                                                    Text(
                                                        text = fmtTemp(pt.temperatureC),
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = tokens.textPrimary
                                                    )
                                                    if (pt.rainChancePercent > 0) {
                                                        Spacer(Modifier.height(2.dp))
                                                        Text(
                                                            text = "${pt.rainChancePercent}% ☂",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = tokens.secondary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (weather.forecast.isNotEmpty()) {
                                item {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Upcoming Days Preview",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = tokens.textPrimary
                                    )
                                }
                                items(weather.forecast.take(5)) { day ->
                                    ForecastDayRow(day = day, formatTemp = ::fmtTemp)
                                }
                            }
                        }

                        WeatherForecastTab.WEEKLY -> {
                            val week = weather.forecast.take(7)
                            item {
                                Text(
                                    text = "7-Day Detailed Forecast",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = tokens.textPrimary
                                )
                            }
                            items(week) { day ->
                                ForecastDayRow(day = day, formatTemp = ::fmtTemp)
                            }
                        }

                        WeatherForecastTab.EXTENDED -> {
                            val extended = weather.forecast
                            if (extended.isNotEmpty()) {
                                val avgHigh = extended.map { it.maxTempC }.average()
                                val avgLow = extended.map { it.minTempC }.average()
                                val rainyDays = extended.count { it.rainChancePercent >= 40 }
                                item {
                                    NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 18.dp) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("Avg High", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                                Text(fmtTemp(avgHigh), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = tokens.primary)
                                            }
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("Avg Low", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                                Text(fmtTemp(avgLow), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = tokens.secondary)
                                            }
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("Rainy Days", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                                Text("$rainyDays / ${extended.size}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = tokens.warning)
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                Text(
                                    text = "16-Day Extended Monthly Outlook",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = tokens.textPrimary
                                )
                            }
                            items(extended) { day ->
                                ForecastDayRow(day = day, formatTemp = ::fmtTemp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastDayRow(
    day: WeatherForecastDay,
    formatTemp: (Double) -> String
) {
    val tokens = LocalNeoTokens.current
    NeoCard(
        style = NeoSurfaceStyle.RAISED,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.width(86.dp)) {
                Text(
                    text = day.dayLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.textPrimary
                )
                if (day.dateLabel.isNotBlank()) {
                    Text(day.dateLabel, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (day.weatherCode <= 1) Icons.Rounded.WbSunny else Icons.Rounded.WbCloudy,
                    contentDescription = null,
                    tint = if (day.weatherCode <= 1) tokens.warning else tokens.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                if (day.rainChancePercent > 0) {
                    Icon(Icons.Rounded.Umbrella, contentDescription = null, tint = tokens.secondary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "${day.rainChancePercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.secondary
                    )
                } else {
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = formatTemp(day.minTempC),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(tokens.secondary, tokens.primary)
                            )
                        )
                )
                Text(
                    text = formatTemp(day.maxTempC),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary
                )
            }
        }
    }
}
