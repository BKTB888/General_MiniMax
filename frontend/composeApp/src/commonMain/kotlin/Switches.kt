import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.jetbrains.compose.resources.stringResource
import resources.Res
import resources.dark_mode
import resources.light_mode

/** Switches to the language that isn't `shown`. */
@Composable
fun LanguageButton(shown: Language, onLanguage: (Language) -> Unit) {
    val other = Language.entries.first { it != shown }
    OutlinedAction(other.tag.uppercase(), Modifier.semantics { contentDescription = other.label }) { onLanguage(other) }
}

/** Switches between light and dark mode, with a picture of the one it switches to. */
@Composable
fun ModeButton(dark: Boolean, onDark: (Boolean) -> Unit) {
    val ink = LocalContentColor.current
    val shape = RoundedCornerShape(12.dp)
    val description = stringResource(if (dark) Res.string.light_mode else Res.string.dark_mode)
    Canvas(
        Modifier
            .size(44.dp)
            .clip(shape)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button) { onDark(!dark) }
            .border(2.dp, ink, shape),
    ) {
        if (dark) drawSun(ink) else drawMoon(ink)
    }
}

private fun DrawScope.drawSun(color: Color) {
    val radius = size.width * 0.12f
    drawCircle(color, radius)
    for (i in 0 until 8) {
        val angle = i * PI.toFloat() / 4
        val ray = Offset(cos(angle), sin(angle)) * radius
        drawLine(color, center + ray * 1.6f, center + ray * 2.2f, size.width * 0.05f, StrokeCap.Round)
    }
}

private fun DrawScope.drawMoon(color: Color) {
    val radius = size.width * 0.23f
    val full = Path().apply { addOval(Rect(center, radius)) }
    val shadow = Path().apply { addOval(Rect(center + Offset(radius * 0.5f, -radius * 0.35f), radius * 0.85f)) }
    drawPath(Path.combine(PathOperation.Difference, full, shadow), color)
}
