package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exam_templates")
data class ExamTemplate(
    @PrimaryKey val testName: String,
    val specialty: String,
    val defaultPrice: Double,
    val parametersJson: String // Serialized List<LabParameter> using ParameterJsonHelper
)
