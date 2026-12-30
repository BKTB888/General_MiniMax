import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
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

/** Whether the player asked their system for less motion. */
val LocalReducedMotion = staticCompositionLocalOf { false }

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

/** The table colours of this game in the system's light or dark mode. */
@Composable
fun GameKind.colors(): TableColors = if (isSystemInDarkTheme()) dark else light

/** Fills the window with the table of `game`, fading over when the game changes. */
@Composable
fun Table(game: GameKind, content: @Composable BoxScope.() -> Unit) {
    val colors = game.colors()
    val surface = animateColorAsState(
        colors.surface,
        if (LocalReducedMotion.current) snap() else tween(350),
    )
    CompositionLocalProvider(LocalContentColor provides colors.ink) {
        Box(Modifier.fillMaxSize().background(surface.value), content = content)
    }
}
