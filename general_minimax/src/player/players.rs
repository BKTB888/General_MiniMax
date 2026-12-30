use std::{
    io::{self, ErrorKind},
    net::{TcpListener, TcpStream},
    panic::resume_unwind,
    time::Duration,
};

use rand::{
    Rng, SeedableRng,
    prelude::{IndexedRandom, StdRng},
};
use tungstenite::{Bytes, Error, Message, WebSocket};

use crate::state::GameState;

pub trait PlayerCreator<S: GameState> = Sync + Fn(u32) -> Box<dyn Player<S>>;

pub trait RngPlayer<S: GameState, P: Player<S>> = Sync + Fn(StdRng) -> P;

/// Any `FnMut(&S) -> S::Choice` is a player that ignores the end of the game.
pub trait Player<S: GameState> {
    /// Picks a valid move in `state`, which isn't over.
    fn choose(&mut self, state: &S) -> S::Choice;

    /// Called once when the game ends, with the last state.
    fn game_finished(&mut self, _state: &S) {}
}

impl<S: GameState, F: FnMut(&S) -> S::Choice> Player<S> for F {
    fn choose(&mut self, state: &S) -> S::Choice {
        self(state)
    }
}

pub fn human<S: GameState>(state: &S) -> S::Choice {
    loop {
        println!("{state}");
        let mut input = String::new();
        io::stdin()
            .read_line(&mut input)
            .expect("Failed to read line");

        if let Ok(choice) = input.trim().parse::<S::Choice>()
            && state.is_valid(choice)
        {
            return choice;
        }
    }
}

/// A player whose moves come from the other end of the socket. On its turn it is sent the board
/// as JSON and answers with a move as text. It is then sent the board after the move, or the
/// same board again if the move is invalid. When the game ends it is sent the last board, and
/// the connection is closed.
pub struct WebsocketPlayer(pub WebSocket<TcpStream>);

impl<S: GameState> Player<S> for WebsocketPlayer {
    fn choose(&mut self, state: &S) -> S::Choice {
        loop {
            send_text(&mut self.0, state.to_json().to_string());
            let answer = receive_text(&mut self.0);

            let mut next = state.clone();
            if let Ok(choice) = answer.trim().parse::<S::Choice>()
                && next.try_move(choice).is_ok()
            {
                // The next `choose` only comes once the others have moved too.
                send_text(&mut self.0, next.to_json().to_string());
                return choice;
            }
        }
    }

    fn game_finished(&mut self, state: &S) {
        // Errors are ignored: the client may have left, and the game is over either way.
        let _ = self.0.send(Message::text(state.to_json().to_string()));
        let _ = self.0.close(None);
        // Hanging up before the client has closed too could lose the last board.
        let _ = self.0.get_ref().set_read_timeout(Some(Duration::from_secs(1)));
        while self.0.read().is_ok() {}
    }
}

/// Waits for a client to connect to `listener`. Panics if the client doesn't speak websocket.
pub fn accept_websocket(listener: &TcpListener) -> WebSocket<TcpStream> {
    let (stream, _) = listener.accept().expect("Failed to accept a connection");
    tungstenite::accept(stream).expect("Failed the websocket handshake")
}

/// Ends the thread if the connection has ended.
fn send_text(socket: &mut WebSocket<TcpStream>, text: String) {
    socket
        .send(Message::text(text))
        .unwrap_or_else(|_| client_left());
}

/// How long a client can be silent before it is pinged, and how long it has to answer that.
pub const PATIENCE: Duration = Duration::from_secs(30);

/// Waits for the next text message. Ends the thread if the connection ends first, or is lost.
pub fn receive_text(socket: &mut WebSocket<TcpStream>) -> String {
    let _ = socket.get_ref().set_read_timeout(Some(PATIENCE));
    let mut pinged = false;
    loop {
        // `read` answers pings itself, and fails on the call after a close message.
        match socket.read() {
            Ok(Message::Text(text)) => return text.to_string(),
            Ok(_) => pinged = false,
            // A client that is still there answers a ping, however long its player thinks.
            Err(Error::Io(e))
                if !pinged && matches!(e.kind(), ErrorKind::WouldBlock | ErrorKind::TimedOut) =>
            {
                let _ = socket.send(Message::Ping(Bytes::new()));
                pinged = true;
            }
            Err(_) => client_left(),
        }
    }
}

/// Ends the thread, since a player has no way to return without a move.
fn client_left() -> ! {
    eprintln!("The websocket client left");
    // Unwinds like `panic!`, but without its report, since leaving is no bug.
    resume_unwind(Box::new("the websocket client left"))
}

/// A player that plays uniformly random candidate moves drawn from `rng`.
pub fn randy<S: GameState>(mut rng: impl Rng) -> impl Player<S> {
    move |state: &S| {
        *state
            .candidate_moves()
            .choose(&mut rng)
            .expect("an unfinished game has a candidate")
    }
}

/// Makes the player for game `game` by passing `rng_player` an RNG seeded from `seed` and
/// `game`. Each game plays differently, and the same `seed` and `game` always play the same moves.
pub fn creator_from_seed<S: GameState, P: Player<S> + 'static>(
    seed: u64,
    rng_player: impl RngPlayer<S, P>,
) -> impl PlayerCreator<S> {
    move |game| Box::new(rng_player(StdRng::seed_from_u64(game_seed(seed, game))))
}

/// Distinct for each `(seed, game)` pair while `seed` stays below 2³², so no two games or
/// seeds share a random sequence.
fn game_seed(seed: u64, game: u32) -> u64 {
    seed.rotate_left(32) ^ game as u64
}
