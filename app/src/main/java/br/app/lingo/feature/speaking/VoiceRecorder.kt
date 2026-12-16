package br.app.lingo.feature.speaking

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.os.SystemClock
import androidx.core.content.ContextCompat
import br.app.lingo.feature.languages.EmbeddedSpeech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.sqrt

object WavAudioFormat {
    const val SAMPLE_RATE_HZ = 16_000
    const val CHANNELS = 1
    const val BITS_PER_SAMPLE = 16
    const val HEADER_SIZE_BYTES = 44

    fun buildWavHeader(
        pcmDataLength: Long,
        sampleRate: Int = SAMPLE_RATE_HZ,
        channels: Int = CHANNELS,
        bitsPerSample: Int = BITS_PER_SAMPLE
    ): ByteArray {
        require(pcmDataLength >= 0L) { "PCM length must be non-negative" }
        val byteRate = sampleRate.toLong() * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val totalDataLen = pcmDataLength + 36L
        return ByteBuffer.allocate(HEADER_SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen.toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM subchunk size
            putShort(1)  // PCM audio format
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate.toInt())
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmDataLength.toInt())
        }.array()
    }

    fun writeWavHeader(
        raf: RandomAccessFile,
        pcmDataLength: Long,
        sampleRate: Int = SAMPLE_RATE_HZ,
        channels: Int = CHANNELS,
        bitsPerSample: Int = BITS_PER_SAMPLE
    ) {
        raf.seek(0L)
        raf.write(buildWavHeader(pcmDataLength, sampleRate, channels, bitsPerSample))
    }

    /** Returns (rms 0f..1f, peak 0f..1f) for signed 16-bit PCM samples. */
    fun computeRmsAndPeak(samples: ShortArray, count: Int = samples.size): Pair<Float, Float> {
        val n = minOf(count, samples.size)
        if (n <= 0) return 0f to 0f
        var sumSq = 0.0
        var peak = 0
        for (i in 0 until n) {
            val s = samples[i].toInt()
            val absVal = abs(s)
            if (absVal > peak) peak = absVal
            val norm = s / 32768.0
            sumSq += norm * norm
        }
        val rms = sqrt(sumSq / n).toFloat().coerceIn(0f, 1f)
        val peakNorm = (peak / 32768f).coerceIn(0f, 1f)
        return rms to peakNorm
    }

    fun normalizedAmplitude(rms: Float): Float =
        (rms * 4.5f).coerceIn(0f, 1f)
}

object SpeakingPreferences {
    const val KEY_KEEP_RECORDINGS = "keep_recordings"

    private fun hasTable(db: SQLiteDatabase): Boolean =
        db.rawQuery(
            "SELECT 1 FROM sqlite_master WHERE type='table' AND name='speaking_pref'",
            null
        ).use { it.moveToFirst() }

    fun keepRecordings(db: SQLiteDatabase?): Boolean {
        if (db == null || !hasTable(db)) return false
        return db.rawQuery(
            "SELECT value FROM speaking_pref WHERE name=?",
            arrayOf(KEY_KEEP_RECORDINGS)
        ).use { cursor ->
            if (!cursor.moveToFirst()) false
            else cursor.getString(0) in setOf("1", "true", "yes")
        }
    }

    fun setKeepRecordings(db: SQLiteDatabase, enabled: Boolean) {
        if (!hasTable(db)) return
        db.execSQL(
            "INSERT OR REPLACE INTO speaking_pref(name, value) VALUES(?, ?)",
            arrayOf(KEY_KEEP_RECORDINGS, if (enabled) "1" else "0")
        )
    }
}

object SpeakingRecordingStorage {
    private const val TMP_DIR = "speaking_tmp"
    // Shared across screen instances, including Activity recreation during WAV finalization.
    private val activeFiles = ConcurrentHashMap.newKeySet<File>()

    internal fun protect(file: File) { activeFiles.add(file) }
    internal fun unprotect(file: File) { activeFiles.remove(file) }

    fun tempDir(context: Context): File = File(context.cacheDir, TMP_DIR)

    fun newTempWavFile(context: Context, activityId: String): File {
        val dir = tempDir(context)
        if (!dir.exists()) dir.mkdirs()
        val safeId = activityId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(dir, "rec_${safeId}_${UUID.randomUUID()}.wav")
    }

    /**
     * Removes temporary recordings from cacheDir/speaking_tmp unless the user has explicitly
     * opted into local retention via `speaking_pref` (`keep_recordings` = 1).
     */
    fun cleanupTempRecordings(context: Context, keepRecordings: Boolean = false): Int {
        if (keepRecordings) return 0
        val dir = tempDir(context)
        if (!dir.exists()) return 0
        var deleted = 0
        dir.listFiles()?.forEach { file ->
            if (file !in activeFiles && file.isFile && file.delete()) {
                deleted++
            }
        }
        return deleted
    }

    fun cleanupTempRecordings(context: Context, db: SQLiteDatabase?): Int =
        cleanupTempRecordings(context, SpeakingPreferences.keepRecordings(db))

    fun deleteFileQuietly(file: File?) {
        if (file != null && file !in activeFiles) {
            runCatching { file.delete() }
        }
    }
}

class VoiceRecorder(context: Context) {
    enum class State { Idle, Recording, Stopping }

    private companion object {
        const val MAX_DURATION_MS = 120_000L
        const val MAX_SAMPLES = WavAudioFormat.SAMPLE_RATE_HZ * MAX_DURATION_MS / 1000
    }

    // This work must finish even when the composable has already been disposed.
    private val io = CoroutineScope(Dispatchers.IO)
    private val _state = MutableStateFlow(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private val appContext = context.applicationContext

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private var recordingJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null

    private var activeFile: File? = null

    fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    @Synchronized
    @SuppressLint("MissingPermission")
    fun startRecording(activityId: String): File? {
        when (_state.value) {
            State.Recording -> return activeFile
            State.Stopping -> return null
            State.Idle -> Unit
        }
        if (!hasRecordPermission()) {
            _lastError.value = "Permissão de microfone não concedida."
            return null
        }
        stopPlayback()
        _lastError.value = null

        val minBufBytes = AudioRecord.getMinBufferSize(
            WavAudioFormat.SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufBytes <= 0) {
            _lastError.value = "Hardware de gravação indisponível neste dispositivo."
            return null
        }
        val bufferBytes = maxOf(minBufBytes * 2, 4096)
        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                WavAudioFormat.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes
            )
        }.getOrNull()

        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder?.release()
            _lastError.value = "Não foi possível iniciar o microfone."
            return null
        }

        val outFile = try {
            SpeakingRecordingStorage.newTempWavFile(appContext, activityId)
        } catch (_: Exception) {
            recorder.release()
            _lastError.value = "Não foi possível criar o arquivo de áudio."
            return null
        }
        activeFile?.let(SpeakingRecordingStorage::unprotect)
        SpeakingRecordingStorage.protect(outFile)
        activeFile = outFile
        _durationMs.value = 0L
        _amplitude.value = 0f
        _state.value = State.Recording
        _isRecording.value = true
        recordingJob = io.launch { capture(recorder, outFile, bufferBytes) }
        return outFile
    }

    private suspend fun capture(recorder: AudioRecord, file: File, bufferBytes: Int) {
        var samples = 0L
        try {
            val shortBuf = ShortArray(bufferBytes / 2)
            val byteBuf = ByteBuffer.allocate(bufferBytes).order(ByteOrder.LITTLE_ENDIAN)
            val pcm = byteBuf.asShortBuffer()
            RandomAccessFile(file, "rw").use { output ->
                output.write(ByteArray(WavAudioFormat.HEADER_SIZE_BYTES))
                if (_state.value == State.Recording) {
                    recorder.startRecording()
                    check(recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                }
                val started = SystemClock.elapsedRealtime()
                while (_state.value == State.Recording && samples < MAX_SAMPLES &&
                    SystemClock.elapsedRealtime() - started < MAX_DURATION_MS
                ) {
                    val count = minOf(shortBuf.size, (MAX_SAMPLES - samples).toInt())
                    val read = recorder.read(shortBuf, 0, count, AudioRecord.READ_NON_BLOCKING)
                    if (read < 0) {
                        _lastError.value = "Falha na leitura do microfone."
                        break
                    }
                    if (read == 0) {
                        delay(20)
                        continue
                    }
                    pcm.clear()
                    pcm.put(shortBuf, 0, read)
                    output.write(byteBuf.array(), 0, read * 2)
                    samples += read
                    val (rms, _) = WavAudioFormat.computeRmsAndPeak(shortBuf, read)
                    _amplitude.value = WavAudioFormat.normalizedAmplitude(rms)
                    _durationMs.value = samples * 1000L / WavAudioFormat.SAMPLE_RATE_HZ
                }
                stopRecording()
                WavAudioFormat.writeWavHeader(output, samples * 2)
            }
        } catch (_: Exception) {
            _lastError.value = "Erro ao gravar o áudio local."
            samples = 0
        } finally {
            stopRecording()
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
            if (samples == 0L) runCatching { file.delete() }
            _amplitude.value = 0f
            _state.value = State.Idle
        }
    }

    /** Requests a stop. The file is ready for playback only after the worker publishes Idle. */
    @Synchronized
    fun stopRecording(): File? {
        if (_state.value == State.Recording) {
            _state.value = State.Stopping
            _isRecording.value = false
        }
        return activeFile
    }

    fun playRecording(file: File, speed: Float = 1f, onError: () -> Unit = {}) {
        stopPlayback()
        if (_state.value != State.Idle || !file.exists() || file.length() <= WavAudioFormat.HEADER_SIZE_BYTES) {
            onError()
            return
        }
        fun fail() {
            stopPlayback()
            onError()
        }
        try {
            val player = EmbeddedSpeech.filePlayer(file)
            mediaPlayer = player
            player.setOnPreparedListener { prepared ->
                if (mediaPlayer !== prepared) return@setOnPreparedListener
                runCatching {
                    prepared.playbackParams = PlaybackParams().allowDefaults().setSpeed(speed)
                    if (!prepared.isPlaying) prepared.start()
                    _isPlaying.value = true
                }.onFailure { fail() }
            }
            player.setOnCompletionListener { if (mediaPlayer === it) stopPlayback() }
            player.setOnErrorListener { failed, _, _ ->
                if (mediaPlayer === failed) fail()
                true
            }
            player.prepareAsync()
        } catch (_: Exception) {
            fail()
        }
    }

    fun stopPlayback() {
        val player = mediaPlayer
        mediaPlayer = null
        _isPlaying.value = false
        runCatching { player?.release() }
    }

    @Synchronized
    internal fun finishAttempt(keepRecordings: Boolean) {
        val file = stopRecording()
        stopPlayback()
        activeFile = null
        val writer = recordingJob
        recordingJob = null
        if (file != null) io.launch {
            writer?.join()
            SpeakingRecordingStorage.unprotect(file)
            if (!keepRecordings) SpeakingRecordingStorage.deleteFileQuietly(file)
        }
    }

    fun release() = finishAttempt(keepRecordings = true)
}
