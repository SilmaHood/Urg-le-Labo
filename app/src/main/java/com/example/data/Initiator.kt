package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "initiators")
data class Initiator(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val specialty: String,
    val commissionPercentage: Double = 10.0, // e.g. 10.0 %
    val phone: String,
    val email: String = ""
)
