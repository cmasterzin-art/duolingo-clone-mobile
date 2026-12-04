package br.app.lingo.validation

import br.app.lingo.feature.speaking.TextComparison
import br.app.lingo.feature.speaking.TextComparisonResult
import br.app.lingo.feature.speaking.VoiceRecorder
import br.app.lingo.feature.speaking.WavAudioFormat
import br.app.lingo.feature.speaking.WordMatch
import br.app.lingo.feature.speaking.WordStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.HexFormat
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SpeakingLabTest {
    @Test
    fun textComparisonAlignsRecognizedOmittedDifferentAndExtraWords() {
        val exact = TextComparison.compare("Good morning, Ana!", "good morning ana")
        assertEquals(3, exact.recognizedCount)
        assertEquals(0, exact.omittedCount)
        assertEquals(0, exact.differentCount)
        assertEquals(0, exact.extraCount)
        assertTrue(exact.matches.all { it.status == WordStatus.RECOGNIZED })

        val omitted = TextComparison.compare("I am from Brazil", "I from Brazil")
        assertEquals(3, omitted.recognizedCount)
        assertEquals(1, omitted.omittedCount)
        assertEquals(WordStatus.OMITTED, omitted.matches[1].status)
        assertEquals("am", omitted.matches[1].word)

        val different = TextComparison.compare("I live near work", "I leave near work")
        assertEquals(3, different.recognizedCount)
        assertEquals(1, different.differentCount)
        assertEquals(WordStatus.DIFFERENT, different.matches[1].status)
        assertEquals("live", different.matches[1].word)
        assertEquals("leave", different.matches[1].spokenWord)

        val extra = TextComparison.compare("See you soon", "See you very soon")
        assertEquals(3, extra.recognizedCount)
        assertEquals(1, extra.extraCount)
        assertEquals(WordStatus.EXTRA, extra.matches[2].status)
        assertEquals("very", extra.matches[2].word)
    }

    @Test
    fun textComparisonHandlesApostrophesAndHasNoFakeNumericScores() {
        val curly = TextComparison.compare("I’m ready now.", "I'm ready now")
        assertEquals(3, curly.recognizedCount)
        assertEquals(0, curly.differentCount)

        val forbiddenNames = setOf("score", "fluency", "pronunciation", "accent", "percentage", "rating")
        val resultFields = TextComparisonResult::class.java.declaredFields.map { it.name.lowercase() }
        val matchFields = WordMatch::class.java.declaredFields.map { it.name.lowercase() }
        assertTrue(resultFields.none { name -> forbiddenNames.any { it in name } })
        assertTrue(matchFields.none { name -> forbiddenNames.any { it in name } })
        assertFalse(VoiceRecorder::class.java.declaredMethods.any { m ->
            forbiddenNames.any { it in m.name.lowercase() }
        })
    }

    @Test
    fun wavHeaderAndRmsHelpersProduceValid16kMonoPcmMetadata() {
        val header = WavAudioFormat.buildWavHeader(pcmDataLength = 32_000L)
        assertEquals(44, header.size)
        val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val riff = ByteArray(4).also { buf.get(it) }.toString(Charsets.US_ASCII)
        val chunkSize = buf.int
        val wave = ByteArray(4).also { buf.get(it) }.toString(Charsets.US_ASCII)
        val fmt = ByteArray(4).also { buf.get(it) }.toString(Charsets.US_ASCII)
        val subchunk1Size = buf.int
        val audioFormat = buf.short.toInt()
        val channels = buf.short.toInt()
        val sampleRate = buf.int
        val byteRate = buf.int
        val blockAlign = buf.short.toInt()
        val bitsPerSample = buf.short.toInt()
        val data = ByteArray(4).also { buf.get(it) }.toString(Charsets.US_ASCII)
        val dataSize = buf.int

        assertEquals("RIFF", riff)
        assertEquals(32_036, chunkSize)
        assertEquals("WAVE", wave)
        assertEquals("fmt ", fmt)
        assertEquals(16, subchunk1Size)
        assertEquals(1, audioFormat)
        assertEquals(1, channels)
        assertEquals(16_000, sampleRate)
        assertEquals(32_000, byteRate)
        assertEquals(2, blockAlign)
        assertEquals(16, bitsPerSample)
        assertEquals("data", data)
        assertEquals(32_000, dataSize)

        val silence = ShortArray(160) { 0 }
        val (silRms, silPeak) = WavAudioFormat.computeRmsAndPeak(silence)
        assertEquals(0f, silRms, 1e-6f)
        assertEquals(0f, silPeak, 1e-6f)

        val tone = ShortArray(160) { idx -> if (idx % 2 == 0) 16_384 else -16_384 }
        val (toneRms, tonePeak) = WavAudioFormat.computeRmsAndPeak(tone)
        assertEquals(0.5f, toneRms, 0.01f)
        assertEquals(0.5f, tonePeak, 0.01f)
        assertTrue(WavAudioFormat.normalizedAmplitude(toneRms) in 0.9f..1.0f)
    }

    @Test
    fun audioManifestHasAtLeast600VerifiedNonClippedClips() {
        val manifestFile = listOf(
            File("src/main/assets/speech/manifest.json"),
            File("app/src/main/assets/speech/manifest.json")
        ).firstOrNull { it.isFile }
            ?: error("app/src/main/assets/speech/manifest.json not found")
        val text = manifestFile.readText(Charsets.UTF_8)

        val entriesBlock = Regex("\"entries\"\\s*:\\s*\\[(.*)\\]\\s*\\}\\s*$", RegexOption.DOT_MATCHES_ALL)
            .find(text)?.groupValues?.get(1)
            ?: error("Missing entries array in the packaged speech manifest")

        val objectMatches = Regex("\\{[^{}]*\\}").findAll(entriesBlock).map { it.value }.toList()
        assertTrue("Expected >= 600 clips in the packaged speech manifest, found ${objectMatches.size}", objectMatches.size >= 600)

        var enCount = 0
        var esCount = 0
        val shaRegex = Regex("^[0-9a-f]{64}$")
        val stemRegex = Regex("^[0-9a-f]{24}$")

        val hasher = MessageDigest.getInstance("SHA-256")
        val hex = HexFormat.of()
        objectMatches.forEach { obj ->
            fun str(key: String): String =
                Regex("\"$key\"\\s*:\\s*\"([^\"]*)\"").find(obj)?.groupValues?.get(1).orEmpty()
            fun num(key: String): Double =
                Regex("\"$key\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)").find(obj)?.groupValues?.get(1)?.toDouble() ?: -1.0

            val course = str("course")
            val stem = str("stem")
            val sha = str("file_sha256")
            val format = str("format")
            val license = str("license")
            val sampleRate = num("sample_rate").toInt()
            val durationMs = num("duration_ms")
            val peak = num("peak")
            val clipped = num("clipped_samples").toInt()

            assertTrue("Invalid course $course", course in setOf("en", "es"))
            if (course == "en") enCount++ else esCount++
            assertTrue("Invalid stem $stem", stemRegex.matches(stem))
            assertTrue("Invalid sha256 $sha", shaRegex.matches(sha))
            assertEquals("m4a", format)
            assertEquals("Apache-2.0", license)
            assertEquals(24_000, sampleRate)
            assertTrue("Duration must be > 0 for $stem", durationMs > 0.0)
            assertTrue("Clipped peak $peak in $stem", peak < 0.99)
            assertEquals("Clipped samples in $stem", 0, clipped)
            val clip = manifestFile.resolveSibling("$course/$stem.m4a")
            assertTrue("Packaged clip missing for $stem", clip.isFile)
            val digest = hasher.digest(clip.readBytes())
            assertEquals("Packaged audio digest for $stem", sha, hex.formatHex(digest))
        }

        assertTrue("Expected >= 350 EN clips, got $enCount", enCount >= 350)
        assertTrue("Expected >= 150 ES clips, got $esCount", esCount >= 150)
    }
}
