package com.example.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Query

interface SupabaseApiService {

    // ---- Auth (GoTrue) ----

    @POST("auth/v1/token?grant_type=password")
    suspend fun signInWithEmail(
        @Body request: AuthPasswordRequest,
    ): Response<AuthSessionResponse>

    @POST("auth/v1/signup")
    suspend fun signUpWithEmail(
        @Body request: AuthPasswordRequest,
    ): Response<AuthSessionResponse>

    @POST("auth/v1/otp")
    suspend fun sendPhoneOtp(
        @Body request: AuthPhoneOtpRequest,
    ): Response<Unit>

    @POST("auth/v1/verify")
    suspend fun verifyPhoneOtp(
        @Body request: AuthVerifyOtpRequest,
    ): Response<AuthSessionResponse>

    @POST("auth/v1/token?grant_type=refresh_token")
    suspend fun refreshSession(
        @Body request: RefreshTokenRequest,
    ): Response<AuthSessionResponse>

    @POST("auth/v1/resend")
    suspend fun resendConfirmation(
        @Body request: AuthResendRequest,
    ): Response<Unit>

    @POST("auth/v1/logout")
    suspend fun signOut(): Response<Unit>

    // ---- Source Apps ----

    @GET("rest/v1/source_apps")
    suspend fun getActiveSourceApps(
        @Query("is_active") isActiveFilter: String = "eq.true",
        @Query("select") select: String = "*",
    ): Response<List<SourceAppDto>>

    // ---- Devices ----

    @Headers("Prefer: resolution=merge-duplicates,return=representation")
    @POST("rest/v1/devices?on_conflict=user_id,device_identifier")
    suspend fun upsertDevice(
        @Body device: DeviceUpsertDto,
    ): Response<List<DeviceDto>>

    @GET("rest/v1/devices")
    suspend fun getDevices(
        @Query("select") select: String = "*",
        @Query("order") order: String = "last_seen_at.desc",
    ): Response<List<DeviceDto>>

    // ---- Transactions ----

    @Headers("Prefer: resolution=ignore-duplicates,return=representation")
    @POST("rest/v1/transactions?on_conflict=dedup_hash")
    suspend fun upsertTransactionsIgnoreDuplicates(
        @Body transactions: List<TransactionUpsertDto>,
    ): Response<List<TransactionDto>>

    @GET("rest/v1/transactions")
    suspend fun getTransactions(
        @Query("select") select: String = "*",
        @Query("order") order: String = "occurred_at.desc",
        @Query("limit") limit: Int = 50,
        @Query("offset") offset: Int = 0,
    ): Response<List<TransactionDto>>

    @PATCH("rest/v1/transactions")
    suspend fun updateTransaction(
        @Query("id") idFilter: String,
        @Body payload: TransactionUpdateDto,
        @Header("Prefer") prefer: String = "return=representation",
    ): Response<List<TransactionDto>>

    @PATCH("rest/v1/transactions")
    suspend fun patchTransaction(
        @Query("id") idFilter: String,
        @Body payload: TransactionEnrichPatchDto,
        @Header("Prefer") prefer: String = "return=representation",
    ): Response<List<TransactionDto>>

    // ---- Team Members ----

    @GET("rest/v1/team_members")
    suspend fun getTeamMembers(
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc",
    ): Response<List<TeamMemberDto>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/team_members")
    suspend fun addTeamMember(
        @Body member: TeamMemberInsertDto,
    ): Response<List<TeamMemberDto>>
}
