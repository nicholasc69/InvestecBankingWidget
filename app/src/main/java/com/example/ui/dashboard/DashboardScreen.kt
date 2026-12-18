package com.example.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.BankAccountEntity
import com.example.data.model.TransactionEntity
import com.example.ui.adaptive.HingeAwareTwoPane
import com.example.ui.adaptive.TabletopSplitLayout
import com.example.ui.adaptive.currentFoldableWindowState
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Main Investec Private Banking dashboard screen displaying profile filters, account cards,
 * balance breakdowns, recent transactions, and OpenAPI credential settings.
 *
 * Adapts automatically across Cover Screen, Main Unfolded dual-pane, and Tabletop/Flex postures.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    modifier: Modifier = Modifier
) {
    val foldableState = currentFoldableWindowState()
    val uiState by viewModel.uiState.collectAsState()
    val transactions by viewModel.selectedAccountTransactions.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()

    // Configuration Settings state
    val useSandbox by viewModel.useSandbox.collectAsState()
    val clientId by viewModel.clientId.collectAsState()
    val clientSecret by viewModel.clientSecret.collectAsState()
    val apiKey by viewModel.apiKey.collectAsState()

    var showSettings by remember { mutableStateOf(false) }

    // Professional Polish Color Palette Definitions
    val backgroundLight = remember { Color(0xFFF3F4F9) }
    val textPrimary = remember { Color(0xFF1A1C1E) }
    val textSecondary = remember { Color(0xFF44474E) }
    val accentContainer = remember { Color(0xFFD6E3FF) }
    val accentOnContainer = remember { Color(0xFF001B3E) }
    val redDebit = remember { Color(0xFFBA1A1A) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(syncMessage) {
        syncMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        modifier = modifier.background(backgroundLight),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(accentContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_zebra_head),
                                contentDescription = null,
                                tint = accentOnContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Investec Private Banking",
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = if (foldableState.isCoverCompact) 16.sp else 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.refreshData() },
                        enabled = !isRefreshing,
                        modifier = Modifier.testTag("refresh_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = accentOnContainer,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Refresh data",
                                tint = textSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = { showSettings = !showSettings },
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Edit Credentials Settings",
                            tint = if (showSettings) accentOnContainer else textSecondary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = backgroundLight,
                    titleContentColor = textPrimary
                )
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundLight)
                .padding(padding)
        ) {
            when (val state = uiState) {
                is DashboardUiState.Loading -> {
                    AnimatedVisibility(
                        visible = showSettings,
                        enter = expandVertically(animationSpec = tween(300)) + fadeIn(),
                        exit = shrinkVertically(animationSpec = tween(300)) + fadeOut()
                    ) {
                        CredentialsSettingsForm(
                            useSandbox = useSandbox,
                            clientId = clientId,
                            clientSecret = clientSecret,
                            apiKey = apiKey,
                            isCompactScreen = foldableState.isCoverCompact,
                            onSave = { sb, cid, secret, key ->
                                viewModel.updateSettings(sb, cid, secret, key)
                                showSettings = false
                            },
                            onCancel = { showSettings = false }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(backgroundLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = accentOnContainer)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                "Loading bank summary from secure cache...",
                                color = textSecondary,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                is DashboardUiState.Success -> {
                    val accounts = state.accounts
                    val selectedAccount = state.selectedAccount
                    val profiles = state.profiles
                    val selectedProfileId = state.selectedProfileId

                    if (accounts.isEmpty()) {
                        AnimatedVisibility(
                            visible = showSettings,
                            enter = expandVertically(animationSpec = tween(300)) + fadeIn(),
                            exit = shrinkVertically(animationSpec = tween(300)) + fadeOut()
                        ) {
                            CredentialsSettingsForm(
                                useSandbox = useSandbox,
                                clientId = clientId,
                                clientSecret = clientSecret,
                                apiKey = apiKey,
                                isCompactScreen = foldableState.isCoverCompact,
                                onSave = { sb, cid, secret, key ->
                                    viewModel.updateSettings(sb, cid, secret, key)
                                    showSettings = false
                                },
                                onCancel = { showSettings = false }
                            )
                        }
                        EmptyStateView(
                            onRefresh = { viewModel.refreshData() },
                            onOpenSettings = { showSettings = true }
                        )
                    } else {
                        when {
                            // 1. Samsung Flex / Tabletop Mode (Horizontal Hinge)
                            foldableState.isTabletop -> {
                                TabletopSplitLayout(
                                    state = foldableState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = foldableState.horizontalPadding)
                                        .testTag("dashboard_tabletop_layout"),
                                    topContent = {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            if (selectedAccount != null) {
                                                BalanceDetailedMetricsCard(account = selectedAccount)
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                        }
                                    },
                                    bottomContent = {
                                        LazyColumn(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            if (showSettings) {
                                                item(key = "settings_form") {
                                                    CredentialsSettingsForm(
                                                        useSandbox = useSandbox,
                                                        clientId = clientId,
                                                        clientSecret = clientSecret,
                                                        apiKey = apiKey,
                                                        isCompactScreen = false,
                                                        modifier = Modifier.fillMaxWidth(),
                                                        onSave = { sb, cid, secret, key ->
                                                            viewModel.updateSettings(sb, cid, secret, key)
                                                            showSettings = false
                                                        },
                                                        onCancel = { showSettings = false }
                                                    )
                                                }
                                            }
                                            item(key = "profile_selector") {
                                                ProfileSelectorCard(
                                                    profiles = profiles,
                                                    selectedProfileId = selectedProfileId,
                                                    onSelectProfile = { viewModel.selectProfile(it) }
                                                )
                                            }
                                            item(key = "accounts_row") {
                                                LazyRow(
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    items(
                                                        items = accounts,
                                                        key = { it.accountId }
                                                    ) { account ->
                                                        BankAccountGlossyCard(
                                                            account = account,
                                                            isSelected = account.accountId == selectedAccount?.accountId,
                                                            onSelect = { viewModel.selectAccount(account.accountId) }
                                                        )
                                                    }
                                                }
                                            }
                                            if (selectedAccount != null) {
                                                item(key = "tx_header") {
                                                    TransactionsHeaderBanner(selectedAccount = selectedAccount)
                                                }
                                                if (transactions.isEmpty()) {
                                                    item(key = "tx_empty") { EmptyTransactionsCard() }
                                                } else {
                                                    items(
                                                        items = transactions,
                                                        key = { it.uuid ?: "tx_${it.id}" }
                                                    ) { tx ->
                                                        TransactionRow(
                                                            transaction = tx,
                                                            currencySymbol = getCurrencySymbol(selectedAccount.currency)
                                                        )
                                                    }
                                                }
                                            }
                                            item(key = "bottom_spacer") {
                                                Spacer(modifier = Modifier.height(16.dp))
                                            }
                                        }
                                    }
                                )
                            }

                            // 2. Galaxy Z Fold 8 Main Inner Screen & Book Mode (Two-Pane Master-Detail)
                            foldableState.isDualPaneCapable -> {
                                HingeAwareTwoPane(
                                    state = foldableState,
                                    defaultStartWeight = 0.43f,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = foldableState.horizontalPadding),
                                    startPane = {
                                        // Master Pane: Profile + Settings + Vertical Accounts List
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .testTag("dashboard_master_pane"),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            item(key = "master_top_spacer") {
                                                Spacer(modifier = Modifier.height(8.dp))
                                            }
                                            if (showSettings) {
                                                item(key = "master_settings") {
                                                    CredentialsSettingsForm(
                                                        useSandbox = useSandbox,
                                                        clientId = clientId,
                                                        clientSecret = clientSecret,
                                                        apiKey = apiKey,
                                                        isCompactScreen = false,
                                                        modifier = Modifier.fillMaxWidth(),
                                                        onSave = { sb, cid, secret, key ->
                                                            viewModel.updateSettings(sb, cid, secret, key)
                                                            showSettings = false
                                                        },
                                                        onCancel = { showSettings = false }
                                                    )
                                                }
                                            }
                                            item(key = "master_profile") {
                                                ProfileSelectorCard(
                                                    profiles = profiles,
                                                    selectedProfileId = selectedProfileId,
                                                    onSelectProfile = { viewModel.selectProfile(it) }
                                                )
                                            }
                                            item(key = "master_accounts_title") {
                                                Text(
                                                    text = "Your Accounts (${accounts.size})",
                                                    color = textSecondary,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            items(
                                                items = accounts,
                                                key = { it.accountId }
                                            ) { account ->
                                                BankAccountGlossyCard(
                                                    account = account,
                                                    isSelected = account.accountId == selectedAccount?.accountId,
                                                    isFullWidth = true,
                                                    cardHeight = 160.dp,
                                                    onSelect = { viewModel.selectAccount(account.accountId) }
                                                )
                                            }
                                            item(key = "master_bottom_spacer") {
                                                Spacer(modifier = Modifier.height(24.dp))
                                            }
                                        }
                                    },
                                    endPane = {
                                        // Detail Pane: Selected Account Metrics + Recent Postings
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .testTag("dashboard_detail_pane"),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            item(key = "detail_top_spacer") {
                                                Spacer(modifier = Modifier.height(8.dp))
                                            }
                                            if (selectedAccount != null) {
                                                item(key = "detail_balance") {
                                                    BalanceDetailedMetricsCard(account = selectedAccount)
                                                }
                                                item(key = "detail_tx_header") {
                                                    TransactionsHeaderBanner(selectedAccount = selectedAccount)
                                                }
                                                if (transactions.isEmpty()) {
                                                    item(key = "detail_tx_empty") {
                                                        EmptyTransactionsCard()
                                                    }
                                                } else {
                                                    items(
                                                        items = transactions,
                                                        key = { it.uuid ?: "tx_${it.id}" }
                                                    ) { tx ->
                                                        TransactionRow(
                                                            transaction = tx,
                                                            currencySymbol = getCurrencySymbol(selectedAccount.currency)
                                                        )
                                                    }
                                                }
                                            }
                                            item(key = "detail_bottom_spacer") {
                                                Spacer(modifier = Modifier.height(24.dp))
                                            }
                                        }
                                    }
                                )
                            }

                            // 3. Galaxy Z Fold 8 5.5" Cover Screen (Compact Single-Column)
                            else -> {
                                AnimatedVisibility(
                                    visible = showSettings,
                                    enter = expandVertically(animationSpec = tween(300)) + fadeIn(),
                                    exit = shrinkVertically(animationSpec = tween(300)) + fadeOut()
                                ) {
                                    CredentialsSettingsForm(
                                        useSandbox = useSandbox,
                                        clientId = clientId,
                                        clientSecret = clientSecret,
                                        apiKey = apiKey,
                                        isCompactScreen = true,
                                        onSave = { sb, cid, secret, key ->
                                            viewModel.updateSettings(sb, cid, secret, key)
                                            showSettings = false
                                        },
                                        onCancel = { showSettings = false }
                                    )
                                }

                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = foldableState.horizontalPadding)
                                        .testTag("dashboard_cover_column"),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    item(key = "cover_profile") {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        ProfileSelectorCard(
                                            profiles = profiles,
                                            selectedProfileId = selectedProfileId,
                                            onSelectProfile = { viewModel.selectProfile(it) }
                                        )
                                    }

                                    item(key = "cover_accounts") {
                                        Text(
                                            text = "Your Accounts",
                                            color = textSecondary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(bottom = 6.dp)
                                        )
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            items(
                                                items = accounts,
                                                key = { it.accountId }
                                            ) { account ->
                                                BankAccountGlossyCard(
                                                    account = account,
                                                    isSelected = account.accountId == selectedAccount?.accountId,
                                                    cardWidth = 228.dp,
                                                    cardHeight = 148.dp,
                                                    onSelect = { viewModel.selectAccount(account.accountId) }
                                                )
                                            }
                                        }
                                    }

                                    if (selectedAccount != null) {
                                        item(key = "cover_balance_detail") {
                                            BalanceDetailedMetricsCard(account = selectedAccount)
                                        }

                                        item(key = "cover_tx_header") {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            TransactionsHeaderBanner(selectedAccount = selectedAccount)
                                        }

                                        if (transactions.isEmpty()) {
                                            item(key = "cover_tx_empty") {
                                                EmptyTransactionsCard()
                                            }
                                        } else {
                                            items(
                                                items = transactions,
                                                key = { it.uuid ?: "tx_${it.id}" }
                                            ) { tx ->
                                                TransactionRow(
                                                    transaction = tx,
                                                    currencySymbol = getCurrencySymbol(selectedAccount.currency)
                                                )
                                            }
                                        }
                                    }

                                    item(key = "cover_bottom_spacer") {
                                        Spacer(modifier = Modifier.height(24.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                is DashboardUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(backgroundLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = redDebit,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                state.message,
                                color = textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { viewModel.refreshData() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accentOnContainer,
                                    contentColor = Color.White
                                )
                            ) {
                                Text("Retry Synchronizing")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSelectorCard(
    profiles: List<Pair<String, String>>,
    selectedProfileId: String?,
    onSelectProfile: (String) -> Unit
) {
    val cardSurface = Color(0xFFFDFBFF)
    val cardBorder = Color(0xFFC4C6D0)
    val textPrimary = Color(0xFF1A1C1E)
    val textSecondary = Color(0xFF44474E)
    val textMuted = Color(0xFF74777F)

    var expanded by remember { mutableStateOf(false) }
    val currentProfileName = profiles.find { it.first == selectedProfileId }?.second ?: "Default Profile"

    Box(modifier = Modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = true },
            colors = CardDefaults.cardColors(containerColor = cardSurface),
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Select Profile",
                        color = textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = currentProfileName,
                        color = textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Select Profile",
                    tint = textSecondary
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .widthIn(min = 220.dp, max = 360.dp)
                .background(cardSurface)
        ) {
            profiles.forEach { (profileId, profileName) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = profileName,
                            fontWeight = if (profileId == selectedProfileId) FontWeight.Bold else FontWeight.Normal,
                            color = textPrimary
                        )
                    },
                    onClick = {
                        onSelectProfile(profileId)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun TransactionsHeaderBanner(selectedAccount: BankAccountEntity) {
    val textSecondary = Color(0xFF44474E)
    val greenCredit = Color(0xFF116D34)
    val redDebit = Color(0xFFBA1A1A)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFF1F3F9))
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "RECENT TRANSACTIONS",
                color = textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (selectedAccount.kycCompliant) Color(0xFFE8F5E9) else Color(0xFFFFEBEE)
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (selectedAccount.kycCompliant) "KYC COMPLIANT" else "KYC PENDING",
                    color = if (selectedAccount.kycCompliant) greenCredit else redDebit,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun EmptyTransactionsCard() {
    val cardSurface = Color(0xFFFDFBFF)
    val cardBorder = Color(0xFFC4C6D0)
    val textSecondary = Color(0xFF44474E)
    val textMuted = Color(0xFF74777F)

    Card(
        colors = CardDefaults.cardColors(containerColor = cardSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    tint = textMuted,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "No recent transaction postings found for this account.",
                    color = textSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
/**
 * Form card allowing users to toggle between Developer Sandbox and live Investec OpenAPI modes
 * and supply their Client ID, Client Secret, and `x-api-key`.
 */
@Composable
fun CredentialsSettingsForm(
    useSandbox: Boolean,
    clientId: String,
    clientSecret: String,
    apiKey: String,
    onSave: (useSandbox: Boolean, clientId: String, clientSecret: String, apiKey: String) -> Unit,
    onCancel: () -> Unit,
    isCompactScreen: Boolean = false,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 8.dp)
) {
    var sbState by remember(useSandbox) { mutableStateOf(useSandbox) }
    var cidState by remember(clientId) { mutableStateOf(clientId) }
    var secretState by remember(clientSecret) { mutableStateOf(clientSecret) }
    var apiKeyState by remember(apiKey) { mutableStateOf(apiKey) }

    val keyboardController = LocalSoftwareKeyboardController.current

    val cardSurface = Color(0xFFFDFBFF)
    val cardBorder = Color(0xFFC4C6D0)
    val textPrimary = Color(0xFF1A1C1E)
    val textSecondary = Color(0xFF44474E)
    val accentContainer = Color(0xFFD6E3FF)
    val accentOnContainer = Color(0xFF001B3E)

    val scrollModifier = if (isCompactScreen) {
        Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(16.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(20.dp)
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = cardSurface),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = scrollModifier,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Secure API Connection Settings",
                color = textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "By default, the app uses standard, fully open-access Investec API Sandboxes so you can browse, review balances, and test immediate refresh integrations instantly.",
                color = textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { sbState = !sbState }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Developer Sandbox Mode",
                        color = textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("Deploys read-only mock banks", color = textSecondary, fontSize = 11.sp)
                }
                Switch(
                    checked = sbState,
                    onCheckedChange = { sbState = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = accentOnContainer,
                        checkedTrackColor = accentContainer,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = cardBorder
                    )
                )
            }

            if (!sbState) {
                OutlinedTextField(
                    value = cidState,
                    onValueChange = { cidState = it },
                    label = { Text("Client ID") },
                    textStyle = LocalTextStyle.current.copy(color = textPrimary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_id_field"),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentOnContainer,
                        unfocusedBorderColor = cardBorder,
                        focusedLabelColor = accentOnContainer,
                        unfocusedLabelColor = textSecondary
                    )
                )

                OutlinedTextField(
                    value = secretState,
                    onValueChange = { secretState = it },
                    label = { Text("Client Secret") },
                    textStyle = LocalTextStyle.current.copy(color = textPrimary),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_secret_field"),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentOnContainer,
                        unfocusedBorderColor = cardBorder,
                        focusedLabelColor = accentOnContainer,
                        unfocusedLabelColor = textSecondary
                    )
                )

                OutlinedTextField(
                    value = apiKeyState,
                    onValueChange = { apiKeyState = it },
                    label = { Text("x-api-key") },
                    textStyle = LocalTextStyle.current.copy(color = textPrimary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_key_field"),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentOnContainer,
                        unfocusedBorderColor = cardBorder,
                        focusedLabelColor = accentOnContainer,
                        unfocusedLabelColor = textSecondary
                    )
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF1F3F9))
                        .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Column {
                        Text(
                            "Active Sandbox Credentials:",
                            color = textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val sandboxCidPreview = com.example.BuildConfig.SANDBOX_CLIENT_ID
                            .takeIf { it.isNotBlank() }
                            ?.let { "${it.take(8)}..." }
                            ?: "Not configured (set in local.properties)"
                        Text(
                            "Client ID: $sandboxCidPreview",
                            color = textPrimary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Secret: **** (Active Personal sandbox)",
                            color = textPrimary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "BaseUrl: https://openapisandbox.investec.com",
                            color = Color(0xFF116D34),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onCancel) {
                    Text("Cancel", color = textSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        keyboardController?.hide()
                        onSave(sbState, cidState, secretState, apiKeyState)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentContainer,
                        contentColor = accentOnContainer
                    )
                ) {
                    Text("Apply & Sync")
                }
            }
        }
    }
}

/**
 * Interactive Investec account summary card showing product type, account name, masked account
 * number, available balance, and active selection highlight.
 */
@Composable
fun BankAccountGlossyCard(
    account: BankAccountEntity,
    isSelected: Boolean,
    onSelect: () -> Unit,
    isFullWidth: Boolean = false,
    cardWidth: Dp = 240.dp,
    cardHeight: Dp = 155.dp
) {
    val df = remember { DecimalFormat("#,##0.00") }
    val displayBalance = remember(account.availableBalance) { df.format(account.availableBalance) }
    val symbol = remember(account.currency) { getCurrencySymbol(account.currency) }

    val isSelectedBg = Color(0xFFD6E3FF)
    val normBg = Color(0xFFFDFBFF)
    val isSelectedBorder = Color(0xFF001B3E)
    val normBorder = Color(0xFFC4C6D0)

    val contentColor = if (isSelected) Color(0xFF001B3E) else Color(0xFF1A1C1E)
    val labelColor = if (isSelected) Color(0xFF001B3E).copy(alpha = 0.8f) else Color(0xFF44474E)
    val secondaryColor = if (isSelected) Color(0xFF001B3E).copy(alpha = 0.7f) else Color(0xFF74777F)

    val sizeModifier = if (isFullWidth) {
        Modifier
            .fillMaxWidth()
            .height(cardHeight)
    } else {
        Modifier.size(width = cardWidth, height = cardHeight)
    }

    Card(
        modifier = sizeModifier
            .clickable { onSelect() }
            .testTag("account_card_${account.accountId}"),
        colors = CardDefaults.cardColors(containerColor = if (isSelected) isSelectedBg else normBg),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) isSelectedBorder else normBorder
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 3.dp else 1.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(isSelectedBorder)
                        .align(Alignment.TopEnd)
                )
            }

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = account.productName.uppercase(),
                        color = labelColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = account.accountName,
                        color = contentColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = maskAccountNumber(account.accountNumber),
                        color = secondaryColor,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Column {
                    Text(
                        text = "Available Balance",
                        color = labelColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "$symbol $displayBalance",
                        color = contentColor,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.SansSerif,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Detailed liquidity card displaying available vs. current ledger balance and sync timestamp
 * for the selected [BankAccountEntity].
 */
@Composable
fun BalanceDetailedMetricsCard(
    account: BankAccountEntity
) {
    val foldableState = currentFoldableWindowState()
    val df = remember { DecimalFormat("#,##0.00") }
    val symbol = remember(account.currency) { getCurrencySymbol(account.currency) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("balances_detail_card"),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFDFBFF)),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, Color(0xFFC4C6D0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(if (foldableState.isCoverCompact) 16.dp else 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFFD6E3FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_zebra_head),
                            contentDescription = null,
                            tint = Color(0xFF001B3E),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = account.accountName,
                            color = Color(0xFF1A1C1E),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "**** " + account.accountNumber.takeLast(4),
                            color = Color(0xFF44474E),
                            fontSize = 12.sp
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Secured connection",
                    tint = Color(0xFF44474E),
                    modifier = Modifier.size(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column {
                Text(
                    text = "AVAILABLE BALANCE",
                    color = Color(0xFF44474E),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = "$symbol ${df.format(account.availableBalance)}",
                    color = Color(0xFF1A1C1E),
                    fontSize = if (foldableState.isCoverCompact) 28.sp else 32.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.SansSerif,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = Color(0xFFE1E2E9))
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Ledger Current Balance", color = Color(0xFF44474E), fontSize = 12.sp)
                    Text(
                        "$symbol ${df.format(account.currentBalance)}",
                        color = Color(0xFF1A1C1E),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .size(width = 1.dp, height = 36.dp)
                        .background(Color(0xFFE1E2E9))
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text("Currency Type", color = Color(0xFF44474E), fontSize = 12.sp)
                    Text(
                        account.currency.uppercase(),
                        color = Color(0xFF1A1C1E),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Color(0xFFE1E2E9))
            Spacer(modifier = Modifier.height(12.dp))

            val timeFormatter = remember {
                SimpleDateFormat("HH:mm:ss, dd MMM yyyy", Locale.getDefault())
            }
            val timeStr = remember(account.lastUpdated) {
                if (account.lastUpdated > 0L) {
                    timeFormatter.format(Date(account.lastUpdated))
                } else {
                    "Just now"
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ref: ${account.referenceName.ifEmpty { "Investec Personal" }}",
                    color = Color(0xFF74777F),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Synced: $timeStr",
                    color = Color(0xFF74777F),
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Single transaction posting row showing credit/debit badge, merchant description, posting date,
 * status, and formatted amount.
 */
@Composable
fun TransactionRow(
    transaction: TransactionEntity,
    currencySymbol: String
) {
    val df = remember { DecimalFormat("#,##0.00") }
    val isCredit = transaction.type.equals("CREDIT", ignoreCase = true)

    val textPrimary = Color(0xFF1A1C1E)
    val textMuted = Color(0xFF74777F)
    val amountColor = if (isCredit) Color(0xFF116D34) else Color(0xFFBA1A1A)
    val amountPrefix = if (isCredit) "+" else "-"
    val formattedAmount = remember(transaction.amount, isCredit, currencySymbol) {
        "$amountPrefix$currencySymbol${df.format(transaction.amount)}"
    }
    val formattedDate = remember(transaction.postingDate, transaction.transactionDate) {
        formatDate(transaction.postingDate ?: transaction.transactionDate ?: "")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("transaction_item_${transaction.uuid ?: transaction.id}")
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFDFBFF)),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Color(0xFFE1E2E9)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(19.dp))
                            .background(Color.White)
                            .border(
                                BorderStroke(1.dp, Color(0xFFC4C6D0)),
                                RoundedCornerShape(19.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val iconVector = when {
                            transaction.description.contains("APPLE", ignoreCase = true) ||
                                transaction.description.contains("STORE", ignoreCase = true) ->
                                Icons.Default.ShoppingCart

                            transaction.description.contains("COFFEE", ignoreCase = true) ||
                                transaction.description.contains("CAFE", ignoreCase = true) ->
                                Icons.Default.Favorite

                            transaction.description.contains("SALARY", ignoreCase = true) ||
                                transaction.description.contains("DEPOSIT", ignoreCase = true) ||
                                transaction.description.contains("PAYMENT", ignoreCase = true) ->
                                Icons.Default.Check

                            transaction.description.contains("UTILITY", ignoreCase = true) ||
                                transaction.description.contains("ELEC", ignoreCase = true) ||
                                transaction.description.contains("POWER", ignoreCase = true) ->
                                Icons.Default.Star

                            transaction.description.contains("RESTAURANT", ignoreCase = true) ||
                                transaction.description.contains("GRILL", ignoreCase = true) ||
                                transaction.description.contains("FOOD", ignoreCase = true) ->
                                Icons.Default.Person

                            isCredit -> Icons.Default.Add
                            else -> Icons.Default.KeyboardArrowDown
                        }

                        Icon(
                            imageVector = iconVector,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = Color(0xFF44474E)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = transaction.description.trim().uppercase(),
                            color = textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = transaction.transactionType,
                                color = textMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (transaction.status == "POSTED") Color(0xFFF1F3F9) else Color(0xFFD6E3FF)
                                    )
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = transaction.status,
                                    color = if (transaction.status == "POSTED") Color(0xFF44474E) else Color(0xFF001B3E),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formattedAmount,
                        color = amountColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = formattedDate,
                        color = textMuted,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Placeholder card shown when no Investec accounts have been synced yet. */
@Composable
fun EmptyStateView(
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val backgroundLight = Color(0xFFF3F4F9)
    val textPrimary = Color(0xFF1A1C1E)
    val textSecondary = Color(0xFF44474E)
    val accentContainer = Color(0xFFD6E3FF)
    val accentOnContainer = Color(0xFF001B3E)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundLight)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(40.dp))
                    .background(accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    tint = accentOnContainer,
                    modifier = Modifier.size(40.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Secure Bank Cache Empty",
                color = textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "No local bank summaries exist yet. Let's sync with the Investec personal account sandbox server to load dynamic demo profiles, cash streams, and recent postings.",
                color = textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
            Row {
                Button(
                    onClick = onOpenSettings,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE1E2E9),
                        contentColor = textPrimary
                    )
                ) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("API Setup")
                }
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = onRefresh,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentOnContainer,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sync Sandbox Now")
                }
            }
        }
    }
}

// ==========================================
// VALUE FORMATTING HELPERS
// ==========================================

/** Maps an ISO-4217 [isoCode] (e.g., `"ZAR"`, `"USD"`) to its display currency symbol. */
fun getCurrencySymbol(isoCode: String): String {
    return when (isoCode.uppercase()) {
        "ZAR" -> "R"
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        else -> isoCode
    }
}

/** Masks all but the final 4 digits of [accNum] for safe UI presentation. */
fun maskAccountNumber(accNum: String): String {
    if (accNum.length < 5) return accNum
    return "****" + accNum.substring(accNum.length - 4)
}

/** Formats an ISO-8601 date string (`yyyy-MM-dd`) into a concise display label (`dd MMM yyyy`). */
fun formatDate(rawDate: String): String {
    if (rawDate.isEmpty()) return ""
    return try {
        val inputFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val date = inputFormat.parse(rawDate) ?: return rawDate
        val outputFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)
        outputFormat.format(date)
    } catch (_: Exception) {
        try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            val date = inputFormat.parse(rawDate) ?: return rawDate
            val outputFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)
            outputFormat.format(date)
        } catch (_: Exception) {
            rawDate
        }
    }
}
