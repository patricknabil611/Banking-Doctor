package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.checks.CheckRegistry
import com.example.data.checks.PlayIntegrityCheck
import com.example.data.integrity.HttpPlayIntegrityVerdictDecoder
import com.example.data.integrity.PlayIntegrityVerdict
import com.example.domain.CheckRunner
import com.example.domain.ScanEngine
import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.RiskLevel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Banking Doctor`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Banking Doctor", appName)
    }

    @Test
    fun `scan engine prioritizes device integrity failure first in mostLikelyCause`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val deviceIntegrityFail = PlayIntegrityCheck.buildResultFromVerdict(
            PlayIntegrityVerdict(
                meetsBasicIntegrity = true,
                meetsDeviceIntegrity = false,
                meetsStrongIntegrity = false,
                appRecognitionVerdict = "PLAY_RECOGNIZED",
                appLicensingVerdict = "LICENSED"
            )
        )
        val runners = listOf(
            fakeRunner("dev_opts", CheckStatus.FAIL, RiskLevel.HIGH, delayMs = 300L),
            object : CheckRunner {
                override suspend fun run(context: Context): CheckResult {
                    delay(300L)
                    return deviceIntegrityFail
                }
            },
            fakeRunner("pass_low", CheckStatus.PASS, RiskLevel.LOW, delayMs = 300L)
        )
        val engine = ScanEngine(runners = runners, dispatcher = dispatcher, clock = { 123456L })

        val report = engine.runScan(context)

        assertEquals(CheckStatus.FAIL, report.overallStatus)
        assertEquals(PlayIntegrityCheck.CHECK_ID, report.mostLikelyCause?.id)
        assertTrue(report.mostLikelyCause?.failedDeviceIntegrity == true)
        assertEquals(PlayIntegrityCheck.CHECK_ID, report.results.first().id)
        assertTrue("Expected parallel execution (~300ms), got ${currentTime}ms", currentTime < 600L)
    }

    @Test
    fun `play integrity parser decodes Basic Device Strong and optional verdicts`() {
        val json = """
            {
              "tokenPayloadExternal": {
                "deviceIntegrity": {
                  "deviceRecognitionVerdict": [
                    "MEETS_BASIC_INTEGRITY",
                    "MEETS_DEVICE_INTEGRITY"
                  ]
                },
                "appIntegrity": {
                  "appRecognitionVerdict": "PLAY_RECOGNIZED"
                },
                "accountDetails": {
                  "appLicensingVerdict": "LICENSED"
                }
              }
            }
        """.trimIndent()

        val verdict = HttpPlayIntegrityVerdictDecoder.parseVerdictJson(json)
        assertNotNull(verdict)
        assertTrue(verdict!!.meetsBasicIntegrity)
        assertTrue(verdict.meetsDeviceIntegrity)
        assertFalse(verdict.meetsStrongIntegrity)
        assertEquals("PLAY_RECOGNIZED", verdict.appRecognitionVerdict)
        assertEquals("LICENSED", verdict.appLicensingVerdict)

        val result = PlayIntegrityCheck.buildResultFromVerdict(verdict)
        assertEquals(CheckStatus.WARNING, result.status)
        assertEquals(5, result.subResults.size)
        assertTrue(result.description.contains("missing recent security patch"))
    }

    @Test
    fun `default registry runs all 12 real checks safely`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = ScanEngine(
            runners = CheckRegistry.createDefaultRunners(),
            dispatcher = dispatcher
        )

        val report = engine.runScan(context)

        assertEquals(12, report.results.size)
        assertEquals(12, report.results.map { it.id }.toSet().size)
    }

    private fun fakeRunner(
        id: String,
        status: CheckStatus,
        riskLevel: RiskLevel,
        delayMs: Long
    ): CheckRunner = object : CheckRunner {
        override suspend fun run(context: Context): CheckResult {
            delay(delayMs)
            return CheckResult(
                id = id,
                title = "Check $id",
                description = "Description $id",
                status = status,
                riskLevel = riskLevel,
                fixAction = null,
                fixInstructions = "1. Step one"
            )
        }
    }
}
