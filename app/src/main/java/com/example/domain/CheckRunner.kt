package com.example.domain

import android.content.Context
import com.example.domain.model.CheckResult

interface CheckRunner {
    suspend fun run(context: Context): CheckResult
}
