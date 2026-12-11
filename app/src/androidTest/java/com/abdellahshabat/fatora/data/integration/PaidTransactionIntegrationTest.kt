
package com.abdellahshabat.fatora.data.integration

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4

import com.abdellahshabat.fatora.data.database.FatoraDatabase
import com.abdellahshabat.fatora.data.database.entity.TransactionType
import com.abdellahshabat.fatora.data.repository.CustomerRepository
import com.abdellahshabat.fatora.data.repository.TransactionRepository
import com.abdellahshabat.fatora.domain.usecase.AddCustomerUseCase
import com.abdellahshabat.fatora.domain.usecase.AddPaidTransactionUseCase
import com.abdellahshabat.fatora.domain.usecase.CalculateBalanceUseCase

import kotlinx.coroutines.runBlocking

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PaidTransactionIntegrationTest {

    private lateinit var database: FatoraDatabase

    private lateinit var customerRepository: CustomerRepository
    private lateinit var transactionRepository: TransactionRepository

    private lateinit var addCustomerUseCase: AddCustomerUseCase
    private lateinit var addPaidTransactionUseCase: AddPaidTransactionUseCase
    private lateinit var calculateBalanceUseCase: CalculateBalanceUseCase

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
        addPaidTransactionUseCase =
            AddPaidTransactionUseCase(transactionRepository)

        calculateBalanceUseCase =
            CalculateBalanceUseCase(transactionRepository)
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun addPaidTransaction_shouldSaveTransactionWithoutChangingBalance() = runBlocking {

        // Step 1: Add a customer
        val customer = addCustomerUseCase(
            name = "Ahmed",
            phone = "0599000000"
        )

        // Step 2: Record a fully paid transaction
        val paidTransaction = addPaidTransactionUseCase(
            customer.id,
            "50",
            "Groceries"
        )

        // Step 3: Verify amount conversion
        assertEquals(5000L, paidTransaction.amount)

        // Step 4: Verify transaction type
        assertEquals(TransactionType.PAID, paidTransaction.type)

        // Step 5: Verify transaction is saved
        val transactions =
            transactionRepository.getCustomerTransactions(customer.id)

        assertEquals(1, transactions.size)
        assertEquals(TransactionType.PAID, transactions[0].type)

        // Step 6: Verify total debt
        val totalDebt =
            calculateBalanceUseCase.getTotalDebt(customer.id)

        assertEquals(0L, totalDebt)

        // Step 7: Verify total payments
        val totalPayments =
            calculateBalanceUseCase.getTotalPayments(customer.id)

        assertEquals(0L, totalPayments)

        // Step 8: Verify final balance
        val balance = calculateBalanceUseCase(customer.id)

        assertEquals(0L, balance)
    }
}
