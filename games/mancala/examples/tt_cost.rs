//! Counts what plain alphabeta and alphabeta with a transposition table do from the `search`
//! bench's position, in single searches and in iterative deepening:
//!
//! ```text
//! cargo run --release -p mancala --example tt_cost
//! ```

use general_minimax::{
    counters::Counts,
    utils::{fixed_depth_counts, iterative_counts, position},
};
use mancala::{eval, state::MancalaState};

fn main() {
    let mut state: MancalaState = position(0, 8);
    println!("One search per depth, each with a fresh table:");
    print(&fixed_depth_counts(&mut state, eval, 10));
    println!("Iterative deepening, one table for every depth:");
    print(&iterative_counts(&mut state, eval, 12));
}

/// One row per depth from 1: both searches' nodes, how many fewer the table's are, its cutoffs,
/// and the share of each search's beta cutoffs that the first move made.
fn print(counts: &[(Counts, Counts)]) {
    let first = |c: &Counts| 100.0 * c.first_move_cutoffs as f64 / c.beta_cutoffs as f64;
    println!("depth  plain nodes  table nodes  change  table cutoffs  first move (plain, table)");
    for (depth, (plain, table)) in (1..).zip(counts) {
        let change = 100.0 * (table.nodes as f64 / plain.nodes as f64 - 1.0);
        println!(
            "{depth:>5}  {:>11}  {:>11}  {change:>+5.1}%  {:>13}  {:>5.1}%, {:>5.1}%",
            plain.nodes,
            table.nodes,
            table.tt_cutoffs,
            first(plain),
            first(table),
        );
    }
}
