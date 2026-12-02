package software.ulpgc.chess.domain.model;

public enum GameStatus {
    WAITING, PLAYING, CHECK, CHECKMATE, STALEMATE,
    DRAW_MATERIAL, DRAW_REPETITION, DRAW_75_MOVES;

    public boolean finished() {
        return switch (this) {
            case CHECKMATE, STALEMATE, DRAW_MATERIAL, DRAW_REPETITION, DRAW_75_MOVES -> true;
            default -> false;
        };
    }
}
