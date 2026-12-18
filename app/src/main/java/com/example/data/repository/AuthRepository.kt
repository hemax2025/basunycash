package com.example.data.repository

import com.example.core.security.TokenStorage
import com.example.data.remote.AuthPasswordRequest
import com.example.data.remote.AuthPhoneOtpRequest
import com.example.data.remote.AuthResendRequest
import com.example.data.remote.AuthVerifyOtpRequest
import com.example.data.remote.RefreshTokenRequest
import com.example.data.remote.SupabaseClientProvider
import com.example.data.remote.TeamMemberInsertDto
import com.example.domain.model.TeamMember
import com.example.domain.model.TeamRole

import org.json.JSONObject
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

sealed class AuthResult {
    data object Success : AuthResult()
    data class OtpSent(val phone: String) : AuthResult()
    data class Info(val messageAr: String, val canResendConfirmation: Boolean = false) : AuthResult()
    data class Error(
        val messageAr: String,
        val canResendConfirmation: Boolean = false,
    ) : AuthResult()
}

class AuthRepository(
    private val clientProvider: SupabaseClientProvider,
    private val tokenStorage: TokenStorage,
) {
    val isSupabaseConfigured: Boolean
        get() = clientProvider.isConfigured

    fun isSignedIn(): Boolean = tokenStorage.isSignedIn()

    fun currentUserId(): String? = tokenStorage.getUserId()

    fun currentUserContact(): String {
        return tokenStorage.getUserEmail()
            ?: tokenStorage.getUserPhone()
            ?: "غير مسجل الدخول"
    }

    suspend fun signInWithEmail(email: String, password: String): AuthResult {
        if (!isSupabaseConfigured) {
            return AuthResult.Error("يرجى إعداد SUPABASE_URL و SUPABASE_ANON_KEY في لوحة Secrets أولاً.")
        }
        return try {
            val response = clientProvider.api.signInWithEmail(AuthPasswordRequest(email.trim(), password))
            val body = response.body()
            if (response.isSuccessful && body?.accessToken != null && body.user != null) {
                tokenStorage.saveSession(
                    accessToken = body.accessToken,
                    refreshToken = body.refreshToken.orEmpty(),
                    userId = body.user.id,
                    userEmail = body.user.email,
                    userPhone = body.user.phone,
                )
                AuthResult.Success
            } else {
                parseSupabaseAuthError(
                    statusCode = response.code(),
                    rawBody = response.errorBody()?.string(),
                    fallbackAr = "تعذر تسجيل الدخول",
                )
            }
        } catch (e: Exception) {
            mapNetworkException(e)
        }
    }

    suspend fun signUpWithEmail(email: String, password: String): AuthResult {
        if (!isSupabaseConfigured) {
            return AuthResult.Error("يرجى إعداد SUPABASE_URL و SUPABASE_ANON_KEY في لوحة Secrets أولاً.")
        }
        return try {
            val response = clientProvider.api.signUpWithEmail(AuthPasswordRequest(email.trim(), password))
            val body = response.body()
            if (response.isSuccessful && body?.accessToken != null && body.user != null) {
                tokenStorage.saveSession(
                    accessToken = body.accessToken,
                    refreshToken = body.refreshToken.orEmpty(),
                    userId = body.user.id,
                    userEmail = body.user.email,
                    userPhone = body.user.phone,
                )
                AuthResult.Success
            } else if (response.isSuccessful) {
                AuthResult.Info(
                    messageAr = "تم إنشاء الحساب بنجاح. يرجى تأكيد البريد الإلكتروني من الرسالة المرسلة إليك ثم تسجيل الدخول.",
                    canResendConfirmation = true,
                )
            } else {
                parseSupabaseAuthError(
                    statusCode = response.code(),
                    rawBody = response.errorBody()?.string(),
                    fallbackAr = "تعذر إنشاء الحساب",
                )
            }
        } catch (e: Exception) {
            mapNetworkException(e)
        }
    }

    suspend fun resendConfirmationEmail(email: String): AuthResult {
        if (!isSupabaseConfigured) {
            return AuthResult.Error("يرجى إعداد SUPABASE_URL و SUPABASE_ANON_KEY في لوحة Secrets أولاً.")
        }
        val trimmed = email.trim()
        if (trimmed.isBlank()) {
            return AuthResult.Error("أدخل البريد الإلكتروني أولاً لإعادة إرسال رابط التفعيل.")
        }
        return try {
            val response = clientProvider.api.resendConfirmation(AuthResendRequest(email = trimmed))
            if (response.isSuccessful) {
                AuthResult.Info(
                    messageAr = "تم إرسال رابط تأكيد الحساب إلى $trimmed. افتح البريد (أو مجلد Spam) واضغط رابط التفعيل.",
                    canResendConfirmation = true,
                )
            } else {
                parseSupabaseAuthError(
                    statusCode = response.code(),
                    rawBody = response.errorBody()?.string(),
                    fallbackAr = "تعذر إعادة إرسال رابط التأكيد",
                )
            }
        } catch (e: Exception) {
            mapNetworkException(e)
        }
    }

    suspend fun sendPhoneOtp(phone: String): AuthResult {
        if (!isSupabaseConfigured) {
            return AuthResult.Error("يرجى إعداد SUPABASE_URL و SUPABASE_ANON_KEY في لوحة Secrets أولاً.")
        }
        val formatted = normalizeEgyptianPhoneForAuth(phone)
        return try {
            val response = clientProvider.api.sendPhoneOtp(AuthPhoneOtpRequest(formatted))
            if (response.isSuccessful) {
                AuthResult.OtpSent(formatted)
            } else {
                parseSupabaseAuthError(
                    statusCode = response.code(),
                    rawBody = response.errorBody()?.string(),
                    fallbackAr = "تعذر إرسال رمز التحقق إلى رقم الهاتف",
                )
            }
        } catch (e: Exception) {
            mapNetworkException(e)
        }
    }

    suspend fun verifyPhoneOtp(phone: String, code: String): AuthResult {
        if (!isSupabaseConfigured) {
            return AuthResult.Error("يرجى إعداد SUPABASE_URL و SUPABASE_ANON_KEY في لوحة Secrets أولاً.")
        }
        return try {
            val response = clientProvider.api.verifyPhoneOtp(
                AuthVerifyOtpRequest(phone = normalizeEgyptianPhoneForAuth(phone), token = code.trim())
            )
            val body = response.body()
            if (response.isSuccessful && body?.accessToken != null && body.user != null) {
                tokenStorage.saveSession(
                    accessToken = body.accessToken,
                    refreshToken = body.refreshToken.orEmpty(),
                    userId = body.user.id,
                    userEmail = body.user.email,
                    userPhone = body.user.phone,
                )
                AuthResult.Success
            } else {
                parseSupabaseAuthError(
                    statusCode = response.code(),
                    rawBody = response.errorBody()?.string(),
                    fallbackAr = "رمز التحقق غير صحيح أو منتهي الصلاحية",
                )
            }
        } catch (e: Exception) {
            mapNetworkException(e)
        }
    }

    suspend fun refreshSessionIfNeeded(): Boolean {
        val refreshToken = tokenStorage.getRefreshToken() ?: return false
        if (!isSupabaseConfigured || refreshToken.isBlank()) return false
        return try {
            val response = clientProvider.api.refreshSession(RefreshTokenRequest(refreshToken))
            val body = response.body()
            if (response.isSuccessful && body?.accessToken != null && body.user != null) {
                tokenStorage.saveSession(
                    accessToken = body.accessToken,
                    refreshToken = body.refreshToken ?: refreshToken,
                    userId = body.user.id,
                    userEmail = body.user.email,
                    userPhone = body.user.phone,
                )
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun signOut() {
        try {
            if (isSupabaseConfigured && tokenStorage.isSignedIn()) {
                clientProvider.api.signOut()
            }
        } catch (_: Exception) {
        } finally {
            tokenStorage.clearSession()
        }
    }

    suspend fun fetchTeamMembers(): List<TeamMember> {
        if (!isSupabaseConfigured || !isSignedIn()) return emptyList()
        return try {
            val response = clientProvider.api.getTeamMembers()
            if (response.isSuccessful) {
                response.body().orEmpty().map { dto ->
                    TeamMember(
                        id = dto.id,
                        name = dto.memberName,
                        email = dto.memberEmail,
                        role = if (dto.role == "manager") TeamRole.MANAGER else TeamRole.CASHIER,
                        isActive = dto.isActive,
                    )
                }
            } else {
                emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun inviteTeamMember(name: String, email: String, role: TeamRole): Boolean {
        val ownerId = currentUserId() ?: return false
        if (!isSupabaseConfigured || !isSignedIn()) return false
        return try {
            val response = clientProvider.api.addTeamMember(
                TeamMemberInsertDto(
                    ownerId = ownerId,
                    memberEmail = email.trim(),
                    memberName = name.trim(),
                    role = role.dbValue,
                )
            )
            response.isSuccessful
        } catch (_: Exception) {
            false
        }
    }

    private fun normalizeEgyptianPhoneForAuth(raw: String): String {
        val cleaned = raw.trim().replace(" ", "").replace("-", "")
        return when {
            cleaned.startsWith("+") -> cleaned
            cleaned.startsWith("01") && cleaned.length == 11 -> "+2$cleaned"
            else -> cleaned
        }
    }

    companion object {
        fun parseSupabaseAuthError(
            statusCode: Int,
            rawBody: String?,
            fallbackAr: String,
        ): AuthResult.Error {
            var errorCode = ""
            var message = ""
            if (!rawBody.isNullOrBlank()) {
                try {
                    val json = JSONObject(rawBody)
                    errorCode = json.optString("error_code").ifBlank { json.optString("code") }
                    message = json.optString("msg")
                        .ifBlank { json.optString("error_description") }
                        .ifBlank { json.optString("message") }
                        .ifBlank { json.optString("error") }
                } catch (_: Exception) {
                    message = rawBody.take(160)
                }
            }
            val combined = "$errorCode $message".lowercase()
            return when {
                "email_not_confirmed" in combined || "email not confirmed" in combined ->
                    AuthResult.Error(
                        messageAr = "الحساب غير مُفعّل بعد. اضغط «إعادة إرسال رابط التأكيد» بالأسفل أو فعّل الحساب / أوقف خيار Confirm email من لوحة Supabase Authentication.",
                        canResendConfirmation = true,
                    )
                "invalid_credentials" in combined || "invalid login credentials" in combined ->
                    AuthResult.Error(
                        messageAr = "البريد الإلكتروني أو كلمة المرور غير صحيحة، أو لم يتم إنشاء الحساب بعد في Supabase Auth (يمكنك الضغط على «حساب جديد» لإنشائه).",
                    )
                "user_already_exists" in combined || "already registered" in combined ->
                    AuthResult.Error("هذا البريد مسجل بالفعل. اضغط «تسجيل الدخول».")
                "weak_password" in combined || "password should be at least" in combined ->
                    AuthResult.Error("كلمة المرور ضعيفة جداً؛ يجب أن تكون 6 أحرف على الأقل.")
                "signup_disabled" in combined || "signups not allowed" in combined ->
                    AuthResult.Error("إنشاء الحسابات الجديدة معطل حالياً في إعدادات Supabase Auth.")
                "over_email_send_rate_limit" in combined || "over_request_rate_limit" in combined || statusCode == 429 ->
                    AuthResult.Error("تم إرسال محاولات كثيرة متتالية. انتظر دقيقة ثم أعد المحاولة.")
                "invalid api key" in combined || "no api key" in combined || "invalid jwt" in combined || statusCode == 401 ->
                    AuthResult.Error("مفتاح Supabase (SUPABASE_ANON_KEY) غير صالح أو غير متطابق مع المشروع في لوحة Secrets.")
                message.isNotBlank() ->
                    AuthResult.Error("$fallbackAr ($message)")
                else ->
                    AuthResult.Error("$fallbackAr (رمز الخطأ: $statusCode)")
            }
        }

        fun mapNetworkException(e: Exception): AuthResult.Error {
            return when (e) {
                is UnknownHostException, is ConnectException ->
                    AuthResult.Error("تعذر الوصول إلى خادم Supabase. تحقق من الإنترنت وصحة رابط SUPABASE_URL.")
                is SocketTimeoutException ->
                    AuthResult.Error("انتهت مهلة الاتصال بخادم Supabase. حاول مرة أخرى.")
                is SSLException ->
                    AuthResult.Error("فشل الاتصال الآمن (SSL) بخادم Supabase.")
                else ->
                    AuthResult.Error("تعذر الاتصال بالخادم (${e.localizedMessage ?: "خطأ غير متوقع"}).")
            }
        }
    }
}
