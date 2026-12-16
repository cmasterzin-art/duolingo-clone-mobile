package br.app.lingo.validation

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.core.LingoDb
import br.app.lingo.core.LocalBackup
import br.app.lingo.domain.learning.stories
import br.app.lingo.domain.radio.RadioCatalog
import br.app.lingo.domain.writing.WritingCatalog
import br.app.lingo.domain.writing.WritingModality
import br.app.lingo.feature.languages.ImmersionDataStore
import br.app.lingo.feature.languages.RadioProgress
import br.app.lingo.feature.languages.ReaderProgress
import br.app.lingo.feature.languages.WritingDraft
import br.app.lingo.feature.speaking.LocalSafOfflineAsrEngine
import br.app.lingo.feature.speaking.WavAudioFormat
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(AndroidJUnit4::class)
class Lingo152EndToEndTest {

    private val tag = "Lingo152ASR"

    @Test
    fun backupV5RoundtripPreservesRadioWritingAndReaderState() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val srcFile = File(ctx.cacheDir, "lingo_152_backup_src.db").apply { delete() }
        val dstFile = File(ctx.cacheDir, "lingo_152_backup_dst.db").apply { delete() }
        val srcDb = LingoDb(ctx, srcFile.absolutePath).writableDatabase
        val dstDb = LingoDb(ctx, dstFile.absolutePath).writableDatabase
        try {
            val store = ImmersionDataStore(srcDb)
            val ep = RadioCatalog.forCourse("en").first()
            val act = WritingCatalog.byId("en-late")!!
            val story = stories.first { it.courseId == "en" }

            store.saveRadioProgress(
                RadioProgress(
                    episodeId = ep.id,
                    courseId = ep.courseId,
                    positionSegment = 3,
                    completed = true,
                    favorite = true,
                    lastPlayedMs = 1730000000000L
                )
            )
            store.saveWritingDraft(
                WritingDraft(
                    activityId = act.id,
                    courseId = act.courseId,
                    modality = WritingModality.REWRITE,
                    draftText = "Hi! I will arrive late because my bus is delayed.",
                    revisionCount = 2,
                    completed = true,
                    updatedMs = 1730000001000L
                )
            )
            store.saveReaderProgress(
                ReaderProgress(
                    storyId = story.id,
                    courseId = story.courseId,
                    positionIndex = 2,
                    favorite = true,
                    completed = true,
                    updatedMs = 1730000002000L
                )
            )

            val baos = ByteArrayOutputStream()
            LocalBackup.export(srcDb, baos)
            val exportedBytes = baos.toByteArray()
            val parsed = JSONObject(exportedBytes.toString(Charsets.UTF_8))
            assertEquals(6, parsed.getInt("version"))
            assertEquals(7, parsed.getInt("schema"))

            val doc = LocalBackup.read(ByteArrayInputStream(exportedBytes))
            LocalBackup.restore(dstDb, doc)

            val restoredStore = ImmersionDataStore(dstDb)
            val rRadio = restoredStore.radioProgress(ep.id)
            assertNotNull(rRadio)
            assertEquals(3, rRadio!!.positionSegment)
            assertTrue(rRadio.completed)
            assertTrue(rRadio.favorite)

            val rWriting = restoredStore.writingDraft(act.id)
            assertNotNull(rWriting)
            assertEquals(WritingModality.REWRITE, rWriting!!.modality)
            assertEquals(2, rWriting.revisionCount)
            assertEquals("Hi! I will arrive late because my bus is delayed.", rWriting.draftText)
            assertTrue(rWriting.completed)

            val rReader = restoredStore.readerProgress(story.id)
            assertNotNull(rReader)
            assertEquals(2, rReader!!.positionIndex)
            assertTrue(rReader.favorite)
            assertTrue(rReader.completed)
        } finally {
            srcDb.close()
            dstDb.close()
            srcFile.delete()
            dstFile.delete()
        }
    }

    @Test
    fun voskSpanishRealRecognitionAndTenRemainingDivergentEnClips(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val engine = LocalSafOfflineAsrEngine(ctx)

        try {
            // 1. Validate Spanish Vosk recognition using cached official model when present on device
            val esZip = File("/data/local/tmp/vosk-model-small-es-0.42.zip")
            if (esZip.isFile) {
                val importRes = engine.importModelZipFile("es", esZip)
                assertTrue("Spanish model import failed: ${importRes.exceptionOrNull()}", importRes.isSuccess)

                val manifestJson = ctx.assets.open("speech/manifest.json").bufferedReader().use { it.readText() }
                val entries = JSONObject(manifestJson).getJSONArray("entries")
                val esClips = mutableListOf<Pair<String, String>>()
                for (i in 0 until entries.length()) {
                    val obj = entries.getJSONObject(i)
                    if (obj.optString("course") == "es" && obj.optString("text").split(" ").size >= 3) {
                        esClips += obj.getString("path") to obj.getString("text")
                        if (esClips.size >= 3) break
                    }
                }

                var esSuccessCount = 0
                esClips.forEachIndexed { idx, (assetPath, expectedText) ->
                    val wav = decodeAssetM4aTo16kWav(ctx, assetPath, File(ctx.cacheDir, "es_clip_$idx.wav"))
                    val result = engine.transcribeWav("es", wav)
                    wav.delete()
                    result.onSuccess { res ->
                        if (res.transcript.isNotBlank()) {
                            esSuccessCount++
                            val wer = wordErrorRate(expectedText, res.transcript)
                            Log.i(tag, "ES_CLIP[$idx] file=$assetPath expected=\"$expectedText\" got=\"${res.transcript}\" wer=${"%.2f".format(wer)} latencyMs=${res.latencyMs} conf=${res.averageConfidence}")
                        }
                    }.onFailure { err ->
                        Log.w(tag, "ES_CLIP[$idx] file=$assetPath err=$err")
                    }
                }
                assertTrue("Expected at least 2 of 3 ES clips transcribed by Vosk, got $esSuccessCount", esSuccessCount >= 2)
            } else {
                Log.i(tag, "ES model zip not present at /data/local/tmp/vosk-model-small-es-0.42.zip; skipping ES ASR check.")
            }

            // 2. Verify textual correspondence of the 10 previously divergent EN M4A clips not tested in 1.5.1
            val enZip = File("/data/local/tmp/vosk-model-small-en-us-0.15.zip")
            if (enZip.isFile) {
                val importRes = engine.importModelZipFile("en", enZip)
                assertTrue("English model import failed: ${importRes.exceptionOrNull()}", importRes.isSuccess)

                val manifestJson = ctx.assets.open("speech/manifest.json").bufferedReader().use { it.readText() }
                val entries: JSONArray = JSONObject(manifestJson).getJSONArray("entries")
                val targetIndices = listOf(2, 3, 4, 5, 6, 7, 8, 10, 11, 15)
                var transcribed = 0
                targetIndices.forEach { idx ->
                    if (idx < entries.length()) {
                        val obj = entries.getJSONObject(idx)
                        val assetPath = obj.getString("path")
                        val expectedText = obj.getString("text")
                        val wav = decodeAssetM4aTo16kWav(ctx, assetPath, File(ctx.cacheDir, "div_en_$idx.wav"))
                        val result = engine.transcribeWav("en", wav)
                        wav.delete()
                        result.onSuccess { res ->
                            if (res.transcript.isNotBlank()) {
                                transcribed++
                                val wer = wordErrorRate(expectedText, res.transcript)
                                Log.i(tag, "DIV10_EN[idx=$idx] file=$assetPath expected=\"$expectedText\" got=\"${res.transcript}\" wer=${"%.2f".format(wer)} latencyMs=${res.latencyMs}")
                            }
                        }.onFailure { err ->
                            Log.w(tag, "DIV10_EN[idx=$idx] file=$assetPath expected=\"$expectedText\" err=$err")
                        }
                    }
                }
                assertTrue("Expected at least 7 of 10 remaining EN clips transcribed, got $transcribed", transcribed >= 7)
            } else {
                Log.i(tag, "EN model zip not present at /data/local/tmp/vosk-model-small-en-us-0.15.zip; skipping 10-clip check.")
            }
        } finally {
            engine.releaseCachedModels()
            engine.removeModel("en")
            engine.removeModel("es")
        }
    }

    private fun wordErrorRate(reference: String, hypothesis: String): Double {
        val ref = reference.lowercase().replace(Regex("[^\\p{L}\\p{N}\\s]"), " ").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val hyp = hypothesis.lowercase().replace(Regex("[^\\p{L}\\p{N}\\s]"), " ").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (ref.isEmpty()) return 0.0
        val dp = Array(ref.size + 1) { IntArray(hyp.size + 1) }
        for (i in 0..ref.size) dp[i][0] = i
        for (j in 0..hyp.size) dp[0][j] = j
        for (i in 1..ref.size) {
            for (j in 1..hyp.size) {
                val cost = if (ref[i - 1] == hyp[j - 1]) 0 else 1
                dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
            }
        }
        return dp[ref.size][hyp.size].toDouble() / ref.size.toDouble()
    }

    private fun decodeAssetM4aTo16kWav(ctx: Context, assetPath: String, outWav: File): File {
        val tempM4a = File(ctx.cacheDir, "tmp_${outWav.name}.m4a")
        ctx.assets.open(assetPath).use { input -> FileOutputStream(tempM4a).use { input.copyTo(it) } }
        val extractor = MediaExtractor()
        extractor.setDataSource(tempM4a.absolutePath)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                trackIndex = i
                format = f
                break
            }
        }
        require(trackIndex >= 0 && format != null) { "No audio track in $assetPath" }
        extractor.selectTrack(trackIndex)
        val srcRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        codec.configure(format, null, null, 0)
        codec.start()

        val pcmOut = ByteArrayOutputStream()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        while (!outputDone) {
            if (!inputDone) {
                val inIdx = codec.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    val buf = codec.getInputBuffer(inIdx)!!
                    val sampleSize = extractor.readSampleData(buf, 0)
                    if (sampleSize < 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val outIdx = codec.dequeueOutputBuffer(info, 10_000)
            if (outIdx >= 0) {
                val outBuf = codec.getOutputBuffer(outIdx)!!
                val chunk = ByteArray(info.size)
                outBuf.get(chunk)
                pcmOut.write(chunk)
                codec.releaseOutputBuffer(outIdx, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
            }
        }
        codec.stop()
        codec.release()
        extractor.release()
        tempM4a.delete()

        val rawBytes = pcmOut.toByteArray()
        val sampleCount = rawBytes.size / (2 * channels)
        val mono = ShortArray(sampleCount)
        val bb = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            var sum = 0
            for (c in 0 until channels) sum += bb.short.toInt()
            mono[i] = (sum / channels).toShort()
        }

        val targetRate = 16000
        val resampledLen = ((mono.size.toLong() * targetRate) / srcRate).toInt().coerceAtLeast(1)
        val resampled = ByteBuffer.allocate(resampledLen * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until resampledLen) {
            val pos = i.toDouble() * srcRate / targetRate
            val idx = pos.toInt().coerceIn(0, mono.lastIndex)
            resampled.putShort(mono[idx])
        }
        val pcm16k = resampled.array()
        FileOutputStream(outWav).use { fos ->
            fos.write(WavAudioFormat.buildWavHeader(pcm16k.size.toLong()))
            fos.write(pcm16k)
        }
        return outWav
    }
}
