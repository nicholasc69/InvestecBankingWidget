package com.example.wear.widget

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import androidx.glance.wear.core.ContainerInfo
import androidx.glance.wear.core.WearWidgetParams
import androidx.glance.wear.core.WidgetInstanceId
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.BankAccountEntity
import com.example.data.model.TransactionEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@SuppressLint("RestrictedApi")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BankWearWidgetTest {

    @Test
    fun provideWidgetData_withAccount_serializesRemoteComposeDocument() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val account = BankAccountEntity(
            accountId = "acc-1",
            accountNumber = "1234567890",
            accountName = "Private Banking Account",
            referenceName = "Private Banking",
            productName = "Private Bank Account",
            kycCompliant = true,
            profileId = "prof-1",
            profileName = "John Doe",
            currency = "ZAR",
            availableBalance = 54321.00,
            currentBalance = 54321.00,
            lastUpdated = System.currentTimeMillis()
        )
        val tx = TransactionEntity(
            id = 1L,
            accountId = "acc-1",
            type = "DEBIT",
            transactionType = "Card Purchase",
            status = "POSTED",
            description = "Coffee Shop",
            amount = 150.00,
            runningBalance = 54171.00,
            postingDate = "2026-08-01",
            transactionDate = "2026-08-01",
            uuid = "uuid-1"
        )
        val widget = BankWearWidget(
            previewAccount = account,
            previewTotalAccounts = 1,
            previewLastTx = tx
        )

        for (containerType in listOf(
            ContainerInfo.CONTAINER_TYPE_SMALL,
            ContainerInfo.CONTAINER_TYPE_LARGE,
        )) {
            val params = WearWidgetParams(
                instanceId = WidgetInstanceId(namespace = "test", id = 1),
                containerType = containerType,
                widthDp = if (containerType == ContainerInfo.CONTAINER_TYPE_LARGE) 232f else 224f,
                heightDp = if (containerType == ContainerInfo.CONTAINER_TYPE_LARGE) 144f else 84f,
                horizontalPaddingDp = 8f,
                verticalPaddingDp = 8f,
                cornerRadiusDp = 16f,
            )
            val data = widget.provideWidgetData(context, params)
            val rawContent = data.captureRawContent(context, params)
            assertNotNull(rawContent.rcDocument)
            assertTrue(rawContent.rcDocument.isNotEmpty())
        }
    }

    @Test
    fun provideWidgetData_emptyState_serializesRemoteComposeDocument() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val widget = BankWearWidget()

        for (containerType in listOf(
            ContainerInfo.CONTAINER_TYPE_SMALL,
            ContainerInfo.CONTAINER_TYPE_LARGE,
        )) {
            val params = WearWidgetParams(
                instanceId = WidgetInstanceId(namespace = "test", id = 2),
                containerType = containerType,
                widthDp = 224f,
                heightDp = 120f,
                horizontalPaddingDp = 8f,
                verticalPaddingDp = 8f,
                cornerRadiusDp = 16f,
            )
            val data = widget.provideWidgetData(context, params)
            val rawContent = data.captureRawContent(context, params)
            assertNotNull(rawContent.rcDocument)
            assertTrue(rawContent.rcDocument.isNotEmpty())
        }
    }

    @Test
    fun updateReceiver_isNotExportedInManifest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val receiverInfo = context.packageManager.getReceiverInfo(
            ComponentName(context, BankWearWidgetUpdateReceiver::class.java),
            0
        )
        assertFalse(receiverInfo.exported)
    }
}
