package br.app.lingo.feature.speaking

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

data class AsrModelInfo(
    val courseId: String,
    val directory: File,
    val modelName: String,
    val sizeBytes: Long
)

data class AsrResult(
    val transcript: String,
    val latencyMs: Long,
    val engineLabel: String
)

sealed interface AsrState {
    data object Unavailable : AsrState
    data class NoModel(val courseId: String) : AsrState
    data class Ready(val model: AsrModelInfo) : AsrState
    data class Failed(val reason: String) : AsrState
}

interface OfflineAsrEngine {
    val label: String
    val runtimeAvailable: Boolean
    fun stateFor(courseId: String): AsrState
    fun installedModel(courseId: String): AsrModelInfo?
    fun importModelZip(courseId: String, zipUri: Uri): Result<AsrModelInfo>
    fun removeModel(courseId: String): Boolean
    suspend fun transcribeWav(courseId: String, wavFile: File): Result<AsrResult>
}

class LocalSafOfflineAsrEngine(
    private val context: Context,
    override val runtimeAvailable: Boolean = detectVoskRuntime()
) : OfflineAsrEngine {

    private val appContext = context.applicationContext

    override val label: String = "Reconhecimento experimental · modelo local opcional"

    fun modelsRoot(): File = File(appContext.filesDir, "asr_models")

    fun courseModelDir(courseId: String): File {
        require(courseId in setOf("en", "es")) { "Curso inválido para ASR: $courseId" }
        return File(modelsRoot(), courseId)
    }

    override fun installedModel(courseId: String): AsrModelInfo? {
        if (courseId !in setOf("en", "es")) return null
        val dir = courseModelDir(courseId)
        if (!dir.exists() || !dir.isDirectory) return null
        val root = resolveModelRoot(dir) ?: return null
        val sizeBytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        if (sizeBytes <= 0L) return null
        return AsrModelInfo(
            courseId = courseId,
            directory = root,
            modelName = root.name,
            sizeBytes = sizeBytes
        )
    }

    override fun stateFor(courseId: String): AsrState {
        if (!runtimeAvailable) return AsrState.Unavailable
        val model = installedModel(courseId) ?: return AsrState.NoModel(courseId)
        return AsrState.Ready(model)
    }

    override fun importModelZip(courseId: String, zipUri: Uri): Result<AsrModelInfo> = runCatching {
        val targetDir = courseModelDir(courseId)
        if (targetDir.exists()) targetDir.deleteRecursively()
        targetDir.mkdirs()

        val canonicalTarget = targetDir.canonicalPath + File.separator
        var extractedFiles = 0
        var totalExtractedBytes = 0L
        val maxExtractedBytes = 250L * 1024L * 1024L // 250 MB safety cap

        val stream = appContext.contentResolver.openInputStream(zipUri)
            ?: error("Não foi possível abrir o arquivo selecionado.")

        stream.use { raw ->
            ZipInputStream(BufferedInputStream(raw)).use { zis ->
                val buffer = ByteArray(8192)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val destFile = File(targetDir, entry.name)
                    val canonicalDest = destFile.canonicalPath
                    if (!canonicalDest.startsWith(canonicalTarget)) {
                        error("Arquivo ZIP inválido (caminho inseguro): ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        destFile.mkdirs()
                    } else {
                        destFile.parentFile?.mkdirs()
                        FileOutputStream(destFile).use { fos ->
                            while (true) {
                                val read = zis.read(buffer)
                                if (read <= 0) break
                                totalExtractedBytes += read
                                if (totalExtractedBytes > maxExtractedBytes) {
                                    error("Modelo excede o limite de tamanho permitido offline.")
                                }
                                fos.write(buffer, 0, read)
                            }
                        }
                        extractedFiles++
                    }
                    zis.closeEntry()
                }
            }
        }

        if (extractedFiles == 0) {
            targetDir.deleteRecursively()
            error("O arquivo ZIP não contém arquivos de modelo.")
        }
        installedModel(courseId) ?: run {
            targetDir.deleteRecursively()
            error("Estrutura de modelo local não reconhecida no ZIP.")
        }
    }

    override fun removeModel(courseId: String): Boolean {
        val dir = courseModelDir(courseId)
        return if (dir.exists()) dir.deleteRecursively() else false
    }

    override suspend fun transcribeWav(courseId: String, wavFile: File): Result<AsrResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!runtimeAvailable) {
                    error("Motor experimental offline não incluído neste pacote. Use a comparação manual lado a lado.")
                }
                val modelInfo = installedModel(courseId)
                    ?: error("Nenhum modelo local instalado para '$courseId'.")
                if (!wavFile.exists() || wavFile.length() <= WavAudioFormat.HEADER_SIZE_BYTES) {
                    error("Gravação de áudio vazia ou ausente.")
                }
                val startNs = System.nanoTime()
                val transcript = runReflectiveVosk(modelInfo.directory, wavFile)
                val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
                AsrResult(
                    transcript = transcript,
                    latencyMs = latencyMs,
                    engineLabel = label
                )
            }
        }

    private fun resolveModelRoot(dir: File): File? {
        val children = dir.listFiles().orEmpty()
        val hasDirectModelFiles = children.any { it.name in setOf("am", "conf", "graph", "final.mdl") }
        if (hasDirectModelFiles) return dir
        return children.firstOrNull { child ->
            child.isDirectory && child.listFiles().orEmpty().any {
                it.name in setOf("am", "conf", "graph", "final.mdl")
            }
        }
    }

    private fun runReflectiveVosk(modelDir: File, wavFile: File): String {
        val modelClass = Class.forName("org.vosk.Model")
        val recognizerClass = Class.forName("org.vosk.Recognizer")
        val model = modelClass.getConstructor(String::class.java).newInstance(modelDir.absolutePath)
        try {
            val recognizer = recognizerClass
                .getConstructor(modelClass, Float::class.javaPrimitiveType)
                .newInstance(model, WavAudioFormat.SAMPLE_RATE_HZ.toFloat())
            try {
                val acceptMethod = recognizerClass.getMethod(
                    "acceptWaveForm",
                    ByteArray::class.java,
                    Int::class.javaPrimitiveType
                )
                val finalResultMethod = recognizerClass.getMethod("getFinalResult")
                FileInputStream(wavFile).use { fis ->
                    val header = ByteArray(WavAudioFormat.HEADER_SIZE_BYTES)
                    fis.read(header)
                    val chunk = ByteArray(4096)
                    while (true) {
                        val read = fis.read(chunk)
                        if (read <= 0) break
                        acceptMethod.invoke(recognizer, chunk, read)
                    }
                }
                val jsonText = finalResultMethod.invoke(recognizer) as? String ?: "{}"
                return JSONObject(jsonText).optString("text", "").trim()
            } finally {
                runCatching { recognizerClass.getMethod("close").invoke(recognizer) }
            }
        } finally {
            runCatching { modelClass.getMethod("close").invoke(model) }
        }
    }

    companion object {
        fun detectVoskRuntime(): Boolean =
            runCatching {
                Class.forName("org.vosk.Model")
                Class.forName("org.vosk.Recognizer")
                true
            }.getOrDefault(false)
    }
}
