package com.example.domain

import android.content.Context
import com.example.data.checks.CheckDescriptor
import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.RiskLevel
import com.example.domain.model.ScanReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class ScanEngine(
    private val runners: List<CheckRunner>,
    private val descriptors: List<CheckDescriptor> = emptyList(),
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val runnerByCheckId = ConcurrentHashMap<String, CheckRunner>().apply {
        descriptors.forEach { put(it.id, it.runner) }
    }

    val checkCount: Int
        get() = if (descriptors.isNotEmpty()) descriptors.size else runners.size

    fun enabledCheckCount(disabledCheckIds: Set<String>): Int =
        if (descriptors.isNotEmpty()) {
            descriptors.count { it.id !in disabledCheckIds }
        } else {
            runners.size
        }

    suspend fun runScan(
        context: Context,
        disabledCheckIds: Set<String> = emptySet()
    ): ScanReport = coroutineScope {
        val activeRunners = if (descriptors.isNotEmpty()) {
            descriptors.filter { it.id !in disabledCheckIds }.map { it.runner }
        } else {
            runners
        }

        val results = activeRunners.mapIndexed { index, runner ->
            async(dispatcher) {
                executeRunnerSafely(runner, context, index).also { result ->
                    runnerByCheckId[result.id] = runner
                }
            }
        }.awaitAll()

        buildReport(results)
    }

    suspend fun runSingleCheck(context: Context, checkId: String): CheckResult? {
        val runner = runnerByCheckId[checkId] ?: return null
        return withContext(dispatcher) {
            executeRunnerSafely(runner, context, -1)
        }
    }

    fun buildReport(results: List<CheckResult>): ScanReport {
        val sortedResults = sortByPriority(results)
        val overallStatus = calculateOverallStatus(sortedResults)
        return ScanReport(
            timestamp = clock(),
            results = sortedResults,
            overallStatus = overallStatus
        )
    }

    private suspend fun executeRunnerSafely(
        runner: CheckRunner,
        context: Context,
        index: Int
    ): CheckResult = try {
        runner.run(context)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        CheckResult(
            id = "check_error_$index",
            title = "Diagnostic Check Unavailable",
            description = "This check encountered an unexpected error while running: ${e.message ?: "unknown error"}.",
            status = CheckStatus.UNKNOWN,
            riskLevel = RiskLevel.LOW,
            fixAction = null,
            fixInstructions = "1. Try running Re-scan.\n2. If the issue persists, confirm your Android system software is up to date."
        )
    }

    private fun calculateOverallStatus(results: List<CheckResult>): CheckStatus {
        if (results.isEmpty()) return CheckStatus.UNKNOWN
        return when {
            results.any { it.status == CheckStatus.FAIL } -> CheckStatus.FAIL
            results.any { it.status == CheckStatus.WARNING } -> CheckStatus.WARNING
            results.any { it.status == CheckStatus.UNKNOWN } -> CheckStatus.UNKNOWN
            else -> CheckStatus.PASS
        }
    }

    companion object {
        fun fromDescriptors(
            descriptors: List<CheckDescriptor>,
            dispatcher: CoroutineDispatcher = Dispatchers.Default,
            clock: () -> Long = { System.currentTimeMillis() }
        ): ScanEngine = ScanEngine(
            runners = descriptors.map { it.runner },
            descriptors = descriptors,
            dispatcher = dispatcher,
            clock = clock
        )

        /**
         * Sorts results strictly by priority:
         * Device integrity FAIL first -> FAIL (HIGH) -> FAIL (MEDIUM/LOW) -> WARNING -> UNKNOWN -> PASS last.
         */
        fun sortByPriority(results: List<CheckResult>): List<CheckResult> =
            results.sortedWith(
                compareBy<CheckResult> { if (it.failedDeviceIntegrity) 0 else 1 }
                    .thenBy { statusOrder(it.status) }
                    .thenBy { riskOrder(it.riskLevel) }
            )

        private fun statusOrder(status: CheckStatus): Int = when (status) {
            CheckStatus.FAIL -> 0
            CheckStatus.WARNING -> 1
            CheckStatus.UNKNOWN -> 2
            CheckStatus.PASS -> 3
        }

        private fun riskOrder(risk: RiskLevel): Int = when (risk) {
            RiskLevel.HIGH -> 0
            RiskLevel.MEDIUM -> 1
            RiskLevel.LOW -> 2
        }
    }
}
