package software.ulpgc.chess.domain.rules;

import software.ulpgc.chess.domain.model.Board;
import software.ulpgc.chess.domain.model.Move;
import software.ulpgc.chess.domain.model.Position;
import software.ulpgc.chess.domain.model.board.Color;
import software.ulpgc.chess.domain.model.board.Piece;
import software.ulpgc.chess.domain.model.board.Square;

final class MoveLegality {
    private MoveLegality() {}

    static boolean hasLegalMove(Position position) {
        for (var entry : position.board().pieces().entrySet()) {
            if (entry.getValue().color() != position.turn()) continue;
            for (int file = 0; file < 8; file++) {
                for (int rank = 0; rank < 8; rank++) {
                    if (isLegal(position, new Move(entry.getKey(), Square.of(file, rank)))) return true;
                }
            }
        }
        return false;
    }

    static boolean isLegal(Position position, Move move) {
        Board board = position.board();
        Piece piece = board.pieces().get(move.from());
        Piece target = board.pieces().get(move.to());
        if (piece == null || piece.color() != position.turn() || move.from().equals(move.to())) return false;
        if (target != null && (target.color() == piece.color() || target.isKing())) return false;
        if (move.promotion() != null && (!piece.isPawn() || !move.to().isLastRank())) return false;

        boolean reaches;
        if (piece.isPawn()) {
            reaches = pawnMove(position, move, target != null);
        } else if (piece.isKing() && Math.abs(move.from().fileIndex() - move.to().fileIndex()) == 2) {
            reaches = canCastle(position, move);
        } else {
            reaches = attacks(board, piece, move.from(), move.to());
        }
        return reaches && !inCheck(PositionTransition.apply(position, move).board(), piece.color());
    }

    private static boolean pawnMove(Position position, Move move, boolean capture) {
        int files = Math.abs(move.to().fileIndex() - move.from().fileIndex());
        int ranks = move.to().rankIndex() - move.from().rankIndex();
        int forward = position.turn() == Color.White ? 1 : -1;
        boolean captureEnPassant = move.to().equals(position.enPassant()) && files == 1;
        if (capture || captureEnPassant) {
            return files == 1 && ranks == forward;
        }
        int home = position.turn() == Color.White ? 1 : 6;
        return files == 0 && (ranks == forward || (move.from().rankIndex() == home
                && ranks == 2 * forward && position.board().isPathClear(move.from(), move.to())));
    }

    private static boolean canCastle(Position position, Move move) {
        Position.Castling right = position.castlingTo(move.to()).orElse(null);
        int rank = position.turn() == Color.White ? 0 : 7;
        if (right == null || !move.from().equals(Square.of(4, rank))) return false;
        Board board = position.board();
        if (board.pieces().get(right.rookHome()) != Piece.of(position.turn(), 'R')
                || !board.isPathClear(move.from(), right.rookHome()) || inCheck(board, position.turn())) return false;
        Square crossing = move.from().towards(move.to());
        return !inCheck(board.next(move.from(), crossing), position.turn());
    }

    static Square legalEnPassant(Position position) {
        Square target = position.enPassant();
        if (target == null) return null;
        boolean legal = position.board().pieces().entrySet().stream().anyMatch(entry ->
                entry.getValue() == Piece.of(position.turn(), 'P')
                        && entry.getKey().fileIndex() != target.fileIndex()
                        && isLegal(position, new Move(entry.getKey(), target)));
        return legal ? target : null;
    }

    static boolean inCheck(Board board, Color side) {
        Square king = board.find(Piece.of(side, 'K')).orElseThrow();
        return board.pieces().entrySet().stream().anyMatch(entry ->
                entry.getValue().color() != side && attacks(board, entry.getValue(), entry.getKey(), king));
    }

    private static boolean attacks(Board board, Piece piece, Square from, Square to) {
        int files = Math.abs(to.fileIndex() - from.fileIndex());
        int ranks = Math.abs(to.rankIndex() - from.rankIndex());
        boolean straight = files == 0 || ranks == 0;
        boolean diagonal = files == ranks;
        return switch (Character.toUpperCase(piece.symbol())) {
            case 'P' -> files == 1 && to.rankIndex() - from.rankIndex() == (piece.isWhite() ? 1 : -1);
            case 'N' -> files * ranks == 2;
            case 'K' -> Math.max(files, ranks) == 1;
            case 'B' -> diagonal && board.isPathClear(from, to);
            case 'R' -> straight && board.isPathClear(from, to);
            case 'Q' -> (straight || diagonal) && board.isPathClear(from, to);
            default -> throw new IllegalArgumentException("Tipo de pieza desconocido.");
        };
    }
}
