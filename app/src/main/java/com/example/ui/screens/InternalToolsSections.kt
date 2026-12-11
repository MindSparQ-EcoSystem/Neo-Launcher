package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.QuickNoteEntity
import com.example.data.local.VoiceRecordingEntity
import com.example.tools.CompassReading
import com.example.ui.components.CompassDialCanvas
import com.example.ui.components.NeoButton
import com.example.ui.components.NeoCard
import com.example.ui.components.NeoSearchBar
import com.example.ui.components.NeoStatusPill
import com.example.ui.components.NeoSurfaceStyle
import com.example.ui.theme.LocalNeoTokens
import com.example.viewmodel.VoiceRecorderUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

@Composable
fun NotesStudioSection(
    notes: List<QuickNoteEntity>,
    onSaveNote: (title: String, body: String, existingId: Long, pinned: Boolean) -> Unit,
    onTogglePin: (QuickNoteEntity) -> Unit,
    onDeleteNote: (Long) -> Unit
) {
    val tokens = LocalNeoTokens.current
    var search by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf(0L) }
    var editingPinned by remember { mutableStateOf(false) }
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }

    val filtered = remember(notes, search) {
        if (search.isBlank()) notes
        else notes.filter {
            it.title.contains(search, ignoreCase = true) || it.body.contains(search, ignoreCase = true)
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            NeoCard(style = NeoSurfaceStyle.GLOW_ACCENT, cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (editingId == 0L) "New Internal Note" else "Editing Note",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        if (editingId != 0L) {
                            NeoButton(
                                text = "Cancel Edit",
                                primary = false,
                                onClick = {
                                    editingId = 0L
                                    editingPinned = false
                                    noteTitle = ""
                                    noteBody = ""
                                }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it },
                        label = { Text("Note Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("note_title_input")
                    )
                    OutlinedTextField(
                        value = noteBody,
                        onValueChange = { noteBody = it },
                        label = { Text("Write thoughts, checklist, or memo...") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("note_body_input")
                    )
                    NeoButton(
                        text = if (editingId == 0L) "Save Note" else "Update Note",
                        onClick = {
                            if (noteTitle.isNotBlank() || noteBody.isNotBlank()) {
                                onSaveNote(noteTitle, noteBody, editingId, editingPinned)
                                editingId = 0L
                                editingPinned = false
                                noteTitle = ""
                                noteBody = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_note_btn")
                    )
                }
            }
        }

        item {
            NeoSearchBar(
                query = search,
                onQueryChange = { search = it },
                placeholder = "Search ${notes.size} saved notes..."
            )
        }

        if (filtered.isEmpty()) {
            item {
                NeoCard(style = NeoSurfaceStyle.INSET) {
                    Text(
                        text = "No notes found. Capture ideas directly inside NEO Launcher with instant offline storage.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { note ->
            val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
            NeoCard(
                style = if (note.pinned) NeoSurfaceStyle.GLOW_ACCENT else NeoSurfaceStyle.RAISED,
                cornerRadius = 18.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(note.title, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                            Text(
                                text = fmt.format(Date(note.updatedAtMillis)),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                        IconButton(onClick = { onTogglePin(note) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = if (note.pinned) "Unpin note" else "Pin note",
                                tint = if (note.pinned) tokens.primary else tokens.textSecondary
                            )
                        }
                        IconButton(
                            onClick = {
                                editingId = note.id
                                editingPinned = note.pinned
                                noteTitle = note.title
                                noteBody = note.body
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit note", tint = tokens.secondary)
                        }
                        IconButton(onClick = { onDeleteNote(note.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete note", tint = tokens.error)
                        }
                    }
                    if (note.body.isNotBlank()) {
                        Text(note.body, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceRecorderSection(
    recorderState: VoiceRecorderUiState,
    recordings: List<VoiceRecordingEntity>,
    onStartRecording: () -> Unit,
    onTogglePause: () -> Unit,
    onStopRecording: (String) -> Unit,
    onTogglePlay: (VoiceRecordingEntity) -> Unit,
    onCycleSpeed: () -> Unit,
    onDeleteRecording: (VoiceRecordingEntity) -> Unit,
    onAskNeoAi: () -> Unit,
    onPermissionDenied: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    val context = LocalContext.current
    var memoLabel by remember { mutableStateOf("") }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartRecording() else onPermissionDenied()
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            NeoCard(style = NeoSurfaceStyle.GLOW_ACCENT, cornerRadius = 24.dp) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeoStatusPill(
                            label = when {
                                recorderState.isRecording && recorderState.isPaused -> "RECORDING PAUSED"
                                recorderState.isRecording -> "RECORDING LIVE"
                                else -> "STUDIO VOICE RECORDER"
                            },
                            color = when {
                                recorderState.isRecording && recorderState.isPaused -> tokens.warning
                                recorderState.isRecording -> tokens.error
                                else -> tokens.primary
                            }
                        )
                        NeoButton(
                            text = "${recorderState.playbackSpeed}x",
                            icon = Icons.Rounded.Speed,
                            primary = false,
                            onClick = onCycleSpeed,
                            modifier = Modifier.testTag("voice_rec_speed_btn")
                        )
                    }

                    val mins = recorderState.elapsedSeconds / 60
                    val secs = recorderState.elapsedSeconds % 60
                    Text(
                        text = String.format("%02d:%02d", mins, secs),
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary
                    )

                    // Live Scrolling Studio Waveform Canvas
                    NeoCard(
                        style = NeoSurfaceStyle.INSET,
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val barColor = when {
                            recorderState.isRecording && recorderState.isPaused -> tokens.warning
                            recorderState.isRecording -> tokens.error
                            else -> tokens.primary
                        }
                        val idleColor = tokens.textSecondary.copy(alpha = 0.25f)
                        val wave = recorderState.waveformHistory
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                        ) {
                            val totalBars = 40
                            val gap = 4.dp.toPx()
                            val barWidth = ((size.width - gap * (totalBars - 1)) / totalBars).coerceAtLeast(2f)
                            val midY = size.height / 2f
                            for (i in 0 until totalBars) {
                                val sampleIdx = wave.size - totalBars + i
                                val amp = if (sampleIdx >= 0 && sampleIdx < wave.size) wave[sampleIdx].coerceIn(0.08f, 1f) else 0.08f
                                val h = (amp * size.height * 0.92f).coerceAtLeast(6f)
                                val x = i * (barWidth + gap)
                                drawRoundRect(
                                    color = if (sampleIdx >= 0 && recorderState.isRecording) barColor else idleColor,
                                    topLeft = Offset(x, midY - h / 2f),
                                    size = Size(barWidth, h),
                                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = memoLabel,
                        onValueChange = { memoLabel = it },
                        label = { Text("Memo title (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (recorderState.isRecording) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NeoButton(
                                text = if (recorderState.isPaused) "Resume" else "Pause",
                                icon = if (recorderState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                primary = false,
                                onClick = onTogglePause,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("voice_rec_pause_btn")
                            )
                            NeoButton(
                                text = "Stop & Save",
                                icon = Icons.Rounded.Stop,
                                primary = true,
                                onClick = {
                                    onStopRecording(memoLabel)
                                    memoLabel = ""
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("voice_rec_stop_btn")
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NeoButton(
                                text = "Start Recording",
                                icon = Icons.Rounded.Mic,
                                primary = true,
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) onStartRecording()
                                    else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("voice_rec_start_btn")
                            )
                            NeoButton(
                                text = "NEO AI",
                                icon = Icons.Rounded.AutoAwesome,
                                primary = false,
                                onClick = onAskNeoAi,
                                modifier = Modifier.weight(0.9f)
                            )
                        }
                    }
                }
            }
        }

        if (recordings.isEmpty()) {
            item {
                NeoCard(style = NeoSurfaceStyle.INSET) {
                    Text(
                        text = "No voice memos yet. Record meetings, lectures, or reminders with pause/resume and variable speed playback.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary
                    )
                }
            }
        }

        items(recordings, key = { it.id }) { rec ->
            val playing = recorderState.playingId == rec.id
            val durSec = (rec.durationMs / 1000L).coerceAtLeast(1L)
            NeoCard(
                style = if (playing) NeoSurfaceStyle.GLOW_ACCENT else NeoSurfaceStyle.RAISED,
                cornerRadius = 18.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onTogglePlay(rec) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "Stop playback" else "Play recording",
                            tint = tokens.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.title, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                        Text(
                            text = String.format(
                                "%02d:%02d • M4A • %s",
                                durSec / 60,
                                durSec % 60,
                                if (playing) "Playing ${recorderState.playbackSpeed}x" else "Ready"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (playing) tokens.primary else tokens.textSecondary
                        )
                    }
                    IconButton(onClick = { onDeleteRecording(rec) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete recording", tint = tokens.error)
                    }
                }
            }
        }
    }
}

private enum class CalcStudioMode(val label: String) {
    SCIENTIFIC("Scientific Calculator"),
    CONVERTER("Unit Converter")
}

private enum class UnitCategory(val label: String, val units: List<String>) {
    LENGTH("Length", listOf("m", "km", "cm", "ft", "mi")),
    WEIGHT("Weight", listOf("kg", "g", "lb", "oz")),
    TEMP("Temp", listOf("°C", "°F", "K")),
    DATA("Data", listOf("MB", "GB", "TB", "KB"))
}

@Composable
fun CalculatorStudioSection() {
    val tokens = LocalNeoTokens.current
    var mode by remember { mutableStateOf(CalcStudioMode.SCIENTIFIC) }

    // Scientific Calculator State
    var display by remember { mutableStateOf("0") }
    var expressionLine by remember { mutableStateOf("") }
    var pendingVal by remember { mutableStateOf<Double?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var resetNext by remember { mutableStateOf(false) }
    var memoryVal by remember { mutableStateOf(0.0) }
    val history = remember { mutableStateListOf<Pair<String, String>>() }

    // Unit Converter State
    var unitCat by remember { mutableStateOf(UnitCategory.LENGTH) }
    var fromUnit by remember { mutableStateOf("km") }
    var toUnit by remember { mutableStateOf("m") }
    var unitInput by remember { mutableStateOf("1") }

    fun formatNum(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "Error"
        return if (value % 1.0 == 0.0 && abs(value) < 1e12) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
        }
    }

    fun recordHistory(expr: String, out: String) {
        history.add(0, expr to out)
        if (history.size > 8) history.removeAt(history.lastIndex)
    }

    fun pressKey(key: String) {
        val current = display.toDoubleOrNull() ?: 0.0
        when (key) {
            "C" -> {
                display = "0"
                expressionLine = ""
                pendingVal = null
                pendingOp = null
                resetNext = false
            }
            "⌫" -> {
                display = if (display.length <= 1 || display == "Error") "0" else display.dropLast(1)
            }
            "MC" -> memoryVal = 0.0
            "MR" -> {
                display = formatNum(memoryVal)
                resetNext = true
            }
            "M+" -> memoryVal += current
            "M-" -> memoryVal -= current
            "±" -> display = formatNum(-current)
            "%" -> display = formatNum(current / 100.0)
            "π" -> {
                display = formatNum(PI)
                resetNext = true
            }
            "√" -> {
                val out = formatNum(if (current >= 0) sqrt(current) else Double.NaN)
                recordHistory("√($display)", out)
                display = out
                resetNext = true
            }
            "x²" -> {
                val out = formatNum(current * current)
                recordHistory("($display)²", out)
                display = out
                resetNext = true
            }
            "1/x" -> {
                val out = formatNum(if (current != 0.0) 1.0 / current else Double.NaN)
                recordHistory("1/($display)", out)
                display = out
                resetNext = true
            }
            "sin" -> {
                val out = formatNum(sin(Math.toRadians(current)))
                recordHistory("sin($display°)", out)
                display = out
                resetNext = true
            }
            "cos" -> {
                val out = formatNum(cos(Math.toRadians(current)))
                recordHistory("cos($display°)", out)
                display = out
                resetNext = true
            }
            "tan" -> {
                val out = formatNum(tan(Math.toRadians(current)))
                recordHistory("tan($display°)", out)
                display = out
                resetNext = true
            }
            "log" -> {
                val out = formatNum(if (current > 0) log10(current) else Double.NaN)
                recordHistory("log($display)", out)
                display = out
                resetNext = true
            }
            "ln" -> {
                val out = formatNum(if (current > 0) ln(current) else Double.NaN)
                recordHistory("ln($display)", out)
                display = out
                resetNext = true
            }
            "+", "-", "*", "/", "xʸ" -> {
                pendingVal = current
                pendingOp = key
                expressionLine = "${formatNum(current)} ${if (key == "xʸ") "^" else key}"
                resetNext = true
            }
            "=" -> {
                val lhs = pendingVal ?: return
                val op = pendingOp ?: return
                val res = when (op) {
                    "+" -> lhs + current
                    "-" -> lhs - current
                    "*" -> lhs * current
                    "/" -> if (current != 0.0) lhs / current else Double.NaN
                    "xʸ" -> lhs.pow(current)
                    else -> current
                }
                val out = formatNum(res)
                val sym = if (op == "xʸ") "^" else op
                recordHistory("${formatNum(lhs)} $sym ${formatNum(current)}", out)
                expressionLine = "${formatNum(lhs)} $sym ${formatNum(current)} ="
                display = out
                pendingVal = null
                pendingOp = null
                resetNext = true
            }
            else -> {
                display = if (resetNext || display == "0" || display == "Error") {
                    resetNext = false
                    if (key == ".") "0." else key
                } else {
                    if (key == "." && display.contains(".")) display else display + key
                }
            }
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalcStudioMode.entries.forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(m.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.primary,
                            selectedLabelColor = if (tokens.isDark) tokens.background else Color.White,
                            containerColor = tokens.surface,
                            labelColor = tokens.textSecondary
                        )
                    )
                }
            }
        }

        if (mode == CalcStudioMode.SCIENTIFIC) {
            item {
                NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 24.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (memoryVal != 0.0) {
                                        NeoStatusPill(label = "M = ${formatNum(memoryVal)}", color = tokens.secondary)
                                    } else {
                                        Spacer(Modifier.width(1.dp))
                                    }
                                    if (expressionLine.isNotBlank()) {
                                        Text(expressionLine, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                    }
                                }
                                Text(
                                    text = display,
                                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.textPrimary,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Memory row
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("MC", "MR", "M+", "M-").forEach { mk ->
                                NeoButton(
                                    text = mk,
                                    primary = false,
                                    onClick = { pressKey(mk) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Scientific functions row
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("sin", "cos", "tan", "log", "ln").forEach { sf ->
                                NeoButton(
                                    text = sf,
                                    primary = false,
                                    onClick = { pressKey(sf) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val rows = listOf(
                            listOf("C", "⌫", "%", "√", "π"),
                            listOf("7", "8", "9", "/", "x²"),
                            listOf("4", "5", "6", "*", "xʸ"),
                            listOf("1", "2", "3", "-", "1/x"),
                            listOf("±", "0", ".", "+", "=")
                        )
                        rows.forEach { rowKeys ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowKeys.forEach { k ->
                                    val accent = k in listOf("+", "-", "*", "/", "=")
                                    NeoButton(
                                        text = k,
                                        primary = accent,
                                        onClick = { pressKey(k) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                item {
                    NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 18.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Tap History to Recall Value", style = MaterialTheme.typography.titleSmall, color = tokens.primary)
                            history.forEach { (expr, out) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            display = out
                                            expressionLine = "$expr ="
                                            resetNext = true
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(expr, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                    Text("= $out", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Interactive Unit Converter
            item {
                val inputVal = unitInput.toDoubleOrNull() ?: 0.0
                val convertedVal = convertUnits(unitCat, inputVal, fromUnit, toUnit)

                NeoCard(style = NeoSurfaceStyle.GLOW_ACCENT, cornerRadius = 24.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("NEO Unit Converter", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(UnitCategory.entries) { cat ->
                                FilterChip(
                                    selected = unitCat == cat,
                                    onClick = {
                                        unitCat = cat
                                        fromUnit = cat.units.first()
                                        toUnit = cat.units.getOrElse(1) { cat.units.first() }
                                    },
                                    label = { Text(cat.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = tokens.primary,
                                        selectedLabelColor = if (tokens.isDark) tokens.background else Color.White,
                                        containerColor = tokens.surface,
                                        labelColor = tokens.textSecondary
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = unitInput,
                            onValueChange = { txt ->
                                unitInput = txt.filter { it.isDigit() || it == '.' || it == '-' }
                            },
                            label = { Text("Input Value ($fromUnit)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("From Unit", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(unitCat.units) { u ->
                                FilterChip(
                                    selected = fromUnit == u,
                                    onClick = { fromUnit = u },
                                    label = { Text(u) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = tokens.secondary,
                                        selectedLabelColor = if (tokens.isDark) tokens.background else Color.White,
                                        containerColor = tokens.surface,
                                        labelColor = tokens.textSecondary
                                    )
                                )
                            }
                        }

                        Text("To Unit", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(unitCat.units) { u ->
                                FilterChip(
                                    selected = toUnit == u,
                                    onClick = { toUnit = u },
                                    label = { Text(u) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = tokens.primary,
                                        selectedLabelColor = if (tokens.isDark) tokens.background else Color.White,
                                        containerColor = tokens.surface,
                                        labelColor = tokens.textSecondary
                                    )
                                )
                            }
                        }

                        NeoCard(style = NeoSurfaceStyle.INSET, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "${unitInput.ifBlank { "0" }} $fromUnit =",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                                Text(
                                    text = "${formatNum(convertedVal)} $toUnit",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun convertUnits(category: UnitCategory, value: Double, from: String, to: String): Double {
    if (from == to) return value
    return when (category) {
        UnitCategory.LENGTH -> {
            val meters = when (from) {
                "km" -> value * 1000.0
                "cm" -> value / 100.0
                "ft" -> value * 0.3048
                "mi" -> value * 1609.344
                else -> value
            }
            when (to) {
                "km" -> meters / 1000.0
                "cm" -> meters * 100.0
                "ft" -> meters / 0.3048
                "mi" -> meters / 1609.344
                else -> meters
            }
        }
        UnitCategory.WEIGHT -> {
            val kg = when (from) {
                "g" -> value / 1000.0
                "lb" -> value * 0.45359237
                "oz" -> value * 0.0283495
                else -> value
            }
            when (to) {
                "g" -> kg * 1000.0
                "lb" -> kg / 0.45359237
                "oz" -> kg / 0.0283495
                else -> kg
            }
        }
        UnitCategory.TEMP -> {
            val c = when (from) {
                "°F" -> (value - 32.0) * 5.0 / 9.0
                "K" -> value - 273.15
                else -> value
            }
            when (to) {
                "°F" -> c * 9.0 / 5.0 + 32.0
                "K" -> c + 273.15
                else -> c
            }
        }
        UnitCategory.DATA -> {
            val mb = when (from) {
                "KB" -> value / 1024.0
                "GB" -> value * 1024.0
                "TB" -> value * 1024.0 * 1024.0
                else -> value
            }
            when (to) {
                "KB" -> mb * 1024.0
                "GB" -> mb / 1024.0
                "TB" -> mb / (1024.0 * 1024.0)
                else -> mb
            }
        }
    }
}

private fun fullDirectionName(deg: Float): String {
    val norm = ((deg % 360f) + 360f) % 360f
    return when {
        norm < 22.5f || norm >= 337.5f -> "North (N)"
        norm < 67.5f -> "North-East (NE)"
        norm < 112.5f -> "East (E)"
        norm < 157.5f -> "South-East (SE)"
        norm < 202.5f -> "South (S)"
        norm < 247.5f -> "South-West (SW)"
        norm < 292.5f -> "West (W)"
        else -> "North-West (NW)"
    }
}

private fun shortDirection(deg: Float): String {
    val norm = ((deg % 360f) + 360f) % 360f
    return when {
        norm < 22.5f || norm >= 337.5f -> "North"
        norm < 67.5f -> "NE"
        norm < 112.5f -> "East"
        norm < 157.5f -> "SE"
        norm < 202.5f -> "South"
        norm < 247.5f -> "SW"
        norm < 292.5f -> "West"
        else -> "NW"
    }
}

@Composable
fun CompassFullSection(compass: CompassReading) {
    val tokens = LocalNeoTokens.current
    val az = compass.azimuthDegrees
    val frontDir = fullDirectionName(az)
    val leftDir = shortDirection(az - 90f)
    val rightDir = shortDirection(az + 90f)
    val backDir = shortDirection(az + 180f)
    val isLevel = abs(compass.pitchDegrees) <= 2.5f && abs(compass.rollDegrees) <= 2.5f

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        item {
            NeoCard(style = NeoSurfaceStyle.GLOW_ACCENT, cornerRadius = 26.dp) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NeoStatusPill(
                        label = if (compass.sensorAvailable) "LIVE MAGNETOMETER • ${compass.accuracyLabel}" else "SENSOR UNAVAILABLE",
                        color = if (compass.sensorAvailable) tokens.success else tokens.warning
                    )

                    CompassDialCanvas(
                        azimuthDegrees = compass.azimuthDegrees,
                        size = 240.dp,
                        showIntercardinal = true
                    )

                    Text(
                        text = "${compass.roundedDegrees}°  $frontDir",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary
                    )

                    // Live 4-Way Relative Direction Breakdown (Front / Left / Right / Behind)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompassDirMiniTile("Left", leftDir, tokens.secondary, Modifier.weight(1f))
                        CompassDirMiniTile("Ahead", shortDirection(az), tokens.primary, Modifier.weight(1f))
                        CompassDirMiniTile("Right", rightDir, tokens.secondary, Modifier.weight(1f))
                        CompassDirMiniTile("Behind", backDir, tokens.textSecondary, Modifier.weight(1f))
                    }

                    if (!compass.sensorAvailable) {
                        Text(
                            text = "This emulator/device has no magnetic sensor. On physical phones, the dial and directions track North in real time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            text = "Tip: Move phone in a smooth figure-8 motion if calibration drops.",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Interactive 2D Bubble Surface Leveler
        item {
            NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 22.dp) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("2D Bubble Surface Leveler", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                        NeoStatusPill(
                            label = if (isLevel) "LEVEL" else "TILTED",
                            color = if (isLevel) tokens.success else tokens.warning
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Visual Bullseye Bubble Target
                        Canvas(modifier = Modifier.size(104.dp)) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            val r = size.minDimension / 2f - 4.dp.toPx()
                            drawCircle(color = tokens.surfaceInset, radius = r, center = c)
                            drawCircle(
                                color = tokens.outline,
                                radius = r,
                                center = c,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                            )
                            drawCircle(
                                color = if (isLevel) tokens.success else tokens.secondary.copy(alpha = 0.6f),
                                radius = r * 0.34f,
                                center = c,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                            )
                            drawLine(tokens.outlineSubtle, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 1.dp.toPx())
                            drawLine(tokens.outlineSubtle, Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = 1.dp.toPx())

                            val normX = (compass.rollDegrees / 45f).coerceIn(-1f, 1f)
                            val normY = (compass.pitchDegrees / 45f).coerceIn(-1f, 1f)
                            val bx = c.x + normX * (r * 0.72f)
                            val by = c.y + normY * (r * 0.72f)
                            drawCircle(
                                color = if (isLevel) tokens.success else tokens.primary,
                                radius = 10.dp.toPx(),
                                center = Offset(bx, by)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column {
                                Text("Pitch (Front/Back)", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                Text(
                                    text = "${compass.pitchDegrees.roundToInt()}°",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.primary
                                )
                            }
                            Column {
                                Text("Roll (Left/Right)", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                Text(
                                    text = "${compass.rollDegrees.roundToInt()}°",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.secondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompassDirMiniTile(
    position: String,
    direction: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    NeoCard(
        style = NeoSurfaceStyle.INSET,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp),
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(position, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
            Text(
                text = direction,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
        }
    }
}
