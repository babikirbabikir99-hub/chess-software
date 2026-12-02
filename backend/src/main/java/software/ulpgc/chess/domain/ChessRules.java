package software.ulpgc.chess.domain;

import software.ulpgc.chess.domain.board.Color;
import software.ulpgc.chess.domain.board.Piece;
import software.ulpgc.chess.domain.board.Square;

import java.util.EnumSet;

public final class ChessRules {
    /** Comprueba el turno y la geometría. Devuelve una posición nueva, sin cambiar la recibida. */
    public Position play(Position position, Move move) {
        if (!isLegal(position, move)) {
            throw new IllegalArgumentException("Movimiento ilegal para esa pieza o para su rey.");
        }
        return advance(position, move);
    }

    public GameStatus status(Room room) {
        if (room.black() == null) return GameStatus.WAITING;
        Position position = room.position();
        GameStatus boardStatus = status(position);
        if (boardStatus.finished()) return boardStatus;
        if (position.halfmoves() >= 150) return GameStatus.DRAW_75_MOVES;
        if (repetitions(room, position) >= 5) return GameStatus.DRAW_REPETITION;
        return boardStatus;
    }

    public GameStatus status(Position position) {
        boolean check = inCheck(position.board(), position.turn());
        if (!hasLegalMove(position)) return check ? GameStatus.CHECKMATE : GameStatus.STALEMATE;
        if (insufficientMaterial(position.board())) return GameStatus.DRAW_MATERIAL;
        return check ? GameStatus.CHECK : GameStatus.PLAYING;
    }

    /** Reconstruye movimientos ya validados. También se usa para evaluar candidatos. */
    public static Position advance(Position position, Move move) {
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
            Position.Castling right = castle(position, to);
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

    private boolean hasLegalMove(Position position) {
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

    private boolean isLegal(Position position, Move move) {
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
        return reaches && !inCheck(advance(position, move).board(), piece.color());
    }

    private boolean pawnMove(Position position, Move move, boolean capture) {
        int files = Math.abs(move.to().fileIndex() - move.from().fileIndex());
        int ranks = move.to().rankIndex() - move.from().rankIndex();
        int forward = position.turn() == Color.White ? 1 : -1;
        if (capture || move.to().equals(position.enPassant()) && files == 1) {
            return files == 1 && ranks == forward;
        }
        int home = position.turn() == Color.White ? 1 : 6;
        return files == 0 && (ranks == forward || (move.from().rankIndex() == home
                && ranks == 2 * forward && position.board().isPathClear(move.from(), move.to())));
    }

    private boolean canCastle(Position position, Move move) {
        Position.Castling right = castle(position, move.to());
        int rank = position.turn() == Color.White ? 0 : 7;
        if (right == null || !move.from().equals(Square.of(4, rank))) return false;
        Board board = position.board();
        if (board.pieces().get(right.rookHome()) != Piece.of(position.turn(), 'R')
                || !board.isPathClear(move.from(), right.rookHome()) || inCheck(board, position.turn())) return false;
        Square crossing = move.from().towards(move.to());
        return !inCheck(board.next(move.from(), crossing), position.turn());
    }

    private static Position.Castling castle(Position position, Square to) {
        return position.castling().stream()
                .filter(right -> right.color() == position.turn() && right.kingDestination().equals(to))
                .findFirst().orElse(null);
    }

    private boolean insufficientMaterial(Board board) {
        var pieces = board.pieces().entrySet().stream().filter(entry -> !entry.getValue().isKing()).toList();
        if (pieces.isEmpty()) return true;
        if (pieces.size() == 1 && pieces.getFirst().getValue().isKnight()) return true;
        return pieces.stream().allMatch(entry -> entry.getValue().isBishop())
                && pieces.stream().map(entry -> squareColor(entry.getKey())).distinct().count() == 1;
    }

    private int squareColor(Square square) {
        return (square.fileIndex() + square.rankIndex()) % 2;
    }

    private long repetitions(Room room, Position current) {
        Square ep = legalEnPassant(current);
        return room.positions().filter(previous -> previous.turn() == current.turn()
                && previous.castling().equals(current.castling())
                && previous.board().equals(current.board())
                && java.util.Objects.equals(legalEnPassant(previous), ep)).count();
    }

    private Square legalEnPassant(Position position) {
        Square target = position.enPassant();
        if (target == null) return null;
        boolean legal = position.board().pieces().entrySet().stream().anyMatch(entry ->
                entry.getValue() == Piece.of(position.turn(), 'P')
                        && entry.getKey().fileIndex() != target.fileIndex()
                        && isLegal(position, new Move(entry.getKey(), target)));
        return legal ? target : null;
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
