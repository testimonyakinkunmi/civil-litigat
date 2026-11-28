package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_streak")
data class UserStreak(
    @PrimaryKey val accountId: Long = 1L,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastActiveDate: String = ""
)
