package com.norgrove.tend.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

enum class SleepAccess { UNAVAILABLE, NEEDS_UPDATE, NOT_GRANTED, GRANTED }

/**
 * Reads sleep sessions from Health Connect, and nothing else. Used to find the wake time:
 * the most recent session that ended after 4:00 this morning.
 */
@Singleton
class SleepReader @Inject constructor(@ApplicationContext private val context: Context) {
    companion object {
        val READ_SLEEP = HealthPermission.getReadPermission(SleepSessionRecord::class)
        const val READ_IN_BACKGROUND = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND
        val PERMISSIONS = setOf(READ_SLEEP, READ_IN_BACKGROUND)

        /** A session must end after this to count as last night's sleep. */
        val EARLIEST_WAKE: LocalTime = LocalTime.of(4, 0)

        /** After this, a session ending is a nap, not waking up. No data by then: no row. */
        val LATEST_WAKE: LocalTime = LocalTime.of(11, 0)

        fun permissionContract() = PermissionController.createRequestPermissionResultContract()
    }

    fun status(): Int = HealthConnectClient.getSdkStatus(context)

    private fun client(): HealthConnectClient? =
        if (status() == HealthConnectClient.SDK_AVAILABLE) HealthConnectClient.getOrCreate(context) else null

    suspend fun access(): SleepAccess = when (status()) {
        HealthConnectClient.SDK_UNAVAILABLE -> SleepAccess.UNAVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> SleepAccess.NEEDS_UPDATE
        else -> {
            val granted = runCatching { client()?.permissionController?.getGrantedPermissions().orEmpty() }.getOrDefault(emptySet())
            if (READ_SLEEP in granted) SleepAccess.GRANTED else SleepAccess.NOT_GRANTED
        }
    }

    /** This morning's wake time, or null. No guessing. */
    suspend fun wakeTime(date: LocalDate, zone: ZoneId, now: Instant): Instant? {
        val c = client() ?: return null
        if (access() != SleepAccess.GRANTED) return null
        val from = date.atTime(EARLIEST_WAKE).atZone(zone).toInstant()
        val until = minOf(date.atTime(LATEST_WAKE).atZone(zone).toInstant(), now)
        if (!until.isAfter(from)) return null
        // Sessions that started up to a day earlier, so a long night is still found.
        val request = ReadRecordsRequest(
            recordType = SleepSessionRecord::class,
            timeRangeFilter = TimeRangeFilter.between(from.minusSeconds(24 * 3600), until),
        )
        val sessions = runCatching { c.readRecords(request).records }.getOrDefault(emptyList())
        return sessions.map { it.endTime }.filter { !it.isBefore(from) && !it.isAfter(until) }.maxOrNull()
    }
}
