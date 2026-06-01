package com.example.ui.game

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.MatchEntity
import java.text.SimpleDateFormat
import java.util.*

// Defined colors for Geometric Balance design theme
// To maintain compatibility with MainActivity.kt Scaffold, we define ColorObsidianBg as the new light background color.
val ColorObsidianBg = Color(0xFFFDF8FF)
val ColorSurfaceSlate = Color(0xFFF3EDF7) // M3 neutral container
val ColorBorderGray = Color(0xFFE7E0EC) // M3 outline border
val ColorPlayerOne = Color(0xFF6750A4) // Purple #6750a4
val ColorPlayerOneLight = Color(0xFFEADDFF)
val ColorPlayerTwo = Color(0xFFB3261E) // Red #b3261e
val ColorPlayerTwoLight = Color(0xFFF9DEDC)
val ColorMutedText = Color(0xFF49454F) // M3 medium gray

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val matchHistory by viewModel.matchHistoryList.collectAsState(initial = emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Dots & Boxes",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Default,
                            color = Color(0xFF1C1B1F),
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = "First to 13 boxes wins",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Normal,
                            fontFamily = FontFamily.Default,
                            color = ColorMutedText
                        )
                    }
                },
                actions = {
                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(44.dp)
                            .background(ColorPlayerOneLight, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Color(0xFF21005D),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ColorObsidianBg,
                    titleContentColor = Color(0xFF1C1B1F)
                )
            )
        },
        containerColor = ColorObsidianBg,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            when (state.status) {
                GameStatus.NOT_STARTED -> {
                    GameSetupScreen(
                        onStartGame = { p1, p2, mode ->
                            viewModel.setupGame(p1, p2, mode)
                        },
                        matchHistory = matchHistory,
                        onClearStats = { viewModel.clearStats() }
                    )
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Player Turn & Score Banner
                        ScoresBanner(state)

                        // The Interactive Board
                        Spacer(modifier = Modifier.height(16.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            GamePlayBoard(
                                state = state,
                                onSelectLine = { row, col, isVertical ->
                                    viewModel.selectLine(row, col, isVertical)
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))

                        // Game controls and status indicators
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (state.status == GameStatus.PLAYING) {
                                Text(
                                    text = "Timer: ${formatDuration(state.elapsedSeconds)}",
                                    fontFamily = FontFamily.Default,
                                    fontSize = 14.sp,
                                    color = ColorMutedText,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Dynamic state notification
                            GameStatusAlert(state)

                            // Command Panel (Undo, Reset, Setup)
                            ActionControlPanel(
                                state = state,
                                onUndo = { viewModel.undoLastMove() },
                                onRestart = { viewModel.restartGame() },
                                onBackToSetup = {
                                    // Soft reset by creating a new SETUP state
                                    viewModel.restartGame()
                                    viewModel.undoLastMove() // simple reset triggering GameUIState clean slate
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GameSetupScreen(
    onStartGame: (String, String, GameMode) -> Unit,
    matchHistory: List<MatchEntity>,
    onClearStats: () -> Unit
) {
    var p1Name by remember { mutableStateOf("Player 1") }
    var p2Name by remember { mutableStateOf("Player 2") }
    var gameMode by remember { mutableStateOf(GameMode.PASS_AND_PLAY) }
    var showHistory by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Welcome Banner and Icon
        item {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(ColorPlayerOneLight, Color.Transparent)
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Casino,
                    contentDescription = null,
                    tint = ColorPlayerOne,
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        item {
            Text(
                text = "Dots & Boxes Arena",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = Color(0xFF1C1B1F),
                fontFamily = FontFamily.Default,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Connect dots, claim boxes, conquer 24 slots!",
                fontSize = 13.sp,
                color = ColorMutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Mode Selecting Panel
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ColorBorderGray, RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(ColorSurfaceSlate)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "SELECT MATCH MODE",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ColorPlayerOne,
                    fontFamily = FontFamily.Default,
                    letterSpacing = 0.5.sp
                )

                // Match mode choices
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val choices = listOf(
                        ModeChoice(GameMode.PASS_AND_PLAY, Icons.Default.People, "Local 2P"),
                        ModeChoice(GameMode.VS_BOT_EASY, Icons.Default.SmartToy, "Easy CPU"),
                        ModeChoice(GameMode.VS_BOT_HARD, Icons.Default.Psychology, "Hard CPU")
                    )
                    choices.forEach { choice ->
                        val isSelected = gameMode == choice.mode
                        Button(
                            onClick = { gameMode = choice.mode },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("mode_${choice.mode.name.lowercase()}"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) ColorPlayerOne else ColorPlayerOneLight,
                                contentColor = if (isSelected) Color.White else Color(0xFF21005D)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(4.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(imageVector = choice.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(text = choice.label, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Custom Player Names fields
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ColorBorderGray, RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(ColorSurfaceSlate)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "PLAYER IDENTITY SETTINGS",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ColorPlayerOne,
                    fontFamily = FontFamily.Default
                )

                // Player 1 Input
                OutlinedTextField(
                    value = p1Name,
                    onValueChange = { p1Name = it },
                    label = { Text("Player 1 Name (Purple)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("p1_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ColorPlayerOne,
                        unfocusedBorderColor = ColorBorderGray,
                        focusedLabelColor = ColorPlayerOne,
                        unfocusedLabelColor = ColorMutedText,
                        focusedTextColor = Color(0xFF1C1B1F),
                        unfocusedTextColor = Color(0xFF1C1B1F)
                    )
                )

                // Player 2 Input (only shown if Local 2P selected)
                AnimatedVisibility(
                    visible = gameMode == GameMode.PASS_AND_PLAY,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    OutlinedTextField(
                        value = p2Name,
                        onValueChange = { p2Name = it },
                        label = { Text("Player 2 Name (Red)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("p2_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ColorPlayerTwo,
                            unfocusedBorderColor = ColorBorderGray,
                            focusedLabelColor = ColorPlayerTwo,
                            unfocusedLabelColor = ColorMutedText,
                            focusedTextColor = Color(0xFF1C1B1F),
                            unfocusedTextColor = Color(0xFF1C1B1F)
                        )
                    )
                }
            }
        }

        // Run match Button
        item {
            Button(
                onClick = {
                    val p2NameFinal = if (gameMode == GameMode.PASS_AND_PLAY) p2Name else "CPU"
                    onStartGame(p1Name, p2NameFinal, gameMode)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("start_game_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ColorPlayerOne,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                    Text(text = "LAUNCH PLAYGROUND", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }

        // Accordion header for stats history
        item {
            HorizontalDivider(color = ColorBorderGray, thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))

            OutlinedButton(
                onClick = { showHistory = !showHistory },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = ColorSurfaceSlate,
                    contentColor = ColorPlayerOne
                ),
                border = BorderStroke(1.dp, ColorBorderGray),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Leaderboard, contentDescription = null, tint = ColorPlayerOne)
                        Text(text = "SAVED MATCH ARCHIVE (${matchHistory.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Icon(
                        imageVector = if (showHistory) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = ColorPlayerOne
                    )
                }
            }
        }

        if (showHistory) {
            if (matchHistory.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = ColorSurfaceSlate),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Inbox, contentDescription = null, tint = ColorMutedText, modifier = Modifier.size(36.dp))
                            Text(text = "No recorded matches found.", fontSize = 13.sp, color = ColorMutedText)
                            Text(text = "Play a complete game to document your score sheet!", fontSize = 11.sp, color = ColorMutedText, textAlign = TextAlign.Center)
                        }
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onClearStats,
                            colors = ButtonDefaults.textButtonColors(contentColor = ColorPlayerTwo)
                        ) {
                            Icon(imageVector = Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "CLEAR ALL STATS", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                items(matchHistory) { match ->
                    MatchHistoryRow(match = match)
                }
            }
        }
    }
}

data class ModeChoice(
    val mode: GameMode,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val label: String
)

@Composable
fun ScoresBanner(state: GameUIState) {
    val isP1Turn = state.currentPlayer == Player.PLAYER_ONE && state.status == GameStatus.PLAYING
    val isP2Turn = state.currentPlayer == Player.PLAYER_TWO && state.status == GameStatus.PLAYING

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp)
            .border(1.dp, ColorBorderGray, RoundedCornerShape(24.dp))
            .shadow(
                elevation = 2.dp,
                shape = RoundedCornerShape(24.dp)
            ),
        colors = CardDefaults.cardColors(containerColor = ColorSurfaceSlate),
        shape = RoundedCornerShape(24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            // Player 1
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp)
                    .graphicsLayer {
                        alpha = if (state.status != GameStatus.PLAYING || isP1Turn) 1f else 0.4f
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Active indicator line
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isP1Turn) ColorPlayerOne else Color.Transparent)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = state.playerOneName.uppercase(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isP1Turn) ColorPlayerOne else ColorMutedText,
                    maxLines = 1,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                val scoreOneStr = String.format(Locale.getDefault(), "%02d", state.scoreOne)
                Text(
                    text = scoreOneStr,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Light,
                    color = Color(0xFF1C1B1F)
                )
            }

            // Vertical Divider line match bg-[#cac4d0]
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight(0.6f)
                    .background(Color(0xFFCAC4D0))
            )

            // Player 2
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp)
                    .graphicsLayer {
                        alpha = if (state.status != GameStatus.PLAYING || isP2Turn) 1f else 0.4f
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Active indicator line
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isP2Turn) ColorPlayerTwo else Color.Transparent)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = state.playerTwoName.uppercase(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isP2Turn) ColorPlayerTwo else ColorMutedText,
                    maxLines = 1,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                val scoreTwoStr = String.format(Locale.getDefault(), "%02d", state.scoreTwo)
                Text(
                    text = scoreTwoStr,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Light,
                    color = Color(0xFF1C1B1F)
                )
            }
        }
    }
}

@Composable
fun GamePlayBoard(
    state: GameUIState,
    onSelectLine: (row: Int, col: Int, isVertical: Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.22f) // Standard screen ratio for nice proportional board
            .border(1.dp, ColorBorderGray, RoundedCornerShape(32.dp))
            .clip(RoundedCornerShape(32.dp))
            .background(Color.White)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        val boardWidth = maxWidth
        val colGap = boardWidth / (GRID_DOTS_COLS - 1)
        val boardHeight = colGap * (GRID_DOTS_ROWS - 1)

        Box(
            modifier = Modifier.size(width = boardWidth, height = boardHeight)
        ) {
            // LAYER 1: Filled closed boxes with visual letters or values
            for (r in 0 until (GRID_DOTS_ROWS - 1)) {
                for (c in 0 until (GRID_DOTS_COLS - 1)) {
                    val owner = state.board.boxOwners[r][c]
                    val boxLeft = colGap * c
                    val boxTop = colGap * r

                    AnimatedVisibility(
                        visible = owner != null,
                        enter = scaleIn(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) + fadeIn(),
                        modifier = Modifier.offset(x = boxLeft, y = boxTop)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = colGap + 0.5.dp, height = colGap + 0.5.dp)
                                .background(
                                    if (owner == Player.PLAYER_ONE) ColorPlayerOne.copy(alpha = 0.12f) else ColorPlayerTwo.copy(alpha = 0.12f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (owner == Player.PLAYER_ONE) ColorPlayerOne.copy(alpha = 0.2f) else ColorPlayerTwo.copy(alpha = 0.2f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (owner == Player.PLAYER_ONE) "1" else "2",
                                color = if (owner == Player.PLAYER_ONE) ColorPlayerOne else ColorPlayerTwo,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp
                            )
                        }
                    }
                }
            }

            // LAYER 2: Drawing lines Canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Horizontal lines
                for (r in 0 until GRID_DOTS_ROWS) {
                    for (c in 0 until (GRID_DOTS_COLS - 1)) {
                        val isDrawn = state.board.horizontalLines[r][c]
                        val startX = (colGap * c).toPx()
                        val startY = (colGap * r).toPx()
                        val endX = (colGap * (c + 1)).toPx()
                        val endY = (colGap * r).toPx()

                        if (isDrawn) {
                            val lastMoveOfThisLine = state.moveHistory.find { it.line == LineKey(r, c, false) }
                            val lineColor = if (lastMoveOfThisLine?.player == Player.PLAYER_ONE) ColorPlayerOne else if (lastMoveOfThisLine?.player == Player.PLAYER_TWO) ColorPlayerTwo else ColorPlayerOne

                            drawLine(
                                color = lineColor,
                                start = Offset(startX, startY),
                                end = Offset(endX, endY),
                                strokeWidth = 5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        } else {
                            drawLine(
                                color = ColorBorderGray.copy(alpha = 0.6f),
                                start = Offset(startX + 8.dp.toPx(), startY),
                                end = Offset(endX - 8.dp.toPx(), endY),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                // Vertical lines
                for (r in 0 until (GRID_DOTS_ROWS - 1)) {
                    for (c in 0 until GRID_DOTS_COLS) {
                        val isDrawn = state.board.verticalLines[r][c]
                        val startX = (colGap * c).toPx()
                        val startY = (colGap * r).toPx()
                        val endX = (colGap * c).toPx()
                        val endY = (colGap * (r + 1)).toPx()

                        if (isDrawn) {
                            val lastMoveOfThisLine = state.moveHistory.find { it.line == LineKey(r, c, true) }
                            val lineColor = if (lastMoveOfThisLine?.player == Player.PLAYER_ONE) ColorPlayerOne else if (lastMoveOfThisLine?.player == Player.PLAYER_TWO) ColorPlayerTwo else ColorPlayerOne

                            drawLine(
                                color = lineColor,
                                start = Offset(startX, startY),
                                end = Offset(endX, endY),
                                strokeWidth = 5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        } else {
                            drawLine(
                                color = ColorBorderGray.copy(alpha = 0.6f),
                                start = Offset(startX, startY + 8.dp.toPx()),
                                end = Offset(endX, endY - 8.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }

            // LAYER 3: Touch overlays & Tappable bounds
            // Horizontal line selectors
            for (r in 0 until GRID_DOTS_ROWS) {
                for (c in 0 until (GRID_DOTS_COLS - 1)) {
                    val isDrawn = state.board.horizontalLines[r][c]
                    if (!isDrawn) {
                        val selectorLeft = colGap * c + 6.dp
                        val selectorTop = colGap * r - 18.dp
                        val selectorWidth = colGap - 12.dp

                        Box(
                            modifier = Modifier
                                .offset(x = selectorLeft, y = selectorTop)
                                .size(width = selectorWidth, height = 36.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSelectLine(r, c, false)
                                }
                        )
                    }
                }
            }

            // Vertical line selectors
            for (r in 0 until (GRID_DOTS_ROWS - 1)) {
                for (c in 0 until GRID_DOTS_COLS) {
                    val isDrawn = state.board.verticalLines[r][c]
                    if (!isDrawn) {
                        val selectorLeft = colGap * c - 18.dp
                        val selectorTop = colGap * r + 6.dp
                        val selectorHeight = colGap - 12.dp

                        Box(
                            modifier = Modifier
                                .offset(x = selectorLeft, y = selectorTop)
                                .size(width = 36.dp, height = selectorHeight)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSelectLine(r, c, true)
                                }
                        )
                    }
                }
            }

            // LAYER 4: Absolute dot overlays (styled dot hubs)
            for (r in 0 until GRID_DOTS_ROWS) {
                for (c in 0 until GRID_DOTS_COLS) {
                    val dotLeft = colGap * c - 4.dp
                    val dotTop = colGap * r - 4.dp

                    Box(
                        modifier = Modifier
                            .offset(x = dotLeft, y = dotTop)
                            .size(8.dp)
                            .background(Color(0xFF938F99), CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun GameStatusAlert(state: GameUIState) {
    AnimatedContent(
        targetState = state.status,
        transitionSpec = {
            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
        },
        label = "alert"
    ) { currentStatus ->
        when (currentStatus) {
            GameStatus.PLAYING -> {
                val activePlayerName = if (state.currentPlayer == Player.PLAYER_ONE) state.playerOneName else state.playerTwoName
                val activeColor = if (state.currentPlayer == Player.PLAYER_ONE) ColorPlayerOne else ColorPlayerTwo

                Row(
                    modifier = Modifier
                        .wrapContentWidth()
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(activeColor)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (state.isBotThinking) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CPU calculations...",
                            fontSize = 12.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(Color.White, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${activePlayerName}'s Turn",
                            fontSize = 12.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
            GameStatus.FINISHED -> {
                val textValue = if (state.isDraw) "Draw Game (12 - 12)"
                else "${if (state.winner == Player.PLAYER_ONE) state.playerOneName else state.playerTwoName} wins!"
                val containerColor = if (state.isDraw) ColorMutedText
                else if (state.winner == Player.PLAYER_ONE) ColorPlayerOne
                else ColorPlayerTwo
                Row(
                    modifier = Modifier
                        .wrapContentWidth()
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(containerColor)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "🏆 $textValue",
                        fontSize = 12.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            else -> {}
        }
    }
}

@Composable
fun ActionControlPanel(
    state: GameUIState,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onBackToSetup: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Undo button
        IconButtonCustom(
            onClick = onUndo,
            icon = Icons.Default.Undo,
            label = "Undo (${state.moveHistory.size})",
            enabled = state.moveHistory.isNotEmpty() && !state.isBotThinking && state.status == GameStatus.PLAYING,
            tag = "undo_button",
            modifier = Modifier.weight(1f),
            containerColor = ColorPlayerOne,
            contentColor = Color.White
        )

        // Restart button
        IconButtonCustom(
            onClick = onRestart,
            icon = Icons.Default.Refresh,
            label = "Restart",
            enabled = state.status != GameStatus.NOT_STARTED,
            tag = "restart_button",
            modifier = Modifier.weight(1f),
            containerColor = ColorPlayerOneLight,
            contentColor = Color(0xFF21005D)
        )

        // Exit / Change players button
        IconButtonCustom(
            onClick = onBackToSetup,
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            label = "New Match",
            enabled = true,
            tag = "setup_button",
            modifier = Modifier.weight(1f),
            containerColor = ColorSurfaceSlate,
            contentColor = ColorMutedText
        )
    }
}

@Composable
fun IconButtonCustom(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    containerColor: Color = ColorSurfaceSlate,
    contentColor: Color = Color.White
) {
    Card(
        modifier = modifier
            .height(52.dp)
            .clickable(enabled = enabled) { onClick() }
            .border(1.dp, ColorBorderGray, RoundedCornerShape(16.dp))
            .testTag(tag),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            disabledContainerColor = containerColor.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) contentColor else ColorMutedText.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) contentColor else ColorMutedText.copy(alpha = 0.5f),
                maxLines = 1
            )
        }
    }
}

@Composable
fun MatchHistoryRow(match: MatchEntity) {
    val formatter = remember { SimpleDateFormat("MMM d, yyyy - HH:mm", Locale.getDefault()) }
    val dateString = formatter.format(Date(match.timestamp))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ColorBorderGray, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = ColorSurfaceSlate),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = match.gameType.uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = ColorPlayerOne,
                    fontFamily = FontFamily.SansSerif,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = dateString,
                    fontSize = 11.sp,
                    color = ColorMutedText
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                    Text(
                        text = match.playerOneName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1C1B1F),
                        maxLines = 1
                    )
                    Text(
                        text = "${match.playerOneScore} boxes",
                        fontSize = 12.sp,
                        color = ColorPlayerOne,
                        fontWeight = FontWeight.Bold
                    )
                }

                Card(
                    modifier = Modifier.wrapContentSize(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (match.winnerName == null) ColorBorderGray
                        else if (match.winnerName == match.playerOneName) ColorPlayerOne.copy(alpha = 0.15f)
                        else ColorPlayerTwo.copy(alpha = 0.15f)
                    ),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (match.winnerName == null) "DRAW" else "WINNER",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (match.winnerName == null) ColorMutedText
                        else if (match.winnerName == match.playerOneName) ColorPlayerOne
                        else ColorPlayerTwo,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = match.playerTwoName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1C1B1F),
                        maxLines = 1,
                        textAlign = TextAlign.End
                    )
                    Text(
                        text = "${match.playerTwoScore} boxes",
                        fontSize = 12.sp,
                        color = ColorPlayerTwo,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = ColorBorderGray, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Match Duration: ${formatDuration(match.durationSeconds)}",
                fontSize = 10.sp,
                color = ColorMutedText,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

val EasyInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

fun formatDuration(totalSeconds: Long): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
}
