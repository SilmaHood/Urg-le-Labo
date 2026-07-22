package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "price_grid")
data class PriceGrid(
    @PrimaryKey val testName: String,
    val price: Double
)
