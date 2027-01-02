import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.StringResource
import resources.Res
import resources.connect4_goal
import resources.connect4_rules
import resources.connect4_title
import resources.five_in_row_goal
import resources.five_in_row_rules
import resources.five_in_row_title
import resources.hive_goal
import resources.hive_rules
import resources.hive_title
import resources.mancala_goal
import resources.mancala_rules
import resources.mancala_title

/** What the player chose in the lobby. */
data class GameSetup(
    val game: GameKind,
    /** How long the engine thinks per move. */
    val thinkMs: Int,
    val firstMove: FirstMove,
)

/** Who starts. `Random` is decided anew for every game. */
enum class FirstMove { You, Engine, Random }

/** The times to pick from. The server allows no more than the last one. */
val THINK_TIMES = listOf(1, 5, 20, 100, 500, 1000, 2000, 5000)

/** The background a game is played on, and the colour of text on it. */
data class TableColors(val surface: Color, val ink: Color)

enum class GameKind(
    val title: StringResource,
    val goal: StringResource,
    val rules: StringArrayResource,
    val light: TableColors,
    val dark: TableColors,
) {
    Connect4(
        title = Res.string.connect4_title,
        goal = Res.string.connect4_goal,
        rules = Res.array.connect4_rules,
        light = TableColors(Color(0xFFC9E4F2), Color(0xFF1B2250)),
        dark = TableColors(Color(0xFF161C3D), Color(0xFFFFDCC4)),
    ),
    Mancala(
        title = Res.string.mancala_title,
        goal = Res.string.mancala_goal,
        rules = Res.array.mancala_rules,
        light = TableColors(Color(0xFFBFD8CF), Color(0xFF3A1E10)),
        dark = TableColors(Color(0xFF17302B), Color(0xFFE9D3BC)),
    ),
    FiveInRow(
        title = Res.string.five_in_row_title,
        goal = Res.string.five_in_row_goal,
        rules = Res.array.five_in_row_rules,
        light = TableColors(Color(0xFFF1F5FC), Color(0xFF1D3FA8)),
        dark = TableColors(Color(0xFF14213F), Color(0xFFC9DAFF)),
    ),
    Hive(
        title = Res.string.hive_title,
        goal = Res.string.hive_goal,
        rules = Res.array.hive_rules,
        light = TableColors(Color(0xFFA9C27A), Color(0xFF1A1F12)),
        dark = TableColors(Color(0xFF43552F), Color(0xFFE6F0CF)),
    ),
}
