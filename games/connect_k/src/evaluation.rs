use general_minimax::{player::evals::Score, state::GameState};

use crate::state::ConnectKState;

/// How many times more a window is worth with each further disc.
const GROWTH: Score = 5.0;
/// How many times more the player to move's windows are worth, who can add to them first.
const OWN: Score = 1.5;

/// Scores `state` for the player to move by its live windows: `K` cells in a row holding discs
/// of one player only.
pub fn eval<const N: u8, const M: u8, const K: u8>(state: &ConnectKState<N, M, K>) -> Score {
    let worth = |player| -> Score {
        (0..)
            .zip(state.live_windows(player))
            .map(|(growths, windows)| windows as Score * GROWTH.powi(growths))
            .sum()
    };
    let mover = state.current_player();
    OWN * worth(mover) - worth(1 - mover)
}

#[cfg(test)]
mod tests {
    use super::*;

    type C4 = ConnectKState<6, 7>;

    fn after(moves: &[u8]) -> C4 {
        let mut state = C4::default();
        for &m in moves {
            state.try_move(m).unwrap();
        }
        state
    }

    #[test]
    fn test_empty_board_is_even() {
        assert_eq!(eval(&C4::default()), 0.0);
    }

    #[test]
    fn test_opponent_disc_counts_against_mover() {
        assert!(eval(&after(&[3])) < 0.0);
    }

    #[test]
    fn test_centre_disc_is_worth_more_than_edge() {
        assert!(eval(&after(&[3])) < eval(&after(&[0])));
    }

    #[test]
    fn test_mover_windows_weigh_more() {
        // Each corner disc lies in three windows of one disc: across, up and diagonal.
        assert_eq!(eval(&after(&[0, 6])), OWN * 3.0 - 3.0);
    }
}
