package com.example.wear.presentation.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.CompactButtonDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListHeaderDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.OutlinedCard
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.ScrollIndicator
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import com.example.data.model.BankAccountEntity
import com.example.data.model.TransactionEntity
import com.example.wear.presentation.getCurrencySymbol
import com.example.wear.presentation.theme.WearBankingTheme
import java.text.DecimalFormat

/**
 * Primary Wear OS Material 3 Expressive screen displaying the active account balance summary,
 * transaction filter controls, income/expense totals, and recent transactions in a
 * [TransformingLazyColumn] with a bottom refresh [EdgeButton].
 */
@Composable
fun TransactionsScreen(
    uiState: WearTransactionsUiState,
    isAmbient: Boolean = false,
    onTransactionClicked: (TransactionEntity) -> Unit,
    onAccountPickerRequested: () -> Unit,
    onFilterSelected: (TransactionFilter) -> Unit,
    onRefreshClicked: () -> Unit,
    onClearError: () -> Unit
) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val df = remember { DecimalFormat("#,##0.00") }
    val currencySymbol = getCurrencySymbol(uiState.selectedAccount?.currency ?: "ZAR")

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = {
            if (!LocalScrollCaptureInProgress.current) {
                ScrollIndicator(state = columnState)
            }
        },
        edgeButton = {
            if (!isAmbient) {
                EdgeButton(
                    onClick = onRefreshClicked,
                    enabled = !uiState.isSyncing,
                    modifier = Modifier.scrollable(
                        columnState,
                        orientation = Orientation.Vertical,
                        reverseDirection = true,
                        overscrollEffect = rememberOverscrollEffect()
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh sync",
                        modifier = Modifier.size(ButtonDefaults.IconSize)
                    )
                }
            }
        }
    ) { contentPadding ->
        TransformingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = columnState,
            contentPadding = contentPadding
        ) {
            // 1. Account Summary Card
            item {
                AccountSummaryHeader(
                    selectedAccount = uiState.selectedAccount,
                    totalAccounts = uiState.accounts.size,
                    isAmbient = isAmbient,
                    onAccountPickerRequested = onAccountPickerRequested,
                    transformation = SurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                        .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding)
                )
            }

            // 2. Filter Bar (ALL, DEBIT, CREDIT, PENDING)
            if (!isAmbient) {
                item {
                    FilterButtonRow(
                        activeFilter = uiState.filter,
                        onFilterSelected = onFilterSelected,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CompactButtonDefaults.minimumVerticalListContentPadding)
                    )
                }
            }

            // 3. Sync Error Card (if any)
            val err = uiState.errorMessage
            if (err != null) {
                item {
                    Card(
                        onClick = onClearError,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding)
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Tap to dismiss",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 4. Sync Progress Indicator
            if (uiState.isSyncing && !isAmbient) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Syncing...",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 5. Income / Expense Summary Header
            if (uiState.transactions.isNotEmpty()) {
                item {
                    ListHeader(
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            if (uiState.totalIncome > 0.0) {
                                Text(
                                    text = "+$currencySymbol${df.format(uiState.totalIncome)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (uiState.totalExpenses > 0.0) {
                                Text(
                                    text = "-$currencySymbol${df.format(uiState.totalExpenses)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 6. Transactions List or Empty State
            if (uiState.transactions.isEmpty() && !uiState.isSyncing) {
                item {
                    OutlinedCard(
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding)
                    ) {
                        Text(
                            text = "No Transactions Found",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap Refresh below to sync from Investec",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                items(
                    items = uiState.transactions,
                    key = { tx -> tx.uuid ?: "${tx.accountId}_${tx.id}" }
                ) { tx ->
                    TransactionCardItem(
                        transaction = tx,
                        currencySymbol = currencySymbol,
                        df = df,
                        isAmbient = isAmbient,
                        onClick = { onTransactionClicked(tx) },
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding)
                    )
                }
            }

            // 7. Switch Account Button
            if (!isAmbient) {
                item {
                    FilledTonalButton(
                        onClick = onAccountPickerRequested,
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Switch account",
                                modifier = Modifier.size(ButtonDefaults.IconSize)
                            )
                        },
                        label = {
                            Text(
                                text = "Accounts & Settings",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding)
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountSummaryHeader(
    selectedAccount: BankAccountEntity?,
    totalAccounts: Int,
    isAmbient: Boolean,
    onAccountPickerRequested: () -> Unit,
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier
) {
    val df = remember { DecimalFormat("#,##0.00") }
    val title = selectedAccount?.accountName ?: "All Accounts"
    val symbol = getCurrencySymbol(selectedAccount?.currency ?: "ZAR")
    val balanceText = if (selectedAccount != null) {
        "$symbol${df.format(selectedAccount.availableBalance)}"
    } else {
        "$totalAccounts Accounts"
    }
    val subtitleText = if (selectedAccount != null) {
        "Available • ${maskAccNum(selectedAccount.accountNumber)}"
    } else {
        "Tap to filter or configure"
    }

    val colors = if (isAmbient) {
        CardDefaults.outlinedCardColors()
    } else {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            titleColor = MaterialTheme.colorScheme.onPrimaryContainer,
            subtitleColor = MaterialTheme.colorScheme.primary
        )
    }

    TitleCard(
        onClick = onAccountPickerRequested,
        colors = colors,
        transformation = transformation,
        modifier = modifier,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        subtitle = {
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    ) {
        Text(
            text = balanceText,
            style = MaterialTheme.typography.numeralMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FilterButtonRow(
    activeFilter: TransactionFilter,
    onFilterSelected: (TransactionFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val pairs = TransactionFilter.entries.chunked(2)
        pairs.forEach { rowFilters ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
            ) {
                rowFilters.forEach { filter ->
                    val isSelected = activeFilter == filter
                    val labelText = when (filter) {
                        TransactionFilter.ALL -> "All"
                        TransactionFilter.DEBIT -> "Debits"
                        TransactionFilter.CREDIT -> "Credits"
                        TransactionFilter.PENDING -> "Pending"
                    }
                    CompactButton(
                        onClick = { onFilterSelected(filter) },
                        colors = if (isSelected) {
                            ButtonDefaults.buttonColors()
                        } else {
                            ButtonDefaults.filledTonalButtonColors()
                        },
                        label = {
                            Text(
                                text = labelText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionCardItem(
    transaction: TransactionEntity,
    currencySymbol: String,
    df: DecimalFormat,
    isAmbient: Boolean,
    onClick: () -> Unit,
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier
) {
    val isCredit = transaction.type.equals("CREDIT", ignoreCase = true)
    val amountColor = if (isCredit) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val signSymbol = if (isCredit) "+" else "-"
    val formattedAmount = "$signSymbol$currencySymbol${df.format(transaction.amount)}"
    val badgeColor = if (isCredit) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.error
    }

    Card(
        onClick = onClick,
        colors = if (isAmbient) {
            CardDefaults.outlinedCardColors()
        } else {
            CardDefaults.cardColors()
        },
        transformation = transformation,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(
                        color = badgeColor.copy(alpha = 0.18f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isCredit) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = if (isCredit) "Credit" else "Debit",
                    tint = badgeColor,
                    modifier = Modifier.size(14.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.description,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = transaction.postingDate ?: transaction.transactionDate ?: transaction.transactionType,
                    style = MaterialTheme.typography.bodyExtraSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Text(
                text = formattedAmount,
                style = MaterialTheme.typography.labelSmall,
                color = amountColor,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                maxLines = 1
            )
        }
    }
}

private fun maskAccNum(accNum: String): String {
    return if (accNum.length > 4) "•••• ${accNum.takeLast(4)}" else accNum
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
private fun TransactionsScreenPreview() {
    val sampleAccount = BankAccountEntity(
        accountId = "acc-1",
        accountNumber = "1001234567",
        accountName = "Private Bank",
        referenceName = "Primary",
        productName = "Private Bank Account",
        kycCompliant = true,
        profileId = "prof-1",
        profileName = "Client",
        currentBalance = 54321.0,
        availableBalance = 52100.0,
        currency = "ZAR"
    )
    val sampleTxs = listOf(
        TransactionEntity(
            id = 1L,
            accountId = "acc-1",
            type = "DEBIT",
            transactionType = "Card",
            status = "POSTED",
            description = "Woolworths Food",
            amount = 450.50,
            runningBalance = 52100.0,
            postingDate = "2026-08-01",
            transactionDate = "2026-08-01",
            uuid = "tx-1"
        ),
        TransactionEntity(
            id = 2L,
            accountId = "acc-1",
            type = "CREDIT",
            transactionType = "EFT",
            status = "POSTED",
            description = "Salary Deposit",
            amount = 25000.0,
            runningBalance = 52550.50,
            postingDate = "2026-08-01",
            transactionDate = "2026-08-01",
            uuid = "tx-2"
        )
    )
    WearBankingTheme(useDynamicColor = false) {
        AppScaffold {
            TransactionsScreen(
                uiState = WearTransactionsUiState(
                    accounts = listOf(sampleAccount),
                    selectedAccountId = sampleAccount.accountId,
                    selectedAccount = sampleAccount,
                    transactions = sampleTxs,
                    totalIncome = 25000.0,
                    totalExpenses = 450.50
                ),
                onTransactionClicked = {},
                onAccountPickerRequested = {},
                onFilterSelected = {},
                onRefreshClicked = {},
                onClearError = {}
            )
        }
    }
}
