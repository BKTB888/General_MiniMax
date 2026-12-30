import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** A small picture of `game` being played. Meant for a square. */
@Composable
fun GameArt(game: GameKind, modifier: Modifier) {
    val paper = PaperColors(isSystemInDarkTheme())
    Canvas(modifier) {
        when (game) {
            GameKind.Connect4 -> connect4Art()
            GameKind.Mancala -> mancalaArt()
            GameKind.FiveInRow -> fiveInRowArt(paper)
            GameKind.Hive -> hiveArt()
        }
    }
}

private fun DrawScope.connect4Art() {
    val columns = listOf(listOf(0, 1), listOf(1, 0, 1), listOf(0, 1, 0), listOf(1))
    val cell = size.width * 0.21f
    val margin = (size.width - 4 * cell) / 2
    translate(margin, margin) { drawConnect4(columns, rowCount = 4, cell = cell) }
}

private fun DrawScope.mancalaArt() {
    val w = size.width
    drawRoundRect(WOOD, Offset(w * 0.05f, w * 0.25f), Size(w * 0.9f, w * 0.5f), CornerRadius(w * 0.14f))
    for (x in listOf(0.09f, 0.80f)) {
        drawRoundRect(PIT, Offset(w * x, w * 0.32f), Size(w * 0.11f, w * 0.36f), CornerRadius(w * 0.055f))
    }
    for ((i, count) in listOf(3, 1, 4, 2, 5, 3).withIndex()) {
        val center = Offset(w * (0.31f + 0.19f * (i % 3)), w * (0.395f + 0.21f * (i / 3)))
        drawCircle(PIT, w * 0.085f, center)
        for (seed in 0 until count) {
            val angle = 2 * PI.toFloat() * seed / count + i
            val spread = if (count == 1) 0f else w * 0.043f
            drawCircle(
                SEEDS[(seed + i) % SEEDS.size],
                w * 0.025f,
                center + Offset(cos(angle), sin(angle)) * spread,
            )
        }
    }
}

private fun DrawScope.fiveInRowArt(paper: PaperColors) {
    val cell = size.width / 6
    for (i in 0..6) {
        val at = i * cell
        drawLine(paper.line, Offset(at, 0f), Offset(at, size.height), cell * 0.05f)
        drawLine(paper.line, Offset(0f, at), Offset(size.width, at), cell * 0.05f)
    }
    val marks = listOf(
        listOf(1 to 4, 2 to 3, 3 to 2, 4 to 1, 4 to 3),
        listOf(1 to 2, 2 to 2, 3 to 3, 3 to 4),
    )
    for ((owner, cells) in marks.withIndex()) {
        for ((column, row) in cells) {
            drawPenMark(owner, Offset(column + 0.5f, row + 0.5f) * cell, cell, paper.pens[owner])
        }
    }
}

private fun DrawScope.hiveArt() {
    val radius = size.width * 0.19f
    drawHiveTile(Bug.Queen, 0, center, radius)
    val around = listOf(
        Triple(0, Bug.Ant, 1),
        Triple(2, Bug.Beetle, 1),
        Triple(3, Bug.Grasshopper, 0),
        Triple(5, Bug.Spider, 1),
    )
    for ((turn, bug, owner) in around) {
        // The neighbours of a pointy-topped hex lie every 60 degrees.
        val angle = turn * PI.toFloat() / 3
        val step = Offset(cos(angle), sin(angle)) * (radius * sqrt(3f))
        drawHiveTile(bug, owner, center + step, radius)
    }
}
