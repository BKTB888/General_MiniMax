import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import resources.Res
import resources.engine
import resources.first_move
import resources.pick_game
import resources.play
import resources.rules
import resources.thinking_time
import resources.thinks_for
import resources.you

/** The first screen: pick a game, how long the engine thinks, who starts and the language. */
@Composable
fun Lobby(language: Language, onLanguage: (Language) -> Unit, onStart: (GameSetup) -> Unit) {
    var game by remember { mutableStateOf(GameKind.Connect4) }
    var thinkMs by remember { mutableIntStateOf(500) }
    var playerStarts by remember { mutableStateOf(true) }
    var showRules by remember { mutableStateOf(false) }

    val you = stringResource(Res.string.you)
    val engine = stringResource(Res.string.engine)

    Table(game) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val wide = maxWidth >= 720.dp
            val start = { onStart(GameSetup(game, thinkMs, playerStarts)) }
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = 1000.dp)
                    .padding(if (wide) 40.dp else 20.dp)
                    // Room to scroll clear of the button.
                    .padding(bottom = if (wide) 0.dp else 80.dp),
                verticalArrangement = Arrangement.spacedBy(if (wide) 28.dp else 14.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(Res.string.pick_game),
                        Modifier.weight(1f),
                        fontSize = if (wide) 56.sp else 40.sp,
                        lineHeight = if (wide) 60.sp else 44.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!wide) LanguageButton(language, Modifier, onLanguage)
                }
                GamePicker(game, columns = if (wide) 4 else 2, onPick = { game = it })

                val choices: @Composable (Modifier) -> Unit = { modifier ->
                    ThinkTime(thinkMs, if (wide) Modifier.width(320.dp) else modifier) { thinkMs = it }
                    Choice(
                        stringResource(Res.string.first_move),
                        listOf(true, false),
                        playerStarts,
                        { if (it) you else engine },
                        modifier,
                    ) { playerStarts = it }
                }
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(40.dp)) { choices(Modifier) }
                } else {
                    choices(Modifier.fillMaxWidth())
                }

                if (wide) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayButton(Modifier, start)
                        OutlinedAction(stringResource(Res.string.rules)) { showRules = true }
                    }
                }
            }
            if (wide) {
                // Filled, since the lobby scrolls behind it in a low window.
                val corner = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(game.colors().surface)
                LanguageButton(language, corner, onLanguage)
            }
            if (!wide) {
                Row(
                    Modifier.align(Alignment.BottomCenter).padding(20.dp, 16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayButton(Modifier.weight(1f), start)
                    // Filled, since the lobby scrolls behind it.
                    val filled = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(game.colors().surface)
                    OutlinedAction(stringResource(Res.string.rules), filled) { showRules = true }
                }
            }
            if (showRules) Rules(game) { showRules = false }
        }
    }
}

/** Switches to the language that isn't shown. */
@Composable
private fun LanguageButton(shown: Language, modifier: Modifier, onLanguage: (Language) -> Unit) {
    val other = Language.entries.first { it != shown }
    OutlinedAction(other.label, modifier) { onLanguage(other) }
}

@Composable
private fun GamePicker(picked: GameKind, columns: Int, onPick: (GameKind) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        for (games in GameKind.entries.chunked(columns)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                for (game in games) {
                    GameCard(game, game == picked, Modifier.weight(1f)) { onPick(game) }
                }
            }
        }
    }
}

@Composable
private fun GameCard(
    game: GameKind,
    selected: Boolean,
    modifier: Modifier,
    onPick: () -> Unit,
) {
    val ink = LocalContentColor.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .selectable(selected, role = Role.RadioButton, onClick = onPick)
            .border(4.dp, if (selected) ink else Color.Transparent, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        GameArt(
            game,
            Modifier
                .padding(bottom = 6.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(game.colors().surface),
        )
        Text(stringResource(game.title), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(stringResource(game.goal), fontSize = 15.sp, lineHeight = 19.sp)
    }
}

/** A slider over `THINK_TIMES`. */
@Composable
private fun ThinkTime(thinkMs: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    val ink = LocalContentColor.current
    val description = stringResource(Res.string.thinking_time)
    Column(modifier) {
        Text(stringResource(Res.string.thinks_for, thinkMs), fontSize = 17.sp)
        Slider(
            value = THINK_TIMES.indexOf(thinkMs).toFloat(),
            onValueChange = { onChange(THINK_TIMES[it.roundToInt()]) },
            modifier = Modifier.semantics { contentDescription = description },
            valueRange = 0f..THINK_TIMES.lastIndex.toFloat(),
            // The stops between both ends.
            steps = THINK_TIMES.size - 2,
            colors = SliderDefaults.colors(
                thumbColor = ink,
                activeTrackColor = ink,
                inactiveTrackColor = ink.copy(alpha = 0.25f),
                activeTickColor = ink.copy(alpha = 0f),
                inactiveTickColor = ink,
            ),
        )
    }
}

/** A row of `options` with one of them selected. */
@Composable
private fun <T> Choice(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    modifier: Modifier,
    onSelect: (T) -> Unit,
) {
    val ink = LocalContentColor.current
    val onInk = if (isSystemInDarkTheme()) Color.Black else Color.White
    val shape = RoundedCornerShape(12.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontSize = 17.sp)
        Row(modifier.selectableGroup().clip(shape).border(2.dp, ink, shape)) {
            for (option in options) {
                val on = option == selected
                Box(
                    (if (modifier == Modifier) Modifier else Modifier.weight(1f))
                        .selectable(on, role = Role.RadioButton) { onSelect(option) }
                        .background(if (on) ink else Color.Transparent)
                        .padding(horizontal = 22.dp, vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label(option),
                        color = if (on) onInk else ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayButton(modifier: Modifier, onClick: () -> Unit) {
    val red = Color(0xFFC8281E)
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(red)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 36.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(Res.string.play),
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
