package com.example.wear.presentation.transactions

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListHeaderDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.RadioButton
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.ScrollIndicator
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import com.example.data.model.BankAccountEntity
import com.example.wear.presentation.getCurrencySymbol
import com.example.wear.presentation.theme.WearBankingTheme
import java.text.DecimalFormat

/**
 * Wear OS Material 3 Expressive account selection screen allowing users to filter by All Accounts
 * or an individual Investec account via [RadioButton] items, or navigate to connection settings.
 */
@Composable
fun AccountPickerScreen(
    accounts: List<BankAccountEntity>,
    selectedAccountId: String,
    useSandbox: Boolean = false,
    onAccountSelected: (String) -> Unit,
    onConnectionSettingsRequested: () -> Unit,
    onBackClicked: () -> Unit
) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val df = remember { DecimalFormat("#,##0.00") }

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = {
            if (!LocalScrollCaptureInProgress.current) {
                ScrollIndicator(state = columnState)
            }
        },
        edgeButton = {
            EdgeButton(
                onClick = onBackClicked,
                modifier = Modifier.scrollable(
                    columnState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = rememberOverscrollEffect()
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Done",
                    modifier = Modifier.size(ButtonDefaults.IconSize)
                )
            }
        }
    ) { contentPadding ->
        TransformingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = columnState,
            contentPadding = contentPadding
        ) {
            item {
                ListHeader(
                    transformation = SurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                        .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding)
                ) {
                    Text(
                        text = "Select Account",
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // Option: All Accounts
            item {
                RadioButton(
                    selected = selectedAccountId == "ALL",
                    onSelect = { onAccountSelected("ALL") },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalance,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                    },
                    label = {
                        Text(
                            text = "All Accounts",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = "${accounts.size} linked accounts",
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

            // Individual Accounts
            items(items = accounts, key = { it.accountId }) { account ->
                val symbol = getCurrencySymbol(account.currency)
                val formattedBalance = "$symbol${df.format(account.availableBalance)}"
                val maskedAccNum = maskAccNum(account.accountNumber)

                RadioButton(
                    selected = selectedAccountId == account.accountId,
                    onSelect = { onAccountSelected(account.accountId) },
                    label = {
                        Text(
                            text = account.accountName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = "$maskedAccNum • $formattedBalance",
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

            // Connection Settings Button
            item {
                FilledTonalButton(
                    onClick = onConnectionSettingsRequested,
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                    },
                    label = {
                        Text(
                            text = "Connection Settings",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = if (useSandbox) "Sandbox Mode" else "Secure API Mode",
                            color = if (useSandbox) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            },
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

private fun maskAccNum(accNum: String): String {
    return if (accNum.length > 4) "•••• ${accNum.takeLast(4)}" else accNum
}

@WearPreviewDevices
@Composable
private fun AccountPickerScreenPreview() {
    val sampleAccounts = listOf(
        BankAccountEntity(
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
    )
    WearBankingTheme(useDynamicColor = false) {
        AppScaffold {
            AccountPickerScreen(
                accounts = sampleAccounts,
                selectedAccountId = "acc-1",
                useSandbox = true,
                onAccountSelected = {},
                onConnectionSettingsRequested = {},
                onBackClicked = {}
            )
        }
    }
}
