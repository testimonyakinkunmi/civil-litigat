package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "quiz_attempts")
data class QuizAttempt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long = 1L,
    val weekName: String,
    val courseCategory: String = "",
    val scenario: String,
    val selectedIndex: Int,
    val correctIndex: Int,
    val isCorrect: Boolean = (selectedIndex == correctIndex),
    val timestamp: Long = System.currentTimeMillis(),
    val responseTimeMs: Long = 0L
)
