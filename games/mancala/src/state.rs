use std::{
    fmt,
    fmt::{Display, Formatter},
};

use arrayvec::ArrayVec;
use crossterm::style::Stylize;
use general_minimax::{mixers::Splitmix, result::GameResult, state::GameState};
use serde_json::{Value, json};

use crate::player;

#[derive(Clone)]
pub struct MancalaState {
    board: [u8; 14],
    player: bool,
    board_stack: Vec<[u8; 14]>,
    // Moves only shift balls around, so this never changes.
    total_balls: u16,
}

impl MancalaState {
    pub fn starting(with: u8) -> Self {
        let board = [
            with, with, with, 0, with, with, with, with, with, with, 0, with, with, with,
        ];
        Self {
            board,
            player: false,
            board_stack: Vec::new(),
            total_balls: board.iter().map(|&b| u16::from(b)).sum(),
        }
    }
    const fn get_side_idxs(player: bool) -> [u8; 6] {
        if player {
            [7, 8, 9, 11, 12, 13]
        } else {
            [0, 1, 2, 4, 5, 6]
        }
    }

    fn get_side(&self, player: bool) -> [u8; 6] {
        Self::get_side_idxs(player).map(|idx| self.board[idx as usize])
    }

    pub fn opponent_side(&self) -> [u8; 6] {
        self.get_side(!self.player)
    }

    pub fn current_side(&self) -> [u8; 6] {
        self.get_side(self.player)
    }

    /// The board after each seed the last move dropped, or only the board before any move.
    fn last_sowing(&self) -> Vec<[u8; 14]> {
        let Some(before) = self.board_stack.last() else {
            return vec![self.board];
        };
        // The stack doesn't say which pit was sown, but only a sowing that ends in this board fits.
        Self::get_side_idxs(!self.player)
            .into_iter()
            .filter(|&pit| before[pit as usize] != 0)
            .map(|pit| {
                let mut boards = Vec::new();
                sow(&mut before.clone(), pit, |board| boards.push(*board));
                boards
            })
            .find(|boards| boards.last() == Some(&self.board))
            .expect("the last move sowed a pit")
    }

    pub fn balls_in_play(&self) -> u16 {
        self.total_balls - u16::from(self.board[3]) - u16::from(self.board[10])
    }
}

/// Sows the seeds of the pit `choice`, calling `dropped` with the board after each seed.
fn sow(board: &mut [u8; 14], mut choice: u8, mut dropped: impl FnMut(&[u8; 14])) {
    loop {
        let mut hand = board[choice as usize];
        board[choice as usize] = 0;

        while hand > 0 {
            choice += 1;
            choice %= 14;
            board[choice as usize] += 1;
            dropped(board);

            hand -= 1;
        }

        //Is in an ending
        if choice == 3 || choice == 10 || board[choice as usize] == 1 {
            break;
        }
    }
}

impl Default for MancalaState {
    fn default() -> Self {
        Self::starting(6)
    }
}

impl GameState for MancalaState {
    type Choice = u8;
    type Moves = ArrayVec<u8, 6>;
    const NUM_P: u8 = 2;
    const TT_BITS: u8 = 16;

    unsafe fn make_move(&mut self, choice: Self::Choice) {
        self.board_stack.push(self.board);
        sow(&mut self.board, choice, |_| {});
        self.player = !self.player;
    }

    fn get_result(&self) -> Option<GameResult> {
        const ZERO_ARRAY: [u8; 6] = [0u8; 6];

        (self.get_side(true) == ZERO_ARRAY || self.get_side(false) == ZERO_ARRAY)
            .then_some(GameResult::Player(!self.player as u8))
    }

    fn candidate_moves(&self) -> Self::Moves {
        Self::get_side_idxs(self.player)
            .into_iter()
            .filter(|&idx| self.board[idx as usize] != 0)
            .collect()
    }

    fn is_valid(&self, choice: Self::Choice) -> bool {
        Self::get_side_idxs(self.player).contains(&choice) && self.board[choice as usize] != 0
    }

    fn current_player(&self) -> u8 {
        self.player as u8
    }

    fn hash(&self) -> u64 {
        // A sowing touches many pits, so the key is mixed from the whole board on each call
        // rather than kept up to date like a Zobrist key.
        let low = u64::from_le_bytes(self.board[..8].try_into().unwrap());
        let mut high = [0; 8];
        high[..6].copy_from_slice(&self.board[8..]);
        high[6] = u8::from(self.player);
        (low.splitmix() ^ u64::from_le_bytes(high)).splitmix()
    }

    fn ply(&self) -> u32 {
        self.board_stack.len() as u32
    }

    fn undo(&mut self) {
        self.board = self
            .board_stack
            .pop()
            .expect("undo called with no move to undo");
        self.player = !self.player;
    }

    fn human(&self) -> Self::Choice {
        player::human(self)
    }

    fn board_json(&self) -> Value {
        json!({
            "type": "Mancala",
            "frames": self.last_sowing(),
            "moves": self.candidate_moves().as_slice(),
        })
    }
}

impl Display for MancalaState {
    fn fmt(&self, f: &mut Formatter<'_>) -> fmt::Result {
        self.board
            .iter()
            .map(|&num| num.to_string() + " ")
            .enumerate()
            .map(|(index, value)| match index {
                0..3 | 4..7 => value.red(),
                7..10 | 11..14 => value.green(),
                3 | 10 => value.blue().bold(),
                _ => value.black(),
            })
            .try_for_each(|colored| write!(f, "{colored}"))
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use general_minimax::player::players::{creator_from_seed, randy};

    /// Landing in a store gives no extra turn.
    #[test]
    fn sowing_into_a_store_ends_the_move() {
        let mut state = MancalaState::starting(3);
        state.try_move(0).unwrap();
        assert_eq!(state.board, [0, 4, 4, 1, 3, 3, 3, 3, 3, 3, 0, 3, 3, 3]);
        assert_eq!(state.current_player(), 1);
    }

    /// Ending in a full pit sows that pit on, here from pit 6 and then from pit 13.
    #[test]
    fn sowing_continues_until_an_empty_pit() {
        let mut state = MancalaState::default();
        state.try_move(0).unwrap();
        assert_eq!(state.board, [1, 8, 8, 2, 8, 8, 1, 7, 7, 7, 1, 7, 7, 0]);
        assert_eq!(state.current_player(), 1);
    }

    /// Pit 0's six seeds, then the seven from pit 6.
    #[test]
    fn last_sowing_shows_every_seed_dropped() {
        let mut state = MancalaState::default();
        assert_eq!(state.last_sowing(), [state.board]);
        state.try_move(0).unwrap();
        let boards = state.last_sowing();
        assert_eq!(boards.len(), 6 + 7 + 7);
        assert_eq!(boards[0], [0, 7, 6, 0, 6, 6, 6, 6, 6, 6, 0, 6, 6, 6]);
        assert_eq!(boards.last(), Some(&state.board));
    }

    #[test]
    fn random_games_keep_the_seeds_and_undo_to_the_start() {
        for seed in 0..20 {
            let mut player = creator_from_seed(seed, randy)(0);
            let mut state = MancalaState::default();
            let mut before = Vec::new();
            while state.get_result().is_none() {
                before.push((state.board, state.player));
                state.try_move(player.choose(&state)).unwrap();
                let seeds: u16 = state.board.iter().map(|&b| u16::from(b)).sum();
                assert_eq!(seeds, 72, "seed {seed}");
            }
            while let Some(expected) = before.pop() {
                state.undo();
                assert_eq!((state.board, state.player), expected, "seed {seed}");
            }
        }
    }

    /// The stores don't count: the game ends when a side is empty, and whoever moved last wins.
    #[test]
    fn emptying_a_side_wins_for_the_mover() {
        let board = [0, 0, 0, 0, 0, 0, 1, 0, 5, 5, 0, 5, 5, 5];
        let mut state = MancalaState {
            board,
            player: false,
            board_stack: Vec::new(),
            total_balls: board.iter().map(|&b| u16::from(b)).sum(),
        };
        assert_eq!(state.get_result(), None);
        state.try_move(6).unwrap();
        assert_eq!(state.get_result(), Some(GameResult::Player(0)));
    }

    #[test]
    fn hash_depends_on_every_pit_and_the_player() {
        let start = MancalaState::default();
        let mut hashes = vec![start.hash()];
        for pit in 0..14 {
            let mut state = start.clone();
            state.board[pit] += 1;
            hashes.push(state.hash());
        }
        let mut state = start.clone();
        state.player = true;
        hashes.push(state.hash());

        hashes.sort();
        hashes.dedup();
        assert_eq!(hashes.len(), 16);
    }
}
