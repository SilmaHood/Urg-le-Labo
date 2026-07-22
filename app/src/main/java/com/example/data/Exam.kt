package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exams")
data class Exam(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val patientId: Long,
    val initiatorId: Long,
    val date: Long = System.currentTimeMillis(),
    val specialty: String, // Hématologie, Biochimie, etc.
    val testName: String,
    val parametersJson: String, // JSON serialization of measured parameters
    val totalPrice: Double,
    val commissionAmount: Double, // calculated as totalPrice * commissionPercentage / 100
    val clinicalRisk: String, // "Normal", "Attention" (Warning), "Critique" (Critical)
    val recommendations: String = "", // AI recommendations
    val isUrgent: Boolean = false,
    val isCommissionPaid: Boolean = false,
    val status: String = "Completed", // "Draft", "Completed"
    val isValidatedByUrgele: Boolean = false,
    val signaturePointsJson: String = "",
    val stampName: String = "",
    val stampTitle: String = "",
    val stampRegNo: String = "",
    val validationDate: Long = 0
)
