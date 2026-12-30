//! Why iterative deepening with a transposition table kept over the game reaches shallower depths
//! in Mancala games than without one. A plain iterative player plays randy, and at each of its
//! moves four searchers run on the same position, one after another, 10 ms each: plain
//! alphabeta, alphabeta with a table kept over the game, with a fresh table every move, and with
//! a kept table but the next depth's time estimated as 3 times the last's:
//!
//! ```text
//! cargo run --release -p mancala --example iter_probe -- 20
//! ```

use std::time::{Duration, Instant};

use general_minimax::{
    player::{
        players::{creator_from_seed, randy},
        search::{ABSearch, alphabeta, alphabeta_tt, next_depth_time},
    },
    state::GameState,
};
use mancala::{eval, state::MancalaState};

const SEARCHERS: [&str; 4] = ["plain", "kept table", "fresh table", "kept table, x3"];

/// What one iterative search did on one position.
struct Probe {
    /// The last depth it finished.
    depth: u8,
    /// Whether it proved a win or a loss.
    solved: bool,
    stop: Stop,
    /// How long each finished depth took, from depth 0.
    times: Vec<Duration>,
}

/// Why an iterative search stopped deepening.
enum Stop {
    Solved,
    /// The next depth's estimated time didn't fit into the time `left`.
    Estimated { next: Duration, left: Duration },
    /// The deadline passed during a depth.
    Deadline,
}

fn main() {
    let games = std::env::args().nth(1).map_or(20, |n| n.parse().expect("a number of games"));
    let probes = play(games, Duration::from_millis(10));
    report(&probes);
}

/// Each searcher's probe of every position the plain player moved from, in `SEARCHERS`' order,
/// over `games` games against a seeded randy.
fn play(games: u64, duration: Duration) -> [Vec<Probe>; 4] {
    let mut probes: [Vec<Probe>; 4] = Default::default();
    for seed in 0..games {
        let mut randy_player = creator_from_seed(seed, randy)(0);
        let plain = alphabeta::<_, false>(eval);
        let kept = alphabeta_tt::<_, false>(eval);
        let kept_x3 = alphabeta_tt::<_, false>(eval);
        let mut state = MancalaState::default();
        // randy moves first, as in the measured games, which also stop at 1000 plies.
        for ply in 0..1000 {
            if state.get_result().is_some() {
                break;
            }
            let choice = if ply % 2 == 0 {
                randy_player.choose(&state)
            } else {
                let (choice, plain_probe) = iterate(&plain, &state, duration, next_depth_time);
                let others = [
                    iterate(&kept, &state, duration, next_depth_time).1,
                    iterate(&alphabeta_tt::<_, false>(eval), &state, duration, next_depth_time).1,
                    iterate(&kept_x3, &state, duration, |_, last| last * 3).1,
                ];
                for (list, probe) in probes.iter_mut().zip([plain_probe].into_iter().chain(others)) {
                    list.push(probe);
                }
                choice
            };
            state.try_move(choice).unwrap();
        }
    }
    probes
}

/// The move `with_iterative` would choose from `state` within `duration`, and what the search
/// did, with the next depth's time estimated by `estimate` from the last two depths'. The loop
/// is `with_iterative`'s, copied so it can record why it stops.
fn iterate<S: GameState>(
    search: &impl ABSearch<S>,
    state: &S,
    duration: Duration,
    estimate: fn(Duration, Duration) -> Duration,
) -> (S::Choice, Probe) {
    let start = Instant::now();
    let deadline = start + duration;
    let mut depth = 0;
    let (mut game_move, mut result) = search.find_best(&mut state.clone(), depth, None);
    let mut prev = Duration::ZERO;
    let mut last = start.elapsed();
    let mut times = vec![last];
    let stop = loop {
        if result.is_infinite() {
            break Stop::Solved;
        }
        let next = estimate(prev, last);
        if start.elapsed() + next >= duration {
            break Stop::Estimated { next, left: duration.saturating_sub(start.elapsed()) };
        }
        let depth_start = Instant::now();
        let Some(found) =
            search.find_best_until(&mut state.clone(), depth + 1, Some(game_move), Some(deadline))
        else {
            break Stop::Deadline;
        };
        depth += 1;
        (game_move, result) = found;
        (prev, last) = (last, depth_start.elapsed());
        times.push(last);
    };
    let solved = result.is_infinite();
    (game_move, Probe { depth, solved, stop, times })
}

/// Prints each searcher's depths over every position, then over the positions none of them
/// solved, with why and how early they stopped there.
fn report(probes: &[Vec<Probe>; 4]) {
    let mean = |values: &mut dyn Iterator<Item = f64>| {
        let (sum, n) = values.fold((0.0, 0), |(sum, n), v| (sum + v, n + 1));
        sum / n as f64
    };
    let positions = probes[0].len();
    println!("{positions} positions");
    println!("searcher        mean depth  solved  their depth  at depth <= 1  unsolved  their depth");
    for (name, list) in SEARCHERS.iter().zip(probes) {
        let solved: Vec<&Probe> = list.iter().filter(|p| p.solved).collect();
        let unsolved: Vec<&Probe> = list.iter().filter(|p| !p.solved).collect();
        println!(
            "{name:<14}  {:>10.2}  {:>6}  {:>11.2}  {:>13}  {:>8}  {:>11.2}",
            mean(&mut list.iter().map(|p| f64::from(p.depth))),
            solved.len(),
            mean(&mut solved.iter().map(|p| f64::from(p.depth))),
            solved.iter().filter(|p| p.depth <= 1).count(),
            unsolved.len(),
            mean(&mut unsolved.iter().map(|p| f64::from(p.depth))),
        );
    }

    let none_solved: Vec<usize> =
        (0..positions).filter(|&i| probes.iter().all(|list| !list[i].solved)).collect();
    println!("\n{} positions none of them solved", none_solved.len());
    println!(
        "searcher        mean depth  estimate stops  searched  estimated next  left  deadline stops  last / previous depth time"
    );
    for (name, list) in SEARCHERS.iter().zip(probes) {
        let here: Vec<&Probe> = none_solved.iter().map(|&i| &list[i]).collect();
        let estimated: Vec<(&Probe, Duration, Duration)> = here
            .iter()
            .filter_map(|p| match p.stop {
                Stop::Estimated { next, left } => Some((*p, next, left)),
                _ => None,
            })
            .collect();
        let millis = |d: Duration| d.as_secs_f64() * 1e3;
        // Over the searches that finished at least two depths after depth 0.
        let growth = here.iter().filter(|p| p.times.len() >= 3).map(|p| {
            let t = &p.times;
            t[t.len() - 1].as_secs_f64() / t[t.len() - 2].as_secs_f64()
        });
        println!(
            "{name:<14}  {:>10.2}  {:>14}  {:>6.2}ms  {:>12.2}ms  {:>2.2}ms  {:>14}  {:>26.1}",
            mean(&mut here.iter().map(|p| f64::from(p.depth))),
            estimated.len(),
            mean(&mut estimated.iter().map(|(p, ..)| millis(p.times.iter().sum()))),
            mean(&mut estimated.iter().map(|&(_, next, _)| millis(next))),
            mean(&mut estimated.iter().map(|&(.., left)| millis(left))),
            here.iter().filter(|p| matches!(p.stop, Stop::Deadline)).count(),
            mean(&mut growth.into_iter()),
        );
    }
}
