package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.NeoAiMode
import com.example.data.local.AiProviderKind
import com.example.data.model.AiMemory
import com.example.data.model.AiMessage
import com.example.ui.components.ByokAiStudioDialog
import com.example.ui.components.NeoButton
import com.example.ui.components.NeoCard
import com.example.ui.components.NeoStatusPill
import com.example.ui.components.NeoSurfaceStyle
import com.example.ui.theme.LocalNeoTokens
import com.example.viewmodel.AiStreamState
import com.example.viewmodel.NeoLauncherViewModel

@Composable
fun AiAssistantScreen(
    viewModel: NeoLauncherViewModel,
    onSpeakWithHumanVoice: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val messages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val memories by viewModel.aiMemories.collectAsStateWithLifecycle()
    val aiMode by viewModel.aiMode.collectAsStateWithLifecycle()
    val streamState by viewModel.aiStreamState.collectAsStateWithLifecycle()
    val byokConfig by viewModel.byokConfig.collectAsStateWithLifecycle()
    val remoteModels by viewModel.remoteModels.collectAsStateWithLifecycle()
    val byokLoadingModels by viewModel.byokLoadingModels.collectAsStateWithLifecycle()
    val byokValidationState by viewModel.byokValidationState.collectAsStateWithLifecycle()
    val unicodeConverting by viewModel.unicodeConverting.collectAsStateWithLifecycle()
    val pendingDraft by viewModel.pendingChatDraft.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var pendingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var autoSpeakEnabled by remember { mutableStateOf(false) }
    var showMemoryDialog by remember { mutableStateOf(false) }
    var showByokDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    LaunchedEffect(pendingDraft) {
        if (!pendingDraft.isNullOrBlank()) {
            val draft = viewModel.consumeChatDraft()
            if (!draft.isNullOrBlank()) {
                inputText = if (inputText.isBlank()) draft else "$inputText $draft"
            }
        }
    }

    fun speakOut(text: String) {
        if (text.isNotBlank()) {
            onSpeakWithHumanVoice(text)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingBitmap = decodeScaledBitmap(context, uri)
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                inputText = spoken
            }
        }
    }

    fun launchSpeechRecognizer() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in Nepali, Hindi, or English")
        }
        runCatching { speechLauncher.launch(intent) }
            .onFailure { viewModel.showMessage("Voice recognition is not available on this device.") }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshDeviceState()
        if (granted) launchSpeechRecognizer()
        else viewModel.showMessage("Microphone permission needed for voice input.")
    }

    LaunchedEffect(messages.size, streamState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val activeProviderSummary = if (byokConfig.activeProvider == AiProviderKind.NEO_CLOUD) {
        aiMode.label
    } else {
        "${byokConfig.activeProvider.label} • ${byokConfig.currentModelId().take(18)}"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 12.dp)
    ) {
        Spacer(Modifier.height(6.dp))

        // Clean, Minimal Single-Row Header with Compact Tight Action Icons
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(tokens.primary.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = tokens.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NEO AI",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = activeProviderSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Tight, clean minimal action icons
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactHeaderActionIcon(
                    icon = Icons.Rounded.GraphicEq,
                    contentDescription = "Live Voice OS",
                    tint = tokens.primary,
                    highlighted = true,
                    testTag = "ai_live_voice_btn",
                    onClick = { viewModel.openLiveVoice() }
                )
                CompactHeaderActionIcon(
                    icon = Icons.Rounded.Key,
                    contentDescription = "BYOK Models",
                    tint = if (byokConfig.activeProvider != AiProviderKind.NEO_CLOUD) tokens.success else tokens.textSecondary,
                    testTag = "ai_byok_button",
                    onClick = { showByokDialog = true }
                )
                CompactHeaderActionIcon(
                    icon = if (autoSpeakEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = "Toggle spoken replies",
                    tint = if (autoSpeakEnabled) tokens.primary else tokens.textSecondary,
                    testTag = "ai_tts_toggle",
                    onClick = { autoSpeakEnabled = !autoSpeakEnabled }
                )
                CompactHeaderActionIcon(
                    icon = Icons.Rounded.Psychology,
                    contentDescription = "NEO Memories",
                    tint = tokens.secondary,
                    testTag = "ai_memories_button",
                    onClick = { showMemoryDialog = true }
                )
                CompactHeaderActionIcon(
                    icon = Icons.Rounded.DeleteSweep,
                    contentDescription = "Clear conversation",
                    tint = tokens.textSecondary,
                    testTag = "ai_clear_chat",
                    onClick = { viewModel.clearAiConversation() }
                )
            }
        }

        // Ultra-slim Mode Switcher Row (28dp height pills)
        if (byokConfig.activeProvider == AiProviderKind.NEO_CLOUD) {
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(NeoAiMode.entries) { mode ->
                    val selected = mode == aiMode
                    Surface(
                        onClick = { viewModel.setAiMode(mode) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) tokens.primary else tokens.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) tokens.primary else tokens.outlineSubtle
                        ),
                        modifier = Modifier.testTag("ai_mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) {
                                if (tokens.isDark) tokens.background else Color.White
                            } else {
                                tokens.textSecondary
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Messages Thread (Full Space)
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 6.dp)
        ) {
            if (messages.isEmpty() && streamState is AiStreamState.Idle) {
                item {
                    EmptyAiWelcomeCard(
                        onPickPrompt = { suggestion ->
                            viewModel.sendAiPrompt(
                                prompt = suggestion,
                                onSpeakReply = if (autoSpeakEnabled) ::speakOut else null
                            )
                        }
                    )
                }
            }

            items(messages, key = { it.id.ifBlank { it.hashCode().toString() } }) { msg ->
                AiMessageBubble(
                    message = msg,
                    onSpeak = { speakOut(msg.content) },
                    onCopy = {
                        clipboard.setText(AnnotatedString(msg.content))
                        viewModel.showMessage("Copied to clipboard")
                    }
                )
            }

            when (val st = streamState) {
                is AiStreamState.Loading -> {
                    item {
                        NeoCard(
                            style = NeoSurfaceStyle.GLOW_ACCENT,
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = tokens.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Thinking (${aiMode.label})...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                }
                is AiStreamState.Streaming -> {
                    item {
                        NeoCard(
                            style = NeoSurfaceStyle.GLOW_ACCENT,
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Column {
                                NeoStatusPill(label = "Streaming", color = tokens.secondary)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = st.partialText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textPrimary
                                )
                            }
                        }
                    }
                }
                is AiStreamState.Error -> {
                    item {
                        NeoCard(
                            style = NeoSurfaceStyle.INSET,
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Text(
                                text = st.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.error
                            )
                        }
                    }
                }
                AiStreamState.Idle -> Unit
            }
        }

        // Attached photo preview
        if (pendingBitmap != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.surface)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Image(
                    bitmap = pendingBitmap!!.asImageBitmap(),
                    contentDescription = "Selected image preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Photo attached for Vision",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { pendingBitmap = null },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Remove photo",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Clean, Minimal, Flush Standard Chat Composer (Zero Black Gap Above Keyboard!)
        val isBusy = streamState is AiStreamState.Loading || streamState is AiStreamState.Streaming
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = tokens.surface,
            border = BorderStroke(1.dp, tokens.outlineSubtle),
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                // Compact Photo Attach
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("ai_pick_photo")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = "Attach photo",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                // Compact Mic Dictate
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) launchSpeechRecognizer()
                            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                        .testTag("ai_voice_input")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Voice input",
                        tint = tokens.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                // Nepali Unicode AI Converter Pill Button ("अ")
                Surface(
                    onClick = {
                        viewModel.convertTextToNepaliUnicode(inputText) { converted ->
                            inputText = converted
                        }
                    },
                    enabled = !unicodeConverting && inputText.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    color = if (inputText.isNotBlank()) tokens.secondary.copy(alpha = 0.16f) else Color.Transparent,
                    border = BorderStroke(
                        1.dp,
                        if (inputText.isNotBlank()) tokens.secondary.copy(alpha = 0.5f) else tokens.outlineSubtle
                    ),
                    modifier = Modifier
                        .height(30.dp)
                        .testTag("ai_nepali_unicode_btn")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 7.dp)
                    ) {
                        if (unicodeConverting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 1.8.dp,
                                color = tokens.secondary
                            )
                        } else {
                            Text(
                                text = "अ",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                ),
                                color = if (inputText.isNotBlank()) tokens.secondary else tokens.textSecondary
                            )
                        }
                    }
                }

                Spacer(Modifier.width(6.dp))

                // Clean Minimal Borderless Input Field
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 6.dp)
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = "Message NEO (tap अ for नेपाली)…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                        cursorBrush = SolidColor(tokens.primary),
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_prompt_input")
                    )
                }

                Spacer(Modifier.width(4.dp))

                // Crisp Compact Circular Send Button
                val canSend = !isBusy && (inputText.isNotBlank() || pendingBitmap != null)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (canSend) tokens.primary else tokens.elevatedSurface)
                        .clickable(enabled = canSend) {
                            val prompt = inputText
                            val bmp = pendingBitmap
                            inputText = ""
                            pendingBitmap = null
                            viewModel.sendAiPrompt(
                                prompt = prompt,
                                attachedImage = bmp,
                                onSpeakReply = if (autoSpeakEnabled) ::speakOut else null
                            )
                        }
                        .testTag("ai_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send prompt",
                        tint = if (canSend) {
                            if (tokens.isDark) tokens.background else Color.White
                        } else {
                            tokens.textSecondary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    if (showMemoryDialog) {
        AiMemoryDialog(
            memories = memories,
            onAdd = { k, v -> viewModel.addAiMemory(k, v) },
            onDelete = { viewModel.deleteAiMemory(it) },
            onDismiss = { showMemoryDialog = false }
        )
    }

    if (showByokDialog) {
        ByokAiStudioDialog(
            currentConfig = byokConfig,
            remoteModels = remoteModels,
            isLoadingModels = byokLoadingModels,
            validationState = byokValidationState,
            onRefreshModels = { viewModel.refreshByokModels(it) },
            onValidate = { viewModel.validateByokProvider(it) },
            onClearValidation = { viewModel.clearByokValidation() },
            onSave = { viewModel.saveByokConfig(it) },
            onDismiss = { showByokDialog = false }
        )
    }
}

@Composable
private fun CompactHeaderActionIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    highlighted: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (highlighted) tokens.primary.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun EmptyAiWelcomeCard(onPickPrompt: (String) -> Unit) {
    val tokens = LocalNeoTokens.current
    val suggestions = listOf(
        "नमस्ते! आजको मेरो दिन कसरी उत्पादक बनाऊँ?",
        "Open camera and click",
        "Call Mr. Sharma",
        "Log 250 ml water and motivate me",
        "Start a 15 minute timer"
    )
    NeoCard(
        style = NeoSurfaceStyle.GLOW_ACCENT,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = tokens.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Ready to assist",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Chat in Nepali, Hindi, or English, tap अ to convert Roman Nepali to Unicode, attach a photo, or run device commands.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
            Spacer(Modifier.height(10.dp))
            suggestions.forEach { suggestion ->
                Surface(
                    onClick = { onPickPrompt(suggestion) },
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.elevatedSurface,
                    border = BorderStroke(1.dp, tokens.outlineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                ) {
                    Text(
                        text = suggestion,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiMessageBubble(
    message: AiMessage,
    onSpeak: () -> Unit,
    onCopy: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    val isUser = message.role == "USER"
    val isTool = message.role == "TOOL"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = when {
                isTool -> tokens.success.copy(alpha = 0.12f)
                isUser -> tokens.primary.copy(alpha = if (tokens.isDark) 0.24f else 0.14f)
                else -> tokens.surface
            },
            border = BorderStroke(
                1.dp,
                when {
                    isTool -> tokens.success.copy(alpha = 0.35f)
                    isUser -> tokens.primary.copy(alpha = 0.35f)
                    else -> tokens.outlineSubtle
                }
            ),
            modifier = Modifier.fillMaxWidth(if (isUser) 0.84f else 0.94f)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isTool) {
                            Icon(
                                Icons.Rounded.Build,
                                contentDescription = null,
                                tint = tokens.success,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = when {
                                isUser -> "You"
                                isTool -> "Action"
                                else -> message.modelTag.ifBlank { "NEO AI" }
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = when {
                                isTool -> tokens.success
                                isUser -> tokens.primary
                                else -> tokens.secondary
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onCopy)
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "Copy message",
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (!isUser && !isTool) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onSpeak)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Read reply aloud",
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textPrimary
                )
            }
        }
    }
}

@Composable
private fun AiMemoryDialog(
    memories: List<AiMemory>,
    onAdd: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    var keyText by remember { mutableStateOf("") }
    var valueText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        titleContentColor = tokens.textPrimary,
        textContentColor = tokens.textPrimary,
        title = { Text("NEO Memory Center") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Only explicitly approved preferences are saved here and persist even if you clear chat history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                OutlinedTextField(
                    value = keyText,
                    onValueChange = { keyText = it },
                    label = { Text("Label (e.g. City, Style)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = { Text("Memory value") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                NeoButton(
                    text = "Save Memory",
                    onClick = {
                        if (valueText.isNotBlank()) {
                            onAdd(keyText.ifBlank { "preference" }, valueText)
                            keyText = ""
                            valueText = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                if (memories.isEmpty()) {
                    Text("No saved memories yet.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                } else {
                    memories.take(6).forEach { mem ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mem.key, style = MaterialTheme.typography.labelMedium, color = tokens.primary)
                                Text(mem.value, style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                            }
                            IconButton(onClick = { onDelete(mem.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete memory", tint = tokens.error)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

private fun decodeScaledBitmap(context: android.content.Context, uri: Uri, maxDim: Int = 1024): Bitmap? {
    return runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > maxDim || boundsOpts.outHeight / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    }.getOrNull()
}
