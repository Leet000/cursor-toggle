package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SwipeDown
import androidx.compose.material.icons.filled.SwipeLeft
import androidx.compose.material.icons.filled.SwipeRight
import androidx.compose.material.icons.filled.SwipeUp
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.CursorAction
import com.example.domain.CursorPosition
import com.example.domain.GestureVisualEvent

@Composable
fun PlaygroundScreen(
    cursorPosition: CursorPosition,
    gestureEvent: GestureVisualEvent?,
    isListening: Boolean,
    onMoveCursorNormalized: (Float, Float) -> Unit,
    onTriggerAction: (CursorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    var tapCounter by remember { mutableIntStateOf(0) }
    var toggleState by remember { mutableStateOf(false) }
    var deckIndex by remember { mutableIntStateOf(0) }
    var scrollRowIndex by remember { mutableIntStateOf(2) }
    var lastPlaygroundFeedback by remember { mutableStateOf("Move the cursor over a target and say \"tap\" or \"swipe left/right/up/down\"") }

    val deckItems = remember {
        listOf(
            "Card 1 • Voice Navigation",
            "Card 2 • Swipe Left / Right",
            "Card 3 • Tap to Interact",
            "Card 4 • TTS Audio Ready"
        )
    }

    val tapPulse = remember { Animatable(1f) }
    val swipeAnim = remember { Animatable(1f) }
    var activeTapNormalized by remember { mutableStateOf<Offset?>(null) }
    var activeSwipeDir by remember { mutableStateOf<CursorAction?>(null) }

    // React to live tap/swipe commands inside the Playground arena
    LaunchedEffect(gestureEvent?.id) {
        when (gestureEvent) {
            is GestureVisualEvent.Tap -> {
                activeTapNormalized = Offset(gestureEvent.normalizedX, gestureEvent.normalizedY)
                // Hit-test against the 3 interactive playground zones (upper half of stage)
                if (gestureEvent.normalizedY in 0.1f..0.58f) {
                    when {
                        gestureEvent.normalizedX < 0.36f -> {
                            tapCounter++
                            lastPlaygroundFeedback = "Hit Counter Target! Count = $tapCounter"
                        }
                        gestureEvent.normalizedX < 0.68f -> {
                            toggleState = !toggleState
                            lastPlaygroundFeedback = "Toggled Switch Target -> ${if (toggleState) "ON" else "OFF"}"
                        }
                        else -> {
                            deckIndex = (deckIndex + 1) % deckItems.size
                            lastPlaygroundFeedback = "Advanced Deck Target -> ${deckItems[deckIndex]}"
                        }
                    }
                } else {
                    lastPlaygroundFeedback = if (gestureEvent.isDouble) {
                        "Double-tapped stage at (${(gestureEvent.normalizedX * 100).toInt()}%, ${(gestureEvent.normalizedY * 100).toInt()}%)"
                    } else {
                        "Tapped stage at (${(gestureEvent.normalizedX * 100).toInt()}%, ${(gestureEvent.normalizedY * 100).toInt()}%)"
                    }
                }
                tapPulse.snapTo(0f)
                tapPulse.animateTo(1f, animationSpec = tween(450))
            }
            is GestureVisualEvent.Swipe -> {
                activeSwipeDir = gestureEvent.direction
                when (gestureEvent.direction) {
                    CursorAction.SWIPE_LEFT -> {
                        deckIndex = (deckIndex + 1) % deckItems.size
                        lastPlaygroundFeedback = "Swiped Left -> ${deckItems[deckIndex]}"
                    }
                    CursorAction.SWIPE_RIGHT -> {
                        deckIndex = (deckIndex - 1 + deckItems.size) % deckItems.size
                        lastPlaygroundFeedback = "Swiped Right -> ${deckItems[deckIndex]}"
                    }
                    CursorAction.SWIPE_UP -> {
                        scrollRowIndex = (scrollRowIndex + 1).coerceAtMost(5)
                        lastPlaygroundFeedback = "Swiped Up -> Row ${scrollRowIndex + 1}"
                    }
                    CursorAction.SWIPE_DOWN -> {
                        scrollRowIndex = (scrollRowIndex - 1).coerceAtLeast(0)
                        lastPlaygroundFeedback = "Swiped Down -> Row ${scrollRowIndex + 1}"
                    }
                    else -> Unit
                }
                swipeAnim.snapTo(0f)
                swipeAnim.animateTo(1f, animationSpec = tween(480))
            }
            else -> Unit
        }
    }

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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Interactive Cursor Playground",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = lastPlaygroundFeedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Live Interactive Stage
            item {
                Card(
                    shape = MaterialTheme.shapes.extraLarge,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp)
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val nx = (offset.x / size.width.toFloat()).coerceIn(0.03f, 0.97f)
                                    val ny = (offset.y / size.height.toFloat()).coerceIn(0.03f, 0.97f)
                                    onMoveCursorNormalized(nx, ny)
                                }
                            }
                            .testTag("playground_stage")
                    ) {
                        val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        val cursorColor = if (isListening) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondary
                        }
                        val tapColor = MaterialTheme.colorScheme.tertiary

                        // Background grid
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cols = 6
                            val rows = 5
                            for (c in 1 until cols) {
                                val x = size.width * c / cols
                                drawLine(gridLineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                            }
                            for (r in 1 until rows) {
                                val y = size.height * r / rows
                                drawLine(gridLineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                            }
                        }

                        // Target row & Swipeable Card inside the stage
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StageTargetCard(
                                    title = "Tap Count",
                                    value = "$tapCounter",
                                    accent = MaterialTheme.colorScheme.primary,
                                    onClick = { tapCounter++ },
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(88.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.SpaceBetween,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("Switch", style = MaterialTheme.typography.labelMedium)
                                        Switch(
                                            checked = toggleState,
                                            onCheckedChange = { toggleState = it }
                                        )
                                    }
                                }
                                StageTargetCard(
                                    title = "Next Card",
                                    value = "${deckIndex + 1}/${deckItems.size}",
                                    accent = MaterialTheme.colorScheme.secondary,
                                    onClick = { deckIndex = (deckIndex + 1) % deckItems.size },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Swipeable Card + Vertical Row Indicator
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.large,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = deckItems[deckIndex],
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Swipe Left/Right to switch • Swipe Up/Down for Row ${scrollRowIndex + 1}/6",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        repeat(deckItems.size) { idx ->
                                            Box(
                                                modifier = Modifier
                                                    .size(if (idx == deckIndex) 10.dp else 7.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (idx == deckIndex) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.outline
                                                        }
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Cursor Reticle Overlay inside Playground
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = cursorPosition.normalizedX * size.width
                            val cy = cursorPosition.normalizedY * size.height

                            // Swipe trail
                            if (swipeAnim.value < 1f && activeSwipeDir != null) {
                                val delta = when (activeSwipeDir) {
                                    CursorAction.SWIPE_LEFT -> Offset(-120.dp.toPx(), 0f)
                                    CursorAction.SWIPE_RIGHT -> Offset(120.dp.toPx(), 0f)
                                    CursorAction.SWIPE_UP -> Offset(0f, -90.dp.toPx())
                                    CursorAction.SWIPE_DOWN -> Offset(0f, 90.dp.toPx())
                                    else -> Offset.Zero
                                }
                                val endPt = Offset(
                                    (cx + delta.x * swipeAnim.value).coerceIn(16f, size.width - 16f),
                                    (cy + delta.y * swipeAnim.value).coerceIn(16f, size.height - 16f)
                                )
                                drawLine(
                                    color = Color(0xFF34D399).copy(alpha = 1f - swipeAnim.value),
                                    start = Offset(cx, cy),
                                    end = endPt,
                                    strokeWidth = 5.dp.toPx()
                                )
                            }

                            // Tap ripple
                            if (tapPulse.value < 1f && activeTapNormalized != null) {
                                val pt = activeTapNormalized!!
                                val tx = pt.x * size.width
                                val ty = pt.y * size.height
                                drawCircle(
                                    color = tapColor.copy(alpha = 1f - tapPulse.value),
                                    radius = (14.dp + 32.dp * tapPulse.value).toPx(),
                                    center = Offset(tx, ty),
                                    style = Stroke(width = 3.dp.toPx())
                                )
                            }

                            // Reticle halo + ring
                            drawCircle(
                                color = cursorColor.copy(alpha = 0.2f),
                                radius = 24.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = cursorColor,
                                radius = 15.dp.toPx(),
                                center = Offset(cx, cy),
                                style = Stroke(width = 2.5.dp.toPx())
                            )

                            // Pointer arrow tip
                            val pointer = Path().apply {
                                moveTo(cx, cy)
                                lineTo(cx + 12.dp.toPx(), cy + 8.dp.toPx())
                                lineTo(cx + 5.dp.toPx(), cy + 10.dp.toPx())
                                lineTo(cx + 2.dp.toPx(), cy + 16.dp.toPx())
                                close()
                            }
                            drawPath(pointer, color = Color.White)
                        }
                    }
                }
            }

            // Manual D-Pad & Gesture Pad
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Manual Cursor & Gesture Pad",
                            style = MaterialTheme.typography.titleMedium
                        )

                        // Directional D-Pad + Tap Center
                        FilledTonalIconButton(
                            onClick = { onTriggerAction(CursorAction.MOVE_UP) },
                            modifier = Modifier.testTag("dpad_up")
                        ) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move Up")
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalIconButton(
                                onClick = { onTriggerAction(CursorAction.MOVE_LEFT) },
                                modifier = Modifier.testTag("dpad_left")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move Left")
                            }
                            FilledTonalButton(
                                onClick = { onTriggerAction(CursorAction.TAP) },
                                shape = CircleShape,
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("dpad_tap")
                            ) {
                                Icon(Icons.Default.TouchApp, contentDescription = "Tap")
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("TAP")
                            }
                            FilledTonalIconButton(
                                onClick = { onTriggerAction(CursorAction.MOVE_RIGHT) },
                                modifier = Modifier.testTag("dpad_right")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move Right")
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalIconButton(
                                onClick = { onTriggerAction(CursorAction.CENTER) },
                                modifier = Modifier.testTag("dpad_center")
                            ) {
                                Icon(Icons.Default.CenterFocusStrong, contentDescription = "Center Cursor")
                            }
                            FilledTonalIconButton(
                                onClick = { onTriggerAction(CursorAction.MOVE_DOWN) },
                                modifier = Modifier.testTag("dpad_down")
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move Down")
                            }
                        }

                        // Swipe Quick Triggers
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SwipePadButton(
                                label = "Swipe L",
                                icon = Icons.Default.SwipeLeft,
                                onClick = { onTriggerAction(CursorAction.SWIPE_LEFT) },
                                modifier = Modifier.weight(1f)
                            )
                            SwipePadButton(
                                label = "Swipe R",
                                icon = Icons.Default.SwipeRight,
                                onClick = { onTriggerAction(CursorAction.SWIPE_RIGHT) },
                                modifier = Modifier.weight(1f)
                            )
                            SwipePadButton(
                                label = "Swipe U",
                                icon = Icons.Default.SwipeUp,
                                onClick = { onTriggerAction(CursorAction.SWIPE_UP) },
                                modifier = Modifier.weight(1f)
                            )
                            SwipePadButton(
                                label = "Swipe D",
                                icon = Icons.Default.SwipeDown,
                                onClick = { onTriggerAction(CursorAction.SWIPE_DOWN) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StageTargetCard(
    title: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
        modifier = modifier.height(88.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SwipePadButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(48.dp)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}
