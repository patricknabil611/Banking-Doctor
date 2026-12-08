package com.example.domain.model

data class SavedScanReport(
    val id: Long,
    val report: ScanReport
)

data class ScanComparison(
    val fixedChecks: List<CheckResult>,
    val newIssues: List<CheckResult>,
    val persistentIssueCount: Int
) {
    companion object {
        fun compare(current: ScanReport, previous: ScanReport?): ScanComparison? {
            if (previous == null) return null
            val previousById = previous.results.associateBy { it.id }

            val fixed = mutableListOf<CheckResult>()
            val newIssues = mutableListOf<CheckResult>()
            var persistent = 0

            for (curr in current.results) {
                val prev = previousById[curr.id] ?: continue
                val wasIssue = prev.status == CheckStatus.FAIL || prev.status == CheckStatus.WARNING
                val isIssue = curr.status == CheckStatus.FAIL || curr.status == CheckStatus.WARNING

                when {
                    wasIssue && curr.status == CheckStatus.PASS -> fixed.add(curr)
                    prev.status == CheckStatus.PASS && isIssue -> newIssues.add(curr)
                    wasIssue && isIssue -> persistent++
                }
            }

            return ScanComparison(
                fixedChecks = fixed,
                newIssues = newIssues,
                persistentIssueCount = persistent
            )
        }
    }
}
