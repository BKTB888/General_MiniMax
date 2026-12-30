import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.min
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

val WOOD = Color(0xFF8A4B2A)
val PIT = Color(0xFF55290F)
val SEEDS = listOf(Color(0xFFE8B23A), Color(0xFFF3EBDD), Color(0xFF3F9C8F), Color(0xFFE05A47))
private val OWN_WOOD = Color(0xFFA9633A)
private val GOLD = Color(0xFFFFD98A)

// Sizes in units of the board standing upright, with the player's half at the bottom.
private const val WIDTH = 3.2f
private const val LENGTH = 8f
private const val PIT_RADIUS = 0.4f

/** The board, upright in a tall space and lying with the player's half on the right in a wide one. */
@Composable
fun MancalaBoard(state: MancalaState, onMove: (Int) -> Unit, modifier: Modifier) {
    val still = LocalReducedMotion.current || state.ply == 0
    var frame by remember(state.ply) { mutableIntStateOf(if (still) state.frames.lastIndex else 0) }
    LaunchedEffect(state.ply) {
        while (frame < state.frames.lastIndex) {
            delay(state.frameMillis.toLong())
            frame++
        }
    }
    val holes = state.frames[frame]
    val sowing = frame < state.frames.lastIndex
    val previous = state.frames.getOrNull(frame - 1)
    // Only while sowing, since the holes that can be played are ringed the same way after it.
    val justFilled =
        if (sowing) previous?.let { before -> holes.indices.find { holes[it] > before[it] } } else null

    val text = rememberTextMeasurer()
    val style = LocalTextStyle.current

    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val upright = maxHeight > maxWidth
        val unit = if (upright) {
            min(maxWidth / WIDTH, maxHeight / LENGTH)
        } else {
            min(maxWidth / LENGTH, maxHeight / WIDTH)
        }
        // Turned a quarter counterclockwise when lying, which keeps the sowing direction.
        fun place(x: Float, y: Float) = if (upright) Offset(x, y) else Offset(y, WIDTH - x)
        fun box(width: Float, length: Float) =
            if (upright) Size(width, length) else Size(length, width)
        val board = box(WIDTH, LENGTH)

        Box(Modifier.size(unit * board.width, unit * board.height)) {
            Canvas(Modifier.fillMaxSize()) {
                val u = unit.toPx()
                drawRoundRect(WOOD, size = size, cornerRadius = CornerRadius(u * 0.9f))
                // Only the player's half of an inset board, so it is cut straight across the middle.
                val middle = if (upright) Offset(0f, size.height / 2) else Offset(size.width / 2, 0f)
                clipRect(left = middle.x, top = middle.y) {
                    val inset = u * 0.12f
                    drawRoundRect(
                        OWN_WOOD,
                        Offset(inset, inset),
                        Size(size.width - 2 * inset, size.height - 2 * inset),
                        CornerRadius(u * 0.8f),
                    )
                }

                for (hole in 0..13) {
                    val (x, y) = holeCenter(hole, state.seat)
                    val center = place(x, y) * u
                    val isStore = hole == 3 || hole == 10
                    if (isStore) {
                        val store = box(2.1f, 0.84f) * u
                        drawRoundRect(
                            PIT,
                            center - Offset(store.width / 2, store.height / 2),
                            store,
                            CornerRadius(u * 0.42f),
                        )
                    } else {
                        drawCircle(PIT, u * PIT_RADIUS, center)
                    }
                    drawSeeds(holes[hole], hole, center, u)
                    if (hole == justFilled || (state.playerToMove && !sowing && hole in state.moves)) {
                        if (!isStore) {
                            drawCircle(GOLD, u * PIT_RADIUS, center, style = Stroke(u * 0.05f))
                        }
                    }

                    // Counts stand in the middle of the board, and beside the seeds in a store.
                    val at = if (isStore) place(x + 0.8f, y) else place(x + if (x < 1f) 0.62f else -0.62f, y)
                    val label = text.measure(
                        holes[hole].toString(),
                        style.copy(
                            color = GOLD,
                            fontSize = (u * 0.24f).toSp(),
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    drawText(
                        label,
                        topLeft = at * u - Offset(label.size.width / 2f, label.size.height / 2f),
                    )
                }
            }
            for (hole in 0..13) {
                if (hole == 3 || hole == 10) continue
                val (x, y) = holeCenter(hole, state.seat)
                val corner = place(x, y) - Offset(PIT_RADIUS, PIT_RADIUS)
                Box(
                    Modifier
                        .offset(unit * corner.x, unit * corner.y)
                        .size(unit * PIT_RADIUS * 2)
                        .clip(CircleShape)
                        .semantics { contentDescription = "Hole with ${holes[hole]} seeds" }
                        .clickable(enabled = state.playerToMove && !sowing && hole in state.moves) {
                            onMove(hole)
                        },
                )
            }
        }
    }
}

/** Where `hole` lies on the upright board, for the player in `seat`. */
private fun holeCenter(hole: Int, seat: Int): Offset {
    // Counted from the player's first hole: down the left, through the store and up the right.
    val i = (hole + 7 * seat) % 14
    fun row(n: Int) = 1.75f + 0.9f * n
    return when (i) {
        3 -> Offset(WIDTH / 2, LENGTH - 0.66f)
        10 -> Offset(WIDTH / 2, 0.66f)
        in 0..2 -> Offset(0.62f, row(3 + i))
        in 4..9 -> Offset(WIDTH - 0.62f, row(9 - i))
        else -> Offset(0.62f, row(i - 11))
    }
}

/** `count` seeds spread evenly from the middle of a hole. */
private fun DrawScope.drawSeeds(count: Int, hole: Int, center: Offset, unit: Float) {
    val spacing = min(0.105f, 0.29f / sqrt(count.toFloat().coerceAtLeast(1f)))
    for (seed in 0 until count) {
        val angle = seed * 2.4f + hole
        val distance = if (count == 1) 0f else spacing * sqrt(seed + 0.5f)
        val at = center + Offset(cos(angle), sin(angle)) * (distance * unit)
        val radius = unit * min(0.078f, spacing * 0.85f)
        drawCircle(Color.Black.copy(alpha = 0.35f), radius, at + Offset(0f, radius * 0.3f))
        drawCircle(SEEDS[(seed + hole) % SEEDS.size], radius, at)
        drawCircle(Color.White.copy(alpha = 0.5f), radius * 0.25f, at - Offset(radius, radius) * 0.35f)
    }
}
