package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.BudgetDoc
import com.example.data.model.GoalDoc
import com.example.data.model.GoalEntryDoc
import com.example.data.model.TransactionDoc
import com.example.data.model.UserSettingsDoc

@Database(
    entities = [
        UserSettingsDoc::class,
        TransactionDoc::class,
        BudgetDoc::class,
        GoalDoc::class,
        GoalEntryDoc::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class FinanceDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao

    companion object {
        @Volatile
        private var INSTANCE: FinanceDatabase? = null

        fun getInstance(context: Context): FinanceDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FinanceDatabase::class.java,
                    "mis_gastos.db",
                ).build().also { INSTANCE = it }
            }
    }
}
