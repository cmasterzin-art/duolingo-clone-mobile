package br.app.lingo.feature.speaking

import android.content.Context
import android.net.Uri
import br.app.lingo.domain.learning.PedagogicalGrader
import br.app.lingo.domain.learning.normalizedAnswer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream

data class AsrModelInfo(
    val courseId: String,
    val directory: File,
    val modelName: String,
    val sizeBytes: Long
)

enum class AsrConfidence(val labelPt: String) {
    HIGH("Confiança alta do reconhecedor"),
    MEDIUM("Confiança moderada do reconhecedor"),
    LOW("Baixa confiança do reconhecedor"),
    UNKNOWN("Confiança não informada")
}

data class AsrWordConfidence(
    val word: String,
    val confidence: Double
)

data class AsrResult(
    val transcript: String,
    val latencyMs: Long,
    val engineLabel: String,
    val confidence: AsrConfidence = AsrConfidence.UNKNOWN,
    val averageConfidence: Double? = null,
    val wordConfidences: List<AsrWordConfidence> = emptyList(),
    val lowConfidenceWarning: String? = null
)

data class SpokenComparisonAssessment(
    val transcript: String,
    val matchedReference: Boolean,
    val comparison: TextComparisonResult,
    val confidence: AsrConfidence,
    val lowConfidence: Boolean,
    val feedbackPt: String
)

sealed interface AsrState {
    data object Unavailable : AsrState
    data class NoModel(val courseId: String) : AsrState
    data class Ready(val model: AsrModelInfo) : AsrState
    data class Failed(val reason: String) : AsrState
}

/**
 * Pure JVM parser for Vosk JSON output (with optional word-level confidence from setWords(true)).
 * Reports ONLY text recognition confidence—never phonetic or pronunciation scores.
 */
object VoskJsonParser {
    const val LOW_CONFIDENCE_THRESHOLD = 0.65
    const val HIGH_CONFIDENCE_THRESHOLD = 0.85

    data class ParsedOutput(
        val text: String,
        val words: List<AsrWordConfidence>,
        val averageConfidence: Double?,
        val confidence: AsrConfidence,
        val warning: String?
    )

    private val textRegex = Regex(""""text"\s*:\s*"((?:[^"\\]|\\.)*)"""")
    private val resultItemRegex = Regex("""\{[^{}]*"conf"\s*:\s*([0-9.eE+-]+)[^{}]*"word"\s*:\s*"((?:[^"\\]|\\.)*)"[^{}]*\}|\{[^{}]*"word"\s*:\s*"((?:[^"\\]|\\.)*)"[^{}]*"conf"\s*:\s*([0-9.eE+-]+)[^{}]*\}""")

    fun parse(jsonText: String): ParsedOutput {
        val text = textRegex.find(jsonText)?.groupValues?.get(1)
            ?.replace("\\\"", "\"")?.replace("\\\\", "\\")?.trim().orEmpty()
        val words = buildList {
            resultItemRegex.findAll(jsonText).forEach { m ->
                val confStr = m.groupValues[1].ifEmpty { m.groupValues[4] }
                val wordStr = m.groupValues[2].ifEmpty { m.groupValues[3] }.trim()
                val c = confStr.toDoubleOrNull()
                if (wordStr.isNotEmpty() && c != null && !c.isNaN()) {
                    add(AsrWordConfidence(wordStr, c.coerceIn(0.0, 1.0)))
                }
            }
        }
        val avg = if (words.isNotEmpty()) words.map { it.confidence }.average() else null
        val confidence = when {
            text.isBlank() -> AsrConfidence.LOW
            avg == null -> AsrConfidence.UNKNOWN
            avg >= HIGH_CONFIDENCE_THRESHOLD -> AsrConfidence.HIGH
            avg >= LOW_CONFIDENCE_THRESHOLD -> AsrConfidence.MEDIUM
            else -> AsrConfidence.LOW
        }
        val warning = when {
            text.isBlank() -> "Nenhuma fala foi reconhecida com clareza. Tente aproximar o microfone, reproduzir sua gravação ou responder por escrito."
            confidence == AsrConfidence.LOW -> "O reconhecedor offline teve baixa confiança nesta transcrição. Isso pode ser ruído ou limite do motor — ouça sua gravação ou tente novamente/por escrito."
            else -> null
        }
        return ParsedOutput(text, words, avg, confidence, warning)
    }

    /**
     * Compares an ASR transcript against a reference phrase and valid alternatives.
     * Never penalizes recognizer errors and never fabricates a pronunciation grade.
     */
    fun assessTranscript(
        courseId: String,
        reference: String,
        alternatives: List<String>,
        asrResult: AsrResult
    ): SpokenComparisonAssessment {
        val transcript = asrResult.transcript.trim()
        val comparison = TextComparison.compare(reference, transcript)
        val lowConf = transcript.isBlank() || asrResult.confidence == AsrConfidence.LOW
        val allRefs = (listOf(reference) + alternatives).filter { it.isNotBlank() }
        val exactOrVariant = transcript.isNotBlank() && allRefs.any { ref ->
            val normRef = normalizedAnswer(ref)
            val normHyp = normalizedAnswer(transcript)
            normRef == normHyp || PedagogicalGrader.equivalent(courseId, normRef, normHyp)
        }
        val feedback = when {
            transcript.isBlank() ->
                "O reconhecedor não captou texto suficiente. Ouça sua gravação, tente falar novamente ou alterne para resposta escrita."
            exactOrVariant ->
                "Transcrição compatível com a frase esperada. (Comparação textual offline — não é avaliação fonética.)"
            lowConf ->
                "Baixa confiança na transcrição (“$transcript”). Você pode ouvir sua gravação, repetir sem penalidade ou usar o teclado."
            else ->
                "Transcrição captada: “$transcript”. Compare palavra por palavra com a referência ou responda por escrito se o reconhecedor errou."
        }
        return SpokenComparisonAssessment(
            transcript = transcript,
            matchedReference = exactOrVariant,
            comparison = comparison,
            confidence = asrResult.confidence,
            lowConfidence = lowConf,
            feedbackPt = feedback
        )
    }
}

interface OfflineAsrEngine {
    val label: String
    val runtimeAvailable: Boolean
    fun stateFor(courseId: String): AsrState
    fun installedModel(courseId: String): AsrModelInfo?
    fun availableSpaceBytes(): Long = Long.MAX_VALUE
    fun importModelZip(courseId: String, zipUri: Uri): Result<AsrModelInfo>
    fun importModelZip(courseId: String, zipUri: Uri, onProgress: (Float) -> Unit): Result<AsrModelInfo> =
        importModelZip(courseId, zipUri)
    fun removeModel(courseId: String): Boolean
    suspend fun transcribeWav(courseId: String, wavFile: File): Result<AsrResult>
    fun releaseCachedModels() {}
}

class LocalSafOfflineAsrEngine(
    private val context: Context,
    override val runtimeAvailable: Boolean = detectVoskRuntime()
) : OfflineAsrEngine {

    private val appContext = context.applicationContext
    private val cachedModels = ConcurrentHashMap<String, Any>()

    override val label: String = "Speaking Engine 2.1 · Vosk offline (modelo local opcional)"

    fun modelsRoot(): File = File(appContext.filesDir, "asr_models")

    override fun availableSpaceBytes(): Long = runCatching {
        modelsRoot().apply { if (!exists()) mkdirs() }.usableSpace
    }.getOrDefault(0L)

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

    override fun importModelZip(courseId: String, zipUri: Uri): Result<AsrModelInfo> =
        importModelZip(courseId, zipUri) {}

    override fun importModelZip(courseId: String, zipUri: Uri, onProgress: (Float) -> Unit): Result<AsrModelInfo> = runCatching {
        val minRequiredBytes = 90L * 1024L * 1024L
        if (availableSpaceBytes() in 1L until minRequiredBytes) {
            error("Espaço insuficiente em disco. Libere pelo menos 90 MB antes de importar o modelo.")
        }
        val stream = appContext.contentResolver.openInputStream(zipUri)
            ?: error("Não foi possível abrir o arquivo selecionado.")
        stream.use { raw ->
            importModelFromStreamAtomic(courseId, raw, onProgress)
        }
    }

    fun importModelZipFile(courseId: String, zipFile: File, onProgress: (Float) -> Unit = {}): Result<AsrModelInfo> = runCatching {
        require(zipFile.isFile && zipFile.length() > 0L) { "Arquivo ZIP de modelo ausente ou vazio." }
        FileInputStream(zipFile).use { raw ->
            importModelFromStreamAtomic(courseId, raw, onProgress)
        }
    }

    /**
     * Stages extraction into a temporary sibling directory, validates structure, and swaps atomically
     * ONLY on success so any previously installed valid model is preserved on failure.
     */
    private fun importModelFromStreamAtomic(
        courseId: String,
        raw: java.io.InputStream,
        onProgress: (Float) -> Unit
    ): AsrModelInfo {
        val root = modelsRoot().apply { if (!exists()) mkdirs() }
        val targetDir = courseModelDir(courseId)
        val stagingDir = File(root, "${courseId}_staging_${java.util.UUID.randomUUID()}")
        val backupDir = File(root, "${courseId}_backup_${java.util.UUID.randomUUID()}")
        stagingDir.mkdirs()

        try {
            val canonicalStaging = stagingDir.canonicalPath + File.separator
            var extractedFiles = 0
            var totalExtractedBytes = 0L
            val maxExtractedBytes = 250L * 1024L * 1024L
            val estimatedModelBytes = 70f * 1024f * 1024f

            ZipInputStream(BufferedInputStream(raw)).use { zis ->
                val buffer = ByteArray(8192)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val destFile = File(stagingDir, entry.name)
                    val canonicalDest = destFile.canonicalPath
                    if (!canonicalDest.startsWith(canonicalStaging)) {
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
                                    error("Modelo excede o limite de tamanho permitido offline (250 MB).")
                                }
                                fos.write(buffer, 0, read)
                            }
                        }
                        extractedFiles++
                        onProgress((totalExtractedBytes / estimatedModelBytes).coerceIn(0.05f, 0.92f))
                    }
                    zis.closeEntry()
                }
            }

            if (extractedFiles == 0) {
                error("O arquivo ZIP não contém arquivos de modelo.")
            }
            if (resolveModelRoot(stagingDir) == null) {
                error("Estrutura de modelo Vosk inválida (esperado am/, conf/ e graph/ ou final.mdl).")
            }

            // Atomic swap preserving previous valid model if rename fails
            evictCachedModel(courseId)
            val hadPrevious = targetDir.exists()
            if (hadPrevious) {
                if (!targetDir.renameTo(backupDir)) {
                    error("Não foi possível preparar a substituição segura do modelo anterior.")
                }
            }
            if (!stagingDir.renameTo(targetDir)) {
                if (hadPrevious && backupDir.exists()) backupDir.renameTo(targetDir)
                error("Não foi possível ativar o novo modelo; modelo anterior preservado.")
            }
            if (backupDir.exists()) backupDir.deleteRecursively()
            onProgress(1f)
            return installedModel(courseId)
                ?: error("Falha ao validar o modelo instalado após a extração.")
        } catch (t: Throwable) {
            runCatching { if (stagingDir.exists()) stagingDir.deleteRecursively() }
            if (!targetDir.exists() && backupDir.exists()) {
                runCatching { backupDir.renameTo(targetDir) }
            }
            throw t
        }
    }

    override fun removeModel(courseId: String): Boolean {
        evictCachedModel(courseId)
        val dir = courseModelDir(courseId)
        return if (dir.exists()) dir.deleteRecursively() else false
    }

    override fun releaseCachedModels() {
        cachedModels.keys.toList().forEach { evictCachedModel(it) }
    }

    private fun evictCachedModel(courseId: String) {
        val removed = cachedModels.remove(courseId) ?: return
        runCatching { removed.javaClass.getMethod("close").invoke(removed) }
    }

    override suspend fun transcribeWav(courseId: String, wavFile: File): Result<AsrResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!runtimeAvailable) {
                    error("Motor offline não disponível neste ambiente. Use a resposta escrita ou comparação manual.")
                }
                val modelInfo = installedModel(courseId)
                    ?: error("Nenhum modelo local instalado para '$courseId'. Importe um modelo Vosk via SAF ou responda por escrito.")
                if (!wavFile.exists() || wavFile.length() <= WavAudioFormat.HEADER_SIZE_BYTES) {
                    error("Gravação de áudio vazia ou ausente.")
                }
                val startNs = System.nanoTime()
                val rawJson = runReflectiveVosk(courseId, modelInfo.directory, wavFile)
                val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
                val parsed = VoskJsonParser.parse(rawJson)
                AsrResult(
                    transcript = parsed.text,
                    latencyMs = latencyMs,
                    engineLabel = label,
                    confidence = parsed.confidence,
                    averageConfidence = parsed.averageConfidence,
                    wordConfidences = parsed.words,
                    lowConfidenceWarning = parsed.warning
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

    private fun getOrLoadModel(courseId: String, modelDir: File, modelClass: Class<*>): Any =
        cachedModels.computeIfAbsent(courseId) {
            modelClass.getConstructor(String::class.java).newInstance(modelDir.absolutePath)
        }

    private fun runReflectiveVosk(courseId: String, modelDir: File, wavFile: File): String {
        val modelClass = Class.forName("org.vosk.Model")
        val recognizerClass = Class.forName("org.vosk.Recognizer")
        val model = getOrLoadModel(courseId, modelDir, modelClass)
        val recognizer = recognizerClass
            .getConstructor(modelClass, Float::class.javaPrimitiveType)
            .newInstance(model, WavAudioFormat.SAMPLE_RATE_HZ.toFloat())
        try {
            // Enable word-level confidence reporting when supported by the Vosk runtime
            runCatching {
                recognizerClass.getMethod("setWords", Boolean::class.javaPrimitiveType)
                    .invoke(recognizer, true)
            }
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
            return finalResultMethod.invoke(recognizer) as? String ?: "{}"
        } finally {
            runCatching { recognizerClass.getMethod("close").invoke(recognizer) }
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
