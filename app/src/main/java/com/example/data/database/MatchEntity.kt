package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "match_history")
data class MatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val playerOneName: String,
    val playerTwoName: String,
    val playerOneScore: Int,
    val playerTwoScore: Int,
    val winnerName: String?,
    val gameType: String, // "Pass & Play" or "Vs Bot"
    val durationSeconds: Long,
    val timestamp: Long = System.currentTimeMillis()
)
