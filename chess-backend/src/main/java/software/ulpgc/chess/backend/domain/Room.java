package software.ulpgc.chess.backend.domain;

import software.ulpgc.chess.core.history.PlayedMove;
import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.Difficulty;
import software.ulpgc.chess.core.model.Move;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.core.model.board.Color;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

public record Room(String code, Player white, Player black, Instant createdAt, List<PlayedMove> history,
                   Difficulty difficulty, GameClock clock) {
    public static final Position INITIAL_POSITION = Position.initial();
    public static final Board INITIAL_BOARD = INITIAL_POSITION.board();

    public Room {
        if (!validCode(code)) throw new IllegalArgumentException("Código de sala inválido.");
        history = List.copyOf(history);
    }

    public Room(String code, Player white, Player black, Instant createdAt, List<PlayedMove> history) {
        this(code, white, black, createdAt, history, null, null);
    }

    public static boolean validCode(String code) {
        return code != null && code.matches("[A-F0-9]{8}");
    }

    public Color turn() {
        return position().turn();
    }

    public Position position() {
        return history.isEmpty() ? INITIAL_POSITION : history.getLast().position();
    }

    public Stream<Position> positions() {
        return Stream.concat(Stream.of(INITIAL_POSITION), history.stream().map(PlayedMove::position));
    }

    public Color sideOf(UUID session) {
        if (white.session().equals(session)) return Color.White;
        if (difficulty == null && black != null && black.session().equals(session)) return Color.Black;
        return null;
    }

    public Room withOpponent(Player opponent, Instant at) {
        return new Room(code, white, opponent, createdAt, history, difficulty, clock == null ? null : clock.start(at));
    }

    public Room stopClock() {
        return clock == null ? this : new Room(code, white, black, createdAt, history, difficulty, clock.stopped());
    }

    public Room record(Move move, Position position, Instant at) {
        var moves = new ArrayList<>(history);
        moves.add(new PlayedMove(move, at, position));
        return new Room(code, white, black, createdAt, moves, difficulty, clock == null ? null : clock.afterMove(turn(), at));
    }
}
