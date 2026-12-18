package com.example.ui.analytics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.BankAccountEntity
import com.example.ui.adaptive.HingeAwareBentoRow
import com.example.ui.adaptive.TabletopSplitLayout
import com.example.ui.adaptive.currentFoldableWindowState
import java.text.DecimalFormat
import java.util.Locale

/**
 * Financial Insights & Analytics screen displaying custom Compose Canvas visualizations
 * (asset allocation donut, cash flow bars, category breakdown, 7-day trend, and top merchants)
 * with foldable-adaptive Bento and Tabletop layouts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    modifier: Modifier = Modifier,
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val foldableState = currentFoldableWindowState()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val backgroundLight = remember { Color(0xFFF3F4F9) }
    val textPrimary = remember { Color(0xFF1A1C1E) }
    val accentContainer = remember { Color(0xFFD6E3FF) }
    val accentOnContainer = remember { Color(0xFF001B3E) }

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
                            text = "Financial Insights & Analytics",
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            fontSize = if (foldableState.isCoverCompact) 16.sp else 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = backgroundLight,
                    titleContentColor = textPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundLight)
                .padding(innerPadding)
        ) {
            when (val state = uiState) {
                is AnalyticsUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = accentOnContainer)
                    }
                }

                is AnalyticsUiState.Success -> {
                    val accounts = state.accounts

                    when {
                        // 1. Samsung Flex / Tabletop Mode (Horizontal Hinge)
                        foldableState.isTabletop -> {
                            TabletopSplitLayout(
                                state = foldableState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = foldableState.horizontalPadding)
                                    .testTag("analytics_tabletop_layout"),
                                topContent = {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        AccountFilterRow(
                                            accounts = accounts,
                                            selectedAccountId = state.selectedAccountId,
                                            onSelectAccount = { viewModel.selectAccount(it) }
                                        )
                                        MetricsSummaryCard(
                                            totalBalance = state.totalNetBalance,
                                            totalIncome = state.totalIncome,
                                            totalExpenses = state.totalExpenses,
                                            savingsRate = state.savingsRate,
                                            isWideLayout = true
                                        )
                                    }
                                },
                                bottomContent = {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        if (state.accountAllocations.isNotEmpty()) {
                                            item(key = "tabletop_bento_1") {
                                                HingeAwareBentoRow(
                                                    state = foldableState,
                                                    startCard = {
                                                        DonutChartCard(
                                                            allocations = state.accountAllocations,
                                                            isCompact = false,
                                                            modifier = Modifier.fillMaxHeight()
                                                        )
                                                    },
                                                    endCard = {
                                                        CashFlowBarChartCard(
                                                            totalIncome = state.totalIncome,
                                                            totalExpenses = state.totalExpenses,
                                                            modifier = Modifier.fillMaxHeight()
                                                        )
                                                    }
                                                )
                                            }
                                        } else {
                                            item(key = "tabletop_cashflow") {
                                                CashFlowBarChartCard(
                                                    totalIncome = state.totalIncome,
                                                    totalExpenses = state.totalExpenses
                                                )
                                            }
                                        }
                                        if (state.categoryBreakdowns.isNotEmpty()) {
                                            item(key = "tabletop_categories") {
                                                CategoryBreakdownCard(categories = state.categoryBreakdowns)
                                            }
                                        }
                                        if (state.dailyTrends.isNotEmpty()) {
                                            item(key = "tabletop_trends") {
                                                DailyTrendChartCard(trends = state.dailyTrends)
                                            }
                                        }
                                        if (state.topMerchants.isNotEmpty()) {
                                            item(key = "tabletop_merchants") {
                                                TopMerchantsCard(
                                                    merchants = state.topMerchants,
                                                    useTwoColumnGrid = true
                                                )
                                            }
                                        }
                                        item(key = "tabletop_bottom_spacer") {
                                            Spacer(modifier = Modifier.height(16.dp))
                                        }
                                    }
                                }
                            )
                        }

                        // 2. Galaxy Z Fold 8 Main Inner Screen & Book Mode (2-Column Bento Grid)
                        foldableState.isDualPaneCapable -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = foldableState.horizontalPadding)
                                    .testTag("analytics_bento_grid"),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item(key = "bento_filters") {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    AccountFilterRow(
                                        accounts = accounts,
                                        selectedAccountId = state.selectedAccountId,
                                        onSelectAccount = { viewModel.selectAccount(it) }
                                    )
                                }

                                item(key = "bento_summary") {
                                    MetricsSummaryCard(
                                        totalBalance = state.totalNetBalance,
                                        totalIncome = state.totalIncome,
                                        totalExpenses = state.totalExpenses,
                                        savingsRate = state.savingsRate,
                                        isWideLayout = foldableState.isExpandedUnfolded
                                    )
                                }

                                // Bento Row 1: Asset Allocation Donut + Cash Flow Bars
                                item(key = "bento_row_1") {
                                    if (state.accountAllocations.isNotEmpty()) {
                                        HingeAwareBentoRow(
                                            state = foldableState,
                                            startCard = {
                                                DonutChartCard(
                                                    allocations = state.accountAllocations,
                                                    isCompact = false,
                                                    modifier = Modifier.fillMaxHeight()
                                                )
                                            },
                                            endCard = {
                                                CashFlowBarChartCard(
                                                    totalIncome = state.totalIncome,
                                                    totalExpenses = state.totalExpenses,
                                                    modifier = Modifier.fillMaxHeight()
                                                )
                                            }
                                        )
                                    } else {
                                        CashFlowBarChartCard(
                                            totalIncome = state.totalIncome,
                                            totalExpenses = state.totalExpenses
                                        )
                                    }
                                }

                                // Bento Row 2: Category Breakdown + Daily Stream Trend
                                if (state.categoryBreakdowns.isNotEmpty() || state.dailyTrends.isNotEmpty()) {
                                    item(key = "bento_row_2") {
                                        when {
                                            state.categoryBreakdowns.isNotEmpty() && state.dailyTrends.isNotEmpty() -> {
                                                HingeAwareBentoRow(
                                                    state = foldableState,
                                                    startCard = {
                                                        CategoryBreakdownCard(
                                                            categories = state.categoryBreakdowns,
                                                            modifier = Modifier.fillMaxHeight()
                                                        )
                                                    },
                                                    endCard = {
                                                        DailyTrendChartCard(
                                                            trends = state.dailyTrends,
                                                            modifier = Modifier.fillMaxHeight()
                                                        )
                                                    }
                                                )
                                            }
                                            state.categoryBreakdowns.isNotEmpty() -> {
                                                CategoryBreakdownCard(categories = state.categoryBreakdowns)
                                            }
                                            else -> {
                                                DailyTrendChartCard(trends = state.dailyTrends)
                                            }
                                        }
                                    }
                                }

                                // Bento Row 3: Top Merchants in 2-Column Wide Card
                                if (state.topMerchants.isNotEmpty()) {
                                    item(key = "bento_merchants") {
                                        TopMerchantsCard(
                                            merchants = state.topMerchants,
                                            useTwoColumnGrid = true
                                        )
                                    }
                                }

                                item(key = "bento_bottom_spacer") {
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }
                        }

                        // 3. Galaxy Z Fold 8 5.5" Cover Screen (Compact Single-Column)
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = foldableState.horizontalPadding)
                                    .testTag("analytics_cover_column"),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                item(key = "cover_filters") {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    AccountFilterRow(
                                        accounts = accounts,
                                        selectedAccountId = state.selectedAccountId,
                                        onSelectAccount = { viewModel.selectAccount(it) }
                                    )
                                }

                                item(key = "cover_summary") {
                                    MetricsSummaryCard(
                                        totalBalance = state.totalNetBalance,
                                        totalIncome = state.totalIncome,
                                        totalExpenses = state.totalExpenses,
                                        savingsRate = state.savingsRate,
                                        isWideLayout = false
                                    )
                                }

                                if (state.accountAllocations.isNotEmpty()) {
                                    item(key = "cover_donut") {
                                        DonutChartCard(
                                            allocations = state.accountAllocations,
                                            isCompact = true
                                        )
                                    }
                                }

                                item(key = "cover_cashflow") {
                                    CashFlowBarChartCard(
                                        totalIncome = state.totalIncome,
                                        totalExpenses = state.totalExpenses
                                    )
                                }

                                if (state.categoryBreakdowns.isNotEmpty()) {
                                    item(key = "cover_categories") {
                                        CategoryBreakdownCard(categories = state.categoryBreakdowns)
                                    }
                                }

                                if (state.dailyTrends.isNotEmpty()) {
                                    item(key = "cover_trends") {
                                        DailyTrendChartCard(trends = state.dailyTrends)
                                    }
                                }

                                if (state.topMerchants.isNotEmpty()) {
                                    item(key = "cover_merchants") {
                                        TopMerchantsCard(
                                            merchants = state.topMerchants,
                                            useTwoColumnGrid = false
                                        )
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
        }
    }
}

/** Horizontal filter chip strip allowing users to scope analytics to All Accounts or a single account. */
@Composable
fun AccountFilterRow(
    accounts: List<BankAccountEntity>,
    selectedAccountId: String,
    onSelectAccount: (String) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item(key = "filter_all") {
            val isSelected = selectedAccountId == "ALL"
            Card(
                onClick = { onSelectAccount("ALL") },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) Color(0xFF001B3E) else Color(0xFFFDFBFF)
                ),
                border = BorderStroke(1.dp, if (isSelected) Color(0xFF001B3E) else Color(0xFFC4C6D0))
            ) {
                Text(
                    text = "All Accounts",
                    color = if (isSelected) Color.White else Color(0xFF1A1C1E),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        items(
            items = accounts,
            key = { it.accountId }
        ) { account ->
            val isSelected = selectedAccountId == account.accountId
            Card(
                onClick = { onSelectAccount(account.accountId) },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) Color(0xFF001B3E) else Color(0xFFFDFBFF)
                ),
                border = BorderStroke(1.dp, if (isSelected) Color(0xFF001B3E) else Color(0xFFC4C6D0))
            ) {
                Text(
                    text = account.productName,
                    color = if (isSelected) Color.White else Color(0xFF1A1C1E),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

/** Summary KPI card presenting net balance, total inflows, total outflows, and savings rate. */
@Composable
fun MetricsSummaryCard(
    totalBalance: Double,
    totalIncome: Double,
    totalExpenses: Double,
    savingsRate: Float,
    isWideLayout: Boolean = false
) {
    val df = remember { DecimalFormat("#,##0.00") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF001B3E)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        if (isWideLayout) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1.1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "NET ASSET LIQUIDITY",
                            color = Color(0xFFD6E3FF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        SavingsRatePill(savingsRate = savingsRate)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "R ${df.format(totalBalance)}",
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.SansSerif,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CashFlowMetricItem(
                        label = "Inflow / Income",
                        formattedAmount = "+R ${df.format(totalIncome)}",
                        isIncome = true
                    )
                    CashFlowMetricItem(
                        label = "Outflow / Expenses",
                        formattedAmount = "-R ${df.format(totalExpenses)}",
                        isIncome = false
                    )
                }
            }
        } else {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NET ASSET LIQUIDITY",
                        color = Color(0xFFD6E3FF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    SavingsRatePill(savingsRate = savingsRate)
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "R ${df.format(totalBalance)}",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.SansSerif,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CashFlowMetricItem(
                        label = "Inflow / Income",
                        formattedAmount = "+R ${df.format(totalIncome)}",
                        isIncome = true,
                        modifier = Modifier.weight(1f)
                    )
                    CashFlowMetricItem(
                        label = "Outflow / Expenses",
                        formattedAmount = "-R ${df.format(totalExpenses)}",
                        isIncome = false,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SavingsRatePill(savingsRate: Float) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (savingsRate >= 0) Color(0xFF116D34) else Color(0xFFBA1A1A))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = "Savings Rate: ${String.format(Locale.US, "%.1f", savingsRate)}%",
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun CashFlowMetricItem(
    label: String,
    formattedAmount: String,
    isIncome: Boolean,
    modifier: Modifier = Modifier
) {
    val tint = if (isIncome) Color(0xFF4ADE80) else Color(0xFFF87171)
    val circleBg = if (isIncome) Color(0xFF116D34).copy(alpha = 0.2f) else Color(0xFFBA1A1A).copy(alpha = 0.2f)
    val icon = if (isIncome) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(circleBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = label,
                color = Color(0xFF9EA3B0),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formattedAmount,
                color = tint,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Animated Compose Canvas donut chart visualizing liquidity allocation across linked accounts. */
@Composable
fun DonutChartCard(
    allocations: List<AccountAllocation>,
    isCompact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val df = remember { DecimalFormat("#,##0.00") }
    val animationProgress = remember { Animatable(0f) }

    LaunchedEffect(allocations) {
        animationProgress.animateTo(1f, animationSpec = tween(durationMillis = 800))
    }

    val donutSize = if (isCompact) 116.dp else 136.dp
    val strokeDp = if (isCompact) 20.dp else 24.dp

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFDFBFF)),
        border = BorderStroke(1.dp, Color(0xFFC4C6D0))
    ) {
        Column(modifier = Modifier.padding(if (isCompact) 16.dp else 20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.PieChart,
                    contentDescription = null,
                    tint = Color(0xFF001B3E),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Account Asset Allocation",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1C1E),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(donutSize)
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = strokeDp.toPx()
                        var startAngle = -90f

                        allocations.forEach { alloc ->
                            val sweepAngle = (alloc.percentage / 100f) * 360f * animationProgress.value
                            drawArc(
                                color = alloc.color,
                                startAngle = startAngle,
                                sweepAngle = sweepAngle,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                                size = Size(size.width, size.height)
                            )
                            startAngle += sweepAngle
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Accounts", fontSize = 10.sp, color = Color(0xFF74777F))
                        Text(
                            "${allocations.size}",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF001B3E)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(if (isCompact) 12.dp else 16.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allocations.forEach { alloc ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(alloc.color)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = alloc.name,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF1A1C1E),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "R ${df.format(alloc.balance)}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF44474E),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${String.format(Locale.US, "%.1f", alloc.percentage)}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF001B3E)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Grouped bar chart comparing total credit inflows against debit outflows. */
@Composable
fun CashFlowBarChartCard(
    totalIncome: Double,
    totalExpenses: Double,
    modifier: Modifier = Modifier
) {
    val df = remember { DecimalFormat("#,##0.00") }
    val animationProgress = remember { Animatable(0f) }

    LaunchedEffect(totalIncome, totalExpenses) {
        animationProgress.animateTo(1f, animationSpec = tween(durationMillis = 800))
    }

    val maxVal = maxOf(totalIncome, totalExpenses, 1.0)
    val incomeHeightRatio = (totalIncome / maxVal).toFloat() * animationProgress.value
    val expenseHeightRatio = (totalExpenses / maxVal).toFloat() * animationProgress.value

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFDFBFF)),
        border = BorderStroke(1.dp, Color(0xFFC4C6D0))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.BarChart,
                    contentDescription = null,
                    tint = Color(0xFF001B3E),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Income vs. Expenses Cash Flow",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1C1E),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier
                        .weight(1f)
                        .height(136.dp)
                ) {
                    Text(
                        text = "R ${df.format(totalIncome)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF116D34),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height((96 * incomeHeightRatio).dp)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(Color(0xFF116D34))
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Total Income", fontSize = 11.sp, color = Color(0xFF44474E), maxLines = 1)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier
                        .weight(1f)
                        .height(136.dp)
                ) {
                    Text(
                        text = "R ${df.format(totalExpenses)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFBA1A1A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height((96 * expenseHeightRatio).dp)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(Color(0xFFBA1A1A))
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Total Expenses", fontSize = 11.sp, color = Color(0xFF44474E), maxLines = 1)
                }
            }
        }
    }
}

/** Categorized spending/income breakdown card rendered with proportional progress indicators. */
@Composable
fun CategoryBreakdownCard(
    categories: List<CategoryBreakdown>,
    modifier: Modifier = Modifier
) {
    val df = remember { DecimalFormat("#,##0.00") }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFDFBFF)),
        border = BorderStroke(1.dp, Color(0xFFC4C6D0))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Category,
                    contentDescription = null,
                    tint = Color(0xFF001B3E),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Spending Category Breakdown",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1C1E),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                categories.forEach { cat ->
                    Column(modifier = Modifier.fillMaxWidth()) {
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
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(cat.color)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = cat.categoryName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1A1C1E),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "R ${df.format(cat.totalAmount)} (${String.format(Locale.US, "%.1f", cat.percentage)}%)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF44474E),
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { cat.percentage / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = cat.color,
                            trackColor = Color(0xFFE2E8F0)
                        )
                    }
                }
            }
        }
    }
}

/** Smooth Bezier area chart tracking net daily cash flow over the most recent 7 active days. */
@Composable
fun DailyTrendChartCard(
    trends: List<DailyTrendPoint>,
    modifier: Modifier = Modifier
) {
    val animationProgress = remember { Animatable(0f) }

    LaunchedEffect(trends) {
        animationProgress.animateTo(1f, animationSpec = tween(durationMillis = 800))
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFDFBFF)),
        border = BorderStroke(1.dp, Color(0xFFC4C6D0))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                    contentDescription = null,
                    tint = Color(0xFF001B3E),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Daily Cash Stream Trend",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1C1E),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            val maxAmt = trends.maxOfOrNull { kotlin.math.abs(it.amount) }?.coerceAtLeast(1.0) ?: 1.0

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val width = size.width
                    val height = size.height
                    val stepX = width / (trends.size - 1).coerceAtLeast(1)

                    val path = Path()
                    trends.forEachIndexed { i, pt ->
                        val normY = (pt.amount / maxAmt).toFloat()
                        val x = i * stepX
                        val y = height / 2 - (normY * (height / 2.2f) * animationProgress.value)

                        if (i == 0) {
                            path.moveTo(x, y)
                        } else {
                            val prevX = (i - 1) * stepX
                            val prevNormY = (trends[i - 1].amount / maxAmt).toFloat()
                            val prevY = height / 2 - (prevNormY * (height / 2.2f) * animationProgress.value)

                            val controlX1 = prevX + (x - prevX) / 2
                            path.cubicTo(controlX1, prevY, controlX1, y, x, y)
                        }
                    }

                    drawLine(
                        color = Color(0xFFC4C6D0),
                        start = Offset(0f, height / 2),
                        end = Offset(width, height / 2),
                        strokeWidth = 1.dp.toPx()
                    )

                    drawPath(
                        path = path,
                        color = Color(0xFF001B3E),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                trends.forEach { pt ->
                    Text(
                        text = pt.dateLabel,
                        fontSize = 10.sp,
                        color = Color(0xFF74777F),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Ranked outflow summary listing the top 5 merchants by total debit spend and transaction count. */
@Composable
fun TopMerchantsCard(
    merchants: List<MerchantOutflow>,
    useTwoColumnGrid: Boolean = false
) {
    val df = remember { DecimalFormat("#,##0.00") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFDFBFF)),
        border = BorderStroke(1.dp, Color(0xFFC4C6D0))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Store,
                    contentDescription = null,
                    tint = Color(0xFF001B3E),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Top Merchant Outflows",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1C1E),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (useTwoColumnGrid && merchants.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    merchants.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            MerchantRowItem(
                                merchant = pair[0],
                                df = df,
                                modifier = Modifier.weight(1f)
                            )
                            if (pair.size > 1) {
                                MerchantRowItem(
                                    merchant = pair[1],
                                    df = df,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    merchants.forEach { m ->
                        MerchantRowItem(
                            merchant = m,
                            df = df,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MerchantRowItem(
    merchant: MerchantOutflow,
    df: DecimalFormat,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFD6E3FF)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = merchant.merchantName.take(1),
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF001B3E),
                    fontSize = 13.sp
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = merchant.merchantName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1C1E),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${merchant.count} transactions",
                    fontSize = 10.sp,
                    color = Color(0xFF74777F)
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "-R ${df.format(merchant.totalSpent)}",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFBA1A1A),
            maxLines = 1
        )
    }
}
