
package com.abdellahshabat.fatora.data.integration

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4

import com.abdellahshabat.fatora.data.database.FatoraDatabase
import com.abdellahshabat.fatora.data.database.entity.Customer
import com.abdellahshabat.fatora.data.database.entity.Transaction
import com.abdellahshabat.fatora.data.database.entity.TransactionType

import kotlinx.coroutines.runBlocking

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomerDaoArchiveProtectionTest {

    private lateinit var database: FatoraDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        database = Room.inMemoryDatabaseBuilder(
            context,
            FatoraDatabase::class.java
        ).build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    // Test 1: Customer with debt cannot be archived
    // اختبار 1: لا يمكن أرشفة عميل عليه دين
    @Test
    fun archiveCustomer_withDebt_shouldBeRejected() = runBlocking {

        val customer = Customer(
            id = "customer_debt",
            name = "Ahmed"
        )

        database.customerDao().insertCustomer(customer)

        database.transactionDao().insertTransaction(
            Transaction(
                id = "debt_1",
                customerId = customer.id,
                amount = 1000L,
                type = TransactionType.DEBT
            )
        )

        val result = database.customerDao().archiveCustomer(customer.id)

        assertEquals(0, result)

        val savedCustomer =
            database.customerDao().getCustomerById(customer.id)

        assertFalse(savedCustomer!!.isArchived)
    }

    // Test 2: Customer with credit cannot be archived
    // اختبار 2: لا يمكن أرشفة عميل لديه رصيد دائن
    @Test
    fun archiveCustomer_withCredit_shouldBeRejected() = runBlocking {

        val customer = Customer(
            id = "customer_credit",
            name = "Mohammed"
        )

        database.customerDao().insertCustomer(customer)

        database.transactionDao().insertTransaction(
            Transaction(
                id = "payment_1",
                customerId = customer.id,
                amount = 1500L,
                type = TransactionType.PAYMENT
            )
        )

        val result = database.customerDao().archiveCustomer(customer.id)

        assertEquals(0, result)

        val savedCustomer =
            database.customerDao().getCustomerById(customer.id)

        assertFalse(savedCustomer!!.isArchived)
    }

    // Test 3: Customer with zero balance can be archived
    // اختبار 3: يمكن أرشفة عميل رصيده صفر
    @Test
    fun archiveCustomer_withZeroBalance_shouldSucceed() = runBlocking {

        val customer = Customer(
            id = "customer_zero",
            name = "Ali"
        )

        database.customerDao().insertCustomer(customer)

        database.transactionDao().insertTransaction(
            Transaction(
                id = "debt_2",
                customerId = customer.id,
                amount = 1000L,
                type = TransactionType.DEBT
            )
        )

        database.transactionDao().insertTransaction(
            Transaction(
                id = "payment_2",
                customerId = customer.id,
                amount = 1000L,
                type = TransactionType.PAYMENT
            )
        )

        val result = database.customerDao().archiveCustomer(customer.id)

        assertEquals(1, result)

        val savedCustomer =
            database.customerDao().getCustomerById(customer.id)

        assertTrue(savedCustomer!!.isArchived)
    }

    // Test 4: Customer without transactions can be archived
    // اختبار 4: يمكن أرشفة عميل ليس لديه معاملات
    @Test
    fun archiveCustomer_withoutTransactions_shouldSucceed() = runBlocking {

        val customer = Customer(
            id = "customer_empty",
            name = "Omar"
        )

        database.customerDao().insertCustomer(customer)

        val result = database.customerDao().archiveCustomer(customer.id)

        assertEquals(1, result)

        val savedCustomer =
            database.customerDao().getCustomerById(customer.id)

        assertTrue(savedCustomer!!.isArchived)
    }
}
