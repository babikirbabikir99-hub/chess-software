package software.ulpgc.chess.domain.history;

import software.ulpgc.chess.domain.model.Board;
import software.ulpgc.chess.domain.model.Move;
import software.ulpgc.chess.domain.model.Position;

import java.time.Instant;

public record PlayedMove(Move move, Instant at, Position position) {
    public Board board() {
        return position.board();
    }
}
