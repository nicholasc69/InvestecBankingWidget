package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

/**
 * Cached Room entity representing an Investec bank account and its latest balance snapshot.
 *
 * @property accountId Unique Investec account identifier (primary key).
 * @property accountNumber Full account number returned by the API (masked before display in UI).
 * @property accountName Display name of the account holder or account title.
 * @property referenceName Custom reference name configured on the Investec profile.
 * @property productName Banking product category (e.g., `"Private Bank Account"`).
 * @property kycCompliant Indicates whether KYC verification is complete for this account.
 * @property profileId Owning Investec profile identifier.
 * @property profileName Display name of the owning Investec profile.
 * @property currentBalance Ledger balance including uncleared items.
 * @property availableBalance Spendable balance currently available.
 * @property currency ISO-4217 currency code (e.g., `"ZAR"`).
 * @property lastUpdated Epoch timestamp in milliseconds of the last successful sync.
 */
@Serializable
@Entity(tableName = "bank_accounts")
data class BankAccountEntity(
    @PrimaryKey val accountId: String,
    val accountNumber: String,
    val accountName: String,
    val referenceName: String,
    val productName: String,
    val kycCompliant: Boolean,
    val profileId: String,
    val profileName: String,
    val currentBalance: Double,
    val availableBalance: Double,
    val currency: String,
    val lastUpdated: Long = 0L
)

/**
 * Cached Room entity representing a single account transaction posting.
 *
 * Indexed on `(accountId, postingDate)` to accelerate recent-posting queries across screens,
 * widgets, and analytics.
 *
 * @property id Auto-generated local primary key.
 * @property accountId Owning Investec account identifier.
 * @property type Flow direction (`"CREDIT"` or `"DEBIT"`).
 * @property transactionType Categorized rail/type (e.g., `"CardPurchase"`, `"Transfer"`).
 * @property status Settlement status (e.g., `"POSTED"` or `"PENDING"`).
 * @property description Merchant or payment reference text.
 * @property amount Positive transaction magnitude in the account's currency.
 * @property runningBalance Account ledger balance immediately following this transaction.
 * @property postingDate ISO-8601 posting date (`yyyy-MM-dd`), if settled.
 * @property transactionDate ISO-8601 value/initiation date (`yyyy-MM-dd`), if provided.
 * @property uuid Optional Investec-assigned unique transaction identifier.
 */
@Serializable
@Entity(
    tableName = "transactions",
    indices = [Index(value = ["accountId", "postingDate"])]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: String,
    val type: String, // CREDIT or DEBIT
    val transactionType: String,
    val status: String,
    val description: String,
    val amount: Double,
    val runningBalance: Double,
    val postingDate: String?,
    val transactionDate: String?,
    val uuid: String?
)

/** OAuth2 client-credentials token response returned by Investec Identity v2. */
@Serializable
data class TokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String,
    @SerialName("expires_in") val expiresIn: Long,
    val scope: String? = null
)

/** Generic envelope wrapping Investec OpenAPI JSON response payloads under `data`. */
@Serializable
data class ApiResponseWrapper<T>(
    val data: T
)

/** Container for the list of accounts returned by `GET za/pb/v1/accounts`. */
@Serializable
data class AccountsData(
    val accounts: List<ApiAccount>
)

/** Network DTO for a single Investec bank account before balance enrichment. */
@Serializable
data class ApiAccount(
    val accountId: String,
    val accountNumber: String,
    val accountName: String,
    val referenceName: String,
    val productName: String,
    val kycCompliant: Boolean,
    val profileId: String,
    val profileName: String
)

/** Network DTO for balance figures returned by `GET za/pb/v1/accounts/{id}/balance`. */
@Serializable
data class ApiBalance(
    val accountId: String,
    val currentBalance: Double,
    val availableBalance: Double,
    val budgetBalance: Double? = null,
    val straightBalance: Double? = null,
    val cashBalance: Double? = null,
    val currency: String
)

/** Container for transactions returned by `GET za/pb/v1/accounts/{id}/transactions`. */
@Serializable
data class TransactionsData(
    val transactions: List<ApiTransaction>
)

/** Network DTO for a single transaction entry returned by the Investec OpenAPI. */
@Serializable
data class ApiTransaction(
    val accountId: String? = null,
    val type: String,
    val transactionType: String? = null,
    val status: String,
    val description: String,
    val amount: Double,
    val runningBalance: Double? = null,
    val postingDate: String? = null,
    val transactionDate: String? = null,
    val uuid: String? = null
)

/** Container for beneficiaries returned by `GET za/pb/v1/accounts/beneficiaries`. */
@Serializable
data class BeneficiariesData(
    val beneficiaries: List<ApiBeneficiary>
)

/** Network DTO describing a configured Investec payment beneficiary. */
@Serializable
data class ApiBeneficiary(
    val beneficiaryId: String,
    val accountNumber: String,
    val code: String,
    val bank: String,
    val beneficiaryName: String,
    val lastPaymentAmount: Double? = null,
    val lastPaymentDate: String? = null
)

/** Container for cards returned by `GET za/v1/cards`. */
@Serializable
data class CardsData(
    val cards: List<ApiCard>
)

/** Network DTO representing a linked Investec debit or credit card. */
@Serializable
data class ApiCard(
    val cardId: String,
    val cardNumber: String,
    val status: String,
    val cardType: String,
    val brand: String
)

/** Request body for submitting one or more beneficiary payments via `paymultiple`. */
@Serializable
data class PaymentRequest(
    val paymentList: List<PaymentItem>
)

/** Individual beneficiary payment instruction within a [PaymentRequest]. */
@Serializable
data class PaymentItem(
    val beneficiaryId: String,
    val amount: String,
    val myReference: String,
    val theirReference: String
)

/** Response payload returned by `POST za/pb/v1/accounts/{id}/paymultiple`. */
@Serializable
data class PaymentResponse(
    val transferList: List<PaymentResult>? = null,
    val paymentList: List<PaymentResult>? = null
)

/** Outcome details for a single beneficiary payment instruction. */
@Serializable
data class PaymentResult(
    val paymentId: String? = null,
    val status: String? = null,
    val message: String? = null
)

/** Request body for submitting one or more inter-account transfers via `transfermultiple`. */
@Serializable
data class TransferRequest(
    val transferList: List<TransferItem>
)

/** Individual inter-account transfer instruction within a [TransferRequest]. */
@Serializable
data class TransferItem(
    val beneficiaryAccountId: String,
    val amount: String,
    val myReference: String,
    val theirReference: String
)

/** Response payload returned by `POST za/pb/v1/accounts/{id}/transfermultiple`. */
@Serializable
data class TransferResponse(
    val transferList: List<TransferResult>? = null
)

/** Outcome details for a single inter-account transfer instruction. */
@Serializable
data class TransferResult(
    val transferId: String? = null,
    val status: String? = null,
    val message: String? = null
)
