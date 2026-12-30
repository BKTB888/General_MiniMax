use std::{fmt::Display, ops::DerefMut, str::FromStr};

use serde_json::{Value, json};

use crate::{player::players, result::GameResult};

pub trait GameState: Default + Display + Clone + Send + Sync {
    type Choice: FromStr + Display + Copy + PartialEq + Send + Sync;
    /// Owned, so the state can change while its moves are being iterated.
    type Moves: IntoIterator<Item = Self::Choice> + DerefMut<Target = [Self::Choice]>;
    const NUM_P: u8;
    /// The default transposition table holds about `1 << TT_BITS` entries, with `TT_BITS` at
    /// least 2. Each search player has its own, and `alphabeta_tt_sized` picks another size.
    const TT_BITS: u8;
    /// Makes `choice` without checking it. `try_move` is the checked version.
    ///
    /// # Safety
    /// The game must not be over, and `choice` must pass `is_valid` or be one of
    /// `candidate_moves()` for this state. A state that `undo` returned to counts as the state
    /// before the move it took back.
    unsafe fn make_move(&mut self, choice: Self::Choice);
    fn get_result(&self) -> Option<GameResult>;
    /// Never empty while the game isn't over. A game where a player can be left without a move
    /// returns a pass then.
    fn candidate_moves(&self) -> Self::Moves;
    fn is_valid(&self, choice: Self::Choice) -> bool;
    fn current_player(&self) -> u8;
    /// A Zobrist hash with all 64 bits mixed, since the transposition table uses it unhashed.
    fn hash(&self) -> u64;
    /// How many moves have been made.
    fn ply(&self) -> u32;
    fn undo(&mut self);

    /// Asks for a move in the terminal. A game can override it with its own way of asking.
    fn human(&self) -> Self::Choice {
        players::human(self)
    }

    /// The board as a JSON object, for a client that draws it itself.
    fn board_json(&self) -> Value;

    /// `board_json` with whose turn it is, how many moves were made and the result, which is
    /// null while the game is going. A draw has a null winner.
    fn to_json(&self) -> Value {
        let mut json = self.board_json();
        json["toMove"] = json!(self.current_player());
        json["ply"] = json!(self.ply());
        json["result"] = match self.get_result() {
            Some(GameResult::Player(winner)) => json!({ "winner": winner }),
            Some(GameResult::Draw) => json!({ "winner": null }),
            None => Value::Null,
        };
        json
    }

    /// Makes `choice`, or says why it can't be made.
    fn try_move(&mut self, choice: Self::Choice) -> Result<(), MoveError> {
        if self.get_result().is_some() {
            return Err(MoveError::GameOver);
        }
        if !self.is_valid(choice) {
            return Err(MoveError::Illegal);
        }
        // SAFETY: the game isn't over and `choice` passes `is_valid`, both checked just above.
        unsafe { self.make_move(choice) };
        Ok(())
    }
}

/// Why `GameState::try_move` refused a move.
#[derive(Debug)]
pub enum MoveError {
    GameOver,
    /// The move fails `GameState::is_valid`.
    Illegal,
}
