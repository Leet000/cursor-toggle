package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.CursorEngineBus
import com.example.domain.AudioSourceMode
import com.example.domain.VoiceCommandParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.Recognizer
import kotlin.math.sqrt

private const val TAG = "VoiceListenService"
private const val CHANNEL_ID = "vox_cursor_listening"
private const val NOTIFICATION_ID = 4102

/** Vosk models expect 16 kHz mono. */
private const val MODEL_RATE_HZ = 16_000

/** Device audio is captured at 48 kHz (the phone's native mixer rate) and reduced to 16 kHz. */
private const val DEVICE_RATE_HZ = 48_000
private const val DEVICE_DOWNSAMPLE = DEVICE_RATE_HZ / MODEL_RATE_HZ

/**
 * Foreground service that listens for voice commands while you use other apps.
 * One source at a time: the microphone, or the audio the phone itself is playing.
 * Recognition is offline (Vosk), so nothing is sent anywhere.
 */
class VoiceListenService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var mediaProjection: MediaProjection? = null
    private var dispatcher: UtteranceDispatcher? = null
    private var activeMode: AudioSourceMode? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopEverything()
            ACTION_START_MIC -> startMic()
            ACTION_START_DEVICE -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_PROJECTION_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_PROJECTION_DATA)
                }
                startDeviceAudio(resultCode, data)
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        releaseCapture()
        serviceScope.cancel()
        CursorEngineBus.setListening(false)
        CursorEngineBus.setDeviceAudioCapturing(false)
        super.onDestroy()
    }

    // region start modes

    private fun startMic() {
        releaseCapture()
        if (!enterForeground(AudioSourceMode.MICROPHONE)) return
        if (!hasMicPermission()) {
            fail("Microphone permission is required.")
            return
        }
        if (!VoskModelManager.isReady()) {
            fail("Download the voice model first (Control tab).")
            return
        }

        val minBuffer = AudioRecord.getMinBufferSize(
            MODEL_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferBytes = maxOf(minBuffer, MODEL_RATE_HZ) // at least 0.5 s
        val record = createMicRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, bufferBytes)
            ?: createMicRecord(MediaRecorder.AudioSource.MIC, bufferBytes)
        if (record == null) {
            fail("Could not open the microphone. Is another app using it?")
            return
        }
        beginRecognition(record, AudioSourceMode.MICROPHONE, downsample = 1)
    }

    private fun startDeviceAudio(resultCode: Int, projectionData: Intent?) {
        releaseCapture()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            fail("Device audio capture needs Android 10 or newer.")
            return
        }
        if (!enterForeground(AudioSourceMode.DEVICE_AUDIO)) return
        if (resultCode != Activity.RESULT_OK || projectionData == null) {
            fail("Screen/audio capture permission was not granted.")
            return
        }
        if (!hasMicPermission()) {
            fail("Audio permission is required.")
            return
        }
        if (!VoskModelManager.isReady()) {
            fail("Download the voice model first (Control tab).")
            return
        }

        val record = try {
            createPlaybackRecord(resultCode, projectionData)
        } catch (e: Exception) {
            Log.e(TAG, "Playback capture failed", e)
            null
        }
        if (record == null) {
            fail("Could not capture device audio. Some apps block capture.")
            return
        }
        beginRecognition(record, AudioSourceMode.DEVICE_AUDIO, downsample = DEVICE_DOWNSAMPLE)
    }

    // endregion

    // region audio sources

    @SuppressLint("MissingPermission")
    private fun createMicRecord(source: Int, bufferBytes: Int): AudioRecord? {
        return try {
            val record = AudioRecord(
                source,
                MODEL_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes
            )
            if (record.state == AudioRecord.STATE_INITIALIZED) {
                record
            } else {
                record.release()
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Mic AudioRecord failed", e)
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun createPlaybackRecord(resultCode: Int, projectionData: Intent): AudioRecord? {
        val manager = getSystemService(MediaProjectionManager::class.java)
        val projection = manager.getMediaProjection(resultCode, projectionData) ?: return null
        mediaProjection = projection
        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopEverything()
            }
        }, null)

        // Android only allows capturing media, game and unknown-usage audio.
        val config = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(DEVICE_RATE_HZ)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()

        val minBuffer = AudioRecord.getMinBufferSize(
            DEVICE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val record = AudioRecord.Builder()
            .setAudioFormat(format)
            .setBufferSizeInBytes(maxOf(minBuffer, DEVICE_RATE_HZ / 2) * 2)
            .setAudioPlaybackCaptureConfig(config)
            .build()
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return null
        }
        return record
    }

    // endregion

    // region recognition loop

    private fun beginRecognition(record: AudioRecord, mode: AudioSourceMode, downsample: Int) {
        audioRecord = record
        activeMode = mode
        val engineTag = if (mode == AudioSourceMode.MICROPHONE) "Mic + Vosk" else "Device Audio + Vosk"
        val utterances = UtteranceDispatcher(mode, engineTag)
        dispatcher = utterances

        captureJob = serviceScope.launch {
            var recognizer: Recognizer? = null
            try {
                val model = VoskModelManager.loadModel(this@VoiceListenService)
                val grammar = JSONArray()
                    .put(VoiceCommandParser.grammarWords.joinToString(" "))
                    .put("[unk]")
                    .toString()
                val rec = Recognizer(model, MODEL_RATE_HZ.toFloat(), grammar)
                recognizer = rec

                record.startRecording()
                if (mode == AudioSourceMode.MICROPHONE) {
                    CursorEngineBus.setListening(true)
                } else {
                    CursorEngineBus.setDeviceAudioCapturing(true)
                }
                CursorEngineBus.setStatusMessage(null)

                val rawBuffer = ShortArray(1600 * downsample)
                val speechBuffer = ShortArray(1600)
                var lastPartial = ""

                while (isActive) {
                    val read = record.read(rawBuffer, 0, rawBuffer.size)
                    if (read < 0) {
                        if (isActive) CursorEngineBus.setStatusMessage("Audio input stopped unexpectedly.")
                        break
                    }
                    if (read == 0) continue

                    val count = if (downsample == 1) {
                        System.arraycopy(rawBuffer, 0, speechBuffer, 0, read)
                        read
                    } else {
                        reduceRate(rawBuffer, read, downsample, speechBuffer)
                    }
                    if (count == 0) continue

                    updateLevel(speechBuffer, count)

                    if (rec.acceptWaveForm(speechBuffer, count)) {
                        val text = JSONObject(rec.result).optString("text")
                        lastPartial = ""
                        utterances.onFinal(text)
                    } else {
                        val partial = JSONObject(rec.partialResult).optString("partial")
                        if (partial.isNotEmpty() && partial != lastPartial) {
                            lastPartial = partial
                            utterances.onPartial(partial)
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    Log.e(TAG, "Recognition loop failed", e)
                    CursorEngineBus.setStatusMessage(
                        "Voice engine error: ${e.localizedMessage ?: e.javaClass.simpleName}"
                    )
                }
            } finally {
                runCatching { recognizer?.close() }
                if (isActive) stopEverything()
            }
        }
    }

    /** Averages [factor] samples into one (a cheap low-pass plus decimation). Returns the output count. */
    private fun reduceRate(input: ShortArray, inputCount: Int, factor: Int, output: ShortArray): Int {
        val outCount = minOf(inputCount / factor, output.size)
        for (o in 0 until outCount) {
            var sum = 0
            val base = o * factor
            for (k in 0 until factor) sum += input[base + k]
            output[o] = (sum / factor).toShort()
        }
        return outCount
    }

    private fun updateLevel(samples: ShortArray, count: Int) {
        var sumSq = 0.0
        for (i in 0 until count) {
            val s = samples[i].toDouble()
            sumSq += s * s
        }
        val rms = sqrt(sumSq / count.coerceAtLeast(1))
        CursorEngineBus.updateAudioRms((rms / 5000.0).toFloat().coerceIn(0f, 1f))
    }

    // endregion

    // region lifecycle helpers

    private fun hasMicPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun fail(message: String) {
        CursorEngineBus.setStatusMessage(message)
        stopEverything()
    }

    private fun stopEverything() {
        releaseCapture()
        CursorEngineBus.setListening(false)
        CursorEngineBus.setDeviceAudioCapturing(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releaseCapture() {
        captureJob?.cancel()
        captureJob = null
        dispatcher?.cancel()
        dispatcher = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        activeMode = null
    }

    /** Must run within a few seconds of startForegroundService(). Returns false if Android refused. */
    private fun enterForeground(mode: AudioSourceMode): Boolean {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = getString(R.string.notification_channel_description) }
            manager.createNotificationChannel(channel)
        }

        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1, createStopIntent(this),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val text = if (mode == AudioSourceMode.MICROPHONE) {
            "Listening for voice commands"
        } else {
            "Listening to audio playing on this phone"
        }
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("VoxCursor is listening")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openApp)
            .addAction(0, "Stop", stop)
            .build()

        return try {
            when {
                mode == AudioSourceMode.DEVICE_AUDIO && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                    startForeground(
                        NOTIFICATION_ID, notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                    )
                mode == AudioSourceMode.MICROPHONE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    startForeground(
                        NOTIFICATION_ID, notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    )
                else -> startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "startForeground refused", e)
            CursorEngineBus.setStatusMessage(
                "Android would not start the listening service: ${e.localizedMessage ?: e.javaClass.simpleName}"
            )
            stopSelf()
            false
        }
    }

    // endregion

    companion object {
        private const val ACTION_START_MIC = "com.example.audio.START_MIC"
        private const val ACTION_START_DEVICE = "com.example.audio.START_DEVICE"
        private const val ACTION_STOP = "com.example.audio.STOP"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_PROJECTION_DATA = "projection_data"

        fun createMicStartIntent(context: Context): Intent =
            Intent(context, VoiceListenService::class.java).setAction(ACTION_START_MIC)

        fun createDeviceStartIntent(context: Context, resultCode: Int, data: Intent): Intent =
            Intent(context, VoiceListenService::class.java).apply {
                action = ACTION_START_DEVICE
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_PROJECTION_DATA, data)
            }

        fun createStopIntent(context: Context): Intent =
            Intent(context, VoiceListenService::class.java).setAction(ACTION_STOP)
    }
}
