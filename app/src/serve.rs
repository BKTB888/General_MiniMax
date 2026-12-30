use std::{
    net::{TcpListener, TcpStream},
    thread,
};

use connect_k::state::ConnectKState;
use five_in_row::state::FiveInRowState;
use general_minimax::{
    game::{Players, play},
    player::{
        evals::Evaluation,
        player_kind::PlayerKind,
        players::{PATIENCE, Player, WebsocketPlayer, receive_text},
    },
    state::GameState,
};
use hive::state::HiveState;
use mancala::state::MancalaState;
use serde::Deserialize;
use tungstenite::WebSocket;

/// Plays a game with every browser that connects to `address`, such as `0.0.0.0:9001` for port
/// 9001 on every network this computer is on. Never returns.
pub fn serve(address: &str) {
    let listener = TcpListener::bind(address)
        .unwrap_or_else(|e| panic!("Failed to listen on {address}: {e}"));
    println!("Waiting for players on ws://{address}");
    for stream in listener.incoming().flatten() {
        // A game blocks while its player thinks, so each one gets a thread.
        thread::spawn(|| play_game(stream));
    }
}

/// Plays the game that the browser on `stream` asks for, or none if it doesn't ask for one.
fn play_game(stream: TcpStream) {
    // For the handshake, since `receive_text` sets its own.
    let _ = stream.set_read_timeout(Some(PATIENCE));
    let Ok(mut socket) = tungstenite::accept(stream) else {
        return;
    };
    let Some(setup) = read_setup(&mut socket) else {
        return;
    };
    start_game(setup, socket);
}

/// The browser's first message, or `None` if it isn't a setup.
fn read_setup(socket: &mut WebSocket<TcpStream>) -> Option<Setup> {
    serde_json::from_str(&receive_text(socket)).ok()
}

/// What the player chose in the lobby.
#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct Setup {
    game: Game,
    strength: Strength,
    player_starts: bool,
}

#[derive(Deserialize)]
enum Game {
    Connect4,
    Mancala,
    FiveInRow,
    Hive,
}

#[derive(Deserialize)]
enum Strength {
    Easy,
    Medium,
    Hard,
}

fn start_game(setup: Setup, socket: WebSocket<TcpStream>) {
    let seat = if setup.player_starts { 0 } else { 1 };
    let player_kind = match setup.strength {
        Strength::Easy => PlayerKind::IterativeTT(500),
        Strength::Medium => PlayerKind::IterativeTT(1000),
        Strength::Hard => PlayerKind::IterativeTT(2000),
    };
    match setup.game {
        Game::Connect4 => {
            play_against::<ConnectKState<6, 7>>(socket, seat, player_kind, connect_k::eval)
        }
        Game::Mancala => play_against::<MancalaState>(socket, seat, player_kind, mancala::eval),
        Game::FiveInRow => {
            play_against::<FiveInRowState>(socket, seat, player_kind, five_in_row::eval)
        }
        Game::Hive => {
            play_against::<HiveState<false, false, false>>(socket, seat, player_kind, hive::eval)
        }
    }
}

/// Plays one game between the browser, in `seat`, and a `player_kind` searching with `eval`.
fn play_against<S: GameState + 'static>(
    socket: WebSocket<TcpStream>,
    seat: u8,
    player_kind: PlayerKind,
    eval: impl Evaluation<S> + Sync + Copy + 'static,
) {
    let engine = player_kind.to_player_creator(eval, false)(0);
    let mut players: Vec<Box<dyn Player<S>>> = vec![Box::new(WebsocketPlayer(socket)), engine];
    if seat == 1 {
        players.reverse();
    }
    let mut players: Players<S> = players.try_into().ok().expect("a game for two");

    play::<S, false, false>(S::default(), &mut players, None);
}
