package software.ulpgc.chess.domain.rules;

import software.ulpgc.chess.domain.model.Board;
import software.ulpgc.chess.domain.model.Move;
import software.ulpgc.chess.domain.model.Position;
import software.ulpgc.chess.domain.model.board.Piece;
import software.ulpgc.chess.domain.model.board.Square;

import java.util.EnumSet;

final class PositionTransition {
    private PositionTransition() {}

    static Position apply(Position position, Move move) {
        Board board = position.board();
        Square from = move.from();
        Square to = move.to();
        Piece piece = board.pieceAt(from).orElseThrow();
        Piece captured = board.pieces().get(to);
        EnumSet<Position.Castling> rights = EnumSet.noneOf(Position.Castling.class);
        rights.addAll(position.castling());
        rights.removeIf(right -> (piece.isKing() && piece.color() == right.color())
                || (piece.isRook() && from.equals(right.rookHome()))
                || (captured != null && captured.isRook() && to.equals(right.rookHome())));

        boolean castles = piece.isKing() && Math.abs(from.fileIndex() - to.fileIndex()) == 2;
        if (castles) {
            Position.Castling right = position.castlingTo(to).orElseThrow();
            board = board.next(right.rookHome(), right.rookDestination());
        } else if (piece.isPawn() && from.fileIndex() != to.fileIndex() && captured == null) {
            board = board.without(Square.of(to.fileIndex(), from.rankIndex()));
        }

        Piece placed = piece;
        if (piece.isPawn() && to.isLastRank()) {
            Move.Promotion promotion = move.promotion() == null ? Move.Promotion.Q : move.promotion();
            placed = Piece.of(piece.color(), promotion.name().charAt(0));
        }

        Square enPassant = null;
        if (piece.isPawn() && Math.abs(from.rankIndex() - to.rankIndex()) == 2) {
            enPassant = Square.of(from.fileIndex(), (from.rankIndex() + to.rankIndex()) / 2);
        }
        int halfmoves = piece.isPawn() || captured != null ? 0 : position.halfmoves() + 1;
        return new Position(board.next(from, to, placed), position.turn().opposite(), rights, enPassant, halfmoves);
    }
}
