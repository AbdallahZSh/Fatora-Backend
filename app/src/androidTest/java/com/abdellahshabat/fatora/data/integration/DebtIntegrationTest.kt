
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
import com.abdellahshabat.fatora.domain.usecase.CalculateBalanceUseCase

import kotlinx.coroutines.runBlocking

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DebtIntegrationTest {

    private lateinit var database: FatoraDatabase

    private lateinit var customerRepository: CustomerRepository
    private lateinit var transactionRepository: TransactionRepository

    private lateinit var addCustomerUseCase: AddCustomerUseCase
    private lateinit var addDebtUseCase: AddDebtUseCase
    private lateinit var calculateBalanceUseCase: CalculateBalanceUseCase

    @Before
    fun setup() {

        // Create temporary database
        // إنشاء قاعدة بيانات مؤقتة للاختبار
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
        calculateBalanceUseCase = CalculateBalanceUseCase(transactionRepository)
    }

    @After
    fun closeDatabase() {
        // Close temporary database
        // إغلاق قاعدة البيانات المؤقتة
        database.close()
    }

    @Test
    fun addDebt_shouldSaveDebtAndCalculateBalanceCorrectly() = runBlocking {

        // Step 1: Add a customer
        // الخطوة الأولى: إضافة عميل
        val customer = addCustomerUseCase(
            name = "Ahmed",
            phone = "0599000000"
        )

        // Step 2: Add debt of 25 Shekels
        // الخطوة الثانية: إضافة دين بقيمة 25 شيكل
        val debt = addDebtUseCase(
            customer.id,
            "25",
            "Bread"
        )

        // Step 3: Verify amount conversion
        // الخطوة الثالثة: التأكد من تحويل المبلغ إلى أغورات
        assertEquals(2500L, debt.amount)

        // Step 4: Verify transaction type
        // الخطوة الرابعة: التأكد من نوع العملية
        assertEquals(TransactionType.DEBT, debt.type)

        // Step 5: Verify saved transaction
        // الخطوة الخامسة: التأكد من حفظ العملية
        val transactions =
            transactionRepository.getCustomerTransactions(customer.id)

        assertEquals(1, transactions.size)
        assertEquals(2500L, transactions[0].amount)

        // Step 6: Verify total debt
        // الخطوة السادسة: التأكد من إجمالي الديون
        val totalDebt =
            calculateBalanceUseCase.getTotalDebt(customer.id)

        assertEquals(2500L, totalDebt)

        // Step 7: Verify total payments
        // الخطوة السابعة: التأكد من عدم وجود دفعات
        val totalPayments =
            calculateBalanceUseCase.getTotalPayments(customer.id)

        assertEquals(0L, totalPayments)

        // Step 8: Verify final balance
        // الخطوة الثامنة: التأكد من الرصيد النهائي
        val balance = calculateBalanceUseCase(customer.id)

        assertEquals(2500L, balance)
        assertTrue(balance > 0L)
    }
}
