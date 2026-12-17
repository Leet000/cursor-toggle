package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SettingsInputComponent
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.VoskModelManager
import com.example.domain.AudioSourceMode
import com.example.domain.CommandLogEntry
import com.example.domain.CursorPosition
import com.example.domain.CursorSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlScreen(
    settings: CursorSettings,
    cursorPosition: CursorPosition,
    isAccessibilityConnected: Boolean,
    isAccessibilitySettingEnabled: Boolean,
    isMicListening: Boolean,
    isDeviceAudioCapturing: Boolean,
    audioRmsLevel: Float,
    liveTranscript: String,
    lastExecutedSummary: String,
    commandLogs: List<CommandLogEntry>,
    modelState: VoskModelManager.State,
    isTtsReady: Boolean,
    statusMessage: String?,
    onSelectAudioSource: (AudioSourceMode) -> Unit,
    onToggleVoiceEngine: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onDownloadModel: () -> Unit,
    onImportModel: () -> Unit,
    onRunNaturalPhrase: (String) -> Unit,
    onSpeakTtsTest: (String) -> Unit,
    onClearLogs: () -> Unit,
    onDismissStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isEngineActive = when (settings.audioSource) {
        AudioSourceMode.MICROPHONE -> isMicListening
        AudioSourceMode.DEVICE_AUDIO -> isDeviceAudioCapturing
    }

    var commandInput by remember { mutableStateOf("") }
    var ttsTestInput by remember { mutableStateOf("swipe right") }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Hero Visual & Live Cursor Telemetry Header
            item {
                HeroStatusCard(
                    cursorPosition = cursorPosition,
                    isAccessibilityConnected = isAccessibilityConnected,
                    isAccessibilitySettingEnabled = isAccessibilitySettingEnabled,
                    isEngineActive = isEngineActive,
                    lastExecutedSummary = lastExecutedSummary,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings
                )
            }

            // Status / Error Banner
            if (!statusMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Status alert",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissStatus) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Dismiss alert",
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }

            // Voice model (one-time download, then fully offline)
            if (modelState != VoskModelManager.State.Ready) {
                item {
                    VoiceModelCard(
                        state = modelState,
                        onDownload = onDownloadModel,
                        onImport = onImportModel
                    )
                }
            }

            // 2. Audio Source Selection Card (Mic vs Device Audio / TTS)
            item {
                AudioSourceSelectorCard(
                    selectedMode = settings.audioSource,
                    onSelectMode = onSelectAudioSource
                )
            }

            // 3. Voice Engine Activation & Live Waveform Card
            item {
                VoiceEngineConsoleCard(
                    audioSource = settings.audioSource,
                    isEngineActive = isEngineActive,
                    audioRmsLevel = audioRmsLevel,
                    liveTranscript = liveTranscript,
                    onToggleEngine = onToggleVoiceEngine
                )
            }

            // 4. Device Audio TTS Test Deck (shown prominently in Device Audio mode)
            item {
                AnimatedVisibility(visible = settings.audioSource == AudioSourceMode.DEVICE_AUDIO) {
                    TtsDeviceAudioTestCard(
                        ttsTestInput = ttsTestInput,
                        onTtsTestInputChange = { ttsTestInput = it },
                        isTtsReady = isTtsReady,
                        onSpeakPhrase = onSpeakTtsTest
                    )
                }
            }

            // 5. Typed command tester (runs through the same offline parser as your voice)
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.RecordVoiceOver,
                                contentDescription = "Command tester",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Command Tester",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "Type what you would say, for example 'left', 'swipe down' or 'move right twice and tap'.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = commandInput,
                                onValueChange = { commandInput = it },
                                placeholder = { Text("e.g. move up twice and tap") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (commandInput.isNotBlank()) {
                                            onRunNaturalPhrase(commandInput)
                                            commandInput = ""
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("smart_command_input")
                            )
                            FilledTonalButton(
                                onClick = {
                                    if (commandInput.isNotBlank()) {
                                        onRunNaturalPhrase(commandInput)
                                        commandInput = ""
                                    }
                                },
                                enabled = commandInput.isNotBlank(),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("smart_command_run_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Run command")
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("left", "right", "up", "down", "tap", "swipe left", "swipe up").forEach { quick ->
                                AssistChip(
                                    onClick = { onRunNaturalPhrase(quick) },
                                    label = {
                                        Text(
                                            text = quick,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    modifier = Modifier.testTag("quick_cmd_${quick.replace(' ', '_')}")
                                )
                            }
                        }
                    }
                }
            }

            // 6. Recent Command Telemetry Log
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Command Activity Log",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (commandLogs.isNotEmpty()) {
                        TextButton(onClick = onClearLogs) {
                            Text("Clear")
                        }
                    }
                }
            }

            if (commandLogs.isEmpty()) {
                item {
                    OutlinedCard(
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "No voice commands logged yet",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Start listening above or tap a quick command chip to watch cursor telemetry appear here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(commandLogs, key = { it.id }) { entry ->
                    CommandLogItem(entry = entry)
                }
            }
        }
    }
}

@Composable
private fun HeroStatusCard(
    cursorPosition: CursorPosition,
    isAccessibilityConnected: Boolean,
    isAccessibilitySettingEnabled: Boolean,
    isEngineActive: Boolean,
    lastExecutedSummary: String,
    onOpenAccessibilitySettings: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_voice_cursor_hero),
                contentDescription = "VoxCursor acoustic reticle banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC0B1017),
                                Color(0xEB0B1017)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "VoxCursor Studio",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color(0xFFF1F5F9)
                        )
                        Text(
                            text = lastExecutedSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = Color(0xFF131B26),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF2B3A4F))
                    ) {
                        Text(
                            text = "X:${cursorPosition.xPx.toInt()} Y:${cursorPosition.yPx.toInt()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF22D3EE),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                HorizontalDivider(color = Color(0x3394A3B8))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isAccessibilityConnected) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.AccessibilityNew
                            },
                            contentDescription = "Accessibility cursor status",
                            tint = if (isAccessibilityConnected) {
                                Color(0xFF34D399)
                            } else {
                                Color(0xFFFBBF24)
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = when {
                                isAccessibilityConnected -> "System Overlay Cursor Active"
                                isAccessibilitySettingEnabled -> "Service Enabled (Reconnect Pending)"
                                else -> "Enable Accessibility for System Overlay"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFF1F5F9)
                        )
                    }

                    if (!isAccessibilityConnected) {
                        FilledTonalButton(
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier.testTag("enable_accessibility_button")
                        ) {
                            Text("Enable")
                        }
                    } else {
                        Surface(
                            color = if (isEngineActive) Color(0xFF0F4D37) else Color(0xFF1E293B),
                            shape = CircleShape
                        ) {
                            Text(
                                text = if (isEngineActive) "LIVE" else "STANDBY",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isEngineActive) Color(0xFF34D399) else Color(0xFF94A3B8),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioSourceSelectorCard(
    selectedMode: AudioSourceMode,
    onSelectMode: (AudioSourceMode) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.SettingsInputComponent,
                    contentDescription = "Audio source input",
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Audio Input Source",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AudioSourceOptionTile(
                    mode = AudioSourceMode.MICROPHONE,
                    selected = selectedMode == AudioSourceMode.MICROPHONE,
                    icon = Icons.Default.Mic,
                    badge = "Spoken by User",
                    onClick = { onSelectMode(AudioSourceMode.MICROPHONE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("audio_source_microphone")
                )
                AudioSourceOptionTile(
                    mode = AudioSourceMode.DEVICE_AUDIO,
                    selected = selectedMode == AudioSourceMode.DEVICE_AUDIO,
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    badge = "TTS / Device Audio",
                    onClick = { onSelectMode(AudioSourceMode.DEVICE_AUDIO) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("audio_source_device")
                )
            }

            Text(
                text = selectedMode.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AudioSourceOptionTile(
    mode: AudioSourceMode,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badge: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "sourceContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        label = "sourceBorder"
    )

    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = mode.displayName,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = if (mode == AudioSourceMode.MICROPHONE) "Microphone" else "Device Audio",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VoiceEngineConsoleCard(
    audioSource: AudioSourceMode,
    isEngineActive: Boolean,
    audioRmsLevel: Float,
    liveTranscript: String,
    onToggleEngine: () -> Unit
) {
    val smoothedRms by animateFloatAsState(
        targetValue = if (isEngineActive) audioRmsLevel.coerceIn(0.05f, 1f) else 0f,
        animationSpec = tween(durationMillis = 90),
        label = "rmsAnim"
    )
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(
            width = if (isEngineActive) 1.5.dp else 1.dp,
            color = if (isEngineActive) primaryColor else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEngineActive) {
                            if (audioSource == AudioSourceMode.MICROPHONE) {
                                "Listening via Microphone"
                            } else {
                                "Capturing Device Audio"
                            }
                        } else {
                            "Voice Cursor Standby"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (liveTranscript.isNotBlank()) {
                            "Heard: \"$liveTranscript\""
                        } else {
                            "Say: left, right, up, down, tap, swipe left/right/up/down"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (liveTranscript.isNotBlank()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Live Audio Spectrum Bar Visualizer
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                val barCount = 24
                val gap = 4.dp.toPx()
                val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
                val centerY = size.height / 2f

                for (i in 0 until barCount) {
                    val waveFactor = 0.45f + 0.55f * kotlin.math.abs(sin((i * 0.55f) + smoothedRms * 6f))
                    val barHeight = if (isEngineActive) {
                        (size.height * (0.16f + smoothedRms * 0.82f * waveFactor)).coerceIn(6f, size.height)
                    } else {
                        6.dp.toPx()
                    }
                    val x = i * (barWidth + gap)
                    val topY = centerY - barHeight / 2f
                    val color = when {
                        !isEngineActive -> trackColor
                        i % 3 == 0 -> secondaryColor
                        else -> primaryColor
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, topY),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            val deviceAudioUnsupported = audioSource == AudioSourceMode.DEVICE_AUDIO &&
                Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

            Button(
                onClick = onToggleEngine,
                enabled = !deviceAudioUnsupported,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isEngineActive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    contentColor = if (isEngineActive) {
                        MaterialTheme.colorScheme.onError
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("toggle_voice_engine_button")
            ) {
                Icon(
                    imageVector = when {
                        isEngineActive -> Icons.Default.Stop
                        audioSource == AudioSourceMode.MICROPHONE -> Icons.Default.Mic
                        else -> Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        deviceAudioUnsupported -> "Requires Android 10+ (API 29)"
                        isEngineActive && audioSource == AudioSourceMode.MICROPHONE -> "Stop Microphone Listening"
                        isEngineActive -> "Stop Device Audio Capture"
                        audioSource == AudioSourceMode.MICROPHONE -> "Start Microphone Voice Control"
                        else -> "Start Device Audio Capture"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }

            if (!isEngineActive && audioSource == AudioSourceMode.MICROPHONE) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MicOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Microphone is off until you tap Start.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TtsDeviceAudioTestCard(
    ttsTestInput: String,
    onTtsTestInputChange: (String) -> Unit,
    isTtsReady: Boolean,
    onSpeakPhrase: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.RecordVoiceOver,
                    contentDescription = "Text-to-Speech simulator",
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Text-to-Speech Audio Test Deck",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Text(
                text = "Start Device Audio Capture above, then speak phrases from any TTS app—or tap Speak below to emit real TTS device audio.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = ttsTestInput,
                    onValueChange = onTtsTestInputChange,
                    label = { Text("TTS Phrase") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = { onSpeakPhrase(ttsTestInput) },
                    enabled = isTtsReady && ttsTestInput.isNotBlank(),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("tts_speak_button")
                ) {
                    Text("Speak")
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("left", "right", "up", "down", "tap", "swipe left", "swipe down").forEach { phrase ->
                    AssistChip(
                        onClick = {
                            onTtsTestInputChange(phrase)
                            onSpeakPhrase(phrase)
                        },
                        enabled = isTtsReady,
                        label = { Text("TTS: $phrase") }
                    )
                }
            }
        }
    }
}

@Composable
private fun CommandLogItem(entry: CommandLogEntry) {
    val timeText = remember(entry.timestampMs) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(entry.timestampMs))
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "\"${entry.phrase}\"",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entry.actionsSummary} • ${entry.engineTag}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (entry.succeeded) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun VoiceModelCard(
    state: VoskModelManager.State,
    onDownload: () -> Unit,
    onImport: () -> Unit
) {
    val busy = state is VoskModelManager.State.Downloading ||
        state is VoskModelManager.State.Unpacking
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Offline voice model",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Text(
                text = "VoxCursor recognizes your commands on the phone itself. " +
                    "Download the small English model once (about 40 MB). " +
                    "After that it works without internet and nothing you say leaves the phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (state) {
                is VoskModelManager.State.Downloading -> {
                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Downloading... ${(state.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                VoskModelManager.State.Unpacking -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Unpacking model...",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                is VoskModelManager.State.Failed -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                else -> Unit
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onDownload,
                    enabled = !busy,
                    modifier = Modifier.testTag("download_model_button")
                ) {
                    Text("Download model")
                }
                OutlinedButton(
                    onClick = onImport,
                    enabled = !busy,
                    modifier = Modifier.testTag("import_model_button")
                ) {
                    Text("Import model file")
                }
            }
        }
    }
}
