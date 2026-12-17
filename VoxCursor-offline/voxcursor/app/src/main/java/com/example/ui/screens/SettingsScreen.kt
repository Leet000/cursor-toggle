package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.CursorSettings
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: CursorSettings,
    isAccessibilityConnected: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onMoveStepChange: (Float) -> Unit,
    onSwipeDistanceChange: (Float) -> Unit,
    onSwipeDurationChange: (Long) -> Unit,
    onCursorSizeChange: (Float) -> Unit,
    onDarkThemeToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Cursor & Audio Settings",
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            // Accessibility Service Setup Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AccessibilityNew,
                                contentDescription = "Accessibility Service",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "System-Wide Cursor Overlay",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = if (isAccessibilityConnected) {
                                "VoxCursor Accessibility Service is active. Your voice cursor can tap and swipe across any app."
                            } else {
                                "To move the cursor and dispatch real taps and swipes across other apps, enable VoxCursor under Accessibility -> Installed apps."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_accessibility_button")
                        ) {
                            Text(
                                text = if (isAccessibilityConnected) {
                                    "Manage Accessibility Service"
                                } else {
                                    "Open Android Accessibility Settings"
                                }
                            )
                        }
                    }
                }
            }

            // Cursor Geometry & Gesture Sliders
            item {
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
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Cursor tuning",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Pointer & Gesture Tuning",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        SliderSettingItem(
                            label = "Move Step Distance",
                            valueText = "${settings.moveStepDp.roundToInt()} dp",
                            value = settings.moveStepDp,
                            range = 16f..140f,
                            onValueChange = onMoveStepChange
                        )
                        SliderSettingItem(
                            label = "Swipe Length",
                            valueText = "${settings.swipeDistanceDp.roundToInt()} dp",
                            value = settings.swipeDistanceDp,
                            range = 100f..450f,
                            onValueChange = onSwipeDistanceChange
                        )
                        SliderSettingItem(
                            label = "Swipe Duration",
                            valueText = "${settings.swipeDurationMs} ms",
                            value = settings.swipeDurationMs.toFloat(),
                            range = 120f..900f,
                            onValueChange = { onSwipeDurationChange(it.roundToInt().toLong()) }
                        )
                        SliderSettingItem(
                            label = "Cursor Reticle Size",
                            valueText = "${settings.cursorSizeDp.roundToInt()} dp",
                            value = settings.cursorSizeDp,
                            range = 24f..64f,
                            onValueChange = onCursorSizeChange
                        )
                    }
                }
            }

            // Intelligence & Listening Behavior
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ToggleSettingRow(
                            icon = Icons.Default.DarkMode,
                            title = "Obsidian Dark Studio Theme",
                            subtitle = "High-contrast dark interface optimized for visual clarity",
                            checked = settings.darkThemePreferred,
                            onCheckedChange = onDarkThemeToggle
                        )
                    }
                }
            }

            // Voice Command Cheat Sheet
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Voice Command Reference",
                            style = MaterialTheme.typography.titleMedium
                        )
                        CommandRefRow("Move Cursor", "\"left\", \"right\", \"up\", \"down\"")
                        CommandRefRow("Click / Tap", "\"tap\", \"click\", \"double tap\", \"long press\"")
                        CommandRefRow("Swipe Gestures", "\"swipe left\", \"swipe right\", \"swipe up\", \"swipe down\"")
                        CommandRefRow("Navigation", "\"center\", \"back\", \"home\"")
                        CommandRefRow("Chaining", "\"left down\", \"move up twice and tap\", \"go left a little\"")
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderSettingItem(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

@Composable
private fun ToggleSettingRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.primary
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun CommandRefRow(category: String, phrases: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = category,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            text = phrases,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.62f)
        )
    }
}
