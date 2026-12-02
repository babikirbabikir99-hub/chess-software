package software.ulpgc.chess.domain.model;

import software.ulpgc.chess.domain.model.board.Color;
import software.ulpgc.chess.domain.model.board.Square;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

public record Position(Board board, Color turn, Set<Castling> castling,
                       Square enPassant, int halfmoves) {
    public Position {
        castling = Set.copyOf(castling);
    }

    public static Position initial() {
        return new Position(Board.startingPosition(), Color.White,
                EnumSet.allOf(Castling.class), null, 0);
    }

    public Optional<Castling> castlingTo(Square destination) {
        return castling.stream()
                .filter(right -> right.color() == turn && right.kingDestination().equals(destination))
                .findFirst();
    }

    public enum Castling {
        WHITE_SHORT(Color.White, 7), WHITE_LONG(Color.White, 0),
        BLACK_SHORT(Color.Black, 7), BLACK_LONG(Color.Black, 0);

        private final Color color;
        private final int rookFile;

        Castling(Color color, int rookFile) {
            this.color = color;
            this.rookFile = rookFile;
        }

        public Color color() {
            return color;
        }

        public Square rookHome() {
            return Square.of(rookFile, color == Color.White ? 0 : 7);
        }

        public Square rookDestination() {
            return Square.of(rookFile == 7 ? 5 : 3, rookHome().rankIndex());
        }

        public Square kingDestination() {
            return Square.of(rookFile == 7 ? 6 : 2, rookHome().rankIndex());
        }
    }
}
