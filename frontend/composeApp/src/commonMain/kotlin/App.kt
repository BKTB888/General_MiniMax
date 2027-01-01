import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** `server` is the engine's WebSocket address. */
@Composable
fun App(server: String) {
    // Null until the player picks one, which leaves it to the browser.
    var picked by remember { mutableStateOf<Language?>(null) }
    // Null while the player is still choosing in the lobby.
    var setup by remember { mutableStateOf<GameSetup?>(null) }

    LocalAppLocale.Provider(picked?.tag) {
        val tag = LocalAppLocale.current
        val language = Language.entries.find { it.tag == tag } ?: Language.English
        TabletopTheme {
            when (val chosen = setup) {
                null -> Lobby(language, onLanguage = { picked = it }, onStart = { setup = it })
                else -> GameScreen(server, chosen, onLeave = { setup = null })
            }
        }
    }
}
