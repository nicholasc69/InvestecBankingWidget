package com.example.wear.widget

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.remote.creation.compose.action.rememberPendingIntentAction
import androidx.compose.remote.creation.compose.layout.RemoteAlignment
import androidx.compose.remote.creation.compose.layout.RemoteArrangement
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteColumn
import androidx.compose.remote.creation.compose.layout.RemoteComposable
import androidx.compose.remote.creation.compose.layout.RemoteRow
import androidx.compose.remote.creation.compose.modifier.RemoteModifier
import androidx.compose.remote.creation.compose.modifier.background
import androidx.compose.remote.creation.compose.modifier.clickable
import androidx.compose.remote.creation.compose.modifier.fillMaxSize
import androidx.compose.remote.creation.compose.modifier.fillMaxWidth
import androidx.compose.remote.creation.compose.modifier.padding
import androidx.compose.remote.creation.compose.state.rc
import androidx.compose.remote.creation.compose.state.rdp
import androidx.compose.remote.creation.compose.state.rs
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.glance.wear.AssociateWithGlanceWearWidget
import androidx.glance.wear.GlanceWearWidget
import androidx.glance.wear.GlanceWearWidgetService
import androidx.glance.wear.WearWidgetData
import androidx.glance.wear.WearWidgetDocument
import androidx.glance.wear.core.ContainerInfo
import androidx.glance.wear.core.WearWidgetParams
import androidx.glance.wear.tooling.preview.RectangularAllWidgetPreviewParams
import androidx.glance.wear.tooling.preview.RoundAllWidgetPreviewParams
import androidx.glance.wear.tooling.preview.SquircleAllWidgetPreviewParams
import androidx.glance.wear.tooling.preview.WearWidgetPreview
import androidx.wear.compose.remote.material3.RemoteButton
import androidx.wear.compose.remote.material3.RemoteText
import com.example.data.model.BankAccountEntity
import com.example.data.model.TransactionEntity
import com.example.data.repository.BankRepository
import com.example.wear.presentation.MainActivity
import com.example.wear.presentation.getCurrencySymbol
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.DecimalFormat

/** Hilt entry point granting [BankWearWidget] and [BankWearWidgetUpdateReceiver] access to [BankRepository]. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface BankWearWidgetEntryPoint {
    fun bankRepository(): BankRepository
}

/**
 * [GlanceWearWidgetService] provider binding [BankWearWidget] to the Wear OS widget host.
 */
@AssociateWithGlanceWearWidget(BankWearWidget::class)
class BankWearWidgetService : GlanceWearWidgetService() {
    override val widget: GlanceWearWidget = BankWearWidget()
}

/**
 * Glance Wear + Remote Compose widget displaying the primary Investec account balance, masked
 * account number, latest transaction summary, and a one-tap refresh button.
 *
 * Adapts layout density between `CONTAINER_TYPE_SMALL` and `CONTAINER_TYPE_LARGE` surfaces.
 *
 * @property previewAccount Optional fixture account injected for `@Preview` and unit tests.
 * @property previewTotalAccounts Optional fixture account count for previews and tests.
 * @property previewLastTx Optional fixture latest transaction for previews and tests.
 */
class BankWearWidget(
    private val previewAccount: BankAccountEntity? = null,
    private val previewTotalAccounts: Int = 0,
    private val previewLastTx: TransactionEntity? = null
) : GlanceWearWidget() {

    override suspend fun provideWidgetData(
        context: Context,
        params: WearWidgetParams,
    ): WearWidgetData {
        val isLarge = params.containerType == ContainerInfo.CONTAINER_TYPE_LARGE

        val (primaryAccount, totalAccounts, lastTx) = resolveSnapshot(context)

        return buildWidgetDocument(
            isLarge = isLarge,
            primaryAccount = primaryAccount,
            totalAccounts = totalAccounts,
            lastTx = lastTx
        )
    }

    private fun buildWidgetDocument(
        isLarge: Boolean,
        primaryAccount: BankAccountEntity?,
        totalAccounts: Int,
        lastTx: TransactionEntity?
    ): WearWidgetData = WearWidgetDocument(
        background = {
            RemoteBox(
                modifier = RemoteModifier.fillMaxSize()
                    .background(Color(0xFF001B3E).rc)
            )
        }
    ) {
        BankWearWidgetContent(
            isLarge = isLarge,
            account = primaryAccount,
            totalAccounts = totalAccounts,
            lastTx = lastTx
        )
    }

    private suspend fun resolveSnapshot(
        context: Context
    ): Triple<BankAccountEntity?, Int, TransactionEntity?> {
        if (previewAccount != null) {
            return Triple(previewAccount, previewTotalAccounts.coerceAtLeast(1), previewLastTx)
        }
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                BankWearWidgetEntryPoint::class.java
            )
            val repository = entryPoint.bankRepository()
            val accounts = repository.getAccounts()
            val primary = accounts.firstOrNull()
            val tx = primary?.let { repository.getLastFiveTransactions(it.accountId).firstOrNull() }
            Triple(primary, accounts.size, tx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Unable to read cached accounts for Wear widget: ${e.message}")
            Triple(null, 0, null)
        }
    }

    companion object {
        private const val TAG = "BankWearWidget"
        const val ACTION_REFRESH_WEAR_WIDGET = "com.example.wear.ACTION_REFRESH_WEAR_WIDGET"
        private val updateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** Suspends while requesting all active [BankWearWidget] instances to re-render. */
        suspend fun requestUpdate(context: Context) {
            BankWearWidget().triggerUpdateAll(context.applicationContext)
        }

        /** Asynchronously requests all active [BankWearWidget] instances to re-render. */
        fun requestUpdateAsync(context: Context) {
            val appContext = context.applicationContext
            updateScope.launch {
                try {
                    BankWearWidget().triggerUpdateAll(appContext)
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to refresh Wear widget", t)
                }
            }
        }
    }
}

@RemoteComposable
@Composable
private fun BankWearWidgetContent(
    isLarge: Boolean,
    account: BankAccountEntity?,
    totalAccounts: Int,
    lastTx: TransactionEntity?
) {
    val openAppAction = rememberPendingIntentAction { ctx ->
        val intent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        PendingIntent.getActivity(
            ctx,
            200,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    val refreshAction = rememberPendingIntentAction { ctx ->
        val intent = Intent(ctx, BankWearWidgetUpdateReceiver::class.java).apply {
            action = BankWearWidget.ACTION_REFRESH_WEAR_WIDGET
        }
        PendingIntent.getBroadcast(
            ctx,
            201,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    val df = DecimalFormat("#,##0.00")

    RemoteColumn(
        modifier = RemoteModifier.fillMaxSize()
            .padding(if (isLarge) 12.rdp else 8.rdp)
            .clickable(openAppAction),
        verticalArrangement = RemoteArrangement.Center,
        horizontalAlignment = RemoteAlignment.CenterHorizontally
    ) {
        RemoteText(
            text = "INVESTEC BANK".rs,
            color = Color(0xFFC5A059).rc
        )

        if (account != null) {
            val symbol = getCurrencySymbol(account.currency)
            val balanceText = "$symbol${df.format(account.availableBalance)}"
            val masked = maskAccountNumber(account.accountNumber)

            if (isLarge) {
                RemoteText(
                    text = account.accountName.rs,
                    color = Color(0xFFD6E3FF).rc,
                    modifier = RemoteModifier.padding(top = 2.rdp)
                )
            }

            RemoteText(
                text = balanceText.rs,
                color = Color.White.rc,
                modifier = RemoteModifier.padding(top = 2.rdp)
            )

            RemoteText(
                text = (if (isLarge) "Available • $masked" else masked).rs,
                color = Color(0xFF80D4FF).rc,
                modifier = RemoteModifier.padding(top = 2.rdp)
            )

            if (isLarge) {
                val summaryLine = if (lastTx != null) {
                    val sign = if (lastTx.type.equals("DEBIT", ignoreCase = true)) "-" else "+"
                    "Last: $sign$symbol${df.format(lastTx.amount)}"
                } else if (totalAccounts > 1) {
                    "$totalAccounts Accounts Linked"
                } else {
                    "Tap to view transactions"
                }

                RemoteRow(
                    modifier = RemoteModifier.fillMaxWidth().padding(top = 6.rdp),
                    horizontalArrangement = RemoteArrangement.spacedBy(6.rdp, RemoteAlignment.CenterHorizontally),
                    verticalAlignment = RemoteAlignment.CenterVertically
                ) {
                    RemoteText(
                        text = summaryLine.rs,
                        color = Color(0xFFD6E3FF).rc
                    )
                    RemoteButton(onClick = refreshAction) {
                        RemoteText(text = "Sync".rs)
                    }
                }
            }
        } else {
            RemoteText(
                text = "No Accounts".rs,
                color = Color.White.rc,
                modifier = RemoteModifier.padding(top = 4.rdp)
            )
            RemoteText(
                text = "Tap to sync Investec".rs,
                color = Color(0xFF94A3B8).rc,
                modifier = RemoteModifier.padding(top = 2.rdp)
            )
            if (isLarge) {
                RemoteButton(
                    onClick = refreshAction,
                    modifier = RemoteModifier.padding(top = 6.rdp)
                ) {
                    RemoteText(text = "Refresh".rs)
                }
            }
        }
    }
}

/**
 * Non-exported [BroadcastReceiver] invoked by the Wear widget's Remote Compose `Sync` button to
 * synchronize account data in the background and refresh all [BankWearWidget] instances.
 */
class BankWearWidgetUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BankWearWidget.ACTION_REFRESH_WEAR_WIDGET) return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                try {
                    val entryPoint = EntryPointAccessors.fromApplication(
                        appContext,
                        BankWearWidgetEntryPoint::class.java
                    )
                    entryPoint.bankRepository().syncData()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("BankWearWidgetReceiver", "Background sync skipped: ${e.message}")
                }
                BankWearWidget.requestUpdate(appContext)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e("BankWearWidgetReceiver", "Failed to update Wear widget", t)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

private fun maskAccountNumber(accNum: String): String {
    return if (accNum.length > 4) "•••• ${accNum.takeLast(4)}" else accNum
}

private fun samplePreviewWidget(): BankWearWidget {
    val account = BankAccountEntity(
        accountId = "acc-preview",
        accountNumber = "1001237890",
        accountName = "Private Bank Account",
        referenceName = "Primary",
        productName = "Private Bank",
        kycCompliant = true,
        profileId = "prof-1",
        profileName = "Client",
        currentBalance = 54321.0,
        availableBalance = 54321.0,
        currency = "ZAR"
    )
    val tx = TransactionEntity(
        id = 1L,
        accountId = "acc-preview",
        type = "DEBIT",
        transactionType = "Card",
        status = "POSTED",
        description = "Coffee Shop",
        amount = 150.0,
        runningBalance = 54171.0,
        postingDate = "2026-08-01",
        transactionDate = "2026-08-01",
        uuid = "tx-preview"
    )
    return BankWearWidget(
        previewAccount = account,
        previewTotalAccounts = 2,
        previewLastTx = tx
    )
}

@Preview(
    name = "Squircle",
    device = "spec:width=1000dp,height=1000dp,dpi=320",
)
@Composable
fun BankWearWidgetSquirclePreview(
    @PreviewParameter(SquircleAllWidgetPreviewParams::class)
    params: WearWidgetParams,
) {
    WearWidgetPreview(samplePreviewWidget(), params)
}

@Preview(
    name = "Round",
    device = "spec:width=1000dp,height=1000dp,dpi=320",
)
@Composable
fun BankWearWidgetRoundPreview(
    @PreviewParameter(RoundAllWidgetPreviewParams::class)
    params: WearWidgetParams,
) {
    WearWidgetPreview(samplePreviewWidget(), params)
}

@Preview(
    name = "Widget Preview Asset",
    device = "spec:width=1000dp,height=1000dp,dpi=320",
)
@Composable
fun BankWearWidgetCatalogPreview(
    @PreviewParameter(RectangularAllWidgetPreviewParams::class)
    params: WearWidgetParams,
) {
    WearWidgetPreview(samplePreviewWidget(), params)
}
