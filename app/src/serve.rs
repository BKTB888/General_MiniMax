use std::{
    net::{TcpListener, TcpStream},
    sync::Arc,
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
use tungstenite::{Message, WebSocket};

/// Plays a game with every browser that connects to `address`, such as `0.0.0.0:9001` for port
/// 9001 on every network this computer is on. Hangs up on browsers that would make more games
/// than this computer has cores. Never returns.
pub fn serve(address: &str) {
    let listener = TcpListener::bind(address)
        .unwrap_or_else(|e| panic!("Failed to listen on {address}: {e}"));
    let max_games = thread::available_parallelism().map_or(1, |cores| cores.get());
    println!("Waiting for players on ws://{address}, up to {max_games} at a time");

    // Every running game holds a clone, which is dropped even when its thread unwinds.
    let running = Arc::new(());
    for stream in listener.incoming().flatten() {
        // One of the references is `running` itself.
        if Arc::strong_count(&running) - 1 >= max_games {
            continue;
        }
        let place = Arc::clone(&running);
        // A game blocks while its player thinks, so each one gets a thread.
        thread::spawn(move || {
            let _place = place;
            play_game(stream);
        });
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

/// Keeps a browser from making the engine think for hours.
const MAX_THINK_MS: u64 = 5000;

/// What the player chose in the lobby.
#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct Setup {
    game: Game,
    /// How long the engine thinks per move, up to `MAX_THINK_MS`.
    think_ms: u64,
    player_starts: bool,
}

#[derive(Deserialize)]
enum Game {
    Connect4,
    Mancala,
    FiveInRow,
    Hive,
}

fn start_game(setup: Setup, socket: WebSocket<TcpStream>) {
    let seat = if setup.player_starts { 0 } else { 1 };
    let player_kind = PlayerKind::IterativeTT(setup.think_ms.min(MAX_THINK_MS));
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
    mut socket: WebSocket<TcpStream>,
    seat: u8,
    player_kind: PlayerKind,
    eval: impl Evaluation<S> + Sync + Copy + 'static,
) {
    let start = S::default();
    if seat == 1 {
        // `WebsocketPlayer` sends nothing until the engine has moved.
        let board = Message::text(start.to_json().to_string());
        if socket.send(board).is_err() {
            return;
        }
    }

    let engine = player_kind.to_player_creator(eval, false)(0);
    let mut players: Vec<Box<dyn Player<S>>> = vec![Box::new(WebsocketPlayer(socket)), engine];
    if seat == 1 {
        players.reverse();
    }
    let mut players: Players<S> = players.try_into().ok().expect("a game for two");

    play::<S, false, false>(start, &mut players, None);
}
