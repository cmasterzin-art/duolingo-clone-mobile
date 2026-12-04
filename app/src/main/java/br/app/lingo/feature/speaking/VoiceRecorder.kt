package br.app.lingo.feature.speaking

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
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

    fun tempDir(context: Context): File = File(context.cacheDir, TMP_DIR)

    fun newTempWavFile(context: Context, activityId: String): File {
        val dir = tempDir(context)
        if (!dir.exists()) dir.mkdirs()
        val safeId = activityId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(dir, "rec_${safeId}_${System.currentTimeMillis()}.wav")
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
            if (file.isFile && file.delete()) {
                deleted++
            }
        }
        return deleted
    }

    fun cleanupTempRecordings(context: Context, db: SQLiteDatabase?): Int =
        cleanupTempRecordings(context, SpeakingPreferences.keepRecordings(db))

    fun deleteFileQuietly(file: File?) {
        if (file != null && file.exists()) {
            runCatching { file.delete() }
        }
    }
}

class VoiceRecorder(private val context: Context) {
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

    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    private var mediaPlayer: MediaPlayer? = null

    @Volatile
    private var activeFile: File? = null

    fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun startRecording(activityId: String): File? {
        if (_isRecording.value) return activeFile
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

        val outFile = SpeakingRecordingStorage.newTempWavFile(appContext, activityId)
        activeFile = outFile
        audioRecord = recorder
        _durationMs.value = 0L
        _amplitude.value = 0f
        _isRecording.value = true

        val thread = Thread({
            var totalPcmBytes = 0L
            val startedAt = System.currentTimeMillis()
            val shortBuf = ShortArray(bufferBytes / 2)
            val byteBuf = ByteArray(bufferBytes)
            var raf: RandomAccessFile? = null
            try {
                raf = RandomAccessFile(outFile, "rw")
                raf.write(ByteArray(WavAudioFormat.HEADER_SIZE_BYTES))
                recorder.startRecording()
                while (_isRecording.value) {
                    val readShorts = recorder.read(shortBuf, 0, shortBuf.size)
                    if (readShorts > 0) {
                        for (i in 0 until readShorts) {
                            val s = shortBuf[i].toInt()
                            byteBuf[i * 2] = (s and 0xFF).toByte()
                            byteBuf[i * 2 + 1] = ((s ushr 8) and 0xFF).toByte()
                        }
                        val bytesWritten = readShorts * 2
                        raf.write(byteBuf, 0, bytesWritten)
                        totalPcmBytes += bytesWritten
                        val (rms, _) = WavAudioFormat.computeRmsAndPeak(shortBuf, readShorts)
                        _amplitude.value = WavAudioFormat.normalizedAmplitude(rms)
                        _durationMs.value = System.currentTimeMillis() - startedAt
                    }
                }
                WavAudioFormat.writeWavHeader(raf, totalPcmBytes)
            } catch (_: Exception) {
                _lastError.value = "Erro ao gravar o áudio local."
            } finally {
                runCatching { raf?.close() }
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                audioRecord = null
                _isRecording.value = false
                _amplitude.value = 0f
            }
        }, "lingo-voice-recorder")
        recordingThread = thread
        thread.start()
        return outFile
    }

    fun stopRecording(): File? {
        if (!_isRecording.value) return activeFile
        _isRecording.value = false
        runCatching { recordingThread?.join(1_500L) }
        recordingThread = null
        return activeFile
    }

    fun playRecording(file: File, speed: Float = 1f, onError: () -> Unit = {}) {
        stopPlayback()
        if (!file.exists() || file.length() <= WavAudioFormat.HEADER_SIZE_BYTES) {
            onError()
            return
        }
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnPreparedListener { prepared ->
                    runCatching {
                        prepared.playbackParams = PlaybackParams().allowDefaults().setSpeed(speed)
                        _isPlaying.value = true
                        if (!prepared.isPlaying) prepared.start()
                    }.onFailure {
                        _isPlaying.value = false
                        onError()
                    }
                }
                setOnCompletionListener { _isPlaying.value = false }
                setOnErrorListener { _, _, _ ->
                    _isPlaying.value = false
                    onError()
                    true
                }
            }
            mediaPlayer = player
            player.prepareAsync()
        } catch (_: Exception) {
            _isPlaying.value = false
            onError()
        }
    }

    fun stopPlayback() {
        _isPlaying.value = false
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
    }

    fun release() {
        stopRecording()
        stopPlayback()
    }
}
