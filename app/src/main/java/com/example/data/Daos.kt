package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PatientDao {
    @Query("SELECT * FROM patients ORDER BY name ASC")
    fun getAllPatients(): Flow<List<Patient>>

    @Query("SELECT * FROM patients WHERE id = :id LIMIT 1")
    suspend fun getPatientById(id: Long): Patient?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPatient(patient: Patient): Long

    @Delete
    suspend fun deletePatient(patient: Patient)

    @Query("DELETE FROM patients")
    suspend fun clearAllPatients()
}

@Dao
interface InitiatorDao {
    @Query("SELECT * FROM initiators ORDER BY name ASC")
    fun getAllInitiators(): Flow<List<Initiator>>

    @Query("SELECT * FROM initiators WHERE id = :id LIMIT 1")
    suspend fun getInitiatorById(id: Long): Initiator?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInitiator(initiator: Initiator): Long

    @Delete
    suspend fun deleteInitiator(initiator: Initiator)

    @Query("DELETE FROM initiators")
    suspend fun clearAllInitiators()
}

@Dao
interface ExamDao {
    @Query("SELECT * FROM exams ORDER BY date DESC")
    fun getAllExams(): Flow<List<Exam>>

    @Query("SELECT * FROM exams WHERE patientId = :patientId ORDER BY date DESC")
    fun getExamsForPatient(patientId: Long): Flow<List<Exam>>

    @Query("SELECT * FROM exams WHERE initiatorId = :initiatorId ORDER BY date DESC")
    fun getExamsByInitiator(initiatorId: Long): Flow<List<Exam>>

    @Query("SELECT * FROM exams WHERE id = :id LIMIT 1")
    suspend fun getExamById(id: Long): Exam?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExam(exam: Exam): Long

    @Update
    suspend fun updateExam(exam: Exam)

    @Delete
    suspend fun deleteExam(exam: Exam)

    @Query("DELETE FROM exams")
    suspend fun clearAllExams()
}

@Dao
interface PriceGridDao {
    @Query("SELECT * FROM price_grid ORDER BY testName ASC")
    fun getAllPrices(): Flow<List<PriceGrid>>

    @Query("SELECT * FROM price_grid WHERE testName = :testName LIMIT 1")
    suspend fun getPriceForTest(testName: String): PriceGrid?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrice(priceGrid: PriceGrid)

    @Update
    suspend fun updatePrice(priceGrid: PriceGrid)
}

@Dao
interface MedicalSpecialtyDao {
    @Query("SELECT * FROM medical_specialties ORDER BY name ASC")
    fun getAllSpecialties(): Flow<List<MedicalSpecialty>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpecialty(specialty: MedicalSpecialty)

    @Delete
    suspend fun deleteSpecialty(specialty: MedicalSpecialty)
}

@Dao
interface ExamTemplateDao {
    @Query("SELECT * FROM exam_templates ORDER BY testName ASC")
    fun getAllTemplates(): Flow<List<ExamTemplate>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: ExamTemplate)

    @Delete
    suspend fun deleteTemplate(template: ExamTemplate)
}

