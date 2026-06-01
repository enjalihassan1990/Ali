package com.example.ui.game

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.MatchEntity
import com.example.data.repository.MatchRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Grid Dimensions: 5x7 dots -> 4x6 = 24 boxes
const val GRID_DOTS_ROWS = 5
const val GRID_DOTS_COLS = 7
const val TOTAL_BOXES = 24

data class GameBoardState(
    // 5 rows x 6 horizontal lines
    val horizontalLines: List<List<Boolean>> = List(GRID_DOTS_ROWS) { List(GRID_DOTS_COLS - 1) { false } },
    // 4 rows x 7 vertical lines
    val verticalLines: List<List<Boolean>> = List(GRID_DOTS_ROWS - 1) { List(GRID_DOTS_COLS) { false } },
    // 4 rows x 6 columns representing box owners (null if none)
    val boxOwners: List<List<Player?>> = List(GRID_DOTS_ROWS - 1) { List(GRID_DOTS_COLS - 1) { null } }
)

data class GameUIState(
    val board: GameBoardState = GameBoardState(),
    val currentPlayer: Player = Player.PLAYER_ONE,
    val playerOneName: String = "Player 1",
    val playerTwoName: String = "Player 2",
    val scoreOne: Int = 0,
    val scoreTwo: Int = 0,
    val gameMode: GameMode = GameMode.PASS_AND_PLAY,
    val status: GameStatus = GameStatus.NOT_STARTED,
    val winner: Player? = null,
    val isDraw: Boolean = false,
    val isBotThinking: Boolean = false,
    val moveHistory: List<MoveRecord> = emptyList(),
    val matchStartTime: Long = 0L,
    val elapsedSeconds: Long = 0L
)

class GameViewModel(val repository: MatchRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(GameUIState())
    val uiState: StateFlow<GameUIState> = _uiState.asStateFlow()

    val matchHistoryList = repository.allMatches

    // Keeps tracking elapsed time of the active match
    init {
        viewModelScope.launch {
            while (true) {
                delay(1000)
                if (_uiState.value.status == GameStatus.PLAYING) {
                    _uiState.update { it.copy(elapsedSeconds = (System.currentTimeMillis() - it.matchStartTime) / 1000) }
                }
            }
        }
    }

    fun setupGame(p1Name: String, p2Name: String, mode: GameMode) {
        val actualP2Name = when (mode) {
            GameMode.PASS_AND_PLAY -> if (p2Name.trim().isEmpty()) "Player 2" else p2Name
            GameMode.VS_BOT_EASY -> "Classic Bot 🤖"
            GameMode.VS_BOT_HARD -> "Grandmaster Bot 🧠"
        }
        val actualP1Name = if (p1Name.trim().isEmpty()) "Player 1" else p1Name

        _uiState.update {
            GameUIState(
                playerOneName = actualP1Name,
                playerTwoName = actualP2Name,
                gameMode = mode,
                status = GameStatus.PLAYING,
                matchStartTime = System.currentTimeMillis()
            )
        }
    }

    fun selectLine(row: Int, col: Int, isVertical: Boolean) {
        val state = _uiState.value
        if (state.status != GameStatus.PLAYING) return
        if (state.isBotThinking) return

        // If it is Bot's turn, do not allow human selection
        if (isBotTurn()) return

        performLineSelection(row, col, isVertical)
    }

    private fun isBotTurn(): Boolean {
        val state = _uiState.value
        return state.gameMode != GameMode.PASS_AND_PLAY && state.currentPlayer == Player.PLAYER_TWO
    }

    private fun performLineSelection(row: Int, col: Int, isVertical: Boolean): Boolean {
        val state = _uiState.value
        val board = state.board

        // Check bounds & duplication
        if (isVertical) {
            if (row !in 0 until (GRID_DOTS_ROWS - 1) || col !in 0 until GRID_DOTS_COLS) return false
            if (board.verticalLines[row][col]) return false
        } else {
            if (row !in 0 until GRID_DOTS_ROWS || col !in 0 until (GRID_DOTS_COLS - 1)) return false
            if (board.horizontalLines[row][col]) return false
        }

        // Draw the line
        val nextHorizontal = board.horizontalLines.map { it.toMutableList() }
        val nextVertical = board.verticalLines.map { it.toMutableList() }

        if (isVertical) {
            nextVertical[row][col] = true
        } else {
            nextHorizontal[row][col] = true
        }

        // Check for completed boxes
        val adjacentBoxes = getAdjacentBoxes(row, col, isVertical)
        val completedBoxesThisTurn = mutableListOf<Pair<Int, Int>>()
        val nextBoxOwners = board.boxOwners.map { it.toMutableList() }

        for (box in adjacentBoxes) {
            val (r, c) = box
            if (nextBoxOwners[r][c] == null) {
                // Check if all four sides are completed
                val top = nextHorizontal[r][c]
                val bottom = nextHorizontal[r + 1][c]
                val left = nextVertical[r][c]
                val right = nextVertical[r][c + 1]

                if (top && bottom && left && right) {
                    nextBoxOwners[r][c] = state.currentPlayer
                    completedBoxesThisTurn.add(box)
                }
            }
        }

        // Update calculations
        val hasCompletedBox = completedBoxesThisTurn.isNotEmpty()

        // Scores calculation
        var newScoreOne = state.scoreOne
        var newScoreTwo = state.scoreTwo
        if (state.currentPlayer == Player.PLAYER_ONE) {
            newScoreOne += completedBoxesThisTurn.size
        } else {
            newScoreTwo += completedBoxesThisTurn.size
        }

        // Record the move
        val record = MoveRecord(
            line = LineKey(row, col, isVertical),
            player = state.currentPlayer,
            completedBoxes = completedBoxesThisTurn
        )
        val nextHistory = state.moveHistory + record

        // Choose next player
        val nextPlayer = if (hasCompletedBox) state.currentPlayer else state.currentPlayer.other()

        // Check if finished
        val totalOwned = nextBoxOwners.flatten().count { it != null }
        val isFinished = totalOwned == TOTAL_BOXES

        var gameWinner: Player? = null
        var isDraw = false
        var currentStatus = state.status

        if (isFinished) {
            currentStatus = GameStatus.FINISHED
            if (newScoreOne > newScoreTwo) {
                gameWinner = Player.PLAYER_ONE
            } else if (newScoreTwo > newScoreOne) {
                gameWinner = Player.PLAYER_TWO
            } else {
                isDraw = true
            }

            // Save completed match to local history
            val entity = MatchEntity(
                playerOneName = state.playerOneName,
                playerTwoName = state.playerTwoName,
                playerOneScore = newScoreOne,
                playerTwoScore = newScoreTwo,
                winnerName = when {
                    isDraw -> null
                    gameWinner == Player.PLAYER_ONE -> state.playerOneName
                    else -> state.playerTwoName
                },
                gameType = when (state.gameMode) {
                    GameMode.PASS_AND_PLAY -> "Pass & Play"
                    GameMode.VS_BOT_EASY -> "Vs Classic Bot"
                    GameMode.VS_BOT_HARD -> "Vs Grandmaster Bot"
                },
                durationSeconds = state.elapsedSeconds
            )
            viewModelScope.launch {
                repository.insertMatch(entity)
            }
        }

        _uiState.update {
            it.copy(
                board = GameBoardState(
                    horizontalLines = nextHorizontal.map { inner -> inner.toList() },
                    verticalLines = nextVertical.map { inner -> inner.toList() },
                    boxOwners = nextBoxOwners.map { inner -> inner.toList() }
                ),
                currentPlayer = nextPlayer,
                scoreOne = newScoreOne,
                scoreTwo = newScoreTwo,
                moveHistory = nextHistory,
                status = currentStatus,
                winner = gameWinner,
                isDraw = isDraw
            )
        }

        // Trigger bot turn if needed
        if (currentStatus == GameStatus.PLAYING && !hasCompletedBox && nextPlayer == Player.PLAYER_TWO && state.gameMode != GameMode.PASS_AND_PLAY) {
            triggerBotTurn()
        } else if (currentStatus == GameStatus.PLAYING && hasCompletedBox && nextPlayer == Player.PLAYER_TWO && state.gameMode != GameMode.PASS_AND_PLAY) {
            // Bot gets another turn because it completed a box!
            triggerBotTurn()
        }

        return true
    }

    private fun triggerBotTurn() {
        _uiState.update { it.copy(isBotThinking = true) }
        viewModelScope.launch {
            // Artificial delay to make bot feel alive
            delay(800)
            val lineToDraw = calculateBotMove()
            _uiState.update { it.copy(isBotThinking = false) }
            if (lineToDraw != null) {
                performLineSelection(lineToDraw.row, lineToDraw.col, lineToDraw.isVertical)
            }
        }
    }

    private fun calculateBotMove(): LineKey? {
        val state = _uiState.value
        val board = state.board

        // Get list of all undrawn lines
        val undrawnLines = mutableListOf<LineKey>()
        for (r in 0 until GRID_DOTS_ROWS) {
            for (c in 0 until (GRID_DOTS_COLS - 1)) {
                if (!board.horizontalLines[r][c]) {
                    undrawnLines.add(LineKey(r, c, false))
                }
            }
        }
        for (r in 0 until (GRID_DOTS_ROWS - 1)) {
            for (c in 0 until GRID_DOTS_COLS) {
                if (!board.verticalLines[r][c]) {
                    undrawnLines.add(LineKey(r, c, true))
                }
            }
        }

        if (undrawnLines.isEmpty()) return null

        // Easy Bot mode: 60% chance to claim winning moves, 40% random play
        if (state.gameMode == GameMode.VS_BOT_EASY) {
            val capturingMoves = undrawnLines.filter { completesAnyBox(it, board) }
            if (capturingMoves.isNotEmpty() && Math.random() < 0.6) {
                return capturingMoves.random()
            }
            return undrawnLines.random()
        }

        // Hard/Grandmaster Bot mode: Precise logic with Priority system
        // Priority 1: Pick any moves that COMPLETE a box (this gives us points & bonus turns)
        val capturingMoves = undrawnLines.filter { completesAnyBox(it, board) }
        if (capturingMoves.isNotEmpty()) {
            return capturingMoves.random()
        }

        // Priority 2: Safe moves (drawing it does NOT allow opponent to capture on next turn).
        // This means, for any adjacent boxes, their drawn count must be strictly less than 2
        // so that adding this line makes it at most 2, rather than 3.
        val safeMoves = undrawnLines.filter { line ->
            val adjacent = getAdjacentBoxes(line.row, line.col, line.isVertical)
            adjacent.all { (br, bc) ->
                getBoxDrawnCount(br, bc, board.horizontalLines, board.verticalLines) < 2
            }
        }
        if (safeMoves.isNotEmpty()) {
            return safeMoves.random()
        }

        // Priority 3: Pick lines that minimize ক্ষতি/giving away boxes.
        // If we must give away boxes, prefer a choice that results as isolated or random
        return undrawnLines.random()
    }

    private fun completesAnyBox(line: LineKey, board: GameBoardState): Boolean {
        val adjacent = getAdjacentBoxes(line.row, line.col, line.isVertical)
        return adjacent.any { (br, bc) ->
            // Check if drawing this line would make total drawn lines for this box = 4 (since it currently has 3)
            getBoxDrawnCount(br, bc, board.horizontalLines, board.verticalLines) == 3
        }
    }

    private fun getBoxDrawnCount(r: Int, c: Int, hLines: List<List<Boolean>>, vLines: List<List<Boolean>>): Int {
        var count = 0
        if (hLines[r][c]) count++
        if (hLines[r + 1][c]) count++
        if (vLines[r][c]) count++
        if (vLines[r][c + 1]) count++
        return count
    }

    private fun getAdjacentBoxes(row: Int, col: Int, isVertical: Boolean): List<Pair<Int, Int>> {
        val boxes = mutableListOf<Pair<Int, Int>>()
        if (isVertical) {
            // Vertical line row (0..3), col (0..6)
            if (col > 0) boxes.add(Pair(row, col - 1))
            if (col < GRID_DOTS_COLS - 1) boxes.add(Pair(row, col))
        } else {
            // Horizontal line row (0..4), col (0..5)
            if (row > 0) boxes.add(Pair(row - 1, col))
            if (row < GRID_DOTS_ROWS - 1) boxes.add(Pair(row, col))
        }
        return boxes
    }

    fun undoLastMove() {
        val state = _uiState.value
        if (state.moveHistory.isEmpty()) return
        if (state.isBotThinking) return

        // In Playing VS Bot, an undo should undo BOTH Bot's move and the Player's preceding move
        // unless of course we are undoing a finished state or Bot made multiple moves
        if (state.gameMode != GameMode.PASS_AND_PLAY) {
            // If it's vs CPU, keep rolling back moves until it is Player 1's turn,
            // or perform a double-rollback
            performUndoOnce()
            if (_uiState.value.currentPlayer == Player.PLAYER_TWO && _uiState.value.moveHistory.isNotEmpty()) {
                performUndoOnce()
            }
        } else {
            performUndoOnce()
        }
    }

    private fun performUndoOnce() {
        val state = _uiState.value
        val history = state.moveHistory
        if (history.isEmpty()) return

        val lastMove = history.last()
        val nextHistory = history.dropLast(1)

        val nextHorizontal = state.board.horizontalLines.map { it.toMutableList() }
        val nextVertical = state.board.verticalLines.map { it.toMutableList() }
        val nextBoxOwners = state.board.boxOwners.map { it.toMutableList() }

        // Remove line
        val line = lastMove.line
        if (line.isVertical) {
            nextVertical[line.row][line.col] = false
        } else {
            nextHorizontal[line.row][line.col] = false
        }

        // Remove owners
        for (box in lastMove.completedBoxes) {
            val (r, c) = box
            nextBoxOwners[r][c] = null
        }

        // Adjust scores
        var newScoreOne = state.scoreOne
        var newScoreTwo = state.scoreTwo
        if (lastMove.player == Player.PLAYER_ONE) {
            newScoreOne -= lastMove.completedBoxes.size
        } else {
            newScoreTwo -= lastMove.completedBoxes.size
        }

        _uiState.update {
            it.copy(
                board = GameBoardState(
                    horizontalLines = nextHorizontal.map { inner -> inner.toList() },
                    verticalLines = nextVertical.map { inner -> inner.toList() },
                    boxOwners = nextBoxOwners.map { inner -> inner.toList() }
                ),
                currentPlayer = lastMove.player,
                scoreOne = newScoreOne,
                scoreTwo = newScoreTwo,
                moveHistory = nextHistory,
                status = if (it.status == GameStatus.FINISHED) GameStatus.PLAYING else it.status,
                winner = null,
                isDraw = false
            )
        }
    }

    fun restartGame() {
        val state = _uiState.value
        setupGame(state.playerOneName, state.playerTwoName, state.gameMode)
    }

    fun clearStats() {
        viewModelScope.launch {
            repository.deleteAllMatches()
        }
    }
}

// Extension function to help observe Match History
class GameViewModelFactory(private val repository: MatchRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GameViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return GameViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

