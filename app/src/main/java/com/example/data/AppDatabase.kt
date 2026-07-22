package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Patient::class, Initiator::class, Exam::class, PriceGrid::class, MedicalSpecialty::class, ExamTemplate::class], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun patientDao(): PatientDao
    abstract fun initiatorDao(): InitiatorDao
    abstract fun examDao(): ExamDao
    abstract fun priceGridDao(): PriceGridDao
    abstract fun medicalSpecialtyDao(): MedicalSpecialtyDao
    abstract fun examTemplateDao(): ExamTemplateDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "urgele_lab_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
