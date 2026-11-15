
package com.abdellahshabat.fatora.data.integration

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4

import com.abdellahshabat.fatora.data.database.FatoraDatabase
import com.abdellahshabat.fatora.data.repository.CustomerRepository
import com.abdellahshabat.fatora.data.repository.TransactionRepository
import com.abdellahshabat.fatora.domain.usecase.AddCustomerUseCase
import com.abdellahshabat.fatora.domain.usecase.AddDebtUseCase
import com.abdellahshabat.fatora.domain.usecase.AddPaymentUseCase
import com.abdellahshabat.fatora.domain.usecase.ArchiveCustomerUseCase
import com.abdellahshabat.fatora.domain.usecase.CalculateBalanceUseCase

import kotlinx.coroutines.runBlocking

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ArchivedCustomerIntegrationTest {

    private lateinit var database: FatoraDatabase
    private lateinit var customerRepository: CustomerRepository
    private lateinit var transactionRepository: TransactionRepository

    private lateinit var addCustomerUseCase: AddCustomerUseCase
    private lateinit var addDebtUseCase: AddDebtUseCase
    private lateinit var addPaymentUseCase: AddPaymentUseCase
    private lateinit var calculateBalanceUseCase: CalculateBalanceUseCase
    private lateinit var archiveCustomerUseCase: ArchiveCustomerUseCase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        database = Room.inMemoryDatabaseBuilder(
            context,
            FatoraDatabase::class.java
        ).build()

        customerRepository = CustomerRepository(database.customerDao())

        transactionRepository = TransactionRepository(
            database.transactionDao(),
            database.customerDao()
        )

        addCustomerUseCase = AddCustomerUseCase(customerRepository)
        addDebtUseCase = AddDebtUseCase(transactionRepository)
        addPaymentUseCase = AddPaymentUseCase(transactionRepository)

        calculateBalanceUseCase =
            CalculateBalanceUseCase(transactionRepository)

        archiveCustomerUseCase = ArchiveCustomerUseCase(
            customerRepository,
            calculateBalanceUseCase
        )
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun archivedCustomer_withOutstandingDebt_shouldBeRejected() = runBlocking {

        // Create customer | إنشاء عميل
        val customer = addCustomerUseCase("Ahmed", "0599000000")

        // Add debt | إضافة دين
        addDebtUseCase(customer.id, "10", "Bread")

        // Try to archive customer | محاولة أرشفة العميل
        var rejected = false

        try {
            archiveCustomerUseCase(customer.id)
        } catch (e: IllegalStateException) {
            rejected = true
        }

        // Verify archive was rejected | التأكد من رفض الأرشفة
        assertTrue(rejected)

        val savedCustomer =
            customerRepository.getCustomerById(customer.id)

        assertFalse(savedCustomer!!.isArchived)
    }

    @Test
    fun archivedCustomer_withZeroBalance_shouldBeArchived() = runBlocking {

        // Create customer | إنشاء عميل
        val customer = addCustomerUseCase("Ahmed", "0599000000")

        // Add debt of 10 shekels | إضافة دين 10 شواكل
        addDebtUseCase(customer.id, "10", "Bread")

        // Pay the full amount | تسديد المبلغ بالكامل
        addPaymentUseCase(customer.id, "10")

        // Verify balance is zero | التأكد أن الرصيد صفر
        assertEquals(0L, calculateBalanceUseCase(customer.id))

        // Archive customer | أرشفة العميل
        archiveCustomerUseCase(customer.id)

        val savedCustomer =
            customerRepository.getCustomerById(customer.id)

        // Verify customer is archived | التأكد من أرشفة العميل
        assertTrue(savedCustomer!!.isArchived)

        // Verify old transactions are preserved
        // التأكد من بقاء المعاملات القديمة
        val transactions =
            transactionRepository.getCustomerTransactions(customer.id)

        assertEquals(2, transactions.size)
    }
}
