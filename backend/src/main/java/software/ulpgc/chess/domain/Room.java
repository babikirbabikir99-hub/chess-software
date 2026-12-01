package software.ulpgc.chess.domain;

import software.ulpgc.chess.domain.board.Color;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record Room(String code, Player white, Player black, Instant createdAt, List<PlayedMove> history) {
    public static final Board INITIAL_BOARD = Board.startingPosition();

    public Room {
        if (!validCode(code)) throw new IllegalArgumentException("Código de sala inválido.");
        history = List.copyOf(history);
    }

    public static boolean validCode(String code) {
        return code != null && code.matches("[A-F0-9]{8}");
    }

    public Color turn() {
        return history.size() % 2 == 0 ? Color.White : Color.Black;
    }

    public Board board() {
        return history.isEmpty() ? INITIAL_BOARD : history.getLast().board();
    }

    public Color sideOf(UUID session) {
        if (white.session().equals(session)) return Color.White;
        if (black != null && black.session().equals(session)) return Color.Black;
        return null;
    }

    public Room withOpponent(Player opponent) {
        return new Room(code, white, opponent, createdAt, history);
    }

    public Room record(Move move, Board board, Instant at) {
        var moves = new ArrayList<>(history);
        moves.add(new PlayedMove(move, at, board));
        return new Room(code, white, black, createdAt, moves);
    }
}
