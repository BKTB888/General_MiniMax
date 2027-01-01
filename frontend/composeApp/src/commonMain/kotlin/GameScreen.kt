import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import resources.Res
import resources.connecting
import resources.draw
import resources.engine_sows
import resources.engine_turn
import resources.engine_won
import resources.leave_game
import resources.play_again
import resources.rules
import resources.you_sow
import resources.you_won
import resources.your_turn

/** One game after another with the same setup, until the player leaves. `switches` go at the top. */
@Composable
fun GameScreen(
    server: String,
    setup: GameSetup,
    switches: @Composable () -> Unit,
    onLeave: () -> Unit,
) {
    var round by remember { mutableIntStateOf(0) }
    // One connection plays one game.
    val connection = remember(server, setup, round) { ServerConnection(server, setup) }
    LaunchedEffect(connection) { connection.run() }
    val state = connection.state
    val problem = connection.problem
    var showRules by remember { mutableStateOf(false) }

    Table(setup.game) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (state != null) {
                        Status(setup.game, state, connection.sowing)
                    }
                }
                // Under each other, to leave room for the status on a phone.
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    switches()
                    if (state?.result != null && !connection.sowing || problem != null) {
                        OutlinedAction(stringResource(Res.string.play_again)) { round++ }
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (state) {
                    null -> if (problem == null) Text(stringResource(Res.string.connecting), fontSize = 22.sp)
                    is Connect4State -> Connect4Board(state, connection::play, Modifier)
                    is MancalaState -> MancalaBoard(
                        state,
                        connection::play,
                        connection::sown,
                        Modifier,
                    )
                    is FiveInRowState -> FiveInRowBoard(state, connection::play, Modifier)
                    is HiveState -> HiveBoard(state, connection::play, Modifier)
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    problem?.let { stringResource(it.message, server) }.orEmpty(),
                    Modifier.weight(1f),
                    fontSize = 15.sp,
                )
                OutlinedAction(stringResource(Res.string.rules)) { showRules = true }
                OutlinedAction(stringResource(Res.string.leave_game), onClick = onLeave)
            }
        }
        if (showRules) Rules(setup.game) { showRules = false }
    }
}

/** Whose turn it is with their piece, or how the game ended. Before that, who is `sowing`. */
@Composable
private fun Status(game: GameKind, state: GameState, sowing: Boolean) {
    val result = state.result
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Both sides sow the same seeds.
        val shown = if (result == null) state.toMove else result.winner
        if (game != GameKind.Mancala && shown != null) Piece(game, shown)
        val status = when {
            // The state is already the one after the move.
            sowing && state.toMove == state.seat -> Res.string.engine_sows
            sowing -> Res.string.you_sow
            result == null && state.playerToMove -> Res.string.your_turn
            result == null -> Res.string.engine_turn
            result.winner == null -> Res.string.draw
            result.winner == state.seat -> Res.string.you_won
            else -> Res.string.engine_won
        }
        Text(
            stringResource(status),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 34.sp),
        )
    }
}

/** The piece seat `owner` plays with. */
@Composable
private fun Piece(game: GameKind, owner: Int) {
    val paper = PaperColors(LocalDarkMode.current)
    Canvas(Modifier.size(40.dp)) {
        when (game) {
            GameKind.Connect4 -> drawDisc(owner, center, size.width)
            GameKind.FiveInRow -> drawPenMark(owner, center, size.width * 1.2f, paper.pens[owner])
            GameKind.Hive -> drawHiveTile(Bug.Queen, owner, center, size.width / 2)
            GameKind.Mancala -> {}
        }
    }
}

@Composable
fun OutlinedAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Text(
        label,
        modifier
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .border(2.dp, LocalContentColor.current, shape)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
    )
}
