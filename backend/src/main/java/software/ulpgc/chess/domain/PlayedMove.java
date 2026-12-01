package software.ulpgc.chess.domain;

import java.time.Instant;

public record PlayedMove(Move move, Instant at, Board board) {
}
