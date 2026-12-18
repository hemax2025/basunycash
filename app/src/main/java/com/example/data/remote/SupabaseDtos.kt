package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AuthPasswordRequest(
    val email: String,
    val password: String,
)

@JsonClass(generateAdapter = true)
data class AuthPhoneOtpRequest(
    val phone: String,
)

@JsonClass(generateAdapter = true)
data class AuthVerifyOtpRequest(
    val phone: String,
    val token: String,
    val type: String = "sms",
)

@JsonClass(generateAdapter = true)
data class AuthUserDto(
    val id: String,
    val email: String? = null,
    val phone: String? = null,
)

@JsonClass(generateAdapter = true)
data class AuthSessionResponse(
    @Json(name = "access_token") val accessToken: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    val user: AuthUserDto? = null,
)

@JsonClass(generateAdapter = true)
data class RefreshTokenRequest(
    @Json(name = "refresh_token") val refreshToken: String,
)

@JsonClass(generateAdapter = true)
data class AuthResendRequest(
    val type: String = "signup",
    val email: String,
)

@JsonClass(generateAdapter = true)
data class SourceAppDto(
    val id: String,
    @Json(name = "package_name") val packageName: String,
    @Json(name = "display_name") val displayName: String,
    @Json(name = "display_name_ar") val displayNameAr: String = "",
    val type: String,
    @Json(name = "parser_strategy") val parserStrategy: String = "generic",
    @Json(name = "is_active") val isActive: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class DeviceUpsertDto(
    @Json(name = "user_id") val userId: String,
    @Json(name = "device_name") val deviceName: String,
    @Json(name = "device_identifier") val deviceIdentifier: String,
    @Json(name = "last_seen_at") val lastSeenAt: String,
    @Json(name = "is_online") val isOnline: Boolean,
)

@JsonClass(generateAdapter = true)
data class DeviceDto(
    val id: String,
    @Json(name = "user_id") val userId: String,
    @Json(name = "device_name") val deviceName: String,
    @Json(name = "device_identifier") val deviceIdentifier: String,
    @Json(name = "last_seen_at") val lastSeenAt: String,
    @Json(name = "is_online") val isOnline: Boolean,
)

@JsonClass(generateAdapter = true)
data class TransactionUpsertDto(
    val id: String,
    @Json(name = "user_id") val userId: String,
    @Json(name = "device_id") val deviceId: String?,
    @Json(name = "source_app_id") val sourceAppId: String?,
    @Json(name = "source_name") val sourceName: String,
    val amount: Double,
    val direction: String,
    val currency: String = "EGP",
    @Json(name = "counterparty_name") val counterpartyName: String?,
    @Json(name = "counterparty_phone") val counterpartyPhone: String?,
    @Json(name = "reference_no") val referenceNo: String?,
    @Json(name = "balance_after") val balanceAfter: Double?,
    val status: String,
    @Json(name = "occurred_at") val occurredAt: String,
    @Json(name = "raw_text") val rawText: String,
    @Json(name = "dedup_hash") val dedupHash: String,
)

@JsonClass(generateAdapter = true)
data class TransactionDto(
    val id: String,
    @Json(name = "user_id") val userId: String,
    @Json(name = "device_id") val deviceId: String? = null,
    @Json(name = "source_app_id") val sourceAppId: String? = null,
    @Json(name = "source_name") val sourceName: String,
    val amount: Double,
    val direction: String,
    val currency: String = "EGP",
    @Json(name = "counterparty_name") val counterpartyName: String? = null,
    @Json(name = "counterparty_phone") val counterpartyPhone: String? = null,
    @Json(name = "reference_no") val referenceNo: String? = null,
    @Json(name = "balance_after") val balanceAfter: Double? = null,
    val status: String = "received",
    @Json(name = "occurred_at") val occurredAt: String,
    @Json(name = "created_at") val createdAt: String? = null,
    @Json(name = "raw_text") val rawText: String,
    @Json(name = "dedup_hash") val dedupHash: String,
)

@JsonClass(generateAdapter = true)
data class TransactionUpdateDto(
    val amount: Double,
    val direction: String,
    @Json(name = "counterparty_name") val counterpartyName: String?,
    val status: String,
)

@JsonClass(generateAdapter = true)
data class TransactionEnrichPatchDto(
    @Json(name = "source_name") val sourceName: String,
    val amount: Double,
    val direction: String,
    @Json(name = "counterparty_name") val counterpartyName: String?,
    @Json(name = "counterparty_phone") val counterpartyPhone: String?,
    @Json(name = "reference_no") val referenceNo: String?,
    @Json(name = "balance_after") val balanceAfter: Double?,
    val status: String,
    @Json(name = "raw_text") val rawText: String,
)

@JsonClass(generateAdapter = true)
data class TeamMemberDto(
    val id: String,
    @Json(name = "owner_id") val ownerId: String,
    @Json(name = "member_email") val memberEmail: String,
    @Json(name = "member_name") val memberName: String,
    val role: String,
    @Json(name = "is_active") val isActive: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class TeamMemberInsertDto(
    @Json(name = "owner_id") val ownerId: String,
    @Json(name = "member_email") val memberEmail: String,
    @Json(name = "member_name") val memberName: String,
    val role: String,
)
