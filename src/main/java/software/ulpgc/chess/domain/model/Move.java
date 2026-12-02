package software.ulpgc.chess.domain.model;

import software.ulpgc.chess.domain.model.board.Square;

import java.util.Objects;

public record Move(Square from, Square to, Promotion promotion) {
    public Move {
        Objects.requireNonNull(from);
        Objects.requireNonNull(to);
    }

    public Move(Square from, Square to) {
        this(from, to, null);
    }

    public static Move parse(String from, String to) {
        return parse(from, to, null);
    }

    public static Move parse(String from, String to, String promotion) {
        return new Move(Square.of(from), Square.of(to), Promotion.parse(promotion));
    }

    public enum Promotion {
        Q, R, B, N;

        private static Promotion parse(String value) {
            if (value == null || value.isEmpty()) return null;
            try {
                return Promotion.valueOf(value);
            } catch (IllegalArgumentException error) {
                throw new IllegalArgumentException("La promoción debe ser a dama, torre, alfil o caballo.");
            }
        }
    }
}
