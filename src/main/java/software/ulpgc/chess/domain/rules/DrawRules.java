package software.ulpgc.chess.domain.rules;

import software.ulpgc.chess.domain.model.Board;
import software.ulpgc.chess.domain.model.Position;
import software.ulpgc.chess.domain.model.Room;
import software.ulpgc.chess.domain.model.board.Square;

import java.util.Objects;
import java.util.function.Function;

final class DrawRules {
    private DrawRules() {}

    static boolean insufficientMaterial(Board board) {
        var pieces = board.pieces().entrySet().stream().filter(entry -> !entry.getValue().isKing()).toList();
        if (pieces.isEmpty()) return true;
        if (pieces.size() == 1 && pieces.getFirst().getValue().isKnight()) return true;
        return pieces.stream().allMatch(entry -> entry.getValue().isBishop())
                && pieces.stream().map(entry -> squareColor(entry.getKey())).distinct().count() == 1;
    }

    private static int squareColor(Square square) {
        return (square.fileIndex() + square.rankIndex()) % 2;
    }

    static long repetitions(Room room, Position current, Function<Position, Square> legalEnPassant) {
        Square ep = legalEnPassant.apply(current);
        return room.positions().filter(previous -> previous.turn() == current.turn()
                && previous.castling().equals(current.castling())
                && previous.board().equals(current.board())
                && Objects.equals(legalEnPassant.apply(previous), ep)).count();
    }
}
