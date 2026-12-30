#[cfg(feature = "bench")]
use std::hint::black_box;

#[cfg(feature = "bench")]
use criterion::{BenchmarkGroup, measurement::WallTime};

use crate::{
    counters::{self, Counts},
    player::{
        evals::{Evaluation, Score},
        players::{creator_from_seed, randy},
        search::{ABSearch, alphabeta, alphabeta_tt},
    },
    state::GameState,
};

/// The position after `plies` seeded random moves from the start, stopping short of any move
/// that would end the game. The same `seed` and `plies` always give the same position.
pub fn position<S: GameState + 'static>(seed: u64, plies: u32) -> S {
    let mut player = creator_from_seed(seed, randy)(0);
    let mut state = S::default();
    for _ in 0..plies {
        let choice = player.choose(&state);
        state.try_move(choice).unwrap();
        if state.get_result().is_some() {
            state.undo();
            break;
        }
    }
    state
}

/// The positions `depth` moves from `state`, counted as perft usually is: a finished game
/// counts only at `depth` 0, and the last moves are counted rather than made.
pub fn perft<S: GameState>(state: &mut S, depth: u8) -> u64 {
    if depth == 0 {
        return 1;
    }
    if state.get_result().is_some() {
        return 0;
    }
    let moves = state.candidate_moves();
    if depth == 1 {
        return moves.len() as u64;
    }
    let mut count = 0;
    for choice in moves {
        // SAFETY: a finished game returned above, and `undo` restores the state the candidates
        // came from.
        unsafe { state.make_move(choice) };
        count += perft(state, depth - 1);
        state.undo();
    }
    count
}

/// What plain alphabeta and alphabeta with a fresh transposition table find from `state` at
/// depths 1 to `max_depth`: per depth, each search's move and root value, plain first.
pub fn tt_against_plain<S: GameState>(
    state: &mut S,
    eval: impl Evaluation<S> + Copy,
    max_depth: u8,
) -> Vec<((S::Choice, Score), (S::Choice, Score))> {
    let plain = alphabeta::<_, false>(eval);
    (1..=max_depth)
        .map(|depth| {
            // A fresh table per depth, so no entry comes from an earlier, deeper search.
            let tt = alphabeta_tt::<_, false>(eval);
            (plain.find_best(state, depth, None), tt.find_best(state, depth, None))
        })
        .collect()
}

/// What plain alphabeta and alphabeta with a fresh transposition table count searching `state`
/// once at each depth 1 to `max_depth`, plain first.
pub fn fixed_depth_counts<S: GameState>(
    state: &mut S,
    eval: impl Evaluation<S> + Copy,
    max_depth: u8,
) -> Vec<(Counts, Counts)> {
    let plain = alphabeta::<_, true>(eval);
    (1..=max_depth)
        .map(|depth| {
            let tt = alphabeta_tt::<_, true>(eval);
            let (_, plain_counts) = counters::separately(|| plain.find_best(state, depth, None));
            let (_, tt_counts) = counters::separately(|| tt.find_best(state, depth, None));
            (plain_counts, tt_counts)
        })
        .collect()
}

/// What each depth 1 to `max_depth` of iterative deepening from `state` counts, as
/// `with_iterative` deepens: plain alphabeta and alphabeta with one transposition table for every
/// depth, plain first. Each search tries its own previous depth's best move first.
pub fn iterative_counts<S: GameState>(
    state: &mut S,
    eval: impl Evaluation<S> + Copy,
    max_depth: u8,
) -> Vec<(Counts, Counts)> {
    let plain = alphabeta::<_, true>(eval);
    let tt = alphabeta_tt::<_, true>(eval);
    // Depth 0, uncounted, gives each search its first move to try first.
    let (((mut plain_first, _), _), ((mut tt_first, _), _)) = (
        counters::separately(|| plain.find_best(state, 0, None)),
        counters::separately(|| tt.find_best(state, 0, None)),
    );
    (1..=max_depth)
        .map(|depth| {
            let ((plain_move, _), plain_counts) =
                counters::separately(|| plain.find_best(state, depth, Some(plain_first)));
            let ((tt_move, _), tt_counts) =
                counters::separately(|| tt.find_best(state, depth, Some(tt_first)));
            (plain_first, tt_first) = (plain_move, tt_move);
            (plain_counts, tt_counts)
        })
        .collect()
}

/// Adds one bench to `group` per operation a search repeats at every node, all on `state`.
/// Panics if `state` is finished, since `make_move_undo` plays its first candidate move.
#[cfg(feature = "bench")]
pub fn node_ops<S: GameState>(
    group: &mut BenchmarkGroup<WallTime>,
    mut state: S,
    eval: impl Evaluation<S>,
) {
    assert!(state.get_result().is_none(), "no move in a finished game");
    let choice = state.candidate_moves()[0];

    // `black_box` hides that `state` never changes, which would let the compiler compute the
    // result once, outside the loop.
    group.bench_function("candidate_moves", |b| {
        b.iter(|| black_box(&state).candidate_moves())
    });
    group.bench_function("get_result", |b| b.iter(|| black_box(&state).get_result()));
    // Includes dropping the clone.
    group.bench_function("clone", |b| b.iter(|| black_box(&state).clone()));
    group.bench_function("eval", |b| b.iter(|| eval(black_box(&state))));
    // Undoing restores `state`, so every iteration plays the same move.
    group.bench_function("make_move_undo", |b| {
        b.iter(|| {
            // SAFETY: the game isn't over, and `undo` restores the state `choice` came from.
            unsafe { state.make_move(choice) };
            state.undo();
        })
    });
}
