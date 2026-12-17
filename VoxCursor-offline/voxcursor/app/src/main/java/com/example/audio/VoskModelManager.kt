package com.example.audio

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

private const val TAG = "VoskModelManager"

/** Small English model (about 40 MB). Downloaded once, then everything runs offline. */
const val VOSK_MODEL_URL = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"

/**
 * Owns the offline speech model: download or import it, unpack it into app storage,
 * and load it into memory once for the listening service.
 */
object VoskModelManager {

    sealed interface State {
        data object Checking : State
        data object Missing : State
        data class Downloading(val progress: Float) : State
        data object Unpacking : State
        data object Ready : State
        data class Failed(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Checking)
    val state: StateFlow<State> = _state.asStateFlow()

    private var loadedModel: Model? = null
    private val loadLock = Any()

    private fun modelDir(context: Context) = File(context.filesDir, "vosk/model")

    private fun looksLikeModel(dir: File) =
        dir.isDirectory && File(dir, "am").isDirectory && File(dir, "conf").isDirectory

    fun refresh(context: Context) {
        val current = _state.value
        if (current is State.Downloading || current is State.Unpacking) return
        _state.value = if (looksLikeModel(modelDir(context))) State.Ready else State.Missing
    }

    fun isReady(): Boolean = _state.value == State.Ready

    suspend fun download(context: Context) = withContext(Dispatchers.IO) {
        val current = _state.value
        if (current is State.Downloading || current is State.Unpacking) return@withContext
        val appContext = context.applicationContext
        val zipFile = File(appContext.cacheDir, "vosk-model.zip")
        try {
            _state.value = State.Downloading(0f)
            val connection = (URL(VOSK_MODEL_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("Server answered ${connection.responseCode}")
            }
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                zipFile.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (total > 0) {
                            _state.value = State.Downloading((done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            _state.value = State.Unpacking
            zipFile.inputStream().use { installFromZip(appContext, it) }
            _state.value = State.Ready
        } catch (e: Exception) {
            Log.e(TAG, "Model download failed", e)
            _state.value = State.Failed(
                "Download failed: ${e.localizedMessage ?: e.javaClass.simpleName}. " +
                    "Check your connection and try again, or use \"Import model file\"."
            )
        } finally {
            zipFile.delete()
        }
        Unit
    }

    suspend fun importFromUri(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        try {
            _state.value = State.Unpacking
            val stream = appContext.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Could not open the selected file")
            stream.use { installFromZip(appContext, it) }
            _state.value = State.Ready
        } catch (e: Exception) {
            Log.e(TAG, "Model import failed", e)
            _state.value = State.Failed(
                "Import failed: ${e.localizedMessage ?: e.javaClass.simpleName}. " +
                    "Pick the zip of a Vosk model (for example vosk-model-small-en-us-0.15.zip)."
            )
        }
        Unit
    }

    private fun installFromZip(context: Context, input: InputStream) {
        val root = File(context.filesDir, "vosk")
        val staging = File(root, "staging")
        staging.deleteRecursively()
        staging.mkdirs()

        ZipInputStream(input.buffered()).use { zip ->
            val stagingPath = staging.canonicalPath + File.separator
            var entry = zip.nextEntry
            while (entry != null) {
                val target = File(staging, entry.name)
                // Refuse entries that try to escape the staging folder.
                if (!target.canonicalPath.startsWith(stagingPath)) {
                    throw SecurityException("Unsafe path in zip: ${entry.name}")
                }
                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    target.outputStream().use { out -> zip.copyTo(out) }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val modelRoot = when {
            looksLikeModel(staging) -> staging
            else -> staging.listFiles()?.firstOrNull { looksLikeModel(it) }
        } ?: throw IllegalStateException("That zip does not contain a Vosk model")

        synchronized(loadLock) {
            runCatching { loadedModel?.close() }
            loadedModel = null
        }
        val destination = modelDir(context)
        destination.deleteRecursively()
        destination.parentFile?.mkdirs()
        if (!modelRoot.renameTo(destination)) {
            modelRoot.copyRecursively(destination, overwrite = true)
        }
        staging.deleteRecursively()
    }

    /** Loads the model into memory (slow the first time, so call off the main thread). */
    fun loadModel(context: Context): Model {
        return synchronized(loadLock) {
            loadedModel ?: run {
                val dir = modelDir(context.applicationContext)
                if (!looksLikeModel(dir)) throw IllegalStateException("Voice model is not installed")
                LibVosk.setLogLevel(LogLevel.WARNINGS)
                Model(dir.absolutePath).also { loadedModel = it }
            }
        }
    }
}
