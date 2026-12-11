//! Checks that the transposition table doesn't change what alphabeta finds from the `search`
//! bench's position, at depths 1 to 4:
//!
//! ```text
//! cargo run --release -p hive --example tt_check
//! ```

use general_minimax::utils::{position, tt_against_plain};
use hive::{eval, state::HiveState};

fn main() {
    check::<false, false, false>("hive_core");
    check::<true, true, true>("hive");
}

/// Prints both searches' move and root value at each depth.
fn check<const MOSQUITO: bool, const LADYBUG: bool, const PILLBUG: bool>(name: &str) {
    let mut state: HiveState<MOSQUITO, LADYBUG, PILLBUG> = position(0, 20);
    let found = tt_against_plain(&mut state, eval, 4);
    for (depth, ((plain_move, plain_value), (tt_move, tt_value))) in (1..).zip(found) {
        let verdict = match (plain_value == tt_value, plain_move == tt_move) {
            (true, true) => "same",
            (true, false) => "same value, other move",
            (false, _) => "DIFFERENT VALUE",
        };
        println!(
            "{name} d={depth}: plain {plain_move:?} {plain_value}, table {tt_move:?} {tt_value}: {verdict}"
        );
    }
}
