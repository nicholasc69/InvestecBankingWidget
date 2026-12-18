package com.example.receiver

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.WidgetUnlockActivity
import com.example.data.local.BankDatabase
import com.example.data.model.BankAccountEntity
import com.example.data.model.TransactionEntity
import com.example.data.repository.BankRepository
import com.example.security.WidgetLockManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Responsive layout tiers for the Jetpack Glance home screen widget across phone cover screens
 * and unfolded inner displays.
 */
enum class WidgetLayoutTier {
    /** Galaxy Z Fold 8 5.5" Cover Screen compact grid or small resized widget. */
    COVER_COMPACT,

    /** Standard 4x2 / Cover tall single-column widget. */
    STANDARD_MEDIUM,

    /** Galaxy Z Fold 8 7.6" Main Inner Screen wide 2-column widget. */
    MAIN_EXPANDED
}

/**
 * Maps a Glance widget [size] bucket to its corresponding [WidgetLayoutTier].
 *
 * @param size Current widget dimensions in `dp`.
 */
fun resolveWidgetLayoutTier(size: DpSize): WidgetLayoutTier {
    return when {
        size.width >= 420.dp -> WidgetLayoutTier.MAIN_EXPANDED
        size.width < 260.dp || size.height < 160.dp -> WidgetLayoutTier.COVER_COMPACT
        else -> WidgetLayoutTier.STANDARD_MEDIUM
    }
}

/**
 * [GlanceAppWidgetReceiver] hosting [BankGlanceWidget] and reacting to `USER_PRESENT` and lock
 * lifecycle events to enforce biometric privacy on the home screen.
 */
class BankWidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BankGlanceWidget()

    companion object {
        private const val TAG = "BankWidgetProvider"
        const val ACTION_LOCK_WIDGET = "com.example.receiver.ACTION_LOCK_WIDGET"
        const val ACTION_UNLOCK_WIDGET = "com.example.receiver.ACTION_UNLOCK_WIDGET"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "onReceive triggered action: ${intent.action}")
        val isLockAction = intent.action == ACTION_LOCK_WIDGET
        val isUserPresentAction = intent.action == Intent.ACTION_USER_PRESENT

        if (isLockAction || isUserPresentAction) {
            if (isLockAction || !WidgetLockManager.isSessionValid(context)) {
                WidgetLockManager.markLocked(context)
            }
        }

        super.onReceive(context, intent)

        if (intent.action == ACTION_UNLOCK_WIDGET) {
            refreshGlanceAsync(context.applicationContext)
            return
        }

        if ((isLockAction || isUserPresentAction) && !WidgetLockManager.isUnlocked(context)) {
            refreshGlanceAsync(context.applicationContext)
        }
    }

    private fun refreshGlanceAsync(appContext: Context) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                BankGlanceWidget().updateAll(appContext)
            } catch (e: Exception) {
                Log.e(TAG, "Error updating glance widget: ${e.message}", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/** Hilt entry point granting [BankGlanceWidget] access to singleton database and repository instances. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface BankWidgetEntryPoint {
    fun bankDatabase(): BankDatabase
    fun bankRepository(): BankRepository
}

/**
 * Responsive Jetpack Glance home screen widget displaying Investec account balances and recent
 * transactions when unlocked, or a biometric lock overlay when locked or expired.
 */
class BankGlanceWidget : GlanceAppWidget() {

    companion object {
        val COVER_COMPACT_SIZE = DpSize(180.dp, 120.dp)
        val STANDARD_MEDIUM_SIZE = DpSize(280.dp, 180.dp)
        val MAIN_EXPANDED_SIZE = DpSize(420.dp, 180.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COVER_COMPACT_SIZE, STANDARD_MEDIUM_SIZE, MAIN_EXPANDED_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Log.d("BankGlanceWidget", "provideGlance called")
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            BankWidgetEntryPoint::class.java
        )
        val database = entryPoint.bankDatabase()
        val repository = entryPoint.bankRepository()

        var accounts = database.bankAccountDao().getAccounts()

        if (accounts.isEmpty()) {
            try {
                repository.syncData()
                accounts = database.bankAccountDao().getAccounts()
            } catch (e: Exception) {
                Log.e("BankGlanceWidget", "Widget auto-sync failed: ${e.message}", e)
            }
        }

        val activeAccount = accounts.firstOrNull()
        val transactions = activeAccount?.let {
            database.transactionDao().getAllTransactions(it.accountId).take(8)
        } ?: emptyList()

        provideContent {
            val isSessionValid = WidgetLockManager.isSessionValid(context)
            val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
            val isKeyguardLocked = keyguardManager.isKeyguardLocked

            val showUnlocked = isSessionValid && !isKeyguardLocked

            BankWidgetContent(
                context = context,
                showUnlocked = showUnlocked,
                account = activeAccount,
                transactions = transactions,
                allAccounts = accounts.take(3),
                widgetSize = LocalSize.current
            )
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable
    ) {
        Log.e("BankGlanceWidget", "Glance composition error for widget $appWidgetId", throwable)
        val fallback = RemoteViews(context.packageName, R.layout.bank_widget_error_fallback)
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }
}

/**
 * Root Glance composable rendering either the biometric lock screen or one of three responsive
 * banking dashboard tiers ([WidgetLayoutTier]).
 *
 * @param context Android context used to construct launch intents.
 * @param showUnlocked Whether the biometric session is valid and the keyguard is unlocked.
 * @param account Primary Investec account to highlight, or `null` if none cached.
 * @param transactions Recent transactions for [account].
 * @param allAccounts Up to three accounts shown in the expanded two-column tier.
 * @param widgetSize Current Glance container [DpSize].
 */
@SuppressLint("RestrictedApi", "NonObservableLocale")
@Composable
fun BankWidgetContent(
    context: Context,
    showUnlocked: Boolean,
    account: BankAccountEntity?,
    transactions: List<TransactionEntity>,
    allAccounts: List<BankAccountEntity> = listOfNotNull(account),
    widgetSize: DpSize = DpSize(280.dp, 180.dp)
) {
    val tier = resolveWidgetLayoutTier(widgetSize)
    val outerPadding = if (tier == WidgetLayoutTier.COVER_COMPACT) 8.dp else 12.dp

    val rootModifier = if (!showUnlocked) {
        val unlockIntent = Intent(context, WidgetUnlockActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_background))
            .padding(outerPadding)
            .clickable(actionStartActivity(unlockIntent))
    } else {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_background))
            .padding(outerPadding)
            .clickable(actionStartActivity(openAppIntent))
    }

    Box(modifier = rootModifier) {
        if (!showUnlocked) {
            LockedWidgetView(tier = tier)
        } else {
            when (tier) {
                WidgetLayoutTier.MAIN_EXPANDED -> ExpandedTwoColumnWidgetView(
                    primaryAccount = account,
                    secondaryAccounts = allAccounts.drop(1).take(2),
                    transactions = transactions.take(7)
                )

                WidgetLayoutTier.COVER_COMPACT -> CompactCoverWidgetView(
                    account = account,
                    transactions = transactions.take(2)
                )

                WidgetLayoutTier.STANDARD_MEDIUM -> StandardMediumWidgetView(
                    account = account,
                    transactions = transactions.take(5)
                )
            }
        }
    }
}

@Composable
private fun LockedWidgetView(tier: WidgetLayoutTier) {
    val iconSize = if (tier == WidgetLayoutTier.COVER_COMPACT) 30.dp else 40.dp
    val titleSize = if (tier == WidgetLayoutTier.COVER_COMPACT) 12.sp else 14.sp

    Column(
        modifier = GlanceModifier.fillMaxSize(),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_lock),
            contentDescription = "Locked",
            modifier = GlanceModifier.size(iconSize)
        )
        Spacer(modifier = GlanceModifier.height(if (tier == WidgetLayoutTier.COVER_COMPACT) 6.dp else 12.dp))
        Text(
            text = "Tap to Unlock",
            style = TextStyle(
                color = ColorProvider(Color(0xFF001B3E)),
                fontSize = titleSize,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = if (tier == WidgetLayoutTier.COVER_COMPACT) "Biometrics Required" else "Biometric Authentication Required",
            style = TextStyle(
                color = ColorProvider(Color(0xFF74777F)),
                fontSize = 10.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun CompactCoverWidgetView(
    account: BankAccountEntity?,
    transactions: List<TransactionEntity>
) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        WidgetHeaderRow(account = account, isCompact = true)
        Spacer(modifier = GlanceModifier.height(6.dp))
        AccountSummaryBlock(account = account, isCompact = true)

        if (transactions.isNotEmpty()) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                transactions.forEach { tx ->
                    WidgetTransactionRow(
                        tx = tx,
                        currencyIso = account?.currency ?: "ZAR",
                        isCompact = true
                    )
                }
            }
        }
    }
}

@Composable
private fun StandardMediumWidgetView(
    account: BankAccountEntity?,
    transactions: List<TransactionEntity>
) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        WidgetHeaderRow(account = account, isCompact = false)
        Spacer(modifier = GlanceModifier.height(8.dp))
        AccountSummaryBlock(account = account, isCompact = false)
        Spacer(modifier = GlanceModifier.height(8.dp))

        Text(
            text = "RECENT POSTINGS:",
            style = TextStyle(
                color = ColorProvider(Color(0xFF74777F)),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(modifier = GlanceModifier.height(4.dp))

        if (transactions.isEmpty()) {
            EmptyWidgetTransactionsText(hasAccount = account != null)
        } else {
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                transactions.forEach { tx ->
                    WidgetTransactionRow(
                        tx = tx,
                        currencyIso = account?.currency ?: "ZAR",
                        isCompact = false
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedTwoColumnWidgetView(
    primaryAccount: BankAccountEntity?,
    secondaryAccounts: List<BankAccountEntity>,
    transactions: List<TransactionEntity>
) {
    val df = DecimalFormat("#,##0.00")

    Column(modifier = GlanceModifier.fillMaxSize()) {
        WidgetHeaderRow(account = primaryAccount, isCompact = false)
        Spacer(modifier = GlanceModifier.height(8.dp))

        Row(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.Vertical.Top
        ) {
            // Left Column: Primary Account Balance + Secondary Account Pills
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
            ) {
                AccountSummaryBlock(account = primaryAccount, isCompact = false)

                if (secondaryAccounts.isNotEmpty()) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    Text(
                        text = "OTHER ACCOUNTS:",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF74777F)),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    secondaryAccounts.forEach { sec ->
                        val secSymbol = getCurrencySymbol(sec.currency)
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .background(ImageProvider(R.drawable.widget_account_background))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.Vertical.CenterVertically
                        ) {
                            Text(
                                text = sec.accountName,
                                style = TextStyle(
                                    color = ColorProvider(Color(0xFF1A1C1E)),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )
                            Spacer(modifier = GlanceModifier.width(4.dp))
                            Text(
                                text = "$secSymbol ${df.format(sec.availableBalance)}",
                                style = TextStyle(
                                    color = ColorProvider(Color(0xFF001B3E)),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = GlanceModifier.height(4.dp))
                    }
                }
            }

            Spacer(modifier = GlanceModifier.width(12.dp))

            // Right Column: Expanded Recent Postings Feed
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
            ) {
                Text(
                    text = "RECENT POSTINGS:",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF74777F)),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.height(4.dp))

                if (transactions.isEmpty()) {
                    EmptyWidgetTransactionsText(hasAccount = primaryAccount != null)
                } else {
                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        transactions.forEach { tx ->
                            WidgetTransactionRow(
                                tx = tx,
                                currencyIso = primaryAccount?.currency ?: "ZAR",
                                isCompact = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("NonObservableLocale")
@Composable
private fun WidgetHeaderRow(
    account: BankAccountEntity?,
    isCompact: Boolean
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Text(
            text = if (isCompact) "Investec Banking" else "Investec Private Banking",
            style = TextStyle(
                color = ColorProvider(Color(0xFF001B3E)),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight()
        )
        val syncTime = if (account != null && account.lastUpdated > 0L) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(account.lastUpdated))
        } else {
            "--:--"
        }
        Text(
            text = "Sync: $syncTime",
            style = TextStyle(
                color = ColorProvider(Color(0xFF74777F)),
                fontSize = 9.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun AccountSummaryBlock(
    account: BankAccountEntity?,
    isCompact: Boolean
) {
    val blockPadding = if (isCompact) 8.dp else 10.dp
    val balanceFontSize = if (isCompact) 15.sp else 18.sp

    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(ImageProvider(R.drawable.widget_account_background))
            .padding(blockPadding)
    ) {
        if (account != null) {
            val df = DecimalFormat("#,##0.00")
            val symbol = getCurrencySymbol(account.currency)
            val displayBalance = df.format(account.availableBalance)
            val maskedAccNum = maskAccountNumber(account.accountNumber)

            Text(
                text = account.accountName,
                style = TextStyle(
                    color = ColorProvider(Color(0xFF001B3E)),
                    fontSize = if (isCompact) 12.sp else 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Text(
                text = "${account.productName} • $maskedAccNum",
                style = TextStyle(
                    color = ColorProvider(Color(0xFF44474E)),
                    fontSize = 10.sp
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.height(if (isCompact) 2.dp else 4.dp))
            Text(
                text = "$symbol $displayBalance",
                style = TextStyle(
                    color = ColorProvider(Color(0xFF001B3E)),
                    fontSize = balanceFontSize,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        } else {
            Text(
                text = "No Account Details Cached",
                style = TextStyle(
                    color = ColorProvider(Color(0xFF001B3E)),
                    fontSize = if (isCompact) 12.sp else 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Text(
                text = "Open app to sync accounts",
                style = TextStyle(
                    color = ColorProvider(Color(0xFF44474E)),
                    fontSize = 10.sp
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.height(if (isCompact) 2.dp else 4.dp))
            Text(
                text = "R --.--",
                style = TextStyle(
                    color = ColorProvider(Color(0xFF001B3E)),
                    fontSize = balanceFontSize,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WidgetTransactionRow(
    tx: TransactionEntity,
    currencyIso: String,
    isCompact: Boolean
) {
    val df = DecimalFormat("#,##0.00")
    val symbol = getCurrencySymbol(currencyIso)
    val isCredit = tx.type.equals("CREDIT", ignoreCase = true)
    val prefix = if (isCredit) "+" else "-"
    val amountStr = "$prefix$symbol${df.format(tx.amount)}"
    val amountColor = if (isCredit) Color(0xFF116D34) else Color(0xFFBA1A1A)
    val fontSize = if (isCompact) 10.sp else 11.sp

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = if (isCompact) 2.dp else 3.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Text(
            text = tx.description.trim().uppercase(),
            style = TextStyle(
                color = ColorProvider(Color(0xFF1A1C1E)),
                fontSize = fontSize
            ),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight()
        )
        Spacer(modifier = GlanceModifier.width(4.dp))
        Text(
            text = amountStr,
            style = TextStyle(
                color = ColorProvider(amountColor),
                fontSize = fontSize,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun EmptyWidgetTransactionsText(hasAccount: Boolean) {
    Box(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (hasAccount) "No transaction details cached yet." else "Sync: Offline",
            style = TextStyle(
                color = ColorProvider(Color(0xFF74777F)),
                fontSize = 10.sp
            ),
            maxLines = 1
        )
    }
}

private fun getCurrencySymbol(isoCode: String): String {
    return when (isoCode.uppercase()) {
        "ZAR" -> "R"
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        else -> isoCode
    }
}

private fun maskAccountNumber(accNum: String): String {
    if (accNum.length < 5) return accNum
    return "****" + accNum.substring(accNum.length - 4)
}
