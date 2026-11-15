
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
import com.abdellahshabat.fatora.domain.usecase.ArchiveCustomerUseCase
import com.abdellahshabat.fatora.domain.usecase.CalculateBalanceUseCase

import kotlinx.coroutines.runBlocking

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RestoreCustomerIntegrationTest {

    private lateinit var database: FatoraDatabase
    private lateinit var customerRepository: CustomerRepository
    private lateinit var transactionRepository: TransactionRepository

    private lateinit var addCustomerUseCase: AddCustomerUseCase
    private lateinit var addDebtUseCase: AddDebtUseCase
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
    fun restoredCustomer_shouldAcceptNewTransactions() = runBlocking {

        // Create customer | إنشاء عميل
        val customer = addCustomerUseCase("Ahmed", "0599000000")

        // Archive customer | أرشفة العميل
        archiveCustomerUseCase(customer.id)

        // Restore customer | استعادة العميل
        customerRepository.restoreCustomer(customer.id)

        // Verify customer is active | التأكد أن العميل نشط
        val restoredCustomer =
            customerRepository.getCustomerById(customer.id)

        assertFalse(restoredCustomer!!.isArchived)

        // Add new debt after restoration
        // إضافة دين جديد بعد الاستعادة
        val debt = addDebtUseCase(customer.id, "5", "Milk")

        assertEquals(500L, debt.amount)

        // Verify final balance | التأكد من الرصيد النهائي
        assertEquals(500L, calculateBalanceUseCase(customer.id))
    }
}
