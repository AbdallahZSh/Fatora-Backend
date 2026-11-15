
package com.abdellahshabat.fatora.data.integration

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4

import com.abdellahshabat.fatora.data.database.FatoraDatabase
import com.abdellahshabat.fatora.data.repository.CustomerRepository
import com.abdellahshabat.fatora.data.repository.TransactionRepository
import com.abdellahshabat.fatora.domain.usecase.AddDebtUseCase
import com.abdellahshabat.fatora.domain.usecase.AddPaymentUseCase

import kotlinx.coroutines.runBlocking

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UnknownCustomerIntegrationTest {

    private lateinit var database: FatoraDatabase
    private lateinit var customerRepository: CustomerRepository
    private lateinit var transactionRepository: TransactionRepository

    private lateinit var addDebtUseCase: AddDebtUseCase
    private lateinit var addPaymentUseCase: AddPaymentUseCase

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

        addDebtUseCase = AddDebtUseCase(transactionRepository)
        addPaymentUseCase = AddPaymentUseCase(transactionRepository)
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun unknownCustomer_shouldRejectNewDebt() = runBlocking {

        // Arrange: Use an ID that does not exist
        val unknownCustomerId = "unknown-customer-123"

        // Act & Assert: Adding debt must fail
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                addDebtUseCase(unknownCustomerId, "10", "Milk")
            }
        }

        // Verify: No transaction was saved
        val transactions = transactionRepository.getAllTransactions()

        assertEquals(0, transactions.size)
    }

    @Test
    fun unknownCustomer_shouldRejectNewPayment() = runBlocking {

        // Arrange: Use an ID that does not exist
        val unknownCustomerId = "unknown-customer-456"

        // Act & Assert: Adding payment must fail
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                addPaymentUseCase(unknownCustomerId, "10")
            }
        }

        // Verify: No transaction was saved
        val transactions = transactionRepository.getAllTransactions()

        assertEquals(0, transactions.size)
    }
}
