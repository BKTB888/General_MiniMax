use std::{
    collections::BTreeMap,
    time::{Duration, Instant},
};

use rayon::{iter::ParallelIterator, prelude::IntoParallelIterator};

use crate::{
    AS_USIZE,
    counters::{self, Counts},
    player::players::{Player, PlayerCreator},
    result::GameResult,
    state::GameState,
};

/// One player per seat, in turn order.
pub type Players<S> = [Box<dyn Player<S>>; AS_USIZE::<{ <S as GameState>::NUM_P }>];

/// One player creator per seat, in turn order.
pub type PlayerCreators<S> = [Box<dyn PlayerCreator<S>>; AS_USIZE::<{ <S as GameState>::NUM_P }>];

/// Plays one game from `state`, printing every board if `PRINT_BOARD` and the result if
/// `PRINT_RESULT`. Gives `None` if the game is still going after `max_plies` plies.
pub fn play<S: GameState, const PRINT_BOARD: bool, const PRINT_RESULT: bool>(
    mut state: S,
    players: &mut Players<S>,
    max_plies: Option<u32>,
) -> Option<GameResult> {
    if PRINT_BOARD {
        println!("Start:\n{state}");
    }
    let mut ply = 0;
    let result = 'game: loop {
        for player in players.iter_mut() {
            if max_plies == Some(ply) {
                if PRINT_RESULT {
                    if !PRINT_BOARD {
                        println!("{state}");
                    }
                    println!("No result after {ply} plies.");
                }
                break 'game None;
            }

            let choice = player.choose(&state);
            state.try_move(choice).unwrap_or_else(|_| {
                panic!(
                    "player {} chose an illegal move {choice}",
                    state.current_player()
                )
            });
            ply += 1;
            if PRINT_BOARD {
                println!("{ply}:\n{state}");
            }

            if let Some(result) = state.get_result() {
                if PRINT_RESULT {
                    // With `PRINT_BOARD` the final board was just printed above.
                    if !PRINT_BOARD {
                        println!("{state}");
                    }
                    result.print();
                }
                break 'game Some(result);
            }
        }
    };

    for player in players {
        player.game_finished(&state);
    }
    result
}

/// Plays `num_games` games from `start`, each with fresh players made by `creators` from the game
/// index, printing every board if `print_board` and each game's result if `print_result`. A game
/// still going after `max_plies` plies is stopped and counted as inconclusive.
pub fn play_multiple<S: GameState>(
    start: &S,
    creators: PlayerCreators<S>,
    num_games: u32,
    parallel: bool,
    print_board: bool,
    print_result: bool,
    max_plies: Option<u32>,
) -> Stats {
    let play: fn(S, &mut Players<S>, Option<u32>) -> Option<GameResult> =
        match (print_board, print_result) {
            (false, false) => play::<S, false, false>,
            (false, true) => play::<S, false, true>,
            (true, false) => play::<S, true, false>,
            (true, true) => play::<S, true, true>,
        };
    // Players are made and used inside one thread, so they never need to be `Send`.
    let play_game = |game| {
        let mut players = creators.each_ref().map(|creator| creator(game));
        let result = play(start.clone(), &mut players, max_plies);
        // The counters are per thread, and a game runs on one.
        (result, counters::take())
    };

    let now = Instant::now();
    let (results, counts) = if parallel {
        (0..num_games)
            .into_par_iter()
            .map(play_game)
            .fold(Tally::default, count)
            .reduce(
                Tally::default,
                |(mut results, counts), (other, other_counts)| {
                    for (result, n) in other {
                        *results.entry(result).or_default() += n;
                    }
                    (results, counts + other_counts)
                },
            )
    } else {
        (0..num_games).map(play_game).fold(Tally::default(), count)
    };

    Stats {
        results,
        elapsed: now.elapsed(),
        num_games,
        counts,
    }
}

/// How many games ended with each result, and the counts of all of them.
type Tally = (BTreeMap<Option<GameResult>, u32>, Counts);

fn count(
    (mut results, counts): Tally,
    (result, game_counts): (Option<GameResult>, Counts),
) -> Tally {
    *results.entry(result).or_default() += 1;
    (results, counts + game_counts)
}

pub struct Stats {
    /// `None` counts the inconclusive games.
    results: BTreeMap<Option<GameResult>, u32>,
    elapsed: Duration,
    num_games: u32,
    /// Summed over the games, all zero unless the searches count.
    counts: Counts,
}

impl Stats {
    pub fn print(&self) {
        for (result, &count) in &self.results {
            let name = match result {
                Some(result) => result.to_string(),
                None => "Inconclusive".to_string(),
            };
            println!(
                "{name}: {:.2}%",
                (count as f64 / self.num_games as f64) * 100.0
            )
        }

        // Zero unless the searches count.
        if self.counts.nodes > 0 {
            let games = u64::from(self.num_games);
            let Counts {
                nodes,
                beta_cutoffs,
                first_move_cutoffs,
                tt_cutoffs,
            } = self.counts;
            println!("Nodes: {nodes} ({} / game)", nodes / games);
            // Minimax doesn't cut off.
            if beta_cutoffs > 0 {
                println!(
                    "Beta cutoffs: {beta_cutoffs} ({} / game), {:.1}% on the first move",
                    beta_cutoffs / games,
                    first_move_cutoffs as f64 / beta_cutoffs as f64 * 100.0
                );
            }
            println!(
                "Table cutoffs: {tt_cutoffs} ({} / game)",
                tt_cutoffs / games
            );
        }

        println!("Time / game: {:.2?}", self.elapsed / self.num_games);
        println!("Elapsed time: {:.2?}", self.elapsed);
    }
}
