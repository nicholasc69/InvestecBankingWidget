package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BankDatabase
import com.example.data.model.TransactionEntity
import com.example.data.repository.BankRepository
import com.example.di.AndroidKeyValueSettings
import com.example.ui.analytics.AnalyticsViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnalyticsDailyTrendTest {

    private lateinit var db: BankDatabase
    private lateinit var viewModel: AnalyticsViewModel
    private lateinit var tempFile: File

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BankDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tempFile = File(context.filesDir, "datastore/analytics_test_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create { tempFile }
        val prefs = context.getSharedPreferences("analytics_test_prefs", Context.MODE_PRIVATE)
        val repo = BankRepository(db.bankAccountDao(), db.transactionDao(), AndroidKeyValueSettings(dataStore, prefs))
        viewModel = AnalyticsViewModel(repo)
    }

    @After
    fun tearDown() {
        db.close()
        if (tempFile.exists()) tempFile.delete()
    }

    @Test
    fun computeDailyTrends_returnsMostRecentSevenDaysInChronologicalOrder() {
        // Mirror Room's ORDER BY postingDate DESC (newest first) across 9 days
        val transactions = (9 downTo 1).map { day ->
            TransactionEntity(
                accountId = "acc-1",
                type = "CREDIT",
                transactionType = "Deposit",
                status = "POSTED",
                description = "Day $day",
                amount = day * 100.0,
                runningBalance = day * 100.0,
                postingDate = "2026-08-0$day",
                transactionDate = "2026-08-0$day",
                uuid = "u-$day"
            )
        }

        val trends = viewModel.computeDailyTrends(transactions)

        assertEquals(7, trends.size)
        assertEquals(
            listOf("03 Aug", "04 Aug", "05 Aug", "06 Aug", "07 Aug", "08 Aug", "09 Aug"),
            trends.map { it.dateLabel }
        )
        assertEquals(300.0, trends.first().amount, 0.01)
        assertEquals(900.0, trends.last().amount, 0.01)
    }
}
