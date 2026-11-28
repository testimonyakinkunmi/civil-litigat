package com.example.data

import androidx.room.Entity

@Entity(
    tableName = "mistake_records",
    primaryKeys = ["accountId", "scenario"]
)
data class MistakeRecord(
    val accountId: Long = 1L,
    val scenario: String,
    val weekName: String,
    val courseCategory: String,
    val lastWrongOptionText: String,
    val correctOptionText: String,
    val verbatimCorrection: String,
    val missCount: Int = 1,
    val isMastered: Boolean = false,
    val lastMissedAt: Long = System.currentTimeMillis()
)
