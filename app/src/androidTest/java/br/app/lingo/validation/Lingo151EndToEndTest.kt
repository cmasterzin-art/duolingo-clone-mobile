package br.app.lingo.validation

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.lingo.core.LingoDb
import br.app.lingo.core.LocalBackup
import br.app.lingo.domain.adventures.AdventureCatalog
import br.app.lingo.domain.adventures.AdventureTurnRecord
import br.app.lingo.feature.adventures.AdventureProgressStore
import br.app.lingo.feature.speaking.AsrConfidence
import br.app.lingo.feature.speaking.LocalSafOfflineAsrEngine
import br.app.lingo.feature.speaking.WavAudioFormat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class Lingo151EndToEndTest {
    private val files = SyntheticDatabase()
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun tearDown() = files.close()

    @Test
    fun backupV4PreservesAdventureProgressAndInterruptedSessionAcrossRestore() {
        val cafe = AdventureCatalog.byId("adv-en-cafe")!!
        val hotel = AdventureCatalog.byId("adv-en-hotel")!!
        val exportedBytes: ByteArray

        LingoDb(context, files.name()).use { helper ->
            val db = helper.writableDatabase
            assertEquals(7, db.version)
            AdventureProgressStore.markCompleted(db, cafe)
            AdventureProgressStore.saveSession(
                db = db,
                scenario = hotel,
                currentNodeId = "n2",
                history = listOf(
                    AdventureTurnRecord("n1", "Welcome!", "Yes, I have a reservation.", "res", "Confirmar reserva", false)
                )
            )
            val baos = ByteArrayOutputStream()
            LocalBackup.export(db, baos)
            exportedBytes = baos.toByteArray()
        }

        // Restore into a completely fresh database and verify exact roundtrip
        val restoredName = files.name()
        LingoDb(context, restoredName).use { helper ->
            val db = helper.writableDatabase
            val doc = LocalBackup.read(ByteArrayInputStream(exportedBytes))
            LocalBackup.restore(db, doc)

            assertTrue("adv-en-cafe" in AdventureProgressStore.completedIds(db))
            val resumed = AdventureProgressStore.loadSession(db, "adv-en-hotel")
            assertNotNull("Interrupted adventure session must survive backup/restore", resumed)
            assertEquals("n2", resumed!!.currentNodeId)
            assertEquals(1, resumed.history.size)
            assertEquals("Yes, I have a reservation.", resumed.history.first().userResponse)
        }
    }

    @Test
    fun atomicModelImportPreservesExistingValidModelWhenCorruptOrUnsafeZipFails() {
        val engine = LocalSafOfflineAsrEngine(context)
        engine.removeModel("en")
        try {
            // 1. Install a structurally valid dummy Vosk model zip
            val validZip = File(context.cacheDir, "valid_dummy_vosk.zip")
            ZipOutputStream(FileOutputStream(validZip)).use { zos ->
                zos.putNextEntry(ZipEntry("dummy-model/am/final.mdl")); zos.write(ByteArray(32) { 1 }); zos.closeEntry()
                zos.putNextEntry(ZipEntry("dummy-model/conf/model.conf")); zos.write("ok".toByteArray()); zos.closeEntry()
                zos.putNextEntry(ZipEntry("dummy-model/graph/HCLr.fst")); zos.write(ByteArray(16) { 2 }); zos.closeEntry()
            }
            val ok = engine.importModelZipFile("en", validZip)
            assertTrue("Valid structural zip should install", ok.isSuccess)
            val originalName = engine.installedModel("en")!!.modelName

            // 2. Attempt malformed zip without Vosk structure -> must fail AND preserve original model!
            val badZip = File(context.cacheDir, "bad_vosk.zip")
            ZipOutputStream(FileOutputStream(badZip)).use { zos ->
                zos.putNextEntry(ZipEntry("random/readme.txt")); zos.write("nope".toByteArray()); zos.closeEntry()
            }
            val badRes = engine.importModelZipFile("en", badZip)
            assertTrue("Malformed zip must fail", badRes.isFailure)
            assertEquals("Previous valid model must remain intact", originalName, engine.installedModel("en")?.modelName)

            // 3. Attempt zip-slip path traversal -> must fail AND preserve original model!
            val slipZip = File(context.cacheDir, "slip_vosk.zip")
            ZipOutputStream(FileOutputStream(slipZip)).use { zos ->
                zos.putNextEntry(ZipEntry("../evil.txt")); zos.write("x".toByteArray()); zos.closeEntry()
            }
            val slipRes = engine.importModelZipFile("en", slipZip)
            assertTrue("Zip-slip must fail", slipRes.isFailure)
            assertEquals(originalName, engine.installedModel("en")?.modelName)
        } finally {
            engine.removeModel("en")
        }
    }

    @Test
    fun realVoskEndToEndRecognitionOnAndroidWhenOfficialModelsAreStaged() = runBlocking {
        val enZip = File("/data/local/tmp/vosk-model-small-en-us-0.15.zip")
        val esZip = File("/data/local/tmp/vosk-model-small-es-0.42.zip")
        if (!enZip.exists() || !esZip.exists()) {
            Log.i("Lingo151ASR", "Official Vosk ZIPs not staged in /data/local/tmp; skipping heavy model test.")
            return@runBlocking
        }
        val engine = LocalSafOfflineAsrEngine(context)
        assertTrue("Vosk native runtime must be present in APK", engine.runtimeAvailable)
        try {
            assertTrue(engine.importModelZipFile("en", enZip).isSuccess)
            assertTrue(engine.importModelZipFile("es", esZip).isSuccess)

            // 1. Silence WAV -> must return LOW confidence / empty without crashing
            val silenceWav = File(context.cacheDir, "silence_test.wav")
            val pcmZero = ByteArray(WavAudioFormat.SAMPLE_RATE_HZ * 2) // 1 second silence
            RandomAccessFile(silenceWav, "rw").use { raf ->
                raf.write(WavAudioFormat.buildWavHeader(pcmZero.size.toLong()))
                raf.write(pcmZero)
            }
            val silRes = engine.transcribeWav("en", silenceWav).getOrThrow()
            assertEquals(AsrConfidence.LOW, silRes.confidence)
            assertTrue(silRes.transcript.isBlank())

            // 2. Real Android decode + Vosk transcription of 3 of the 13 previously divergent EN M4A clips
            val sampleAssets = listOf(
                "speech/en/7640c8ecfdc9206c4fe73c7a.m4a" to "next in line please how can i help",
                "speech/en/493fe5eff86aa847d4344d09.m4a" to "let me see your boarding pass",
                "speech/en/ff52586f5cee69e675c1a3ab.m4a" to "welcome do you have a reservation with us"
            )
            for ((assetPath, expected) in sampleAssets) {
                val wav = decodeAssetM4aTo16kWav(assetPath)
                val res = engine.transcribeWav("en", wav).getOrThrow()
                Log.i("Lingo151ASR", "EN [$assetPath] -> '${res.transcript}' (${res.latencyMs}ms, conf=${res.averageConfidence})")
                assertTrue("Expected non-empty EN transcript for $assetPath", res.transcript.isNotBlank())
                // Verify core words match the expected text of the previously divergent clip
                val expectedWords = expected.split(' ').toSet()
                val gotWords = res.transcript.lowercase().split(' ').toSet()
                val overlap = expectedWords.intersect(gotWords).size
                assertTrue("Expected strong word overlap for $assetPath, got '${res.transcript}'", overlap >= expectedWords.size / 2)
                wav.delete()
            }
        } finally {
            engine.releaseCachedModels()
            engine.removeModel("en")
            engine.removeModel("es")
        }
    }

    private fun decodeAssetM4aTo16kWav(assetPath: String): File {
        val afd = context.assets.openFd(assetPath)
        val extractor = MediaExtractor()
        extractor.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) { trackIndex = i; format = f; break }
        }
        require(trackIndex >= 0 && format != null)
        extractor.selectTrack(trackIndex)
        val srcRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        codec.configure(format, null, null, 0)
        codec.start()

        val pcmOut = ByteArrayOutputStream()
        val info = MediaCodec.BufferInfo()
        var sawInputEos = false
        var sawOutputEos = false
        while (!sawOutputEos) {
            if (!sawInputEos) {
                val inIdx = codec.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    val buf = codec.getInputBuffer(inIdx)!!
                    val sz = extractor.readSampleData(buf, 0)
                    if (sz < 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        sawInputEos = true
                    } else {
                        codec.queueInputBuffer(inIdx, 0, sz, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val outIdx = codec.dequeueOutputBuffer(info, 10_000)
            if (outIdx >= 0) {
                val buf = codec.getOutputBuffer(outIdx)!!
                val chunk = ByteArray(info.size)
                buf.position(info.offset)
                buf.get(chunk)
                pcmOut.write(chunk)
                codec.releaseOutputBuffer(outIdx, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) sawOutputEos = true
            }
        }
        codec.stop(); codec.release(); extractor.release(); afd.close()

        // Linear resample from srcRate (24000 Hz) to 16000 Hz mono 16-bit PCM
        val rawBytes = pcmOut.toByteArray()
        val srcSamples = ShortArray(rawBytes.size / 2)
        ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(srcSamples)
        val dstCount = (srcSamples.size.toLong() * WavAudioFormat.SAMPLE_RATE_HZ / srcRate).toInt()
        val dstBytes = ByteArray(dstCount * 2)
        val dstBuf = ByteBuffer.wrap(dstBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until dstCount) {
            val pos = i.toDouble() * srcRate / WavAudioFormat.SAMPLE_RATE_HZ
            val idx = pos.toInt().coerceIn(0, srcSamples.lastIndex)
            dstBuf.putShort(srcSamples[idx])
        }
        val outWav = File(context.cacheDir, "decoded_${System.nanoTime()}.wav")
        RandomAccessFile(outWav, "rw").use { raf ->
            raf.write(WavAudioFormat.buildWavHeader(dstBytes.size.toLong()))
            raf.write(dstBytes)
        }
        return outWav
    }
}
