package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "medical_specialties")
data class MedicalSpecialty(
    @PrimaryKey val name: String
)
