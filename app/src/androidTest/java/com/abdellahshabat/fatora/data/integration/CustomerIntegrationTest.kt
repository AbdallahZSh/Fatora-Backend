package com.abdellahshabat.fatora.data.integration

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.abdellahshabat.fatora.data.database.FatoraDatabase
import com.abdellahshabat.fatora.data.repository.CustomerRepository
import com.abdellahshabat.fatora.domain.usecase.AddCustomerUseCase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Tests the complete customer creation flow.
// اختبار مسار إضافة العميل من UseCase حتى قاعدة البيانات.

@RunWith(AndroidJUnit4::class)
class CustomerIntegrationTest {

    private lateinit var database: FatoraDatabase
    private lateinit var customerRepository: CustomerRepository
    private lateinit var addCustomerUseCase: AddCustomerUseCase

    // Runs before each test.
    // يتم تنفيذه قبل كل اختبار.
    @Before
    fun setup() {

        val context = ApplicationProvider
            .getApplicationContext<Context>()

        // Create a temporary in-memory database.
        // إنشاء قاعدة بيانات مؤقتة في الذاكرة.
        database = Room.inMemoryDatabaseBuilder(
            context,
            FatoraDatabase::class.java
        ).build()

        // Connect DAO to Repository.
        // ربط DAO مع Repository.
        customerRepository = CustomerRepository(
            database.customerDao()
        )

        // Connect Repository to UseCase.
        // ربط Repository مع UseCase.
        addCustomerUseCase = AddCustomerUseCase(
            customerRepository
        )
    }

    // Runs after each test.
    // يتم تنفيذه بعد كل اختبار.
    @After
    fun closeDatabase() {
        database.close()
    }

    // Test adding and retrieving a customer.
    // اختبار إضافة عميل واسترجاعه.
    @Test
    fun addCustomer_shouldSaveCustomerInDatabase() = runBlocking {

        // Add a new customer.
        // إضافة عميل جديد.
        val createdCustomer = addCustomerUseCase(
            name = "Ahmed",
            phone = "0599000000"
        )

        // Retrieve customer from the database.
        // استرجاع العميل من قاعدة البيانات.
        val savedCustomer = customerRepository.getCustomerById(
            createdCustomer.id
        )

        // Verify the saved data.
        // التأكد من صحة البيانات المحفوظة.
        assertNotNull(savedCustomer)

        assertEquals(
            "Ahmed",
            savedCustomer?.name
        )

        assertEquals(
            "0599000000",
            savedCustomer?.phone
        )

        assertTrue(createdCustomer.id.isNotBlank())
    }
}
