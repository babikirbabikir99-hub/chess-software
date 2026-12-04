package software.ulpgc.chess.core.history;

import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.Move;
import software.ulpgc.chess.core.model.Position;

import java.time.Instant;

public record PlayedMove(Move move, Instant at, Position position) {
    public Board board() {
        return position.board();
    }
}
