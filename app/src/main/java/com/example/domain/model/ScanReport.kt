package com.example.domain.model

data class ScanReport(
    val timestamp: Long,
    val results: List<CheckResult>,
    val overallStatus: CheckStatus
) {
    val passCount: Int
        get() = results.count { it.status == CheckStatus.PASS }

    val warningCount: Int
        get() = results.count { it.status == CheckStatus.WARNING }

    val failCount: Int
        get() = results.count { it.status == CheckStatus.FAIL }

    val unknownCount: Int
        get() = results.count { it.status == CheckStatus.UNKNOWN }

    /**
     * Most likely cause of banking app rejection:
     * 1. Play Integrity Device integrity failure always takes top priority.
     * 2. Otherwise, the highest-risk failed check (FAIL + HIGH first, then MEDIUM, then LOW).
     */
    val mostLikelyCause: CheckResult?
        get() = results.firstOrNull { it.failedDeviceIntegrity }
            ?: results
                .filter { it.status == CheckStatus.FAIL }
                .minByOrNull { riskPriority(it.riskLevel) }

    private fun riskPriority(riskLevel: RiskLevel): Int = when (riskLevel) {
        RiskLevel.HIGH -> 0
        RiskLevel.MEDIUM -> 1
        RiskLevel.LOW -> 2
    }
}
