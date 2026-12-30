//! Plays two evaluations against each other from seeded random openings, each opening once from
//! either side, and prints the first one's score.
//!
//! `cargo run --release -p connect_k --example tournament -- <a> <b> <openings> <depth>`

#![feature(gca_const_items, gca_min_const_items, gca_macroless_args)]
#![expect(incomplete_features)]

use connect_k::state::ConnectKState;
use general_minimax::{
    player::{
        evals::{Score, stupid_eval},
        players,
        search::{ABSearch, alphabeta_tt},
    },
    result::GameResult,
    state::GameState,
    utils::position,
};

type S = ConnectKState<7, 6>;
type Player = Box<dyn players::Player<S>>;

/// Random discs before the contestants take over.
const OPENING_PLIES: u32 = 4;

/// `stupid` or `eval`.
fn contestant(name: &str) -> fn(&S) -> Score {
    match name {
        "stupid" => stupid_eval,
        "eval" => connect_k::eval,
        _ => panic!("unknown evaluation `{name}`"),
    }
}

/// The winning player, or `None` for a draw. `players[p]` plays player `p`.
fn play(mut state: S, mut players: [Player; 2]) -> Option<u8> {
    loop {
        let choice = players[state.current_player() as usize].choose(&state);
        state.try_move(choice).unwrap();
        match state.get_result() {
            Some(GameResult::Player(winner)) => return Some(winner),
            Some(_) => return None,
            None => {}
        }
    }
}

fn main() {
    let args: Vec<String> = std::env::args().skip(1).collect();
    let [a, b, openings, depth] = args.as_slice() else {
        panic!("usage: tournament <a> <b> <openings> <depth>");
    };
    let (a, b) = (contestant(a), contestant(b));
    let openings: u64 = openings.parse().unwrap();
    let depth: u8 = depth.parse().unwrap();
    let player = |eval| -> Player { Box::new(alphabeta_tt::<_, false>(eval).to_player(depth)) };

    // Per opening, `a`'s points over its two games: 2 a win and 1 a draw.
    let pairs: Vec<u8> = (0..openings)
        .map(|seed| {
            let start: S = position(seed, OPENING_PLIES);
            let first = play(start.clone(), [player(a), player(b)]);
            let second = play(start, [player(b), player(a)]);
            let points = |result: Option<u8>, a_plays: u8| match result {
                Some(winner) => 2 * (winner == a_plays) as u8,
                None => 1,
            };
            points(first, 0) + points(second, 1)
        })
        .collect();

    let count = |points: fn(u8) -> bool| pairs.iter().filter(|&&p| points(p)).count();
    let (won, split, lost) = (count(|p| p > 2), count(|p| p == 2), count(|p| p < 2));
    // The two games of an opening depend on each other, so the error comes from the pairs.
    let n = pairs.len() as f64;
    let scores: Vec<f64> = pairs.iter().map(|&p| p as f64 / 4.0).collect();
    let score = scores.iter().sum::<f64>() / n;
    let variance = scores.iter().map(|s| (s - score).powi(2)).sum::<f64>() / (n - 1.0);
    let error = 2.0 * (variance / n).sqrt();
    eprintln!(
        "{} vs {}: pairs +{won} ={split} -{lost}, score {:.1}% ± {:.1}",
        args[0],
        args[1],
        100.0 * score,
        100.0 * error
    );
}
