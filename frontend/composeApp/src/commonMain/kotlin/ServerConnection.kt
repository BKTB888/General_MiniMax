import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

private val client = HttpClient { install(WebSockets) }

/** One game against the engine at the `server` address. It is played while `run` runs. */
class ServerConnection(private val server: String, private val setup: GameSetup) {
    /** Null until the server sends the first position. */
    var state by mutableStateOf<GameState?>(null)
        private set

    /** Why the game stopped before its end. */
    var problem by mutableStateOf<String?>(null)
        private set

    private val moves = Channel<String>(Channel.UNLIMITED)
    private var answered = false

    suspend fun run() {
        try {
            receiveGame()
            if (state?.result == null) problem = "The engine ended the connection."
        } catch (e: Throwable) {
            // Leaving the game cancels this too, and is no problem.
            currentCoroutineContext().ensureActive()
            problem = if (state == null) "Can't reach the engine at $server." else "Lost the connection to the engine."
        }
    }

    fun play(place: Int) = answer("$place")

    fun play(cell: Cell) = answer("(${cell.row}, ${cell.column})")

    fun play(move: HiveMove) = answer(
        when (move) {
            is HiveMove.Place -> "${move.bug.letter} ${move.to.text}"
            is HiveMove.Move -> "${move.from.text} -> ${move.to.text}"
            HiveMove.Pass -> "pass"
        },
    )

    /** Shows each position the server sends, until the one that ends the game. */
    private suspend fun receiveGame() = client.webSocket(server) {
        send(Frame.Text(Json.encodeToString(setup)))
        val sending = launch { for (move in moves) send(Frame.Text(move)) }
        for (frame in incoming) {
            if (frame !is Frame.Text) continue
            val next = parse(frame.readText())
            state = next
            answered = false
            if (next.result != null) break
            // Lets the board finish showing this move before the next one.
            delay(next.animationMillis.toLong())
        }
        sending.cancel()
    }

    /** The server describes the board, and the seat was chosen here. */
    private fun parse(position: String): GameState {
        val seat = JsonPrimitive(if (setup.playerStarts) 0 else 1)
        val board = Json.parseToJsonElement(position).jsonObject
        return Json.decodeFromJsonElement(JsonObject(board + ("seat" to seat)))
    }

    /** Sends the move for the position shown. A second click on the same position is ignored. */
    private fun answer(move: String) {
        if (answered) return
        answered = true
        moves.trySend(move)
    }
}

private val Hex.text get() = "($column, $row)"
