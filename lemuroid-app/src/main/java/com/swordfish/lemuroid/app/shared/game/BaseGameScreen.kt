package com.swordfish.lemuroid.app.shared.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.app.shared.game.viewmodel.GameViewModelRetroGameView

@Composable
fun BaseGameScreen(
    viewModel: BaseGameScreenViewModel,
    gameScreen: @Composable (BaseGameScreenViewModel) -> Unit,
) {
    val gameState =
        viewModel.getGameState()
            .collectAsState(GameViewModelRetroGameView.GameState.Uninitialized)
            .value

    val isGameReady =
        gameState is GameViewModelRetroGameView.GameState.Loaded ||
            gameState is GameViewModelRetroGameView.GameState.Ready

    if (isGameReady) {
        gameScreen(viewModel)
    } else {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.wrapContentSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Pixel: pixel squares and the pixel font (owner, 2026-12-23).
                val pixel = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelStyle()
                if (pixel) com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelLoading() else CircularProgressIndicator()

                val message = if (gameState is GameViewModelRetroGameView.GameState.Loading) gameState.message else null
                // Keep the last message while it fades out: reading it with !! during the fade could crash.
                var lastMessage by remember { mutableStateOf("") }
                if (message != null) lastMessage = message
                AnimatedVisibility(message != null) {
                    if (pixel) {
                        Text(
                            text = lastMessage,
                            color = androidx.compose.ui.graphics.Color(0xFFF5F5F0),
                            fontFamily = com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFont,
                            fontSize = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp),
                        )
                    } else {
                        Text(text = lastMessage, color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }
    }
}
