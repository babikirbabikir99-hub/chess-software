package software.ulpgc.chess.domain.rules;

import software.ulpgc.chess.domain.model.GameStatus;
import software.ulpgc.chess.domain.model.Move;
import software.ulpgc.chess.domain.model.Position;
import software.ulpgc.chess.domain.model.Room;

public final class ChessRules {
    private static final int PLIES_FOR_AUTOMATIC_DRAW = 150;
    private static final int REPETITIONS_FOR_AUTOMATIC_DRAW = 5;

    /** Comprueba la legalidad y devuelve una posición nueva. */
    public Position play(Position position, Move move) {
        if (!MoveLegality.isLegal(position, move)) {
            throw new IllegalArgumentException("Movimiento ilegal para esa pieza o para su rey.");
        }
        return PositionTransition.apply(position, move);
    }

    /** Reconstruye una jugada que ya se validó cuando se guardó. */
    public static Position advance(Position position, Move move) {
        return PositionTransition.apply(position, move);
    }

    public GameStatus status(Room room) {
        if (room.black() == null) return GameStatus.WAITING;

        Position position = room.position();
        GameStatus boardStatus = status(position);
        if (boardStatus.finished()) return boardStatus;
        if (position.halfmoves() >= PLIES_FOR_AUTOMATIC_DRAW) return GameStatus.DRAW_75_MOVES;
        if (DrawRules.repetitions(room, position, MoveLegality::legalEnPassant) >= REPETITIONS_FOR_AUTOMATIC_DRAW) {
            return GameStatus.DRAW_REPETITION;
        }
        return boardStatus;
    }

    public GameStatus status(Position position) {
        boolean check = MoveLegality.inCheck(position.board(), position.turn());
        if (!MoveLegality.hasLegalMove(position)) {
            return check ? GameStatus.CHECKMATE : GameStatus.STALEMATE;
        }
        if (DrawRules.insufficientMaterial(position.board())) return GameStatus.DRAW_MATERIAL;
        return check ? GameStatus.CHECK : GameStatus.PLAYING;
    }
}
