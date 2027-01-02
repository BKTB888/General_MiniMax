use std::fmt::{Display, Formatter};

use arrayvec::ArrayVec;
use colored::Colorize;
use general_minimax::{
    AS_USIZE,
    mixers::Splitmix,
    result::{GameResult, get_player_color},
    state::GameState,
};
use serde_json::{Value, json};

#[derive(Clone, Default)]
pub struct ConnectKState<const N: u8, const M: u8, const K: u8 = 4> {
    // Each player's discs, one bit per cell: column by column, each from the bottom up.
    discs: [u64; 2],
    result: Option<GameResult>,
    move_stack: Vec<u8>,
}

impl<const N: u8, const M: u8, const K: u8> Display for ConnectKState<N, M, K> {
    fn fmt(&self, f: &mut Formatter<'_>) -> std::fmt::Result {
        let border =
            |left, mid, right| format!("{left}{}{right}", vec!["───"; M as usize].join(mid));
        writeln!(f, "{}", border("┌", "┬", "┐"))?;

        for row in (0..N as usize).rev() {
            write!(f, "│")?;
            for col in 0..M as usize {
                match self.cell(col, row) {
                    Some(player) => {
                        let disc = " ● ".color(get_player_color(player));
                        write!(f, "{disc}│")?;
                    }
                    None => write!(f, " · │")?,
                }
            }
            writeln!(f)?;

            if row > 0 {
                writeln!(f, "{}", border("├", "┼", "┤"))?;
            }
        }

        writeln!(f, "{}", border("└", "┴", "┘"))?;

        // Column indices
        write!(f, " ")?;
        for i in 0..M {
            write!(f, " {} ", i.to_string().bright_white().bold())?;
            if i < M - 1 {
                write!(f, " ")?;
            }
        }
        writeln!(f)?;

        Ok(())
    }
}

impl<const N: u8, const M: u8, const K: u8> GameState for ConnectKState<N, M, K> {
    type Choice = u8;
    type Moves = ArrayVec<u8, { AS_USIZE::<M> }>;
    const NUM_P: u8 = 2;
    // 20 makes a Connect 4 game of `alphabeta-tt:15` against `alphabeta-tt:16` 10% slower, for a
    // quarter of the memory; 24 is no faster.
    const TT_BITS: u8 = 22;

    unsafe fn make_move(&mut self, choice: Self::Choice) {
        debug_assert!(self.result.is_none() && self.is_valid(choice));
        let player = self.current_player();
        let col = choice as usize;
        let row = self.height(col);
        self.discs[player as usize] ^= Self::bit(col, row);
        self.move_stack.push(choice);
        self.result = self.check_result(player);
    }

    fn get_result(&self) -> Option<GameResult> {
        self.result
    }

    fn candidate_moves(&self) -> Self::Moves {
        // From the middle column outwards: the strongest moves are usually there, and alpha-beta
        // cuts off more when it tries those first.
        (0..M)
            .map(|i| {
                if i % 2 == 0 {
                    M / 2 + i / 2
                } else {
                    M / 2 - i.div_ceil(2)
                }
            })
            .filter(|&choice| self.is_valid(choice))
            .collect()
    }

    fn is_valid(&self, choice: Self::Choice) -> bool {
        choice < M && self.height(choice as usize) != N as usize
    }

    fn current_player(&self) -> u8 {
        (self.move_stack.len() % 2) as u8
    }

    fn hash(&self) -> u64 {
        // The discs also tell whose turn it is.
        self.discs
            .iter()
            .fold(0, |hash, discs| (hash ^ discs).splitmix())
    }

    fn ply(&self) -> u32 {
        self.move_stack.len() as u32
    }

    fn undo(&mut self) {
        let col = self.move_stack.pop().unwrap() as usize;
        let row = self.height(col) - 1;
        // With the move popped, its player is the current one again.
        self.discs[self.current_player() as usize] ^= Self::bit(col, row);
        self.result = None;
    }

    fn board_json(&self) -> Value {
        // Each column's discs from the bottom up, without the empty cells above them.
        let columns: Vec<Vec<_>> = (0..M as usize)
            .map(|col| {
                (0..N as usize)
                    .map_while(|row| self.cell(col, row))
                    .collect()
            })
            .collect();
        json!({
            "type": "Connect4",
            "columns": columns,
            "moves": self.candidate_moves().as_slice(),
            "lastMove": self.move_stack.last(),
        })
    }
}

impl<const N: u8, const M: u8, const K: u8> ConnectKState<N, M, K> {
    /// How many bits apart neighbouring columns are in `discs`. The spare bit on top of each
    /// column is never on the board, so no window wraps into the next column.
    const STRIDE: usize = N as usize + 1;

    /// How many bits apart neighbours are: up, diagonally down, across and diagonally up.
    const STEPS: [usize; 4] = [1, Self::STRIDE - 1, Self::STRIDE, Self::STRIDE + 1];

    /// The bits of `discs` that are cells.
    const BOARD: u64 = {
        assert!(
            Self::STRIDE * M as usize <= 64,
            "the board doesn't fit in 64 bits"
        );
        let mut board = 0;
        let mut col = 0;
        while col < M as usize {
            board |= ((1 << N) - 1) << (col * Self::STRIDE);
            col += 1;
        }
        board
    };

    /// The bit of a cell in `discs`.
    fn bit(col: usize, row: usize) -> u64 {
        1 << (col * Self::STRIDE + row)
    }

    /// The result after `player` has dropped a disc.
    fn check_result(&self, player: u8) -> Option<GameResult> {
        let own = self.discs[player as usize];
        // A bit survives the shifts if `K` discs in a row start at its cell.
        let won = Self::STEPS
            .into_iter()
            .any(|step| (1..K as usize).fold(own, |rows, k| rows & (own >> (k * step))) != 0);
        let full = self.occupied() == Self::BOARD;

        won.then_some(GameResult::Player(player))
            .or(full.then_some(GameResult::Draw))
    }

    /// How many live windows `player` has, `K` cells in a row holding only their discs, with one
    /// disc at index 0 up to `K` discs at the last.
    pub fn live_windows(&self, player: u8) -> [u32; AS_USIZE::<K>] {
        let own = self.discs[player as usize];
        let open = Self::BOARD & !self.discs[1 - player as usize];

        let mut counts = [0; AS_USIZE::<K>];
        for step in Self::STEPS {
            // Every bit stands for the window starting at that cell.
            let mut live = !0;
            // The windows with more than `i` discs at index `i`.
            let mut more_than = [0; AS_USIZE::<K>];
            for k in 0..K as usize {
                live &= open >> (k * step);
                let disc = own >> (k * step);
                for i in (1..K as usize).rev() {
                    more_than[i] |= more_than[i - 1] & disc;
                }
                more_than[0] |= disc;
            }
            for i in 0..K as usize {
                let even_more = more_than.get(i + 1).unwrap_or(&0);
                counts[i] += (live & more_than[i] & !even_more).count_ones();
            }
        }
        counts
    }

    /// The cells that hold a disc.
    fn occupied(&self) -> u64 {
        self.discs[0] | self.discs[1]
    }

    /// How many discs are in column `col`.
    fn height(&self, col: usize) -> usize {
        (self.occupied() >> (col * Self::STRIDE)).trailing_ones() as usize
    }

    /// The owner of a cell, or `None` if it's empty.
    fn cell(&self, col: usize, row: usize) -> Option<u8> {
        (0..2).find(|&player| self.discs[player as usize] & Self::bit(col, row) != 0)
    }
}

#[cfg(test)]
mod tests {
    use general_minimax::{result::GameResult, state::GameState};

    use super::*;

    type C4 = ConnectKState<6, 7>; // standard Connect Four

    fn make_moves<const N: u8, const M: u8, const K: u8>(
        state: &mut ConnectKState<N, M, K>,
        moves: &[u8],
    ) {
        for &m in moves {
            state.try_move(m).unwrap();
        }
    }

    // --- None cases ---

    #[test]
    fn test_initial_state_no_result() {
        let state = C4::default();
        assert_eq!(state.get_result(), None);
    }

    #[test]
    fn test_mid_game_no_result() {
        let mut state = C4::default();
        make_moves(&mut state, &[0, 1, 2, 3]);
        assert_eq!(state.get_result(), None);
    }

    #[test]
    fn test_k_minus_one_in_a_row_no_result() {
        // Player 0 has 3 in a row but not 4
        let mut state = C4::default();
        // p0: cols 0,1,2   p1: col 6,6,6
        make_moves(&mut state, &[0, 6, 1, 6, 2, 6]);
        assert_eq!(state.get_result(), None);
    }

    // --- Horizontal wins ---

    #[test]
    fn test_horizontal_win_player0() {
        let mut state = C4::default();
        // p0 fills cols 0,1,2,3; p1 fills col 6 between each
        make_moves(&mut state, &[0, 6, 1, 6, 2, 6, 3]);
        assert_eq!(state.get_result(), Some(GameResult::Player(0)));
    }

    #[test]
    fn test_horizontal_win_player1() {
        let mut state = C4::default();
        // p1 fills cols 0,1,2,3; p0 fills col 6
        make_moves(&mut state, &[6, 0, 6, 1, 6, 2, 5, 3]);
        assert_eq!(state.get_result(), Some(GameResult::Player(1)));
    }

    // --- Vertical win ---

    #[test]
    fn test_vertical_win_player0() {
        let mut state = C4::default();
        // p0 stacks col 0 four times; p1 uses col 1
        make_moves(&mut state, &[0, 1, 0, 1, 0, 1, 0]);
        assert_eq!(state.get_result(), Some(GameResult::Player(0)));
    }

    #[test]
    fn test_vertical_win_player1() {
        let mut state = C4::default();
        // p1 stacks col 0 four times; p0 leads with col 1
        make_moves(&mut state, &[1, 0, 1, 0, 1, 0, 2, 0]);
        assert_eq!(state.get_result(), Some(GameResult::Player(1)));
    }

    // --- Diagonal wins ---

    #[test]
    fn test_diagonal_win_ascending_player0() {
        let mut state = C4::default();
        // p0 lands on (0,0),(1,1),(2,2),(3,3) — ascending diagonal
        make_moves(
            &mut state,
            &[
                0, // p0 → (0,0)
                1, // p1 → (1,0)
                1, // p0 → (1,1)
                2, // p1 → (2,0)
                2, // p0 → (2,1)
                3, // p1 → (3,0)
                2, // p0 → (2,2)
                3, // p1 → (3,1)
                3, // p0 → (3,2)
                6, // p1 → dummy
                3, // p0 → (3,3)  — ascending diagonal complete
            ],
        );
        assert_eq!(state.get_result(), Some(GameResult::Player(0)));
    }

    #[test]
    fn test_diagonal_win_descending_player0() {
        let mut state = C4::default();
        // p0 lands on (3,0),(2,1),(1,2),(0,3) — descending diagonal
        make_moves(
            &mut state,
            &[
                3, // p0 → (3,0)
                2, // p1 → (2,0)
                2, // p0 → (2,1)
                1, // p1 → (1,0)
                1, // p0 → (1,1)
                0, // p1 → (0,0)
                1, // p0 → (1,2)
                0, // p1 → (0,1)
                0, // p0 → (0,2)
                6, // p1 → dummy
                0, // p0 → (0,3) — descending diagonal complete
            ],
        );
        assert_eq!(state.get_result(), Some(GameResult::Player(0)));
    }

    // --- Draw ---

    #[test]
    fn test_draw() {
        // Use a tiny board: Connect-5 on 3×3 with 2 players (unreachable win → force full board)
        type TinyNoWin = ConnectKState<3, 3, 5>;
        let mut state = TinyNoWin::default();
        // Fill all 9 cells in an order that never produces 5 in a row (impossible on 3×3)
        for col in [0u8, 1, 2, 0, 1, 2, 0, 1, 2] {
            state.try_move(col).unwrap();
        }
        assert_eq!(state.get_result(), Some(GameResult::Draw));
    }

    #[test]
    fn test_win_on_last_cell_is_not_draw() {
        type OneRow = ConnectKState<1, 3, 2>;
        let mut state = OneRow::default();
        make_moves(&mut state, &[0, 2, 1]); // p0 fills the board with (0,0),(1,0)
        assert_eq!(state.get_result(), Some(GameResult::Player(0)));
    }

    // --- Windows ---

    #[test]
    fn test_windows_skip_mixed() {
        type OneRow = ConnectKState<1, 3, 2>;
        let mut state = OneRow::default();
        make_moves(&mut state, &[0, 1]); // (0,0) is p0's, (1,0) p1's
        assert_eq!(state.live_windows(0), [0, 0]);
        assert_eq!(state.live_windows(1), [1, 0]);
    }

    #[test]
    fn test_windows_in_every_direction() {
        let mut state = C4::default();
        make_moves(&mut state, &[3, 3, 2]); // p0 (3,0),(2,0); p1 (3,1)
        // Two discs: three across. One disc: one across, one up, one on each diagonal.
        assert_eq!(state.live_windows(0), [4, 3, 0, 0]);
        // Four across, one up, one diagonally up and two diagonally down.
        assert_eq!(state.live_windows(1), [8, 0, 0, 0]);
    }

    // --- Hashing ---

    #[test]
    fn test_hash_ignores_move_order() {
        let mut a = C4::default();
        make_moves(&mut a, &[0, 1, 2, 3]); // p0→(0,0), p1→(1,0), p0→(2,0), p1→(3,0)
        let mut b = C4::default();
        make_moves(&mut b, &[2, 3, 0, 1]); // p0→(2,0), p1→(3,0), p0→(0,0), p1→(1,0)
        assert_eq!(a.hash(), b.hash());
    }

    #[test]
    fn test_hash_differs_by_cell() {
        let mut a = C4::default();
        a.try_move(0).unwrap();
        let mut b = C4::default();
        b.try_move(1).unwrap();
        assert_ne!(a.hash(), b.hash());
    }

    #[test]
    fn test_hash_differs_by_owner() {
        let mut a = C4::default();
        make_moves(&mut a, &[0, 1, 1, 0]); // p0 (0,0),(1,1); p1 (1,0),(0,1)
        let mut b = C4::default();
        make_moves(&mut b, &[1, 0, 0, 1]); // p0 (1,0),(0,1); p1 (0,0),(1,1)
        assert_ne!(a.hash(), b.hash());
    }

    // --- Undo ---

    fn assert_states_eq<const N: u8, const M: u8, const K: u8>(
        a: &ConnectKState<N, M, K>,
        b: &ConnectKState<N, M, K>,
    ) {
        assert_eq!(a.discs, b.discs, "discs differ");
        assert_eq!(a.move_stack, b.move_stack, "moves differ");
        assert_eq!(a.result, b.result, "result differs");
    }

    #[test]
    fn test_undo_each_column_restores_default() {
        let original = C4::default();
        for col in 0..7u8 {
            let mut s = C4::default();
            s.try_move(col).unwrap();
            s.undo();
            assert_states_eq(&s, &original);
        }
    }

    #[test]
    fn test_undo_clears_winning_result() {
        let mut s = C4::default();
        make_moves(&mut s, &[0, 6, 1, 6, 2, 6]);
        let snapshot = s.clone();
        s.try_move(3).unwrap(); // p0 wins horizontally
        assert_eq!(s.get_result(), Some(GameResult::Player(0)));
        s.undo();
        assert_states_eq(&s, &snapshot);
        assert_eq!(s.get_result(), None);
    }

    #[test]
    fn test_undo_chain_returns_to_default() {
        let original = C4::default();
        let mut s = C4::default();
        let moves: [u8; 8] = [0, 1, 0, 1, 2, 3, 4, 5];
        for &m in &moves {
            s.try_move(m).unwrap();
        }
        for _ in &moves {
            s.undo();
        }
        assert_states_eq(&s, &original);
    }

    #[test]
    fn test_undo_nested_make_undo_pattern() {
        // Simulates an alphabeta call site:
        //   make(A); { make(B); undo(B); make(C); undo(C); } undo(A)
        // After the full sequence, state must equal the original.
        let original = C4::default();
        let mut s = C4::default();

        s.try_move(2).unwrap(); // outer A
        let after_outer = s.clone();

        s.try_move(3).unwrap();
        s.undo(); // inner B
        assert_states_eq(&s, &after_outer);

        s.try_move(4).unwrap();
        s.undo(); // inner C
        assert_states_eq(&s, &after_outer);

        s.undo(); // undo outer A
        assert_states_eq(&s, &original);
    }

    #[test]
    fn test_undo_full_column_then_unwind() {
        // Fill column 0 to capacity, then undo all 6 moves.
        let original = C4::default();
        let mut s = C4::default();
        for _ in 0..6 {
            s.try_move(0).unwrap();
        }
        for _ in 0..6 {
            s.undo();
        }
        assert_states_eq(&s, &original);
    }
}
