import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlin.js.ExperimentalWasmJsInterop

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val reducedMotion = prefersReducedMotion()
    val server = serverAddress()
    ComposeViewport {
        CompositionLocalProvider(LocalReducedMotion provides reducedMotion) { App(server) }
    }
}

/** The engine's address: `/engine` next to a page over https, port 9001 of the same computer otherwise. */
@OptIn(ExperimentalWasmJsInterop::class)
private fun serverAddress(): String =
    js("location.protocol === 'https:' ? 'wss://' + location.host + '/engine' : 'ws://' + location.hostname + ':9001'")

@OptIn(ExperimentalWasmJsInterop::class)
private fun prefersReducedMotion(): Boolean =
    js("matchMedia('(prefers-reduced-motion: reduce)').matches")
