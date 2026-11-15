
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
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ArchivedCustomerTransactionIntegrationTest {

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

        calculateBalanceUseCase = CalculateBalanceUseCase(transactionRepository)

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
    fun archivedCustomer_shouldRejectNewDebt() = runBlocking {

        // Arrange: Create and archive a customer
        val customer = addCustomerUseCase("Ahmed", "0599000000")
        archiveCustomerUseCase(customer.id)

        // Act & Assert: Adding debt must fail
        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                addDebtUseCase(customer.id, "10", "Milk")
            }
        }

        // Verify: No transaction was saved
        val transactions =
            transactionRepository.getCustomerTransactions(customer.id)

        assertEquals(0, transactions.size)
        assertEquals(0L, calculateBalanceUseCase(customer.id))
    }

    @Test
    fun archivedCustomer_shouldRejectNewPayment() = runBlocking {

        // Arrange: Create and archive a customer
        val customer = addCustomerUseCase("Ahmed", "0599000000")
        archiveCustomerUseCase(customer.id)

        // Act & Assert: Adding payment must fail
        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                addPaymentUseCase(customer.id, "10")
            }
        }

        // Verify: No transaction was saved
        val transactions =
            transactionRepository.getCustomerTransactions(customer.id)

        assertEquals(0, transactions.size)
        assertEquals(0L, calculateBalanceUseCase(customer.id))
    }
}
