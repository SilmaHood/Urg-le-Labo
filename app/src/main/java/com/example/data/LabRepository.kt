package com.example.data

import com.example.network.GeminiClient
import kotlinx.coroutines.flow.Flow

class LabRepository(private val db: AppDatabase) {
    val patientDao = db.patientDao()
    val initiatorDao = db.initiatorDao()
    val examDao = db.examDao()
    val priceGridDao = db.priceGridDao()
    val medicalSpecialtyDao = db.medicalSpecialtyDao()
    val examTemplateDao = db.examTemplateDao()

    // Specialties
    val allSpecialties: Flow<List<MedicalSpecialty>> = medicalSpecialtyDao.getAllSpecialties()
    suspend fun insertSpecialty(specialty: MedicalSpecialty) = medicalSpecialtyDao.insertSpecialty(specialty)
    suspend fun deleteSpecialty(specialty: MedicalSpecialty) = medicalSpecialtyDao.deleteSpecialty(specialty)

    // Exam Templates
    val allTemplates: Flow<List<ExamTemplate>> = examTemplateDao.getAllTemplates()
    suspend fun insertTemplate(template: ExamTemplate) = examTemplateDao.insertTemplate(template)
    suspend fun deleteTemplate(template: ExamTemplate) = examTemplateDao.deleteTemplate(template)

    // Price Grid
    val allPrices: Flow<List<PriceGrid>> = priceGridDao.getAllPrices()
    
    suspend fun getPriceForTest(testName: String): PriceGrid? = priceGridDao.getPriceForTest(testName)
    
    suspend fun insertOrUpdatePrice(priceGrid: PriceGrid) = priceGridDao.insertPrice(priceGrid)

    // Patients
    val allPatients: Flow<List<Patient>> = patientDao.getAllPatients()
    
    suspend fun getPatientById(id: Long): Patient? = patientDao.getPatientById(id)
    
    suspend fun insertPatient(patient: Patient): Long = patientDao.insertPatient(patient)
    
    suspend fun deletePatient(patient: Patient) = patientDao.deletePatient(patient)

    // Initiators
    val allInitiators: Flow<List<Initiator>> = initiatorDao.getAllInitiators()
    
    suspend fun getInitiatorById(id: Long): Initiator? = initiatorDao.getInitiatorById(id)
    
    suspend fun insertInitiator(initiator: Initiator): Long = initiatorDao.insertInitiator(initiator)
    
    suspend fun deleteInitiator(initiator: Initiator) = initiatorDao.deleteInitiator(initiator)

    // Exams
    val allExams: Flow<List<Exam>> = examDao.getAllExams()
    
    fun getExamsForPatient(patientId: Long): Flow<List<Exam>> = examDao.getExamsForPatient(patientId)
    
    fun getExamsByInitiator(initiatorId: Long): Flow<List<Exam>> = examDao.getExamsByInitiator(initiatorId)
    
    suspend fun getExamById(id: Long): Exam? = examDao.getExamById(id)
    
    suspend fun insertExam(exam: Exam): Long = examDao.insertExam(exam)
    
    suspend fun updateExam(exam: Exam) = examDao.updateExam(exam)
    
    suspend fun deleteExam(exam: Exam) = examDao.deleteExam(exam)

    // Clear all clinical data (patients, initiators, exams)
    suspend fun clearAllClinicalData() {
        examDao.clearAllExams()
        patientDao.clearAllPatients()
        initiatorDao.clearAllInitiators()
    }

    // Request AI clinical recommendations
    suspend fun generateRecommendationsForExam(examId: Long): Boolean {
        val exam = getExamById(examId) ?: return false
        val patient = getPatientById(exam.patientId) ?: return false
        
        // Calculate age from birthdate (simple calculation or string check)
        val age = try {
            val parts = patient.birthDate.split("-")
            if (parts.size >= 1) {
                val birthYear = parts[0].toIntOrNull() ?: 1990
                val currentYear = 2026 // Based on local time metadata 2026
                (currentYear - birthYear).toString()
            } else {
                "35"
            }
        } catch (e: Exception) {
            "35"
        }

        val genderText = if (patient.gender == "F") "Féminin" else "Masculin"

        val recommendations = GeminiClient.fetchClinicalRecommendations(
            specialty = exam.specialty,
            testName = exam.testName,
            patientName = patient.name,
            patientAge = age,
            patientGender = genderText,
            results = exam.parametersJson,
            risk = exam.clinicalRisk
        )

        val updatedExam = exam.copy(recommendations = recommendations)
        updateExam(updatedExam)
        return true
    }
}
