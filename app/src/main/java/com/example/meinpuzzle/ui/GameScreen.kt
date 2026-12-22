package com.example.meinpuzzle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.example.meinpuzzle.R
import com.example.meinpuzzle.ThemeMode
import com.example.meinpuzzle.UiState
import com.example.meinpuzzle.engine.GameState
import com.example.meinpuzzle.engine.GameStatus
import com.example.meinpuzzle.engine.Puzzle
import com.example.meinpuzzle.ui.theme.HeartRed
import com.example.meinpuzzle.ui.theme.HeartRedDark
import com.example.meinpuzzle.ui.theme.LocalBoardPalette
import com.example.meinpuzzle.ui.theme.DarkBoardPalette

interface GameActions {
    fun onTap(index: Int)
    fun onLongPress(index: Int)
    fun onSwipe(indices: List<Int>)
    fun undo()
    fun toggleMode()
    fun newGame(size: Int)
    fun setTheme(mode: ThemeMode)
    fun setHaptics(enabled: Boolean)
    fun setAutoX(enabled: Boolean)
    fun setStrictMode(enabled: Boolean)
}

@Composable
fun GameScreen(state: UiState, actions: GameActions, modifier: Modifier = Modifier) {
    var showNewGame by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp)) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight()) { BoardArea(state, actions) }
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                    TopBar(state.size) { showSettings = true }
                    Hud(state)
                    ResultCard(state)
                    BottomBar(state, actions) { showNewGame = true }
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TopBar(state.size) { showSettings = true }
                Hud(state)
                Box(Modifier.weight(1f).fillMaxWidth()) { BoardArea(state, actions) }
                ResultCard(state)
                BottomBar(state, actions) { showNewGame = true }
            }
        }
    }

    if (showNewGame) {
        NewGameDialog(
            selected = state.size,
            onSelect = { showNewGame = false; actions.newGame(it) },
            onDismiss = { showNewGame = false },
        )
    }
    if (showSettings) SettingsDialog(state, actions) { showSettings = false }
}

@Composable
private fun TopBar(size: Int, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(boardLabel(size), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onSettings) {
            GearIcon(stringResource(R.string.settings))
        }
    }
}

@Composable
private fun GearIcon(description: String) {
    val color = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(24.dp).semantics { contentDescription = description }) {
        val c = center
        val r = size.minDimension / 2
        drawCircle(color, radius = r * 0.55f, center = c, style = Stroke(r * 0.28f))
        for (k in 0 until 8) {
            val a = Math.toRadians(k * 45.0)
            val dir = Offset(Math.cos(a).toFloat(), Math.sin(a).toFloat())
            drawLine(color, c + dir * (r * 0.62f), c + dir * (r * 0.95f), r * 0.3f, StrokeCap.Butt)
        }
    }
}

@Composable
private fun BoardArea(state: UiState, actions: GameActions) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val game = state.game
        if (game == null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator()
                Text(stringResource(R.string.generating))
            }
        } else {
            BoardView(
                board = game.board,
                errorCells = game.errorCells(state.settings.strictMode),
                enabled = game.status == GameStatus.PLAYING,
                won = game.status == GameStatus.WON,
                side = min(maxWidth, maxHeight),
                onTap = actions::onTap,
                onLongPress = actions::onLongPress,
                onSwipe = actions::onSwipe,
            )
        }
    }
}

@Composable
private fun Hud(state: UiState) {
    val hearts = state.game?.hearts ?: GameState.MAX_HEARTS
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Hearts(hearts)
        Spacer(Modifier.weight(1f))
        Text(formatTime(state.seconds), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Hearts(hearts: Int) {
    val description = stringResource(R.string.hearts_description, hearts, GameState.MAX_HEARTS)
    val full = if (LocalBoardPalette.current === DarkBoardPalette) HeartRedDark else HeartRed
    Row(Modifier.semantics { contentDescription = description }) {
        repeat(GameState.MAX_HEARTS) { i ->
            Text(
                text = if (i < hearts) "♥" else "♡",
                color = if (i < hearts) full else MaterialTheme.colorScheme.outline,
                fontSize = 30.sp,
            )
        }
    }
}

@Composable
private fun ResultCard(state: UiState) {
    val (title, text, container) = when (state.game?.status) {
        GameStatus.WON -> Triple(
            stringResource(R.string.you_won),
            stringResource(R.string.you_won_time, formatTime(state.seconds)),
            MaterialTheme.colorScheme.primaryContainer,
        )
        GameStatus.LOST -> Triple(
            stringResource(R.string.game_over),
            stringResource(R.string.game_over_text),
            MaterialTheme.colorScheme.errorContainer,
        )
        else -> return
    }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = container)) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun BottomBar(state: UiState, actions: GameActions, onNewGame: () -> Unit) {
    val game = state.game
    val padding = PaddingValues(horizontal = 6.dp)
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = actions::undo,
            enabled = game?.canUndo == true,
            contentPadding = padding,
            modifier = Modifier.weight(1f),
        ) { Text(stringResource(R.string.undo), maxLines = 1) }
        FilledTonalButton(
            onClick = actions::toggleMode,
            enabled = game?.status == GameStatus.PLAYING,
            contentPadding = padding,
            modifier = Modifier.weight(1f),
        ) { Text(stringResource(if (state.queenMode) R.string.mode_queen else R.string.mode_x), maxLines = 1) }
        Button(onClick = onNewGame, contentPadding = padding, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.new_game), maxLines = 1)
        }
    }
}

@Composable
private fun NewGameDialog(selected: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_size)) },
        text = {
            Column {
                for (size in Puzzle.SIZE_RANGE) {
                    Row(
                        Modifier.fillMaxWidth().clickable { onSelect(size) }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = size == selected, onClick = { onSelect(size) })
                        Text(boardLabel(size), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun SettingsDialog(state: UiState, actions: GameActions, onDismiss: () -> Unit) {
    val settings = state.settings
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.theme), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((mode, label) in listOf(
                        ThemeMode.SYSTEM to R.string.theme_system,
                        ThemeMode.LIGHT to R.string.theme_light,
                        ThemeMode.DARK to R.string.theme_dark,
                    )) {
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { actions.setTheme(mode) },
                            label = { Text(stringResource(label), maxLines = 1) },
                        )
                    }
                }
                SwitchRow(stringResource(R.string.haptics), null, settings.haptics, actions::setHaptics)
                SwitchRow(stringResource(R.string.auto_x), stringResource(R.string.auto_x_description), settings.autoX, actions::setAutoX)
                SwitchRow(stringResource(R.string.strict_mode), stringResource(R.string.strict_mode_description), settings.strictMode, actions::setStrictMode)
                HorizontalDivider()
                Text(stringResource(R.string.how_to_play), style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.rules), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Start)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun boardLabel(size: Int): String {
    val difficulty = when (size) {
        6 -> R.string.difficulty_easy
        8 -> R.string.difficulty_medium
        10 -> R.string.difficulty_hard
        else -> null
    }
    return if (difficulty != null) stringResource(R.string.board_label_difficulty, size, stringResource(difficulty))
    else stringResource(R.string.board_label, size)
}

private fun formatTime(seconds: Int) = "%02d:%02d".format(seconds / 60, seconds % 60)
