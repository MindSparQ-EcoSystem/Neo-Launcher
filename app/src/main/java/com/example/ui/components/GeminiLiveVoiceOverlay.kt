package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.GeminiVoicePersona
import com.example.tools.LiveVoicePhase
import com.example.tools.VoiceInputMode
import com.example.tools.VoiceLocaleOption
import com.example.ui.theme.LocalNeoTokens

private val LIVE_QUICK_VOICE_COMMANDS = listOf(
    "नमस्ते, आजको मौसम कस्तो छ?",
    "वाइफाइ खोल",
    "नमस्ते, कैसे हो?",
    "Open camera and click",
    "Call Mr. Sharma",
    "Set alarm 6:30 AM",
    "Silent mode",
    "Clean cache",
    "Security scan",
    "Zen Focus mode",
    "Turn on flashlight",
    "Play music"
)

@Composable
fun GeminiLiveVoiceOverlay(
    phase: LiveVoicePhase,
    rmsLevel: Float,
    liveTranscript: String,
    latestReply: String,
    lastExecutedAction: String?,
    errorMessage: String?,
    activeProviderLabel: String,
    speakingEngineLabel: String,
    voiceLocale: VoiceLocaleOption,
    voicePersona: GeminiVoicePersona,
    voiceInputMode: VoiceInputMode,
    isNativeRecording: Boolean,
    handsFreeLoop: Boolean,
    onSelectLocale: (VoiceLocaleOption) -> Unit,
    onSelectPersona: (GeminiVoicePersona) -> Unit,
    onToggleInputMode: () -> Unit,
    onToggleHandsFree: () -> Unit,
    onOrbTap: () -> Unit,
    onQuickVoiceCommand: (String) -> Unit,
    onSendToChat: (String) -> Unit = {},
    onCopyFeedback: (String) -> Unit = {},
    onEndSession: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    val clipboard = LocalClipboardManager.current
    var typedCommand by remember { mutableStateOf("") }

    val infiniteTransition = rememberInfiniteTransition(label = "live_orb_pulse")
    val idleBreath by infiniteTransition.animateFloat(
        initialValue = 0.93f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breath"
    )
    val smoothRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = tween(90),
        label = "smooth_rms"
    )

    val orbPrimary = when (phase) {
        LiveVoicePhase.LISTENING -> tokens.primary
        LiveVoicePhase.THINKING -> tokens.secondary
        LiveVoicePhase.SPEAKING -> tokens.success
        LiveVoicePhase.ERROR -> tokens.error
        LiveVoicePhase.IDLE -> tokens.primary
    }

    val statusLabel = when {
        phase == LiveVoicePhase.LISTENING && isNativeRecording ->
            "Listening (${voiceLocale.label}) • Pause or tap orb"
        phase == LiveVoicePhase.LISTENING ->
            "Listening (${voiceLocale.label}) • Speak freely"
        phase == LiveVoicePhase.THINKING ->
            "Understanding your voice…"
        phase == LiveVoicePhase.SPEAKING ->
            "$speakingEngineLabel • Tap orb to interrupt"
        phase == LiveVoicePhase.ERROR ->
            "Mic paused • Tap orb or type below"
        else ->
            "Tap orb to talk in नेपाली, हिन्दी, or English"
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = tokens.primary,
        selectedLabelColor = if (tokens.isDark) tokens.background else Color.White,
        containerColor = tokens.surface,
        labelColor = tokens.textSecondary
    )

    val personaChipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = tokens.success,
        selectedLabelColor = if (tokens.isDark) tokens.background else Color.White,
        containerColor = tokens.surface,
        labelColor = tokens.textSecondary
    )

    Dialog(
        onDismissRequest = onEndSession,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            tokens.background,
                            tokens.surface,
                            tokens.background
                        )
                    )
                )
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Compact Top Header + Multilingual + Human Voice Persona Selector
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = tokens.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "Live Voice OS",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "$speakingEngineLabel • $activeProviderLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onEndSession,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("live_voice_close")
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close Live Voice",
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(VoiceLocaleOption.entries) { loc ->
                            FilterChip(
                                selected = voiceLocale == loc,
                                onClick = { onSelectLocale(loc) },
                                leadingIcon = if (loc == VoiceLocaleOption.AUTO) {
                                    { Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                } else null,
                                label = { Text(loc.label, style = MaterialTheme.typography.labelSmall) },
                                colors = chipColors,
                                modifier = Modifier.testTag("live_locale_${loc.name.lowercase()}")
                            )
                        }
                        item {
                            FilterChip(
                                selected = voiceInputMode == VoiceInputMode.GEMINI_NATIVE_AUDIO,
                                onClick = onToggleInputMode,
                                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                label = { Text(voiceInputMode.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.secondary,
                                    selectedLabelColor = if (tokens.isDark) tokens.background else Color.White,
                                    containerColor = tokens.surface,
                                    labelColor = tokens.textSecondary
                                ),
                                modifier = Modifier.testTag("live_input_mode_toggle")
                            )
                        }
                        item {
                            FilterChip(
                                selected = handsFreeLoop,
                                onClick = onToggleHandsFree,
                                leadingIcon = { Icon(Icons.Rounded.Hearing, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                label = { Text(if (handsFreeLoop) "Hands-Free" else "Tap-to-Talk", style = MaterialTheme.typography.labelSmall) },
                                colors = chipColors
                            )
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(GeminiVoicePersona.entries) { persona ->
                            FilterChip(
                                selected = voicePersona == persona,
                                onClick = { onSelectPersona(persona) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.RecordVoiceOver,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        "${persona.displayName} • ${persona.vibe}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = personaChipColors,
                                modifier = Modifier.testTag("live_voice_persona_${persona.name.lowercase()}")
                            )
                        }
                    }
                }

                // Centerpiece Audio-Reactive Orb + Transcript with Copy & Send-to-Chat
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NeoStatusPill(label = statusLabel, color = orbPrimary)

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(156.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOrbTap)
                            .testTag("live_voice_orb")
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val baseRadius = size.minDimension * 0.27f
                            val energyScale = when (phase) {
                                LiveVoicePhase.LISTENING -> 1f + smoothRms * 0.46f
                                LiveVoicePhase.SPEAKING -> 1f + smoothRms * 0.42f + (idleBreath - 1f) * 0.5f
                                LiveVoicePhase.THINKING -> idleBreath
                                else -> 0.95f
                            }

                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(orbPrimary.copy(alpha = 0.38f), Color.Transparent),
                                    center = center,
                                    radius = baseRadius * 1.85f * energyScale
                                ),
                                radius = baseRadius * 1.85f * energyScale,
                                center = center
                            )

                            drawCircle(
                                color = orbPrimary.copy(alpha = 0.42f),
                                radius = baseRadius * 1.32f * energyScale,
                                center = center,
                                style = Stroke(width = 3.dp.toPx())
                            )

                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.92f), orbPrimary),
                                    center = center,
                                    radius = baseRadius * energyScale
                                ),
                                radius = baseRadius * energyScale,
                                center = center
                            )
                        }

                        Icon(
                            imageVector = when {
                                phase == LiveVoicePhase.LISTENING && isNativeRecording -> Icons.AutoMirrored.Rounded.Send
                                phase == LiveVoicePhase.LISTENING -> Icons.Rounded.Mic
                                phase == LiveVoicePhase.SPEAKING -> Icons.Rounded.GraphicEq
                                phase == LiveVoicePhase.THINKING -> Icons.Rounded.AutoAwesome
                                else -> Icons.Rounded.Mic
                            },
                            contentDescription = "Voice orb control",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    if (!lastExecutedAction.isNullOrBlank()) {
                        NeoCard(
                            style = NeoSurfaceStyle.GLOW_ACCENT,
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = tokens.success,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = lastExecutedAction,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Live Conversation Transcript Panel with Copy + Send-to-Chat on BOTH User Query & AI Response
                    NeoCard(
                        style = NeoSurfaceStyle.INSET,
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (!errorMessage.isNullOrBlank()) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.error,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (liveTranscript.isNotBlank()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "You",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = tokens.secondary
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            LiveMiniActionChip(
                                                label = "Copy",
                                                icon = Icons.Rounded.ContentCopy,
                                                testTag = "live_copy_query",
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(liveTranscript))
                                                    onCopyFeedback("Copied your query")
                                                }
                                            )
                                            LiveMiniActionChip(
                                                label = "Chat",
                                                icon = Icons.AutoMirrored.Rounded.Chat,
                                                testTag = "live_chat_query",
                                                onClick = { onSendToChat(liveTranscript) }
                                            )
                                        }
                                    }
                                    Text(
                                        text = "\"$liveTranscript\"",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = tokens.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                HorizontalDivider(color = tokens.outlineSubtle)
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "NEO AI",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = tokens.primary
                                    )
                                    if (latestReply.isNotBlank()) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            LiveMiniActionChip(
                                                label = "Copy",
                                                icon = Icons.Rounded.ContentCopy,
                                                testTag = "live_copy_reply",
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(latestReply))
                                                    onCopyFeedback("Copied AI response")
                                                }
                                            )
                                            LiveMiniActionChip(
                                                label = "Chat",
                                                icon = Icons.AutoMirrored.Rounded.Chat,
                                                testTag = "live_chat_reply",
                                                onClick = { onSendToChat(latestReply) }
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = latestReply.ifBlank {
                                        "नेपाली, हिन्दी, English वा कुनै पनि भाषामा बोल्नुहोस् — NEO ले मानवीय आवाजमै उत्तर दिन्छ र फोनका हरेक सेटिङ कन्ट्रोल गर्छ।"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textPrimary,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Bottom Multilingual Quick Command Pills + Direct Type Bar + Controls
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LIVE_QUICK_VOICE_COMMANDS) { cmd ->
                            FilterChip(
                                selected = false,
                                onClick = { onQuickVoiceCommand(cmd) },
                                label = { Text(cmd, style = MaterialTheme.typography.labelSmall) },
                                colors = chipColors
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = typedCommand,
                            onValueChange = { typedCommand = it },
                            placeholder = {
                                Text(
                                    "Type in नेपाली, हिन्दी, or English…",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_voice_type_input")
                        )
                        IconButton(
                            enabled = typedCommand.isNotBlank(),
                            onClick = {
                                val cmd = typedCommand.trim()
                                typedCommand = ""
                                onQuickVoiceCommand(cmd)
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (typedCommand.isNotBlank()) tokens.primary else tokens.surface)
                                .testTag("live_voice_type_send")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send voice command",
                                tint = if (tokens.isDark) tokens.background else Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val primaryBtnText = when {
                            isNativeRecording -> "Send Voice Now"
                            phase == LiveVoicePhase.SPEAKING -> "Interrupt & Speak"
                            else -> "Speak Now"
                        }
                        val primaryBtnIcon = when {
                            isNativeRecording -> Icons.AutoMirrored.Rounded.Send
                            phase == LiveVoicePhase.SPEAKING -> Icons.Rounded.Stop
                            else -> Icons.Rounded.Mic
                        }
                        NeoButton(
                            text = primaryBtnText,
                            icon = primaryBtnIcon,
                            primary = true,
                            onClick = onOrbTap,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_voice_listen_btn")
                        )
                        NeoButton(
                            text = "End",
                            icon = Icons.Rounded.CallEnd,
                            primary = false,
                            onClick = onEndSession,
                            modifier = Modifier.testTag("live_voice_end_btn")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveMiniActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = tokens.elevatedSurface,
        border = BorderStroke(1.dp, tokens.outlineSubtle),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tokens.textSecondary,
                modifier = Modifier.size(12.dp)
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary
            )
        }
    }
}
