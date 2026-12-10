#![feature(gca_const_items, gca_min_const_items, gca_macroless_args)]
#![expect(incomplete_features)]

use std::time::Instant;

use connect_k::state::ConnectKState;
use general_minimax::{
    player::{
        evals::{Score, stupid_eval},
        search::{ABSearch, alphabeta, alphabeta_tt, alphabeta_tt_sized, minimax},
    },
    state::GameState,
    utils::position,
};

type Connect4 = ConnectKState<7, 6>;

/// The root value, not the move: equal values may lead the two to different moves.
#[test]
fn alphabeta_finds_the_same_as_minimax() {
    let eval = |s: &Connect4| (s.hash() % 1000) as Score;
    let (plain, pruned) = (minimax::<_, false>(eval), alphabeta::<_, false>(eval));
    for seed in 0..50 {
        let mut state: Connect4 = position(seed, seed as u32 % 20);
        let expected = plain(&mut state, 4);
        let found = pruned(&mut state, 4, Score::NEG_INFINITY, Score::INFINITY, None);
        assert_eq!(found, Some(expected), "seed {seed}");
    }
}

#[test]
fn tt_finds_the_same_as_plain() {
    assert_tt_finds_the_same_as_plain(Connect4::TT_BITS);
}

/// 16 entries, overwritten constantly: lost entries may slow the search but not change it.
#[test]
fn tiny_tt_finds_the_same_as_plain() {
    assert_tt_finds_the_same_as_plain(4);
}

/// Within one Connect 4 search a position only comes back at the same remaining depth, so a
/// correct table of `1 << bits` entries can't change what the search finds.
fn assert_tt_finds_the_same_as_plain(bits: u8) {
    // Varied leaf values, so the table holds real bounds rather than all zeros.
    let eval = |s: &Connect4| (s.hash() % 1000) as Score;
    let plain = alphabeta::<_, false>(eval);
    for seed in 0..50 {
        let mut state: Connect4 = position(seed, seed as u32 % 20);
        let expected = plain.find_best(&mut state, 5, None);
        // A fresh table per seed, since one kept from an earlier seed can hold deeper results.
        let tt = alphabeta_tt_sized::<_, false>(eval, bits);
        assert_eq!(tt.find_best(&mut state, 5, None), expected, "seed {seed}");
    }
}

#[test]
fn passed_deadline_aborts_and_leaves_the_state() {
    let mut state: Connect4 = position(1, 8);
    let hash = state.hash();
    let tt = alphabeta_tt::<_, false>(stupid_eval);
    assert_eq!(
        tt.find_best_until(&mut state, 5, None, Some(Instant::now())),
        None
    );
    assert_eq!(state.hash(), hash);
}
