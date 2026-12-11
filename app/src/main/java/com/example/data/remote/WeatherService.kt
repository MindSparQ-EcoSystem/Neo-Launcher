package com.example.data.remote

import android.content.Context
import android.location.Geocoder
import android.util.Log
import com.example.data.local.CachedWeatherEntity
import com.example.data.local.NeoLocalDao
import com.example.data.model.WeatherForecastDay
import com.example.data.model.WeatherHourlyPoint
import com.example.data.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val WEATHER_TAG = "WeatherRepo"

class WeatherRepository(private val localDao: NeoLocalDao) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun fetchWeatherForCity(cityQuery: String): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        try {
            val rawClean = cityQuery.trim().ifBlank { "Kathmandu" }
            val primaryEncoded = URLEncoder.encode(rawClean, "UTF-8")
            var results = getJson("https://geocoding-api.open-meteo.com/v1/search?name=$primaryEncoded&count=1&language=en&format=json")
                .optJSONArray("results")
            if ((results == null || results.length() == 0) && rawClean.contains(",")) {
                val cityOnly = rawClean.substringBefore(",").trim()
                val fallbackEncoded = URLEncoder.encode(cityOnly, "UTF-8")
                results = getJson("https://geocoding-api.open-meteo.com/v1/search?name=$fallbackEncoded&count=1&language=en&format=json")
                    .optJSONArray("results")
            }
            if (results == null || results.length() == 0) {
                return@withContext Result.failure(IllegalArgumentException("City \"$rawClean\" not found."))
            }
            val first = results.getJSONObject(0)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val resolvedName = buildString {
                append(first.optString("name", cityQuery))
                val country = first.optString("country_code", "")
                if (country.isNotBlank()) append(", $country")
            }
            fetchWeatherForCoordinates(lat, lon, resolvedName)
        } catch (e: Exception) {
            Log.w(WEATHER_TAG, "Weather city fetch failed", e)
            Result.failure(e)
        }
    }

    /**
     * Resolves a human-friendly place name from real GPS coordinates using Android Geocoder
     * (falling back to OpenStreetMap Nominatim reverse lookup if Geocoder is unavailable).
     */
    suspend fun resolvePlaceName(context: Context, latitude: Double, longitude: Double): String = withContext(Dispatchers.IO) {
        runCatching {
            @Suppress("DEPRECATION")
            val addresses = Geocoder(context, Locale.getDefault()).getFromLocation(latitude, longitude, 1)
            val addr = addresses?.firstOrNull()
            if (addr != null) {
                val locality = addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: addr.featureName
                val cc = addr.countryCode
                if (!locality.isNullOrBlank()) {
                    return@withContext if (!cc.isNullOrBlank()) "$locality, $cc" else locality
                }
            }
        }
        runCatching {
            val req = Request.Builder()
                .url("https://nominatim.openstreetmap.org/reverse?format=json&lat=$latitude&lon=$longitude&zoom=12")
                .header("User-Agent", "NEOLauncherAndroid/1.0")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    val a = obj.optJSONObject("address")
                    val city = a?.optString("city")?.ifBlank { null }
                        ?: a?.optString("town")?.ifBlank { null }
                        ?: a?.optString("village")?.ifBlank { null }
                        ?: a?.optString("county")?.ifBlank { null }
                        ?: a?.optString("state")?.ifBlank { null }
                    val cc = a?.optString("country_code")?.uppercase()
                    if (!city.isNullOrBlank()) {
                        return@withContext if (!cc.isNullOrBlank()) "$city, $cc" else city
                    }
                }
            }
        }
        String.format(Locale.US, "%.2f°, %.2f°", latitude, longitude)
    }

    suspend fun fetchWeatherForCoordinates(
        latitude: Double,
        longitude: Double,
        cityLabel: String = "Current Location"
    ): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        try {
            // Fetch live current + 24h hourly + 16-day extended daily forecast (for Daily, Weekly & Monthly Outlook!)
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$latitude&longitude=$longitude" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                "&hourly=temperature_2m,weather_code,precipitation_probability" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max,uv_index_max" +
                "&timezone=auto&forecast_days=16"
            val json = getJson(url)
            val current = json.getJSONObject("current")
            val daily = json.getJSONObject("daily")
            val hourlyJson = json.optJSONObject("hourly")

            val tempC = current.optDouble("temperature_2m", 22.0)
            val feelsC = current.optDouble("apparent_temperature", tempC)
            val humidity = current.optInt("relative_humidity_2m", 50)
            val wind = current.optDouble("wind_speed_10m", 5.0)
            val code = current.optInt("weather_code", 0)

            val sunriseRaw = daily.optJSONArray("sunrise")?.optString(0).orEmpty()
            val sunsetRaw = daily.optJSONArray("sunset")?.optString(0).orEmpty()
            val sunrise = sunriseRaw.substringAfter("T", "06:15").take(5)
            val sunset = sunsetRaw.substringAfter("T", "18:10").take(5)
            val uvMax = daily.optJSONArray("uv_index_max")?.optDouble(0, 0.0) ?: 0.0

            // Parse 24-hour hourly outlook
            val hourlyList = mutableListOf<WeatherHourlyPoint>()
            if (hourlyJson != null) {
                val hTimes = hourlyJson.optJSONArray("time")
                val hTemps = hourlyJson.optJSONArray("temperature_2m")
                val hCodes = hourlyJson.optJSONArray("weather_code")
                val hRain = hourlyJson.optJSONArray("precipitation_probability")
                if (hTimes != null && hTemps != null && hCodes != null) {
                    val count = minOf(hTimes.length(), 24)
                    for (i in 0 until count) {
                        val rawTime = hTimes.optString(i)
                        val hh = rawTime.substringAfter("T", rawTime).take(5)
                        hourlyList.add(
                            WeatherHourlyPoint(
                                timeLabel = hh,
                                temperatureC = hTemps.optDouble(i, tempC),
                                weatherCode = hCodes.optInt(i, code),
                                rainChancePercent = hRain?.optInt(i, 0) ?: 0
                            )
                        )
                    }
                }
            }

            // Parse 16-day daily forecast (Daily / Weekly / Extended Monthly Outlook)
            val dates = daily.optJSONArray("time")
            val codes = daily.optJSONArray("weather_code")
            val maxArr = daily.optJSONArray("temperature_2m_max")
            val minArr = daily.optJSONArray("temperature_2m_min")
            val rainArr = daily.optJSONArray("precipitation_probability_max")

            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val dayFmt = SimpleDateFormat("EEE", Locale.US)
            val dateFmt = SimpleDateFormat("MMM d", Locale.US)
            val forecastList = mutableListOf<WeatherForecastDay>()
            if (dates != null && codes != null && maxArr != null && minArr != null) {
                for (i in 0 until minOf(dates.length(), 16)) {
                    val dStr = dates.optString(i)
                    val parsed = runCatching { inFmt.parse(dStr) }.getOrNull()
                    val label = if (i == 0) "Today" else if (i == 1) "Tmrw" else parsed?.let { dayFmt.format(it) } ?: dStr
                    val dateLabel = parsed?.let { dateFmt.format(it) } ?: dStr
                    val c = codes.optInt(i, 0)
                    forecastList.add(
                        WeatherForecastDay(
                            dayLabel = label,
                            dateLabel = dateLabel,
                            condition = wmoCodeToLabel(c),
                            weatherCode = c,
                            maxTempC = maxArr.optDouble(i, tempC),
                            minTempC = minArr.optDouble(i, tempC - 5),
                            rainChancePercent = rainArr?.optInt(i, 0) ?: 0
                        )
                    )
                }
            }

            val now = System.currentTimeMillis()
            val snapshot = WeatherSnapshot(
                cityName = cityLabel,
                temperatureC = tempC,
                feelsLikeC = feelsC,
                humidityPercent = humidity,
                windKmh = wind,
                weatherCode = code,
                conditionLabel = wmoCodeToLabel(code),
                sunrise = sunrise,
                sunset = sunset,
                updatedAtMillis = now,
                isStale = false,
                latitude = latitude,
                longitude = longitude,
                uvIndexMax = uvMax,
                hourly = hourlyList,
                forecast = forecastList
            )

            localDao.saveWeather(
                CachedWeatherEntity(
                    id = 1,
                    cityName = snapshot.cityName,
                    temperatureC = snapshot.temperatureC,
                    feelsLikeC = snapshot.feelsLikeC,
                    humidityPercent = snapshot.humidityPercent,
                    windKmh = snapshot.windKmh,
                    weatherCode = snapshot.weatherCode,
                    conditionLabel = snapshot.conditionLabel,
                    sunrise = snapshot.sunrise,
                    sunset = snapshot.sunset,
                    updatedAtMillis = snapshot.updatedAtMillis
                )
            )
            Result.success(snapshot)
        } catch (e: Exception) {
            Log.w(WEATHER_TAG, "Weather coordinates fetch failed", e)
            Result.failure(e)
        }
    }

    private fun getJson(url: String): JSONObject {
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Weather API HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            return JSONObject(body)
        }
    }

    companion object {
        fun wmoCodeToLabel(code: Int): String = when (code) {
            0 -> "Clear Sky"
            1 -> "Mostly Clear"
            2 -> "Partly Cloudy"
            3 -> "Overcast"
            45, 48 -> "Foggy"
            51, 53, 55 -> "Drizzle"
            61, 63, 65 -> "Rain"
            71, 73, 75 -> "Snow"
            80, 81, 82 -> "Showers"
            95, 96, 99 -> "Thunderstorm"
            else -> "Fair"
        }
    }
}
