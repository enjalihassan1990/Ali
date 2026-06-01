package com.example.ui.game

import androidx.compose.ui.graphics.Color

enum class Player {
    PLAYER_ONE,
    PLAYER_TWO;

    fun other(): Player {
        return if (this == PLAYER_ONE) PLAYER_TWO else PLAYER_ONE
    }
}

enum class GameMode {
    PASS_AND_PLAY,
    VS_BOT_EASY,
    VS_BOT_HARD
}

enum class GameStatus {
    NOT_STARTED,
    PLAYING,
    PAUSED,
    FINISHED
}

data class LineKey(
    val row: Int,
    val col: Int,
    val isVertical: Boolean
)

data class BoxState(
    val row: Int,
    val col: Int,
    val owner: Player? = null
)

// Represents a historical move in the game for undo actions
data class MoveRecord(
    val line: LineKey,
    val player: Player,
    val completedBoxes: List<Pair<Int, Int>> // List of box coordinates (row, col) completed by this move
)
