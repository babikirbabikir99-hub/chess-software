package software.ulpgc.chess.domain;

import software.ulpgc.chess.domain.board.Square;

public record Move(Square from, Square to) {
    public static Move parse(String from, String to) {
        return new Move(Square.of(from), Square.of(to));
    }
}
