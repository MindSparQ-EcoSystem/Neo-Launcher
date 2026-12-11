package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.RemoteModelOption
import com.example.data.local.AiProviderKind
import com.example.data.local.ByokProviderConfig
import com.example.ui.theme.LocalNeoTokens
import com.example.viewmodel.ByokValidationState

@Composable
fun ByokAiStudioDialog(
    currentConfig: ByokProviderConfig,
    remoteModels: List<RemoteModelOption>,
    isLoadingModels: Boolean,
    validationState: ByokValidationState,
    onRefreshModels: (ByokProviderConfig) -> Unit,
    onValidate: (ByokProviderConfig) -> Unit,
    onClearValidation: () -> Unit,
    onSave: (ByokProviderConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    var draft by remember(currentConfig) { mutableStateOf(currentConfig) }
    var showKey by remember { mutableStateOf(false) }
    var modelSearch by remember { mutableStateOf("") }

    LaunchedEffect(draft.activeProvider, draft.openRouterFreeOnly) {
        onClearValidation()
        if (draft.activeProvider == AiProviderKind.OPENROUTER || draft.activeProvider == AiProviderKind.NEO_CLOUD) {
            onRefreshModels(draft)
        }
    }

    val filteredModels = remember(remoteModels, modelSearch, draft.openRouterFreeOnly, draft.activeProvider) {
        remoteModels.filter { m ->
            val matchesFree = !(draft.activeProvider == AiProviderKind.OPENROUTER && draft.openRouterFreeOnly) || m.isFree
            val matchesSearch = modelSearch.isBlank() ||
                m.displayName.contains(modelSearch, ignoreCase = true) ||
                m.id.contains(modelSearch, ignoreCase = true)
            matchesFree && matchesSearch
        }.take(60)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        NeoCard(
            style = NeoSurfaceStyle.RAISED,
            cornerRadius = 26.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 700.dp)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = tokens.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "BYOK & Live AI Studio",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "Multi-user • Keys stay private on this device",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close BYOK Studio", tint = tokens.textSecondary)
                    }
                }

                // Provider Selector
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AiProviderKind.entries) { provider ->
                        FilterChip(
                            selected = draft.activeProvider == provider,
                            onClick = { draft = draft.copy(activeProvider = provider) },
                            label = { Text(provider.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.primary,
                                selectedLabelColor = if (tokens.isDark) tokens.background else MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("byok_provider_${provider.name.lowercase()}")
                        )
                    }
                }

                // Provider Details & Key Inputs
                when (draft.activeProvider) {
                    AiProviderKind.NEO_CLOUD -> {
                        NeoCard(style = NeoSurfaceStyle.GLOW_ACCENT, cornerRadius = 16.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Built-in NEO Cloud (Firebase AI Logic)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Ready out-of-the-box with Google Sign-In & App Check. Uses Gemini 3.5 Flash-Lite for instant replies and Gemini 4 Hydrogen for deep reasoning & web search — no personal API key required.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }

                    AiProviderKind.GEMINI_BYOK -> {
                        OutlinedTextField(
                            value = draft.geminiApiKey,
                            onValueChange = { draft = draft.copy(geminiApiKey = it) },
                            label = { Text("Your Google AI Studio Gemini API Key") },
                            placeholder = { Text("AIza...") },
                            singleLine = true,
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("byok_gemini_key_input")
                        )
                        OutlinedTextField(
                            value = draft.geminiModelId,
                            onValueChange = { draft = draft.copy(geminiModelId = it) },
                            label = { Text("Selected Gemini Model ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    AiProviderKind.OPENROUTER -> {
                        OutlinedTextField(
                            value = draft.openRouterApiKey,
                            onValueChange = { draft = draft.copy(openRouterApiKey = it) },
                            label = { Text("Your OpenRouter API Key") },
                            placeholder = { Text("sk-or-v1-...") },
                            singleLine = true,
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("byok_openrouter_key_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Daily Free Models Only",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Shows openrouter/free & daily :free catalog",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary
                                )
                            }
                            NeoSwitch(
                                checked = draft.openRouterFreeOnly,
                                onCheckedChange = { draft = draft.copy(openRouterFreeOnly = it) }
                            )
                        }
                        OutlinedTextField(
                            value = draft.openRouterModelId,
                            onValueChange = { draft = draft.copy(openRouterModelId = it) },
                            label = { Text("Selected OpenRouter Model ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    AiProviderKind.OPENCODE -> {
                        OutlinedTextField(
                            value = draft.openCodeBaseUrl,
                            onValueChange = { draft = draft.copy(openCodeBaseUrl = it) },
                            label = { Text("OpenCode / OpenAI-Compatible Base URL") },
                            placeholder = { Text("https://opencode.ai/zen/v1") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.openCodeApiKey,
                            onValueChange = { draft = draft.copy(openCodeApiKey = it) },
                            label = { Text("API Key (optional for public/free endpoints)") },
                            singleLine = true,
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("byok_opencode_key_input")
                        )
                        OutlinedTextField(
                            value = draft.openCodeModelId,
                            onValueChange = { draft = draft.copy(openCodeModelId = it) },
                            label = { Text("Selected Model ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Live Model Refresh & Open Validation Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeoButton(
                        text = if (isLoadingModels) "Loading..." else "Live Models",
                        icon = Icons.Rounded.Refresh,
                        primary = false,
                        enabled = !isLoadingModels,
                        onClick = { onRefreshModels(draft) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("byok_refresh_models_btn")
                    )
                    NeoButton(
                        text = if (validationState is ByokValidationState.Validating) "Testing..." else "Validate Key",
                        icon = Icons.Rounded.VerifiedUser,
                        primary = true,
                        enabled = validationState !is ByokValidationState.Validating,
                        onClick = { onValidate(draft) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("byok_validate_btn")
                    )
                }

                // Open Validation Result Banner
                when (validationState) {
                    is ByokValidationState.Validating -> {
                        NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 14.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = tokens.primary
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Running Open Validation: checking key auth, live model catalog & response latency...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }

                    is ByokValidationState.Result -> {
                        val rep = validationState.report
                        NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 14.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (rep.isValid) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (rep.isValid) tokens.success else tokens.error
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (rep.isValid) "Open Validation Passed" else "Validation Failed",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (rep.isValid) tokens.success else tokens.error
                                    )
                                    Text(
                                        text = rep.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    ByokValidationState.Idle -> Unit
                }

                // Live Daily-Updated Model Catalog Picker
                if (draft.activeProvider != AiProviderKind.NEO_CLOUD && remoteModels.isNotEmpty()) {
                    OutlinedTextField(
                        value = modelSearch,
                        onValueChange = { modelSearch = it },
                        placeholder = { Text("Filter ${remoteModels.size} live models...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(tokens.surface.copy(alpha = 0.7f))
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredModels, key = { it.id }) { model ->
                            val isSelected = draft.currentModelId() == model.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) tokens.primary.copy(alpha = 0.18f) else tokens.background.copy(alpha = 0.45f))
                                    .clickable {
                                        draft = when (draft.activeProvider) {
                                            AiProviderKind.GEMINI_BYOK -> draft.copy(geminiModelId = model.id)
                                            AiProviderKind.OPENROUTER -> draft.copy(openRouterModelId = model.id)
                                            AiProviderKind.OPENCODE -> draft.copy(openCodeModelId = model.id)
                                            AiProviderKind.NEO_CLOUD -> draft
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = model.displayName,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = model.id,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (model.isFree) {
                                    NeoStatusPill(label = "FREE", color = tokens.success)
                                }
                            }
                        }
                    }
                }

                // Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    NeoButton(
                        text = "Save & Use Provider",
                        primary = true,
                        onClick = {
                            onSave(draft)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("byok_save_btn")
                    )
                }
            }
        }
    }
}
