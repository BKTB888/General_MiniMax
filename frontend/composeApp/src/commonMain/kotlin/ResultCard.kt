import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.jetbrains.compose.resources.stringResource
import resources.Res
import resources.close
import resources.draw
import resources.engine_won
import resources.play_again
import resources.you_won

/** How a game of `game` ended for `seat`, over whatever is on the screen. */
@Composable
fun ResultCard(
    game: GameKind,
    result: Result,
    seat: Int,
    onPlayAgain: () -> Unit,
    onLeave: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = game.colors()
    val shape = RoundedCornerShape(20.dp)
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalContentColor provides colors.ink) {
            Box(
                Modifier
                    .padding(16.dp)
                    .widthIn(max = 480.dp)
                    .clip(shape)
                    .background(colors.surface)
                    .border(3.dp, colors.ink, shape),
            ) {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        // The top leaves room for the close button.
                        .padding(start = 32.dp, top = 56.dp, end = 32.dp, bottom = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    // Both sides sow the same seeds.
                    if (game != GameKind.Mancala) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            for (owner in result.winner?.let { listOf(it) } ?: listOf(0, 1)) {
                                Piece(game, owner, 96.dp)
                            }
                        }
                    }
                    Text(
                        stringResource(result.label(seat)),
                        fontSize = 40.sp,
                        lineHeight = 46.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedAction(stringResource(Res.string.play_again), onClick = onPlayAgain)
                        LeaveButton(onLeave)
                    }
                }
                CloseButton(Modifier.align(Alignment.TopEnd).padding(8.dp), onClose)
            }
        }
    }
}

@Composable
fun CloseButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ink = LocalContentColor.current
    val description = stringResource(Res.string.close)
    Canvas(
        modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        val arm = size.width * 0.17f
        for (slope in listOf(1f, -1f)) {
            val end = Offset(arm, arm * slope)
            drawLine(ink, center - end, center + end, 3.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** What to tell the player in `seat`. */
fun Result.label(seat: Int) = when (winner) {
    null -> Res.string.draw
    seat -> Res.string.you_won
    else -> Res.string.engine_won
}
