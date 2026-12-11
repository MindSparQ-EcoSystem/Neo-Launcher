package com.example.tools

import android.util.Log
import com.example.data.local.SmartBridgeConfig
import com.example.data.local.SmartDeviceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val SMART_TAG = "NeoSmartBridge"

class SmartHomeBridgeClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun testBridgeConnection(config: SmartBridgeConfig): Result<String> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid http:// or https:// bridge URL."))
        }
        runCatching {
            val builder = Request.Builder()
                .url("${config.baseUrl.trimEnd('/')}/api/")
                .get()
            if (config.accessToken.isNotBlank()) {
                builder.header("Authorization", "Bearer ${config.accessToken}")
            }
            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Bridge responded HTTP ${resp.code}")
                }
                "Connected to ${config.bridgeName} (HTTP ${resp.code})"
            }
        }.onFailure {
            Log.w(SMART_TAG, "Bridge connectivity check failed", it)
        }
    }

    suspend fun dispatchDeviceCommand(
        device: SmartDeviceEntity,
        turnOn: Boolean,
        levelValue: Int,
        bridge: SmartBridgeConfig
    ): Result<String> = withContext(Dispatchers.IO) {
        // 1. Direct LAN Webhook URL (Tasmota / Shelly / ESPHome / WLED / IFTTT)
        val webhook = if (turnOn) device.webhookOnUrl.trim() else device.webhookOffUrl.trim()
        if (webhook.startsWith("http://") || webhook.startsWith("https://")) {
            return@withContext runCatching {
                val req = Request.Builder().url(webhook).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Webhook HTTP ${resp.code}")
                    "LAN Live (HTTP ${resp.code})"
                }
            }
        }

        // 2. Home Assistant REST API
        if (bridge.isConfigured && device.haEntityId.isNotBlank()) {
            return@withContext runCatching {
                val domain = device.haEntityId.substringBefore('.', "homeassistant")
                val service = when {
                    device.deviceType == "AC" && turnOn -> "set_temperature"
                    turnOn -> "turn_on"
                    else -> "turn_off"
                }
                val payload = JSONObject().apply {
                    put("entity_id", device.haEntityId.trim())
                    if (device.deviceType == "LIGHT" && turnOn) {
                        put("brightness_pct", levelValue.coerceIn(1, 100))
                    } else if (device.deviceType == "AC" && turnOn) {
                        put("temperature", levelValue.coerceIn(16, 30))
                    }
                }
                val reqBuilder = Request.Builder()
                    .url("${bridge.baseUrl.trimEnd('/')}/api/services/$domain/$service")
                    .post(payload.toString().toRequestBody(jsonMedia))
                if (bridge.accessToken.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer ${bridge.accessToken}")
                }
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("HA HTTP ${resp.code}")
                    "HA Live (${if (turnOn) "ON" else "OFF"})"
                }
            }
        }

        // 3. No live bridge/webhook attached yet — honest local profile state update
        Result.success("Local Profile (Bind LAN/HA URL for live control)")
    }
}
