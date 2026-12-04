package software.ulpgc.chess.frontend.application.port;

import software.ulpgc.chess.core.model.GameStatus;
import software.ulpgc.chess.core.model.Move;
import software.ulpgc.chess.core.model.Position;

public interface GameService {
    Position position();
    GameStatus status();
    void play(Move move);
}
