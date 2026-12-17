package com.example.data.api

import com.example.data.model.*
import com.example.data.repository.PlatformLock
import com.example.data.repository.withLock
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

/**
 * Ktor-backed HTTP client wrapper for the Investec Private Banking OpenAPI.
 *
 * @property client Underlying [HttpClient] configured with JSON content negotiation, timeouts,
 *   and the target base URL (sandbox or production).
 */
class InvestecApiService(private val client: HttpClient) {

    /** Closes the underlying [HttpClient] and releases its connection pool. */
    fun close() {
        client.close()
    }

    /**
     * Exchanges OAuth2 client credentials for a short-lived bearer access token.
     *
     * @param basicAuthHeader Base64-encoded `Basic <clientId:secret>` header value.
     * @param apiKey Investec `x-api-key` subscription header.
     * @return Parsed [TokenResponse] containing the access token and expiry metadata.
     */
    suspend fun getAccessToken(
        basicAuthHeader: String,
        apiKey: String
    ): TokenResponse {
        return client.post("identity/v2/oauth2/token") {
            header("Authorization", basicAuthHeader)
            header("x-api-key", apiKey)
            setBody(FormDataContent(Parameters.build {
                append("grant_type", "client_credentials")
            }))
        }.body()
    }

    /**
     * Retrieves all Investec banking accounts linked to the authenticated profile(s).
     *
     * @param bearerToken OAuth2 `Bearer <token>` header value.
     * @param apiKey Investec `x-api-key` subscription header.
     */
    suspend fun getAccounts(
        bearerToken: String,
        apiKey: String
    ): ApiResponseWrapper<AccountsData> {
        return client.get("za/pb/v1/accounts") {
            header("Authorization", bearerToken)
            header("x-api-key", apiKey)
        }.body()
    }

    /**
     * Retrieves current and available balance figures for a single account.
     *
     * @param bearerToken OAuth2 `Bearer <token>` header value.
     * @param apiKey Investec `x-api-key` subscription header.
     * @param accountId Unique Investec account identifier.
     */
    suspend fun getAccountBalance(
        bearerToken: String,
        apiKey: String,
        accountId: String
    ): ApiResponseWrapper<ApiBalance> {
        return client.get("za/pb/v1/accounts/$accountId/balance") {
            header("Authorization", bearerToken)
            header("x-api-key", apiKey)
        }.body()
    }

    /**
     * Retrieves posted and optionally pending transactions for an account within a date window.
     *
     * @param bearerToken OAuth2 `Bearer <token>` header value.
     * @param apiKey Investec `x-api-key` subscription header.
     * @param accountId Unique Investec account identifier.
     * @param fromDate Optional inclusive ISO-8601 start date (`yyyy-MM-dd`).
     * @param toDate Optional inclusive ISO-8601 end date (`yyyy-MM-dd`).
     * @param includePending Whether pending card/EFT transactions should be included.
     */
    suspend fun getAccountTransactions(
        bearerToken: String,
        apiKey: String,
        accountId: String,
        fromDate: String? = null,
        toDate: String? = null,
        includePending: Boolean = true
    ): ApiResponseWrapper<TransactionsData> {
        return client.get("za/pb/v1/accounts/$accountId/transactions") {
            header("Authorization", bearerToken)
            header("x-api-key", apiKey)
            parameter("fromDate", fromDate)
            parameter("toDate", toDate)
            parameter("includePending", includePending)
        }.body()
    }

    /**
     * Retrieves all configured beneficiaries for the authenticated Investec profile.
     *
     * @param bearerToken OAuth2 `Bearer <token>` header value.
     * @param apiKey Investec `x-api-key` subscription header.
     */
    suspend fun getBeneficiaries(
        bearerToken: String,
        apiKey: String
    ): ApiResponseWrapper<BeneficiariesData> {
        return client.get("za/pb/v1/accounts/beneficiaries") {
            header("Authorization", bearerToken)
            header("x-api-key", apiKey)
        }.body()
    }

    /**
     * Submits one or more beneficiary payments from the specified source account.
     *
     * @param bearerToken OAuth2 `Bearer <token>` header value.
     * @param apiKey Investec `x-api-key` subscription header.
     * @param accountId Source account identifier.
     * @param request Payment batch payload.
     */
    suspend fun payBeneficiary(
        bearerToken: String,
        apiKey: String,
        accountId: String,
        request: PaymentRequest
    ): ApiResponseWrapper<PaymentResponse> {
        return client.post("za/pb/v1/accounts/$accountId/paymultiple") {
            header("Authorization", bearerToken)
            header("x-api-key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()
    }

    /**
     * Submits one or more inter-account transfers from the specified source account.
     *
     * @param bearerToken OAuth2 `Bearer <token>` header value.
     * @param apiKey Investec `x-api-key` subscription header.
     * @param accountId Source account identifier.
     * @param request Transfer batch payload.
     */
    suspend fun transferFunds(
        bearerToken: String,
        apiKey: String,
        accountId: String,
        request: TransferRequest
    ): ApiResponseWrapper<TransferResponse> {
        return client.post("za/pb/v1/accounts/$accountId/transfermultiple") {
            header("Authorization", bearerToken)
            header("x-api-key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()
    }

    /**
     * Retrieves payment cards linked to the authenticated Investec profile.
     *
     * @param bearerToken OAuth2 `Bearer <token>` header value.
     * @param apiKey Investec `x-api-key` subscription header.
     */
    suspend fun getCards(
        bearerToken: String,
        apiKey: String
    ): ApiResponseWrapper<CardsData> {
        return client.get("za/v1/cards") {
            header("Authorization", bearerToken)
            header("x-api-key", apiKey)
        }.body()
    }
}

/**
 * Thread-safe factory and cache for [InvestecApiService] instances keyed by normalized base URL.
 *
 * Reuses a single Ktor [HttpClient] per endpoint to avoid leaking OkHttp connection pools.
 */
object InvestecApiClient {
    private const val CONNECT_TIMEOUT_MS = 15_000L
    private const val SOCKET_TIMEOUT_MS = 20_000L
    private const val REQUEST_TIMEOUT_MS = 30_000L

    private val lock = PlatformLock()
    private val services = mutableMapOf<String, InvestecApiService>()

    /**
     * Returns a cached [InvestecApiService] configured for [baseUrl], creating it on first access.
     *
     * @param baseUrl Root Investec OpenAPI URL (with or without a trailing slash).
     */
    fun getService(baseUrl: String): InvestecApiService {
        val sanitizedBaseUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return lock.withLock {
            services.getOrPut(sanitizedBaseUrl) {
                val client = HttpClient {
                    install(ContentNegotiation) {
                        json(Json {
                            ignoreUnknownKeys = true
                            coerceInputValues = true
                            prettyPrint = false
                        })
                    }
                    install(HttpTimeout) {
                        requestTimeoutMillis = REQUEST_TIMEOUT_MS
                        connectTimeoutMillis = CONNECT_TIMEOUT_MS
                        socketTimeoutMillis = SOCKET_TIMEOUT_MS
                    }
                    defaultRequest {
                        url(sanitizedBaseUrl)
                    }
                }
                InvestecApiService(client)
            }
        }
    }

    /** Closes and evicts all cached [InvestecApiService] instances. */
    fun closeAll() {
        val toClose = lock.withLock {
            val snapshot = services.values.toList()
            services.clear()
            snapshot
        }
        toClose.forEach { it.close() }
    }
}
