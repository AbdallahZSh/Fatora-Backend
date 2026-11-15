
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
class PaymentIntegrationTest {

    private lateinit var database: FatoraDatabase

    private lateinit var customerRepository: CustomerRepository
    private lateinit var transactionRepository: TransactionRepository

    private lateinit var addCustomerUseCase: AddCustomerUseCase
    private lateinit var addDebtUseCase: AddDebtUseCase
    private lateinit var addPaymentUseCase: AddPaymentUseCase
    private lateinit var calculateBalanceUseCase: CalculateBalanceUseCase

    @Before
    fun setup() {

        // Create temporary database
        // إنشاء قاعدة بيانات مؤقتة
        val context = ApplicationProvider.getApplicationContext<Context>()

        database = Room.inMemoryDatabaseBuilder(
            context,
            FatoraDatabase::class.java
        ).build()

        // Initialize repositories
        // تجهيز المستودعات
        customerRepository = CustomerRepository(database.customerDao())

        transactionRepository = TransactionRepository(
            database.transactionDao(),
            database.customerDao()
        )

        // Initialize Use Cases
        // تجهيز منطق الأعمال
        addCustomerUseCase = AddCustomerUseCase(customerRepository)
        addDebtUseCase = AddDebtUseCase(transactionRepository)
        addPaymentUseCase = AddPaymentUseCase(transactionRepository)
        calculateBalanceUseCase = CalculateBalanceUseCase(transactionRepository)
    }

    @After
    fun closeDatabase() {
        // Close temporary database
        // إغلاق قاعدة البيانات المؤقتة
        database.close()
    }

    @Test
    fun addPayment_shouldCalculateRemainingBalanceCorrectly() = runBlocking {

        // Step 1: Add customer
        // الخطوة الأولى: إضافة عميل
        val customer = addCustomerUseCase(
            name = "Ahmed",
            phone = "0599000000"
        )

        // Step 2: Add debt of 25 Shekels
        // الخطوة الثانية: تسجيل دين بقيمة 25 شيكل
        addDebtUseCase(
            customer.id,
            "25",
            "Bread"
        )

        // Step 3: Add payment of 10 Shekels
        // الخطوة الثالثة: تسجيل دفعة بقيمة 10 شواكل
        val payment = addPaymentUseCase(
            customer.id,
            "10"
        )

        // Step 4: Verify payment amount
        // الخطوة الرابعة: التأكد من مبلغ الدفعة بالأغورات
        assertEquals(1000L, payment.amount)

        // Step 5: Verify transaction type
        // الخطوة الخامسة: التأكد من نوع العملية
        assertEquals(TransactionType.PAYMENT, payment.type)

        // Step 6: Verify saved transactions
        // الخطوة السادسة: التأكد من حفظ العمليتين
        val transactions =
            transactionRepository.getCustomerTransactions(customer.id)

        assertEquals(2, transactions.size)

        // Step 7: Verify total debt
        // الخطوة السابعة: إجمالي الديون
        val totalDebt =
            calculateBalanceUseCase.getTotalDebt(customer.id)

        assertEquals(2500L, totalDebt)

        // Step 8: Verify total payments
        // الخطوة الثامنة: إجمالي الدفعات
        val totalPayments =
            calculateBalanceUseCase.getTotalPayments(customer.id)

        assertEquals(1000L, totalPayments)

        // Step 9: Verify remaining balance
        // الخطوة التاسعة: حساب الرصيد المتبقي
        val balance = calculateBalanceUseCase(customer.id)

        assertEquals(1500L, balance)
        assertTrue(balance > 0L)
    }
}
