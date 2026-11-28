package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "multiplayer_matches")
data class MultiplayerMatchRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mode: String, // WIFI_DUEL, WIFI_GROUP, ASYNC_CODE, PASS_AND_PLAY
    val courseCategory: String,
    val seed: Long,
    val playerName: String,
    val playerScore: Int,
    val totalQuestions: Int,
    val opponentName: String,
    val opponentScore: Int,
    val rank: Int = 1,
    val totalPlayers: Int = 2,
    val durationSeconds: Int = 0,
    val won: Boolean = false,
    val isDraw: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
