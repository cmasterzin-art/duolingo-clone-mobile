package br.app.lingo.validation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.lingo.core.LingoDb
import br.app.lingo.feature.speaking.AsrState
import br.app.lingo.feature.speaking.LocalSafOfflineAsrEngine
import br.app.lingo.feature.speaking.SpeakingPreferences
import br.app.lingo.feature.speaking.SpeakingRecordingStorage
import br.app.lingo.feature.speaking.WavAudioFormat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class SpeakingLabInstrumentedTest {
    private val dbName = "lingo-speaking-qa-${UUID.randomUUID()}.db"
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var helper: LingoDb

    @Before
    fun openDb() {
        helper = LingoDb(context, dbName)
        SpeakingRecordingStorage.cleanupTempRecordings(context, keepRecordings = false)
    }

    @After
    fun tearDown() {
        SpeakingRecordingStorage.cleanupTempRecordings(context, keepRecordings = false)
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun tempRecordingsAreDeletedByDefaultAndPreservedOnlyOnOptIn() {
        val db = helper.writableDatabase
        assertFalse(SpeakingPreferences.keepRecordings(db))

        val tmpFile = SpeakingRecordingStorage.newTempWavFile(context, "speak-en-01")
        tmpFile.writeBytes(WavAudioFormat.buildWavHeader(0L))
        assertTrue(tmpFile.exists())

        val deletedCount = SpeakingRecordingStorage.cleanupTempRecordings(context, db)
        assertTrue(deletedCount >= 1)
        assertFalse("Temp recording must be deleted by default", tmpFile.exists())

        SpeakingPreferences.setKeepRecordings(db, true)
        assertTrue(SpeakingPreferences.keepRecordings(db))

        val keptFile = SpeakingRecordingStorage.newTempWavFile(context, "speak-es-01")
        keptFile.writeBytes(WavAudioFormat.buildWavHeader(0L))
        assertEquals(0, SpeakingRecordingStorage.cleanupTempRecordings(context, db))
        assertTrue("Opted-in recording should be preserved", keptFile.exists())

        SpeakingPreferences.setKeepRecordings(db, false)
        assertFalse(SpeakingPreferences.keepRecordings(db))
        assertTrue(SpeakingRecordingStorage.cleanupTempRecordings(context, db) >= 1)
        assertFalse(keptFile.exists())
    }

    @Test
    fun offlineAsrEngineDegradesGracefullyWhenUnavailableOrUnloaded() {
        val unavailableEngine = LocalSafOfflineAsrEngine(context, runtimeAvailable = false)
        assertEquals(AsrState.Unavailable, unavailableEngine.stateFor("en"))
        assertEquals(AsrState.Unavailable, unavailableEngine.stateFor("es"))
        assertNull(unavailableEngine.installedModel("en"))

        val fakeWav = File(context.cacheDir, "asr_probe.wav").apply {
            writeBytes(WavAudioFormat.buildWavHeader(160L) + ByteArray(160))
        }
        try {
            val resultUnavailable = runBlocking { unavailableEngine.transcribeWav("en", fakeWav) }
            assertTrue(resultUnavailable.isFailure)

            val unloadedEngine = LocalSafOfflineAsrEngine(context, runtimeAvailable = true)
            unloadedEngine.removeModel("en")
            assertEquals(AsrState.NoModel("en"), unloadedEngine.stateFor("en"))
            val resultNoModel = runBlocking { unloadedEngine.transcribeWav("en", fakeWav) }
            assertTrue(resultNoModel.isFailure)
        } finally {
            fakeWav.delete()
        }
    }

    @Test
    fun appManifestDoesNotRequestInternetPermission() {
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(
            "Offline app must never declare INTERNET permission",
            Manifest.permission.INTERNET in requested
        )
    }
}
