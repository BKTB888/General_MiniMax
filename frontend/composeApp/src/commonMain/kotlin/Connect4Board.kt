import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutBounce
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import org.jetbrains.compose.resources.stringResource
import resources.Res
import resources.drop_disc

private const val COLUMNS = 7
private const val ROWS = 6

/** The disc colour of each seat. */
val DISC_COLORS = listOf(Color(0xFFE0352B), Color(0xFFFFC21A))

/** The board with a free row above it, where the disc about to be dropped is shown. */
@Composable
fun Connect4Board(state: Connect4State, onMove: (Int) -> Unit, modifier: Modifier) {
    val reducedMotion = LocalReducedMotion.current
    val fall = remember(state.ply) {
        Animatable(if (state.lastMove == null || reducedMotion) 1f else 0f)
    }
    LaunchedEffect(fall) { fall.animateTo(1f, tween(state.animationMillis, easing = EaseOutBounce)) }

    Box(modifier.aspectRatio(COLUMNS / (ROWS + 1f))) {
        Canvas(Modifier.fillMaxSize()) {
            val cell = size.width / COLUMNS
            translate(top = cell) {
                drawConnect4(state.columns, ROWS, cell, state.lastMove, fall.value, state.line)
            }
        }
        Row(Modifier.fillMaxSize()) {
            for (column in 0 until COLUMNS) {
                val playable = state.playerToMove && column in state.moves
                ColumnTarget(column, playable, state.seat, Modifier.weight(1f)) { onMove(column) }
            }
        }
    }
}

/** The clickable area of one column, showing the player's disc above it when pointed at. */
@Composable
private fun ColumnTarget(
    column: Int,
    playable: Boolean,
    seat: Int,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val description = stringResource(Res.string.drop_disc, column + 1)
    Canvas(
        modifier
            .fillMaxHeight()
            .semantics { contentDescription = description }
            .clickable(interactions, indication = null, enabled = playable, onClick = onClick),
    ) {
        if (playable && (hovered || focused)) {
            val cell = size.width
            drawDisc(seat, Offset(cell / 2, cell / 2), cell)
        }
    }
}

/**
 * The board with its top left at the origin, and `cell` the width of a column. The top disc of
 * `lastMove` is drawn `fall` of the way down from above the board. The discs of `line`, or else the
 * last one, are ringed.
 */
fun DrawScope.drawConnect4(
    columns: List<List<Int>>,
    rowCount: Int,
    cell: Float,
    lastMove: Int? = null,
    fall: Float = 1f,
    line: List<Cell> = emptyList(),
) {
    val board = Size(columns.size * cell, rowCount * cell)
    val corner = CornerRadius(cell * 0.3f)
    fun center(column: Int, row: Int) =
        Offset((column + 0.5f) * cell, (rowCount - row - 0.5f) * cell)

    drawRoundRect(Color(0xFF14307F), size = board, cornerRadius = corner)

    for ((column, discs) in columns.withIndex()) {
        for ((row, owner) in discs.withIndex()) {
            val end = center(column, row)
            val falling = column == lastMove && row == discs.lastIndex
            val y = if (falling) -cell / 2 + (end.y + cell / 2) * fall else end.y
            drawDisc(owner, Offset(end.x, y), cell)
        }
    }

    // Over the discs, so they show through the holes.
    val plate = Path().apply {
        fillType = PathFillType.EvenOdd
        addRoundRect(RoundRect(Rect(Offset.Zero, board), corner))
        for (column in columns.indices) {
            for (row in 0 until rowCount) addOval(Rect(center(column, row), cell * 0.39f))
        }
    }
    drawPath(plate, Color(0xFF2456D6))

    if (lastMove != null && fall == 1f) {
        val ringed = line.ifEmpty { listOf(Cell(columns[lastMove].lastIndex, lastMove)) }
        val width = cell * if (line.isEmpty()) 0.05f else 0.1f
        for ((row, column) in ringed) {
            drawCircle(Color.White, cell * 0.39f, center(column, row), style = Stroke(width))
        }
    }
}

fun DrawScope.drawDisc(owner: Int, center: Offset, cell: Float) {
    val color = DISC_COLORS[owner]
    drawCircle(color, cell * 0.42f, center)
    drawCircle(Color.Black.copy(alpha = 0.16f), cell * 0.27f, center, style = Stroke(cell * 0.05f))
}
