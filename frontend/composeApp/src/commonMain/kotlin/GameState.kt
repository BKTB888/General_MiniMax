import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** A position as the server describes it. */
@Serializable
sealed interface GameState {
    /** The player's own seat, 0 or 1. Seat 0 moves first. */
    val seat: Int
    val toMove: Int
    val ply: Int
    /** Null while the game is going. */
    val result: Result?
    /** How long the board takes to show the last move. */
    val animationMillis: Int get() = 600

    val playerToMove get() = result == null && toMove == seat
}

/** How a game ended. A draw has no winner. */
@Serializable
data class Result(val winner: Int?)

/** Rows count upwards. */
@Serializable
data class Cell(val row: Int, val column: Int)

@Serializable
@SerialName("Connect4")
data class Connect4State(
    /** The owners of each column's discs, from the bottom up. */
    val columns: List<List<Int>>,
    /** The columns that can be played. */
    val moves: List<Int>,
    val lastMove: Int?,
    override val seat: Int,
    override val toMove: Int,
    override val ply: Int,
    override val result: Result?,
) : GameState {
    /** The discs that won the game. */
    @Transient
    val line = if (result?.winner == null || lastMove == null) {
        emptyList()
    } else {
        lineThrough(Cell(columns[lastMove].lastIndex, lastMove), 4) { (row, column) ->
            columns.getOrNull(column)?.getOrNull(row)
        }
    }
}

@Serializable
@SerialName("Mancala")
data class MancalaState(
    /**
     * The seeds in each hole, once per seed dropped by the last move and ending with the current
     * position. Holes 0 to 6 are seat 0's and 7 to 13 seat 1's, 3 and 10 being the stores.
     */
    val frames: List<List<Int>>,
    /** The holes that can be played. */
    val moves: List<Int>,
    override val seat: Int,
    override val toMove: Int,
    override val ply: Int,
    override val result: Result?,
) : GameState {
    /** How long each frame is shown. Long sowings go faster. */
    val frameMillis get() = (3000 / frames.size).coerceIn(30, 160)
    override val animationMillis get() = frameMillis * frames.size
}

/** Seat `owner`'s mark. */
@Serializable
data class Mark(val at: Cell, val owner: Int)

@Serializable
@SerialName("FiveInRow")
data class FiveInRowState(
    /** In the order they were made. */
    val marks: List<Mark>,
    override val seat: Int,
    override val toMove: Int,
    override val ply: Int,
    override val result: Result?,
) : GameState {
    /** The owner of each marked cell. */
    @Transient
    val stones = marks.associate { it.at to it.owner }
    val lastMove get() = marks.lastOrNull()?.at

    /** The marks that won the game. */
    @Transient
    val line = if (result?.winner == null) emptyList() else lineThrough(marks.last().at, 5) { stones[it] }
}

/** The server names a bug by its `letter` in moves. */
enum class Bug(val label: String, val letter: Char) {
    Queen("Queen bee", 'Q'),
    Grasshopper("Grasshopper", 'G'),
    Spider("Spider", 'S'),
    Ant("Ant", 'A'),
    Beetle("Beetle", 'B'),
}

/** Columns count east, and rows south-west. */
@Serializable
data class Hex(val column: Int, val row: Int)

@Serializable
data class HiveTile(
    /** Stays the same while the tile moves. */
    val id: Int,
    val bug: Bug,
    val owner: Int,
    val at: Hex,
    /** How many tiles are under this one. */
    val height: Int,
)

@Serializable
sealed interface HiveMove {
    @Serializable
    @SerialName("Place")
    data class Place(val bug: Bug, val to: Hex) : HiveMove

    @Serializable
    @SerialName("Move")
    data class Move(val from: Hex, val to: Hex) : HiveMove

    /** The only move when a player has no other. */
    @Serializable
    @SerialName("Pass")
    data object Pass : HiveMove
}

@Serializable
@SerialName("Hive")
data class HiveState(
    val tiles: List<HiveTile>,
    /** How many of each bug each seat has left to place. A bug with none left may be missing. */
    val reserves: List<Map<Bug, Int>>,
    val moves: List<HiveMove>,
    val lastMove: Hex?,
    override val seat: Int,
    override val toMove: Int,
    override val ply: Int,
    override val result: Result?,
) : GameState

/** The cells in a row through `cell` with its owner, or none if there are fewer than `length`. */
private fun lineThrough(cell: Cell, length: Int, owner: (Cell) -> Int?): List<Cell> {
    val directions = listOf(Cell(0, 1), Cell(1, 0), Cell(1, 1), Cell(1, -1))
    for ((up, right) in directions) {
        fun run(sign: Int) =
            generateSequence(cell) { Cell(it.row + sign * up, it.column + sign * right) }
                .takeWhile { owner(it) == owner(cell) }
                .toList()

        // Both runs start with `cell`.
        val line = run(1) + run(-1).drop(1)
        if (line.size >= length) return line
    }
    return emptyList()
}
