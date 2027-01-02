import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.preloadFont
import resources.Res
import resources.gabarito

/** Fills the buttons that stand out, under white text. */
val RED = Color(0xFFC8281E)

/** Whether the player asked their system for less motion. */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Whether to show dark mode. */
val LocalDarkMode = staticCompositionLocalOf { false }

/** Shows `content` once the typeface has loaded, so text never changes shape in front of the player. */
@Composable
fun TabletopTheme(content: @Composable () -> Unit) {
    val normal = gabarito(FontWeight.Normal)
    val bold = gabarito(FontWeight.Bold)
    if (normal == null || bold == null) return

    MaterialTheme {
        CompositionLocalProvider(
            LocalTextStyle provides TextStyle(fontFamily = FontFamily(normal, bold)),
            content = content,
        )
    }
}

/** Null while loading. */
@OptIn(ExperimentalResourceApi::class)
@Composable
private fun gabarito(weight: FontWeight): Font? = preloadFont(
    Res.font.gabarito,
    weight,
    variationSettings = FontVariation.Settings(weight, FontStyle.Normal),
).value

/** The table colours of this game in light or dark mode, fading over when either changes. */
@Composable
fun GameKind.colors(): TableColors {
    val target = if (LocalDarkMode.current) dark else light
    val fade: AnimationSpec<Color> = if (LocalReducedMotion.current) snap() else tween(150)
    val surface by animateColorAsState(target.surface, fade)
    val ink by animateColorAsState(target.ink, fade)
    return TableColors(surface, ink)
}

/** Fills the window with the table of `game`. */
@Composable
fun Table(game: GameKind, content: @Composable BoxScope.() -> Unit) {
    val colors = game.colors()
    CompositionLocalProvider(LocalContentColor provides colors.ink) {
        Box(Modifier.fillMaxSize().background(colors.surface), content = content)
    }
}
