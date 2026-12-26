package com.example.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Retrofit & Moshi API contracts matching backend/server.js.
 *
 * All monetary fields use paise (integer minor units) to match PostgreSQL schema.sql.
 * No live backend URL or secret credentials are bundled in this demo build.
 */

@JsonClass(generateAdapter = true)
data class HealthResponseDto(
    val status: String,
    val service: String? = null
)

@JsonClass(generateAdapter = true)
data class SendOtpRequest(val phone: String)

@JsonClass(generateAdapter = true)
data class VerifyOtpRequest(val phone: String, val otp: String)

@JsonClass(generateAdapter = true)
data class AuthUserDto(
    val id: Long,
    val phone: String,
    val role: String
)

@JsonClass(generateAdapter = true)
data class AuthTokenResponse(
    val token: String,
    val user: AuthUserDto
)

@JsonClass(generateAdapter = true)
data class ServerPlanDto(
    val id: Long,
    val name: String,
    @Json(name = "plan_type") val planType: String,
    val validity: String,
    @Json(name = "price_paise") val pricePaise: Long,
    val active: Boolean = true
)

@JsonClass(generateAdapter = true)
data class CreateOrderRequestDto(val planId: Long)

@JsonClass(generateAdapter = true)
data class ServerOrderDto(
    val id: Long,
    @Json(name = "user_id") val userId: Long? = null,
    @Json(name = "plan_id") val planId: Long? = null,
    @Json(name = "plan_name") val planName: String? = null,
    @Json(name = "plan_type") val planType: String? = null,
    @Json(name = "amount_paise") val amountPaise: Long,
    val status: String,
    @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminOrderDto(
    val id: Long,
    @Json(name = "customer_phone") val customerPhone: String,
    @Json(name = "plan_name") val planName: String,
    @Json(name = "amount_paise") val amountPaise: Long,
    val status: String,
    @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class WalletBalanceDto(
    @Json(name = "balance_paise") val balancePaise: Long
)

@JsonClass(generateAdapter = true)
data class CreatePaymentRequestDto(val orderId: Long)

@JsonClass(generateAdapter = true)
data class PaymentRecordDto(
    val id: Long,
    val status: String
)

@JsonClass(generateAdapter = true)
data class CreatePaymentResponseDto(
    val payment: PaymentRecordDto,
    val checkoutUrl: String
)

@JsonClass(generateAdapter = true)
data class RechargeRequestDto(
    val orderId: Long,
    val mobileNumber: String,
    val operatorCode: String
)

@JsonClass(generateAdapter = true)
data class ProviderActionResponseDto(
    val requestId: Long,
    val providerStatus: String
)

@JsonClass(generateAdapter = true)
data class WifiAccessRequestDto(val orderId: Long)

@JsonClass(generateAdapter = true)
data class AdminReportDto(
    @Json(name = "total_orders") val totalOrders: Int,
    @Json(name = "paid_orders") val paidOrders: Int,
    @Json(name = "pending_orders") val pendingOrders: Int,
    @Json(name = "sales_paise") val salesPaise: Long
)

interface InternetSellerApi {
    @GET("health")
    suspend fun health(): HealthResponseDto

    @POST("auth/send-otp")
    suspend fun sendOtp(@Body request: SendOtpRequest): Map<String, String>

    @POST("auth/verify-otp")
    suspend fun verifyOtp(@Body request: VerifyOtpRequest): AuthTokenResponse

    @GET("plans")
    suspend fun getPlans(): List<ServerPlanDto>

    @GET("wallet")
    suspend fun getWallet(): WalletBalanceDto

    @GET("orders")
    suspend fun getOrders(): List<ServerOrderDto>

    @POST("orders")
    suspend fun createOrder(@Body request: CreateOrderRequestDto): ServerOrderDto

    @POST("payments/create")
    suspend fun createPayment(@Body request: CreatePaymentRequestDto): CreatePaymentResponseDto

    @POST("recharge")
    suspend fun submitRecharge(@Body request: RechargeRequestDto): ProviderActionResponseDto

    @GET("wifi/plans")
    suspend fun getWifiPlans(): List<ServerPlanDto>

    @POST("wifi/access")
    suspend fun activateWifiAccess(@Body request: WifiAccessRequestDto): ProviderActionResponseDto

    @GET("admin/report")
    suspend fun getAdminReport(): AdminReportDto

    @GET("admin/orders")
    suspend fun getAdminOrders(): List<AdminOrderDto>
}

sealed class HealthCheckResult {
    data object Idle : HealthCheckResult()
    data object Checking : HealthCheckResult()
    data class Online(val message: String) : HealthCheckResult()
    data class Error(val message: String) : HealthCheckResult()
}

object BackendHealthClient {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    fun normalizeHttpsBaseUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host ?: return null
        if (scheme != "https" || host.isBlank()) return null
        val base = trimmed.trimEnd('/')
        return "$base/"
    }

    suspend fun checkHealth(rawBaseUrl: String): HealthCheckResult {
        val normalized = normalizeHttpsBaseUrl(rawBaseUrl)
            ?: return HealthCheckResult.Error("Enter a valid https:// server domain URL.")
        return try {
            val api = Retrofit.Builder()
                .baseUrl(normalized)
                .client(httpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(InternetSellerApi::class.java)
            val response = api.health()
            if (response.status.equals("ok", ignoreCase = true)) {
                HealthCheckResult.Online("Server online: ${response.service ?: "Internet Seller Pro"}")
            } else {
                HealthCheckResult.Error("Server responded with status: ${response.status}")
            }
        } catch (e: Exception) {
            HealthCheckResult.Error("Unreachable: ${e.localizedMessage ?: "Connection failed"}")
        }
    }
}
