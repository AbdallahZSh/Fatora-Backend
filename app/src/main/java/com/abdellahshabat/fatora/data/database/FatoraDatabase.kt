package com.abdellahshabat.fatora.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

import com.abdellahshabat.fatora.data.database.dao.CustomerDao
import com.abdellahshabat.fatora.data.database.dao.TransactionDao

import com.abdellahshabat.fatora.data.database.entity.Customer
import com.abdellahshabat.fatora.data.database.entity.Transaction

//نربط الجدولين وقسمي DAO داخل قاعدة بيانات واحدة.
//Tables Customer , Transaction
//CustomerDao , TransactionDao

//"@Database وظيفته "
// يخبر Room أن هذا تعريف قاعدة البيانات
@TypeConverters(TransactionTypeConverter::class)
@Database(
//entities	يحدد الجداول الموجودة
    entities = [
        Customer::class,
        Transaction::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FatoraDatabase : RoomDatabase() {

    // Customer database operations | عمليات العملاء
    //customerDao()	الوصول إلى عمليات العملاء
    abstract fun customerDao(): CustomerDao

    // Transaction database operations | عمليات المعاملات المالية
    //transactionDao()	الوصول إلى العمليات المالية
    abstract fun transactionDao(): TransactionDao

    companion object {

        @Volatile
        private var INSTANCE: FatoraDatabase? = null

        // Create one database instance | إنشاء نسخة واحدة من قاعدة البيانات
        //getInstance()	إنشاء نسخة واحدة مشتركة من قاعدة البيانات
        fun getInstance(context: Context): FatoraDatabase {

            return INSTANCE ?: synchronized(this) {

                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FatoraDatabase::class.java,
                    "fatora_database" /*fatora_database	اسم ملف قاعدة البيانات المحلية*/
                ).build()

                INSTANCE = instance

                instance
            }
        }
    }
}
