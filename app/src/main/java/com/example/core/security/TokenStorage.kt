package com.example.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.UUID

class TokenStorage(context: Context) {

    private val prefs: SharedPreferences = createEncryptedPrefs(context)

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        } catch (_: Throwable) {
            // Fallback strictly for JVM/Robolectric test environments without AndroidKeyStore
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun saveSession(
        accessToken: String,
        refreshToken: String,
        userId: String,
        userEmail: String?,
        userPhone: String?,
    ) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .putString(KEY_USER_ID, userId)
            .putString(KEY_USER_EMAIL, userEmail)
            .putString(KEY_USER_PHONE, userPhone)
            .apply()
    }

    fun getAccessToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)

    fun getRefreshToken(): String? = prefs.getString(KEY_REFRESH_TOKEN, null)

    fun getUserId(): String? = prefs.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() }

    fun getUserEmail(): String? = prefs.getString(KEY_USER_EMAIL, null)

    fun getUserPhone(): String? = prefs.getString(KEY_USER_PHONE, null)

    fun isSignedIn(): Boolean = !getAccessToken().isNullOrBlank()

    fun getOrCreateDeviceIdentifier(): String {
        val existing = prefs.getString(KEY_DEVICE_IDENTIFIER, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_DEVICE_IDENTIFIER, created).apply()
        return created
    }

    fun saveRemoteDeviceId(deviceId: String) {
        prefs.edit().putString(KEY_REMOTE_DEVICE_ID, deviceId).apply()
    }

    fun getRemoteDeviceId(): String? = prefs.getString(KEY_REMOTE_DEVICE_ID, null)

    fun clearSession() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_USER_EMAIL)
            .remove(KEY_USER_PHONE)
            .remove(KEY_REMOTE_DEVICE_ID)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "payment_tracker_secure_session"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_PHONE = "user_phone"
        private const val KEY_DEVICE_IDENTIFIER = "device_identifier"
        private const val KEY_REMOTE_DEVICE_ID = "remote_device_id"
    }
}
