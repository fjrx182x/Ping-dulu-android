package com.example.domain.repository

import com.example.domain.model.WorklogData

interface WorklogRepository {
    suspend fun getMonthlyWorklog(month: String): Result<WorklogData>
    suspend fun requestShortLivedPrintToken(month: String): String? = null
}
