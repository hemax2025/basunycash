package com.example.data.repository

import android.os.Build
import com.example.core.security.IsoDateUtils
import com.example.core.security.TokenStorage
import com.example.data.local.DeviceDao
import com.example.data.local.DeviceEntity
import com.example.data.remote.DeviceUpsertDto
import com.example.data.remote.SupabaseClientProvider
import com.example.domain.model.DeviceInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DeviceRepository(
    private val deviceDao: DeviceDao,
    private val clientProvider: SupabaseClientProvider,
    private val tokenStorage: TokenStorage,
) {
    val devicesFlow: Flow<List<DeviceInfo>> = deviceDao.observeDevices()
        .map { list -> list.map { it.toDomain() } }

    val onlineDevicesCountFlow: Flow<Int> = deviceDao.observeOnlineCount()

    fun currentDeviceName(): String {
        val manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        val model = Build.MODEL
        return if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model"
    }

    suspend fun registerOrHeartbeat(isOnline: Boolean = true): Boolean {
        val userId = tokenStorage.getUserId() ?: return false
        val now = System.currentTimeMillis()
        val identifier = tokenStorage.getOrCreateDeviceIdentifier()
        val localId = tokenStorage.getRemoteDeviceId() ?: identifier

        // Update local cache for the signed-in user
        deviceDao.upsert(
            DeviceEntity(
                id = localId,
                userId = userId,
                deviceName = currentDeviceName(),
                deviceIdentifier = identifier,
                lastSeenAtMillis = now,
                isOnline = isOnline,
            )
        )

        if (!clientProvider.isConfigured || !tokenStorage.isSignedIn()) {
            return false
        }

        return try {
            val response = clientProvider.api.upsertDevice(
                DeviceUpsertDto(
                    userId = userId,
                    deviceName = currentDeviceName(),
                    deviceIdentifier = identifier,
                    lastSeenAt = IsoDateUtils.toIsoUtc(now),
                    isOnline = isOnline,
                )
            )
            val saved = response.body()?.firstOrNull()
            if (response.isSuccessful && saved != null) {
                tokenStorage.saveRemoteDeviceId(saved.id)
                refreshDevicesFromRemote()
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun refreshDevicesFromRemote() {
        if (!clientProvider.isConfigured || !tokenStorage.isSignedIn()) return
        try {
            val response = clientProvider.api.getDevices()
            val remote = response.body()
            if (response.isSuccessful && remote != null) {
                val now = System.currentTimeMillis()
                val entities = remote.map { dto ->
                    val lastSeenMillis = IsoDateUtils.parseIsoToMillis(dto.lastSeenAt)
                    // Consider online if heartbeat was within the last 5 minutes
                    val effectivelyOnline = dto.isOnline && (now - lastSeenMillis) <= 5 * 60_000L
                    DeviceEntity(
                        id = dto.id,
                        userId = dto.userId,
                        deviceName = dto.deviceName,
                        deviceIdentifier = dto.deviceIdentifier,
                        lastSeenAtMillis = lastSeenMillis,
                        isOnline = effectivelyOnline,
                    )
                }
                deviceDao.upsertAll(entities)
            }
        } catch (_: Exception) {
        }
    }
}
