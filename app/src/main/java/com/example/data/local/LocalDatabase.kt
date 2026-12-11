package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.ui.theme.NeoThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// --- Clock Studio Enums & Config ---

enum class ClockLayoutStyle(val label: String) {
    DIGITAL_MINIMAL("Digital Clean"),
    ANALOG_CLASSIC("Analog Dial"),
    SPLIT_DUAL("Split Analog + Digital"),
    BOLD_STACKED("Bold Stacked"),
    COMPACT_PILL("Compact Pill")
}

enum class ClockAccentStyle(val label: String) {
    PRIMARY("Theme Accent"),
    CYAN_GLOW("Cyber Cyan"),
    EMERALD("Emerald Pulse"),
    SOLAR_GOLD("Solar Gold"),
    MONOCHROME("Monochrome")
}

enum class ClockSizeScale(val label: String) {
    COMPACT("Compact"),
    MEDIUM("Balanced"),
    LARGE("Large")
}

data class ClockDesignConfig(
    val layout: ClockLayoutStyle = ClockLayoutStyle.DIGITAL_MINIMAL,
    val accent: ClockAccentStyle = ClockAccentStyle.PRIMARY,
    val sizeScale: ClockSizeScale = ClockSizeScale.MEDIUM,
    val showDayProgress: Boolean = true,
    val showDate: Boolean = true
)

data class SmartBridgeConfig(
    val bridgeName: String = "Home Assistant / LAN",
    val baseUrl: String = "",
    val accessToken: String = ""
) {
    val isConfigured: Boolean get() = baseUrl.trim().startsWith("http")
}

// --- Room Local Cache & Offline Persistence ---

@Entity(tableName = "cached_weather")
data class CachedWeatherEntity(
    @PrimaryKey val id: Int = 1,
    val cityName: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windKmh: Double,
    val weatherCode: Int,
    val conditionLabel: String,
    val sunrise: String,
    val sunset: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "quick_notes")
data class QuickNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val pinned: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "hidden_apps")
data class HiddenAppEntity(
    @PrimaryKey val packageName: String
)

@Entity(tableName = "voice_recordings")
data class VoiceRecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "smart_devices")
data class SmartDeviceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val room: String,
    val deviceType: String, // LIGHT, AC, PLUG, FAN, LOCK
    val isOn: Boolean = false,
    val levelValue: Int = 75, // brightness % or AC temp °C (16..30)
    val haEntityId: String = "",
    val webhookOnUrl: String = "",
    val webhookOffUrl: String = "",
    val lastSyncedStatus: String = "Local Profile"
)

@Dao
interface NeoLocalDao {
    @Query("SELECT * FROM cached_weather WHERE id = 1 LIMIT 1")
    fun observeCachedWeather(): Flow<CachedWeatherEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveWeather(weather: CachedWeatherEntity)

    @Query("SELECT * FROM quick_notes ORDER BY pinned DESC, updatedAtMillis DESC")
    fun observeNotes(): Flow<List<QuickNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: QuickNoteEntity)

    @Query("DELETE FROM quick_notes WHERE id = :id")
    suspend fun deleteNote(id: Long)

    @Query("SELECT packageName FROM hidden_apps")
    fun observeHiddenPackages(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun hideApp(entity: HiddenAppEntity)

    @Query("DELETE FROM hidden_apps WHERE packageName = :packageName")
    suspend fun unhideApp(packageName: String)

    @Query("SELECT * FROM voice_recordings ORDER BY createdAtMillis DESC")
    fun observeRecordings(): Flow<List<VoiceRecordingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecording(rec: VoiceRecordingEntity): Long

    @Query("DELETE FROM voice_recordings WHERE id = :id")
    suspend fun deleteRecording(id: Long)

    @Query("SELECT * FROM smart_devices ORDER BY room ASC, name ASC")
    fun observeSmartDevices(): Flow<List<SmartDeviceEntity>>

    @Query("SELECT COUNT(*) FROM smart_devices")
    suspend fun smartDeviceCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSmartDevice(device: SmartDeviceEntity): Long

    @Query("DELETE FROM smart_devices WHERE id = :id")
    suspend fun deleteSmartDevice(id: Long)
}

@Database(
    entities = [
        CachedWeatherEntity::class,
        QuickNoteEntity::class,
        HiddenAppEntity::class,
        VoiceRecordingEntity::class,
        SmartDeviceEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class NeoLocalDatabase : RoomDatabase() {
    abstract fun dao(): NeoLocalDao

    companion object {
        @Volatile
        private var INSTANCE: NeoLocalDatabase? = null

        fun getInstance(context: Context): NeoLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NeoLocalDatabase::class.java,
                    "neo_launcher_local.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

// --- DataStore Instant Local Theme, Clock Studio & Smart Bridge Preferences ---

private val Context.neoPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "neo_theme_prefs")

data class LocalThemeConfig(
    val themeMode: NeoThemeMode = NeoThemeMode.OBSIDIAN_DARK,
    val dayStartHour: Int = 6,
    val nightStartHour: Int = 18,
    val onboardingSeen: Boolean = false
)

enum class AiProviderKind(val label: String, val subtitle: String) {
    NEO_CLOUD("NEO Cloud (Built-in)", "Google Login • No API key needed"),
    GEMINI_BYOK("Gemini BYOK", "Your own Google AI Studio key"),
    OPENROUTER("OpenRouter", "Daily free & latest models"),
    OPENCODE("OpenCode / Custom", "OpenCode Zen or OpenAI-compatible")
}

data class ByokProviderConfig(
    val activeProvider: AiProviderKind = AiProviderKind.NEO_CLOUD,
    val geminiApiKey: String = "",
    val geminiModelId: String = "gemini-3.5-flash-lite",
    val openRouterApiKey: String = "",
    val openRouterModelId: String = "openrouter/free",
    val openRouterFreeOnly: Boolean = true,
    val openCodeBaseUrl: String = "https://opencode.ai/zen/v1",
    val openCodeApiKey: String = "",
    val openCodeModelId: String = "big-pickle",
    val lastValidatedSummary: String = ""
) {
    fun currentApiKey(): String = when (activeProvider) {
        AiProviderKind.NEO_CLOUD -> ""
        AiProviderKind.GEMINI_BYOK -> geminiApiKey.trim()
        AiProviderKind.OPENROUTER -> openRouterApiKey.trim()
        AiProviderKind.OPENCODE -> openCodeApiKey.trim()
    }

    fun currentModelId(): String = when (activeProvider) {
        AiProviderKind.NEO_CLOUD -> "NEO Cloud"
        AiProviderKind.GEMINI_BYOK -> geminiModelId.trim().ifBlank { "gemini-3.5-flash-lite" }
        AiProviderKind.OPENROUTER -> openRouterModelId.trim().ifBlank { "openrouter/free" }
        AiProviderKind.OPENCODE -> openCodeModelId.trim().ifBlank { "big-pickle" }
    }
}

enum class HomeLayoutMode(val label: String) {
    FULL_DASHBOARD("Full Dashboard"),
    CLEAN_3D_MINIMAL("Clean 3D Home")
}

data class HomeLayoutConfig(
    val mode: HomeLayoutMode = HomeLayoutMode.FULL_DASHBOARD,
    val selectedWallpaperIndex: Int = 0,
    val autoScrollWallpapers: Boolean = true,
    val autoScrollIntervalSec: Int = 8,
    val showMinimalClock: Boolean = true,
    val showMinimalWeather: Boolean = true,
    val showMinimalAiBar: Boolean = true,
    val showMinimalDock: Boolean = true
)

class LocalPreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DAY_HOUR = intPreferencesKey("day_start_hour")
        val NIGHT_HOUR = intPreferencesKey("night_start_hour")
        val ONBOARDING_SEEN = booleanPreferencesKey("onboarding_seen")

        val CLOCK_LAYOUT = stringPreferencesKey("clock_layout")
        val CLOCK_ACCENT = stringPreferencesKey("clock_accent")
        val CLOCK_SIZE = stringPreferencesKey("clock_size")
        val CLOCK_SHOW_PROGRESS = booleanPreferencesKey("clock_show_progress")
        val CLOCK_SHOW_DATE = booleanPreferencesKey("clock_show_date")

        val BRIDGE_NAME = stringPreferencesKey("smart_bridge_name")
        val BRIDGE_URL = stringPreferencesKey("smart_bridge_url")
        val BRIDGE_TOKEN = stringPreferencesKey("smart_bridge_token")

        val AI_PROVIDER = stringPreferencesKey("byok_ai_provider")
        val BYOK_GEMINI_KEY = stringPreferencesKey("byok_gemini_key")
        val BYOK_GEMINI_MODEL = stringPreferencesKey("byok_gemini_model")
        val BYOK_OPENROUTER_KEY = stringPreferencesKey("byok_openrouter_key")
        val BYOK_OPENROUTER_MODEL = stringPreferencesKey("byok_openrouter_model")
        val BYOK_OPENROUTER_FREE_ONLY = booleanPreferencesKey("byok_openrouter_free_only")
        val BYOK_OPENCODE_URL = stringPreferencesKey("byok_opencode_url")
        val BYOK_OPENCODE_KEY = stringPreferencesKey("byok_opencode_key")
        val BYOK_OPENCODE_MODEL = stringPreferencesKey("byok_opencode_model")
        val BYOK_LAST_VALIDATED = stringPreferencesKey("byok_last_validated")

        val HOME_LAYOUT_MODE = stringPreferencesKey("home_layout_mode")
        val HOME_WALLPAPER_IDX = intPreferencesKey("home_wallpaper_idx")
        val HOME_AUTO_SCROLL = booleanPreferencesKey("home_auto_scroll")
        val HOME_SCROLL_SEC = intPreferencesKey("home_scroll_sec")
        val HOME_MIN_CLOCK = booleanPreferencesKey("home_min_clock")
        val HOME_MIN_WEATHER = booleanPreferencesKey("home_min_weather")
        val HOME_MIN_AI = booleanPreferencesKey("home_min_ai")
        val HOME_MIN_DOCK = booleanPreferencesKey("home_min_dock")
    }

    val themeConfig: Flow<LocalThemeConfig> = context.neoPrefsDataStore.data.map { prefs ->
        val modeName = prefs[Keys.THEME_MODE] ?: NeoThemeMode.OBSIDIAN_DARK.name
        LocalThemeConfig(
            themeMode = NeoThemeMode.entries.firstOrNull { it.name == modeName } ?: NeoThemeMode.OBSIDIAN_DARK,
            dayStartHour = prefs[Keys.DAY_HOUR] ?: 6,
            nightStartHour = prefs[Keys.NIGHT_HOUR] ?: 18,
            onboardingSeen = prefs[Keys.ONBOARDING_SEEN] ?: false
        )
    }

    val clockDesignConfig: Flow<ClockDesignConfig> = context.neoPrefsDataStore.data.map { prefs ->
        ClockDesignConfig(
            layout = ClockLayoutStyle.entries.firstOrNull { it.name == prefs[Keys.CLOCK_LAYOUT] }
                ?: ClockLayoutStyle.DIGITAL_MINIMAL,
            accent = ClockAccentStyle.entries.firstOrNull { it.name == prefs[Keys.CLOCK_ACCENT] }
                ?: ClockAccentStyle.PRIMARY,
            sizeScale = ClockSizeScale.entries.firstOrNull { it.name == prefs[Keys.CLOCK_SIZE] }
                ?: ClockSizeScale.MEDIUM,
            showDayProgress = prefs[Keys.CLOCK_SHOW_PROGRESS] ?: true,
            showDate = prefs[Keys.CLOCK_SHOW_DATE] ?: true
        )
    }

    val smartBridgeConfig: Flow<SmartBridgeConfig> = context.neoPrefsDataStore.data.map { prefs ->
        SmartBridgeConfig(
            bridgeName = prefs[Keys.BRIDGE_NAME] ?: "Home Assistant / LAN",
            baseUrl = prefs[Keys.BRIDGE_URL] ?: "",
            accessToken = prefs[Keys.BRIDGE_TOKEN] ?: ""
        )
    }

    val byokConfig: Flow<ByokProviderConfig> = context.neoPrefsDataStore.data.map { prefs ->
        ByokProviderConfig(
            activeProvider = AiProviderKind.entries.firstOrNull { it.name == prefs[Keys.AI_PROVIDER] }
                ?: AiProviderKind.NEO_CLOUD,
            geminiApiKey = prefs[Keys.BYOK_GEMINI_KEY] ?: "",
            geminiModelId = prefs[Keys.BYOK_GEMINI_MODEL] ?: "gemini-3.5-flash-lite",
            openRouterApiKey = prefs[Keys.BYOK_OPENROUTER_KEY] ?: "",
            openRouterModelId = prefs[Keys.BYOK_OPENROUTER_MODEL] ?: "openrouter/free",
            openRouterFreeOnly = prefs[Keys.BYOK_OPENROUTER_FREE_ONLY] ?: true,
            openCodeBaseUrl = prefs[Keys.BYOK_OPENCODE_URL] ?: "https://opencode.ai/zen/v1",
            openCodeApiKey = prefs[Keys.BYOK_OPENCODE_KEY] ?: "",
            openCodeModelId = prefs[Keys.BYOK_OPENCODE_MODEL] ?: "big-pickle",
            lastValidatedSummary = prefs[Keys.BYOK_LAST_VALIDATED] ?: ""
        )
    }

    val homeLayoutConfig: Flow<HomeLayoutConfig> = context.neoPrefsDataStore.data.map { prefs ->
        HomeLayoutConfig(
            mode = HomeLayoutMode.entries.firstOrNull { it.name == prefs[Keys.HOME_LAYOUT_MODE] }
                ?: HomeLayoutMode.FULL_DASHBOARD,
            selectedWallpaperIndex = (prefs[Keys.HOME_WALLPAPER_IDX] ?: 0).coerceIn(0, 11),
            autoScrollWallpapers = prefs[Keys.HOME_AUTO_SCROLL] ?: true,
            autoScrollIntervalSec = (prefs[Keys.HOME_SCROLL_SEC] ?: 8).coerceIn(4, 30),
            showMinimalClock = prefs[Keys.HOME_MIN_CLOCK] ?: true,
            showMinimalWeather = prefs[Keys.HOME_MIN_WEATHER] ?: true,
            showMinimalAiBar = prefs[Keys.HOME_MIN_AI] ?: true,
            showMinimalDock = prefs[Keys.HOME_MIN_DOCK] ?: true
        )
    }

    suspend fun saveTheme(mode: NeoThemeMode, dayStartHour: Int? = null, nightStartHour: Int? = null) {
        context.neoPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
            if (dayStartHour != null) prefs[Keys.DAY_HOUR] = dayStartHour.coerceIn(0, 23)
            if (nightStartHour != null) prefs[Keys.NIGHT_HOUR] = nightStartHour.coerceIn(0, 23)
        }
    }

    suspend fun saveClockDesign(config: ClockDesignConfig) {
        context.neoPrefsDataStore.edit { prefs ->
            prefs[Keys.CLOCK_LAYOUT] = config.layout.name
            prefs[Keys.CLOCK_ACCENT] = config.accent.name
            prefs[Keys.CLOCK_SIZE] = config.sizeScale.name
            prefs[Keys.CLOCK_SHOW_PROGRESS] = config.showDayProgress
            prefs[Keys.CLOCK_SHOW_DATE] = config.showDate
        }
    }

    suspend fun saveSmartBridge(config: SmartBridgeConfig) {
        context.neoPrefsDataStore.edit { prefs ->
            prefs[Keys.BRIDGE_NAME] = config.bridgeName.trim().ifBlank { "Home Assistant / LAN" }
            prefs[Keys.BRIDGE_URL] = config.baseUrl.trim().trimEnd('/')
            prefs[Keys.BRIDGE_TOKEN] = config.accessToken.trim()
        }
    }

    suspend fun saveByokConfig(config: ByokProviderConfig) {
        context.neoPrefsDataStore.edit { prefs ->
            prefs[Keys.AI_PROVIDER] = config.activeProvider.name
            prefs[Keys.BYOK_GEMINI_KEY] = config.geminiApiKey.trim()
            prefs[Keys.BYOK_GEMINI_MODEL] = config.geminiModelId.trim()
            prefs[Keys.BYOK_OPENROUTER_KEY] = config.openRouterApiKey.trim()
            prefs[Keys.BYOK_OPENROUTER_MODEL] = config.openRouterModelId.trim()
            prefs[Keys.BYOK_OPENROUTER_FREE_ONLY] = config.openRouterFreeOnly
            prefs[Keys.BYOK_OPENCODE_URL] = config.openCodeBaseUrl.trim().trimEnd('/')
            prefs[Keys.BYOK_OPENCODE_KEY] = config.openCodeApiKey.trim()
            prefs[Keys.BYOK_OPENCODE_MODEL] = config.openCodeModelId.trim()
            prefs[Keys.BYOK_LAST_VALIDATED] = config.lastValidatedSummary
        }
    }

    suspend fun saveHomeLayoutConfig(config: HomeLayoutConfig) {
        context.neoPrefsDataStore.edit { prefs ->
            prefs[Keys.HOME_LAYOUT_MODE] = config.mode.name
            prefs[Keys.HOME_WALLPAPER_IDX] = config.selectedWallpaperIndex.coerceIn(0, 11)
            prefs[Keys.HOME_AUTO_SCROLL] = config.autoScrollWallpapers
            prefs[Keys.HOME_SCROLL_SEC] = config.autoScrollIntervalSec.coerceIn(4, 30)
            prefs[Keys.HOME_MIN_CLOCK] = config.showMinimalClock
            prefs[Keys.HOME_MIN_WEATHER] = config.showMinimalWeather
            prefs[Keys.HOME_MIN_AI] = config.showMinimalAiBar
            prefs[Keys.HOME_MIN_DOCK] = config.showMinimalDock
        }
    }

    suspend fun setOnboardingSeen(seen: Boolean) {
        context.neoPrefsDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_SEEN] = seen
        }
    }
}
