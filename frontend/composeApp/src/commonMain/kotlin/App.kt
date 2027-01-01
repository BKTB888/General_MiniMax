import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp

/** `server` is the engine's WebSocket address. */
@Composable
fun App(server: String) {
    // Both are null until the player picks one, which leaves it to the browser.
    var picked by remember { mutableStateOf<Language?>(null) }
    var pickedDark by remember { mutableStateOf<Boolean?>(null) }
    val dark = pickedDark ?: isSystemInDarkTheme()
    // Null while the player is still choosing in the lobby.
    var setup by remember { mutableStateOf<GameSetup?>(null) }

    LocalAppLocale.Provider(picked?.tag) {
        val tag = LocalAppLocale.current
        val language = Language.entries.find { it.tag == tag } ?: Language.English
        // The same on every screen.
        val switches = @Composable {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ModeButton(dark) { pickedDark = it }
                LanguageButton(language) { picked = it }
            }
        }
        CompositionLocalProvider(LocalDarkMode provides dark) {
            TabletopTheme {
                when (val chosen = setup) {
                    null -> Lobby(switches, onStart = { setup = it })
                    else -> GameScreen(server, chosen, switches, onLeave = { setup = null })
                }
            }
        }
    }
}
