package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Games
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Games
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.VoskModelManager
import com.example.data.CursorEngineBus
import com.example.domain.AudioSourceMode
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.PlaygroundScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.VoxCursorTheme
import com.example.ui.viewmodel.VoxCursorViewModel

enum class VoxTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    CONTROL(R.string.nav_control, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "tab_control"),
    PLAYGROUND(R.string.nav_playground, Icons.Filled.Games, Icons.Outlined.Games, "tab_playground"),
    SETTINGS(R.string.nav_settings, Icons.Filled.Tune, Icons.Outlined.Tune, "tab_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContent {
            VoxCursorAppRoot()
        }
    }
}

@Composable
fun VoxCursorAppRoot(
    cursorViewModel: VoxCursorViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by cursorViewModel.settings.collectAsStateWithLifecycle()
    val cursorPosition by cursorViewModel.cursorPosition.collectAsStateWithLifecycle()
    val isAccessibilityConnected by cursorViewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
    val isAccessibilitySettingEnabled by cursorViewModel.isAccessibilitySettingEnabled.collectAsStateWithLifecycle()
    val isMicListening by cursorViewModel.isListening.collectAsStateWithLifecycle()
    val isDeviceAudioCapturing by cursorViewModel.isDeviceAudioCapturing.collectAsStateWithLifecycle()
    val audioRmsLevel by cursorViewModel.audioRmsLevel.collectAsStateWithLifecycle()
    val liveTranscript by cursorViewModel.livePartialTranscript.collectAsStateWithLifecycle()
    val lastExecutedSummary by cursorViewModel.lastExecutedSummary.collectAsStateWithLifecycle()
    val commandLogs by cursorViewModel.commandLogs.collectAsStateWithLifecycle()
    val gestureEvent by cursorViewModel.gestureEvent.collectAsStateWithLifecycle()
    val statusMessage by cursorViewModel.statusMessage.collectAsStateWithLifecycle()
    val isTtsReady by cursorViewModel.isTtsReady.collectAsStateWithLifecycle()
    val modelState by cursorViewModel.modelState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(VoxTab.CONTROL) }

    // Refresh accessibility service state on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                cursorViewModel.refreshAccessibilityStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val importModelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) cursorViewModel.importModel(uri)
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            cursorViewModel.startDeviceAudioCapture(result.resultCode, data)
        } else {
            CursorEngineBus.setStatusMessage("Device audio capture permission was cancelled.")
        }
    }

    val launchDeviceAudioFlow: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val manager = context.getSystemService(MediaProjectionManager::class.java)
            mediaProjectionLauncher.launch(manager.createScreenCaptureIntent())
        } else {
            CursorEngineBus.setStatusMessage("Device audio capture requires Android 10 (API 29) or higher.")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        launchDeviceAudioFlow()
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            CursorEngineBus.setStatusMessage("Audio permission is needed to listen for voice cursor commands.")
            return@rememberLauncherForActivityResult
        }
        when (settings.audioSource) {
            AudioSourceMode.MICROPHONE -> cursorViewModel.toggleMicListening()
            AudioSourceMode.DEVICE_AUDIO -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    launchDeviceAudioFlow()
                }
            }
        }
    }

    val handleToggleVoiceEngine: () -> Unit = handleToggle@{
        val engineRunning = isMicListening || isDeviceAudioCapturing
        if (!engineRunning && modelState != VoskModelManager.State.Ready) {
            CursorEngineBus.setStatusMessage("Download the voice model first (card above).")
            return@handleToggle
        }
        when (settings.audioSource) {
            AudioSourceMode.MICROPHONE -> {
                if (isMicListening) {
                    cursorViewModel.toggleMicListening()
                } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    cursorViewModel.toggleMicListening()
                } else {
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
            AudioSourceMode.DEVICE_AUDIO -> {
                if (isDeviceAudioCapturing) {
                    cursorViewModel.stopDeviceAudioCapture()
                } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        launchDeviceAudioFlow()
                    }
                } else {
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }
    }

    val openAccessibilitySettings: () -> Unit = {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    BackHandler(enabled = currentTab != VoxTab.CONTROL) {
        currentTab = VoxTab.CONTROL
    }

    VoxCursorTheme(darkTheme = settings.darkThemePreferred) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            VoxTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.titleRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.titleRes)) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            VoxTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.titleRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.titleRes)) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }

                    when (currentTab) {
                        VoxTab.CONTROL -> ControlScreen(
                            settings = settings,
                            cursorPosition = cursorPosition,
                            isAccessibilityConnected = isAccessibilityConnected,
                            isAccessibilitySettingEnabled = isAccessibilitySettingEnabled,
                            isMicListening = isMicListening,
                            isDeviceAudioCapturing = isDeviceAudioCapturing,
                            audioRmsLevel = audioRmsLevel,
                            liveTranscript = liveTranscript,
                            lastExecutedSummary = lastExecutedSummary,
                            commandLogs = commandLogs,
                            modelState = modelState,
                            onDownloadModel = cursorViewModel::downloadModel,
                            onImportModel = { importModelLauncher.launch(arrayOf("*/*")) },
                            isTtsReady = isTtsReady,
                            statusMessage = statusMessage,
                            onSelectAudioSource = cursorViewModel::setAudioSource,
                            onToggleVoiceEngine = handleToggleVoiceEngine,
                            onOpenAccessibilitySettings = openAccessibilitySettings,
                            onRunNaturalPhrase = cursorViewModel::runPhraseCommand,
                            onSpeakTtsTest = cursorViewModel::speakViaTtsForTesting,
                            onClearLogs = cursorViewModel::clearLogs,
                            onDismissStatus = cursorViewModel::dismissStatusMessage
                        )
                        VoxTab.PLAYGROUND -> PlaygroundScreen(
                            cursorPosition = cursorPosition,
                            gestureEvent = gestureEvent,
                            isListening = isMicListening || isDeviceAudioCapturing,
                            onMoveCursorNormalized = cursorViewModel::moveCursorNormalized,
                            onTriggerAction = cursorViewModel::triggerDirectAction
                        )
                        VoxTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            isAccessibilityConnected = isAccessibilityConnected,
                            onOpenAccessibilitySettings = openAccessibilitySettings,
                            onMoveStepChange = cursorViewModel::updateMoveStepDp,
                            onSwipeDistanceChange = cursorViewModel::updateSwipeDistanceDp,
                            onSwipeDurationChange = cursorViewModel::updateSwipeDurationMs,
                            onCursorSizeChange = cursorViewModel::updateCursorSizeDp,
                            onDarkThemeToggle = cursorViewModel::updateDarkTheme
                        )
                    }
                }
            }
        }
    }
}
