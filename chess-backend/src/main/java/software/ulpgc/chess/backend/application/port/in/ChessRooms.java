package software.ulpgc.chess.backend.application.port.in;

import software.ulpgc.chess.core.model.Difficulty;
import software.ulpgc.chess.core.model.GameStatus;
import software.ulpgc.chess.core.model.Move;
import software.ulpgc.chess.backend.domain.Room;
import software.ulpgc.chess.core.model.board.Color;

import java.time.Instant;
import java.util.UUID;

public interface ChessRooms {
    default Seat create(String name) {
        return create(name, null, 0);
    }

    Seat create(String name, Difficulty difficulty, int minutes);
    Seat join(String code, String name);
    View read(String code);
    View play(String code, UUID session, int expectedPly, Move move);

    record Seat(UUID session, Color color, View view) {}
    record View(Room room, GameStatus status, Instant at) {}
}
