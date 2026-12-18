package com.example.data.repository

import com.example.data.api.InvestecApiClient
import com.example.data.api.InvestecApiService
import com.example.data.local.BankAccountDao
import com.example.data.local.TransactionDao
import com.example.data.model.*
import kotlin.io.encoding.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Offline-first repository coordinating Investec OpenAPI synchronization, Room caching,
 * credential/profile configuration, and payment/transfer actions across Android and Wear OS.
 *
 * @property accountDao DAO for cached [BankAccountEntity] rows.
 * @property transactionDao DAO for cached [TransactionEntity] rows.
 * @property settings Platform key-value store for credentials, sandbox mode, and profile selection.
 */
class BankRepository(
    private val accountDao: BankAccountDao,
    private val transactionDao: TransactionDao,
    private val settings: KeyValueSettings
) {

    /** Optional hook invoked after [syncData] completes to refresh widgets or Wear DataLayer. */
    var onSyncCompleted: (() -> Unit)? = null

    companion object {
        private const val TAG = "BankRepository"

        const val BASE_URL_SANDBOX = "https://openapisandbox.investec.com"
        const val BASE_URL_PRODUCTION = "https://openapi.investec.com"

        const val PREF_SANDBOX_CLIENT_ID = "default_sandbox_client_id"
        const val PREF_SANDBOX_CREDENTIAL = "default_sandbox_client_secret"
        const val PREF_SANDBOX_HEADER = "default_sandbox_api_key"

        private const val USE_SANDBOX = "use_sandbox"
    }

    // ==========================================
    // CONFIGURATION ACCESSORS
    // ==========================================

    /** Observes whether Developer Sandbox mode is active. */
    fun useSandboxFlow(): Flow<Boolean> = settings.getBooleanFlow(USE_SANDBOX, true)

    /** Returns `true` when Developer Sandbox mode is enabled. */
    suspend fun useSandbox(): Boolean = useSandboxFlow().first()

    /** Persists the Developer Sandbox mode toggle. */
    suspend fun setUseSandbox(use: Boolean) {
        settings.setBoolean(USE_SANDBOX, use)
    }

    /** Returns the stored Investec OAuth2 client ID, or empty if unset. */
    fun getClientId(): String = settings.getString("client_id", "")

    /** Observes changes to the stored Investec OAuth2 client ID. */
    fun clientIdFlow(): Flow<String> = settings.getStringFlow("client_id", "")

    /** Persists the Investec OAuth2 [clientId]. */
    fun setClientId(clientId: String) {
        settings.setString("client_id", clientId)
    }

    /** Returns the stored Investec OAuth2 client secret, or empty if unset. */
    fun getClientSecret(): String = settings.getString("client_secret", "")

    /** Observes changes to the stored Investec OAuth2 client secret. */
    fun clientSecretFlow(): Flow<String> = settings.getStringFlow("client_secret", "")

    /** Persists the Investec OAuth2 client [secret]. */
    fun setClientSecret(secret: String) {
        settings.setString("client_secret", secret)
    }

    /** Returns the stored Investec `x-api-key`, or empty if unset. */
    fun getApiKey(): String = settings.getString("api_key", "")

    /** Observes changes to the stored Investec `x-api-key`. */
    fun apiKeyFlow(): Flow<String> = settings.getStringFlow("api_key", "")

    /** Persists the Investec subscription [apiKey]. */
    fun setApiKey(apiKey: String) {
        settings.setString("api_key", apiKey)
    }

    /** Returns the active Investec profile ID filter, or `null` if none is selected. */
    fun getSelectedProfileId(): String? {
        val id = settings.getString("selected_profile_id", "")
        return if (id.isEmpty()) null else id
    }

    /** Persists the selected Investec [profileId] filter (or clears it when `null`). */
    fun setSelectedProfileId(profileId: String?) {
        settings.setString("selected_profile_id", profileId ?: "")
    }

    /**
     * Resolves the active `(clientId, clientSecret, apiKey)` triple for the current mode.
     *
     * In sandbox mode, build-injected sandbox defaults are preferred with fallback to user settings.
     */
    suspend fun getActiveCredentials(): Triple<String, String, String> {
        return if (useSandbox()) {
            val cid = settings.getString(PREF_SANDBOX_CLIENT_ID, "").ifBlank { getClientId() }
            val sec = settings.getString(PREF_SANDBOX_CREDENTIAL, "").ifBlank { getClientSecret() }
            val key = settings.getString(PREF_SANDBOX_HEADER, "").ifBlank { getApiKey() }
            Triple(cid, sec, key)
        } else {
            Triple(getClientId(), getClientSecret(), getApiKey())
        }
    }

    /** Returns the Investec OpenAPI base URL for the active mode (sandbox vs. production). */
    suspend fun getActiveBaseUrl(): String {
        return if (useSandbox()) BASE_URL_SANDBOX else BASE_URL_PRODUCTION
    }

    // ==========================================
    // DATABASE EXPOSURES
    // ==========================================

    /** Observes all cached bank accounts reactively. */
    fun getAccountsFlow(): Flow<List<BankAccountEntity>> = accountDao.getAccountsFlow()

    /** Returns a snapshot of all cached bank accounts. */
    suspend fun getAccounts(): List<BankAccountEntity> = accountDao.getAccounts()

    /** Returns the 5 most recent cached transactions for [accountId]. */
    suspend fun getLastFiveTransactions(accountId: String): List<TransactionEntity> =
        transactionDao.getLastFiveTransactions(accountId)

    /** Returns the 5 most recent cached transactions across [accountIds]. */
    suspend fun getLastFiveTransactionsForAccounts(accountIds: List<String>): List<TransactionEntity> =
        transactionDao.getLastFiveTransactionsForAccounts(accountIds)

    /** Returns all cached transactions for [accountId], ordered newest-first. */
    suspend fun getAllTransactions(accountId: String): List<TransactionEntity> =
        transactionDao.getAllTransactions(accountId)

    /** Returns all cached transactions across [accountIds], ordered newest-first. */
    suspend fun getAllTransactionsForAccounts(accountIds: List<String>): List<TransactionEntity> =
        transactionDao.getAllTransactionsForAccounts(accountIds)

    /** Observes the 5 most recent cached transactions for [accountId]. */
    fun getLastFiveTransactionsFlow(accountId: String): Flow<List<TransactionEntity>> =
        transactionDao.getLastFiveTransactionsFlow(accountId)

    // ==========================================
    // SYNCHRONIZATION FROM RECONCILE ACTIONS
    // ==========================================

    /**
     * Authenticates with Investec OAuth2, fetches all accounts, and synchronizes balances and
     * 3-month transaction histories in parallel into Room.
     *
     * Invokes [onSyncCompleted] upon success.
     *
     * @return [Result.success] when synchronization finishes, or [Result.failure] with the cause.
     */
    suspend fun syncData(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val (clientId, secret, apiKey) = getActiveCredentials()
            if (clientId.isBlank() || secret.isBlank() || apiKey.isBlank()) {
                return@withContext Result.failure(Exception("Incomplete credentials. Please update settings."))
            }

            val baseUrl = getActiveBaseUrl()
            val dynamicService = InvestecApiClient.getService(baseUrl)

            // Step 1: Exchange Oauth2 token
            logDebug(TAG, "Requesting token from codebase: $baseUrl")
            val authString = "$clientId:$secret"
            val base64Auth = "Basic " + Base64.Default.encode(authString.encodeToByteArray())

            val tokenResponse = dynamicService.getAccessToken(
                basicAuthHeader = base64Auth,
                apiKey = apiKey
            )
            val bearerToken = "Bearer ${tokenResponse.accessToken}"

            // Step 2: Fetch Accounts list
            logDebug(TAG, "Fetching cash accounts...")
            val accountsResult = dynamicService.getAccounts(bearerToken, apiKey)
            val apiAccounts = accountsResult.data.accounts

            // Step 3: Parallel Synchronization
            val cachedAccounts = apiAccounts.map { apiAcc ->
                async {
                    logDebug(TAG, "Syncing metadata for Account ID: ${apiAcc.accountId}")

                    // Fetch Balance
                    val balanceResult = try {
                        dynamicService.getAccountBalance(bearerToken, apiKey, apiAcc.accountId).data
                    } catch (e: Exception) {
                        logError(TAG, "Failed to get balance for ${apiAcc.accountId}: ${e.message}")
                        null
                    }

                    val currentBalance = balanceResult?.currentBalance ?: 0.0
                    val availableBalance = balanceResult?.availableBalance ?: 0.0
                    val currency = balanceResult?.currency ?: "ZAR"

                    // Fetch transactions in parallel (from 3 months ago to today)
                    try {
                        val (fromDateStr, toDateStr) = getSyncDateRange()

                        val txResult = dynamicService.getAccountTransactions(
                            bearerToken = bearerToken,
                            apiKey = apiKey,
                            accountId = apiAcc.accountId,
                            fromDate = fromDateStr,
                            toDate = toDateStr,
                            includePending = true
                        ).data
                        val apiTxs = txResult.transactions

                        val dbTxs = apiTxs.map { apiTx ->
                            TransactionEntity(
                                accountId = apiAcc.accountId,
                                type = apiTx.type,
                                transactionType = apiTx.transactionType ?: "Transfer",
                                status = apiTx.status,
                                description = apiTx.description,
                                amount = apiTx.amount,
                                runningBalance = apiTx.runningBalance ?: 0.0,
                                postingDate = apiTx.postingDate,
                                transactionDate = apiTx.transactionDate,
                                uuid = apiTx.uuid
                            )
                        }
                        transactionDao.replaceTransactionsForAccount(apiAcc.accountId, dbTxs)
                    } catch (e: Exception) {
                        logError(
                            TAG,
                            "Error fetching transactions for ${apiAcc.accountId}: ${e.message}"
                        )
                    }

                    BankAccountEntity(
                        accountId = apiAcc.accountId,
                        accountNumber = apiAcc.accountNumber,
                        accountName = apiAcc.accountName,
                        referenceName = apiAcc.referenceName,
                        productName = apiAcc.productName,
                        kycCompliant = apiAcc.kycCompliant,
                        profileId = apiAcc.profileId,
                        profileName = apiAcc.profileName,
                        currentBalance = currentBalance,
                        availableBalance = availableBalance,
                        currency = currency,
                        lastUpdated = getCurrentTimeMillis()
                    )
                }
            }.awaitAll()

            if (cachedAccounts.isNotEmpty()) {
                accountDao.replaceAccounts(cachedAccounts)
            } else {
                accountDao.clearAccounts()
            }

            // Trigger widget update callback
            onSyncCompleted?.invoke()

            Result.success(Unit)
        } catch (e: Exception) {
            logError(TAG, "Sync operation failed", e)
            Result.failure(e)
        }
    }

    private suspend fun getBearerTokenAndService(): Pair<String, InvestecApiService> {
        val (clientId, secret, apiKey) = getActiveCredentials()
        if (clientId.isBlank() || secret.isBlank() || apiKey.isBlank()) {
            throw Exception("Incomplete credentials. Please update settings.")
        }
        val baseUrl = getActiveBaseUrl()
        val service = InvestecApiClient.getService(baseUrl)

        val authString = "$clientId:$secret"
        val base64Auth = "Basic " + Base64.Default.encode(authString.encodeToByteArray())

        val tokenResponse = service.getAccessToken(
            basicAuthHeader = base64Auth,
            apiKey = apiKey
        )
        return Pair("Bearer ${tokenResponse.accessToken}", service)
    }

    /** Fetches the list of configured payment beneficiaries from the Investec OpenAPI. */
    suspend fun getBeneficiaries(): List<ApiBeneficiary> = withContext(Dispatchers.IO) {
        val (bearerToken, service) = getBearerTokenAndService()
        val (_, _, apiKey) = getActiveCredentials()
        val result = service.getBeneficiaries(bearerToken, apiKey)
        result.data.beneficiaries
    }

    /**
     * Initiates a beneficiary payment from [accountId] to [beneficiaryId].
     *
     * @param accountId Source account identifier.
     * @param beneficiaryId Target beneficiary identifier.
     * @param amount Payment amount in the source account's currency.
     * @param reference Statement reference applied to both payer and recipient.
     */
    suspend fun payBeneficiary(
        accountId: String,
        beneficiaryId: String,
        amount: Double,
        reference: String
    ): PaymentResponse = withContext(Dispatchers.IO) {
        val (bearerToken, service) = getBearerTokenAndService()
        val (_, _, apiKey) = getActiveCredentials()
        val request = PaymentRequest(
            paymentList = listOf(
                PaymentItem(
                    beneficiaryId = beneficiaryId,
                    amount = amount.toString(),
                    myReference = reference,
                    theirReference = reference
                )
            )
        )
        val result = service.payBeneficiary(bearerToken, apiKey, accountId, request)
        result.data
    }

    /**
     * Transfers [amount] between two linked Investec accounts.
     *
     * @param sourceAccountId Debited account identifier.
     * @param destinationAccountId Credited account identifier.
     * @param amount Transfer amount in the source account's currency.
     * @param reference Statement reference applied to both accounts.
     */
    suspend fun transferFunds(
        sourceAccountId: String,
        destinationAccountId: String,
        amount: Double,
        reference: String
    ): TransferResponse = withContext(Dispatchers.IO) {
        val (bearerToken, service) = getBearerTokenAndService()
        val (_, _, apiKey) = getActiveCredentials()
        val request = TransferRequest(
            transferList = listOf(
                TransferItem(
                    beneficiaryAccountId = destinationAccountId,
                    amount = amount.toString(),
                    myReference = reference,
                    theirReference = reference
                )
            )
        )
        val result = service.transferFunds(bearerToken, apiKey, sourceAccountId, request)
        result.data
    }

    /** Fetches payment cards linked to the authenticated Investec profile. */
    suspend fun getCards(): List<ApiCard> = withContext(Dispatchers.IO) {
        val (bearerToken, service) = getBearerTokenAndService()
        val (_, _, apiKey) = getActiveCredentials()
        val result = service.getCards(bearerToken, apiKey)
        result.data.cards
    }
}
