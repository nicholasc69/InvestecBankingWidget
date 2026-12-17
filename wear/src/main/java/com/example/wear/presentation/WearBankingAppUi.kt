package com.example.wear.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.wear.compose.foundation.AmbientMode
import androidx.wear.compose.foundation.LocalAmbientModeManager
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.navigation3.rememberSwipeDismissableSceneStrategy
import com.example.data.model.TransactionEntity
import com.example.wear.presentation.theme.WearBankingTheme
import com.example.wear.presentation.transactions.AccountPickerScreen
import com.example.wear.presentation.transactions.ConnectionSettingsScreen
import com.example.wear.presentation.transactions.TransactionDetailScreen
import com.example.wear.presentation.transactions.TransactionsScreen
import com.example.wear.presentation.transactions.TransactionsViewModel
import kotlinx.serialization.Serializable

/** Navigation 3 destination key for the primary Wear OS transactions list screen. */
@Serializable
data object TransactionsRoute : NavKey

/** Navigation 3 destination key for the Wear OS account selection screen. */
@Serializable
data object AccountPickerRoute : NavKey

/** Navigation 3 destination key for the Wear OS API mode and phone credential sync screen. */
@Serializable
data object ConnectionSettingsRoute : NavKey

/**
 * Navigation 3 destination key for the Wear OS transaction detail screen.
 *
 * @property transactionId Local Room primary key of the selected transaction.
 * @property transactionUuid Optional Investec UUID used to match the transaction after re-syncs.
 */
@Serializable
data class TransactionDetailRoute(
    val transactionId: Long,
    val transactionUuid: String? = null
) : NavKey

/**
 * Root Wear Compose Material 3 composable hosting a single [AppScaffold] and Navigation 3
 * [NavDisplay] with swipe-to-dismiss navigation across all Wear banking screens.
 */
@Composable
fun WearBankingAppUi(
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    WearBankingTheme {
        val backStack = rememberNavBackStack(TransactionsRoute)
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val ambientModeManager = LocalAmbientModeManager.current
        val isAmbient = ambientModeManager?.currentAmbientMode is AmbientMode.Ambient
        var selectedTransaction by remember { mutableStateOf<TransactionEntity?>(null) }

        AppScaffold {
            NavDisplay(
                backStack = backStack,
                onBack = {
                    if (backStack.size > 1) {
                        backStack.removeLastOrNull()
                    }
                },
                sceneStrategies = listOf(rememberSwipeDismissableSceneStrategy()),
                entryProvider = entryProvider {
                    entry<TransactionsRoute> {
                        TransactionsScreen(
                            uiState = uiState,
                            isAmbient = isAmbient,
                            onTransactionClicked = { tx ->
                                selectedTransaction = tx
                                backStack.add(
                                    TransactionDetailRoute(
                                        transactionId = tx.id,
                                        transactionUuid = tx.uuid
                                    )
                                )
                            },
                            onAccountPickerRequested = {
                                backStack.add(AccountPickerRoute)
                            },
                            onFilterSelected = { filter ->
                                viewModel.setFilter(filter)
                            },
                            onRefreshClicked = {
                                viewModel.syncData()
                            },
                            onClearError = {
                                viewModel.clearError()
                            }
                        )
                    }

                    entry<AccountPickerRoute> {
                        AccountPickerScreen(
                            accounts = uiState.accounts,
                            selectedAccountId = uiState.selectedAccountId,
                            useSandbox = uiState.useSandbox,
                            onAccountSelected = { accountId ->
                                viewModel.selectAccount(accountId)
                                backStack.removeLastOrNull()
                            },
                            onConnectionSettingsRequested = {
                                backStack.add(ConnectionSettingsRoute)
                            },
                            onBackClicked = {
                                backStack.removeLastOrNull()
                            }
                        )
                    }

                    entry<ConnectionSettingsRoute> {
                        ConnectionSettingsScreen(
                            useSandbox = uiState.useSandbox,
                            hasCredentials = uiState.hasCredentials,
                            clientIdMasked = uiState.clientIdMasked,
                            statusMessage = uiState.connectionStatusMessage,
                            isSyncing = uiState.isSyncing,
                            onToggleSandbox = { useSandbox ->
                                viewModel.setUseSandbox(useSandbox)
                            },
                            onFetchCredentials = {
                                viewModel.fetchCredentialsFromPhone()
                            },
                            onBackClicked = {
                                backStack.removeLastOrNull()
                            }
                        )
                    }

                    entry<TransactionDetailRoute> { route ->
                        val tx = uiState.transactions.firstOrNull { candidate ->
                            (route.transactionUuid != null && candidate.uuid == route.transactionUuid) ||
                                candidate.id == route.transactionId
                        } ?: selectedTransaction

                        if (tx != null) {
                            TransactionDetailScreen(
                                transaction = tx,
                                currencySymbol = getCurrencySymbol(
                                    uiState.selectedAccount?.currency ?: "ZAR"
                                ),
                                onBackClicked = {
                                    backStack.removeLastOrNull()
                                }
                            )
                        } else {
                            LaunchedEffect(Unit) {
                                backStack.removeLastOrNull()
                            }
                        }
                    }
                }
            )
        }
    }
}

/** Maps an ISO-4217 [currency] code to its formatted Wear display prefix (e.g., `"R "`). */
internal fun getCurrencySymbol(currency: String): String {
    return when (currency.uppercase()) {
        "ZAR" -> "R "
        "USD" -> "$ "
        "EUR" -> "€ "
        "GBP" -> "£ "
        else -> "$currency "
    }
}
