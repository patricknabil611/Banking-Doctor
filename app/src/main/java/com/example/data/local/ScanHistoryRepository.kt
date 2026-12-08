package com.example.data.local

import com.example.domain.model.CheckStatus
import com.example.domain.model.SavedScanReport
import com.example.domain.model.ScanReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ScanHistoryRepository(private val dao: ScanReportDao) {

    val allReportsFlow: Flow<List<SavedScanReport>> = dao.getAllReports().map { entities ->
        entities.map { entity ->
            val overallStatus = CheckStatus.entries.firstOrNull {
                it.name == entity.overallStatus
            } ?: CheckStatus.UNKNOWN
            SavedScanReport(
                id = entity.id,
                report = ScanReport(
                    timestamp = entity.timestamp,
                    results = ScanReportSerializer.decodeResults(entity.resultsJson),
                    overallStatus = overallStatus
                )
            )
        }
    }

    suspend fun saveReport(report: ScanReport): Long {
        val entity = ScanReportEntity(
            timestamp = report.timestamp,
            overallStatus = report.overallStatus.name,
            resultsJson = ScanReportSerializer.encodeResults(report.results)
        )
        return dao.insertReport(entity)
    }

    suspend fun updateReport(id: Long, report: ScanReport) {
        val entity = ScanReportEntity(
            id = id,
            timestamp = report.timestamp,
            overallStatus = report.overallStatus.name,
            resultsJson = ScanReportSerializer.encodeResults(report.results)
        )
        dao.updateReport(entity)
    }

    suspend fun deleteReport(id: Long) {
        dao.deleteReportById(id)
    }

    suspend fun clearAll() {
        dao.deleteAllReports()
    }
}
