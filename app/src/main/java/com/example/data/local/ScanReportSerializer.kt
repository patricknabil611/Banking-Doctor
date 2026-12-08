package com.example.data.local

import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.FixAction
import com.example.domain.model.FlaggedApp
import com.example.domain.model.RiskLevel
import com.example.domain.model.SubCheckItem
import org.json.JSONArray
import org.json.JSONObject

object ScanReportSerializer {

    fun encodeResults(results: List<CheckResult>): String {
        val array = JSONArray()
        for (result in results) {
            val obj = JSONObject().apply {
                put("id", result.id)
                put("title", result.title)
                put("description", result.description)
                put("status", result.status.name)
                put("riskLevel", result.riskLevel.name)
                put("fixInstructions", result.fixInstructions)
                put("noQuickFixReason", result.noQuickFixReason ?: JSONObject.NULL)
                put("failedDeviceIntegrity", result.failedDeviceIntegrity)
                put("fixAction", encodeFixAction(result.fixAction) ?: JSONObject.NULL)

                val appsArr = JSONArray()
                for (app in result.flaggedApps) {
                    appsArr.put(
                        JSONObject().apply {
                            put("appName", app.appName)
                            put("packageName", app.packageName)
                            put("detail", app.detail ?: JSONObject.NULL)
                            put("fixLabel", app.fixLabel)
                            put("fixSettingsAction", app.fixSettingsAction ?: JSONObject.NULL)
                            put("fixUsesPackageUri", app.fixUsesPackageUri)
                            put("manualSettingsPath", app.manualSettingsPath)
                            put("allowUninstall", app.allowUninstall)
                        }
                    )
                }
                put("flaggedApps", appsArr)

                val subsArr = JSONArray()
                for (sub in result.subResults) {
                    subsArr.put(
                        JSONObject().apply {
                            put("label", sub.label)
                            put("value", sub.value)
                            put("status", sub.status.name)
                        }
                    )
                }
                put("subResults", subsArr)
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun decodeResults(json: String): List<CheckResult> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val status = CheckStatus.entries.firstOrNull {
                        it.name == obj.optString("status")
                    } ?: CheckStatus.UNKNOWN
                    val riskLevel = RiskLevel.entries.firstOrNull {
                        it.name == obj.optString("riskLevel")
                    } ?: RiskLevel.LOW

                    val flaggedApps = buildList {
                        val appsArr = obj.optJSONArray("flaggedApps")
                        if (appsArr != null) {
                            for (j in 0 until appsArr.length()) {
                                val appObj = appsArr.optJSONObject(j) ?: continue
                                add(
                                    FlaggedApp(
                                        appName = appObj.optString("appName"),
                                        packageName = appObj.optString("packageName"),
                                        detail = appObj.optNullableString("detail"),
                                        fixLabel = appObj.optString("fixLabel", "Fix"),
                                        fixSettingsAction = appObj.optNullableString("fixSettingsAction"),
                                        fixUsesPackageUri = appObj.optBoolean("fixUsesPackageUri", false),
                                        manualSettingsPath = appObj.optString("manualSettingsPath", "Settings → Apps"),
                                        allowUninstall = appObj.optBoolean("allowUninstall", false)
                                    )
                                )
                            }
                        }
                    }

                    val subResults = buildList {
                        val subsArr = obj.optJSONArray("subResults")
                        if (subsArr != null) {
                            for (j in 0 until subsArr.length()) {
                                val subObj = subsArr.optJSONObject(j) ?: continue
                                val subStatus = CheckStatus.entries.firstOrNull {
                                    it.name == subObj.optString("status")
                                } ?: CheckStatus.UNKNOWN
                                add(
                                    SubCheckItem(
                                        label = subObj.optString("label"),
                                        value = subObj.optString("value"),
                                        status = subStatus
                                    )
                                )
                            }
                        }
                    }

                    add(
                        CheckResult(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            description = obj.optString("description"),
                            status = status,
                            riskLevel = riskLevel,
                            fixAction = decodeFixAction(obj.optJSONObject("fixAction")),
                            fixInstructions = obj.optString("fixInstructions"),
                            flaggedApps = flaggedApps,
                            subResults = subResults,
                            noQuickFixReason = obj.optNullableString("noQuickFixReason"),
                            failedDeviceIntegrity = obj.optBoolean("failedDeviceIntegrity", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeFixAction(action: FixAction?): JSONObject? = when (action) {
        is FixAction.OpenSettings -> JSONObject().apply {
            put("type", "open_settings")
            put("label", action.label)
            put("settingsAction", action.settingsAction)
            put("manualPath", action.manualPath)
            put("packageName", action.packageName ?: JSONObject.NULL)
        }
        is FixAction.OpenPlayIntegritySettings -> JSONObject().apply {
            put("type", "open_play_integrity_settings")
            put("label", action.label)
        }
        null -> null
    }

    private fun decodeFixAction(obj: JSONObject?): FixAction? {
        if (obj == null) return null
        return when (obj.optString("type")) {
            "open_settings" -> FixAction.OpenSettings(
                label = obj.optString("label", "Fix"),
                settingsAction = obj.optString("settingsAction"),
                manualPath = obj.optString("manualPath"),
                packageName = obj.optNullableString("packageName")
            )
            "open_play_integrity_settings" -> FixAction.OpenPlayIntegritySettings(
                label = obj.optString("label", "Configure")
            )
            else -> null
        }
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
}
