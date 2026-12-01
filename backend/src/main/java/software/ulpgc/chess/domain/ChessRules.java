package software.ulpgc.chess.domain;

import software.ulpgc.chess.domain.board.Color;
import software.ulpgc.chess.domain.board.Piece;
import software.ulpgc.chess.domain.board.Square;

public final class ChessRules {
    public Board play(Board board, Color side, Move move) {
        if (!isLegal(board, side, move)) {
            throw new IllegalArgumentException("Movimiento ilegal para esa pieza o para su rey.");
        }
        return apply(board, move);
    }

    public GameStatus status(Board board, Color side) {
        boolean check = inCheck(board, side);
        if (!hasLegalMove(board, side)) {
            return check ? GameStatus.CHECKMATE : GameStatus.STALEMATE;
        }
        return check ? GameStatus.CHECK : GameStatus.PLAYING;
    }

    // Los movimientos guardados ya se validaron al registrarlos.
    public static Board apply(Board board, Move move) {
        Piece piece = board.pieceAt(move.from()).orElseThrow();
        if (piece.isPawn() && move.to().isLastRank()) {
            piece = Piece.of(piece.color(), 'Q');
        }
        return board.next(move.from(), move.to(), piece);
    }

    private boolean hasLegalMove(Board board, Color side) {
        for (var entry : board.pieces().entrySet()) {
            if (entry.getValue().color() != side) continue;
            for (int file = 0; file < 8; file++) {
                for (int rank = 0; rank < 8; rank++) {
                    if (isLegal(board, side, new Move(entry.getKey(), Square.of(file, rank)))) return true;
                }
            }
        }
        return false;
    }

    private boolean isLegal(Board board, Color side, Move move) {
        Piece piece = board.pieces().get(move.from());
        Piece target = board.pieces().get(move.to());
        if (piece == null || piece.color() != side || move.from().equals(move.to())) return false;
        if (target != null && (target.color() == side || target.isKing())) return false;

        boolean reaches = piece.isPawn()
                ? pawnMove(board, piece, move, target != null)
                : attacks(board, piece, move.from(), move.to());
        return reaches && !inCheck(apply(board, move), side);
    }

    private boolean pawnMove(Board board, Piece piece, Move move, boolean capture) {
        int files = Math.abs(move.to().fileIndex() - move.from().fileIndex());
        int ranks = move.to().rankIndex() - move.from().rankIndex();
        int forward = piece.isWhite() ? 1 : -1;
        if (capture) return files == 1 && ranks == forward;
        int home = piece.isWhite() ? 1 : 6;
        return files == 0 && (ranks == forward
                || (move.from().rankIndex() == home && ranks == 2 * forward
                && board.isPathClear(move.from(), move.to())));
    }

    private boolean inCheck(Board board, Color side) {
        Square king = board.find(Piece.of(side, 'K')).orElseThrow();
        return board.pieces().entrySet().stream().anyMatch(entry ->
                entry.getValue().color() != side && attacks(board, entry.getValue(), entry.getKey(), king));
    }

    private boolean attacks(Board board, Piece piece, Square from, Square to) {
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
