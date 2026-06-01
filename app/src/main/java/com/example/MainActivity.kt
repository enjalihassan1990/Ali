package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.example.data.database.AppDatabase
import com.example.data.repository.MatchRepository
import com.example.ui.game.ColorObsidianBg
import com.example.ui.game.GameScreen
import com.example.ui.game.GameViewModel
import com.example.ui.game.GameViewModelFactory
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDatabase.getDatabase(applicationContext)
        val repository = MatchRepository(database.matchDao())

        setContent {
            MyApplicationTheme {
                val viewModel: GameViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                    factory = GameViewModelFactory(repository)
                )
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = ColorObsidianBg
                ) { innerPadding ->
                    GameScreen(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
