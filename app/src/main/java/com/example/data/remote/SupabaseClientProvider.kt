package com.example.data.remote

import com.example.BuildConfig
import com.example.core.security.TokenStorage
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class SupabaseClientProvider(
    private val tokenStorage: TokenStorage,
) {
    val baseUrl: String = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    val anonKey: String = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") &&
            !baseUrl.contains("your-project.supabase.co") &&
            anonKey.isNotBlank() &&
            anonKey != "YOUR_SUPABASE_ANON_KEY"

    private val authHeadersInterceptor = Interceptor { chain ->
        val original = chain.request()
        val path = original.url.encodedPath
        val isPublicAuthEndpoint = path.endsWith("/auth/v1/token") ||
            path.endsWith("/auth/v1/signup") ||
            path.endsWith("/auth/v1/otp") ||
            path.endsWith("/auth/v1/verify") ||
            path.endsWith("/auth/v1/resend")

        val accessToken = if (isPublicAuthEndpoint) null else tokenStorage.getAccessToken()
        val builder = original.newBuilder()
            .header("apikey", anonKey)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
        if (!accessToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $accessToken")
        } else if (anonKey.startsWith("eyJ")) {
            builder.header("Authorization", "Bearer $anonKey")
        }
        chain.proceed(builder.build())
    }

    val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .addInterceptor(authHeadersInterceptor)
            .addInterceptor(logging)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    val api: SupabaseApiService by lazy {
        val safeUrl = if (baseUrl.startsWith("https://")) "$baseUrl/" else "https://your-project.supabase.co/"
        Retrofit.Builder()
            .baseUrl(safeUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(SupabaseApiService::class.java)
    }
}
