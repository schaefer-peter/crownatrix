package de.schaefer.crownatrix.ui

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import de.schaefer.crownatrix.Achievement
import de.schaefer.crownatrix.Achievements
import de.schaefer.crownatrix.BoardStyle
import de.schaefer.crownatrix.BuildConfig
import de.schaefer.crownatrix.DayKey
import de.schaefer.crownatrix.HintStage
import de.schaefer.crownatrix.R
import de.schaefer.crownatrix.SoundTheme
import de.schaefer.crownatrix.Stats
import de.schaefer.crownatrix.ThemeMode
import de.schaefer.crownatrix.UiState
import de.schaefer.crownatrix.earnedStars
import de.schaefer.crownatrix.engine.GameMode
import de.schaefer.crownatrix.engine.GameState
import de.schaefer.crownatrix.engine.GameStatus
import de.schaefer.crownatrix.engine.Hint
import de.schaefer.crownatrix.engine.HintAction
import de.schaefer.crownatrix.engine.HintAnalyzer
import de.schaefer.crownatrix.engine.HintPreference
import de.schaefer.crownatrix.engine.HintReason
import de.schaefer.crownatrix.engine.HintTarget
import de.schaefer.crownatrix.engine.HintUnit
import de.schaefer.crownatrix.engine.Puzzle
import de.schaefer.crownatrix.ui.theme.HeartRed
import de.schaefer.crownatrix.ui.theme.HeartRedDark
import de.schaefer.crownatrix.ui.theme.LocalBoardPalette
import de.schaefer.crownatrix.ui.theme.LogoBackground
import de.schaefer.crownatrix.ui.theme.DarkBoardPalette

interface GameActions {
    fun onTap(index: Int)
    fun onLongPress(index: Int)
    fun onSwipe(indices: List<Int>)
    fun undo()
    fun hint()
    fun toggleMode()
    fun newGame(size: Int)
    fun newDaily()
    fun newWeekly()
    fun newArchive(day: Int)
    fun setTheme(mode: ThemeMode)
    fun setBoardStyle(style: BoardStyle)
    fun setHaptics(enabled: Boolean)
    fun setAutoX(enabled: Boolean)
    fun setHintPreference(preference: HintPreference)
    fun setZenMode(enabled: Boolean)
    fun setSound(enabled: Boolean)
    fun setSoundTheme(theme: SoundTheme)
}

@Composable
fun GameScreen(state: UiState, actions: GameActions, modifier: Modifier = Modifier) {
    var showNewGame by rememberSaveable { mutableStateOf(false) }
    var showArchive by rememberSaveable { mutableStateOf(false) }
    var showStats by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp)) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ColorBar(state)
                    Box(Modifier.weight(1f).fillMaxWidth()) { BoardArea(state, actions) }
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                    TopBar(state, onStats = { showStats = true }, onSettings = { showSettings = true })
                    Hud(state, actions)
                    HintBanner(state, actions::hint)
                    ResultCard(state)
                    BottomBar(state, actions) { showNewGame = true }
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TopBar(state, onStats = { showStats = true }, onSettings = { showSettings = true })
                Hud(state, actions)
                HintBanner(state, actions::hint)
                ColorBar(state)
                Box(Modifier.weight(1f).fillMaxWidth()) { BoardArea(state, actions) }
                ResultCard(state)
                BottomBar(state, actions) { showNewGame = true }
            }
        }
    }

    if (showNewGame) {
        NewGameDialog(
            selected = state.size,
            dailySolvedToday = DayKey.today() in state.stats.solvedDays,
            weeklySolved = state.stats.lastWeeklyWeek == DayKey.week(),
            onSelect = { showNewGame = false; actions.newGame(it) },
            onDaily = { showNewGame = false; actions.newDaily() },
            onWeekly = { showNewGame = false; actions.newWeekly() },
            onArchive = { showNewGame = false; showArchive = true },
            onDismiss = { showNewGame = false },
        )
    }
    if (showArchive) {
        ArchiveDialog(
            stats = state.stats,
            onSelect = { day -> showArchive = false; actions.newArchive(day) },
            onDismiss = { showArchive = false },
        )
    }
    if (showStats) StatsDialog(state.stats) { showStats = false }
    if (showSettings) SettingsDialog(state, actions) { showSettings = false }
}

@Composable
private fun TopBar(state: UiState, onStats: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AppLogo(Modifier.size(40.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            val special = state.settings.zenMode || state.mode != GameMode.RANDOM
            val label = when {
                state.settings.zenMode -> stringResource(R.string.zen_mode)
                state.mode == GameMode.DAILY -> stringResource(R.string.daily_game)
                state.mode == GameMode.WEEKLY -> stringResource(R.string.weekly_game)
                state.mode == GameMode.ARCHIVE -> stringResource(R.string.archive)
                else -> boardLabel(state.size)
            }
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = if (special) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.stats.currentStreak > 0) {
            Text("🔥 ${state.stats.currentStreak}", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(4.dp))
        }
        IconButton(onClick = onStats) { StatsIcon(stringResource(R.string.stats)) }
        IconButton(onClick = onSettings) { GearIcon(stringResource(R.string.settings)) }
    }
}

@Composable
private fun StatsIcon(description: String) {
    val color = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(24.dp).semantics { contentDescription = description }) {
        val barWidth = size.width * 0.18f
        val gap = size.width * 0.12f
        val left = size.width * 0.16f
        val baseline = size.height * 0.82f
        listOf(0.45f, 0.72f, 1f).forEachIndexed { i, fraction ->
            val barHeight = size.height * 0.6f * fraction
            drawRoundRect(
                color = color,
                topLeft = Offset(left + i * (barWidth + gap), baseline - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

/** The app logo: the launcher-icon artwork on its dark tile. */
@Composable
private fun AppLogo(modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(11.dp)).background(LogoBackground),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.fillMaxSize().scale(1.3f),
        )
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
                errorCells = game.errorCells(),
                enabled = game.status == GameStatus.PLAYING,
                won = game.status == GameStatus.WON,
                side = min(maxWidth, maxHeight),
                hint = boardHint(state),
                onTap = actions::onTap,
                onLongPress = actions::onLongPress,
                onSwipe = actions::onSwipe,
            )
        }
    }
}

@Composable
private fun Hud(state: UiState, actions: GameActions) {
    val hearts = state.game?.hearts ?: GameState.MAX_HEARTS
    val playing = state.game?.status == GameStatus.PLAYING
    val freeHintAvailable = remember(state.game, state.settings.hintPreference) {
        state.game?.let { HintAnalyzer.nextHint(it, state.settings.hintPreference)?.isFree } == true
    }
    val hintAvailable = state.stats.tokens > 0 || freeHintAvailable
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Hearts(hearts)
        Spacer(Modifier.weight(1f))
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                ) { Text(state.stats.tokens.toString()) }
            },
        ) {
            FilledTonalButton(
                onClick = actions::hint,
                enabled = playing && hintAvailable,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) { Text(stringResource(R.string.hint_button), maxLines = 1) }
        }
        if (!state.settings.zenMode) {
            Spacer(Modifier.width(10.dp))
            Text(formatTime(state.seconds), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HintBanner(state: UiState, onHint: () -> Unit) {
    val hint = state.hint ?: return
    val text = when (state.hintStage) {
        HintStage.HIGHLIGHT -> hintPrompt(hint)
        HintStage.DETAIL -> hintExplanation(hint, state.size)
        HintStage.NONE -> return
    }
    val palette = LocalBoardPalette.current
    val hasLegend = hint.highlight.isNotEmpty() && hint.affected.isNotEmpty()
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onHint),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Text("💡", fontSize = 18.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            hintPatternTitle(hint.reason),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        if (hint.isFree) {
                            Text(
                                stringResource(R.string.hint_free_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            if (hasLegend) {
                Row(
                    Modifier.padding(start = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HintLegendSwatch(palette.hint, dashed = false, label = stringResource(R.string.hint_legend_cause))
                    HintLegendSwatch(palette.hintAffected, dashed = true, label = stringResource(R.string.hint_legend_effect))
                }
            }
        }
    }
}

@Composable
private fun HintLegendSwatch(color: Color, dashed: Boolean, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 18.dp, height = 12.dp)) {
            val stroke = 2.dp.toPx()
            if (dashed) {
                val dash = size.width * 0.22f
                val gap = size.width * 0.16f
                var x = 0f
                while (x < size.width) {
                    drawLine(color, Offset(x, size.height / 2), Offset(minOf(x + dash, size.width), size.height / 2), stroke, StrokeCap.Round)
                    x += dash + gap
                }
            } else {
                drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), stroke, StrokeCap.Round)
            }
        }
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

/**
 * A strip of every region color, numbered to match the region numbers in hint texts.
 * Crowned regions are solid with a check, open regions are faded, and regions referenced by
 * the active hint get a border in the cause or affected colour.
 */
@Composable
private fun ColorBar(state: UiState) {
    val game = state.game ?: return
    val puzzle = game.board.puzzle
    val palette = LocalBoardPalette.current
    val surface = MaterialTheme.colorScheme.surface
    val crowned = game.board.queens.map { puzzle.regionAt(it) }.toSet()
    val hint = boardHint(state)
    val causeRegions = hint?.regions.orEmpty()
    val affectedRegions = hint?.affectedRegions.orEmpty()
    val description = stringResource(R.string.color_bar_description, crowned.size, puzzle.size)
    Row(
        Modifier.fillMaxWidth().semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (region in 0 until puzzle.size) {
            val done = region in crowned
            val cause = region in causeRegions
            val affected = region in affectedRegions
            val color = palette.regions[region % palette.regions.size]
            val alpha = if (done) 1f else 0.4f
            val textColor = contrastOn(color.copy(alpha = alpha).compositeOver(surface))
            val shape = RoundedCornerShape(6.dp)
            val borderColor = when {
                cause -> palette.hint
                affected -> palette.hintAffected
                else -> palette.line.copy(alpha = 0.35f)
            }
            val borderWidth = if (cause || affected) 2.dp else 1.dp
            Box(
                Modifier
                    .weight(1f)
                    .height(28.dp)
                    .clip(shape)
                    .background(color.copy(alpha = alpha))
                    .border(borderWidth, borderColor, shape),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        (region + 1).toString(),
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 12.sp,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (done) {
                        Text(
                            "✓",
                            color = textColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 9.sp,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

/** Dark or light text, whichever contrasts better on [background]. */
private fun contrastOn(background: Color): Color =
    if (background.luminance() > 0.35f) Color(0xFF1B1C18) else Color.White

@Composable
private fun Hearts(hearts: Int) {
    val description = stringResource(R.string.hearts_description, hearts, GameState.MAX_HEARTS)
    val full = if (LocalBoardPalette.current === DarkBoardPalette) HeartRedDark else HeartRed
    Row(
        Modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(GameState.MAX_HEARTS) { i ->
            Icon(
                painter = painterResource(if (i < hearts) R.drawable.ic_heart else R.drawable.ic_heart_outline),
                contentDescription = null,
                tint = if (i < hearts) full else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun ResultCard(state: UiState) {
    val game = state.game ?: return
    val context = LocalContext.current
    val status = game.status
    val finished = status == GameStatus.WON || status == GameStatus.LOST
    AnimatedVisibility(
        visible = finished,
        enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 4 },
    ) {
        val (title, text, container) = when (status) {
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
            else -> Triple("", "", MaterialTheme.colorScheme.surface)
        }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = container)) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(text, style = MaterialTheme.typography.bodyMedium)
                if (status == GameStatus.WON) {
                    val stars = earnedStars(state.hintsUsed == 0, game.hearts == GameState.MAX_HEARTS)
                    Text(starString(stars), fontSize = 24.sp, color = MaterialTheme.colorScheme.primary)
                    Text(
                        stringResource(R.string.xp_gained, stars * Stats.XP_PER_STAR),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (state.hintsUsed == 0) stringResource(R.string.solved_without_hints)
                        else stringResource(R.string.hints_used, state.hintsUsed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    for (achievement in state.newAchievements) {
                        Text(
                            "🏆 " + achievementTitle(achievement),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val shareLabel = stringResource(R.string.share)
                    val shareText = shareResult(state, game)
                    TextButton(onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, shareLabel))
                    }) {
                        Text(shareLabel)
                    }
                }
            }
        }
    }
}

private fun starString(stars: Int) = "★".repeat(stars) + "☆".repeat(3 - stars)

/** A spoiler-free result summary for the system share sheet (no board, no solution). */
@Composable
private fun shareResult(state: UiState, game: GameState): String {
    val stars = earnedStars(state.hintsUsed == 0, game.hearts == GameState.MAX_HEARTS)
    val starLine = starString(stars)
    val hearts = "❤".repeat(game.hearts) + "🖤".repeat(GameState.MAX_HEARTS - game.hearts)
    val mode = when (state.mode) {
        GameMode.DAILY -> stringResource(R.string.daily_game)
        GameMode.WEEKLY -> stringResource(R.string.weekly_game)
        GameMode.ARCHIVE -> stringResource(R.string.archive)
        GameMode.RANDOM -> boardLabel(state.size)
    }
    return buildString {
        appendLine(stringResource(R.string.share_title, stringResource(R.string.app_name), mode))
        appendLine("$starLine · ${formatTime(state.seconds)} · $hearts")
        if (state.stats.currentStreak > 0) appendLine(stringResource(R.string.share_streak, state.stats.currentStreak))
    }.trim()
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
private fun NewGameDialog(
    selected: Int,
    dailySolvedToday: Boolean,
    weeklySolved: Boolean,
    onSelect: (Int) -> Unit,
    onDaily: () -> Unit,
    onWeekly: () -> Unit,
    onArchive: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_size)) },
        text = {
            Column {
                MenuRow(
                    emoji = "🔥",
                    title = stringResource(R.string.daily_game),
                    subtitle = if (dailySolvedToday) stringResource(R.string.daily_solved_today) else stringResource(R.string.daily_not_solved),
                    onClick = onDaily,
                )
                MenuRow(
                    emoji = "🗓️",
                    title = stringResource(R.string.weekly_game),
                    subtitle = if (weeklySolved) stringResource(R.string.weekly_solved) else stringResource(R.string.weekly_not_solved),
                    onClick = onWeekly,
                )
                MenuRow(
                    emoji = "📜",
                    title = stringResource(R.string.archive),
                    subtitle = null,
                    onClick = onArchive,
                )
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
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
private fun MenuRow(emoji: String, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(emoji, fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ArchiveDialog(stats: Stats, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.archive)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (day in DayKey.recent(14)) {
                    val solved = day in stats.solvedDays
                    Row(
                        Modifier.fillMaxWidth().clickable { onSelect(day) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (solved) "✓" else "·", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(12.dp))
                        Text(DayKey.label(day), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun StatsDialog(stats: Stats, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.stats)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.level, stats.level), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(12.dp))
                    LinearProgressIndicator(progress = { stats.levelProgress }, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "${stats.xp % Stats.XP_PER_LEVEL}/${Stats.XP_PER_LEVEL}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(stringResource(R.string.streak_title), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🔥", fontSize = 22.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.streak_value, stats.currentStreak, stats.bestStreak),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("⭐", fontSize = 18.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.stats_stars, stats.totalStars), style = MaterialTheme.typography.bodyMedium)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("💡", fontSize = 18.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.stats_tokens, stats.tokens), style = MaterialTheme.typography.bodyMedium)
                }
                StreakHeatmap(stats.solvedDays)
                HorizontalDivider()
                val ranking = Puzzle.SIZE_RANGE
                    .mapNotNull { size -> stats.size(size).bestSeconds?.let { size to it } }
                    .sortedBy { it.second }
                    .mapIndexed { index, pair -> pair.first to index }
                    .toMap()
                for (size in Puzzle.SIZE_RANGE) {
                    val s = stats.size(size)
                    val best = s.bestSeconds
                    val bestText = if (best != null) stringResource(R.string.stats_best, formatTime(best)) else stringResource(R.string.stats_none)
                    val medal = when (ranking[size]) { 0 -> "🥇"; 1 -> "🥈"; 2 -> "🥉"; else -> null }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(boardLabel(size), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            (if (medal != null) "$medal " else "") + bestText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.stats_solved, s.solved),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider()
                Text(
                    stringResource(R.string.stats_total, stats.totalSolved, stats.totalLost),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider()
                Text(stringResource(R.string.achievements), style = MaterialTheme.typography.labelLarge)
                val unlocked = Achievements.unlocked(stats)
                for (achievement in Achievement.entries) {
                    val done = achievement in unlocked
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (done) "🏆" else "🔒", fontSize = 16.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                achievementTitle(achievement),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                achievementDescription(achievement),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun achievementTitle(achievement: Achievement): String = when (achievement) {
    Achievement.FIRST_WIN -> stringResource(R.string.achievement_first_win_title)
    Achievement.DAILY_FIRST -> stringResource(R.string.achievement_daily_first_title)
    Achievement.NO_HINT_6 -> stringResource(R.string.achievement_no_hint_6_title)
    Achievement.NO_HINT_8 -> stringResource(R.string.achievement_no_hint_8_title)
    Achievement.NO_HINT_10 -> stringResource(R.string.achievement_no_hint_10_title)
    Achievement.PERFECT -> stringResource(R.string.achievement_perfect_title)
    Achievement.STREAK_7 -> stringResource(R.string.achievement_streak_7_title)
    Achievement.STREAK_30 -> stringResource(R.string.achievement_streak_30_title)
    Achievement.SOLVED_25 -> stringResource(R.string.achievement_solved_25_title)
}

@Composable
private fun achievementDescription(achievement: Achievement): String = when (achievement) {
    Achievement.FIRST_WIN -> stringResource(R.string.achievement_first_win_desc)
    Achievement.DAILY_FIRST -> stringResource(R.string.achievement_daily_first_desc)
    Achievement.NO_HINT_6 -> stringResource(R.string.achievement_no_hint_6_desc)
    Achievement.NO_HINT_8 -> stringResource(R.string.achievement_no_hint_8_desc)
    Achievement.NO_HINT_10 -> stringResource(R.string.achievement_no_hint_10_desc)
    Achievement.PERFECT -> stringResource(R.string.achievement_perfect_desc)
    Achievement.STREAK_7 -> stringResource(R.string.achievement_streak_7_desc)
    Achievement.STREAK_30 -> stringResource(R.string.achievement_streak_30_desc)
    Achievement.SOLVED_25 -> stringResource(R.string.achievement_solved_25_desc)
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
                Text(stringResource(R.string.board_style), style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (style in BoardStyle.entries) {
                        val unlocked = state.stats.isUnlocked(style)
                        FilterChip(
                            selected = settings.boardStyle == style,
                            onClick = { if (unlocked) actions.setBoardStyle(style) },
                            enabled = unlocked,
                            label = {
                                Text((if (unlocked) "" else "🔒 ") + styleLabel(style), maxLines = 1)
                            },
                        )
                    }
                }
                SwitchRow(stringResource(R.string.haptics), null, settings.haptics, actions::setHaptics)
                SwitchRow(stringResource(R.string.sound), null, settings.sound, actions::setSound)
                if (settings.sound) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (theme in SoundTheme.entries) {
                            FilterChip(
                                selected = settings.soundTheme == theme,
                                onClick = { actions.setSoundTheme(theme) },
                                label = { Text(soundThemeLabel(theme), maxLines = 1) },
                            )
                        }
                    }
                }
                SwitchRow(stringResource(R.string.auto_x), stringResource(R.string.auto_x_description), settings.autoX, actions::setAutoX)
                Text(stringResource(R.string.hint_preference), style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (preference in HintPreference.entries) {
                        FilterChip(
                            selected = settings.hintPreference == preference,
                            onClick = { actions.setHintPreference(preference) },
                            label = { Text(hintPreferenceLabel(preference), maxLines = 1) },
                        )
                    }
                }
                SwitchRow(stringResource(R.string.zen_mode), stringResource(R.string.zen_mode_description), settings.zenMode, actions::setZenMode)
                HorizontalDivider()
                Text(stringResource(R.string.how_to_play), style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.rules), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Start)
                HorizontalDivider()
                Text(stringResource(R.string.about), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppLogo(Modifier.size(40.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    stringResource(R.string.version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

/** A 12-week calendar heatmap of the days on which the daily puzzle was solved. */
@Composable
private fun StreakHeatmap(solvedDays: Set<Int>, weeks: Int = 12) {
    val today = DayKey.today()
    val todayWeekday = DayKey.weekday(today)
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (week in weeks - 1 downTo 0) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                for (weekday in 0 until 7) {
                    val offset = week * 7 + (todayWeekday - weekday)
                    val future = offset < 0
                    val done = !future && DayKey.minusDays(today, offset) in solvedDays
                    Box(
                        Modifier
                            .size(11.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                when {
                                    future -> Color.Transparent
                                    done -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun styleLabel(style: BoardStyle): String = when (style) {
    BoardStyle.CLASSIC -> stringResource(R.string.style_classic)
    BoardStyle.MONO -> stringResource(R.string.style_mono)
    BoardStyle.PASTEL -> stringResource(R.string.style_pastel)
    BoardStyle.VIVID -> stringResource(R.string.style_vivid)
}

@Composable
private fun soundThemeLabel(theme: SoundTheme): String = when (theme) {
    SoundTheme.SOFT -> stringResource(R.string.sound_soft)
    SoundTheme.BRIGHT -> stringResource(R.string.sound_bright)
    SoundTheme.MINIMAL -> stringResource(R.string.sound_minimal)
}

private fun formatTime(seconds: Int) = "%02d:%02d".format(seconds / 60, seconds % 60)

/** Stage-one banner text: which unit(s) to look at. */
@Composable
private fun hintPrompt(hint: Hint): String {
    when (hint.reason) {
        HintReason.INCONSISTENT -> return stringResource(R.string.hint_prompt_warning)
        HintReason.WRONG_CROWN -> return stringResource(R.string.hint_prompt_wrong_crown)
        HintReason.WRONG_MARK -> return stringResource(R.string.hint_prompt_wrong_mark)
        else -> Unit
    }
    val kinds = hint.highlight.map { it.kind }.distinct()
    val plural = hint.highlight.size > 1
    return when {
        kinds == listOf(HintTarget.REGION) ->
            stringResource(if (plural) R.string.hint_prompt_regions else R.string.hint_prompt_region)
        kinds == listOf(HintTarget.ROW) ->
            stringResource(if (plural) R.string.hint_prompt_rows else R.string.hint_prompt_row)
        kinds == listOf(HintTarget.COLUMN) ->
            stringResource(if (plural) R.string.hint_prompt_columns else R.string.hint_prompt_column)
        else -> stringResource(R.string.hint_prompt_generic)
    }
}

/** Stage-two explanation: the reason (with the involved units and cells) plus the concrete action. */
@Composable
private fun hintExplanation(hint: Hint, size: Int): String {
    val reason = when (hint.reason) {
        HintReason.SINGLE_CANDIDATE -> stringResource(
            R.string.hint_single,
            unitList(hint.highlight),
            cellLabel(hint.targetCells.first(), size),
        )
        HintReason.REGION_TO_LINE_ELIMINATION, HintReason.LINE_TO_REGION_ELIMINATION,
        HintReason.PAIR_REGIONS_TO_LINES_ELIMINATION, HintReason.PAIR_LINES_TO_REGIONS_ELIMINATION,
        HintReason.PAIR_LINES_TO_LINES_ELIMINATION,
        HintReason.TRIPLE_REGIONS_TO_LINES_ELIMINATION, HintReason.TRIPLE_LINES_TO_REGIONS_ELIMINATION,
        HintReason.TRIPLE_LINES_TO_LINES_ELIMINATION -> stringResource(
            R.string.hint_elim,
            unitList(hint.highlight),
            unitList(hint.affected),
            cellList(hint.targetCells, size),
        )
        HintReason.SOLUTION_FALLBACK -> stringResource(
            R.string.hint_fallback,
            cellLabel(hint.targetCells.first(), size),
        )
        HintReason.INCONSISTENT -> stringResource(
            R.string.hint_inconsistent,
            unitList(hint.highlight),
        )
        HintReason.WRONG_CROWN -> stringResource(
            if (hint.targetCells.size == 1) R.string.hint_wrong_crown else R.string.hint_wrong_crowns,
            cellList(hint.targetCells, size),
        )
        HintReason.WRONG_MARK -> stringResource(
            if (hint.targetCells.size == 1) R.string.hint_wrong_mark else R.string.hint_wrong_marks,
            cellList(hint.targetCells, size),
        )
        HintReason.BLOCKING_ELIMINATION -> stringResource(
            R.string.hint_blocking,
            cellLabel(hint.targetCells.first(), size),
            unitList(hint.highlight),
        )
        HintReason.CONTRADICTION_ELIMINATION ->
            if (hint.highlight.isEmpty()) {
                stringResource(R.string.hint_contradiction, cellLabel(hint.targetCells.first(), size))
            } else {
                stringResource(
                    R.string.hint_contradiction_unit,
                    cellLabel(hint.targetCells.first(), size),
                    unitList(hint.highlight),
                )
            }
    }
    val action = when (hint.action) {
        HintAction.PLACE_CROWN -> stringResource(R.string.hint_action_place)
        HintAction.MARK_X -> stringResource(R.string.hint_action_mark)
        HintAction.WARN -> stringResource(R.string.hint_action_check)
        HintAction.REMOVE_CROWN -> stringResource(
            if (hint.targetCells.size == 1) R.string.hint_action_remove_crown else R.string.hint_action_remove_crowns,
        )
        HintAction.REMOVE_X -> stringResource(
            if (hint.targetCells.size == 1) R.string.hint_action_remove_mark else R.string.hint_action_remove_marks,
        )
    }
    return "$reason $action"
}

@Composable
private fun hintPatternTitle(reason: HintReason): String = stringResource(
    when (reason) {
        HintReason.SINGLE_CANDIDATE -> R.string.hint_pattern_single
        HintReason.REGION_TO_LINE_ELIMINATION -> R.string.hint_pattern_region_line
        HintReason.LINE_TO_REGION_ELIMINATION -> R.string.hint_pattern_line_region
        HintReason.PAIR_REGIONS_TO_LINES_ELIMINATION,
        HintReason.PAIR_LINES_TO_REGIONS_ELIMINATION,
        HintReason.PAIR_LINES_TO_LINES_ELIMINATION -> R.string.hint_pattern_pair
        HintReason.TRIPLE_REGIONS_TO_LINES_ELIMINATION,
        HintReason.TRIPLE_LINES_TO_REGIONS_ELIMINATION,
        HintReason.TRIPLE_LINES_TO_LINES_ELIMINATION -> R.string.hint_pattern_triple
        HintReason.BLOCKING_ELIMINATION -> R.string.hint_pattern_blocking
        HintReason.CONTRADICTION_ELIMINATION -> R.string.hint_pattern_contradiction
        HintReason.WRONG_CROWN, HintReason.WRONG_MARK, HintReason.INCONSISTENT -> R.string.hint_pattern_correction
        HintReason.SOLUTION_FALLBACK -> R.string.hint_pattern_fallback
    }
)

@Composable
private fun hintPreferenceLabel(preference: HintPreference): String = stringResource(
    when (preference) {
        HintPreference.BALANCED -> R.string.hint_pref_balanced
        HintPreference.CROWNS_FIRST -> R.string.hint_pref_crowns
        HintPreference.MARKS_FIRST -> R.string.hint_pref_marks
    }
)

@Composable
private fun unitLabel(unit: HintUnit): String = when (unit.kind) {
    HintTarget.REGION -> stringResource(R.string.unit_region, unit.index + 1)
    HintTarget.ROW -> stringResource(R.string.unit_row, unit.index + 1)
    HintTarget.COLUMN -> stringResource(R.string.unit_column, unit.index + 1)
}

@Composable
private fun unitList(units: List<HintUnit>): String = joinUnits(units.map { unitLabel(it) })

@Composable
private fun cellLabel(cell: Int, size: Int): String =
    stringResource(R.string.cell_label, cell / size + 1, cell % size + 1)

@Composable
private fun cellList(cells: List<Int>, size: Int): String = cells.map { cellLabel(it, size) }.joinToString(", ")

@Composable
private fun joinUnits(parts: List<String>): String = when (parts.size) {
    0 -> ""
    1 -> parts[0]
    2 -> stringResource(R.string.list_last, parts[0], parts[1])
    else -> stringResource(R.string.list_last, parts.dropLast(1).joinToString(", "), parts.last())
}

/** Maps the engine hint onto the board highlight for the current stage. */
private fun boardHint(state: UiState): BoardHint? {
    val hint = state.hint ?: return null
    if (state.hintStage == HintStage.NONE) return null
    val showCells = state.hintStage == HintStage.DETAIL ||
        hint.reason == HintReason.WRONG_CROWN || hint.reason == HintReason.WRONG_MARK
    val cells = if (showCells) hint.targetCells.toSet() else emptySet()
    return BoardHint(
        regions = hint.highlight.filter { it.kind == HintTarget.REGION }.map { it.index }.toSet(),
        rows = hint.highlight.filter { it.kind == HintTarget.ROW }.map { it.index }.toSet(),
        columns = hint.highlight.filter { it.kind == HintTarget.COLUMN }.map { it.index }.toSet(),
        affectedRegions = hint.affected.filter { it.kind == HintTarget.REGION }.map { it.index }.toSet(),
        affectedRows = hint.affected.filter { it.kind == HintTarget.ROW }.map { it.index }.toSet(),
        affectedColumns = hint.affected.filter { it.kind == HintTarget.COLUMN }.map { it.index }.toSet(),
        cells = cells,
    )
}
