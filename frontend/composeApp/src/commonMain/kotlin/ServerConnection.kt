import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlin.random.Random
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import org.jetbrains.compose.resources.StringResource
import resources.Res
import resources.problem_ended
import resources.problem_lost
import resources.problem_unreachable

private val client = HttpClient { install(WebSockets) }

/** Why a game stopped before its end. `message` may name the server's address. */
enum class Problem(val message: StringResource) {
    Ended(Res.string.problem_ended),
    Unreachable(Res.string.problem_unreachable),
    Lost(Res.string.problem_lost),
}

/** One game against the engine at the `server` address. It is played while `run` runs. */
class ServerConnection(private val server: String, private val setup: GameSetup) {
    /** Null until the server sends the first position. */
    var state by mutableStateOf<GameState?>(null)
        private set

    /** Null unless the game stopped before its end. */
    var problem by mutableStateOf<Problem?>(null)
        private set

    /** Whether the board is still showing the seeds of the last move, until it calls `sown`. */
    var sowing by mutableStateOf(false)
        private set

    private val playerStarts = when (setup.firstMove) {
        FirstMove.You -> true
        FirstMove.Engine -> false
        FirstMove.Random -> Random.nextBoolean()
    }
    private val moves = Channel<String>(Channel.UNLIMITED)
    private var answered = false

    suspend fun run() {
        try {
            receiveGame()
            if (state?.result == null) problem = Problem.Ended
        } catch (e: Throwable) {
            // Leaving the game cancels this too, and is no problem.
            currentCoroutineContext().ensureActive()
            problem = if (state == null) Problem.Unreachable else Problem.Lost
        }
    }

    fun sown() {
        sowing = false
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
        val request = GameRequest(setup.game, setup.thinkMs, playerStarts)
        send(Frame.Text(Json.encodeToString(request)))
        val sending = launch { for (move in moves) send(Frame.Text(move)) }
        for (frame in incoming) {
            if (frame !is Frame.Text) continue
            val next = parse(frame.readText())
            sowing = next is MancalaState && next.frames.size > 1
            state = next
            answered = false
            if (next.result != null) break
            // Lets the board finish showing this move before the next one.
            delay(next.animationMillis.toLong())
            snapshotFlow { sowing }.first { !it }
        }
        sending.cancel()
    }

    /** The server describes the board, and the seat was chosen here. */
    private fun parse(position: String): GameState {
        val seat = JsonPrimitive(if (playerStarts) 0 else 1)
        val board = Json.parseToJsonElement(position).jsonObject
        val next: GameState = Json.decodeFromJsonElement(JsonObject(board + ("seat" to seat)))
        if (next !is MancalaState) return next
        // The first position is the board before any move.
        val before = state as MancalaState? ?: return next
        return next.withPickUps(before.frames.last())
    }

    /** Sends the move for the position shown. A second click on the same position is ignored. */
    private fun answer(move: String) {
        if (answered) return
        answered = true
        moves.trySend(move)
    }
}

/** The first message of a game, which tells the server what to play. */
@Serializable
private data class GameRequest(val game: GameKind, val thinkMs: Int, val playerStarts: Boolean)

private val Hex.text get() = "($column, $row)"
