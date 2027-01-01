import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sqrt
import org.jetbrains.compose.resources.stringResource
import resources.Res
import resources.engine_tile
import resources.own_tile
import resources.pass
import resources.put_here
import resources.reserve

val SQRT3 = sqrt(3f)
val SELECTED = Color(0xFFFFB800)

/** What the player picked up: a bug from the reserve or a tile of the hive. */
private sealed interface Held {
    data class Reserve(val bug: Bug) : Held
    data class Tile(val at: Hex) : Held
}

/** The hive between both reserves. Picking up a tile lights the places it can go. */
@Composable
fun HiveBoard(state: HiveState, onMove: (HiveMove) -> Unit, modifier: Modifier) {
    var held by remember(state.ply) { mutableStateOf<Held?>(null) }
    fun toggle(next: Held) {
        held = if (held == next) null else next
    }
    val movable = if (state.playerToMove) state.moves else emptyList()
    // Where the held tile can go, with the move that takes it there.
    val targets = when (val held = held) {
        is Held.Reserve ->
            movable.filterIsInstance<HiveMove.Place>().filter { it.bug == held.bug }.associateBy { it.to }
        is Held.Tile ->
            movable.filterIsInstance<HiveMove.Move>().filter { it.from == held.at }.associateBy { it.to }
        null -> emptyMap()
    }

    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Reserve(state.reserves[1 - state.seat], 1 - state.seat, 22.dp, emptySet(), null) {}
        Hive(
            state,
            targets,
            movable.filterIsInstance<HiveMove.Move>().map { it.from }.toSet(),
            (held as? Held.Tile)?.at,
            onPick = { toggle(Held.Tile(it)) },
            onMove = onMove,
            Modifier.weight(1f).fillMaxWidth(),
        )
        if (HiveMove.Pass in movable) {
            OutlinedAction(stringResource(Res.string.pass), Modifier.align(Alignment.CenterHorizontally)) {
                onMove(HiveMove.Pass)
            }
        }
        Reserve(
            state.reserves[state.seat],
            state.seat,
            30.dp,
            movable.filterIsInstance<HiveMove.Place>().map { it.bug }.toSet(),
            (held as? Held.Reserve)?.bug,
        ) { toggle(Held.Reserve(it)) }
    }
}

/** The middle of a hex, in units of a tile's radius. */
fun middle(hex: Hex) = Offset(SQRT3 * (hex.column - hex.row / 2f), 1.5f * hex.row)

@Composable
private fun Hive(
    state: HiveState,
    targets: Map<Hex, HiveMove>,
    movable: Set<Hex>,
    selected: Hex?,
    onPick: (Hex) -> Unit,
    onMove: (HiveMove) -> Unit,
    modifier: Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val ink = LocalContentColor.current
    BoxWithConstraints(modifier) {
        val middles = state.tiles.map { middle(it.at) }.ifEmpty { listOf(Offset.Zero) }
        val left = middles.minOf { it.x }
        val right = middles.maxOf { it.x }
        val top = middles.minOf { it.y }
        val bottom = middles.maxOf { it.y }

        // Room for a ring of free places around the hive.
        val radius by animateFloatAsState(
            minOf(
                maxWidth.value / (right - left + 3 * SQRT3),
                maxHeight.value / (bottom - top + 5.2f),
                52f,
            ),
            if (reducedMotion) snap() else tween(300),
        )
        val focus by animateOffsetAsState(
            Offset((left + right) / 2, (top + bottom) / 2),
            if (reducedMotion) snap() else tween(300),
        )
        fun place(at: Offset): Modifier {
            val corner = (at - focus) * radius
            return Modifier.offset(
                maxWidth / 2 + (corner.x - radius * SQRT3 / 2).dp,
                maxHeight / 2 + (corner.y - radius).dp,
            )
        }

        for (tile in state.tiles.sortedBy { it.height }) {
            key(tile.id) {
                val at by animateOffsetAsState(
                    middle(tile.at) - Offset(0f, 0.2f * tile.height),
                    if (reducedMotion) snap() else tween(400),
                )
                val onTop = state.tiles.none { it.at == tile.at && it.height > tile.height }
                val whose = if (tile.owner == state.seat) Res.string.own_tile else Res.string.engine_tile
                HexButton(
                    radius.dp,
                    stringResource(whose, stringResource(tile.bug.label).lowercase()),
                    onTop && tile.owner == state.seat && tile.at in movable,
                    { onPick(tile.at) },
                    place(at),
                ) {
                    drawHiveTile(tile.bug, tile.owner, center, radius.dp.toPx())
                    val ring = when {
                        !onTop -> null
                        tile.at == selected -> SELECTED
                        tile.at == state.lastMove -> Color(0xFFE0352B)
                        else -> null
                    }
                    if (ring != null) {
                        val stroke = Stroke(radius.dp.toPx() * 0.1f)
                        drawPath(hexPath(center, radius.dp.toPx() * 0.88f), ring, style = stroke)
                    }
                }
            }
        }

        // After the tiles, since a beetle can also go on top of one.
        val putHere = stringResource(Res.string.put_here)
        for ((hex, move) in targets) {
            val top = state.tiles.filter { it.at == hex }.maxOfOrNull { it.height }
            val at = middle(hex) - Offset(0f, 0.2f * (top ?: 0))
            HexButton(radius.dp, putHere, true, { onMove(move) }, place(at)) {
                val outline = hexPath(center, radius.dp.toPx() * 0.86f)
                if (top == null) {
                    drawPath(outline, ink.copy(alpha = 0.16f))
                    drawPath(outline, ink, style = Stroke(2.dp.toPx()))
                } else {
                    // Stands out on tiles of both colours.
                    drawPath(outline, Color.Black, style = Stroke(6.dp.toPx()))
                    drawPath(outline, Color.White, style = Stroke(3.dp.toPx()))
                }
            }
        }
    }
}

/** The bugs seat `owner` has left. The ones in `playable` can be picked up. */
@Composable
private fun Reserve(
    bugs: Map<Bug, Int>,
    owner: Int,
    radius: Dp,
    playable: Set<Bug>,
    selected: Bug?,
    onPick: (Bug) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        for (bug in Bug.entries) {
            val count = bugs[bug] ?: 0
            Column(
                Modifier.alpha(if (count == 0) 0.3f else 1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val description = stringResource(Res.string.reserve, stringResource(bug.label), count)
                HexButton(radius, description, bug in playable, { onPick(bug) }) {
                    drawHiveTile(bug, owner, center, radius.toPx())
                    if (bug == selected) {
                        val stroke = Stroke(radius.toPx() * 0.12f)
                        drawPath(hexPath(center, radius.toPx() * 0.88f), SELECTED, style = stroke)
                    }
                }
                Text("$count", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private val HexShape = GenericShape { size, _ ->
    addPath(hexPath(Offset(size.width / 2, size.height / 2), size.height / 2))
}

/** A hexagon that only reacts inside its edges. */
@Composable
private fun HexButton(
    radius: Dp,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    draw: DrawScope.() -> Unit,
) {
    Box(modifier.size(radius * SQRT3, radius * 2)) {
        Canvas(Modifier.fillMaxSize(), draw)
        Box(
            Modifier
                .fillMaxSize()
                .clip(HexShape)
                .semantics { contentDescription = description }
                .clickable(enabled = enabled, onClick = onClick),
        )
    }
}
