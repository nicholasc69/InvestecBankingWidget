package com.example.data.ai

import com.example.data.model.BankAccountEntity
import com.example.data.model.TransactionEntity
import com.example.data.repository.BankRepository
import com.google.ai.edge.litertlm.Tool
import com.google.ai.edge.litertlm.ToolParam
import com.google.ai.edge.litertlm.ToolSet
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToLong

@Serializable
private data class CompactAccountSummary(
    val accountId: String,
    val name: String,
    val product: String,
    val maskedNumber: String,
    val currency: String,
    val available: Double,
    val current: Double
)

@Serializable
private data class CompactTransactionSummary(
    val date: String,
    val type: String,
    val category: String,
    val description: String,
    val amount: Double
)

@Serializable
private data class TransactionListSummary(
    val totalCount: Int,
    val returnedCount: Int,
    val transactions: List<CompactTransactionSummary>
)

@Serializable
private data class CategorySpend(
    val category: String,
    val total: Double,
    val count: Int
)

@Serializable
private data class MerchantSpend(
    val merchant: String,
    val total: Double,
    val count: Int
)

@Serializable
private data class SpendingSummary(
    val accountScope: String,
    val transactionCount: Int,
    val totalInflows: Double,
    val totalOutflows: Double,
    val netCashFlow: Double,
    val topCategories: List<CategorySpend>,
    val topMerchants: List<MerchantSpend>,
    val largestDebits: List<CompactTransactionSummary>
)

/**
 * LiteRT-LM [ToolSet] exposing compact, profile-scoped Investec banking queries, pre-aggregated
 * spending analytics, and live API sync actions to the on-device AI assistant ("Alex").
 *
 * Payloads are intentionally projected to minimal JSON structures and capped to keep on-device
 * LLM prefill fast and avoid KV-cache exhaustion.
 *
 * @property repository Offline-first [BankRepository] used to read cached accounts/transactions
 *   and trigger Investec OpenAPI refreshes.
 */
class BankingToolSet(val repository: BankRepository) : ToolSet {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }

    private suspend fun getActiveProfileAccounts(): List<BankAccountEntity> {
        val allAccounts = repository.getAccounts()
        val selectedProfileId = repository.getSelectedProfileId()
        val profileAccounts = if (!selectedProfileId.isNullOrBlank()) {
            allAccounts.filter { it.profileId == selectedProfileId }
        } else {
            allAccounts
        }
        return profileAccounts.ifEmpty { allAccounts }
    }

    private fun maskAccountNumber(accountNumber: String): String {
        val trimmed = accountNumber.trim()
        return if (trimmed.length > 4) "••••${trimmed.takeLast(4)}" else trimmed
    }

    private fun roundCurrency(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    private fun TransactionEntity.toCompact(): CompactTransactionSummary {
        return CompactTransactionSummary(
            date = postingDate ?: transactionDate ?: "",
            type = type,
            category = transactionType.ifBlank { "Other" },
            description = description.trim().take(60),
            amount = roundCurrency(amount)
        )
    }

    private fun categorizeSpend(tx: TransactionEntity): String {
        val desc = "${tx.description} ${tx.transactionType}".lowercase()
        return when {
            desc.contains("woolworths") || desc.contains("checkers") || desc.contains("pick n pay") ||
                desc.contains("spar") || desc.contains("grocery") || desc.contains("supermarket") -> "Retail & Groceries"
            desc.contains("coffee") || desc.contains("uber eats") || desc.contains("restaurant") ||
                desc.contains("cafe") || desc.contains("dining") || desc.contains("nandos") -> "Food & Dining"
            desc.contains("eskom") || desc.contains("vodacom") || desc.contains("mtn") ||
                desc.contains("fibre") || desc.contains("electric") || desc.contains("insurance") ||
                desc.contains("utility") || desc.contains("bill") -> "Bills & Utilities"
            desc.contains("transfer") || desc.contains("eft") || desc.contains("payment") -> "Transfers & Payments"
            desc.contains("uber") || desc.contains("engen") || desc.contains("shell") ||
                desc.contains("fuel") || desc.contains("flight") || desc.contains("travel") -> "Transport & Travel"
            else -> tx.transactionType.ifBlank { "General Spend" }
        }
    }

    /**
     * Returns compact JSON-encoded Investec accounts belonging to the active profile with masked
     * account numbers to protect privacy and minimize LLM prefill tokens.
     */
    @Tool(
        description = "Get all Investec bank accounts for the active profile, including accountId, name, product (e.g., Private Bank Account, Private Saver, Money Market, Foreign Currency), maskedNumber, currency, available, and current balances."
    )
    fun getAllAccounts(): String = runBlocking {
        val summaries = getActiveProfileAccounts().map { acc ->
            CompactAccountSummary(
                accountId = acc.accountId,
                name = acc.accountName,
                product = acc.productName,
                maskedNumber = maskAccountNumber(acc.accountNumber),
                currency = acc.currency,
                available = roundCurrency(acc.availableBalance),
                current = roundCurrency(acc.currentBalance)
            )
        }
        json.encodeToString(summaries)
    }

    /**
     * Returns compact JSON-encoded records for the 5 most recent postings of [accountId]
     * (or across all active-profile accounts when [accountId] is `"ALL"` or blank).
     */
    @Tool(
        description = "Get the 5 most recent transactions (date, type, category, description, amount) for a specific accountId or 'ALL' active-profile accounts."
    )
    fun getRecentTransactions(
        @ToolParam(description = "The unique accountId from getAllAccounts, or 'ALL' to retrieve recent transactions across all accounts.")
        accountId: String
    ): String = runBlocking {
        val activeAccountIds = getActiveProfileAccounts().map { it.accountId }

        val txs = if (accountId.equals("ALL", ignoreCase = true) || accountId.isBlank()) {
            if (activeAccountIds.isNotEmpty()) {
                repository.getLastFiveTransactionsForAccounts(activeAccountIds)
            } else {
                emptyList()
            }
        } else if (activeAccountIds.contains(accountId)) {
            repository.getLastFiveTransactions(accountId)
        } else {
            emptyList()
        }
        json.encodeToString(txs.map { it.toCompact() })
    }

    /**
     * Returns up to [MAX_RETURNED_TRANSACTIONS] most recent cached postings of [accountId]
     * (or across all active-profile accounts when [accountId] is `"ALL"` or blank) to keep
     * on-device LLM prefill bounded and fast.
     */
    @Tool(
        description = "Get up to 30 most recent cached transactions for a specific accountId or 'ALL' active-profile accounts to inspect individual postings or recurring debits. Prefer getSpendingSummary for totals and category breakdowns."
    )
    fun getAllTransactions(
        @ToolParam(description = "The unique accountId from getAllAccounts, or 'ALL' to retrieve transactions across all accounts.")
        accountId: String
    ): String = runBlocking {
        val activeAccountIds = getActiveProfileAccounts().map { it.accountId }

        val txs = if (accountId.equals("ALL", ignoreCase = true) || accountId.isBlank()) {
            if (activeAccountIds.isNotEmpty()) {
                repository.getAllTransactionsForAccounts(activeAccountIds)
            } else {
                emptyList()
            }
        } else if (activeAccountIds.contains(accountId)) {
            repository.getAllTransactions(accountId)
        } else {
            emptyList()
        }

        val capped = txs.take(MAX_RETURNED_TRANSACTIONS).map { it.toCompact() }
        json.encodeToString(
            TransactionListSummary(
                totalCount = txs.size,
                returnedCount = capped.size,
                transactions = capped
            )
        )
    }

    /**
     * Computes pre-aggregated inflows, outflows, net cash flow, top spending categories, top
     * merchants, and largest individual debits in Kotlin so the on-device LLM responds quickly
     * without summing raw transaction lists token-by-token.
     */
    @Tool(
        description = "Compute fast pre-aggregated spending analytics (total inflows, outflows, net cash flow, top 5 spending categories, top 5 merchants, and 5 largest debits) for a specific accountId or 'ALL' active-profile accounts."
    )
    fun getSpendingSummary(
        @ToolParam(description = "The unique accountId from getAllAccounts, or 'ALL' to analyze spending across all active-profile accounts.")
        accountId: String
    ): String = runBlocking {
        val activeAccounts = getActiveProfileAccounts()
        val activeAccountIds = activeAccounts.map { it.accountId }
        val normalizedScope = if (accountId.equals("ALL", ignoreCase = true) || accountId.isBlank()) {
            "ALL"
        } else {
            accountId
        }

        val txs = if (normalizedScope == "ALL") {
            if (activeAccountIds.isNotEmpty()) {
                repository.getAllTransactionsForAccounts(activeAccountIds)
            } else {
                emptyList()
            }
        } else if (activeAccountIds.contains(normalizedScope)) {
            repository.getAllTransactions(normalizedScope)
        } else {
            emptyList()
        }

        val credits = txs.filter { it.type.equals("CREDIT", ignoreCase = true) }
        val debits = txs.filter { it.type.equals("DEBIT", ignoreCase = true) }

        val totalInflows = roundCurrency(credits.sumOf { it.amount })
        val totalOutflows = roundCurrency(debits.sumOf { it.amount })
        val netCashFlow = roundCurrency(totalInflows - totalOutflows)

        val topCategories = debits
            .groupBy { categorizeSpend(it) }
            .map { (cat, items) ->
                CategorySpend(
                    category = cat,
                    total = roundCurrency(items.sumOf { it.amount }),
                    count = items.size
                )
            }
            .sortedByDescending { it.total }
            .take(5)

        val topMerchants = debits
            .groupBy { it.description.trim().ifBlank { "Unknown" }.take(40) }
            .map { (merchant, items) ->
                MerchantSpend(
                    merchant = merchant,
                    total = roundCurrency(items.sumOf { it.amount }),
                    count = items.size
                )
            }
            .sortedByDescending { it.total }
            .take(5)

        val largestDebits = debits
            .sortedByDescending { it.amount }
            .take(5)
            .map { it.toCompact() }

        val scopeLabel = if (normalizedScope == "ALL") {
            "ALL (${activeAccounts.size} accounts)"
        } else {
            activeAccounts.firstOrNull { it.accountId == normalizedScope }?.accountName ?: normalizedScope
        }

        json.encodeToString(
            SpendingSummary(
                accountScope = scopeLabel,
                transactionCount = txs.size,
                totalInflows = totalInflows,
                totalOutflows = totalOutflows,
                netCashFlow = netCashFlow,
                topCategories = topCategories,
                topMerchants = topMerchants,
                largestDebits = largestDebits
            )
        )
    }

    /**
     * Triggers an immediate synchronization of balances and transactions from the Investec OpenAPI.
     */
    @Tool(
        description = "Synchronize the latest live Investec account balances and 3-month transaction histories from the Investec OpenAPI before answering live-balance queries."
    )
    fun syncBankingData(): String = runBlocking {
        val result = repository.syncData()
        if (result.isSuccess) {
            "Synchronization successful. All accounts and transactions updated."
        } else {
            "Synchronization failed: ${result.exceptionOrNull()?.message}"
        }
    }

    companion object {
        const val MAX_RETURNED_TRANSACTIONS = 30
    }
}
