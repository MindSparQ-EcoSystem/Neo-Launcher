package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.data.local.AiProviderKind
import com.example.data.local.ByokProviderConfig
import com.example.data.model.AiMemory
import com.example.data.model.AiMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

private const val BYOK_TAG = "NeoByokAiClient"

data class RemoteModelOption(
    val id: String,
    val displayName: String,
    val isFree: Boolean,
    val contextLength: Int = 0
)

data class ByokValidationReport(
    val isValid: Boolean,
    val summary: String,
    val latencyMs: Long = 0L,
    val totalModels: Int = 0,
    val freeModels: Int = 0,
    val models: List<RemoteModelOption> = emptyList()
)

class ByokAiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchLiveModels(
        provider: AiProviderKind,
        apiKey: String,
        customBaseUrl: String,
        freeOnly: Boolean
    ): Result<List<RemoteModelOption>> = withContext(Dispatchers.IO) {
        runCatching {
            when (provider) {
                AiProviderKind.NEO_CLOUD -> listOf(
                    RemoteModelOption("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite (Built-in)", true, 1_000_000),
                    RemoteModelOption("gemini-4-hydrogen", "Gemini 4 Hydrogen (Built-in)", true, 1_000_000)
                )

                AiProviderKind.OPENROUTER -> {
                    val reqBuilder = Request.Builder()
                        .url("https://openrouter.ai/api/v1/models")
                        .get()
                    if (apiKey.isNotBlank()) {
                        reqBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
                    }
                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        if (!resp.isSuccessful) throw IllegalStateException("OpenRouter HTTP ${resp.code}")
                        val body = resp.body?.string().orEmpty()
                        val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
                        val parsed = mutableListOf<RemoteModelOption>()
                        for (i in 0 until data.length()) {
                            val obj = data.optJSONObject(i) ?: continue
                            val id = obj.optString("id").trim()
                            if (id.isBlank()) continue
                            val name = obj.optString("name", id).trim()
                            val pricing = obj.optJSONObject("pricing")
                            val promptPrice = pricing?.optString("prompt", "1") ?: "1"
                            val isFree = id.endsWith(":free") || promptPrice == "0" || promptPrice == "0.0"
                            val ctx = obj.optInt("context_length", 0)
                            if (!freeOnly || isFree) {
                                parsed.add(RemoteModelOption(id = id, displayName = name, isFree = isFree, contextLength = ctx))
                            }
                        }
                        val sorted = parsed.sortedWith(compareByDescending<RemoteModelOption> { it.isFree }.thenBy { it.displayName })
                        if (freeOnly) {
                            listOf(RemoteModelOption("openrouter/free", "OpenRouter Auto Free Router", true, 128_000)) + sorted
                        } else sorted
                    }
                }

                AiProviderKind.GEMINI_BYOK -> {
                    if (apiKey.isBlank()) throw IllegalArgumentException("Enter your Google AI Studio Gemini API key first.")
                    val req = Request.Builder()
                        .url("https://generativelanguage.googleapis.com/v1beta/models?key=${apiKey.trim()}")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) throw IllegalStateException("Gemini API HTTP ${resp.code}: Check your API key.")
                        val body = resp.body?.string().orEmpty()
                        val arr = JSONObject(body).optJSONArray("models") ?: JSONArray()
                        val list = mutableListOf<RemoteModelOption>()
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val methods = obj.optJSONArray("supportedGenerationMethods")?.toString().orEmpty()
                            if (!methods.contains("generateContent")) continue
                            val rawName = obj.optString("name").removePrefix("models/")
                            if (!rawName.startsWith("gemini")) continue
                            val display = obj.optString("displayName", rawName)
                            val ctx = obj.optInt("inputTokenLimit", 0)
                            list.add(RemoteModelOption(id = rawName, displayName = display, isFree = true, contextLength = ctx))
                        }
                        list.reversed()
                    }
                }

                AiProviderKind.OPENCODE -> {
                    val base = customBaseUrl.trim().trimEnd('/').ifBlank { "https://opencode.ai/zen/v1" }
                    val reqBuilder = Request.Builder().url("$base/models").get()
                    if (apiKey.isNotBlank()) {
                        reqBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
                    }
                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        if (!resp.isSuccessful) throw IllegalStateException("Endpoint HTTP ${resp.code}")
                        val body = resp.body?.string().orEmpty()
                        val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
                        val list = mutableListOf<RemoteModelOption>()
                        for (i in 0 until data.length()) {
                            val obj = data.optJSONObject(i) ?: continue
                            val id = obj.optString("id").trim()
                            if (id.isBlank()) continue
                            val isFree = id.contains("free", ignoreCase = true) || id.contains("pickle", ignoreCase = true)
                            list.add(RemoteModelOption(id = id, displayName = id, isFree = isFree))
                        }
                        list
                    }
                }
            }
        }.onFailure {
            Log.w(BYOK_TAG, "Model fetch failed for $provider", it)
        }
    }

    /**
     * Open Validation Feature:
     * 1. Verifies API key authentication against provider endpoint
     * 2. Fetches live daily-updated model catalog
     * 3. Executes a lightweight 1-token completion ping and measures real latency (ms)
     */
    suspend fun validateProviderAndModel(config: ByokProviderConfig): ByokValidationReport = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        if (config.activeProvider == AiProviderKind.NEO_CLOUD) {
            return@withContext ByokValidationReport(
                isValid = true,
                summary = "Built-in NEO Cloud (Firebase AI Logic + App Check) active — no API key required.",
                latencyMs = 0L,
                totalModels = 2,
                freeModels = 2
            )
        }

        val key = config.currentApiKey()
        if (key.isBlank() && config.activeProvider != AiProviderKind.OPENCODE) {
            return@withContext ByokValidationReport(
                isValid = false,
                summary = "API key is empty. Paste your ${config.activeProvider.label} key to validate."
            )
        }

        // Step 1: OpenRouter explicit key check endpoint
        var keyMeta = ""
        if (config.activeProvider == AiProviderKind.OPENROUTER) {
            val keyReq = Request.Builder()
                .url("https://openrouter.ai/api/v1/auth/key")
                .header("Authorization", "Bearer $key")
                .get()
                .build()
            val keyCheck = runCatching {
                client.newCall(keyReq).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Invalid OpenRouter key (HTTP ${resp.code})")
                    val obj = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
                    val isFreeTier = obj?.optBoolean("is_free_tier", true) ?: true
                    val label = obj?.optString("label").orEmpty()
                    if (isFreeTier) "Free Tier Key${if (label.isNotBlank()) " ($label)" else ""}" else "Paid Key ($label)"
                }
            }
            if (keyCheck.isFailure) {
                return@withContext ByokValidationReport(
                    isValid = false,
                    summary = keyCheck.exceptionOrNull()?.localizedMessage ?: "OpenRouter key validation failed."
                )
            }
            keyMeta = keyCheck.getOrDefault("")
        }

        // Step 2: Fetch live models
        val modelsResult = fetchLiveModels(
            provider = config.activeProvider,
            apiKey = key,
            customBaseUrl = config.openCodeBaseUrl,
            freeOnly = false
        )
        if (modelsResult.isFailure) {
            return@withContext ByokValidationReport(
                isValid = false,
                summary = modelsResult.exceptionOrNull()?.localizedMessage ?: "Could not reach model catalog."
            )
        }
        val allModels = modelsResult.getOrDefault(emptyList())
        val freeCount = allModels.count { it.isFree }
        val filtered = if (config.activeProvider == AiProviderKind.OPENROUTER && config.openRouterFreeOnly) {
            allModels.filter { it.isFree }
        } else allModels

        // Step 3: Live test completion ping on selected model
        val pingResult = runCatching {
            streamByokChat(
                config = config,
                userPrompt = "Reply with only OK.",
                history = emptyList(),
                memories = emptyList(),
                contextSummary = "",
                attachedImage = null,
                onPartialText = {}
            )
        }
        val elapsed = System.currentTimeMillis() - started

        if (pingResult.isFailure) {
            val err = pingResult.exceptionOrNull()?.localizedMessage ?: "Model ping failed"
            return@withContext ByokValidationReport(
                isValid = false,
                summary = "Key reachable ($freeCount free models), but model '${config.currentModelId()}' failed: $err",
                latencyMs = elapsed,
                totalModels = allModels.size,
                freeModels = freeCount,
                models = filtered
            )
        }

        val summary = buildString {
            append("Valid • ${elapsed}ms")
            if (keyMeta.isNotBlank()) append(" • $keyMeta")
            append(" • ${allModels.size} models ($freeCount free)")
        }

        ByokValidationReport(
            isValid = true,
            summary = summary,
            latencyMs = elapsed,
            totalModels = allModels.size,
            freeModels = freeCount,
            models = filtered
        )
    }

    suspend fun streamByokChat(
        config: ByokProviderConfig,
        userPrompt: String,
        history: List<AiMessage>,
        memories: List<AiMemory>,
        contextSummary: String,
        attachedImage: Bitmap?,
        onPartialText: (String) -> Unit
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val systemText = buildString {
            append("You are NEO, a fast, helpful Android Launcher AI assistant. Reply concisely and support English and Nepali naturally. ")
            if (memories.isNotEmpty()) {
                append("User memories: ")
                append(memories.take(5).joinToString("; ") { "${it.key}=${it.value}" })
                append(". ")
            }
            if (contextSummary.isNotBlank()) {
                append("Device context: $contextSummary")
            }
        }

        when (config.activeProvider) {
            AiProviderKind.GEMINI_BYOK -> {
                val key = config.geminiApiKey.trim()
                if (key.isBlank()) throw IllegalStateException("Enter your Gemini BYOK API key in AI Settings.")
                val modelId = config.currentModelId()
                val contents = JSONArray()
                history.filter { it.role == "USER" || it.role == "MODEL" }.takeLast(6).forEach { msg ->
                    contents.put(
                        JSONObject().apply {
                            put("role", if (msg.role == "USER") "user" else "model")
                            put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
                        }
                    )
                }
                val userParts = JSONArray()
                if (attachedImage != null) {
                    val baos = ByteArrayOutputStream()
                    attachedImage.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                    val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    userParts.put(
                        JSONObject().put(
                            "inlineData",
                            JSONObject().put("mimeType", "image/jpeg").put("data", b64)
                        )
                    )
                }
                userParts.put(JSONObject().put("text", userPrompt))
                contents.put(JSONObject().put("role", "user").put("parts", userParts))

                val payload = JSONObject().apply {
                    put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemText))))
                    put("contents", contents)
                }

                val req = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$modelId:streamGenerateContent?alt=sse&key=$key")
                    .post(payload.toString().toRequestBody(jsonMedia))
                    .build()

                val acc = StringBuilder()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val errBody = resp.body?.string().orEmpty().take(240)
                        throw IllegalStateException("Gemini BYOK HTTP ${resp.code}: $errBody")
                    }
                    val stream = resp.body?.byteStream() ?: throw IllegalStateException("Empty response stream")
                    BufferedReader(InputStreamReader(stream)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            val trimmed = line?.trim().orEmpty()
                            if (!trimmed.startsWith("data:")) continue
                            val dataStr = trimmed.removePrefix("data:").trim()
                            if (dataStr.isBlank() || dataStr == "[DONE]") continue
                            runCatching {
                                val chunkJson = JSONObject(dataStr)
                                val candidates = chunkJson.optJSONArray("candidates")
                                val parts = candidates?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                                val text = parts?.optJSONObject(0)?.optString("text").orEmpty()
                                if (text.isNotEmpty()) {
                                    acc.append(text)
                                    onPartialText(acc.toString())
                                }
                            }
                        }
                    }
                }
                acc.toString().trim() to "$modelId (Gemini BYOK)"
            }

            AiProviderKind.OPENROUTER, AiProviderKind.OPENCODE -> {
                val isOpenRouter = config.activeProvider == AiProviderKind.OPENROUTER
                val key = config.currentApiKey()
                if (isOpenRouter && key.isBlank()) {
                    throw IllegalStateException("Enter your OpenRouter API key in AI Settings.")
                }
                val modelId = config.currentModelId()
                val endpoint = if (isOpenRouter) {
                    "https://openrouter.ai/api/v1/chat/completions"
                } else {
                    "${config.openCodeBaseUrl.trim().trimEnd('/').ifBlank { "https://opencode.ai/zen/v1" }}/chat/completions"
                }

                val messagesArr = JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", systemText))
                    history.filter { it.role == "USER" || it.role == "MODEL" }.takeLast(6).forEach { msg ->
                        put(JSONObject().put("role", if (msg.role == "USER") "user" else "assistant").put("content", msg.content))
                    }
                    if (attachedImage != null) {
                        val baos = ByteArrayOutputStream()
                        attachedImage.compress(Bitmap.CompressFormat.JPEG, 80, baos)
                        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                        val contentParts = JSONArray().apply {
                            put(JSONObject().put("type", "text").put("text", userPrompt))
                            put(
                                JSONObject().put("type", "image_url")
                                    .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64"))
                            )
                        }
                        put(JSONObject().put("role", "user").put("content", contentParts))
                    } else {
                        put(JSONObject().put("role", "user").put("content", userPrompt))
                    }
                }

                val payload = JSONObject().apply {
                    put("model", modelId)
                    put("messages", messagesArr)
                    put("stream", true)
                }

                val reqBuilder = Request.Builder()
                    .url(endpoint)
                    .post(payload.toString().toRequestBody(jsonMedia))
                if (key.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer $key")
                }
                if (isOpenRouter) {
                    reqBuilder.header("HTTP-Referer", "https://neolauncher.app")
                    reqBuilder.header("X-Title", "NEO Launcher")
                }

                val acc = StringBuilder()
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val errBody = resp.body?.string().orEmpty().take(240)
                        throw IllegalStateException("${config.activeProvider.label} HTTP ${resp.code}: $errBody")
                    }
                    val stream = resp.body?.byteStream() ?: throw IllegalStateException("Empty stream")
                    BufferedReader(InputStreamReader(stream)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            val trimmed = line?.trim().orEmpty()
                            if (!trimmed.startsWith("data:")) continue
                            val dataStr = trimmed.removePrefix("data:").trim()
                            if (dataStr == "[DONE]" || dataStr.isBlank()) continue
                            runCatching {
                                val json = JSONObject(dataStr)
                                val delta = json.optJSONArray("choices")
                                    ?.optJSONObject(0)
                                    ?.optJSONObject("delta")
                                    ?.optString("content")
                                    .orEmpty()
                                if (delta.isNotEmpty()) {
                                    acc.append(delta)
                                    onPartialText(acc.toString())
                                }
                            }
                        }
                    }
                }
                val tag = if (isOpenRouter) "$modelId (OpenRouter)" else "$modelId (OpenCode)"
                acc.toString().trim() to tag
            }

            AiProviderKind.NEO_CLOUD -> throw IllegalStateException("Use NeoIntelligenceEngine for NEO Cloud")
        }
    }
}
