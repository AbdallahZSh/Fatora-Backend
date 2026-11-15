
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
import com.abdellahshabat.fatora.domain.usecase.AddDebtUseCase
import com.abdellahshabat.fatora.domain.usecase.AddPaymentUseCase
import com.abdellahshabat.fatora.domain.usecase.CalculateBalanceUseCase

import kotlinx.coroutines.runBlocking

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OverpaymentIntegrationTest {

    private lateinit var database: FatoraDatabase
    private lateinit var customerRepository: CustomerRepository
    private lateinit var transactionRepository: TransactionRepository

    private lateinit var addCustomerUseCase: AddCustomerUseCase
    private lateinit var addDebtUseCase: AddDebtUseCase
    private lateinit var addPaymentUseCase: AddPaymentUseCase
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
        addDebtUseCase = AddDebtUseCase(transactionRepository)
        addPaymentUseCase = AddPaymentUseCase(transactionRepository)
        calculateBalanceUseCase = CalculateBalanceUseCase(transactionRepository)
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun overpayment_shouldCreateCustomerCredit() = runBlocking {

        // Arrange: Create a customer
        val customer = addCustomerUseCase(
            name = "Ahmed",
            phone = "0599000000"
        )

        // Act: Add 10 shekels debt
        addDebtUseCase(customer.id, "10", "Bread")

        // Act: Customer pays 15 shekels
        val payment = addPaymentUseCase(customer.id, "15")

        // Assert: Payment is saved correctly
        assertEquals(1500L, payment.amount)
        assertEquals(TransactionType.PAYMENT, payment.type)

        // Assert: Calculate totals
        val totalDebt = calculateBalanceUseCase.getTotalDebt(customer.id)
        val totalPayments = calculateBalanceUseCase.getTotalPayments(customer.id)

        assertEquals(1000L, totalDebt)
        assertEquals(1500L, totalPayments)

        // Assert: Customer has 5 shekels credit
        val balance = calculateBalanceUseCase(customer.id)

        assertEquals(-500L, balance)
        assertTrue(balance < 0L)
    }
}
