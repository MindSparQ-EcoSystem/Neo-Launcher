package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.ImageBitmap
import com.example.ui.theme.NeoThemeMode
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val themeMode: String = NeoThemeMode.OBSIDIAN_DARK.name,
    val dayStartHour: Long = 6L,
    val nightStartHour: Long = 18L,
    val clock24h: Boolean = false,
    val showSeconds: Boolean = true,
    val analogClock: Boolean = false,
    val weatherCity: String = "Kathmandu",
    val weatherCelsius: Boolean = true,
    val waterGoalMl: Long = 2000L,
    val waterServingMl: Long = 250L,
    val gridColumns: Long = 4L,
    val showDock: Boolean = true,
    val enabledCards: List<String> = DEFAULT_DASHBOARD_CARDS,
    val onboardingComplete: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedThemeMode(): NeoThemeMode =
        NeoThemeMode.entries.firstOrNull { it.name == themeMode } ?: NeoThemeMode.OBSIDIAN_DARK

    companion object {
        val DEFAULT_DASHBOARD_CARDS = listOf(
            "CLOCK",
            "AI_BRIEFING",
            "WEATHER",
            "QUICK_TOOLS",
            "WATER",
            "COUNTDOWN",
            "MEDIA",
            "CALENDAR",
            "BATTERY"
        )
    }
}

enum class CountdownCategory(val label: String) {
    BIRTHDAY("Birthday"),
    ANNIVERSARY("Anniversary"),
    EXAM("Exam"),
    WORK("Work"),
    CUSTOM("Custom");

    companion object {
        fun safeValueOf(raw: String): CountdownCategory =
            entries.firstOrNull { it.name == raw } ?: CUSTOM
    }
}

@Keep
@IgnoreExtraProperties
data class CountdownEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = CountdownCategory.CUSTOM.name,
    val targetEpochMillis: Long = 0L,
    val allDay: Boolean = false,
    val repeatYearly: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WaterLog(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val consumedMl: Long = 0L,
    val goalMl: Long = 2000L,
    val glassesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Habit(
    @DocumentId val id: String = "",
    val title: String = "",
    val iconName: String = "bolt",
    val streakCount: Long = 0L,
    val lastCompletedDate: String = "",
    val targetDaysPerWeek: Long = 7L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiMemory(
    @DocumentId val id: String = "",
    val key: String = "",
    val value: String = "",
    val source: String = "USER_CONFIRMED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiMessage(
    @DocumentId val id: String = "",
    val role: String = "USER",
    val content: String = "",
    val modelTag: String = "",
    val toolSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HomeShortcut(
    @DocumentId val id: String = "",
    val label: String = "",
    val packageName: String = "",
    val itemType: String = "APP",
    val folderApps: List<String> = emptyList(),
    val inDock: Boolean = false,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutomationRule(
    @DocumentId val id: String = "",
    val name: String = "",
    val triggerType: String = "TIME_SCHEDULE",
    val triggerValue: String = "18:00",
    val actionType: String = "SET_THEME",
    val actionValue: String = "OBSIDIAN_DARK",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- Local Device & Runtime Models ---

data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val category: String,
    val icon: ImageBitmap?,
    val isSystemApp: Boolean
)

data class WeatherHourlyPoint(
    val timeLabel: String,
    val temperatureC: Double,
    val weatherCode: Int,
    val rainChancePercent: Int = 0
)

data class WeatherForecastDay(
    val dayLabel: String,
    val dateLabel: String = "",
    val condition: String,
    val weatherCode: Int,
    val maxTempC: Double,
    val minTempC: Double,
    val rainChancePercent: Int = 0
)

data class WeatherSnapshot(
    val cityName: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windKmh: Double,
    val weatherCode: Int,
    val conditionLabel: String,
    val sunrise: String,
    val sunset: String,
    val updatedAtMillis: Long,
    val isStale: Boolean = false,
    val latitude: Double = 27.7172,
    val longitude: Double = 85.3240,
    val uvIndexMax: Double = 0.0,
    val hourly: List<WeatherHourlyPoint> = emptyList(),
    val forecast: List<WeatherForecastDay> = emptyList()
)

data class CalendarAgendaItem(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val location: String
)

data class BatteryTelemetry(
    val percent: Int,
    val isCharging: Boolean,
    val temperatureC: Float
)

enum class PermissionState {
    GRANTED,
    NOT_GRANTED,
    RESTRICTED
}

data class PermissionStatusItem(
    val id: String,
    val title: String,
    val purpose: String,
    val state: PermissionState,
    val isCore: Boolean
)
