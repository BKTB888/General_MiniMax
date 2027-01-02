import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import resources.Res
import resources.hole
import resources.in_hand
import resources.sow_back
import resources.sow_fast
import resources.sow_kept
import resources.sow_next
import resources.sow_pause
import resources.sow_play
import resources.turn_board

val WOOD = Color(0xFF8A4B2A)
val PIT = Color(0xFF55290F)
val SEEDS = listOf(Color(0xFFE8B23A), Color(0xFFF3EBDD), Color(0xFF3F9C8F), Color(0xFFE05A47))
private val OWN_WOOD = Color(0xFFA9633A)
private val GOLD = Color(0xFFFFD98A)
val TURQUOISE = Color(0xFF5FE3D0)

// Sizes in units of the board standing upright, with the player's half at the bottom.
private const val WIDTH = 3.2f
private const val LENGTH = 8f
const val PIT_RADIUS = 0.4f

/** How fast a move is shown. */
private enum class Pace { Paused, Normal, Fast }

/** The pace every move starts at. Lasts until the page is closed, so over several games. */
private var keptPace by mutableStateOf(Pace.Paused)

/** How many quarter turns the player gave the board. Lasts as long as `keptPace`. */
private var turned by mutableIntStateOf(0)

/** How long the end of a move is shown before the next one. */
private const val REST_MILLIS = 600L

/**
 * The board and the buttons that show the last move seed by seed. Moves start paused, until the
 * player clicks another pace twice to keep it. `onSown` is called when it has been shown.
 */
@Composable
fun MancalaBoard(
    state: MancalaState,
    onMove: (Int) -> Unit,
    onSown: () -> Unit,
    modifier: Modifier,
) {
    var frame by remember(state.ply) { mutableIntStateOf(0) }
    var pace by remember(state.ply) { mutableStateOf(keptPace) }
    val sowing = frame < state.frames.lastIndex
    LaunchedEffect(state.ply, pace) {
        val millis = when (pace) {
            Pace.Paused -> return@LaunchedEffect
            Pace.Normal -> state.frameMillis.toLong()
            Pace.Fast -> 50L
        }
        while (frame < state.frames.lastIndex) {
            delay(millis)
            frame++
        }
    }
    LaunchedEffect(state.ply, sowing) {
        if (!sowing) {
            delay(REST_MILLIS)
            onSown()
        }
    }

    fun pick(next: Pace) {
        if (pace == next) keptPace = next
        pace = next
    }

    Column(
        modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Holes(state, frame, onMove, Modifier.weight(1f), turned)
        Text(stringResource(Res.string.in_hand, state.hand(frame)), fontSize = 20.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StepButton(StepIcon.Back, Res.string.sow_back, enabled = frame > 0) {
                pace = Pace.Paused
                frame--
            }
            // The paces stay enabled after the last seed, since a short move ends before a second click.
            StepButton(StepIcon.Pause, Res.string.sow_pause, current = pace == Pace.Paused) {
                pick(Pace.Paused)
            }
            StepButton(StepIcon.Next, Res.string.sow_next, sowing) {
                pace = Pace.Paused
                frame++
            }
            // Parts the buttons that step, play and turn. All of them just fit on a narrow phone.
            Spacer(Modifier.width(4.dp))
            StepButton(
                StepIcon.Play,
                Res.string.sow_play,
                current = pace == Pace.Normal,
                kept = keptPace == Pace.Normal,
            ) { pick(Pace.Normal) }
            StepButton(
                StepIcon.Fast,
                Res.string.sow_fast,
                current = pace == Pace.Fast,
                kept = keptPace == Pace.Fast,
            ) { pick(Pace.Fast) }
            Spacer(Modifier.width(4.dp))
            StepButton(StepIcon.Turn, Res.string.turn_board) { turned = (turned + 1) % 4 }
        }
    }
}

private enum class StepIcon { Back, Pause, Next, Play, Fast, Turn }

/**
 * An icon that is filled in while it is the `current` one, with a dot while it is `kept` for every
 * move. `label` is for screen readers.
 */
@Composable
private fun StepButton(
    icon: StepIcon,
    label: StringResource,
    enabled: Boolean = true,
    current: Boolean = false,
    kept: Boolean = false,
    onClick: () -> Unit,
) {
    val ink = LocalContentColor.current
    val surface = GameKind.Mancala.colors().surface
    val shape = RoundedCornerShape(12.dp)
    val description = stringResource(label)
    val keptDescription = stringResource(Res.string.sow_kept)
    Canvas(
        Modifier
            .size(44.dp)
            .alpha(if (enabled) 1f else 0.3f)
            .clip(shape)
            .background(if (current) ink else Color.Transparent)
            .border(2.dp, ink, shape)
            .semantics {
                contentDescription = description
                selected = current
                if (kept) stateDescription = keptDescription
            }
            .clickable(enabled, role = Role.Button, onClick = onClick),
    ) {
        val color = if (current) surface else ink
        drawStepIcon(icon, color)
        if (kept) drawCircle(color, size.width * 0.05f, center + Offset(0f, size.width * 0.32f))
    }
}

private fun DrawScope.drawStepIcon(icon: StepIcon, color: Color) {
    // In parts of the button's width, from its middle.
    fun at(x: Float, y: Float) = center + Offset(x, y) * size.width
    fun bar(x: Float) = drawRect(color, at(x - 0.04f, -0.17f), Size(0.08f, 0.34f) * size.width)
    fun triangle(back: Float, tip: Float) {
        val path = Path().apply {
            at(back, -0.17f).let { moveTo(it.x, it.y) }
            at(tip, 0f).let { lineTo(it.x, it.y) }
            at(back, 0.17f).let { lineTo(it.x, it.y) }
            close()
        }
        drawPath(path, color)
    }
    when (icon) {
        StepIcon.Back -> {
            bar(-0.14f)
            triangle(0.16f, -0.1f)
        }
        StepIcon.Pause -> {
            bar(-0.09f)
            bar(0.09f)
        }
        StepIcon.Next -> {
            triangle(-0.16f, 0.1f)
            bar(0.14f)
        }
        StepIcon.Play -> triangle(-0.11f, 0.17f)
        StepIcon.Fast -> {
            triangle(-0.2f, 0.01f)
            triangle(0.01f, 0.22f)
        }
        StepIcon.Turn -> {
            val radius = 0.17f
            drawArc(
                color,
                startAngle = 0f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = at(-radius, -radius),
                size = Size(2 * radius, 2 * radius) * size.width,
                style = Stroke(size.width * 0.06f),
            )
            // The arc ends at the top, going right.
            val path = Path().apply {
                at(0f, -radius - 0.11f).let { moveTo(it.x, it.y) }
                at(0.15f, -radius).let { lineTo(it.x, it.y) }
                at(0f, -radius + 0.11f).let { lineTo(it.x, it.y) }
                close()
            }
            drawPath(path, color)
        }
    }
}

/**
 * The board at `frame`, with the player's half at the bottom in a tall space and on the left in a
 * wide one. `turned` is how many quarter turns clockwise it is from there.
 */
@Composable
fun Holes(
    state: MancalaState,
    frame: Int,
    onMove: (Int) -> Unit,
    modifier: Modifier,
    turned: Int = 0,
) {
    val holes = state.frames[frame]
    val sowing = frame < state.frames.lastIndex
    val changed = if (sowing) state.changed(frame) else null

    val text = rememberTextMeasurer()
    val style = LocalTextStyle.current

    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Quarter turns clockwise from upright.
        val turns = ((if (maxHeight > maxWidth) 0 else 1) + turned) % 4
        val upright = turns % 2 == 0
        val unit = if (upright) {
            min(maxWidth / WIDTH, maxHeight / LENGTH)
        } else {
            min(maxWidth / LENGTH, maxHeight / WIDTH)
        }
        fun place(x: Float, y: Float) = when (turns) {
            0 -> Offset(x, y)
            1 -> Offset(LENGTH - y, x)
            2 -> Offset(WIDTH - x, LENGTH - y)
            else -> Offset(y, WIDTH - x)
        }
        fun box(width: Float, length: Float) =
            if (upright) Size(width, length) else Size(length, width)
        val board = box(WIDTH, LENGTH)

        Box(Modifier.size(unit * board.width, unit * board.height)) {
            Canvas(Modifier.fillMaxSize()) {
                val u = unit.toPx()
                drawRoundRect(WOOD, size = size, cornerRadius = CornerRadius(u * 0.9f))
                // Only the player's half of an inset board, so it is cut straight across the middle.
                clipRect(
                    left = if (turns == 3) size.width / 2 else 0f,
                    top = if (turns == 0) size.height / 2 else 0f,
                    right = if (turns == 1) size.width / 2 else size.width,
                    bottom = if (turns == 2) size.height / 2 else size.height,
                ) {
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
                    val store = box(2.1f, 0.84f) * u
                    if (isStore) {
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
                    val ringColor = when {
                        hole == changed -> TURQUOISE
                        state.playerToMove && !sowing && hole in state.moves -> GOLD
                        else -> null
                    }
                    if (ringColor != null) {
                        val ring = Stroke(u * 0.05f)
                        if (isStore) {
                            val corner = center - Offset(store.width / 2, store.height / 2)
                            drawRoundRect(ringColor, corner, store, CornerRadius(u * 0.42f), ring)
                        } else {
                            drawCircle(ringColor, u * PIT_RADIUS, center, style = ring)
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
                val description = stringResource(Res.string.hole, holes[hole])
                Box(
                    Modifier
                        .offset(unit * corner.x, unit * corner.y)
                        .size(unit * PIT_RADIUS * 2)
                        .clip(CircleShape)
                        .semantics { contentDescription = description }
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
fun DrawScope.drawSeeds(count: Int, hole: Int, center: Offset, unit: Float) {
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
