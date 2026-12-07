package software.ulpgc.chess.core.model;

public enum GameStatus {
    WAITING, PLAYING, CHECK, CHECKMATE, STALEMATE,
    DRAW_MATERIAL, DRAW_REPETITION, DRAW_75_MOVES, TIMEOUT, DRAW_TIMEOUT;

    public boolean finished() {
        return switch (this) {
            case CHECKMATE, STALEMATE, DRAW_MATERIAL, DRAW_REPETITION, DRAW_75_MOVES, TIMEOUT, DRAW_TIMEOUT -> true;
            default -> false;
        };
    }
}
