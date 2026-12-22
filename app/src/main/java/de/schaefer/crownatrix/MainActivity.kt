package de.schaefer.crownatrix

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import de.schaefer.crownatrix.engine.GameEvent
import de.schaefer.crownatrix.ui.GameActions
import de.schaefer.crownatrix.ui.GameScreen
import de.schaefer.crownatrix.ui.theme.CrownatrixTheme

class MainActivity : ComponentActivity() {
    private val viewModel: PuzzleViewModel by viewModels()
    private val soundPlayer by lazy { SoundPlayer(this) }

    private val actions = object : GameActions {
        override fun onTap(index: Int) = viewModel.onCellTap(index)
        override fun onLongPress(index: Int) = viewModel.onCellLongPress(index)
        override fun onSwipe(indices: List<Int>) = viewModel.onCellsSwipe(indices)
        override fun undo() = viewModel.undo()
        override fun hint() = viewModel.requestHint()
        override fun toggleMode() = viewModel.toggleQueenMode()
        override fun newGame(size: Int) = viewModel.newGame(size)
        override fun newDaily() = viewModel.newDaily()
        override fun newWeekly() = viewModel.newWeekly()
        override fun newArchive(day: Int) = viewModel.newArchive(day)
        override fun setTheme(mode: ThemeMode) = viewModel.updateSettings { copy(themeMode = mode) }
        override fun setBoardStyle(style: BoardStyle) = viewModel.updateSettings { copy(boardStyle = style) }
        override fun setHaptics(enabled: Boolean) = viewModel.updateSettings { copy(haptics = enabled) }
        override fun setAutoX(enabled: Boolean) = viewModel.updateSettings { copy(autoX = enabled) }
        override fun setStrictMode(enabled: Boolean) = viewModel.updateSettings { copy(strictMode = enabled) }
        override fun setZenMode(enabled: Boolean) = viewModel.updateSettings { copy(zenMode = enabled) }
        override fun setSound(enabled: Boolean) = viewModel.updateSettings { copy(sound = enabled) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            val state by viewModel.state.collectAsState()
            val dark = when (state.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // System bars matching the selected theme (not just the system theme).
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                    else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                    else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                )
                onDispose {}
            }

            val haptic = LocalHapticFeedback.current
            LaunchedEffect(Unit) {
                viewModel.events.collect { event ->
                    val settings = viewModel.state.value.settings
                    if (settings.haptics) {
                        haptic.performHapticFeedback(
                            when (event) {
                                GameEvent.MARK -> HapticFeedbackType.TextHandleMove
                                GameEvent.QUEEN -> HapticFeedbackType.ToggleOn
                                GameEvent.CONFLICT, GameEvent.MISTAKE, GameEvent.LOST -> HapticFeedbackType.Reject
                                GameEvent.WON -> HapticFeedbackType.Confirm
                            }
                        )
                    }
                    if (settings.sound) {
                        soundPlayer.play(
                            when (event) {
                                GameEvent.MARK -> R.raw.sfx_mark
                                GameEvent.QUEEN -> R.raw.sfx_place
                                GameEvent.CONFLICT, GameEvent.MISTAKE, GameEvent.LOST -> R.raw.sfx_error
                                GameEvent.WON -> R.raw.sfx_win
                            }
                        )
                    }
                }
            }

            CrownatrixTheme(darkTheme = dark, boardStyle = state.settings.boardStyle) {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    GameScreen(state, actions, Modifier.padding(innerPadding))
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.setPaused(false)
    }

    override fun onStop() {
        viewModel.setPaused(true)
        super.onStop()
    }

    override fun onDestroy() {
        soundPlayer.release()
        super.onDestroy()
    }
}
