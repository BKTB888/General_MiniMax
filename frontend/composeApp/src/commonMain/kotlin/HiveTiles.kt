import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val IVORY = Color(0xFFF6EFD9)
private val BLACK = Color(0xFF23211E)

/** A tile of seat `owner`, `radius` from its middle to its corners. */
fun DrawScope.drawHiveTile(bug: Bug, owner: Int, center: Offset, radius: Float) {
    // A little short of the radius, to leave a gap between tiles.
    val size = radius * 0.94f
    val edge = if (owner == 0) Color(0xFFB9AE8C) else Color(0xFF0B0A09)
    drawPath(hexPath(center + Offset(0f, radius * 0.11f), size), edge)
    drawPath(hexPath(center, size), if (owner == 0) IVORY else BLACK)
    drawBug(bug, center, radius, onBlack = owner == 1)
}

fun hexPath(center: Offset, radius: Float) = Path().apply {
    for (i in 0 until 6) {
        val angle = PI.toFloat() * (i / 3f + 1 / 6f)
        val corner = center + Offset(cos(angle), sin(angle)) * radius
        if (i == 0) moveTo(corner.x, corner.y) else lineTo(corner.x, corner.y)
    }
    close()
}

private fun DrawScope.drawBug(bug: Bug, center: Offset, radius: Float, onBlack: Boolean) {
    fun at(x: Float, y: Float) = center + Offset(x, y) * radius
    fun dot(color: Color, x: Float, y: Float, r: Float) = drawCircle(color, radius * r, at(x, y))
    fun oval(color: Color, x: Float, y: Float, rx: Float, ry: Float) =
        drawOval(color, at(x - rx, y - ry), Size(2 * rx * radius, 2 * ry * radius))
    /** A line through `points`, and its mirror image. */
    fun legs(color: Color, vararg points: Pair<Float, Float>) {
        for (side in listOf(-1f, 1f)) {
            for ((from, to) in points.toList().zipWithNext()) {
                drawLine(
                    color,
                    at(side * from.first, from.second),
                    at(side * to.first, to.second),
                    radius * 0.06f,
                    StrokeCap.Round,
                )
            }
        }
    }

    when (bug) {
        Bug.Queen -> {
            val stripes = if (onBlack) BLACK else Color(0xFF3A2A08)
            val head = if (onBlack) Color(0xFFF7D774) else stripes
            for (side in listOf(-1f, 1f)) oval(Color(0xFF9CC3D6), side * 0.33f, -0.08f, 0.24f, 0.17f)
            oval(Color(0xFFF0B21C), 0f, 0.12f, 0.25f, 0.42f)
            for ((y, half) in listOf(0.02f to 0.2f, 0.2f to 0.2f, 0.37f to 0.13f)) {
                drawLine(stripes, at(-half, y), at(half, y), radius * 0.08f)
            }
            legs(head, 0.05f to -0.42f, 0.16f to -0.6f)
            dot(head, 0f, -0.36f, 0.16f)
        }
        Bug.Ant -> {
            val color = if (onBlack) Color(0xFF6DB4E8) else Color(0xFF2468A0)
            legs(color, 0.05f to -0.05f, 0.3f to -0.18f, 0.42f to -0.38f)
            legs(color, 0.05f to 0f, 0.42f to 0.04f)
            legs(color, 0.05f to 0.05f, 0.3f to 0.2f, 0.42f to 0.46f)
            legs(color, 0.05f to -0.4f, 0.2f to -0.58f)
            dot(color, 0f, -0.34f, 0.15f)
            dot(color, 0f, -0.03f, 0.12f)
            oval(color, 0f, 0.34f, 0.19f, 0.25f)
        }
        Bug.Spider -> {
            val color = if (onBlack) Color(0xFFDB9A6B) else Color(0xFF7A3E1D)
            legs(color, 0.1f to -0.15f, 0.36f to -0.42f, 0.34f to -0.62f)
            legs(color, 0.1f to -0.08f, 0.48f to -0.2f, 0.6f to -0.04f)
            legs(color, 0.1f to 0f, 0.48f to 0.1f, 0.58f to 0.32f)
            legs(color, 0.1f to 0.05f, 0.34f to 0.34f, 0.32f to 0.6f)
            dot(color, 0f, -0.14f, 0.16f)
            dot(color, 0f, 0.17f, 0.25f)
        }
        Bug.Grasshopper -> {
            val color = if (onBlack) Color(0xFF8BCB5A) else Color(0xFF3B7D23)
            legs(color, 0.08f to 0.12f, 0.42f to -0.22f, 0.46f to 0.5f)
            legs(color, 0.08f to -0.16f, 0.32f to -0.3f)
            legs(color, 0.04f to -0.44f, 0.14f to -0.68f)
            oval(color, 0f, 0.1f, 0.15f, 0.48f)
            dot(color, 0f, -0.38f, 0.15f)
        }
        Bug.Beetle -> {
            val color = if (onBlack) Color(0xFFB79AF0) else Color(0xFF5E3AA8)
            legs(color, 0.2f to -0.1f, 0.46f to -0.28f)
            legs(color, 0.2f to 0.1f, 0.52f to 0.1f)
            legs(color, 0.2f to 0.25f, 0.44f to 0.46f)
            legs(color, 0.05f to -0.4f, 0.2f to -0.58f)
            dot(color, 0f, -0.32f, 0.18f)
            oval(color, 0f, 0.13f, 0.32f, 0.38f)
            drawLine(if (onBlack) BLACK else IVORY, at(0f, -0.22f), at(0f, 0.5f), radius * 0.05f)
        }
    }
}
