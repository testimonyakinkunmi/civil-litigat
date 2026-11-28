package com.example.data

import androidx.room.Entity

@Entity(
    tableName = "bookmarked_questions",
    primaryKeys = ["accountId", "scenario"]
)
data class BookmarkedQuestion(
    val accountId: Long = 1L,
    val scenario: String,
    val weekName: String,
    val optionsJson: String,
    val correctIndex: Int,
    val verbatimCorrection: String,
    val timestamp: Long = System.currentTimeMillis()
)
