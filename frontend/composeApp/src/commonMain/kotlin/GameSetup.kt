import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

/** What the player chose in the lobby. */
@Serializable
data class GameSetup(
    val game: GameKind,
    /** How long the engine thinks per move. */
    val thinkMs: Int,
    val playerStarts: Boolean,
)

/** The times to pick from. The server allows no more than the last one. */
val THINK_TIMES = listOf(1, 5, 20, 100, 500, 1000, 2000, 5000)

/** The background a game is played on, and the colour of text on it. */
data class TableColors(val surface: Color, val ink: Color)

enum class GameKind(
    val title: String,
    val goal: String,
    val light: TableColors,
    val dark: TableColors,
) {
    Connect4(
        title = "Connect 4",
        goal = "Line up four discs",
        light = TableColors(Color(0xFFFFD54A), Color(0xFF1B2250)),
        dark = TableColors(Color(0xFF161C3D), Color(0xFFFFE08A)),
    ),
    Mancala(
        title = "Mancala",
        goal = "Empty your side first",
        light = TableColors(Color(0xFFBFD8CF), Color(0xFF3A1E10)),
        dark = TableColors(Color(0xFF17302B), Color(0xFFE9D3BC)),
    ),
    FiveInRow(
        title = "Five in a row",
        goal = "Line up five marks",
        light = TableColors(Color(0xFFF1F5FC), Color(0xFF1D3FA8)),
        dark = TableColors(Color(0xFF14213F), Color(0xFFC9DAFF)),
    ),
    Hive(
        title = "Hive",
        goal = "Surround the queen bee",
        light = TableColors(Color(0xFFA9C27A), Color(0xFF1A1F12)),
        dark = TableColors(Color(0xFF43552F), Color(0xFFE6F0CF)),
    ),
}
