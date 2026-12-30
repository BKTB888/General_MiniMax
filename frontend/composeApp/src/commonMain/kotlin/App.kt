import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** `server` is the engine's WebSocket address. */
@Composable
fun App(server: String) {
    // Null while the player is still choosing in the lobby.
    var setup by remember { mutableStateOf<GameSetup?>(null) }

    TabletopTheme {
        when (val chosen = setup) {
            null -> Lobby(onStart = { setup = it })
            else -> GameScreen(server, chosen, onLeave = { setup = null })
        }
    }
}
