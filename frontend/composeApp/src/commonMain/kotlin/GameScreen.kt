import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

/** One game after another with the same setup, until the player leaves. */
@Composable
fun GameScreen(server: String, setup: GameSetup, onLeave: () -> Unit) {
    var round by remember { mutableIntStateOf(0) }
    // One connection plays one game.
    val connection = remember(server, setup, round) { ServerConnection(server, setup) }
    LaunchedEffect(connection) { connection.run() }
    val state = connection.state

    Table(setup.game) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (state != null) {
                        Status(setup.game, state)
                    }
                }
                if (state?.result != null || connection.problem != null) {
                    OutlinedAction("Play again") { round++ }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (state) {
                    null -> if (connection.problem == null) Text("Connecting to the engine", fontSize = 22.sp)
                    is Connect4State -> Connect4Board(state, connection::play, Modifier)
                    is MancalaState -> MancalaBoard(state, connection::play, Modifier)
                    is FiveInRowState -> FiveInRowBoard(state, connection::play, Modifier)
                    is HiveState -> HiveBoard(state, connection::play, Modifier)
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(connection.problem.orEmpty(), Modifier.weight(1f), fontSize = 15.sp)
                OutlinedAction("Leave game", onClick = onLeave)
            }
        }
    }
}

/** Whose turn it is with their piece, or how the game ended. */
@Composable
private fun Status(game: GameKind, state: GameState) {
    val result = state.result
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Both sides sow the same seeds.
        val shown = if (result == null) state.toMove else result.winner
        if (game != GameKind.Mancala && shown != null) Piece(game, shown)
        Text(
            when {
                result == null && state.playerToMove -> "Your turn"
                result == null -> "Engine's turn"
                result.winner == null -> "It's a draw"
                result.winner == state.seat -> "You won"
                else -> "The engine won"
            },
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** The piece seat `owner` plays with. */
@Composable
private fun Piece(game: GameKind, owner: Int) {
    val paper = PaperColors(isSystemInDarkTheme())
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
