import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The picture that goes with rule `index` of `game`, or nothing if the words are enough. */
@Composable
fun RulePicture(game: GameKind, index: Int) {
    // Screen readers skip it, since the rule says the same.
    Box(Modifier.fillMaxWidth().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        when (game) {
            GameKind.Connect4 -> Connect4Picture(index)
            GameKind.Mancala -> MancalaPicture(index)
            GameKind.FiveInRow -> FiveInRowPicture(index)
            GameKind.Hive -> HiveRulePicture(index)
        }
    }
}

@Composable
private fun Connect4Picture(index: Int) {
    when (index) {
        0 -> Picture(4f, 5f, 40.dp) { unit ->
            translate(top = unit) { drawConnect4(listOf(listOf(0), listOf(1), listOf(0, 1), listOf()), 4, unit) }
            drawDisc(0, Offset(1.5f, 0.5f) * unit, unit)
            val free = Offset(1.5f, 3.5f) * unit
            drawCircle(Color.White, unit * 0.39f, free, style = Stroke(unit * 0.06f))
            drawArrow(listOf(Offset(1.5f, 1.15f) * unit, Offset(1.5f, 3f) * unit), Color.White, unit * 0.08f)
        }
        1 -> SideBySide {
            Connect4Line(listOf(listOf(0, 1), listOf(0, 1), listOf(0), listOf(0, 1)), { Cell(0, it) }, it)
            Connect4Line(listOf(listOf(1), listOf(0, 0, 0, 0), listOf(1), listOf(1)), { Cell(it, 1) }, it)
            Connect4Line(
                listOf(listOf(0), listOf(1, 0), listOf(1, 1, 0), listOf(1, 0, 1, 0)),
                { Cell(it, it) },
                it,
            )
        }
    }
}

/** A small board with a finished line, whose discs are at `line` of 0 to 3. */
@Composable
private fun Connect4Line(columns: List<List<Int>>, line: (Int) -> Cell, modifier: Modifier) {
    val cells = List(4, line)
    Picture(4f, 4f, 36.dp, modifier) { unit ->
        drawConnect4(columns, 4, unit, lastMove = cells.last().column, line = cells)
    }
}

@Composable
private fun FiveInRowPicture(index: Int) {
    when (index) {
        0 -> Paper(
            9, 4,
            listOf(
                listOf(Cell(1, 3), Cell(2, 4), Cell(1, 5)),
                listOf(Cell(2, 3), Cell(1, 4), Cell(3, 5)),
            ),
            endless = true,
        )
        1 -> SideBySide {
            val across = List(5) { i -> Cell(2, i) }
            Paper(5, 5, listOf(across, listOf(Cell(1, 1), Cell(3, 1), Cell(1, 3), Cell(3, 2))), across, modifier = it)
            val up = List(5) { i -> Cell(i, 2) }
            Paper(5, 5, listOf(up, listOf(Cell(1, 1), Cell(3, 1), Cell(1, 3), Cell(2, 3))), up, modifier = it)
            val diagonal = List(5) { i -> Cell(i, i) }
            Paper(5, 5, listOf(diagonal, listOf(Cell(1, 2), Cell(2, 1), Cell(3, 2), Cell(2, 3))), diagonal, modifier = it)
        }
    }
}

/** A piece of squared paper with the marks of each seat. An `endless` one has arrows to its sides. */
@Composable
private fun Paper(
    columns: Int,
    rows: Int,
    marks: List<List<Cell>>,
    line: List<Cell> = emptyList(),
    endless: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val paper = PaperColors(LocalDarkMode.current)
    val ink = LocalContentColor.current
    Picture(columns.toFloat(), rows.toFloat(), 36.dp, modifier) { unit ->
        fun middle(at: Cell) = Offset(at.column + 0.5f, rows - at.row - 0.5f) * unit
        for (at in line) drawRect(paper.mark, middle(at) - Offset(unit / 2, unit / 2), Size(unit, unit))
        for (x in 0..columns) drawLine(paper.line, Offset(x * unit, 0f), Offset(x * unit, size.height), unit * 0.05f)
        for (y in 0..rows) drawLine(paper.line, Offset(0f, y * unit), Offset(size.width, y * unit), unit * 0.05f)
        for ((owner, cells) in marks.withIndex()) {
            for (at in cells) drawPenMark(owner, middle(at), unit, paper.pens[owner])
        }
        if (endless) {
            val y = rows / 2f
            drawArrow(listOf(Offset(1.4f, y) * unit, Offset(0.3f, y) * unit), ink, unit * 0.1f)
            drawArrow(listOf(Offset(columns - 1.4f, y) * unit, Offset(columns - 0.3f, y) * unit), ink, unit * 0.1f)
        }
    }
}

@Composable
private fun HiveRulePicture(index: Int) {
    // The hive that the bugs move around.
    val row = listOf(tile(Bug.Spider, 1, 0, 0), tile(Bug.Ant, 0, 1, 0), tile(Bug.Queen, 1, 2, 0))
    val start = Hex(0, -1)
    when (index) {
        0 -> HivePicture(
            listOf(
                tile(Bug.Queen, 1, 0, 0),
                tile(Bug.Ant, 0, -1, -1),
                tile(Bug.Spider, 1, 0, -1),
                tile(Bug.Grasshopper, 0, 1, 0),
                tile(Bug.Beetle, 0, 1, 1),
                tile(Bug.Ant, 1, 0, 1),
                tile(Bug.Spider, 0, -1, 0),
            ),
            ringed = Hex(0, 0),
        )
        2 -> HivePicture(
            listOf(
                tile(Bug.Queen, 0, -1, 0),
                tile(Bug.Ant, 0, 0, 0),
                tile(Bug.Ant, 1, 1, 0),
                tile(Bug.Queen, 1, 2, 0),
            ),
            places = listOf(Hex(-2, -1), Hex(-2, 0), Hex(-1, -1), Hex(-1, 1), Hex(0, 1)),
            barred = listOf(Hex(0, -1), Hex(1, 1)),
        )
        4 -> SideBySide {
            HivePicture(row, barred = listOf(Hex(1, 0)), modifier = it)
            HivePicture(
                listOf(
                    tile(Bug.Ant, 0, 1, 0),
                    tile(Bug.Queen, 0, -1, 0),
                    tile(Bug.Spider, 1, 0, 1),
                    tile(Bug.Queen, 1, 1, 1),
                    tile(Bug.Beetle, 0, 0, -1),
                    tile(Bug.Ant, 1, -1, -1),
                ),
                barred = listOf(Hex(0, 0)),
                ringed = Hex(1, 0),
                modifier = it,
            )
        }
        5 -> HivePicture(
            row + tile(Bug.Queen, 0, 0, -1),
            places = listOf(Hex(-1, -1), Hex(1, -1)),
            arrows = listOf(listOf(start, Hex(-1, -1)), listOf(start, Hex(1, -1))),
            ringed = start,
        )
        6 -> HivePicture(
            row + tile(Bug.Spider, 0, 0, -1),
            places = listOf(Hex(3, 0), Hex(0, 1)),
            // An arrow per step, so they can be counted.
            arrows = listOf(
                listOf(start, Hex(1, -1), Hex(2, -1), Hex(3, 0)),
                listOf(start, Hex(-1, -1), Hex(-1, 0), Hex(0, 1)),
            ).flatMap { it.windowed(2) },
            ringed = start,
        )
        7 -> {
            val around = listOf(
                Hex(1, -1), Hex(2, -1), Hex(3, 0), Hex(3, 1), Hex(2, 1), Hex(1, 1), Hex(0, 1), Hex(-1, 0), Hex(-1, -1),
            )
            HivePicture(
                row + tile(Bug.Ant, 0, 0, -1),
                places = around,
                arrows = listOf(listOf(start) + around),
                ringed = start,
            )
        }
        8 -> HivePicture(
            row + tile(Bug.Grasshopper, 0, -1, 0) + tile(Bug.Queen, 0, 0, 1),
            places = listOf(Hex(3, 0), Hex(1, 2)),
            arrows = listOf(listOf(Hex(-1, 0), Hex(3, 0)), listOf(Hex(-1, 0), Hex(1, 2))),
            ringed = Hex(-1, 0),
        )
        9 -> SideBySide {
            HivePicture(
                row + tile(Bug.Beetle, 0, 0, -1),
                places = listOf(Hex(-1, -1), Hex(1, -1)),
                arrows = listOf(Hex(-1, -1), Hex(1, -1), Hex(0, 0), Hex(1, 0)).map { to -> listOf(start, to) },
                ringed = start,
                modifier = it,
            )
            HivePicture(row + tile(Bug.Beetle, 0, 0, 0, height = 1), modifier = it)
        }
    }
}

private fun tile(bug: Bug, owner: Int, column: Int, row: Int, height: Int = 0) =
    HiveTile(id = 0, bug, owner, Hex(column, row), height)

/**
 * A hive with the `places` a tile can go to and the `barred` ones it can't. Each arrow goes through
 * the middles of its hexes.
 */
@Composable
private fun HivePicture(
    tiles: List<HiveTile>,
    places: List<Hex> = emptyList(),
    barred: List<Hex> = emptyList(),
    arrows: List<List<Hex>> = emptyList(),
    ringed: Hex? = null,
    modifier: Modifier = Modifier,
) {
    val ink = LocalContentColor.current
    val middles = (tiles.map { it.at } + places + barred).map(::middle)
    // The top left of the picture, with room for a tile on top of another.
    val corner = Offset(middles.minOf { it.x } - SQRT3 / 2, middles.minOf { it.y } - 1.25f)
    val width = middles.maxOf { it.x } + SQRT3 / 2 - corner.x
    val height = middles.maxOf { it.y } + 1.15f - corner.y
    Picture(width, height, 30.dp, modifier) { unit ->
        fun at(hex: Hex) = (middle(hex) - corner) * unit
        for (hex in places) {
            drawPath(hexPath(at(hex), unit * 0.86f), ink.copy(alpha = 0.16f))
            drawPath(hexPath(at(hex), unit * 0.86f), ink, style = Stroke(unit * 0.06f))
        }
        for (tile in tiles.sortedBy { it.height }) {
            drawHiveTile(tile.bug, tile.owner, at(tile.at) - Offset(0f, 0.2f * tile.height * unit), unit)
        }
        if (ringed != null) drawPath(hexPath(at(ringed), unit * 0.88f), SELECTED, style = Stroke(unit * 0.1f))
        for (arrow in arrows) {
            val points = arrow.map(::at)
            // Starts at the edge of the tile, to leave its bug in sight.
            val first = points[1] - points[0]
            val from = points[0] + first / first.getDistance() * (unit * 0.8f)
            val all = listOf(from) + points.drop(1)
            // Dark around the edge, to stand out on tiles of both colours.
            drawArrow(all, Color(0xFF23211E), unit * 0.24f, headWidth = unit * 0.12f)
            drawArrow(all, SELECTED, unit * 0.12f)
        }
        for (hex in barred) drawCross(at(hex), unit * 0.42f)
    }
}

private fun DrawScope.drawCross(center: Offset, arm: Float) {
    for (side in listOf(Offset(arm, arm), Offset(arm, -arm))) {
        drawLine(Color.White, center - side, center + side, arm * 0.65f, StrokeCap.Round)
    }
    for (side in listOf(Offset(arm, arm), Offset(arm, -arm))) {
        drawLine(Color(0xFFE0352B), center - side, center + side, arm * 0.4f, StrokeCap.Round)
    }
}

/** An arrow through `points`. Its head is sized for a line `headWidth` thick. */
private fun DrawScope.drawArrow(points: List<Offset>, color: Color, width: Float, headWidth: Float = width) {
    for ((from, to) in points.zipWithNext()) drawLine(color, from, to, width, StrokeCap.Round)
    drawArrowHead(points.last(), points.last() - points[points.lastIndex - 1], color, width, headWidth)
}

@Composable
private fun MancalaPicture(index: Int) {
    when (index) {
        0 -> MancalaBoardPicture(MANCALA_START)
        1 -> Sowing(listOf(listOf(4, 2, 1, 3, 0), listOf(0, 3, 2, 4, 1)), listOf(0..4), store = 2)
        2 -> Sowing(
            listOf(
                listOf(2, 1, 3, 5, 2, 4, 0),
                listOf(0, 2, 4, 5, 2, 4, 0),
                listOf(0, 2, 0, 6, 3, 5, 1),
            ),
            listOf(0..2, 2..6),
        )
        3 -> SideBySide {
            Sowing(listOf(listOf(2, 3, 0), listOf(0, 4, 1)), listOf(0..2), modifier = it)
            Sowing(listOf(listOf(2, 3, 4), listOf(0, 4, 5)), listOf(0..2), store = 2, modifier = it)
        }
        // The end of a real game.
        5 -> MancalaBoardPicture(listOf(0, 0, 0, 35, 0, 0, 0, 1, 1, 2, 33, 0, 0, 0))
    }
}

/** The whole board, seen by seat 0. */
@Composable
private fun MancalaBoardPicture(holes: List<Int>) {
    val state = MancalaState(listOf(holes), moves = emptyList(), seat = 0, toMove = 1, ply = 0, result = null)
    Holes(state, 0, {}, Modifier.padding(top = 12.dp).widthIn(max = 440.dp).aspectRatio(2.5f))
}

/**
 * A row of holes before each sowing and after the last. `sowings` are the holes each one goes
 * through, starting with the one it empties. `store` is the hole drawn as a store.
 */
@Composable
private fun Sowing(
    rows: List<List<Int>>,
    sowings: List<IntRange>,
    store: Int? = null,
    modifier: Modifier = Modifier,
) {
    val ink = LocalContentColor.current
    val width = 1.2f + 0.95f * rows[0].lastIndex
    val rowStep = 1.9f
    Picture(width, 1.2f + rowStep * sowings.size, 56.dp, modifier) { unit ->
        for ((i, holes) in rows.withIndex()) {
            val middle = 0.6f + rowStep * i
            val ringed = sowings.getOrNull(i)?.first ?: sowings.last().last
            drawHoles(holes, ringed, store, middle, unit)
        }
        for ((i, holes) in sowings.withIndex()) {
            for (hole in holes.drop(1)) {
                val bottom = rowStep * (i + 1) - 0.05f
                val from = Offset(holeX(hole - 1) + 0.08f, bottom) * unit
                val to = Offset(holeX(hole) - 0.08f, bottom) * unit
                drawHop(from, to, ink, unit * 0.06f)
            }
        }
    }
}

/** The middle of a hole from the left of its row. */
private fun holeX(hole: Int) = 0.6f + 0.95f * hole

private fun DrawScope.drawHoles(holes: List<Int>, ringed: Int, store: Int?, middle: Float, unit: Float) {
    drawRoundRect(
        WOOD,
        Offset(0f, middle - 0.6f) * unit,
        Size(holeX(holes.lastIndex) + 0.6f, 1.2f) * unit,
        CornerRadius(unit * 0.35f),
    )
    for ((hole, seeds) in holes.withIndex()) {
        val center = Offset(holeX(hole), middle) * unit
        // A store is taller than the holes.
        val pit = Size(2 * PIT_RADIUS, if (hole == store) 1.06f else 2 * PIT_RADIUS) * unit
        val corner = center - Offset(pit.width / 2, pit.height / 2)
        val round = CornerRadius(pit.width / 2)
        drawRoundRect(PIT, corner, pit, round)
        drawSeeds(seeds, hole, center, unit)
        if (hole == ringed) drawRoundRect(TURQUOISE, corner, pit, round, Stroke(unit * 0.06f))
    }
}

/** An arrow that arches over from one point to another at the same height. */
private fun DrawScope.drawHop(from: Offset, to: Offset, color: Color, width: Float) {
    val top = Offset((from.x + to.x) / 2, from.y - (to.x - from.x) * 1.2f)
    val arch = Path().apply {
        moveTo(from.x, from.y)
        quadraticTo(top.x, top.y, to.x, to.y)
    }
    drawPath(arch, color, style = Stroke(width, cap = StrokeCap.Round))
    drawArrowHead(to, to - top, color, width)
}

/** The end of an arrow that points along `direction`, sized for a line `headWidth` thick. */
private fun DrawScope.drawArrowHead(
    tip: Offset,
    direction: Offset,
    color: Color,
    width: Float,
    headWidth: Float = width,
) {
    val back = direction / direction.getDistance() * (headWidth * 2.6f)
    val side = Offset(-back.y, back.x) * 0.8f
    drawLine(color, tip, tip - back + side, width, StrokeCap.Round)
    drawLine(color, tip, tip - back - side, width, StrokeCap.Round)
}

/** Pictures in a row. `content` gets the modifier that gives each its share of the width. */
@Composable
private fun SideBySide(content: @Composable (Modifier) -> Unit) {
    Row(
        Modifier.padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content(Modifier.weight(1f, fill = false)) }
}

/**
 * A drawing `width` by `height` units big. A unit is `unit` long, or less if there is no room, and
 * `draw` gets it in pixels.
 */
@Composable
private fun Picture(
    width: Float,
    height: Float,
    unit: Dp,
    modifier: Modifier = Modifier,
    draw: DrawScope.(Float) -> Unit,
) {
    Canvas(
        modifier
            .padding(top = 12.dp)
            .widthIn(max = unit * width)
            .fillMaxWidth()
            .aspectRatio(width / height),
    ) { draw(size.width / width) }
}
