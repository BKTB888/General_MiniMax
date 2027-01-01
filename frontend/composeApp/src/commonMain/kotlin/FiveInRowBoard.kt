import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import resources.Res
import resources.paper

/** The colours of pen on squared paper. */
class PaperColors(dark: Boolean) {
    val line = if (dark) Color(0xFF34497A) else Color(0xFFB4CAEA)
    val mark = if (dark) Color(0xFF3D4A2B) else Color(0xFFFFEC8F)
    /** The pen of each seat. */
    val pens = if (dark) {
        listOf(Color(0xFFFF8A7D), Color(0xFF9DBBFF))
    } else {
        listOf(Color(0xFFC8281E), Color(0xFF1D3FA8))
    }
}

/**
 * Endless squared paper. Dragging moves it, pinching or the wheel zooms, and the arrow keys and
 * Enter play without a pointer.
 */
@Composable
fun FiveInRowBoard(state: FiveInRowState, onMove: (Cell) -> Unit, modifier: Modifier) {
    val paper = PaperColors(isSystemInDarkTheme())
    var size by remember { mutableStateOf(Size.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    // From the middle of the view to the middle of cell (0, 0), in pixels.
    var pan by remember { mutableStateOf(Offset.Zero) }
    // The cell under the pointer or picked with the keys.
    var cursor by remember { mutableStateOf<Cell?>(null) }

    val cellDp = 44.dp
    fun cellSize(density: Float) = cellDp.value * density * zoom

    fun cellAt(position: Offset, cell: Float): Cell {
        val at = (position - Offset(size.width / 2, size.height / 2) - pan) / cell
        return Cell(row = -at.y.roundToInt(), column = at.x.roundToInt())
    }

    val current by rememberUpdatedState(state)
    fun play(cell: Cell) {
        if (current.playerToMove && cell !in current.stones) onMove(cell)
    }

    fun zoomAt(position: Offset, factor: Float) {
        val next = (zoom * factor).coerceIn(0.4f, 2f)
        val fromMiddle = position - Offset(size.width / 2, size.height / 2)
        pan = fromMiddle - (fromMiddle - pan) * (next / zoom)
        zoom = next
    }

    val pen = remember(state.ply) { Animatable(0f) }
    val reducedMotion = LocalReducedMotion.current
    val description = stringResource(Res.string.paper, state.stones.size)
    LaunchedEffect(pen) {
        if (reducedMotion) pen.snapTo(1f) else pen.animateTo(1f, tween(280))
    }

    Canvas(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { size = it.toSize() }
            .semantics { contentDescription = description }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val from = cursor ?: state.lastMove ?: Cell(0, 0)
                when (event.key) {
                    Key.DirectionUp -> cursor = from.copy(row = from.row + 1)
                    Key.DirectionDown -> cursor = from.copy(row = from.row - 1)
                    Key.DirectionLeft -> cursor = from.copy(column = from.column - 1)
                    Key.DirectionRight -> cursor = from.copy(column = from.column + 1)
                    Key.Enter, Key.Spacebar -> play(from)
                    else -> return@onKeyEvent false
                }
                true
            }
            .focusable()
            .pointerInput(Unit) {
                detectTransformGestures { centroid, drag, factor, _ ->
                    pan += drag
                    zoomAt(centroid, factor)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { play(cellAt(it, cellSize(density))) }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val pointer = event.changes.first()
                        when (event.type) {
                            PointerEventType.Move -> cursor = cellAt(pointer.position, cellSize(density))
                            PointerEventType.Exit -> cursor = null
                            PointerEventType.Scroll ->
                                zoomAt(pointer.position, exp(-pointer.scrollDelta.y * 0.05f))
                        }
                    }
                }
            },
    ) {
        val cell = cellSize(density)
        val origin = center + pan
        fun middle(at: Cell) = origin + Offset(at.column * cell, -at.row * cell)
        fun fill(at: Cell, color: Color) =
            drawRect(color, middle(at) - Offset(cell / 2, cell / 2), Size(cell, cell))

        for (at in state.line.ifEmpty { listOfNotNull(state.lastMove) }) fill(at, paper.mark)

        fun lines(from: Float, length: Float) =
            (ceil(-from / cell - 0.5f).toInt()..floor((length - from) / cell - 0.5f).toInt())
                .map { from + (it + 0.5f) * cell }
        for (x in lines(origin.x, size.width)) {
            drawLine(paper.line, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx())
        }
        for (y in lines(origin.y, size.height)) {
            drawLine(paper.line, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx())
        }

        for ((at, owner) in state.stones) {
            val drawn = if (at == state.lastMove) pen.value else 1f
            drawPenMark(owner, middle(at), cell, paper.pens[owner], drawn)
        }

        val hovered = cursor
        if (hovered != null && state.playerToMove && hovered !in state.stones) {
            val color = paper.pens[state.seat]
            drawRoundRect(
                color,
                middle(hovered) - Offset(cell / 2, cell / 2),
                Size(cell, cell),
                CornerRadius(cell * 0.1f),
                style = Stroke(2.dp.toPx()),
            )
            drawPenMark(state.seat, middle(hovered), cell, color.copy(alpha = 0.35f))
        }
    }

    // Bring an opponent's mark into view if it was made outside.
    val density = LocalDensity.current.density
    LaunchedEffect(state.lastMove) {
        val last = state.lastMove ?: return@LaunchedEffect
        val cell = cellSize(density)
        val at = pan + Offset(last.column * cell, -last.row * cell)
        if (size != Size.Zero && (at.x !in -size.width / 2..size.width / 2 || at.y !in -size.height / 2..size.height / 2)) {
            pan -= at
        }
    }
}

/** An O for seat 0 and an X for seat 1, `drawn` of the way finished. */
fun DrawScope.drawPenMark(owner: Int, center: Offset, cell: Float, color: Color, drawn: Float = 1f) {
    val width = cell * 0.12f
    if (owner == 0) {
        val radius = cell * 0.29f
        drawArc(
            color,
            startAngle = -80f,
            sweepAngle = 360f * drawn,
            useCenter = false,
            topLeft = center - Offset(radius, radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(width, cap = StrokeCap.Round),
        )
    } else {
        val arm = cell * 0.26f
        fun stroke(from: Offset, to: Offset, part: Float) {
            if (part > 0f) {
                drawLine(color, center + from, center + from + (to - from) * part, width, StrokeCap.Round)
            }
        }
        stroke(Offset(-arm, -arm), Offset(arm, arm), (drawn * 2).coerceAtMost(1f))
        stroke(Offset(arm, -arm), Offset(-arm, arm), drawn * 2 - 1)
    }
}
